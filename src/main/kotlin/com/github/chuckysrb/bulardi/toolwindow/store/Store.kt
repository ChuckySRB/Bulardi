package com.github.chuckysrb.bulardi.toolwindow.store

fun interface StateListener {
    fun onState(state: AppState)
}

interface Store {
    fun get(): AppState
    fun set(reducer: (AppState) -> AppState)
    fun subscribe(listener: StateListener): () -> Unit
}
