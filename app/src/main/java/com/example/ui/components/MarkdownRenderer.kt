package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.LocalUltronPalette
import com.example.ui.theme.UltronCyan

@Composable
fun UltronMarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    textColor: Color? = null,
) {
    val palette = LocalUltronPalette.current
    val resolvedPrimary = textColor ?: palette.textPrimary
    val resolvedSecondary = palette.textSecondary
    val accentColor = if (palette.isDark) UltronCyan else Color(0xFF0077CC)
    val segments = parseCodeSegments(markdown)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        segments.forEach { (isCode, content) ->
            if (isCode) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (palette.isDark) Color(0xCC060910) else Color(0xFFEAF1FB))
                        .border(1.dp, if (palette.isDark) Color(0x3339BDF8) else Color(0x550077CC), RoundedCornerShape(12.dp))
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp),
                ) {
                    Text(
                        text = content.trim(),
                        fontFamily = JetBrainsMonoFont,
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = accentColor,
                    )
                }
            } else {
                content.lines().forEach { line ->
                    val trimmed = line.trim()
                    when {
                        trimmed.isEmpty() -> Spacer(modifier = Modifier.height(2.dp))
                        trimmed.startsWith("### ") -> Text(
                            text = formatInline(trimmed.removePrefix("### "), resolvedPrimary, resolvedPrimary),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = resolvedPrimary,
                        )
                        trimmed.startsWith("## ") -> Text(
                            text = formatInline(trimmed.removePrefix("## "), resolvedPrimary, resolvedPrimary),
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = resolvedPrimary,
                        )
                        trimmed.startsWith("- ") || trimmed.startsWith("• ") -> Row(modifier = Modifier.fillMaxWidth()) {
                            Text(text = "•", color = accentColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatInline(trimmed.drop(2), resolvedSecondary, resolvedPrimary),
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = resolvedSecondary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        else -> Text(
                            text = formatInline(trimmed, resolvedPrimary, resolvedPrimary),
                            fontSize = 14.sp,
                            lineHeight = 21.sp,
                            color = resolvedPrimary,
                        )
                    }
                }
            }
        }
    }
}

private fun parseCodeSegments(input: String): List<Pair<Boolean, String>> {
    val result = mutableListOf<Pair<Boolean, String>>()
    val regex = Regex("```[a-zA-Z]*\\n?([\\s\\S]*?)```")
    var lastEnd = 0
    regex.findAll(input).forEach { match ->
        if (match.range.first > lastEnd) {
            result += false to input.substring(lastEnd, match.range.first)
        }
        result += true to match.groupValues[1]
        lastEnd = match.range.last + 1
    }
    if (lastEnd < input.length) {
        result += false to input.substring(lastEnd)
    }
    return result
}

private fun formatInline(
    text: String,
    baseColor: Color,
    boldColor: Color,
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = boldColor)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append("**")
                    i += 2
                }
            }
            text[i] == '_' && text.indexOf('_', i + 1) != -1 -> {
                val end = text.indexOf('_', i + 1)
                withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = baseColor.copy(alpha = 0.85f))) {
                    append(text.substring(i + 1, end))
                }
                i = end + 1
            }
            else -> {
                append(text[i])
                i++
            }
        }
    }
}
