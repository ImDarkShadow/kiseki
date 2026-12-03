package com.kiseki.app.util

object TextUtils {
    private val TRAILING_TAGS_REGEX = Regex("""(?:\s*#[a-zA-Z0-9_\u0080-\uFFFF-]+)+$""")

    /**
     * Strips trailing hashtag clusters from entry body for clean preview rendering.
     * Supports ASCII and Unicode tags (e.g., Bangla, Hindi).
     */
    fun stripTrailingTags(body: String): String {
        return body.replace(TRAILING_TAGS_REGEX, "").trim()
    }

    fun pluralize(count: Int, singular: String, plural: String = "${singular}s"): String {
        return "$count ${if (count == 1) singular else plural}"
    }
}
