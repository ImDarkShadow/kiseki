package com.kiseki.app.util

import org.junit.Assert.assertEquals
import org.junit.Test

class TextUtilsTest {

    @Test
    fun testStripTrailingTagsAsciiAndUnicode() {
        assertEquals("Had a peaceful morning.", TextUtils.stripTrailingTags("Had a peaceful morning. #gratitude #daily"))
        assertEquals("Reflection on growth", TextUtils.stripTrailingTags("Reflection on growth #বাংলা #हिन्दी"))
        assertEquals("Inline #tag remains untouched\nSecond line", TextUtils.stripTrailingTags("Inline #tag remains untouched\nSecond line #end"))
        assertEquals("", TextUtils.stripTrailingTags("#onlytag"))
    }

    @Test
    fun testPluralize() {
        assertEquals("0 words", TextUtils.pluralize(0, "word"))
        assertEquals("1 word", TextUtils.pluralize(1, "word"))
        assertEquals("42 words", TextUtils.pluralize(42, "word"))
        assertEquals("1 entry", TextUtils.pluralize(1, "entry", "entries"))
        assertEquals("3 entries", TextUtils.pluralize(3, "entry", "entries"))
    }
}
