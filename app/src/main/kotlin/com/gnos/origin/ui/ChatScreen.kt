package com.gnos.origin.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.gnos.origin.model.ChatMessage

private data class Artifact(val language: String, val body: String)

private val CODE_BLOCK = Regex("```(\\w*)\\n([\\s\\S]*?)```")

/** Right column: the conversation thread and composer. */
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
    modifier: Modifier = Modifier,
) {
    var input by remember { mutableStateOf("") }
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showBack) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Retour")
                }
            }
            Text(
                text = "Conversation",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (artifacts.isNotEmpty()) {
                TextButton(onClick = { showArtifacts = true }) {
                    Text("Artifacts (${artifacts.size})")
                }
            }
            if (sending) {
                IconButton(onClick = onCancel) { Text("✕") }
            }
            if (canDelete) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Supprimer la conversation")
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(messages, key = { it.id }) { message ->
                val isUser = message.role == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isUser) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier.widthIn(max = 480.dp),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = if (message.content.isBlank() && message.streaming) "…" else message.content,
                            )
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
                        }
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
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Votre message…") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    onSend(input)
                    input = ""
                },
                enabled = input.isNotBlank() && !sending,
            ) {
                if (sending) {
                    CircularProgressIndicator(modifier = Modifier.padding(4.dp), strokeWidth = 2.dp)
                } else {
                    Text("Envoyer")
                }
            }
        }
    }

    selectedMessage?.let { message ->
        ModalBottomSheet(onDismissRequest = { selectedMessage = null }) {
            ListItem(
                headlineContent = { Text("Copier") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            )
            TextButton(
                onClick = {
                    clipboard.setText(AnnotatedString(message.content))
                    selectedMessage = null
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            ) { Text("Copier le texte") }
            TextButton(
                onClick = {
                    onRetry(message.id)
                    selectedMessage = null
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            ) { Text("Relancer la réponse") }
            TextButton(
                onClick = {
                    onDeleteMessage(message.id)
                    selectedMessage = null
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            ) { Text("Supprimer le message") }
        }
    }

    if (showArtifacts) {
        ModalBottomSheet(onDismissRequest = { showArtifacts = false }) {
            Text(
                text = "Artifacts (${artifacts.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(16.dp),
            )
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
