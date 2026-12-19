package com.agentschat.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.agentschat.app.data.AgentRequest
import com.agentschat.app.data.AgentStore
import com.agentschat.app.data.ChatRouter
import com.agentschat.app.mcp.McpClient
import com.agentschat.app.mcp.McpException
import com.agentschat.app.mcp.ToolInfo
import com.agentschat.app.model.Agent
import com.agentschat.app.model.AppState
import com.agentschat.app.model.ChatMessage
import java.util.UUID
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatUiState(
    val agents: List<Agent> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val demoMode: Boolean = true,
    val input: String = "",
    val instructions: Map<String, String> = emptyMap(),
    val pendingAgents: Set<String> = emptySet(),
    val tools: Map<String, List<ToolInfo>> = emptyMap(),
    val toolsLoading: Set<String> = emptySet(),
    val toolsError: Map<String, String> = emptyMap()
) {
    val enabledAgents: List<Agent> get() = agents.filter { it.enabled }
}

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val store = AgentStore(application)
    private val mcp = McpClient()
    private val persistLock = Any()

    private val _ui = MutableStateFlow(ChatUiState())
    val ui: StateFlow<ChatUiState> = _ui.asStateFlow()

    init {
        val saved = store.load()
        _ui.value = ChatUiState(
            agents = saved.agents,
            messages = saved.messages,
            demoMode = saved.demoMode
        )
    }

    // ------------------------------------------------------------------- input

    fun onInputChange(text: String) {
        _ui.update { it.copy(input = text) }
    }

    fun setInstruction(agentId: String, instruction: String) {
        _ui.update { state ->
            val map = state.instructions.toMutableMap()
            val clean = instruction.trim()
            if (clean.isEmpty()) map.remove(agentId) else map[agentId] = clean
            state.copy(instructions = map)
        }
    }

    fun clearInstructions() {
        _ui.update { it.copy(instructions = emptyMap()) }
    }

    // -------------------------------------------------------------------- send

    /**
     * Sends [text] to every enabled agent at the same time.
     *
     * [perAgentInstructions] applies to this one message only, and an entry
     * reaches its own agent only. Every reply and every failure becomes its own
     * bubble, and one agent failing never stops the others.
     */
    fun send(text: String, perAgentInstructions: Map<String, String>? = null) {
        val message = text.trim()
        if (message.isEmpty()) return

        val snapshot = _ui.value
        val instructions = perAgentInstructions ?: snapshot.instructions
        val requests = ChatRouter.buildRequests(message, snapshot.agents, instructions)
        val userMessage = ChatMessage(
            id = UUID.randomUUID().toString(),
            senderId = USER_ID,
            senderName = USER_ID,
            text = message,
            isUser = true,
            createdAt = System.currentTimeMillis()
        )

        _ui.update { state ->
            state.copy(
                messages = (state.messages + userMessage).takeLast(MAX_MESSAGES),
                input = "",
                instructions = emptyMap(),
                pendingAgents = requests.map { it.agentId }.toSet()
            )
        }
        persist()

        if (requests.isEmpty()) return
        val demo = snapshot.demoMode

        viewModelScope.launch {
            coroutineScope {
                requests.forEach { request ->
                    launch { deliver(request, demo) }
                }
            }
        }
    }

    private suspend fun deliver(request: AgentRequest, demo: Boolean) {
        val reply = if (demo) {
            delay(DEMO_REPLY_DELAY_MS)
            ChatMessage(
                id = UUID.randomUUID().toString(),
                senderId = request.agentId,
                senderName = request.agentName,
                text = demoReply(request),
                isUser = false,
                createdAt = System.currentTimeMillis()
            )
        } else {
            try {
                val answer = mcp.callTool(
                    endpointUrl = request.endpointUrl,
                    bearerToken = request.bearerToken,
                    toolName = request.toolName,
                    argumentsJson = request.argumentsJson
                )
                replyMessage(request, answer.ifBlank { "(رد فاضي)" }, isError = false)
            } catch (e: McpException) {
                replyMessage(request, e.message ?: "خطأ غير معروف", isError = true)
            } catch (e: Exception) {
                replyMessage(
                    request,
                    "خطأ غير متوقع: ${e.message ?: e.javaClass.simpleName}",
                    isError = true
                )
            }
        }
        _ui.update { state ->
            state.copy(
                messages = (state.messages + reply).takeLast(MAX_MESSAGES),
                pendingAgents = state.pendingAgents - request.agentId
            )
        }
        persist()
    }

    private fun replyMessage(request: AgentRequest, text: String, isError: Boolean) = ChatMessage(
        id = UUID.randomUUID().toString(),
        senderId = request.agentId,
        senderName = request.agentName,
        text = text,
        isUser = false,
        isError = isError,
        createdAt = System.currentTimeMillis()
    )

    private fun demoReply(request: AgentRequest): String {
        val builder = StringBuilder()
        builder.append("رد تجريبي من ").append(request.agentName).append('\n')
        builder.append("الأداة: ").append(request.toolName.ifBlank { "—" })
        if (request.instruction.isNotEmpty()) {
            builder.append("\nتعليمات وصلت لهذا الوكيل فقط: ").append(request.instruction)
        }
        builder.append("\nالطلب: ").append(request.argumentsJson)
        return builder.toString()
    }

    // ------------------------------------------------------------------ agents

    fun upsertAgent(agent: Agent) {
        _ui.update { state ->
            val exists = state.agents.any { it.id == agent.id }
            val agents = if (exists) {
                state.agents.map { if (it.id == agent.id) agent else it }
            } else {
                state.agents + agent
            }
            state.copy(agents = agents)
        }
        persist()
    }

    fun deleteAgent(agentId: String) {
        _ui.update { state ->
            state.copy(
                agents = state.agents.filterNot { it.id == agentId },
                instructions = state.instructions - agentId,
                tools = state.tools - agentId,
                toolsError = state.toolsError - agentId
            )
        }
        persist()
    }

    fun setAgentEnabled(agentId: String, enabled: Boolean) {
        _ui.update { state ->
            state.copy(agents = state.agents.map { if (it.id == agentId) it.copy(enabled = enabled) else it })
        }
        persist()
    }

    fun setDemoMode(enabled: Boolean) {
        _ui.update { it.copy(demoMode = enabled) }
        persist()
    }

    fun clearChat() {
        _ui.update { it.copy(messages = emptyList(), pendingAgents = emptySet()) }
        persist()
    }

    fun newAgentId(): String = UUID.randomUUID().toString()

    // ------------------------------------------------------------------- tools

    fun loadTools(agent: Agent) {
        if (agent.endpointUrl.isBlank()) {
            _ui.update {
                it.copy(toolsError = it.toolsError + (agent.id to "الوكيل ده مالوش رابط خادم"))
            }
            return
        }
        _ui.update {
            it.copy(
                toolsLoading = it.toolsLoading + agent.id,
                toolsError = it.toolsError - agent.id
            )
        }
        viewModelScope.launch {
            try {
                val tools = mcp.listTools(agent.endpointUrl, agent.bearerToken)
                _ui.update { state ->
                    state.copy(
                        toolsLoading = state.toolsLoading - agent.id,
                        tools = state.tools + (agent.id to tools),
                        toolsError = if (tools.isEmpty()) {
                            state.toolsError + (agent.id to "الخادم رجّع قائمة أدوات فاضية")
                        } else {
                            state.toolsError - agent.id
                        }
                    )
                }
            } catch (e: McpException) {
                _ui.update {
                    it.copy(
                        toolsLoading = it.toolsLoading - agent.id,
                        toolsError = it.toolsError + (agent.id to (e.message ?: "خطأ غير معروف"))
                    )
                }
            } catch (e: Exception) {
                _ui.update {
                    it.copy(
                        toolsLoading = it.toolsLoading - agent.id,
                        toolsError = it.toolsError + (agent.id to (e.message ?: "خطأ غير متوقع"))
                    )
                }
            }
        }
    }

    // ----------------------------------------------------------------- storage

    private fun persist() {
        val state = _ui.value
        synchronized(persistLock) {
            store.saveState(
                AppState(
                    agents = state.agents,
                    messages = state.messages,
                    demoMode = state.demoMode
                )
            )
        }
    }

    companion object {
        const val USER_ID = "user"
        private const val MAX_MESSAGES = 500
        private const val DEMO_REPLY_DELAY_MS = 500L
    }
}
