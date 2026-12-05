package com.gnos.origin.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gnos.origin.ui.theme.SerifMessage
import kotlin.math.cos
import kotlin.math.PI
import kotlin.math.sin

val ClaudeAccent = Color(0xFFD97757)

/** Twelve-ray starburst mark, drawn (not an image asset). */
@Composable
fun ClaudeMark(modifier: Modifier = Modifier, color: Color = ClaudeAccent) {
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = minOf(size.width, size.height) * 0.44f
        repeat(12) { i ->
            val angle = (i * 2.0 * PI / 12.0).toFloat()
            val dx = cos(angle)
            val dy = sin(angle)
            drawLine(
                color = color,
                start = Offset(center.x + dx * radius * 0.18f, center.y + dy * radius * 0.18f),
                end = Offset(center.x + dx * radius, center.y + dy * radius),
                strokeWidth = radius * 0.13f,
                cap = StrokeCap.Round,
            )
        }
    }
}

/** Claude-style rounded composer: + , text, microphone, white send button. */
@Composable
fun Composer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(28.dp))
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = {}) {
            Icon(Icons.Default.Add, contentDescription = "Ajouter")
        }
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text("Maintenez et parlez") },
            singleLine = true,
            modifier = Modifier.weight(1f),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = ClaudeAccent,
            ),
        )
        IconButton(onClick = {}) {
            Icon(Icons.Default.Mic, contentDescription = "Microphone")
        }
        androidx.compose.foundation.layout.Box(
            modifier = Modifier
                .size(44.dp)
                .background(Color.White, CircleShape)
                .padding(2.dp),
            contentAlignment = Alignment.Center,
        ) {
            IconButton(onClick = onSend, enabled = enabled) {
                Icon(
                    Icons.Default.Send,
                    contentDescription = "Envoyer",
                    tint = Color(0xFF1B1918),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/** Serif message text with inline `code` chips. */
@Composable
fun MessageText(text: String, modifier: Modifier = Modifier) {
    val annotated: AnnotatedString = buildAnnotatedString {
        text.split('`').forEachIndexed { index, part ->
            if (index % 2 == 1) {
                withStyle(
                    SpanStyle(
                        background = MaterialTheme.colorScheme.surfaceVariant,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 14.sp,
                    )
                ) { append(part) }
            } else {
                append(part)
            }
        }
    }
    Text(text = annotated, style = SerifMessage, modifier = modifier)
}

/** Compact action row under an assistant answer. */
@Composable
fun AnswerActions(onCopy: () -> Unit, onRetry: () -> Unit, sources: Int = 0) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(36.dp)) {
        IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copier", modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = {}, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Share, contentDescription = "Partager", modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = {}, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.PlayArrow, contentDescription = "Écouter", modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = {}, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.ThumbUp, contentDescription = "Bien", modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = {}, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.ThumbDown, contentDescription = "Mal", modifier = Modifier.size(16.dp))
        }
        IconButton(onClick = onRetry, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Repeat, contentDescription = "Relancer", modifier = Modifier.size(16.dp))
        }
        Text("🙂 🔗 🌐", fontSize = 14.sp)
        if (sources > 0) {
            Text(" $sources sources", style = MaterialTheme.typography.labelSmall)
        }
    }
}
