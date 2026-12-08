package com.DanyMax.navegador.bro.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

/** Consumes stray taps on full-screen overlays so touches never leak to HomeScreen or WebView behind. */
fun Modifier.consumeClicks(): Modifier = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
    ) {}
}

/** Lightweight Markdown renderer for Bro AI chat bubbles (**bold** and `inline code`). */
fun formatBroMarkdown(raw: String): AnnotatedString = buildAnnotatedString {
    val tokenRegex = Regex("""(\*\*[^*]+\*\*|`[^`]+`)""")
    var last = 0
    for (m in tokenRegex.findAll(raw)) {
        if (m.range.first > last) append(raw.substring(last, m.range.first))
        val tok = m.value
        when {
            tok.startsWith("**") && tok.endsWith("**") && tok.length > 4 -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                    append(tok.substring(2, tok.length - 2))
                }
            }
            tok.startsWith("`") && tok.endsWith("`") && tok.length > 2 -> {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = Color(0xFF7DD3FC))) {
                    append(tok.substring(1, tok.length - 1))
                }
            }
            else -> append(tok)
        }
        last = m.range.last + 1
    }
    if (last < raw.length) append(raw.substring(last))
}
