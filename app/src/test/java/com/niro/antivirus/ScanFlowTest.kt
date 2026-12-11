package com.niro.antivirus

import com.niro.antivirus.data.remote.VirusTotalClient
import com.niro.antivirus.domain.model.AnalysisSnapshot
import com.niro.antivirus.domain.model.DetectionStats
import com.niro.antivirus.domain.model.EngineResult
import com.niro.antivirus.domain.model.KeyValidation
import com.niro.antivirus.domain.model.RemoteFile
import com.niro.antivirus.domain.model.ReportOrigin
import com.niro.antivirus.domain.model.ScanEvent
import com.niro.antivirus.domain.model.ScanOutcome
import com.niro.antivirus.domain.model.ScanStage
import com.niro.antivirus.domain.model.ScanTarget
import com.niro.antivirus.domain.model.VtErrorKind
import com.niro.antivirus.domain.model.VtException
import com.niro.antivirus.domain.repository.VirusTotalRepository
import com.niro.antivirus.domain.usecase.ScanFileUseCase
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream

private class FakeTarget(private val data: ByteArray, override val displayName: String = "a.bin") : ScanTarget {
    override val sizeBytes: Long get() = data.size.toLong()
    override val mimeType: String? = "application/octet-stream"
    override fun openStream(): InputStream = ByteArrayInputStream(data)
}

private class FakeRepo(
    var existing: RemoteFile? = null,
    var statuses: MutableList<String> = mutableListOf("queued", "in-progress", "completed"),
) : VirusTotalRepository {
    var uploads = 0
    var polls = 0
    override suspend fun validateApiKey(apiKey: String) = KeyValidation.Valid
    override suspend fun getFile(sha256: String): RemoteFile? = existing
    override suspend fun uploadFile(target: ScanTarget, onProgress: (Long, Long) -> Unit): String {
        uploads++
        onProgress(target.sizeBytes, target.sizeBytes)
        return "analysis-1"
    }
    override suspend fun requestRescan(sha256: String) = "analysis-2"
    override suspend fun getAnalysis(analysisId: String): AnalysisSnapshot {
        polls++
        val status = statuses.removeAt(0).also { if (statuses.isEmpty()) statuses.add(it) }
        val done = status == "completed"
        val engines = if (done) listOf(EngineResult("Kaspersky", "malicious", "T", null, "1", "20240101")) else emptyList()
        return AnalysisSnapshot(status, if (done) DetectionStats(malicious = 1, harmless = 2) else DetectionStats(), engines, 100, null, null)
    }
}

class ScanFlowTest {
    private fun useCase(repo: FakeRepo, maxWait: Long = 600_000) =
        ScanFileUseCase(repo, nowSeconds = { 1000 }, sleep = {}, pollDelaysMs = listOf(10), maxWaitMs = maxWait)

    @Test fun existingReportSkipsUpload() = runBlocking {
        val remote = RemoteFile("x", 3, "Text", 50, DetectionStats(harmless = 5), listOf(EngineResult("A", "harmless", null, null, null, null)))
        val repo = FakeRepo(existing = remote)
        val events = mutableListOf<ScanEvent>()
        val out = useCase(repo).scan(FakeTarget("abc".toByteArray()), null) { events += it } as ScanOutcome.Completed
        assertEquals(0, repo.uploads)
        assertEquals(ReportOrigin.EXISTING_REPORT, out.report.origin)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", out.report.sha256)
        assertEquals(100, events.last().percent)
        assertTrue(events.none { it.stage == ScanStage.UPLOADING })
    }

    @Test fun uploadsThenPollsUntilCompleted() = runBlocking {
        val repo = FakeRepo()
        val events = mutableListOf<ScanEvent>()
        val out = useCase(repo).scan(FakeTarget("abc".toByteArray()), null) { events += it } as ScanOutcome.Completed
        assertEquals(1, repo.uploads)
        assertEquals(3, repo.polls)
        assertEquals(1, out.report.detections)
        assertEquals(ReportOrigin.NEW_ANALYSIS, out.report.origin)
        val stages = events.map { it.stage }
        assertTrue(stages.indexOf(ScanStage.UPLOADING) < stages.indexOf(ScanStage.WAITING))
        assertEquals(ScanStage.COMPLETED, stages.last())
        assertTrue(events.map { it.percent }.all { it in 1..100 })
    }

    @Test fun incompleteAnalysisIsReportedHonestly() = runBlocking {
        val repo = FakeRepo(statuses = mutableListOf("queued"))
        val out = useCase(repo, maxWait = 35).scan(FakeTarget("abc".toByteArray()), null) {}
        assertTrue(out is ScanOutcome.Incomplete)
        assertEquals("queued", (out as ScanOutcome.Incomplete).lastStatus)
    }

