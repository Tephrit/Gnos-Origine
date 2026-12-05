package com.gnos.origin.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun SettingsScreen(
    baseUrl: String,
    model: String,
    apiKey: String,
    testResult: String?,
    showBack: Boolean,
    onSave: (String, String, String) -> Unit,
    onTest: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var url by remember(baseUrl) { mutableStateOf(baseUrl) }
    var selectedModel by remember(model) { mutableStateOf(model) }
    var key by remember(apiKey) { mutableStateOf(apiKey) }
    var saved by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showBack) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Retour")
                }
            }
            Text("Paramètres", style = MaterialTheme.typography.titleLarge)
        }

        OutlinedTextField(
            value = url,
            onValueChange = { url = it; saved = false },
            label = { Text("URL de base de l'API cloud") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        )

        OutlinedTextField(
            value = selectedModel,
            onValueChange = { selectedModel = it; saved = false },
            label = { Text("Modèle") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        Text(
            text = "agnes-2.5-flash · agnes-3.0-flash",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp),
        )

        OutlinedTextField(
            value = key,
            onValueChange = { key = it; saved = false },
            label = { Text("Clé API") },
            placeholder = { Text("sk-…") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        Text(
            text = "La clé est chiffrée et stockée uniquement sur cet appareil.",
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(top = 4.dp),
        )

        Row(modifier = Modifier.padding(top = 16.dp)) {
            Button(onClick = {
                onSave(url, selectedModel, key)
                saved = true
            }) {
                Text("Enregistrer")
            }
            Button(
                onClick = {
                    onSave(url, selectedModel, key)
                    onTest()
                },
                modifier = Modifier.padding(start = 8.dp),
            ) {
                Text("Tester la connexion")
            }
        }

        if (saved) {
            Text("Paramètres enregistrés.", modifier = Modifier.padding(top = 8.dp))
        }
        if (testResult != null) {
            Text(
                text = testResult,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}
