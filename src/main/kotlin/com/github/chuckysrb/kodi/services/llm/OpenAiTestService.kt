package com.github.chuckysrb.kodi.services.llm

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

class OpenAiTestService(
//    private val apiKey: String = System.getenv("OPENAI_API_KEY")
//        ?: error("Missing OPENAI_API_KEY env var"),
    private val apiKey: String = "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",
    private val model: String = "gpt-5-mini",
    private val http: HttpClient = HttpClient.newHttpClient(),
) {
    private val mapper = ObjectMapper()

    /**
     * Returns ONLY the assistant text (concatenated across any output_text chunks).
     */
    fun generateText(prompt: String): String {
        val raw = generateRaw(prompt)
        return extractOutputText(raw)
    }

    /**
     * Returns the raw JSON from /v1/responses (useful for debugging).
     */
    fun generateRaw(prompt: String): String {
        val bodyJson = buildRequestBody(prompt)

        val req = HttpRequest.newBuilder()
            .uri(URI.create("https://api.openai.com/v1/responses"))
            .header("Authorization", "Bearer $apiKey")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(bodyJson))
            .build()

        val resp = http.send(req, HttpResponse.BodyHandlers.ofString())

        if (resp.statusCode() !in 200..299) {
            throw RuntimeException("OpenAI API error HTTP ${resp.statusCode()}: ${resp.body()}")
        }

        return resp.body()
    }

    private fun buildRequestBody(prompt: String): String {
        val root: ObjectNode = mapper.createObjectNode()
        root.put("model", model)
        root.put("input", prompt)
        return mapper.writeValueAsString(root)
    }

    /**
     * Extracts all `output_text` text fragments from the Responses API JSON.
     * The API output is an array of items; assistant messages are items with content blocks. :contentReference[oaicite:2]{index=2}
     */
    private fun extractOutputText(rawJson: String): String {
        val root: JsonNode = mapper.readTree(rawJson)
        val output = root.get("output") ?: return ""

        val sb = StringBuilder()

        for (item in output) {
            // We only care about message items with content blocks
            val content = item.get("content") ?: continue
            for (block in content) {
                val type = block.get("type")?.asText()
                if (type == "output_text") {
                    val text = block.get("text")?.asText() ?: ""
                    sb.append(text)
                }
            }
        }

        return sb.toString().trim()
    }
}

fun main() {
    println("Smrdis----")
    val service = OpenAiTestService(model = "gpt-5-mini")
    val text = service.generateText("Tell me a few sentences about Abraham Lincoln.")
    println(text)
}