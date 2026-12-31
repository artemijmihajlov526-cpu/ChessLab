package com.chesslab
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
internal object QwenChatClient {
    suspend fun send(trainer: String, fen: String, moves: List<String>, messages: List<Pair<String, String>>): String = withContext(Dispatchers.IO) {
        val endpoint = BuildConfig.QWEN_PROXY_URL.trim()
        val accessToken = BuildConfig.APP_ACCESS_TOKEN.trim()
        if (endpoint.isBlank() || accessToken.isBlank()) throw IOException("Облачный тренер ещё не настроен.")
        val history = JSONArray()
        messages.takeLast(8).forEach { (role, content) -> history.put(JSONObject().put("role", role).put("content", content.take(1200))) }
        val body = JSONObject().put("trainer", trainer).put("fen", fen).put("moves", JSONArray(moves.takeLast(80))).put("messages", history)
        val connection = URL(endpoint.removeSuffix("/") + "/chat").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10000
            connection.readTimeout = 30000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.setRequestProperty("x-chesslab-token", accessToken)
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseText = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val response = try { JSONObject(responseText) } catch (_: Exception) { JSONObject() }
            if (status !in 200..299) throw IOException(response.optString("message").ifBlank { "Сервер временно недоступен (HTTP $status)." })
            response.optString("reply").takeIf { it.isNotBlank() } ?: throw IOException("Тренер прислал пустой ответ.")
        } finally { connection.disconnect() }
    }
}
