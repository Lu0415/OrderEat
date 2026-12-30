package com.symmetry.ordereat.data

import com.symmetry.ordereat.data.remote.ApiConfig
import com.symmetry.ordereat.data.remote.ApiException
import com.symmetry.ordereat.data.remote.OrderEatApi
import com.symmetry.ordereat.data.remote.TransientApiException
import com.symmetry.ordereat.data.repository.MemberRepositoryImpl
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondRedirect
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class OrderEatApiTest {

    private val requests = mutableListOf<HttpRequestData>()

    private fun api(handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData) = OrderEatApi(
        client = HttpClient(MockEngine { request -> requests += request; handler(request) }) { followRedirects = false },
        json = Json { ignoreUnknownKeys = true },
        config = ApiConfig("https://script.example/exec", "secret"),
    )

    @Test
    fun postFollowsRedirectWithGet() = runTest {
        val result = api { request ->
            if (request.url.host == "script.example") {
                respondRedirect("https://result.example/echo?key=a%2Bb")
            } else {
                respond("""{"ok":true,"data":{"sessionId":"s1","deletedLines":2}}""")
            }
        }.deleteSession("s1")

        assertEquals(2, result.deletedLines)
        assertEquals(listOf(HttpMethod.Post, HttpMethod.Get), requests.map { it.method })
        assertEquals("https://result.example/echo?key=a%2Bb", requests[1].url.toString())
        val sent = assertIs<TextContent>(requests[0].body).text
        assertTrue(""""action":"deleteSession"""" in sent && """"token":"secret"""" in sent)
    }

    @Test
    fun getSendsActionTokenAndParams() = runTest {
        api { respond("""{"ok":true,"data":{"session":{"sessionId":"s 1","status":"open"}}}""") }.getSessionLines("s 1")
        val params = requests.single().url.parameters
        assertEquals(listOf("getSessionLines", "secret", "s 1"), listOf(params["action"], params["token"], params["sessionId"]))
    }

    @Test
    fun retriesTemporaryErrorsUpToThreeTimes() = runTest {
        var calls = 0
        api { if (++calls < 3) respond("", HttpStatusCode.NotFound) else respond("""{"ok":true,"data":{}}""") }.bootstrap()
        assertEquals(3, calls)

        calls = 0
        assertFailsWith<TransientApiException> { api { calls++; respond("", HttpStatusCode.BadGateway) }.bootstrap() }
        assertEquals(3, calls)
    }

    @Test
    fun rejectedByBackendIsNotRetried() = runTest {
        val error = assertFailsWith<ApiException> { api { respond("""{"ok":false,"error":"token 錯誤"}""") }.bootstrap() }
        assertFalse(error is TransientApiException)
        assertEquals("token 錯誤", error.message)
        assertEquals(1, requests.size)
    }

    @Test
    fun networkErrorNeverShowsUrlOrToken() = runTest {
        val error = assertFailsWith<TransientApiException> {
            api { throw IOException("failed https://script.example/exec?token=secret") }.bootstrap()
        }
        assertEquals("無法連線：網路錯誤", error.message)
    }

    @Test
    fun memberTimeUsesTaipeiZone() {
        assertEquals("2026-01-01 00:05:09", MemberRepositoryImpl.formatTime(1767197109000))
    }
}
