package com.gnos.origin

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import com.gnos.origin.ui.GnosApp
import com.gnos.origin.ui.theme.GnosTheme
import com.gnos.origin.viewmodel.ChatViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val viewModel = ChatViewModel(application)

        // Observed in the Claude manifest: SEND / SEND_MULTIPLE / PROCESS_TEXT entry points.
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
