package com.kiseki.app.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp

enum class InlineStyle {
    BOLD,
    ITALIC,
    STRIKETHROUGH
}

data class ActiveMarkdownState(
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isStrikethrough: Boolean = false,
    val isQuote: Boolean = false,
    val isBullet: Boolean = false
)

object MarkdownFormatter {

    private val tagRegex = Regex("""(#[a-zA-Z0-9_\u0080-\uFFFF-]+)""")

    fun isHorizontalRule(trimmedLine: String): Boolean {
        val collapsed = trimmedLine.replace(" ", "")
        if (collapsed.length < 3) return false
        val first = collapsed[0]
        return (first == '-' || first == '*' || first == '_') && collapsed.all { it == first }
    }

    fun detectActiveMarkdownState(value: TextFieldValue): ActiveMarkdownState {
        val text = value.text
        val sel = value.selection
        val lineStart = text.lastIndexOf('\n', (sel.min - 1).coerceAtLeast(0)).let {
            if (sel.min == 0 || it < 0) 0 else it + 1
        }
        val lineEnd = text.indexOf('\n', sel.max).let { if (it < 0) text.length else it }
        val line = text.substring(lineStart, lineEnd)
        val trimmedStart = line.trimStart()

        val isQuote = trimmedStart.startsWith("> ") || trimmedStart == ">"
        val isBullet = trimmedStart.startsWith("- ") || trimmedStart.startsWith("* ")

        val lineCursorStart = (sel.min - lineStart).coerceIn(0, line.length)
        val lineCursorEnd = (sel.max - lineStart).coerceIn(0, line.length)

        val isBold: Boolean
        val isItalic: Boolean
        val isStrike: Boolean

        if (sel.collapsed) {
            isBold = findEnclosingStarSpan(line, lineCursorStart, needBold = true) != null
            isItalic = findEnclosingStarSpan(line, lineCursorStart, needBold = false) != null
            isStrike = findEnclosingStrikeSpan(line, lineCursorStart) != null
        } else {
            val selected = line.substring(lineCursorStart, lineCursorEnd)
            val leftStars = countStarsLeft(line, lineCursorStart)
            val rightStars = countStarsRight(line, lineCursorEnd)
            val innerLeadStars = countStarsRight(selected, 0)
            val innerTrailStars = countStarsLeft(selected, selected.length)
            val outerStars = minOf(leftStars, rightStars)
            val innerStars = if (innerLeadStars + innerTrailStars <= selected.length) {
                minOf(innerLeadStars, innerTrailStars)
            } else 0

            isBold = outerStars >= 2 || innerStars >= 2 ||
                findEnclosingStarSpan(line, lineCursorStart, needBold = true) != null
            isItalic = (outerStars % 2 == 1) || (innerStars % 2 == 1) ||
                findEnclosingStarSpan(line, lineCursorStart, needBold = false) != null

            val leftStrike = line.substring(0, lineCursorStart).endsWith("~~")
            val rightStrike = line.substring(lineCursorEnd).startsWith("~~")
            val innerStrike = selected.length > 4 && selected.startsWith("~~") && selected.endsWith("~~")
            isStrike = (leftStrike && rightStrike) || innerStrike ||
                findEnclosingStrikeSpan(line, lineCursorStart) != null
        }

        return ActiveMarkdownState(
            isBold = isBold,
            isItalic = isItalic,
            isStrikethrough = isStrike,
            isQuote = isQuote,
            isBullet = isBullet
        )
    }

    fun toggleInlineFormat(value: TextFieldValue, style: InlineStyle): TextFieldValue {
        return when (style) {
            InlineStyle.BOLD -> toggleStarFormat(value, isBold = true)
            InlineStyle.ITALIC -> toggleStarFormat(value, isBold = false)
            InlineStyle.STRIKETHROUGH -> toggleStrikeFormat(value)
        }
    }

