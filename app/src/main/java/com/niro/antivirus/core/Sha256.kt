package com.niro.antivirus.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

/** Streaming SHA-256 so large files never have to fit in memory. */
object Sha256 {
    private val HEX = "0123456789abcdef".toCharArray()

    /**
     * Computes the SHA-256 of [input] (closing it afterwards) and reports the number of bytes read
     * through [onProgress]. Cancellable.
     */
    suspend fun compute(input: InputStream, onProgress: (Long) -> Unit = {}): String =
        withContext(Dispatchers.IO) {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            var lastReport = 0L
            input.use { stream ->
                while (true) {
                    coroutineContext.ensureActive()
                    val read = stream.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                    total += read
                    if (total - lastReport >= 512 * 1024) {
                        lastReport = total
                        onProgress(total)
                    }
                }
            }
            onProgress(total)
            toHex(digest.digest())
        }

    fun toHex(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX[v ushr 4]
            out[i * 2 + 1] = HEX[v and 0x0F]
        }
        return String(out)
    }

    fun isValid(value: String): Boolean = value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }
}
