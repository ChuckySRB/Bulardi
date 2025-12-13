package com.github.chuckysrb.kodi.services.llm


data class LlmRequest(
    val model: String,
    val userMessage: String
)

data class LlmResponse(
    val text: String
)