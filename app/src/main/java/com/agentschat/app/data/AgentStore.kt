package com.agentschat.app.data

import android.content.Context
import android.content.SharedPreferences
import com.agentschat.app.model.Agent
import com.agentschat.app.model.AppState
import kotlinx.serialization.json.Json

/**
 * Local storage for agents, demo mode and the conversation.
 *
 * SharedPreferences + kotlinx.serialization JSON. No logging anywhere in this
 * class: the bearer tokens live here and must not end up in logcat.
 */
class AgentStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(): AppState {
        val raw = prefs.getString(KEY_STATE, null)
        if (raw.isNullOrBlank()) return emptyState()
        val state = try {
            json.decodeFromString(AppState.serializer(), raw)
        } catch (e: Exception) {
            return emptyState()
        }
        return if (state.agents.isEmpty()) state.copy(agents = defaultAgents()) else state
    }

    fun saveState(state: AppState) {
        val encoded = try {
            json.encodeToString(
                AppState.serializer(),
                state.copy(agents = state.agents, messages = state.messages.takeLast(MAX_STORED_MESSAGES))
            )
        } catch (e: Exception) {
            return
        }
        prefs.edit().putString(KEY_STATE, encoded).apply()
    }

    fun clearMessages() {
        val state = load()
        saveState(state.copy(messages = emptyList()))
    }

    fun emptyState(): AppState = AppState(agents = defaultAgents(), demoMode = true)

    /**
     * The three assistants the app is being built for. They start with no
     * endpoint, so the first run works in demo mode until the user adds one.
     */
    fun defaultAgents(): List<Agent> = listOf(
        Agent(id = "pally", name = "Pally"),
        Agent(id = "mews", name = "ميوس"),
        Agent(id = "instinct", name = "Instinct")
    )

    companion object {
        private const val PREFS_NAME = "agents_chat_state"
        private const val KEY_STATE = "state_json"
        private const val MAX_STORED_MESSAGES = 500
    }
}
