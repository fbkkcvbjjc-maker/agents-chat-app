package com.agentschat.app.data

import com.agentschat.app.model.Agent

/** One ready-to-send request for one agent. */
data class AgentRequest(
    val agentId: String,
    val agentName: String,
    val endpointUrl: String,
    val bearerToken: String,
    val toolName: String,
    val argumentsJson: String,
    val instruction: String
)

/**
 * Routing rules, kept free of Android so they can be unit tested.
 *
 * - the user's message goes to every enabled agent exactly once
 * - an instruction for one agent goes into that agent's request only
 * - with no instruction for the message, the agent's own default applies
 */
object ChatRouter {

    const val MESSAGE_PLACEHOLDER = "{{message}}"
    const val INSTRUCTION_PLACEHOLDER = "{{instruction}}"

    fun enabledAgents(agents: List<Agent>): List<Agent> = agents.filter { it.enabled }

    fun buildRequests(
        message: String,
        agents: List<Agent>,
        perAgentInstructions: Map<String, String>
    ): List<AgentRequest> = enabledAgents(agents).map { agent ->
        val perMessage = perAgentInstructions[agent.id]?.trim().orEmpty()
        val instruction = if (perMessage.isNotEmpty()) perMessage else agent.defaultInstruction.trim()
        val template = agent.toolArgumentsTemplate.ifBlank { Agent.DEFAULT_ARGUMENTS_TEMPLATE }
        AgentRequest(
            agentId = agent.id,
            agentName = agent.name,
            endpointUrl = agent.endpointUrl.trim(),
            bearerToken = agent.bearerToken.trim(),
            toolName = agent.toolName.trim(),
            argumentsJson = renderArguments(template, message, instruction),
            instruction = instruction
        )
    }

    /**
     * Fills the template. When the template has nowhere to put the instruction
     * and there is one, it is appended to the message so it still reaches that
     * agent and only that agent.
     */
    fun renderArguments(template: String, message: String, instruction: String): String {
        val hasInstructionSlot = template.contains(INSTRUCTION_PLACEHOLDER)
        val effectiveMessage = if (instruction.isNotEmpty() && !hasInstructionSlot) {
            message.trimEnd() + "\n\n" + instruction
        } else {
            message
        }
        return template
            .replace(MESSAGE_PLACEHOLDER, escapeJson(effectiveMessage))
            .replace(INSTRUCTION_PLACEHOLDER, escapeJson(instruction))
    }

    fun escapeJson(value: String): String {
        val out = StringBuilder(value.length + 8)
        for (ch in value) {
            when (ch) {
                '\\' -> out.append("\\\\")
                '"' -> out.append("\\\"")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                '\b' -> out.append("\\b")
                else -> if (ch < ' ') {
                    out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                } else {
                    out.append(ch)
                }
            }
        }
        return out.toString()
    }
}