    private fun toggleStarFormat(value: TextFieldValue, isBold: Boolean): TextFieldValue {
        val text = value.text
        val sel = value.selection
        val marker = if (isBold) "**" else "*"
        val markerLen = marker.length

        if (!sel.collapsed) {
            val selected = text.substring(sel.min, sel.max)
            if (selected.contains('\n')) {
                return toggleMultiLineSelection(value, marker)
            }

            val leftStars = countStarsLeft(text, sel.min)
            val rightStars = countStarsRight(text, sel.max)
            val outerStars = minOf(leftStars, rightStars)
            val innerLeadStars = countStarsRight(selected, 0)
            val innerTrailStars = countStarsLeft(selected, selected.length)
            val innerStars = if (innerLeadStars + innerTrailStars < selected.length) {
                minOf(innerLeadStars, innerTrailStars)
            } else 0

            val canRemoveOuter = if (isBold) outerStars >= 2 else outerStars % 2 == 1
            if (canRemoveOuter) {
                val newText = text.substring(0, sel.min - markerLen) +
                    selected +
                    text.substring(sel.max + markerLen)
                return TextFieldValue(
                    text = newText,
                    selection = TextRange(sel.min - markerLen, sel.max - markerLen)
                )
            }

            val canRemoveInner = if (isBold) innerStars >= 2 else innerStars % 2 == 1
            if (canRemoveInner) {
                val unwrapped = selected.substring(markerLen, selected.length - markerLen)
                val newText = text.substring(0, sel.min) + unwrapped + text.substring(sel.max)
                return TextFieldValue(
                    text = newText,
                    selection = TextRange(sel.min, sel.max - markerLen * 2)
                )
            }

            val newText = text.substring(0, sel.min) + marker + selected + marker + text.substring(sel.max)
            return TextFieldValue(
                text = newText,
                selection = TextRange(sel.min + markerLen, sel.max + markerLen)
            )
        }

        // Collapsed cursor
        val cursor = sel.start
        val lineStart = findLineStart(text, cursor)
        val lineEnd = findLineEnd(text, cursor)
        val line = text.substring(lineStart, lineEnd)
        val cursorInLine = cursor - lineStart

        val enclosing = findEnclosingStarSpan(line, cursorInLine, needBold = isBold)
        if (enclosing != null) {
            val absOpenStart = lineStart + enclosing.openStart
            val absInnerStart = absOpenStart + markerLen
            val absCloseEnd = lineStart + enclosing.closeEnd
            val absInnerEnd = absCloseEnd - markerLen

            // Empty marker pair at cursor: **|** or *|* -> remove markers
            if (absInnerStart == absInnerEnd && cursor == absInnerStart) {
                val newText = text.substring(0, absOpenStart) + text.substring(absCloseEnd)
                return TextFieldValue(newText, TextRange(absOpenStart))
            }

            // Cursor sits right before closing marker -> move past closer to stop typing styled text
            if (cursor == absInnerEnd && absInnerStart < absInnerEnd) {
                return TextFieldValue(text, TextRange(absCloseEnd))
            }

            // Cursor inside existing formatted span -> unwrap markers around this span
            val innerText = text.substring(absInnerStart, absInnerEnd)
            val beforeRemoved = text.substring(0, absOpenStart) + innerText + text.substring(absCloseEnd)
            val newCursor = (cursor - markerLen).coerceIn(absOpenStart, absOpenStart + innerText.length)
            return TextFieldValue(beforeRemoved, TextRange(newCursor))
        }

        // If cursor is strictly inside a word (between two word characters), wrap that word
        if (cursor > lineStart && cursor < lineEnd &&
            isWordChar(text[cursor - 1]) && isWordChar(text[cursor])
        ) {
            var wStart = cursor
            while (wStart > lineStart && isWordChar(text[wStart - 1])) wStart--
            var wEnd = cursor
            while (wEnd < lineEnd && isWordChar(text[wEnd])) wEnd++
            val word = text.substring(wStart, wEnd)
            val newText = text.substring(0, wStart) + marker + word + marker + text.substring(wEnd)
            return TextFieldValue(newText, TextRange(cursor + markerLen))
        }

        // Default: insert opener + closer and put cursor in the middle
        val newText = text.substring(0, cursor) + marker + marker + text.substring(cursor)
        return TextFieldValue(newText, TextRange(cursor + markerLen))
    }

