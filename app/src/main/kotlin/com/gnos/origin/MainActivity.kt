package com.gnos.origin

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.gnos.origin.ui.GnosApp
import com.gnos.origin.ui.theme.GnosTheme
import com.gnos.origin.viewmodel.ChatViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val previousCrash = GnosApplication.crashFile?.takeIf { it.exists() }?.readText()
        if (!previousCrash.isNullOrBlank()) {
            setContent {
                GnosTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Column(
                            Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(16.dp),
                        ) {
                            Text("Gnos a rencontré une erreur au lancement précédent :", color = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.height(12.dp))
                            Text(previousCrash, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(16.dp))
                            Button(onClick = {
                                GnosApplication.crashFile?.delete()
                                recreate()
                            }) { Text("Effacer et redémarrer") }
                        }
                    }
                }
            }
            return
        }

        val viewModel = try {
            ChatViewModel(application)
        } catch (e: Exception) {
            setContent {
                GnosTheme {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Text(
                            text = "Erreur au démarrage de Gnos : ${e.javaClass.simpleName} — ${e.message}",
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }
            return
        }

        val incoming = intent?.let {
            when (it.action) {
                Intent.ACTION_SEND -> it.getStringExtra(Intent.EXTRA_TEXT)
                Intent.ACTION_PROCESS_TEXT -> it.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
                else -> null
            }
        }
        if (!incoming.isNullOrBlank()) viewModel.setDraft(incoming)

        setContent {
            GnosTheme {
                GnosApp(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
