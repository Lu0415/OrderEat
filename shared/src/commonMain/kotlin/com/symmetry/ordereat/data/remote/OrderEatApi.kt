package com.symmetry.ordereat.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import io.ktor.http.withCharset
import io.ktor.utils.io.charsets.Charsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.io.IOException
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

data class ApiConfig(val scriptUrl: String, val token: String) {
    val isConfigured: Boolean get() = scriptUrl.isNotBlank() && token.isNotBlank()
}

/** 後端回 ok=false、或網路／格式錯誤 */
open class ApiException(message: String) : Exception(message)

/** Google 端暫時性錯誤，稍後重試通常就會好 */
class TransientApiException(message: String) : ApiException(message)

/**
 * Apps Script Web App 用戶端。
 * 回應統一為 { ok, data } / { ok, error }；HTTP 一律 200，所以要看 ok。
 * 請求會被 302 轉址到 googleusercontent，要改用 GET 取回結果。Ktor 對 POST 不會這樣做，
 * 所以 [client] 必須關掉自動轉址，由 [send] 處理。
 */
class OrderEatApi(
    private val client: HttpClient,
    private val json: Json,
    private val config: ApiConfig,
) {
    suspend fun bootstrap(): BootstrapDto = get("bootstrap", BootstrapDto.serializer())

    /** 開放中的團：團狀態＋整團明細（含插件跟單），只讀 */
    suspend fun getSessionLines(sessionId: String): SessionLinesDto =
        get("getSessionLines", SessionLinesDto.serializer(), mapOf("sessionId" to sessionId))

    /** 後端以 sessionId 覆蓋寫入，重送不會重複，所以可以自動重試 */
    suspend fun submitSession(payload: SubmitSessionPayload): SubmitResultDto =
        post("submitSession", SubmitSessionPayload.serializer(), payload, SubmitResultDto.serializer(), retryable = true)

    /** 整份名單覆寫，重送結果相同 */
    suspend fun syncMembers(payload: SyncMembersPayload): SyncMembersResultDto =
        post("syncMembers", SyncMembersPayload.serializer(), payload, SyncMembersResultDto.serializer(), retryable = true)

    /** 整團刪除；找不到也算成功，可重試 */
    suspend fun deleteSession(sessionId: String): DeleteSessionResultDto =
        post("deleteSession", DeleteSessionPayload.serializer(), DeleteSessionPayload(sessionId), DeleteSessionResultDto.serializer(), retryable = true)

    suspend fun uploadPhoto(payload: UploadPhotoPayload): UploadPhotoResultDto =
        post("uploadPhoto", UploadPhotoPayload.serializer(), payload, UploadPhotoResultDto.serializer())

    private suspend fun <T> get(
        action: String,
        resultSerializer: KSerializer<T>,
        params: Map<String, String> = emptyMap(),
    ): T {
        val url = baseUrl()
        // 讀取是安全的，Google 暫時性錯誤自動重試
        return retrying {
            execute(READ_TIMEOUT_MS, resultSerializer) {
                client.get(url) {
                    parameter("action", action)
                    parameter("token", config.token)
                    params.forEach { (k, v) -> parameter(k, v) }
                }
            }
        }
    }

    private suspend fun <P, T> post(
        action: String,
        payloadSerializer: KSerializer<P>,
        payload: P,
        resultSerializer: KSerializer<T>,
        retryable: Boolean = false,
    ): T {
        val body = buildJsonObject {
            put("token", config.token)
            put("action", action)
            put("payload", json.encodeToJsonElement(payloadSerializer, payload))
        }
        val url = baseUrl()
        val content = TextContent(
            json.encodeToString(JsonObject.serializer(), body),
            ContentType.Application.Json.withCharset(Charsets.UTF_8),
        )
        val request: suspend () -> HttpResponse = { client.post(url) { setBody(content) } }
        return if (retryable) {
            retrying { execute(WRITE_TIMEOUT_MS, resultSerializer, request) }
        } else {
            execute(PHOTO_TIMEOUT_MS, resultSerializer, request)
        }
    }

    /** 逾時、轉址後 404、排隊等鎖逾時等暫時性錯誤，稍等再試，最多 [MAX_ATTEMPTS] 次 */
    private suspend fun <T> retrying(block: suspend () -> T): T {
        repeat(MAX_ATTEMPTS - 1) { attempt ->
            try {
                return block()
            } catch (e: TransientApiException) {
                delay(RETRY_DELAY_MS * (attempt + 1))
            }
        }
        return block()
    }

    private fun baseUrl() = config.scriptUrl.takeIf { config.isConfigured }?.takeIf { it.startsWith("https://") }
        ?: throw ApiException("尚未設定後端網址或 Token（local.properties）")

    /** [timeoutMs] 是含轉址的整體時間 */
    private suspend fun <T> execute(
        timeoutMs: Long,
        resultSerializer: KSerializer<T>,
        request: suspend () -> HttpResponse,
    ): T =
        withContext(Dispatchers.Default) {
            val text = try {
                withTimeoutOrNull(timeoutMs) { send(request) }
            } catch (e: IOException) {
                if (e.isTimeout()) null else throw TransientApiException("無法連線：${e.safeMessage()}")
            } ?: throw TransientApiException("Google 回應太慢，請稍後再試")
            val envelope = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull()
                ?: throw ApiException("伺服器回應格式錯誤，請確認部署的存取權是「所有人」")
            val ok = envelope["ok"]?.jsonPrimitive?.booleanOrNull == true
            if (!ok) {
                val error = envelope["error"]?.jsonPrimitive?.contentOrNull ?: "未知錯誤"
                throw if (isTransientServerError(error)) TransientApiException("Google 忙碌中，請稍後再試（$error）") else ApiException(error)
            }
            try {
                json.decodeFromJsonElement(resultSerializer, envelope["data"] ?: JsonNull)
            } catch (e: IllegalArgumentException) {
                throw ApiException("資料格式不符：${e.message}")
            }
        }

    private suspend fun send(request: suspend () -> HttpResponse): String {
        var response = request()
        var redirects = 0
        while (response.status.value in REDIRECT_CODES && redirects++ < MAX_REDIRECTS) {
            val location = response.headers[HttpHeaders.Location] ?: break
            response = client.get(location)
        }
        val code = response.status.value
        if (code == 404 || code == 429 || code >= 500) {
            throw TransientApiException("Google 暫時沒有回應（HTTP $code），請稍後再試")
        }
        if (!response.status.isSuccess()) throw ApiException("伺服器錯誤（HTTP $code）")
        return response.bodyAsText()
    }

    private fun IOException.isTimeout() =
        this is HttpRequestTimeoutException || this is ConnectTimeoutException || this is SocketTimeoutException

    /** iOS 的錯誤訊息會帶完整網址（含 Token），不能顯示出來 */
    private fun IOException.safeMessage() = message?.takeUnless { "://" in it } ?: "網路錯誤"

    private companion object {
        val REDIRECT_CODES = setOf(301, 302, 303, 307, 308)
        const val MAX_REDIRECTS = 5
        const val RETRY_DELAY_MS = 1_000L
        const val MAX_ATTEMPTS = 3

        /**
         * Google 轉址那段偶爾會卡 30～60 秒（script 本身只跑 0.5 秒），卡住時重打通常幾秒就回來。
         * 所以可重試的請求設較短的整體逾時，逾時就換下一次，不要乾等。
         */
        const val READ_TIMEOUT_MS = 20_000L

        /** 送單要搶鎖寫入，給長一點 */
        const val WRITE_TIMEOUT_MS = 40_000L

        /** 照片不重試，上傳又慢 */
        const val PHOTO_TIMEOUT_MS = 180_000L

        /** Apps Script 的鎖等待逾時、服務逾時、呼叫太頻繁 */
        fun isTransientServerError(message: String): Boolean {
            val m = message.lowercase()
            return listOf("lock", "timed out", "timeout", "too many times", "temporarily").any { it in m }
        }
    }
}
