package com.github.chuckysrb.bulardi.services

import com.intellij.openapi.components.*
import kotlinx.serialization.Serializable

@Service(Service.Level.PROJECT)
@State(
    name = "BulardiLastSessionState",
    storages = [Storage(StoragePathMacros.WORKSPACE_FILE)]
)
class LastSessionStateService : PersistentStateComponent<LastSessionStateService.State> {

    @Serializable
    data class ActiveLocation(
        val fileUrl: String = "",
        val caretOffset: Int = 0,
        val line: Int = 0,
        val column: Int = 0,
        val timestampMillis: Long = 0L
    )

    @Serializable
    data class TextChange(
        val fileUrl: String,
        val offset: Int,
        val oldLength: Int,
        val newLength: Int,
        val insertedPreview: String? = null,   // short preview of inserted text
        val contextPreview: String? = null,    // short preview around the change
        val timestampMillis: Long = System.currentTimeMillis()
    )

    @Serializable
    data class State(
        var lastActive: ActiveLocation? = null,
        val recentChanges: MutableList<TextChange> = mutableListOf()
    )

    private var myState = State()

    override fun getState(): State = myState

    override fun loadState(state: State) {
        myState = state
    }

    fun setLastActive(location: ActiveLocation) {
        myState.lastActive = location
    }

    fun addChange(change: TextChange, maxItems: Int = 30) {
        myState.recentChanges.add(change)
        while (myState.recentChanges.size > maxItems) {
            myState.recentChanges.removeAt(0)
        }
    }

    fun getLastActive(): ActiveLocation? = myState.lastActive

    fun getRecentChanges(limit: Int = 10): List<TextChange> =
        myState.recentChanges.takeLast(limit).reversed()
}
