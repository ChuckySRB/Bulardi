package com.github.chuckysrb.bulardi.toolwindow.store

import java.util.concurrent.CopyOnWriteArrayList

class InMemoryStore(initial: AppState = AppState()) : Store {
    @Volatile private var state: AppState = initial
    private val listeners = CopyOnWriteArrayList<StateListener>()

    override fun get(): AppState = state

    override fun set(reducer: (AppState) -> AppState) {
        state = reducer(state)
        listeners.forEach { it.onState(state) }
    }

    override fun subscribe(listener: StateListener): () -> Unit {
        listeners.add(listener)
        listener.onState(state)
        return { listeners.remove(listener) }
    }
}
