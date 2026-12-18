package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

data class GeminiChatTurn(
    val role: String,
    val text: String,
)

class GeminiApiException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)

object GeminiApiClient {

    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 35_000

    suspend fun streamChatCompletion(
        apiKey: String,
        modelName: String,
        thinkingLevel: String,
        systemInstruction: String,
        history: List<GeminiChatTurn>,
        userPrompt: String,
        onPartialText: (String) -> Unit,
    ): String = withContext(Dispatchers.IO) {
        val url = URL("$BASE_URL/$modelName:streamGenerateContent?alt=sse")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            doInput = true
            useCaches = false
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
            if (cause != null) {
                try {
                    connection.disconnect()
                } catch (_: Exception) {
                    // Best-effort abort for blocked socket reads on timeout/cancel
                }
            }
        }

        try {
            val requestBody = buildRequestBody(
                systemInstruction = systemInstruction,
                history = history,
                userPrompt = userPrompt,
                thinkingLevel = thinkingLevel,
            )

            OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                val errorRaw = connection.errorStream?.let { stream ->
                    BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
                }.orEmpty()
                val parsedMessage = parseErrorMessage(errorRaw)
                    ?: "Gemini API request failed with HTTP $code."
                throw GeminiApiException(statusCode = code, message = parsedMessage)
            }

            val fullBuffer = StringBuilder()
            BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue

                    val chunkText = extractTextFromSsePayload(data)
                    if (chunkText.isNotEmpty()) {
                        fullBuffer.append(chunkText)
                        withContext(Dispatchers.Main.immediate) {
                            onPartialText(fullBuffer.toString())
                        }
                    }
                }
            }

            fullBuffer.toString()
        } finally {
            cancelHandle.dispose()
            try {
                connection.disconnect()
            } catch (_: Exception) {
                // Ignore disconnect errors during cleanup
            }
        }
    }

    internal fun buildRequestBody(
        systemInstruction: String,
        history: List<GeminiChatTurn>,
        userPrompt: String,
        thinkingLevel: String,
    ): JSONObject {
        val contents = JSONArray()
        history.forEach { turn ->
            contents.put(
                JSONObject()
                    .put("role", turn.role)
                    .put("parts", JSONArray().put(JSONObject().put("text", turn.text)))
            )
        }
        contents.put(
            JSONObject()
                .put("role", "user")
                .put("parts", JSONArray().put(JSONObject().put("text", userPrompt)))
        )

        return JSONObject()
            .put(
                "systemInstruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction)))
            )
            .put("contents", contents)
            .put(
                "generationConfig",
                JSONObject().put(
                    "thinkingConfig",
                    JSONObject().put("thinkingLevel", thinkingLevel)
                )
            )
    }

    internal fun extractTextFromSsePayload(jsonLine: String): String {
        return try {
            val root = JSONObject(jsonLine)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return ""
            val parts = content.optJSONArray("parts") ?: return ""
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val text = part.optString("text", "")
                if (text.isNotEmpty()) sb.append(text)
            }
            sb.toString()
        } catch (_: Exception) {
            ""
        }
    }

    internal fun parseErrorMessage(rawError: String): String? {
        if (rawError.isBlank()) return null
        return try {
            val root = JSONObject(rawError)
            root.optJSONObject("error")?.optString("message")?.takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            rawError.trim().take(240).takeIf { it.isNotBlank() }
        }
    }
}
