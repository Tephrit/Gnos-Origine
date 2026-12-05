package com.gnos.origin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gnos.origin.viewmodel.ChatViewModel

private enum class Pane { LIST, CHAT, SETTINGS }

@Composable
fun GnosApp(viewModel: ChatViewModel, modifier: Modifier = Modifier) {
    var pane by remember { mutableStateOf(Pane.LIST) }

    val conversations by viewModel.conversations.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val sending by viewModel.sending.collectAsState()
    val error by viewModel.error.collectAsState()
    val selectedId by viewModel.selectedId.collectAsState()
    val testResult by viewModel.testResult.collectAsState()
    val draft by viewModel.draft.collectAsState()

    val conversationPane: @Composable (Modifier) -> Unit = { paneModifier ->
        ConversationPane(
            conversations = conversations,
            onOpen = { viewModel.selectConversation(it); pane = Pane.CHAT },
            onNew = { viewModel.newConversation(); pane = Pane.CHAT },
            onSettings = { pane = Pane.SETTINGS },
            onDelete = { viewModel.deleteConversation(it) },
            modifier = paneModifier,
        )
    }

    val chatPane: @Composable (Modifier) -> Unit = { paneModifier ->
        ChatScreen(
            messages = messages,
            sending = sending,
            error = error,
            canDelete = selectedId != null,
            showBack = true,
            onSend = { viewModel.send(it) },
            onCancel = { viewModel.cancel() },
            onBack = { pane = Pane.LIST },
            onDelete = {
                selectedId?.let { viewModel.deleteConversation(it) }
                pane = Pane.LIST
            },
            draft = draft,
            onDraftConsumed = { viewModel.consumeDraft() },
            onRetry = { viewModel.retryFrom(it) },
            onDeleteMessage = { viewModel.deleteMessage(it) },
            modifier = paneModifier,
        )
    }

    val settingsPane: @Composable (Modifier) -> Unit = { paneModifier ->
        SettingsScreen(
            baseUrl = settings.baseUrl,
            model = settings.model,
            apiKey = settings.apiKey,
            testResult = testResult,
            showBack = true,
            onSave = { url, model, key -> viewModel.saveSettings(url, model, key) },
            onTest = { viewModel.testConnection() },
            onBack = { pane = Pane.LIST },
            modifier = paneModifier,
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        if (wide) {
            Row {
                conversationPane(Modifier.width(300.dp).fillMaxHeight())
                Box(
                    Modifier
                        .fillMaxHeight()
                        .width(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
                when (pane) {
                    Pane.CHAT -> chatPane(Modifier.weight(1f).fillMaxHeight())
                    Pane.SETTINGS -> settingsPane(Modifier.weight(1f).fillMaxHeight())
                    Pane.LIST -> Box(
                        Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Sélectionnez ou créez une conversation.")
                    }
                }
            }
        } else {
            when (pane) {
                Pane.LIST -> conversationPane(Modifier.fillMaxSize())
                Pane.CHAT -> chatPane(Modifier.fillMaxSize())
                Pane.SETTINGS -> settingsPane(Modifier.fillMaxSize())
            }
        }
    }
}