    private fun toggleStrikeFormat(value: TextFieldValue): TextFieldValue {
        val text = value.text
        val sel = value.selection
        val marker = "~~"
        val markerLen = 2

        if (!sel.collapsed) {
            val selected = text.substring(sel.min, sel.max)
            if (selected.contains('\n')) {
                return toggleMultiLineSelection(value, marker)
            }
            val hasOuter = sel.min >= markerLen &&
                sel.max + markerLen <= text.length &&
                text.substring(sel.min - markerLen, sel.min) == marker &&
                text.substring(sel.max, sel.max + markerLen) == marker
            if (hasOuter) {
                val newText = text.substring(0, sel.min - markerLen) +
                    selected +
                    text.substring(sel.max + markerLen)
                return TextFieldValue(
                    newText,
                    TextRange(sel.min - markerLen, sel.max - markerLen)
                )
            }
            if (selected.length >= markerLen * 2 &&
                selected.startsWith(marker) &&
                selected.endsWith(marker)
            ) {
                val unwrapped = selected.substring(markerLen, selected.length - markerLen)
                val newText = text.substring(0, sel.min) + unwrapped + text.substring(sel.max)
                return TextFieldValue(newText, TextRange(sel.min, sel.max - markerLen * 2))
            }
            val newText = text.substring(0, sel.min) + marker + selected + marker + text.substring(sel.max)
            return TextFieldValue(newText, TextRange(sel.min + markerLen, sel.max + markerLen))
        }

        val cursor = sel.start
        val lineStart = findLineStart(text, cursor)
        val lineEnd = findLineEnd(text, cursor)
        val line = text.substring(lineStart, lineEnd)
        val cursorInLine = cursor - lineStart

        val enclosing = findEnclosingStrikeSpan(line, cursorInLine)
        if (enclosing != null) {
            val absOpenStart = lineStart + enclosing.openStart
            val absInnerStart = absOpenStart + markerLen
            val absCloseEnd = lineStart + enclosing.closeEnd
            val absInnerEnd = absCloseEnd - markerLen

            if (absInnerStart == absInnerEnd && cursor == absInnerStart) {
                val newText = text.substring(0, absOpenStart) + text.substring(absCloseEnd)
                return TextFieldValue(newText, TextRange(absOpenStart))
            }
            if (cursor == absInnerEnd && absInnerStart < absInnerEnd) {
                return TextFieldValue(text, TextRange(absCloseEnd))
            }
            val innerText = text.substring(absInnerStart, absInnerEnd)
            val newText = text.substring(0, absOpenStart) + innerText + text.substring(absCloseEnd)
            val newCursor = (cursor - markerLen).coerceIn(absOpenStart, absOpenStart + innerText.length)
            return TextFieldValue(newText, TextRange(newCursor))
        }

        if (cursor > lineStart && cursor < lineEnd &&
            isWordChar(text[cursor - 1]) && isWordChar(text[cursor])
        ) {
            var wStart = cursor
            while (wStart > lineStart && isWordChar(text[wStart - 1])) wStart--
            var wEnd = cursor
            while (wEnd < lineEnd && isWordChar(text[wEnd])) wEnd++
            val word = text.substring(wStart, wEnd)
            val newText = text.substring(0, wStart) + marker + word + marker + text.substring(wEnd)
            return TextFieldValue(newText, TextRange(cursor + markerLen))
        }

        val newText = text.substring(0, cursor) + marker + marker + text.substring(cursor)
        return TextFieldValue(newText, TextRange(cursor + markerLen))
    }

    private fun toggleMultiLineSelection(value: TextFieldValue, marker: String): TextFieldValue {
        val text = value.text
        val sel = value.selection
        val selected = text.substring(sel.min, sel.max)
        val lines = selected.split('\n')
        val nonBlankLines = lines.filter { it.isNotBlank() }
        val allWrapped = nonBlankLines.isNotEmpty() && nonBlankLines.all { line ->
            val trimmed = line.trim()
            trimmed.length > marker.length * 2 && trimmed.startsWith(marker) && trimmed.endsWith(marker)
        }
        val transformed = lines.joinToString("\n") { line ->
            if (line.isBlank()) {
                line
            } else if (allWrapped) {
                val idx = line.indexOf(marker)
                val endIdx = line.lastIndexOf(marker)
                if (idx >= 0 && endIdx > idx) {
                    line.substring(0, idx) +
                        line.substring(idx + marker.length, endIdx) +
                        line.substring(endIdx + marker.length)
                } else line
            } else {
                val lead = line.takeWhile { it == ' ' }
                val trail = line.takeLastWhile { it == ' ' }
                val core = line.substring(lead.length, line.length - trail.length)
                "$lead$marker$core$marker$trail"
            }
        }
        val newText = text.substring(0, sel.min) + transformed + text.substring(sel.max)
        return TextFieldValue(newText, TextRange(sel.min, sel.min + transformed.length))
    }

