package com.patbaumgartner.android.roomwatchdog.data.device

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DeviceClientIntegrationTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var client: DeviceClient

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()
        client = DeviceClient(OkHttpClient())
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun `status 200 response succeeds`() = runBlocking {
        val response = MockResponse()
            .setResponseCode(200)
            .setBody("{\"presence\":true}")

        mockWebServer.enqueResponse(response)
        val result = client.status(mockWebServer.url("/").toString(), "test-token")

        assertTrue("200 should succeed", result.isSuccess)
    }

    @Test
    fun `status 401 response maps to Auth`() = runBlocking {
        mockWebServer.enqueResponse(MockResponse().setResponseCode(401))
        val result = client.status(mockWebServer.url("/").toString(), "test-token")

        assertTrue(result.isFailure)
        assertEquals(
            "401 should map to Auth",
            DeviceException.Kind.Auth,
            (result.exceptionOrNull() as DeviceException).kind,
        )
    }

    @Test
    fun `status 403 response maps to Auth`() = runBlocking {
        mockWebServer.enqueResponse(MockResponse().setResponseCode(403))
        val result = client.status(mockWebServer.url("/").toString(), "test-token")

        assertTrue(result.isFailure)
        assertEquals(
            "403 should map to Auth",
            DeviceException.Kind.Auth,
            (result.exceptionOrNull() as DeviceException).kind,
        )
    }

    @Test
    fun `status 409 response maps to Busy`() = runBlocking {
        mockWebServer.enqueResponse(MockResponse().setResponseCode(409))
        val result = client.status(mockWebServer.url("/").toString(), "test-token")

        assertTrue(result.isFailure)
        assertEquals(
            "409 should map to Busy",
            DeviceException.Kind.Busy,
            (result.exceptionOrNull() as DeviceException).kind,
        )
    }

    @Test
    fun `status 500 response maps to Unknown`() = runBlocking {
        mockWebServer.enqueResponse(MockResponse().setResponseCode(500))
        val result = client.status(mockWebServer.url("/").toString(), "test-token")

        assertTrue(result.isFailure)
        assertEquals(
            "500 should map to Unknown",
            DeviceException.Kind.Unknown,
            (result.exceptionOrNull() as DeviceException).kind,
        )
    }

    @Test
    fun `calibrate 409 response maps to Busy`() = runBlocking {
        mockWebServer.enqueResponse(MockResponse().setResponseCode(409))
        val result = client.calibrate(mockWebServer.url("/").toString(), "test-token")

        assertTrue(result.isFailure)
        assertEquals(
            "409 on calibrate should map to Busy",
            DeviceException.Kind.Busy,
            (result.exceptionOrNull() as DeviceException).kind,
        )
    }
}