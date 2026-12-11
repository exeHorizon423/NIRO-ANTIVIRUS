package com.niro.antivirus.data.remote

import com.niro.antivirus.domain.model.AnalysisSnapshot
import com.niro.antivirus.domain.model.KeyValidation
import com.niro.antivirus.domain.model.RemoteFile
import com.niro.antivirus.domain.model.ScanTarget
import com.niro.antivirus.domain.model.VtErrorKind
import com.niro.antivirus.domain.model.VtException
import com.niro.antivirus.domain.repository.VirusTotalRepository
import com.niro.antivirus.domain.usecase.ScanFileUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.Response
import okio.BufferedSink
import okio.source
import java.io.IOException
import java.io.InterruptedIOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * VirusTotal API v3 client.
 *
 * The API key is read through [apiKeyProvider] for every request, sent only in the `x-apikey` header over
 * HTTPS, and is never logged. Network errors, HTTP 429 (rate limit / quota), 5xx and invalid keys are
 * mapped to [VtException] with a user-friendly message.
 */
class VirusTotalClient(
    private val http: OkHttpClient = defaultHttpClient(),
    private val apiKeyProvider: () -> String?,
    private val baseUrl: HttpUrl = DEFAULT_BASE_URL.toHttpUrl(),
    private val sleep: suspend (Long) -> Unit = { delay(it) },
    private val maxAttempts: Int = 4,
) : VirusTotalRepository {

    override suspend fun validateApiKey(apiKey: String): KeyValidation {
        // Look up the well-known EICAR test file hash: a valid key gets 200 or 404, an invalid key gets 401.
        val request = Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments("files/$EICAR_SHA256").build())
            .header(API_KEY_HEADER, apiKey.trim())
            .get()
            .build()
        return try {
            val response = send(maxAttempts = 2) { request }
            response.use {
                when (it.code) {
                    200, 404 -> KeyValidation.Valid
                    else -> KeyValidation.Unreachable("Unexpected response (HTTP ${it.code}).")
                }
            }
        } catch (e: VtException) {
            when (e.kind) {
                VtErrorKind.INVALID_API_KEY -> KeyValidation.Invalid
                VtErrorKind.QUOTA_EXCEEDED, VtErrorKind.RATE_LIMITED -> KeyValidation.LimitedButValid(e.message)
                else -> KeyValidation.Unreachable(e.message)
            }
        }
    }

    override suspend fun getFile(sha256: String): RemoteFile? {
        val response = send { authed("files/$sha256").get().build() }
        return response.use {
            if (it.code == 404) return null
            parse { VtParsers.parseFile(bodyOf(it)) }
        }
    }

    override suspend fun uploadFile(target: ScanTarget, onProgress: (Long, Long) -> Unit): String {
        val size = target.sizeBytes
        val uploadUrl: HttpUrl = if (size > ScanFileUseCase.DIRECT_UPLOAD_LIMIT_BYTES) {
            val r = send { authed("files/upload_url").get().build() }
            val url = r.use { parse { VtParsers.parseUploadUrl(bodyOf(it)) } }
            url.toHttpUrl()
        } else {
            baseUrl.newBuilder().addPathSegments("files").build()
        }

        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                target.displayName,
                ProgressRequestBody(target, onProgress),
            )
            .build()

        val response = try {
            send(maxAttempts = 2) {
                Request.Builder()
                    .url(uploadUrl)
                    .header(API_KEY_HEADER, requireKey())
                    .post(body)
                    .build()
            }
        } catch (e: VtException) {
            if (e.kind == VtErrorKind.NETWORK || e.kind == VtErrorKind.TIMEOUT || e.kind == VtErrorKind.SERVER) {
                throw VtException(VtErrorKind.UPLOAD_FAILED, "The upload to VirusTotal failed: ${e.message}", cause = e)
            }
            throw e
        }
        return response.use { parse { VtParsers.parseAnalysisId(bodyOf(it)) } }
    }

    override suspend fun requestRescan(sha256: String): String {
        val response = send {
            authed("files/$sha256/analyse").post(ByteArray(0).toRequestBody(null)).build()
        }
        return response.use { parse { VtParsers.parseAnalysisId(bodyOf(it)) } }
    }

    override suspend fun getAnalysis(analysisId: String): AnalysisSnapshot {
        val response = send { authed("analyses/$analysisId").get().build() }
        return response.use { parse { VtParsers.parseAnalysis(bodyOf(it)) } }
    }

    // ---------------------------------------------------------------- internals

    private fun authed(path: String): Request.Builder =
        Request.Builder()
            .url(baseUrl.newBuilder().addPathSegments(path).build())
            .header(API_KEY_HEADER, requireKey())

    private fun requireKey(): String =
        apiKeyProvider()?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw VtException(VtErrorKind.NO_API_KEY, "No VirusTotal API key is configured. Add one in Settings.")

    private fun bodyOf(response: Response): String = response.body?.string().orEmpty()

    private inline fun <T> parse(block: () -> T): T = try {
        block()
    } catch (e: IllegalArgumentException) {
        throw VtException(VtErrorKind.BAD_RESPONSE, "VirusTotal returned a response the app could not understand.", cause = e)
    }

    /**
     * Executes the request with timeouts, retries (network errors, 5xx, rate limits) and error mapping.
     * [build] is invoked again for every attempt so streaming bodies can be recreated.
     * On success the caller owns (and must close) the returned response.
     */
    private suspend fun send(maxAttempts: Int = this.maxAttempts, build: () -> Request): Response {
        var attempt = 0
        while (true) {
            attempt++
            val response: Response = try {
                http.newCall(build()).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: IOException) {
                if (attempt < maxAttempts) {
                    sleep(backoffMs(attempt))
                    continue
                }
                throw if (e is InterruptedIOException) {
                    VtException(VtErrorKind.TIMEOUT, "The request to VirusTotal timed out. Check your connection and try again.", cause = e)
                } else {
                    VtException(VtErrorKind.NETWORK, "Could not reach VirusTotal. Check your internet connection.", cause = e)
                }
            }

            val code = response.code
            if (code in 200..299) return response

            val errorBody = response.use { it.body?.string() }
            val (errorCode, errorMessage) = VtParsers.parseError(errorBody)
            when {
                code == 401 || errorCode == "WrongCredentialsError" || errorCode == "AuthenticationRequiredError" ->
                    throw VtException(VtErrorKind.INVALID_API_KEY, "VirusTotal rejected the API key. Check it in Settings.")

                code == 403 ->
                    throw VtException(VtErrorKind.INVALID_API_KEY, errorMessage ?: "This API key is not allowed to perform this request.")

                code == 429 && errorCode == "QuotaExceededError" ->
                    throw VtException(VtErrorKind.QUOTA_EXCEEDED, "Your VirusTotal API quota is used up. Try again later or use a key with a higher quota.")

                code == 429 -> {
                    val wait = response.header("Retry-After")?.toLongOrNull()
                    if (attempt < maxAttempts) {
                        sleep(((wait ?: (15L * attempt)).coerceIn(1, 90)) * 1000)
                        continue
                    }
                    throw VtException(VtErrorKind.RATE_LIMITED, "VirusTotal is rate limiting this key (the free key allows 4 requests per minute). Wait a minute and try again.", retryAfterSeconds = wait)
                }

                code == 404 -> return response404(errorMessage)

                code == 413 ->
                    throw VtException(VtErrorKind.FILE_TOO_LARGE, "VirusTotal rejected the file because it is too large.")

                code in 500..599 -> {
                    if (attempt < maxAttempts) {
                        sleep(backoffMs(attempt))
                        continue
                    }
                    throw VtException(VtErrorKind.SERVER, "VirusTotal is having trouble right now (HTTP $code). Please try again later.")
                }

                else -> throw VtException(VtErrorKind.BAD_RESPONSE, errorMessage ?: "VirusTotal answered with HTTP $code.")
            }
        }
    }

    /** A 404 is not an error for lookups; callers check the status code themselves, so hand back a synthetic response. */
    private fun response404(message: String?): Response =
        Response.Builder()
            .request(Request.Builder().url(baseUrl).build())
            .protocol(okhttp3.Protocol.HTTP_1_1)
            .code(404)
            .message(message ?: "Not Found")
            .body("".toResponseBody(null))
            .build()

    private fun backoffMs(attempt: Int): Long = minOf(1_000L shl (attempt - 1), 8_000L)

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        cont.invokeOnCancellation { cancel() }
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (!cont.isCancelled) cont.resumeWithException(e)
            }

            override fun onResponse(call: Call, response: Response) {
                cont.resume(response)
            }
        })
    }

    /** Streams the file and reports how many bytes have really been handed to the network layer. */
    private class ProgressRequestBody(
        private val target: ScanTarget,
        private val onProgress: (Long, Long) -> Unit,
    ) : RequestBody() {
        override fun contentType(): MediaType? = (target.mimeType ?: "application/octet-stream").toMediaType()
        override fun contentLength(): Long = target.sizeBytes

        override fun writeTo(sink: BufferedSink) {
            val total = target.sizeBytes
            var sent = 0L
            var lastReport = 0L
            target.openStream().source().use { source ->
                val buffer = okio.Buffer()
                while (true) {
                    val read = source.read(buffer, 64 * 1024)
                    if (read < 0) break
                    sink.write(buffer, read)
                    sent += read
                    if (sent - lastReport >= 256 * 1024) {
                        lastReport = sent
                        onProgress(sent, total)
                    }
                }
            }
            onProgress(sent, total)
        }
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://www.virustotal.com/api/v3/"
        const val API_KEY_HEADER = "x-apikey"

        /** SHA-256 of the harmless industry-standard EICAR antivirus test file. */
        const val EICAR_SHA256 = "275a021bbfb6489e54d471899f7db9d1663fc695ec2fe2a2c4538aabf651fd0f"

        fun defaultHttpClient(): OkHttpClient =
            OkHttpClient.Builder()
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(120, TimeUnit.SECONDS)
                .callTimeout(0, TimeUnit.SECONDS) // large uploads may legitimately take long
                .retryOnConnectionFailure(true)
                .build()
    }
}