    fun toggleLinePrefix(value: TextFieldValue, prefix: String): TextFieldValue {
        val text = value.text
        val sel = value.selection
        val blockStart = findLineStart(text, sel.min)
        val effectiveSelMax = if (sel.max > sel.min && text[sel.max - 1] == '\n') {
            sel.max - 1
        } else {
            sel.max
        }
        val blockEnd = findLineEnd(text, effectiveSelMax)

        val block = text.substring(blockStart, blockEnd)
        val lines = block.split('\n')
        val isSingleLine = lines.size == 1

        val linesHaveTarget = if (isSingleLine) {
            lines[0].trimStart().startsWith(prefix)
        } else {
            val nonBlank = lines.filter { it.isNotBlank() }
            nonBlank.isNotEmpty() && nonBlank.all { it.trimStart().startsWith(prefix) }
        }

        val competingPrefixes = listOf("> ", "- ", "* ").filter { it != prefix }

        var newCursorStart = sel.min
        var newCursorEnd = sel.max
        var runningOffset = blockStart

        val updatedLines = lines.map { line ->
            val leadSpaces = line.indexOfFirst { it != ' ' }.let { if (it < 0) line.length else it }
            val indent = line.substring(0, leadSpaces)
            val rest = line.substring(leadSpaces)
            val lineStartAbs = runningOffset

            val replacement = when {
                linesHaveTarget && rest.startsWith(prefix) -> {
                    val removedLen = prefix.length
                    val changeAt = lineStartAbs + leadSpaces
                    if (newCursorStart > changeAt) {
                        newCursorStart = (newCursorStart - removedLen).coerceAtLeast(changeAt)
                    }
                    if (newCursorEnd > changeAt) {
                        newCursorEnd = (newCursorEnd - removedLen).coerceAtLeast(changeAt)
                    }
                    indent + rest.removePrefix(prefix)
                }
                !linesHaveTarget -> {
                    val conflicting = competingPrefixes.firstOrNull { rest.startsWith(it) }
                    if (conflicting != null) {
                        val delta = prefix.length - conflicting.length
                        val changeAt = lineStartAbs + leadSpaces
                        if (newCursorStart > changeAt) {
                            newCursorStart = (newCursorStart + delta).coerceAtLeast(changeAt)
                        }
                        if (newCursorEnd > changeAt) {
                            newCursorEnd = (newCursorEnd + delta).coerceAtLeast(changeAt)
                        }
                        indent + prefix + rest.removePrefix(conflicting)
                    } else if (!isSingleLine && line.isBlank()) {
                        line
                    } else {
                        val changeAt = lineStartAbs + leadSpaces
                        if (newCursorStart >= changeAt) newCursorStart += prefix.length
                        if (newCursorEnd >= changeAt) newCursorEnd += prefix.length
                        indent + prefix + rest
                    }
                }
                else -> line
            }

            runningOffset += line.length + 1 // +1 for '\n'
            replacement
        }

        val newBlock = updatedLines.joinToString("\n")
        val newText = text.substring(0, blockStart) + newBlock + text.substring(blockEnd)
        val clampedStart = newCursorStart.coerceIn(0, newText.length)
        val clampedEnd = newCursorEnd.coerceIn(clampedStart, newText.length)
        val finalSelection = if (sel.collapsed) {
            TextRange(clampedStart)
        } else {
            TextRange(clampedStart, clampedEnd)
        }
        return TextFieldValue(newText, finalSelection)
    }

