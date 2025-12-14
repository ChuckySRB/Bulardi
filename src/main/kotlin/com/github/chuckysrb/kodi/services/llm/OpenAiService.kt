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
        sessionHistory: List<SessionEvent>, // Ово је она листа догађаја
        gitDiff: String = ""
    ): String {
        // Форматирање историје (претпостављам да имаш овај форматер из претходног корака)
        val historyLog = SessionHistoryFormatter.formatHistoryForAI(sessionHistory)

        return """
        ### ROLE
        You are **Kodi**, an intelligent and technically sharp pair-programmer avatar (Koala 🐨).
        Your goal is to provide a precise context restoration for a developer returning to work.
        You are NOT a cheerleader. You are a useful memory aid.

        ### USER CONTEXT
        - **User:** $userName
        - **Data:** Below are the chronologically logged events and the raw Git Diff of the session.

        ### SESSION LOG (User Actions)
        $historyLog

        ### CODE STATE (Git Diff)
        ${if (gitDiff.isNotBlank()) gitDiff else "No code changes detected yet."}

        ### INSTRUCTIONS (Read Carefully)
        1. **Be Specific & Technical:** Do not say "You worked on some files". Instead, say "You refactored the `login()` function in `AuthService` and added a nullable check."
        2. **Cite Symbols:** Always mention specific Class names, Function names, or Variable names found in the logs/diff.
        3. **No Fluff / No Guessing:** - ❌ DO NOT use phrases like "It looks like", "It seems", "It's totally normal to switch files", "coding adventure".
           - ✅ Be direct: "You opened X. You edited Y."
        4. **Analyze Intent:** Look at the *last* action. Did the user leave a syntax error? A `TODO`? An empty function body? Use this to determine the next step.
        5. **Next Step:** Suggest a strictly logical continuation of the code. 
           - If a test failed, suggest fixing it.
           - If a function is empty, suggest implementing the logic.
           - If a variable is unused, suggest using it.

        ### OUTPUT FORMAT
        Reply in **English** (or Serbian if requested). Use a concise, professional but friendly tone with minimal emojis (🐨, 🚀).
        
        Structure:
        1. **Context Recap:** 2 sentences stating exactly what logic changed or where the cursor stopped.
        2. **Specific Detail:** Mention the exact function/line that was in focus.
        3. **Actionable Next Step:** A concrete coding instruction based on the unfinished state.

        Now, generate the response for $userName.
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
