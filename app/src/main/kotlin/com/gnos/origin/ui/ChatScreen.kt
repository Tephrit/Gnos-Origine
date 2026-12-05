package com.gnos.origin.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.gnos.origin.model.ChatMessage

private data class Artifact(val language: String, val body: String)
private val CODE_BLOCK = Regex("```(\\w*)\\n([\\s\\S]*?)```")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    sending: Boolean,
    error: String?,
    canDelete: Boolean,
    showBack: Boolean,
    draft: String,
    onDraftConsumed: () -> Unit,
    onSend: (String) -> Unit,
    onCancel: () -> Unit,
    onBack: () -> Unit,
    onDelete: () -> Unit,
    onRetry: (String) -> Unit,
    onDeleteMessage: (String) -> Unit,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var input by remember(draft) { mutableStateOf(draft) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var showArtifacts by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    val artifacts = remember(messages) {
        messages.filter { it.role == "assistant" }.flatMap { message ->
            CODE_BLOCK.findAll(message.content).map { match ->
                Artifact(match.groupValues[1], match.groupValues[2])
            }.toList()
        }
    }

    LaunchedEffect(draft) {
        if (draft.isNotBlank()) {
            input = draft
            onDraftConsumed()
        }
    }
    LaunchedEffect(messages.size, messages.lastOrNull()?.content?.length) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = if (showBack) onBack else onOpenDrawer) {
                Icon(Icons.Default.Menu, contentDescription = "Menu")
            }
            Text(
                text = messages.firstOrNull()?.title?.take(40) ?: "Conversation",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (artifacts.isNotEmpty()) {
                TextButton(onClick = { showArtifacts = true }) { Text("Artifacts") }
            }
            IconButton(onClick = {}) {
                Icon(Icons.Default.Edit, contentDescription = "Renommer")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.MoreVert, contentDescription = "Options")
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    if (message.content.isNotBlank()) {
                        MessageText(message.content)
                    } else if (message.streaming) {
                        Text("…", style = MaterialTheme.typography.bodyLarge)
                    }
                    if (message.status != "sent") {
                        Text(
                            text = when (message.status) {
                                "retrying" -> "Nouvelle tentative ${message.attempts}"
                                "failed" -> "Échec de l'envoi"
                                else -> message.status
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    if (message.role == "assistant" && message.content.isNotBlank() && !message.streaming) {
                        AnswerActions(
                            onCopy = { clipboard.setText(AnnotatedString(message.content)) },
                            onRetry = { onRetry(message.id) },
                            sources = CODE_BLOCK.findAll(message.content).count(),
                        )
                    }
                    IconButton(onClick = { selectedMessage = message }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Actions du message")
                    }
                }
            }
        }

        if (error != null) {
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
        Text(
            text = "Claude est une IA et peut faire des erreurs.",
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
        )

        Composer(
            value = input,
            onValueChange = { input = it },
            onSend = { onSend(input); input = "" },
            enabled = input.isNotBlank() && !sending,
        )
    }

    selectedMessage?.let { message ->
        ModalBottomSheet(onDismissRequest = { selectedMessage = null }) {
            TextButton(onClick = {
                clipboard.setText(AnnotatedString(message.content))
                selectedMessage = null
            }, modifier = Modifier.fillMaxWidth()) { Text("Copier") }
            TextButton(onClick = {
                onRetry(message.id)
                selectedMessage = null
            }, modifier = Modifier.fillMaxWidth()) { Text("Relancer la réponse") }
            TextButton(onClick = {
                onDeleteMessage(message.id)
                selectedMessage = null
            }, modifier = Modifier.fillMaxWidth()) { Text("Supprimer le message") }
        }
    }

    if (showArtifacts) {
        ModalBottomSheet(onDismissRequest = { showArtifacts = false }) {
            Text("Artifacts (${artifacts.size})", modifier = Modifier.padding(16.dp))
            LazyColumn(modifier = Modifier.padding(horizontal = 16.dp)) {
                items(artifacts) { artifact ->
                    ListItem(
                        headlineContent = { Text(artifact.language.ifBlank { "code" }) },
                        supportingContent = { Text(artifact.body.take(120)) },
                    )
                }
            }
        }
    }
}
