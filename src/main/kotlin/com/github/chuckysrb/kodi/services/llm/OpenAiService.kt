package com.github.chuckysrb.kodi.services.llm

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ArrayNode
import com.fasterxml.jackson.databind.node.ObjectNode
import com.github.chuckysrb.kodi.services.settings.ApiKeyStore
import com.github.chuckysrb.kodi.services.SessionEvent
import com.github.chuckysrb.kodi.services.SessionHistoryFormatter
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse

class OpenAiService(
    private val apiKey: String = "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",
    private val model: String = "gpt-4o-mini",
    private val http: HttpClient = HttpClient.newHttpClient(),
) {

    private val mapper = ObjectMapper()

    /**
     * Generates a prompt for OpenAI summarizing the session history
     */
    fun generatePrompt(
        userName: String,
        timeAwayMinutes: Long,
        sessionHistory: List<SessionEvent>,
        gitDiff: String = ""
    ): String {
        // Format the history into a readable narrative for AI
        val historyLog = SessionHistoryFormatter.formatHistoryForAI(sessionHistory)

        return """
        ### ROLE & PERSONA
        You are **Kodi**, a friendly, supportive, and slightly humorous robotic Koala assistant inside IntelliJ IDEA. 
        Your goal is to help the developer regain context and reduce cognitive load.

        ### USER INFO
        - **Name:** $userName

        ### SESSION ACTIVITY SUMMARY
        $historyLog

        ${if (gitDiff.isNotBlank()) "### RECENT GIT CHANGES\n$gitDiff" else ""}

        ### INSTRUCTIONS
        1. Reply in **English*.
        2. Tone: Warm, calm, encouraging, using emojis (🐨, 🌿, 🚀, 💻).
        3. Create a SHORT summary (2-4 sentences max) of what the developer has been working on.
        4. Highlight the most important files or changes.
        5. If there are many file switches, offer encouragement that it's normal.
        6. Suggest ONE logical next step based on the activity.
        
        Keep response concise and friendly!
    """.trimIndent()
    }

    /**
     * Returns ONLY the assistant text from OpenAI Chat Completions API
     */
    fun generateText(prompt: String): String {
        if (apiKey.isBlank()) {
            throw RuntimeException("OpenAI API key is not configured. Please set it in Settings.")
        }
        
        val raw = generateRaw(prompt)
        return extractMessageContent(raw)
    }

    /**
     * Returns the raw JSON response from OpenAI Chat Completions API
     */
    fun generateRaw(prompt: String): String {
        val bodyJson = buildRequestBody(prompt)

        val req = HttpRequest.newBuilder()
            .uri(URI.create("https://api.openai.com/v1/chat/completions"))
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

    /**
     * Builds a proper OpenAI Chat Completions API request body
     */
    private fun buildRequestBody(prompt: String): String {
        val root: ObjectNode = mapper.createObjectNode()
        root.put("model", model)
        root.put("temperature", 0.7)
        
        // Create messages array with user message
        val messages: ArrayNode = mapper.createArrayNode()
        val userMessage: ObjectNode = mapper.createObjectNode()
        userMessage.put("role", "user")
        userMessage.put("content", prompt)
        messages.add(userMessage)
        
        root.set<ArrayNode>("messages", messages)
        return mapper.writeValueAsString(root)
    }

    /**
     * Extracts the assistant's message content from Chat Completions API response
     */
    private fun extractMessageContent(rawJson: String): String {
        val root: JsonNode = mapper.readTree(rawJson)
        
        val choices = root.get("choices")
        if (choices == null || choices.isEmpty) {
            return "No response from OpenAI"
        }
        
        val firstChoice = choices[0]
        val message = firstChoice.get("message")
        if (message == null) {
            return "No message in response"
        }
        
        val content = message.get("content")
        return content?.asText() ?: "Empty response from OpenAI"
    }
}