    @Test fun rejectsFilesOverTheVirusTotalLimit() = runBlocking {
        val big = object : ScanTarget {
            override val displayName = "big.iso"
            override val sizeBytes = ScanFileUseCase.MAX_UPLOAD_BYTES + 1
            override val mimeType: String? = null
            override fun openStream(): InputStream = ByteArrayInputStream(ByteArray(0))
        }
        try {
            useCase(FakeRepo()).scan(big, null) {}
            fail("expected VtException")
        } catch (e: VtException) {
            assertEquals(VtErrorKind.FILE_TOO_LARGE, e.kind)
        }
    }
}

class VirusTotalClientTest {
    private fun client(server: MockWebServer, key: String? = "k".repeat(64)) = VirusTotalClient(
        apiKeyProvider = { key },
        baseUrl = server.url("/api/v3/"),
        sleep = {},
        maxAttempts = 3,
    )

    @Test fun validKeyIsAccepted() = runBlocking {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":{"code":"NotFoundError"}}"""))
            assertEquals(KeyValidation.Valid, client(s).validateApiKey("k".repeat(64)))
            val req = s.takeRequest()
            assertEquals("k".repeat(64), req.getHeader("x-apikey"))
        }
    }

    @Test fun invalidKeyIsRejected() = runBlocking {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"code":"WrongCredentialsError"}}"""))
            assertEquals(KeyValidation.Invalid, client(s).validateApiKey("bad"))
        }
    }

    @Test fun quotaExceededIsReported() = runBlocking {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":{"code":"QuotaExceededError"}}"""))
            try {
                client(s).getAnalysis("a")
                fail()
            } catch (e: VtException) {
                assertEquals(VtErrorKind.QUOTA_EXCEEDED, e.kind)
            }
        }
    }

    @Test fun rateLimitIsRetriedThenSucceeds() = runBlocking {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(429).setHeader("Retry-After", "1").setBody("""{"error":{"code":"TooManyRequestsError"}}"""))
            s.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":{"attributes":{"status":"queued"}}}"""))
            val a = client(s).getAnalysis("a")
            assertEquals("queued", a.status)
            assertEquals(2, s.requestCount)
        }
    }

    @Test fun persistentRateLimitFailsWithRateLimited() = runBlocking {
        MockWebServer().use { s ->
            repeat(3) { s.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":{"code":"TooManyRequestsError"}}""")) }
            try {
                client(s).getAnalysis("a")
                fail()
            } catch (e: VtException) {
                assertEquals(VtErrorKind.RATE_LIMITED, e.kind)
            }
        }
    }

    @Test fun serverErrorsAreRetried() = runBlocking {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(503))
            s.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":{"attributes":{"status":"completed"}}}"""))
            assertTrue(client(s).getAnalysis("a").isCompleted)
        }
    }

    @Test fun unknownHashReturnsNull() = runBlocking {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(404).setBody("""{"error":{"code":"NotFoundError"}}"""))
            assertEquals(null, client(s).getFile("a".repeat(64)))
        }
    }

    @Test fun uploadReturnsAnalysisIdAndSendsKey() = runBlocking {
        MockWebServer().use { s ->
            s.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":{"type":"analysis","id":"an-1"}}"""))
            var lastSent = 0L
            val id = client(s).uploadFile(FakeTarget("hello".toByteArray())) { sent, _ -> lastSent = sent }
            assertEquals("an-1", id)
            assertEquals(5L, lastSent)
            val req = s.takeRequest()
            assertEquals("POST", req.method)
            assertTrue(req.path!!.endsWith("/files"))
            assertTrue(req.getHeader("Content-Type")!!.startsWith("multipart/form-data"))
        }
    }

    @Test fun missingKeyFailsBeforeAnyRequest() = runBlocking {
        MockWebServer().use { s ->
            try {
                client(s, key = null).getAnalysis("a")
                fail()
            } catch (e: VtException) {
                assertEquals(VtErrorKind.NO_API_KEY, e.kind)
                assertEquals(0, s.requestCount)
            }
        }
    }

    @Test fun networkFailureBecomesFriendlyError() = runBlocking {
        val s = MockWebServer()
        s.start()
        val c = client(s)
        s.shutdown()
        try {
            c.getAnalysis("a")
            fail()
        } catch (e: VtException) {
            assertTrue(e.kind == VtErrorKind.NETWORK || e.kind == VtErrorKind.TIMEOUT)
            assertFalse(e.message.contains("k".repeat(64)))
        }
    }
}
