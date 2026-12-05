package com.gnos.origin.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.gnos.origin.viewmodel.ChatViewModel

private sealed interface Screen {
    data object List : Screen
    data object Chat : Screen
    data object Settings : Screen
}

@Composable
fun GnosApp(viewModel: ChatViewModel, modifier: Modifier = Modifier) {
    var screen by remember { mutableStateOf<Screen>(Screen.List) }

    val conversations by viewModel.conversations.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val sending by viewModel.sending.collectAsState()
    val error by viewModel.error.collectAsState()
    val selectedId by viewModel.selectedId.collectAsState()

    when (screen) {
        Screen.List -> ChatListScreen(
            conversations = conversations,
            onOpen = { id -> viewModel.selectConversation(id); screen = Screen.Chat },
            onNew = { viewModel.newConversation(); screen = Screen.Chat },
            onSettings = { screen = Screen.Settings },
            onDelete = { id -> viewModel.deleteConversation(id) },
            modifier = modifier,
        )

        Screen.Chat -> ChatScreen(
            messages = messages,
            sending = sending,
            error = error,
            canDelete = selectedId != null,
            onSend = { viewModel.send(it) },
            onCancel = { viewModel.cancel() },
            onBack = { screen = Screen.List },
            onDelete = {
                selectedId?.let { viewModel.deleteConversation(it) }
                screen = Screen.List
            },
            modifier = modifier,
        )

        Screen.Settings -> SettingsScreen(
            baseUrl = settings.baseUrl,
            model = settings.model,
            onSave = { url, model ->
                viewModel.setBaseUrl(url)
                viewModel.setModel(model)
            },
            onBack = { screen = Screen.List },
            modifier = modifier,
        )
    }
}
