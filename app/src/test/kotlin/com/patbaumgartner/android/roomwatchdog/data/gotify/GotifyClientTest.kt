package com.patbaumgartner.android.roomwatchdog.data.gotify

import java.io.InputStream
import java.security.KeyStore
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManagerFactory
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

    /**
     * Gotify requires HTTPS, so the mock server serves TLS from the committed
     * mock-tls-keystore.p12 (CN=localhost, SAN dns:localhost/ip:127.0.0.1) and the
     * test client trusts exactly that keystore.
     */
    @Before
    fun setUp() {
        val keyStore = KeyStore.getInstance("PKCS12")
        val keystoreBytes: InputStream = javaClass.classLoader.getResourceAsStream("mock-tls-keystore.p12")!!
        keyStore.load(keystoreBytes, KEYSTORE_PASSWORD.toCharArray())
        val keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm()).apply {
            init(keyStore, KEYSTORE_PASSWORD.toCharArray())
        }.keyManagers
        val trustManagers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm()).apply {
            init(keyStore)
        }.trustManagers
        val sslContext = SSLContext.getInstance("TLS").apply { init(keyManagers, trustManagers, null) }
        val trustManager = trustManagers.filterIsInstance<javax.net.ssl.X509TrustManager>().first()

        mockWebServer = MockWebServer()
        mockWebServer.useHttps(sslContext.socketFactory, false)
        mockWebServer.start()
        client = GotifyClient(
            OkHttpClient.Builder()
                .sslSocketFactory(sslContext.socketFactory, trustManager)
                .build(),
        )
    }

    private companion object {
        const val KEYSTORE_PASSWORD = "mockpassword"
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

        mockWebServer.enqueue(response)
        val result = client.currentUser(mockWebServer.url("/").toString(), "test-token")

        assertTrue("200 should succeed", result.isSuccess)
    }

    @Test
    fun `401 response maps to Auth`() = runBlocking {
        mockWebServer.enqueue(MockResponse().setResponseCode(401))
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
        mockWebServer.enqueue(MockResponse().setResponseCode(403))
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
        mockWebServer.enqueue(MockResponse().setResponseCode(409))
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
        mockWebServer.enqueue(MockResponse().setResponseCode(500))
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
        mockWebServer.enqueue(MockResponse().setResponseCode(401))
        val result = client.messagesSince(mockWebServer.url("/").toString(), "test-token", 0L)

        assertTrue(result.isFailure)
        assertEquals(
            "401 on messagesSince should map to Auth",
            GotifyException.Kind.Auth,
            (result.exceptionOrNull() as GotifyException).kind,
        )
    }
}