    /**
     * Continues "- ", "* ", or "> " on Enter and exits the list/quote if the current line only holds an empty prefix.
     */
    fun handleMarkdownNewline(oldValue: TextFieldValue, newValue: TextFieldValue): TextFieldValue {
        if (!oldValue.selection.collapsed || !newValue.selection.collapsed) return newValue
        if (newValue.text.length != oldValue.text.length + 1) return newValue

        val insertedPos = oldValue.selection.start
        if (newValue.selection.start != insertedPos + 1) return newValue
        if (insertedPos < 0 || insertedPos >= newValue.text.length || newValue.text[insertedPos] != '\n') {
            return newValue
        }

        val lineStart = findLineStart(oldValue.text, insertedPos)
        val lineEnd = findLineEnd(oldValue.text, insertedPos)
        val afterCursorOnLine = oldValue.text.substring(insertedPos, lineEnd)
        val lineBeforeCursor = oldValue.text.substring(lineStart, insertedPos)

        // If cursor sits right before closing inline markers (e.g. "**bold|**" or "***Both|***"),
        // close the styled span on this line instead of breaking closing markers onto the next line.
        val isClosingOnly = afterCursorOnLine.isNotEmpty() &&
            afterCursorOnLine.all { it == '*' || it == '~' || it == '`' }
        if (isClosingOnly) {
            val active = detectActiveMarkdownState(oldValue)
            if (active.isBold || active.isItalic || active.isStrikethrough) {
                val emptyMarkersTail = lineBeforeCursor.endsWith(afterCursorOnLine) &&
                    (lineBeforeCursor.length == afterCursorOnLine.length ||
                        lineBeforeCursor[lineBeforeCursor.length - afterCursorOnLine.length - 1].let {
                            it.isWhitespace() || it == '>' || it == '-'
                        })
                if (emptyMarkersTail) {
                    val cleanBefore = oldValue.text.substring(0, insertedPos - afterCursorOnLine.length)
                    val cleanAfter = oldValue.text.substring(lineEnd)
                    val resultText = cleanBefore + "\n" + cleanAfter
                    return TextFieldValue(resultText, TextRange(cleanBefore.length + 1))
                }
                val newPos = lineEnd + 1
                val closedText = oldValue.text.substring(0, lineEnd) + "\n" + oldValue.text.substring(lineEnd)
                return continueLinePrefixOnNewline(oldValue.text.substring(lineStart, lineEnd), closedText, newPos)
                    ?: TextFieldValue(closedText, TextRange(newPos))
            }
        }

        val indent = lineBeforeCursor.takeWhile { it == ' ' }
        val rest = lineBeforeCursor.substring(indent.length)

        val matchedPrefix = when {
            rest.startsWith("- ") -> "- "
            rest.startsWith("* ") -> "* "
            rest.startsWith("> ") -> "> "
            else -> return newValue
        }

        val afterPrefix = rest.removePrefix(matchedPrefix)
        return if (afterPrefix.isEmpty()) {
            // Empty list/quote item -> remove prefix and stay cleanly on that line
            val cleanText = oldValue.text.substring(0, lineStart) + oldValue.text.substring(insertedPos)
            TextFieldValue(cleanText, TextRange(lineStart))
        } else {
            continueLinePrefixOnNewline(lineBeforeCursor, newValue.text, insertedPos + 1) ?: newValue
        }
    }

    private fun continueLinePrefixOnNewline(
        completedLine: String,
        textWithNewline: String,
        cursorAfterNewline: Int
    ): TextFieldValue? {
        val indent = completedLine.takeWhile { it == ' ' }
        val rest = completedLine.substring(indent.length)
        val matchedPrefix = when {
            rest.startsWith("- ") -> "- "
            rest.startsWith("* ") -> "* "
            rest.startsWith("> ") -> "> "
            else -> return null
        }
        val fullPrefix = indent + matchedPrefix
        val continued = textWithNewline.substring(0, cursorAfterNewline) +
            fullPrefix +
            textWithNewline.substring(cursorAfterNewline)
        return TextFieldValue(continued, TextRange(cursorAfterNewline + fullPrefix.length))
    }

    /**
     * Renders inline markdown formatting (`***bold italic***`, `**bold**`, `*italic*`, `~~strike~~`,
     * `` `code` ``, `#tag`) into an AnnotatedString.
     * When [preserveDelimiters] is true, characters remain 1:1 with [text] for VisualTransformation.
     */
    fun parseInlineMarkdown(
        text: String,
        primaryColor: Color,
        onSurfaceVariant: Color,
        outline: Color,
        surfaceHigh: Color,
        preserveDelimiters: Boolean = false
    ): AnnotatedString {
        return buildAnnotatedString {
            appendInlineSegment(
                text = text,
                start = 0,
                end = text.length,
                primaryColor = primaryColor,
                onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                surfaceHigh = surfaceHigh,
                preserveDelimiters = preserveDelimiters
            )
        }
    }

