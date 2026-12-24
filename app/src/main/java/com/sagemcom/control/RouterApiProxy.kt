package com.sagemcom.control

import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.Inet6Address
import java.net.InetAddress

/**
 * Local-only HTTP proxy between the Android UI and the Sagemcom router.
 * It reuses the app's CookieJar so the router session remains consistent.
 * No cloud relay, credential forwarding, retries, or guessed endpoints.
 */
internal class RouterApiProxy(
    client: OkHttpClient,
    private val baseUrlProvider: () -> String
) {
    // A router-controlled 3xx response must never make this local-only
    // proxy follow a redirect to an Internet or otherwise untrusted host.
    private val client: OkHttpClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private fun target(path: String): HttpUrl {
        require(path.startsWith("/api/v1/")) { "Only router /api/v1 endpoints are allowed" }
        require(!path.startsWith("//") && !path.contains("\\") && !path.contains("..")) {
            "Invalid router API path"
        }
        val base = baseUrlProvider().trim().trimEnd('/')
        val url = (base + path).toHttpUrlOrNull()
            ?: throw IllegalArgumentException("Invalid router address")
        require(url.scheme == "http" || url.scheme == "https") { "Unsupported router protocol" }
        require(isLocalAddress(url.host)) {
            "Proxy accepts only a local router address (private LAN or .local)"
        }
        return url
    }

    private fun isLocalAddress(host: String): Boolean {
        val h = host.lowercase()
        if (h == "localhost" || h.endsWith(".local")) return true

        // HttpUrl.host is unbracketed for IPv6 literals. Do not classify a
        // hostname such as "fc-router.example" as local merely by its prefix.
        if (h.contains(":")) {
            val address = runCatching { InetAddress.getByName(h) }.getOrNull()
                as? Inet6Address ?: return false
            val bytes = address.address
            val first = bytes[0].toInt() and 0xff
            val second = bytes[1].toInt() and 0xff
            val uniqueLocal = (first and 0xfe) == 0xfc // fc00::/7
            val linkLocal = first == 0xfe && (second and 0xc0) == 0x80 // fe80::/10
            val loopback = bytes.dropLast(1).all { it.toInt() == 0 } &&
                (bytes.last().toInt() and 0xff) == 1
            return uniqueLocal || linkLocal || loopback
        }

        val parts = h.split(".")
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false

        // Accept RFC1918 private LAN, IPv4 link-local, and loopback only.
        // 100.64.0.0/10 is carrier-grade NAT space, not a private LAN range:
        // it can route beyond the user's local router and must not be trusted.
        return octets[0] == 10 ||
            (octets[0] == 172 && octets[1] in 16..31) ||
            (octets[0] == 192 && octets[1] == 168) ||
            (octets[0] == 169 && octets[1] == 254) ||
            octets[0] == 127
    }

    private fun execute(request: Request): Pair<Int, String> {
        client.newCall(request).execute().use { response ->
            return response.code to response.body?.string().orEmpty()
        }
    }

    fun get(path: String): Pair<Int, String> =
        execute(Request.Builder().url(target(path))
            .header("Accept", "application/json").get().build())

    fun postForm(path: String, values: Map<String, String>): Pair<Int, String> {
        val body = FormBody.Builder().apply {
            values.forEach { (key, value) -> add(key, value) }
        }.build()
        return execute(Request.Builder().url(target(path))
            .header("Accept", "application/json").post(body).build())
    }

    fun putForm(path: String, values: Map<String, String>): Pair<Int, String> {
        val body = FormBody.Builder().apply {
            values.forEach { (key, value) -> add(key, value) }
        }.build()
        return execute(Request.Builder().url(target(path))
            .header("Accept", "application/json").put(body).build())
    }

    fun putJson(path: String, value: JSONObject): Pair<Int, String> {
        val body = value.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        return execute(Request.Builder().url(target(path))
            .header("Accept", "application/json").put(body).build())
    }

    fun postJson(path: String, value: JSONObject): Pair<Int, String> {
        val body = value.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
        return execute(Request.Builder().url(target(path))
            .header("Accept", "application/json").post(body).build())
    }

    fun delete(path: String): Pair<Int, String> =
        execute(Request.Builder().url(target(path))
            .header("Accept", "application/json").delete().build())

    fun postEmpty(path: String): Pair<Int, String> =
        execute(Request.Builder().url(target(path))
            .header("Accept", "application/json")
            .post(ByteArray(0).toRequestBody(null)).build())
}
