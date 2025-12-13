package com.github.chuckysrb.kodi.features.summary

import com.github.chuckysrb.kodi.services.llm.OpenAiService
import com.github.chuckysrb.kodi.toolwindow.store.Store

class SummaryController(
    private val store: Store,
    private val openAi: OpenAiService
) {
    // TODO: startSession(), endAndSummarize() later
}
