package com.kiseki.app.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownFormatterTest {

    @Test
    fun toggleBoldOnSelectionWrapsAndUnwrapsCleanly() {
        val initial = TextFieldValue("Hello world", TextRange(6, 11))
        val bolded = MarkdownFormatter.toggleInlineFormat(initial, InlineStyle.BOLD)
        assertEquals("Hello **world**", bolded.text)
        assertEquals(TextRange(8, 13), bolded.selection)
        assertTrue(MarkdownFormatter.detectActiveMarkdownState(bolded).isBold)

        val unbolded = MarkdownFormatter.toggleInlineFormat(bolded, InlineStyle.BOLD)
        assertEquals("Hello world", unbolded.text)
        assertEquals(TextRange(6, 11), unbolded.selection)
        assertFalse(MarkdownFormatter.detectActiveMarkdownState(unbolded).isBold)
    }

    @Test
    fun combineBoldAndItalicAndToggleOneOff() {
        val initial = TextFieldValue("important", TextRange(0, 9))
        val bold = MarkdownFormatter.toggleInlineFormat(initial, InlineStyle.BOLD)
        assertEquals("**important**", bold.text)
        assertEquals(TextRange(2, 11), bold.selection)

        val boldItalic = MarkdownFormatter.toggleInlineFormat(bold, InlineStyle.ITALIC)
        assertEquals("***important***", boldItalic.text)
        assertEquals(TextRange(3, 12), boldItalic.selection)
        val active = MarkdownFormatter.detectActiveMarkdownState(boldItalic)
        assertTrue(active.isBold)
        assertTrue(active.isItalic)

        val italicOnly = MarkdownFormatter.toggleInlineFormat(boldItalic, InlineStyle.BOLD)
        assertEquals("*important*", italicOnly.text)
        assertEquals(TextRange(1, 10), italicOnly.selection)
        val activeAfter = MarkdownFormatter.detectActiveMarkdownState(italicOnly)
        assertFalse(activeAfter.isBold)
        assertTrue(activeAfter.isItalic)
    }

    @Test
    fun collapsedCursorInsertExitAndUnwrapBehavior() {
        // Empty line: insert **** with cursor in middle, tapping again removes it
        val empty = TextFieldValue("", TextRange(0))
        val inserted = MarkdownFormatter.toggleInlineFormat(empty, InlineStyle.BOLD)
        assertEquals("****", inserted.text)
        assertEquals(TextRange(2), inserted.selection)
        assertTrue(MarkdownFormatter.detectActiveMarkdownState(inserted).isBold)

        val cancelled = MarkdownFormatter.toggleInlineFormat(inserted, InlineStyle.BOLD)
        assertEquals("", cancelled.text)
        assertEquals(TextRange(0), cancelled.selection)

        // End of typed bold text right before closing ** exits bold cleanly
        val typedBold = TextFieldValue("**word**", TextRange(6))
        val exited = MarkdownFormatter.toggleInlineFormat(typedBold, InlineStyle.BOLD)
        assertEquals("**word**", exited.text)
        assertEquals(TextRange(8), exited.selection)
        assertFalse(MarkdownFormatter.detectActiveMarkdownState(exited).isBold)

        // Middle of bold word unwraps markers while preserving cursor inside word
        val midBold = TextFieldValue("**hello**", TextRange(4))
        val unwrapped = MarkdownFormatter.toggleInlineFormat(midBold, InlineStyle.BOLD)
        assertEquals("hello", unwrapped.text)
        assertEquals(TextRange(2), unwrapped.selection)

        // Middle of plain word wraps the word
        val midPlain = TextFieldValue("hello world", TextRange(2))
        val wrappedWord = MarkdownFormatter.toggleInlineFormat(midPlain, InlineStyle.ITALIC)
        assertEquals("*hello* world", wrappedWord.text)
        assertEquals(TextRange(3), wrappedWord.selection)
    }

    @Test
    fun strikethroughTogglesCleanly() {
        val initial = TextFieldValue("mistake", TextRange(0, 7))
        val struck = MarkdownFormatter.toggleInlineFormat(initial, InlineStyle.STRIKETHROUGH)
        assertEquals("~~mistake~~", struck.text)
        assertTrue(MarkdownFormatter.detectActiveMarkdownState(struck).isStrikethrough)

        val unstruck = MarkdownFormatter.toggleInlineFormat(struck, InlineStyle.STRIKETHROUGH)
        assertEquals("mistake", unstruck.text)
        assertFalse(MarkdownFormatter.detectActiveMarkdownState(unstruck).isStrikethrough)
    }

    @Test
    fun linePrefixQuoteAndBulletToggleAndSwitchCleanly() {
        val midCursor = TextFieldValue("First thought", TextRange(5))
        val bulleted = MarkdownFormatter.toggleLinePrefix(midCursor, "- ")
        assertEquals("- First thought", bulleted.text)
        assertEquals(TextRange(7), bulleted.selection)
        assertTrue(MarkdownFormatter.detectActiveMarkdownState(bulleted).isBullet)

        // Switch bullet directly to quote without doubling prefixes
        val quoted = MarkdownFormatter.toggleLinePrefix(bulleted, "> ")
        assertEquals("> First thought", quoted.text)
        assertEquals(TextRange(7), quoted.selection)
        assertTrue(MarkdownFormatter.detectActiveMarkdownState(quoted).isQuote)
        assertFalse(MarkdownFormatter.detectActiveMarkdownState(quoted).isBullet)

        // Toggle quote off
        val plain = MarkdownFormatter.toggleLinePrefix(quoted, "> ")
        assertEquals("First thought", plain.text)
        assertEquals(TextRange(5), plain.selection)
    }

    @Test
    fun handleMarkdownNewlineContinuesAndExitsList() {
        val oldList = TextFieldValue("- Buy milk", TextRange(10))
        val typedNewline = TextFieldValue("- Buy milk\n", TextRange(11))
        val continued = MarkdownFormatter.handleMarkdownNewline(oldList, typedNewline)
        assertEquals("- Buy milk\n- ", continued.text)
        assertEquals(TextRange(13), continued.selection)

        val emptyItem = TextFieldValue("- Buy milk\n- ", TextRange(13))
        val exitNewline = TextFieldValue("- Buy milk\n- \n", TextRange(14))
        val exited = MarkdownFormatter.handleMarkdownNewline(emptyItem, exitNewline)
        assertEquals("- Buy milk\n", exited.text)
        assertEquals(TextRange(11), exited.selection)

        // Pressing Enter while inside closing markers keeps closing markers on the completed line
        val boldBeforeNewline = TextFieldValue("***Both***", TextRange(7))
        val pressedEnter = TextFieldValue("***Both\n***", TextRange(8))
        val closedCleanly = MarkdownFormatter.handleMarkdownNewline(boldBeforeNewline, pressedEnter)
        assertEquals("***Both***\n", closedCleanly.text)
        assertEquals(TextRange(11), closedCleanly.selection)

        // Pressing Enter inside empty markers cleans them up cleanly
        val emptyMarkers = TextFieldValue("****", TextRange(2))
        val enterEmpty = TextFieldValue("**\n**", TextRange(3))
        val cleaned = MarkdownFormatter.handleMarkdownNewline(emptyMarkers, enterEmpty)
        assertEquals("\n", cleaned.text)
        assertEquals(TextRange(1), cleaned.selection)
    }

    @Test
    fun inlineParserHandlesTripleStarsNestedAndHorizontalRuleChecks() {
        assertFalse(MarkdownFormatter.isHorizontalRule("***bold italic***"))
        assertFalse(MarkdownFormatter.isHorizontalRule("-- text"))
        assertTrue(MarkdownFormatter.isHorizontalRule("---"))
        assertTrue(MarkdownFormatter.isHorizontalRule("* * *"))

        val parsed = MarkdownFormatter.parseInlineMarkdown(
            text = "***wow*** ~~**strikeBold**~~",
            primaryColor = Color.Blue,
            onSurfaceVariant = Color.Gray,
            outline = Color.DarkGray,
            surfaceHigh = Color.LightGray,
            preserveDelimiters = false
        )
        assertEquals("wow strikeBold", parsed.text)
        assertTrue(parsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start == 0 && it.end == 3 })
        assertTrue(parsed.spanStyles.any { it.item.fontStyle == FontStyle.Italic && it.start == 0 && it.end == 3 })
        assertTrue(parsed.spanStyles.any { it.item.textDecoration == TextDecoration.LineThrough && it.start == 4 && it.end == 14 })
        assertTrue(parsed.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start == 4 && it.end == 14 })

        val raw = "**hello** *world* ~~nope~~"
        val preserved = MarkdownFormatter.parseInlineMarkdown(
            text = raw,
            primaryColor = Color.Blue,
            onSurfaceVariant = Color.Gray,
            outline = Color.DarkGray,
            surfaceHigh = Color.LightGray,
            preserveDelimiters = true
        )
        assertEquals(raw.length, preserved.text.length)
        assertEquals(raw, preserved.text)
    }

    @Test
    fun previewFormatsInlineAndSkipsBlankLines() {
        val sample = "**crisp** and *steady*\n\n> Small step\n- Walk"
        val preview = MarkdownFormatter.formatMarkdownPreview(
            text = sample,
            primaryColor = Color.Blue,
            onSurfaceVariant = Color.Gray,
            outline = Color.DarkGray,
            surfaceHigh = Color.LightGray
        )
        assertEquals("crisp and steady\nSmall step\n• Walk", preview.text)
        assertTrue(preview.spanStyles.any { it.item.fontWeight == FontWeight.Bold && it.start == 0 && it.end == 5 })
        assertTrue(preview.spanStyles.any { it.item.fontStyle == FontStyle.Italic && it.start == 10 && it.end == 16 })
    }
}
