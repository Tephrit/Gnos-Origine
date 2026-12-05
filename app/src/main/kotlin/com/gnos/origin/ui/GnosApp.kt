package com.gnos.origin.ui

import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.gnos.origin.viewmodel.ChatViewModel
import kotlinx.coroutines.launch

private enum class Pane { HOME, CHAT, SETTINGS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GnosApp(viewModel: ChatViewModel, modifier: Modifier = Modifier) {
    var pane by remember { mutableStateOf(Pane.HOME) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    val conversations by viewModel.conversations.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val messages by viewModel.messages.collectAsState()
    val sending by viewModel.sending.collectAsState()
    val error by viewModel.error.collectAsState()
    val selectedId by viewModel.selectedId.collectAsState()
    val testResult by viewModel.testResult.collectAsState()
    val draft by viewModel.draft.collectAsState()

    LaunchedEffect(selectedId) {
        if (selectedId != null && pane == Pane.HOME) pane = Pane.CHAT
    }

    val openDrawer: () -> Unit = { scope.launch { drawerState.open() } }

    ModalNavigationDrawer(
        modifier = modifier,
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                DrawerContent(
                    conversations = conversations,
                    onOpen = { id ->
                        viewModel.selectConversation(id)
                        pane = Pane.CHAT
                        scope.launch { drawerState.close() }
                    },
                    onNew = {
                        viewModel.newConversation()
                        pane = Pane.HOME
                        scope.launch { drawerState.close() }
                    },
                    onSettings = {
                        pane = Pane.SETTINGS
                        scope.launch { drawerState.close() }
                    },
                    onArtifacts = {
                        pane = Pane.CHAT
                        scope.launch { drawerState.close() }
                    },
                )
            }
        },
    ) {
        when (pane) {
            Pane.HOME -> HomeScreen(
                draft = draft,
                sending = sending,
                onDraftChange = {},
                onSend = { viewModel.send(it) },
                onOpenDrawer = openDrawer,
            )

            Pane.CHAT -> ChatScreen(
                messages = messages,
                sending = sending,
                error = error,
                canDelete = selectedId != null,
                showBack = false,
                title = conversations.firstOrNull { it.id == selectedId }?.title ?: "Conversation",
                draft = draft,
                onDraftConsumed = { viewModel.consumeDraft() },
                onSend = { viewModel.send(it) },
                onCancel = { viewModel.cancel() },
                onBack = openDrawer,
                onDelete = {
                    selectedId?.let { viewModel.deleteConversation(it) }
                    pane = Pane.HOME
                },
                onRetry = { viewModel.retryFrom(it) },
                onDeleteMessage = { viewModel.deleteMessage(it) },
                onOpenDrawer = openDrawer,
            )

            Pane.SETTINGS -> SettingsScreen(
                baseUrl = settings.baseUrl,
                model = settings.model,
                apiKey = settings.apiKey,
                testResult = testResult,
                showBack = true,
                onSave = { url, model, key -> viewModel.saveSettings(url, model, key) },
                onTest = { viewModel.testConnection() },
                onBack = { pane = Pane.HOME },
            )
        }
    }
}
