package com.github.chuckysrb.bulardi.features.summary

import com.github.chuckysrb.bulardi.services.llm.OpenAiService
import com.github.chuckysrb.bulardi.toolwindow.store.Store

class SummaryController(
    private val store: Store,
    private val openAi: OpenAiService
) {
    // TODO: startSession(), endAndSummarize() later
}
