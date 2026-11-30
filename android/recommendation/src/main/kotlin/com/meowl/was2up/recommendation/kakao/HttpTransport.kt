package com.meowl.was2up.recommendation.kakao

import java.net.HttpURLConnection
import java.net.URL

data class HttpResponse(val status: Int, val body: String)

/** 블로킹 GET. 테스트에서는 가짜로 바꾸고, 앱에서는 [UrlConnectionTransport]를 쓴다. */
fun interface HttpTransport {
    fun get(url: String, headers: Map<String, String>): HttpResponse
}

/** Android(API 26+)와 JVM 모두에서 동작하는 `HttpURLConnection` 구현. */
class UrlConnectionTransport(
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 8_000,
) : HttpTransport {
    override fun get(url: String, headers: Map<String, String>): HttpResponse {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = connectTimeoutMs
            conn.readTimeout = readTimeoutMs
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return HttpResponse(status, body)
        } finally {
            conn.disconnect()
        }
    }
}
