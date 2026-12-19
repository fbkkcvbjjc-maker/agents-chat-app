package com.agentschat.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.agentschat.app.ui.ChatScreen
import com.agentschat.app.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private val viewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AgentsChatTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        AppRoot(viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRoot(viewModel: ChatViewModel) {
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val ui by viewModel.ui.collectAsState()

    if (showSettings) {
        SettingsScreen(
            ui = ui,
            onBack = { showSettings = false },
            onDemoModeChange = { enabled -> viewModel.setDemoMode(enabled) },
            onAgentEnabledChange = { agentId, enabled -> viewModel.setAgentEnabled(agentId, enabled) },
            onSaveAgent = { agent -> viewModel.upsertAgent(agent) },
            onDeleteAgent = { agentId -> viewModel.deleteAgent(agentId) },
            onLoadTools = { agent -> viewModel.loadTools(agent) },
            onNewAgentId = { viewModel.newAgentId() }
        )
    } else {
        ChatScreen(
            ui = ui,
            onInputChange = { text -> viewModel.onInputChange(text) },
            onSend = { viewModel.send(ui.input) },
            onInstruction = { agentId, instruction -> viewModel.setInstruction(agentId, instruction) },
            onOpenSettings = { showSettings = true },
            onClearChat = { viewModel.clearChat() }
        )
    }
}
