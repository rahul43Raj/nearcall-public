package com.ankush.nearcall.core.network

import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NearCallApiClientTest {
    private lateinit var server: MockWebServer

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun `api client fails closed when backend url is missing`() = runBlocking {
        val client = NearCallApiClient(
            baseUrlProvider = { "" },
            tokenProvider = { "token" }
        )
        assertFalse(client.isBackendConfigured())
        val res = client.getMyQuota()
        assertTrue(res is ApiResult.Error)
    }

    @Test
    fun `api client attaches bearer token and parses quota status`() = runBlocking {
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setBody("""{"freeDailyMinutesLimit":60,"usedSecondsToday":300,"remainingSecondsToday":3300,"bucketDateIst":"2026-12-29","isUnlimited":false}""")
        )
        val client = NearCallApiClient(
            baseUrlProvider = { server.url("/").toString() },
            tokenProvider = { "firebase-jwt-123" }
        )
        val res = client.getMyQuota()
        val recorded = server.takeRequest()
        assertEquals("Bearer firebase-jwt-123", recorded.getHeader("Authorization"))
        assertTrue(res is ApiResult.Success)
        assertEquals(3300, (res as ApiResult.Success).data.remainingSecondsToday)
    }

    @Test
    fun `firestore error info formats structured JSON for permission diagnostics`() {
        val json = FirebaseEnvironment.buildFirestoreErrorInfoJson(
            auth = null,
            error = IllegalStateException("Missing or insufficient permissions."),
            operationType = FirestoreOperationType.GET,
            path = "users_private/user123"
        )
        assertTrue(json.contains("\"operationType\":\"get\""))
        assertTrue(json.contains("\"path\":\"users_private/user123\""))
        assertTrue(json.contains("Missing or insufficient permissions."))
        assertTrue(json.contains("\"authInfo\""))
    }
}
