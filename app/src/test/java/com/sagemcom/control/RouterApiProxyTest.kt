package com.sagemcom.control

import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class RouterApiProxyTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun doesNotFollowRouterRedirectToExternalHost() {
        server.enqueue(
            MockResponse()
                .setResponseCode(302)
                .addHeader("Location", "https://example.com/api/v1/authenticated")
        )
        val proxy = RouterApiProxy(OkHttpClient()) { server.url("/").toString() }

        val (status, _) = proxy.get("/api/v1/authenticated")

        assertEquals(302, status)
        assertNotNull(server.takeRequest(1, TimeUnit.SECONDS))
        assertNull(server.takeRequest(100, TimeUnit.MILLISECONDS))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPublicInternetHost() {
        val proxy = RouterApiProxy(OkHttpClient()) { "https://example.com" }
        proxy.get("/api/v1/authenticated")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsCarrierGradeNatHost() {
        val proxy = RouterApiProxy(OkHttpClient()) { "http://100.64.0.1" }
        proxy.get("/api/v1/authenticated")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsPathTraversal() {
        val proxy = RouterApiProxy(OkHttpClient()) { server.url("/").toString() }
        proxy.get("/api/v1/../login")
    }
}
