package com.agentschat.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.agentschat.app.ChatUiState
import com.agentschat.app.R
import com.agentschat.app.model.Agent
import com.agentschat.app.model.ChatMessage

/**
 * The chat: one input, one send button, a row of agents above it where each
 * agent can take its own instruction for the next message, and one bubble per
 * agent reply or per agent error.
 */
@Composable
fun ChatScreen(
    ui: ChatUiState,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onInstruction: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onClearChat: () -> Unit
) {
    var instructionAgentId by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(ui.messages.size) {
        if (ui.messages.isNotEmpty()) {
            listState.animateScrollToItem(ui.messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        HeaderBar(
            demoMode = ui.demoMode,
            onClearChat = { showClearDialog = true },
            onOpenSettings = onOpenSettings
        )

        AgentStrip(
            agents = ui.agents,
            instructions = ui.instructions,
            pendingAgents = ui.pendingAgents,
            onAgentClick = { agentId -> instructionAgentId = agentId }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (ui.messages.isEmpty()) {
                Text(
                    text = stringResource(R.string.empty_chat_hint),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    items(ui.messages, key = { it.id }) { message ->
                        MessageBubble(message)
                    }
                }
            }
        }

        InputBar(
            value = ui.input,
            onValueChange = onInputChange,
            canSend = ui.enabledAgents.isNotEmpty(),
            onSend = onSend
        )
    }

    val agentForInstruction = ui.agents.firstOrNull { it.id == instructionAgentId }
    if (agentForInstruction != null) {
        InstructionDialog(
            agent = agentForInstruction,
            current = ui.instructions[agentForInstruction.id].orEmpty(),
            onSave = { text ->
                onInstruction(agentForInstruction.id, text)
                instructionAgentId = null
            },
            onDismiss = { instructionAgentId = null }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(stringResource(R.string.clear_chat_confirm_title)) },
            text = { Text(stringResource(R.string.clear_chat_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    onClearChat()
                    showClearDialog = false
                }) {
                    Text(stringResource(R.string.confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun HeaderBar(
    demoMode: Boolean,
    onClearChat: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(tonalElevation = 3.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (demoMode) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.demo_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier
                        .background(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            TextButton(onClick = onClearChat) {
                Text(stringResource(R.string.clear_chat))
            }
            TextButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.settings))
            }
        }
    }
}

@Composable
private fun AgentStrip(
    agents: List<Agent>,
    instructions: Map<String, String>,
    pendingAgents: Set<String>,
    onAgentClick: (String) -> Unit
) {
    if (agents.isEmpty()) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.agents_row_hint),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        agents.forEach { agent ->
            val pending = pendingAgents.contains(agent.id)
            val hasInstruction = !instructions[agent.id].isNullOrBlank()
            val label = buildString {
                append(if (agent.enabled) "\u25CF " else "\u25CB ")
                append(agent.name)
                if (hasInstruction) append(" \u270E")
                if (pending) append(" \u2026")
            }
            val container = if (agent.enabled) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
            val content = if (agent.enabled) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            Box(
                modifier = Modifier
                    .background(color = container, shape = RoundedCornerShape(50))
                    .clickable { onAgentClick(agent.id) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = content
                )
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val bubbleColor = when {
        message.isUser -> MaterialTheme.colorScheme.primaryContainer
        message.isError -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val textColor = when {
        message.isUser -> MaterialTheme.colorScheme.onPrimaryContainer
        message.isError -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 320.dp)
                .background(color = bubbleColor, shape = RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            if (!message.isUser) {
                Text(
                    text = message.senderName,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (message.isError) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = textColor
            )
            if (message.isError) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.error_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun InputBar(
    value: String,
    onValueChange: (String) -> Unit,
    canSend: Boolean,
    onSend: () -> Unit
) {
    Surface(tonalElevation = 3.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            if (!canSend) {
                Text(
                    text = stringResource(R.string.no_agents_enabled),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = value,
                    onValueChange = onValueChange,
                    modifier = Modifier.weight(1f),
                    placeholder = { Text(stringResource(R.string.input_hint)) },
                    maxLines = 4
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onSend,
                    enabled = canSend && value.isNotBlank()
                ) {
                    Text(stringResource(R.string.send))
                }
            }
        }
    }
}

@Composable
private fun InstructionDialog(
    agent: Agent,
    current: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(agent.id) { mutableStateOf(current) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.instruction_dialog_title, agent.name)) },
        text = {
            Column {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text(stringResource(R.string.instruction_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 5
                )
                if (agent.defaultInstruction.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.instruction_default_prefix,
                            agent.defaultInstruction
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = { onSave("") }) {
                Text(stringResource(R.string.remove_instructions))
            }
        }
    )
}
