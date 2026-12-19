package com.agentschat.app.mcp

import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/** An error worth showing to the user in the agent's own bubble. */
class McpException(message: String, cause: Throwable? = null) : Exception(message, cause)

data class ToolInfo(val name: String, val description: String)

/**
 * Very small MCP client: JSON-RPC 2.0 over streamable HTTP POST.
 *
 * - answers of type `application/json` and `text/event-stream` are both accepted
 *   (the response is the last JSON-RPC object carrying a `result` or an `error`)
 * - `initialize` runs once per endpoint before any other call, and the
 *   `Mcp-Session-Id` the server returns is sent back with every later request
 *
 * The bearer token is never logged and never included in an error message.
 */
class McpClient(private val timeoutSeconds: Long = 90L) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val ids = AtomicLong(1L)

    /** endpoint -> session id (empty string when the server keeps no session) */
    private val sessions = ConcurrentHashMap<String, String>()

    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
        .callTimeout(timeoutSeconds + 30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun initialize(endpointUrl: String, bearerToken: String): JsonObject {
        val params = buildJsonObject {
            put("protocolVersion", PROTOCOL_VERSION)
            putJsonObject("capabilities") {}
            putJsonObject("clientInfo") {
                put("name", "agents-chat")
                put("version", "0.1.0")
            }
        }
        val result = rpc(endpointUrl, bearerToken, "initialize", params)
        runCatching { notifyInitialized(endpointUrl, bearerToken) }
        return result
    }

    suspend fun listTools(endpointUrl: String, bearerToken: String): List<ToolInfo> {
        ensureInitialized(endpointUrl, bearerToken)
        val result = rpc(endpointUrl, bearerToken, "tools/list", null)
        val tools = result["tools"] as? JsonArray ?: return emptyList()
        return tools.mapNotNull { item ->
            val obj = item as? JsonObject ?: return@mapNotNull null
            val name = readString(obj["name"])
            if (name.isNullOrBlank()) return@mapNotNull null
            ToolInfo(name = name, description = readString(obj["description"]).orEmpty())
        }
    }

    suspend fun callTool(
        endpointUrl: String,
        bearerToken: String,
        toolName: String,
        argumentsJson: String
    ): String {
        if (toolName.isBlank()) {
            throw McpException("مفيش أداة مختارة للوكيل ده. اختارها من الإعدادات.")
        }
        ensureInitialized(endpointUrl, bearerToken)
        val params = buildJsonObject {
            put("name", toolName)
            put("arguments", parseArguments(argumentsJson))
        }
        val result = rpc(endpointUrl, bearerToken, "tools/call", params)
        return readToolText(result)
    }

    /** Drops the stored session, so the next call does a fresh `initialize`. */
    fun forgetSession(endpointUrl: String) {
        sessions.remove(endpointUrl.trim())
    }

    // ----------------------------------------------------------------- session

    private suspend fun ensureInitialized(endpointUrl: String, bearerToken: String) {
        val key = endpointUrl.trim()
        if (key.isEmpty()) {
            throw McpException("الوكيل ده مالوش رابط خادم. ضيفه من الإعدادات.")
        }
        if (sessions.containsKey(key)) return
        try {
            initialize(key, bearerToken)
            // Servers that keep no session never send the header; remember that
            // anyway so we do not run initialize before every single message.
            sessions.putIfAbsent(key, NO_SESSION)
        } catch (e: McpException) {
            // A server without initialize support still answers the real call,
            // and a real problem (bad token, wrong URL) is reported by that call.
        }
    }

    // ---------------------------------------------------------------- transport

    private suspend fun rpc(
        endpointUrl: String,
        bearerToken: String,
        method: String,
        params: JsonObject?
    ): JsonObject = withContext(Dispatchers.IO) {
        val id = ids.getAndIncrement()
        val payload = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", id)
            put("method", method)
            if (params != null) put("params", params)
        }
        execute(endpointUrl, bearerToken, payload.toString())
    }

    private fun notifyInitialized(endpointUrl: String, bearerToken: String) {
        val payload = buildJsonObject {
            put("jsonrpc", "2.0")
            put("method", "notifications/initialized")
        }
        val request = buildRequest(endpointUrl, bearerToken, payload.toString())
        http.newCall(request).execute().use { }
    }

    private fun buildRequest(endpointUrl: String, bearerToken: String, body: String): Request {
        val url = endpointUrl.trim()
        if (url.isEmpty()) throw McpException("الوكيل ده مالوش رابط خادم. ضيفه من الإعدادات.")
        val builder = try {
            Request.Builder().url(url)
        } catch (e: IllegalArgumentException) {
            throw McpException("رابط الخادم غير صالح: $url", e)
        }
        return builder
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json, text/event-stream")
            .apply {
                val token = bearerToken.trim()
                if (token.isNotEmpty()) header("Authorization", "Bearer $token")
                val session = sessions[url]
                if (!session.isNullOrEmpty()) header(SESSION_HEADER, session)
            }
            .build()
    }

    private fun execute(endpointUrl: String, bearerToken: String, body: String): JsonObject {
        val key = endpointUrl.trim()
        val request = buildRequest(key, bearerToken, body)
        return try {
            http.newCall(request).execute().use { response ->
                val sessionId = response.header(SESSION_HEADER)
                if (!sessionId.isNullOrBlank()) sessions[key] = sessionId

                val contentType = response.header("Content-Type").orEmpty()
                val isEventStream = contentType.contains("text/event-stream", ignoreCase = true)
                val raw = try {
                    response.body?.string().orEmpty()
                } catch (e: IOException) {
                    throw McpException("تعذر قراءة رد الخادم: ${e.message}", e)
                }
                if (!response.isSuccessful) {
                    val snippet = raw.trim().take(300)
                    val suffix = if (snippet.isEmpty()) "" else ": $snippet"
                    throw McpException("الخادم رجّع HTTP ${response.code}$suffix")
                }
                val element = if (isEventStream) parseEventStream(raw) else parseJsonBody(raw)
                readResult(element)
            }
        } catch (e: IOException) {
            throw McpException("تعذر الاتصال بالخادم: ${e.message ?: e.javaClass.simpleName}", e)
        }
    }

    // ------------------------------------------------------------------ parsing

    private fun parseJsonBody(raw: String): JsonElement {
        val text = raw.trim()
        if (text.isEmpty()) throw McpException("الخادم رجّع رد فاضي")
        val element = try {
            json.parseToJsonElement(text)
        } catch (e: Exception) {
            throw McpException("رد الخادم مش JSON صالح: ${text.take(200)}", e)
        }
        return when (element) {
            is JsonArray -> element.lastOrNull() ?: throw McpException("رد الخادم فاضي")
            else -> element
        }
    }

    private fun parseEventStream(raw: String): JsonElement {
        val candidates = ArrayList<JsonElement>()
        val data = StringBuilder()

        fun flush() {
            val text = data.toString().trim()
            data.setLength(0)
            if (text.isEmpty() || text == "[DONE]") return
            val parsed = runCatching { json.parseToJsonElement(text) }.getOrNull() ?: return
            val obj = parsed as? JsonObject ?: return
            if (obj["result"] != null || obj["error"] != null) candidates.add(obj)
        }

        for (line in raw.lineSequence()) {
            when {
                line.startsWith("data:") -> {
                    if (data.isNotEmpty()) data.append('\n')
                    data.append(line.removePrefix("data:").trimStart())
                }

                line.isBlank() -> flush()
            }
        }
        flush()
        return candidates.lastOrNull()
            ?: throw McpException("مفيش رد JSON-RPC في الـ event stream")
    }

    private fun readResult(element: JsonElement): JsonObject {
        val obj = element as? JsonObject ?: throw McpException("شكل رد الخادم غير متوقع")
        val error = obj["error"]
        if (error != null && error !is JsonNull) {
            throw McpException("خطأ من الخادم: ${describeError(error)}")
        }
        return obj["result"] as? JsonObject ?: throw McpException("رد الخادم مفيهوش result")
    }

    private fun describeError(error: JsonElement): String {
        val obj = error as? JsonObject ?: return error.toString().take(200)
        val message = readString(obj["message"])
        val code = readString(obj["code"])
        val parts = listOfNotNull(message, code?.let { "($it)" })
        return if (parts.isEmpty()) error.toString().take(200) else parts.joinToString(" ")
    }

    private fun parseArguments(argumentsJson: String): JsonObject {
        val text = argumentsJson.trim()
        if (text.isEmpty()) return JsonObject(emptyMap<String, JsonElement>())
        val element = try {
            json.parseToJsonElement(text)
        } catch (e: Exception) {
            throw McpException("قالب الـ arguments مش JSON صالح: ${text.take(200)}", e)
        }
        return element as? JsonObject
            ?: throw McpException("قالب الـ arguments لازم يكون JSON object")
    }

    private fun readToolText(result: JsonObject): String {
        val content = result["content"]
        if (content is JsonArray) {
            val parts = content.mapNotNull { item ->
                val obj = item as? JsonObject ?: return@mapNotNull null
                val type = readString(obj["type"])
                if (type != null && type != "text") return@mapNotNull null
                readString(obj["text"])
            }.filter { it.isNotBlank() }
            if (parts.isNotEmpty()) return parts.joinToString("\n\n")
        }
        val isError = readString(result["isError"])
        if (isError == "true") {
            throw McpException("الأداة رجّعت خطأ: " + result.toString().take(300))
        }
        val fallback = result.toString()
        return if (fallback.isBlank()) "(رد فاضي)" else fallback
    }

    private fun readString(element: JsonElement?): String? {
        if (element == null || element is JsonNull) return null
        return runCatching { element.jsonPrimitive.content }.getOrNull()
    }

    companion object {
        const val PROTOCOL_VERSION = "2024-11-05"
        const val SESSION_HEADER = "Mcp-Session-Id"
        private const val NO_SESSION = ""
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
