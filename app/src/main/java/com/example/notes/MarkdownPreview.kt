package com.example.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

@Composable
fun MarkdownPreview(content: String, onWikilink: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (content.isBlank()) {
            Text("Nothing to preview yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            var inCode = false
            for (rawLine in content.lines()) {
                val line = rawLine.trimEnd()
                val trimmed = line.trim()
                if (trimmed.startsWith("```")) {
                    inCode = !inCode
                    continue
                }
                if (inCode) {
                    Text(line.ifEmpty { " " }, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
                    continue
                }
                when {
                    trimmed.isEmpty() -> Spacer(Modifier.height(4.dp))
                    trimmed == "---" || trimmed == "***" -> HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    line.startsWith("# ") -> InlineText(line.removePrefix("# ").trim(), MaterialTheme.typography.headlineSmall, onWikilink)
                    line.startsWith("## ") -> InlineText(line.removePrefix("## ").trim(), MaterialTheme.typography.titleLarge, onWikilink)
                    line.startsWith("### ") -> InlineText(line.removePrefix("### ").trim(), MaterialTheme.typography.titleMedium, onWikilink)
                    line.startsWith("#### ") -> InlineText(line.removePrefix("#### ").trim(), MaterialTheme.typography.titleSmall, onWikilink)
                    line.startsWith("> ") -> Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.width(3.dp).height(24.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp)))
                        Spacer(Modifier.width(8.dp))
                        InlineText(line.removePrefix("> ").trim(), MaterialTheme.typography.bodyLarge, onWikilink)
                    }
                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> Row(verticalAlignment = Alignment.Top) {
                        Text("•  ", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        InlineText(trimmed.substring(2).trim(), MaterialTheme.typography.bodyLarge, onWikilink)
                    }
                    isNumbered(trimmed) -> Row(verticalAlignment = Alignment.Top) {
                        val dot = trimmed.indexOf('.')
                        Text(trimmed.substring(0, dot + 1) + "  ", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
                        InlineText(trimmed.substring(dot + 1).trim(), MaterialTheme.typography.bodyLarge, onWikilink)
                    }
                    else -> InlineText(line.trim(), MaterialTheme.typography.bodyLarge, onWikilink)
                }
            }
        }
    }
}

private fun isNumbered(s: String): Boolean {
    val dot = s.indexOf('.')
    if (dot <= 0 || dot + 1 >= s.length) return false
    if (s[dot + 1] != ' ') return false
    return s.substring(0, dot).all { it.isDigit() }
}

@Composable
private fun InlineText(text: String, style: TextStyle, onWikilink: (String) -> Unit) {
    val linkColor = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val annotated = remember(text, linkColor, codeBg) { buildAnnotated(text, linkColor, codeBg) }
    ClickableText(text = annotated, style = style.copy(color = onSurface), onClick = { offset ->
        annotated.getStringAnnotations("WIKILINK", offset, offset).firstOrNull()?.let { onWikilink(it.item) }
    })
}

private fun buildAnnotated(text: String, linkColor: Color, codeBg: Color): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("[[", i) -> {
                    val end = text.indexOf("]]", i + 2)
                    if (end == -1) {
                        append(text[i])
                        i++
                    } else {
                        val inside = text.substring(i + 2, end).trim()
                        val parts = inside.split("|")
                        val dest = parts.firstOrNull()?.trim().orEmpty()
                        val label = if (parts.size > 1) parts[1].trim() else dest
                        pushStringAnnotation("WIKILINK", dest)
                        withStyle(SpanStyle(color = linkColor, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)) { append(label) }
                        pop()
                        i = end + 2
                    }
                }
                text.startsWith("**", i) || text.startsWith("__", i) -> {
                    val marker = text.substring(i, i + 2)
                    val end = text.indexOf(marker, i + 2)
                    if (end == -1) {
                        append(text[i])
                        i++
                    } else {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(text.substring(i + 2, end)) }
                        i = end + 2
                    }
                }
                text.startsWith("~~", i) -> {
                    val end = text.indexOf("~~", i + 2)
                    if (end == -1) {
                        append(text[i])
                        i++
                    } else {
                        withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) { append(text.substring(i + 2, end)) }
                        i = end + 2
                    }
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end == -1) {
                        append(text[i])
                        i++
                    } else {
                        withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) { append(text.substring(i + 1, end)) }
                        i = end + 1
                    }
                }
                text[i] == '*' || text[i] == '_' -> {
                    val marker = text[i]
                    val end = text.indexOf(marker, i + 1)
                    if (end == -1 || end == i + 1) {
                        append(text[i])
                        i++
                    } else {
                        withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(text.substring(i + 1, end)) }
                        i = end + 1
                    }
                }
                else -> {
                    append(text[i])
                    i++
                }
            }
        }
    }
}
