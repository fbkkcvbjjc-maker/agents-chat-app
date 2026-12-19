package com.agentschat.app.model

import kotlinx.serialization.Serializable

/**
 * One agent the user talks to.
 *
 * [bearerToken] is stored on the device only and is never written to the log:
 * [toString] is redacted on purpose.
 */
@Serializable
data class Agent(
    val id: String,
    val name: String,
    val endpointUrl: String = "",
    val bearerToken: String = "",
    val enabled: Boolean = true,
    val toolName: String = "",
    val toolArgumentsTemplate: String = DEFAULT_ARGUMENTS_TEMPLATE,
    val defaultInstruction: String = ""
) {
    val hasEndpoint: Boolean get() = endpointUrl.isNotBlank()

    override fun toString(): String =
        "Agent(id=$id, name=$name, endpoint=$endpointUrl, token=" +
            (if (bearerToken.isEmpty()) "none" else REDACTED) +
            ", enabled=$enabled, tool=$toolName)"

    companion object {
        const val DEFAULT_ARGUMENTS_TEMPLATE: String = "{\"message\": \"{{message}}\"}"
        const val REDACTED: String = "***"
    }
}
