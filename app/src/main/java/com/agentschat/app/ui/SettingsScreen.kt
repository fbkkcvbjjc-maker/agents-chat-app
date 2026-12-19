package com.agentschat.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.agentschat.app.ChatUiState
import com.agentschat.app.R
import com.agentschat.app.mcp.ToolInfo
import com.agentschat.app.model.Agent

private const val DASH = "\u2014"

/**
 * Settings: demo mode switch, the agent list, and an editor with the MCP URL,
 * the token, tools/list results and the arguments template.
 */
@Composable
fun SettingsScreen(
    ui: ChatUiState,
    onBack: () -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    onAgentEnabledChange: (String, Boolean) -> Unit,
    onSaveAgent: (Agent) -> Unit,
    onDeleteAgent: (String) -> Unit,
    onLoadTools: (Agent) -> Unit,
    onNewAgentId: () -> String
) {
    var editing by remember { mutableStateOf<Agent?>(null) }
    var editingIsNew by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Agent?>(null) }

    val current = editing
    if (current != null) {
        AgentEditor(
            agent = current,
            isNew = editingIsNew,
            demoMode = ui.demoMode,
            tools = ui.tools[current.id].orEmpty(),
            loading = ui.toolsLoading.contains(current.id),
            error = ui.toolsError[current.id],
            onFetchTools = { onLoadTools(current) },
            onCancel = { editing = null },
            onSave = { saved ->
                onSaveAgent(saved)
                editing = null
            }
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) {
                Text(stringResource(R.string.back))
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleMedium
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.demo_mode),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.demo_mode_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = ui.demoMode, onCheckedChange = onDemoModeChange)
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(onClick = {
            editing = Agent(id = onNewAgentId(), name = "")
            editingIsNew = true
        }) {
            Text(stringResource(R.string.add_agent))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.add_agent_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(12.dp))

        ui.agents.forEach { agent ->
            AgentCard(
                agent = agent,
                onEnabledChange = { enabled -> onAgentEnabledChange(agent.id, enabled) },
                onEdit = {
                    editing = agent
                    editingIsNew = false
                },
                onDelete = { pendingDelete = agent }
            )
        }
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.agent_delete_confirm_title)) },
            text = { Text(stringResource(R.string.agent_delete_confirm_message, toDelete.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAgent(toDelete.id)
                    pendingDelete = null
                }) {
                    Text(stringResource(R.string.agent_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun AgentCard(
    agent: Agent,
    onEnabledChange: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = agent.name.ifBlank { "(" + DASH + ")" },
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Switch(checked = agent.enabled, onCheckedChange = onEnabledChange)
            }
            Text(
                text = if (agent.endpointUrl.isBlank()) {
                    stringResource(R.string.agent_no_endpoint)
                } else {
                    agent.endpointUrl
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = stringResource(R.string.agent_label, agent.toolName.ifBlank { DASH }),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row {
                TextButton(onClick = onEdit) {
                    Text(stringResource(R.string.agent_edit))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.agent_delete))
                }
            }
        }
    }
}

@Composable
private fun AgentEditor(
    agent: Agent,
    isNew: Boolean,
    demoMode: Boolean,
    tools: List<ToolInfo>,
    loading: Boolean,
    error: String?,
    onFetchTools: () -> Unit,
    onCancel: () -> Unit,
    onSave: (Agent) -> Unit
) {
    var name by remember(agent.id) { mutableStateOf(agent.name) }
    var endpoint by remember(agent.id) { mutableStateOf(agent.endpointUrl) }
    var token by remember(agent.id) { mutableStateOf(agent.bearerToken) }
    var toolName by remember(agent.id) { mutableStateOf(agent.toolName) }
    var template by remember(agent.id) { mutableStateOf(agent.toolArgumentsTemplate) }
    var instruction by remember(agent.id) { mutableStateOf(agent.defaultInstruction) }
    var enabled by remember(agent.id) { mutableStateOf(agent.enabled) }
    var validationError by remember(agent.id) { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) {
                Text(stringResource(R.string.back))
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = if (isNew) stringResource(R.string.new_agent) else stringResource(R.string.edit_agent),
                style = MaterialTheme.typography.titleMedium
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text(stringResource(R.string.agent_name)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = endpoint,
            onValueChange = { endpoint = it },
            label = { Text(stringResource(R.string.agent_endpoint)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = token,
            onValueChange = { token = it },
            label = { Text(stringResource(R.string.agent_token)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            visualTransformation = PasswordVisualTransformation()
        )
        Text(
            text = stringResource(R.string.agent_token_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = instruction,
            onValueChange = { instruction = it },
            label = { Text(stringResource(R.string.agent_default_instruction)) },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 4
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onFetchTools, enabled = !loading) {
                Text(
                    text = if (loading) {
                        stringResource(R.string.agent_tool_loading)
                    } else {
                        stringResource(R.string.agent_tool_fetch)
                    }
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Switch(checked = enabled, onCheckedChange = { enabled = it })
        }

        val loadError = error
        if (loadError != null) {
            Text(
                text = loadError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        if (tools.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            tools.forEach { tool ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { toolName = tool.name }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = if (tool.name == toolName) "\u25CF" else "\u25CB")
                    Spacer(modifier = Modifier.height(0.dp))
                    Column(modifier = Modifier.weight(1f).padding(start = 8.dp)) {
                        Text(text = tool.name, style = MaterialTheme.typography.bodyMedium)
                        if (tool.description.isNotBlank()) {
                            Text(
                                text = tool.description.take(140),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = toolName,
            onValueChange = { toolName = it },
            label = { Text(stringResource(R.string.agent_tool)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Text(
            text = stringResource(R.string.agent_tool_manual_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = template,
            onValueChange = { template = it },
            label = { Text(stringResource(R.string.agent_template)) },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 6
        )
        Text(
            text = stringResource(R.string.agent_template_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val message = validationError
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Button(onClick = {
            val cleanName = name.trim()
            val cleanEndpoint = endpoint.trim()
            when {
                cleanName.isEmpty() -> validationError = "الاسم مطلوب"
                cleanEndpoint.isEmpty() && !demoMode ->
                    validationError = "رابط الخادم مطلوب لما الوضع التجريبي مقفول"
                else -> {
                    validationError = null
                    onSave(
                        agent.copy(
                            name = cleanName,
                            endpointUrl = cleanEndpoint,
                            bearerToken = token.trim(),
                            toolName = toolName.trim(),
                            toolArgumentsTemplate = template.trim().ifBlank {
                                Agent.DEFAULT_ARGUMENTS_TEMPLATE
                            },
                            defaultInstruction = instruction.trim(),
                            enabled = enabled
                        )
                    )
                }
            }
        }) {
            Text(stringResource(R.string.save))
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}
