package com.kiseki.app.domain.model

object Constants {
    // Mood Colors & Palette
    val MOOD_PALETTE = mapOf(
        MoodLevel.TERRIBLE to "#E53935",
        MoodLevel.BAD to "#FB8C00",
        MoodLevel.NEUTRAL to "#FDD835",
        MoodLevel.GOOD to "#43A047",
        MoodLevel.AMAZING to "#1E88E5"
    )

    val MOOD_LABELS = mapOf(
        MoodLevel.TERRIBLE to "Awful",
        MoodLevel.BAD to "Bad",
        MoodLevel.NEUTRAL to "Neutral",
        MoodLevel.GOOD to "Good",
        MoodLevel.AMAZING to "Excellent"
    )

    fun getMoodColor(level: MoodLevel?): String =
        level?.let { MOOD_PALETTE[it] } ?: "#353535"

    fun getMoodColorCompose(level: MoodLevel): androidx.compose.ui.graphics.Color {
        return when (level) {
            MoodLevel.TERRIBLE -> androidx.compose.ui.graphics.Color(0xFFE53935)
            MoodLevel.BAD -> androidx.compose.ui.graphics.Color(0xFFFB8C00)
            MoodLevel.NEUTRAL -> androidx.compose.ui.graphics.Color(0xFFFDD835)
            MoodLevel.GOOD -> androidx.compose.ui.graphics.Color(0xFF43A047)
            MoodLevel.AMAZING -> androidx.compose.ui.graphics.Color(0xFF1E88E5)
        }
    }

    fun getMoodLabel(level: MoodLevel?): String =
        level?.let { MOOD_LABELS[it] } ?: "Not Set"

    // Argon2id KDF parameters
    const val ARGON2_MEMORY_KB = 65536 // 64 MB
    const val ARGON2_TIME_COST = 3     // 3 iterations
    const val ARGON2_PARALLELISM = 4   // 4 threads
    const val ARGON2_KEY_LEN_BYTES = 32 // 256 bits
    const val ARGON2_SALT_LEN_BYTES = 32

    // Session Lock timeout options
    data class SessionLockOption(val label: String, val timeoutMs: Long?)

    val SESSION_LOCK_OPTIONS = listOf(
        SessionLockOption("Immediately", 0L),
        SessionLockOption("1 minute", 60_000L),
        SessionLockOption("5 minutes (Default)", 300_000L),
        SessionLockOption("15 minutes", 900_000L),
        SessionLockOption("30 minutes", 1_800_000L),
        SessionLockOption("1 hour", 3_600_000L),
        SessionLockOption("Never", null)
    )

    const val DEFAULT_SESSION_LOCK_MS = 300_000L

    // Theme Mode options
    enum class ThemeMode(val id: String, val label: String) {
        SYSTEM("system", "System Default"),
        DARK("dark", "Dark Mode"),
        LIGHT("light", "Light Mode");

        companion object {
            fun fromId(id: String?): ThemeMode =
                entries.find { it.id.equals(id, ignoreCase = true) } ?: SYSTEM
        }
    }

    // Diary Font options
    enum class DiaryFont(val id: String, val label: String) {
        SANS("sans", "Sans-Serif"),
        SERIF("serif", "Serif (Editorial)"),
        MONO("mono", "Monospace (Typewriter)"),
        CASUAL("casual", "Casual (Journal)");

        companion object {
            fun fromId(id: String?): DiaryFont =
                entries.find { it.id.equals(id, ignoreCase = true) } ?: SANS
        }
    }

    val SUGGESTED_TAGS = listOf("gratitude", "reflection", "memory", "idea", "daily", "growth", "life", "goals")
}
