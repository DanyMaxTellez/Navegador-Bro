package com.danymaxapps.navegadorbro.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle

/** Consumes stray taps on full-screen overlays so touches never leak to HomeScreen or WebView behind. */
fun Modifier.consumeClicks(): Modifier = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
    ) {}
}

/**
 * Lightweight Markdown renderer for Bro AI chat bubbles:
 * supports [label](https://url), bare https://url links, **bold**, and `inline code`.
 */
fun formatBroMarkdown(
    raw: String,
    onOpenUrl: ((String) -> Unit)? = null,
): AnnotatedString = buildAnnotatedString {
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = Color(0xFF38BDF8),
            fontWeight = FontWeight.SemiBold,
            textDecoration = TextDecoration.Underline,
        ),
    )
    val tokenRegex = Regex(
        """\[([^\]]+)\]\((https?://[^\s)]+)\)|(\*\*[^*]+\*\*)|(\*[^*\n]+\*)|(`[^`]+`)|(https?://[^\s)\]>]+)""",
    )
    var last = 0
    for (m in tokenRegex.findAll(raw)) {
        if (m.range.first > last) append(raw.substring(last, m.range.first))
        val mdLabel = m.groups[1]?.value
        val mdUrl = m.groups[2]?.value
        val boldTok = m.groups[3]?.value
        val italicTok = m.groups[4]?.value
        val codeTok = m.groups[5]?.value
        val bareUrl = m.groups[6]?.value

        when {
            mdLabel != null && mdUrl != null -> {
                val cleanUrl = mdUrl.trim()
                if (onOpenUrl != null) {
                    withLink(
                        LinkAnnotation.Url(
                            url = cleanUrl,
                            styles = linkStyles,
                            linkInteractionListener = { onOpenUrl(cleanUrl) },
                        ),
                    ) {
                        append(mdLabel)
                    }
                } else {
                    val style = linkStyles.style
                    if (style != null) withStyle(style) { append(mdLabel) } else append(mdLabel)
                }
            }
            boldTok != null && boldTok.length > 4 -> {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Color.White)) {
                    append(boldTok.substring(2, boldTok.length - 2))
                }
            }
            italicTok != null && italicTok.length > 2 -> {
                withStyle(SpanStyle(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)) {
                    append(italicTok.substring(1, italicTok.length - 1))
                }
            }
            codeTok != null && codeTok.length > 2 -> {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, color = Color(0xFF7DD3FC))) {
                    append(codeTok.substring(1, codeTok.length - 1))
                }
            }
            bareUrl != null -> {
                val cleanUrl = bareUrl.trimEnd('.', ',', ';', ':', '!', '?')
                val trailing = bareUrl.substring(cleanUrl.length)
                if (onOpenUrl != null) {
                    withLink(
                        LinkAnnotation.Url(
                            url = cleanUrl,
                            styles = linkStyles,
                            linkInteractionListener = { onOpenUrl(cleanUrl) },
                        ),
                    ) {
                        append(cleanUrl)
                    }
                } else {
                    val style = linkStyles.style
                    if (style != null) withStyle(style) { append(cleanUrl) } else append(cleanUrl)
                }
                if (trailing.isNotEmpty()) append(trailing)
            }
            else -> append(m.value)
        }
        last = m.range.last + 1
    }
    if (last < raw.length) append(raw.substring(last))
}