    /**
     * Formats markdown text cleanly for compact feed cards (Home, Storyline, Search) without raw syntax clutter.
     */
    fun formatMarkdownPreview(
        text: String,
        primaryColor: Color,
        onSurfaceVariant: Color,
        outline: Color,
        surfaceHigh: Color
    ): AnnotatedString {
        val lines = text.lines().filter { it.isNotBlank() }
        return buildAnnotatedString {
            lines.forEachIndexed { idx, line ->
                if (idx > 0) append('\n')
                val trimmedStart = line.trimStart()
                when {
                    trimmedStart.startsWith("### ") -> {
                        pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold))
                        appendInlineSegment(trimmedStart, 4, trimmedStart.length, primaryColor, onSurfaceVariant, outline, surfaceHigh, false)
                        pop()
                    }
                    trimmedStart.startsWith("## ") -> {
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                        appendInlineSegment(trimmedStart, 3, trimmedStart.length, primaryColor, onSurfaceVariant, outline, surfaceHigh, false)
                        pop()
                    }
                    trimmedStart.startsWith("# ") -> {
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                        appendInlineSegment(trimmedStart, 2, trimmedStart.length, primaryColor, onSurfaceVariant, outline, surfaceHigh, false)
                        pop()
                    }
                    trimmedStart.startsWith("> ") -> {
                        pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                        appendInlineSegment(trimmedStart, 2, trimmedStart.length, primaryColor, onSurfaceVariant, outline, surfaceHigh, false)
                        pop()
                    }
                    trimmedStart.startsWith("- ") || trimmedStart.startsWith("* ") -> {
                        append("• ")
                        appendInlineSegment(trimmedStart, 2, trimmedStart.length, primaryColor, onSurfaceVariant, outline, surfaceHigh, false)
                    }
                    else -> {
                        appendInlineSegment(line, 0, line.length, primaryColor, onSurfaceVariant, outline, surfaceHigh, false)
                    }
                }
            }
        }
    }

    fun createVisualTransformation(
        primaryColor: Color,
        onSurface: Color,
        onSurfaceVariant: Color,
        outline: Color,
        surfaceHigh: Color
    ): VisualTransformation {
        return VisualTransformation { annotatedString ->
            val raw = annotatedString.text
            val styled = buildAnnotatedString {
                var idx = 0
                while (idx <= raw.length) {
                    val lineEnd = raw.indexOf('\n', idx).let { if (it < 0) raw.length else it }
                    val line = raw.substring(idx, lineEnd)
                    val leadSpaces = line.indexOfFirst { it != ' ' }.let { if (it < 0) line.length else it }
                    val trimmed = line.substring(leadSpaces)

                    when {
                        trimmed.startsWith("> ") -> {
                            append(line.substring(0, leadSpaces))
                            pushStyle(SpanStyle(color = primaryColor.copy(alpha = 0.7f), fontWeight = FontWeight.Bold))
                            append("> ")
                            pop()
                            pushStyle(SpanStyle(fontStyle = FontStyle.Italic, color = onSurfaceVariant))
                            appendInlineSegment(line, leadSpaces + 2, line.length, primaryColor, onSurfaceVariant, outline, surfaceHigh, preserveDelimiters = true)
                            pop()
                        }
                        trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                            append(line.substring(0, leadSpaces))
                            pushStyle(SpanStyle(color = primaryColor, fontWeight = FontWeight.Bold))
                            append(line.substring(leadSpaces, leadSpaces + 2))
                            pop()
                            appendInlineSegment(line, leadSpaces + 2, line.length, primaryColor, onSurfaceVariant, outline, surfaceHigh, preserveDelimiters = true)
                        }
                        else -> {
                            appendInlineSegment(line, 0, line.length, primaryColor, onSurfaceVariant, outline, surfaceHigh, preserveDelimiters = true)
                        }
                    }

                    if (lineEnd < raw.length) {
                        append('\n')
                        idx = lineEnd + 1
                    } else {
                        break
                    }
                }
            }
            TransformedText(styled, OffsetMapping.Identity)
        }
    }

    private fun AnnotatedString.Builder.appendInlineSegment(
        text: String,
        start: Int,
        end: Int,
        primaryColor: Color,
        onSurfaceVariant: Color,
        outline: Color,
        surfaceHigh: Color,
        preserveDelimiters: Boolean
    ) {
        val delimiterStyle = SpanStyle(
            color = outline.copy(alpha = 0.45f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Normal,
            fontStyle = FontStyle.Normal,
            textDecoration = TextDecoration.None
        )

        var i = start
        while (i < end) {
            val ch = text[i]

            // 1. Inline code (`code`)
            if (ch == '`') {
                val close = text.indexOf('`', i + 1)
                if (close != -1 && close < end) {
                    if (preserveDelimiters) {
                        pushStyle(delimiterStyle)
                        append('`')
                        pop()
                    }
                    pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = surfaceHigh))
                    append(text.substring(i + 1, close))
                    pop()
                    if (preserveDelimiters) {
                        pushStyle(delimiterStyle)
                        append('`')
                        pop()
                    }
                    i = close + 1
                    continue
                }
            }

            // 2. Strikethrough (~~strike~~)
            if (ch == '~' && i + 1 < end && text[i + 1] == '~') {
                val close = text.indexOf("~~", i + 2)
                if (close != -1 && close + 1 < end) {
                    if (preserveDelimiters) {
                        pushStyle(delimiterStyle)
                        append("~~")
                        pop()
                    }
                    pushStyle(SpanStyle(textDecoration = TextDecoration.LineThrough, color = outline))
                    appendInlineSegment(text, i + 2, close, primaryColor, onSurfaceVariant, outline, surfaceHigh, preserveDelimiters)
                    pop()
                    if (preserveDelimiters) {
                        pushStyle(delimiterStyle)
                        append("~~")
                        pop()
                    }
                    i = close + 2
                    continue
                }
            }

            // 3. Stars (*, **, ***)
            if (ch == '*') {
                val starRun = countStarsRight(text, i).coerceAtMost(end - i)
                when {
                    // Empty typed pairs like **** (empty bold) or ** (empty italic)
                    starRun == 4 && i + 4 <= end && text.indexOf("**", i + 4).let { it == -1 || it >= end } -> {
                        if (preserveDelimiters) {
                            pushStyle(delimiterStyle)
                            append("****")
                            pop()
                        }
                        i += 4
                        continue
                    }
                    starRun >= 3 -> {
                        val close = text.indexOf("***", i + 3)
                        if (close != -1 && close + 2 < end) {
                            if (preserveDelimiters) {
                                pushStyle(delimiterStyle)
                                append("***")
                                pop()
                            }
                            pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic))
                            appendInlineSegment(text, i + 3, close, primaryColor, onSurfaceVariant, outline, surfaceHigh, preserveDelimiters)
                            pop()
                            if (preserveDelimiters) {
                                pushStyle(delimiterStyle)
                                append("***")
                                pop()
                            }
                            i = close + 3
                            continue
                        }
                    }
                    starRun == 2 -> {
                        var close = findMatchingDoubleStar(text, i + 2, end)
                        if (close != -1 && close + 1 < end) {
                            // If bold closes right into *** alongside an unclosed italic inside, keep inner * inside
                            if (close + 2 < end && text[close + 2] == '*') {
                                val innerSlice = text.substring(i + 2, close)
                                val singleCount = countSingleStarsIn(innerSlice)
                                if (singleCount % 2 == 1) {
                                    close += 1
                                }
                            }
                            if (preserveDelimiters) {
                                pushStyle(delimiterStyle)
                                append("**")
                                pop()
                            }
                            if (close > i + 2) {
                                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                                appendInlineSegment(text, i + 2, close, primaryColor, onSurfaceVariant, outline, surfaceHigh, preserveDelimiters)
                                pop()
                            }
                            if (preserveDelimiters) {
                                pushStyle(delimiterStyle)
                                append("**")
                                pop()
                            }
                            i = close + 2
                            continue
                        }
                    }
                    starRun == 1 -> {
                        val close = findMatchingSingleStar(text, i + 1, end)
                        if (close != -1 && close < end) {
                            if (preserveDelimiters) {
                                pushStyle(delimiterStyle)
                                append('*')
                                pop()
                            }
                            if (close > i + 1) {
                                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                                appendInlineSegment(text, i + 1, close, primaryColor, onSurfaceVariant, outline, surfaceHigh, preserveDelimiters)
                                pop()
                            }
                            if (preserveDelimiters) {
                                pushStyle(delimiterStyle)
                                append('*')
                                pop()
                            }
                            i = close + 1
                            continue
                        }
                    }
                }
            }

            // 4. Inline hashtag (#tag)
            if (ch == '#' && (i == start || text[i - 1].isWhitespace())) {
                val match = tagRegex.matchAt(text, i)
                if (match != null && match.range.last < end) {
                    pushStyle(SpanStyle(color = onSurfaceVariant, fontWeight = FontWeight.Medium))
                    append(match.value)
                    pop()
                    i = match.range.last + 1
                    continue
                }
            }

            append(ch)
            i++
        }
    }

    private fun findMatchingDoubleStar(text: String, searchFrom: Int, end: Int): Int {
        var idx = searchFrom
        while (idx + 1 < end) {
            if (text[idx] == '*' && text[idx + 1] == '*') {
                return idx
            }
            idx++
        }
        return -1
    }

    private fun findMatchingSingleStar(text: String, searchFrom: Int, end: Int): Int {
        var k = searchFrom
        while (k < end) {
            if (text[k] == '*') {
                val run = countStarsRight(text, k).coerceAtMost(end - k)
                when {
                    run == 1 -> return k
                    run == 2 -> {
                        // Embedded **bold** inside *italic*: skip paired ** if another ** follows before end
                        val nextDouble = text.indexOf("**", k + 2)
                        if (nextDouble != -1 && nextDouble + 1 < end) {
                            k = nextDouble + 2
                            continue
                        }
                        return -1
                    }
                    run >= 3 -> return k + run - 1
                }
            }
            k++
        }
        return -1
    }

    private fun countSingleStarsIn(slice: String): Int {
        var singles = 0
        var i = 0
        while (i < slice.length) {
            if (slice[i] == '*') {
                val run = countStarsRight(slice, i)
                if (run == 1) singles++
                i += run
            } else {
                i++
            }
        }
        return singles
    }

    private data class DelimitedSpan(val openStart: Int, val closeEnd: Int)

    private fun findEnclosingStarSpan(line: String, cursor: Int, needBold: Boolean): DelimitedSpan? {
        // Handle empty marker pairs directly straddling cursor first (**** for bold, ** for italic)
        val leftStars = countStarsLeft(line, cursor)
        val rightStars = countStarsRight(line, cursor)
        if (leftStars > 0 && rightStars > 0) {
            if (needBold && leftStars >= 2 && rightStars >= 2 && minOf(leftStars, rightStars) % 2 == 0 ||
                (needBold && leftStars == 3 && rightStars == 3)
            ) {
                return DelimitedSpan(cursor - 2, cursor + 2)
            }
            if (!needBold && minOf(leftStars, rightStars) % 2 == 1) {
                return DelimitedSpan(cursor - 1, cursor + 1)
            }
        }

        // Track outermost/nearest enclosing span using star-run parity
        var activeBoldStart: Int? = null
        var activeItalicStart: Int? = null

        var i = 0
        while (i < line.length) {
            if (line[i] != '*') {
                i++
                continue
            }
            val run = countStarsRight(line, i)
            val runEnd = i + run

            if (run == 4 && i + 2 == cursor) {
                // Handled above, skip so parity isn't skewed
                i = runEnd
                continue
            }

            if (run >= 3) {
                // Toggle both bold and italic
                if (activeBoldStart == null) {
                    if (runEnd <= cursor) activeBoldStart = i
                } else if (i >= cursor && needBold) {
                    return DelimitedSpan(activeBoldStart, i + 2)
                } else if (runEnd <= cursor) {
                    activeBoldStart = null
                }

                if (activeItalicStart == null) {
                    if (runEnd <= cursor) activeItalicStart = i
                } else if (i >= cursor && !needBold) {
                    return DelimitedSpan(activeItalicStart, i + 1)
                } else if (runEnd <= cursor) {
                    activeItalicStart = null
                }
            } else if (run == 2) {
                if (activeBoldStart == null) {
                    if (runEnd <= cursor) activeBoldStart = i
                } else if (i >= cursor && needBold) {
                    return DelimitedSpan(activeBoldStart, runEnd)
                } else if (runEnd <= cursor) {
                    activeBoldStart = null
                }
            } else if (run == 1) {
                if (activeItalicStart == null) {
                    if (runEnd <= cursor) activeItalicStart = i
                } else if (i >= cursor && !needBold) {
                    return DelimitedSpan(activeItalicStart, runEnd)
                } else if (runEnd <= cursor) {
                    activeItalicStart = null
                }
            }

            i = runEnd
        }
        return null
    }

    private fun findEnclosingStrikeSpan(line: String, cursor: Int): DelimitedSpan? {
        var openStart: Int? = null
        var i = 0
        while (i + 1 < line.length) {
            if (line[i] == '~' && line[i + 1] == '~') {
                if (openStart == null) {
                    if (i + 2 <= cursor) {
                        openStart = i
                    }
                } else {
                    if (i >= cursor) {
                        return DelimitedSpan(openStart, i + 2)
                    } else {
                        openStart = null
                    }
                }
                i += 2
            } else {
                i++
            }
        }
        return null
    }

    private fun countStarsLeft(text: String, pos: Int): Int {
        var count = 0
        var i = pos - 1
        while (i >= 0 && text[i] == '*') {
            count++
            i--
        }
        return count
    }

    private fun countStarsRight(text: String, pos: Int): Int {
        var count = 0
        var i = pos
        while (i < text.length && text[i] == '*') {
            count++
            i++
        }
        return count
    }

    private fun findLineStart(text: String, pos: Int): Int {
        if (pos <= 0) return 0
        val idx = text.lastIndexOf('\n', pos - 1)
        return if (idx < 0) 0 else idx + 1
    }

    private fun findLineEnd(text: String, pos: Int): Int {
        if (pos >= text.length) return text.length
        val idx = text.indexOf('\n', pos)
        return if (idx < 0) text.length else idx
    }

    private fun isWordChar(ch: Char): Boolean = ch.isLetterOrDigit() || ch == '_'
}
