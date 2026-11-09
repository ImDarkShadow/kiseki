package com.kiseki.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kiseki.app.domain.model.Constants.DiaryFont
import com.kiseki.app.ui.theme.KisekiColors
import com.kiseki.app.ui.theme.getFontFamily

@Composable
fun MarkdownView(
    content: String,
    diaryFont: DiaryFont = DiaryFont.SANS,
    modifier: Modifier = Modifier
) {
    val fontFamily = getFontFamily(diaryFont)
    val lines = content.lines()

    Column(modifier = modifier) {
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()

            when {
                trimmed.startsWith("### ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("### ")),
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 18.sp,
                        lineHeight = 26.sp,
                        color = KisekiColors.Primary,
                        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp)
                    )
                }
                trimmed.startsWith("## ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("## ")),
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        lineHeight = 28.sp,
                        color = KisekiColors.Primary,
                        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
                    )
                }
                trimmed.startsWith("# ") -> {
                    Text(
                        text = parseInlineMarkdown(trimmed.removePrefix("# ")),
                        fontFamily = fontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        lineHeight = 32.sp,
                        color = KisekiColors.Primary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                    )
                }
                trimmed.startsWith("> ") -> {
                    // Blockquote
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(24.dp)
                                .background(KisekiColors.Outline, RoundedCornerShape(2.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = parseInlineMarkdown(trimmed.removePrefix("> ")),
                            fontFamily = fontFamily,
                            fontStyle = FontStyle.Italic,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = KisekiColors.OnSurfaceVariant
                        )
                    }
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    // Bullet list
                    Row(modifier = Modifier.padding(vertical = 2.dp, horizontal = 4.dp)) {
                        Text("• ", color = KisekiColors.Outline, fontSize = 16.sp)
                        Text(
                            text = parseInlineMarkdown(trimmed.substring(2)),
                            fontFamily = fontFamily,
                            fontSize = 15.sp,
                            lineHeight = 22.sp,
                            color = KisekiColors.OnSurface
                        )
                    }
                }
                trimmed == "---" || trimmed == "***" -> {
                    // Divider
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .padding(vertical = 12.dp)
                            .background(KisekiColors.OutlineVariant.copy(alpha = 0.4f))
                    )
                }
                trimmed.isEmpty() -> {
                    Spacer(modifier = Modifier.height(8.dp))
                }
                else -> {
                    // Normal paragraph
                    Text(
                        text = parseInlineMarkdown(line),
                        fontFamily = fontFamily,
                        fontSize = 15.sp,
                        lineHeight = 24.sp,
                        color = KisekiColors.OnSurface,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
            i++
        }
    }
}

/**
 * Parses bold (**text**), italic (*text*), strikethrough (~~text~~), inline code (`code`), and hashtags (#tag).
 */
fun parseInlineMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        var cursor = 0
        val regex = Regex("""(\*\*(.+?)\*\*|\*(.+?)\*|~~(.+?)~~|`(.+?)`|#([a-zA-Z0-9_\u0080-\uFFFF-]+))""")
        val matches = regex.findAll(text)

        for (match in matches) {
            val range = match.range
            if (range.first > cursor) {
                append(text.substring(cursor, range.first))
            }

            val fullMatch = match.value
            when {
                fullMatch.startsWith("**") && fullMatch.endsWith("**") -> {
                    val inner = fullMatch.substring(2, fullMatch.length - 2)
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold, color = KisekiColors.Primary))
                    append(inner)
                    pop()
                }
                fullMatch.startsWith("*") && fullMatch.endsWith("*") -> {
                    val inner = fullMatch.substring(1, fullMatch.length - 1)
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    append(inner)
                    pop()
                }
                fullMatch.startsWith("~~") && fullMatch.endsWith("~~") -> {
                    val inner = fullMatch.substring(2, fullMatch.length - 2)
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = KisekiColors.Outline))
                    append(inner)
                    pop()
                }
                fullMatch.startsWith("`") && fullMatch.endsWith("`") -> {
                    val inner = fullMatch.substring(1, fullMatch.length - 1)
                    pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = KisekiColors.SurfaceContainerHigh, color = KisekiColors.Secondary))
                    append(" $inner ")
                    pop()
                }
                fullMatch.startsWith("#") -> {
                    pushStyle(SpanStyle(color = KisekiColors.Secondary, fontWeight = FontWeight.Medium))
                    append(fullMatch)
                    pop()
                }
                else -> {
                    append(fullMatch)
                }
            }
            cursor = range.last + 1
        }

        if (cursor < text.length) {
            append(text.substring(cursor))
        }
    }
}
