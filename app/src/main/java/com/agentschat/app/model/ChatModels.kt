package com.agentschat.app.model

import kotlinx.serialization.Serializable

/** One bubble in the conversation. */
@Serializable
data class ChatMessage(
    val id: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val isUser: Boolean,
    val isError: Boolean = false,
    val createdAt: Long = 0L
)

/** What is kept between launches. */
@Serializable
data class AppState(
    val agents: List<Agent> = emptyList(),
    val messages: List<ChatMessage> = emptyList(),
    val demoMode: Boolean = true,
    val version: Int = 1
)
