package com.patbaumgartner.android.roomwatchdog.data.gotify

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GotifyClientTest {

    private lateinit var mockWebServer: MockWebServer
    private lateinit var client: GotifyClient

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()
        client = GotifyClient(OkHttpClient())
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun `200 response succeeds`() = runBlocking {
        val response = MockResponse()
            .setResponseCode(200)
            .setBody("{\"id\":1,\"name\":\"test\"}")

        mockWebServer.enqueResponse(response)
        val result = client.currentUser(mockWebServer.url("/").toString(), "test-token")

        assertTrue("200 should succeed", result.isSuccess)
    }

    @Test
    fun `401 response maps to Auth`() = runBlocking {
        mockWebServer.enqueResponse(MockResponse().setResponseCode(401))
        val result = client.currentUser(mockWebServer.url("/").toString(), "test-token")

        assertTrue(result.isFailure)
        assertEquals(
            "401 should map to Auth",
            GotifyException.Kind.Auth,
            (result.exceptionOrNull() as GotifyException).kind,
        )
    }

    @Test
    fun `403 response maps to Auth`() = runBlocking {
        mockWebServer.enqueResponse(MockResponse().setResponseCode(403))
        val result = client.currentUser(mockWebServer.url("/").toString(), "test-token")

        assertTrue(result.isFailure)
        assertEquals(
            "403 should map to Auth",
            GotifyException.Kind.Auth,
            (result.exceptionOrNull() as GotifyException).kind,
        )
    }

    @Test
    fun `409 response maps to Unknown`() = runBlocking {
        mockWebServer.enqueResponse(MockResponse().setResponseCode(409))
        val result = client.currentUser(mockWebServer.url("/").toString(), "test-token")

        assertTrue(result.isFailure)
        assertEquals(
            "409 should map to Unknown",
            GotifyException.Kind.Unknown,
            (result.exceptionOrNull() as GotifyException).kind,
        )
    }

    @Test
    fun `500 response maps to Unknown`() = runBlocking {
        mockWebServer.enqueResponse(MockResponse().setResponseCode(500))
        val result = client.currentUser(mockWebServer.url("/").toString(), "test-token")

        assertTrue(result.isFailure)
        assertEquals(
            "500 should map to Unknown",
            GotifyException.Kind.Unknown,
            (result.exceptionOrNull() as GotifyException).kind,
        )
    }

    @Test
    fun `messagesSince maps HTTP errors correctly`() = runBlocking {
        // Test 401 for messagesSince
        mockWebServer.enqueResponse(MockResponse().setResponseCode(401))
        val result = client.messagesSince(mockWebServer.url("/").toString(), "test-token", 0L)

        assertTrue(result.isFailure)
        assertEquals(
            "401 on messagesSince should map to Auth",
            GotifyException.Kind.Auth,
            (result.exceptionOrNull() as GotifyException).kind,
        )
    }
}