package com.github.chuckysrb.bulardi.services.llm


import com.github.chuckysrb.bulardi.services.settings.ApiKeyStore
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

class OpenAiService(
    private val apiKeyStore: ApiKeyStore,
    private val http: HttpClient = HttpClient.newHttpClient(),
) {
    fun hasKey(): Boolean = resolveKey() != null

    fun chat(req: LlmRequest): LlmResponse {
        val key = resolveKey() ?: return LlmResponse("No API key set. Open Settings tab and paste it, or set OPENAI_API_KEY env var.")

        // Minimal JSON (hackathon scope). We keep parsing minimal too.
        val bodyJson = """
          {
            "model": "${escapeJson(req.model)}",
            "messages": [
              {"role": "user", "content": "${escapeJson(req.userMessage)}"}
            ]
          }
        """.trimIndent()

        val httpReq = HttpRequest.newBuilder()
            .uri(URI.create("https://api.openai.com/v1/chat/completions"))
            .header("Authorization", "Bearer $key")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(bodyJson))
            .build()

        val resp = http.send(httpReq, HttpResponse.BodyHandlers.ofString())
        if (resp.statusCode() !in 200..299) {
            return LlmResponse("OpenAI request failed (${resp.statusCode()}):\n${resp.body()}")
        }

        // Hackathon parsing: pull first "content":"...".
        val content = extractFirstContent(resp.body())
            ?: return LlmResponse("Got response but couldn't parse content.\nRaw:\n${resp.body()}")

        return LlmResponse(content)
    }

    private fun resolveKey(): String? =
        apiKeyStore.get() ?: System.getenv("OPENAI_API_KEY")?.trim()?.takeIf { it.isNotBlank() }

    private fun extractFirstContent(json: String): String? {
        // Extremely small/fragile parser; good enough for MVP.
        val marker = "\"content\":"
        val i = json.indexOf(marker)
        if (i < 0) return null
        val startQuote = json.indexOf('"', i + marker.length)
        if (startQuote < 0) return null
        val endQuote = findStringEnd(json, startQuote + 1) ?: return null
        return unescapeJson(json.substring(startQuote + 1, endQuote))
    }

    private fun findStringEnd(s: String, from: Int): Int? {
        var i = from
        var escaped = false
        while (i < s.length) {
            val c = s[i]
            if (escaped) {
                escaped = false
            } else {
                if (c == '\\') escaped = true
                else if (c == '"') return i
            }
            i++
        }
        return null
    }

    private fun escapeJson(s: String): String =
        s.replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t")

    private fun unescapeJson(s: String): String =
        s.replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
}
