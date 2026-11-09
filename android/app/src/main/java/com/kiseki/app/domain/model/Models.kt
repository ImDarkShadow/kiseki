package com.kiseki.app.domain.model

typealias UUID = String
typealias ISODate = String       // "YYYY-MM-DD"
typealias ISODateTime = String   // ISO 8601 UTC

enum class MoodLevel(val value: Int) {
    TERRIBLE(1),
    BAD(2),
    NEUTRAL(3),
    GOOD(4),
    AMAZING(5);

    companion object {
        fun fromInt(v: Int?): MoodLevel? = entries.find { it.value == v }
    }
}

enum class EntryType(val value: String) {
    JOURNAL("journal"),
    NOTE("note"),
    MEMORY("memory"),
    QUOTE("quote");

    companion object {
        fun fromString(s: String?): EntryType =
            entries.find { it.value.equals(s, ignoreCase = true) } ?: JOURNAL
    }
}

enum class MediaType(val value: String) {
    PHOTO("photo"),
    VIDEO("video"),
    AUDIO("audio"),
    DOCUMENT("document");

    companion object {
        fun fromString(s: String?): MediaType =
            entries.find { it.value.equals(s, ignoreCase = true) } ?: PHOTO
    }
}

data class JournalEntry(
    val id: UUID,
    val date: ISODate,
    val title: String?,
    val body: String,
    val wordCount: Int,
    val entryType: EntryType = EntryType.JOURNAL,
    val localDate: ISODate = date,
    val createdAt: ISODateTime,
    val updatedAt: ISODateTime,
    val deletedAt: ISODateTime? = null,
    val media: List<MediaAttachment> = emptyList(),
    val tags: List<Tag> = emptyList()
)

data class MoodRecord(
    val id: UUID,
    val date: ISODate,
    val mood: MoodLevel,
    val color: String,
    val note: String? = null,
    val entryId: UUID? = null,
    val createdAt: ISODateTime,
    val updatedAt: ISODateTime,
    val deletedAt: ISODateTime? = null
)

data class DailySummary(
    val date: ISODate,
    val mood: MoodLevel? = null,
    val color: String? = null,
    val entryCount: Int = 0,
    val mediaCount: Int = 0,
    val wordCount: Int = 0,
    val updatedAt: ISODateTime
)

data class MediaAttachment(
    val id: UUID,
    val entryId: UUID,
    val mediaType: MediaType = MediaType.PHOTO,
    val mimeType: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val originalSizeBytes: Long,
    val width: Int? = null,
    val height: Int? = null,
    val durationMs: Long? = null,
    val thumbnailId: UUID? = null,
    val sortOrder: Int = 0,
    val createdAt: ISODateTime,
    val updatedAt: ISODateTime,
    val deletedAt: ISODateTime? = null
)

data class Tag(
    val id: UUID,
    val name: String,
    val color: String? = null,
    val createdAt: ISODateTime,
    val updatedAt: ISODateTime,
    val deletedAt: ISODateTime? = null
)

data class DayPixel(
    val date: ISODate,
    val mood: MoodLevel? = null,
    val color: String? = null,
    val entryCount: Int = 0,
    val wordCount: Int = 0,
    val mediaCount: Int = 0
)

sealed class StorylineItem {
    data class YearHeader(val year: Int) : StorylineItem()
    data class MonthHeader(val year: Int, val month: Int) : StorylineItem()
    data class EntryItem(val entry: JournalEntry) : StorylineItem()
}

data class SearchResult(
    val entry: JournalEntry,
    val snippet: String,
    val rank: Double
)

data class StreakStats(
    val currentStreak: Int,
    val longestStreak: Int
)

data class VaultStats(
    val currentStreak: Int,
    val longestStreak: Int,
    val totalDays: Int,
    val totalEntries: Int,
    val totalWords: Long
)

data class Quote(
    val author: String,
    val text: String
)

data class VaultMeta(
    val vaultVersion: Int = 1,
    val appVersion: String = "1.0",
    val vaultId: UUID,
    val createdAt: ISODateTime,
    val kdf: KdfMeta,
    val dbCipher: DbCipherMeta = DbCipherMeta(),
    val mediaEncryption: MediaEncMeta = MediaEncMeta(),
    val features: List<String> = listOf("sqlite-fts5")
) {
    data class KdfMeta(
        val algorithm: String = "argon2id",
        val version: Int = 19,
        val memoryCost: Int = 65536,
        val timeCost: Int = 3,
        val parallelism: Int = 4,
        val saltHex: String
    )

    data class DbCipherMeta(
        val algorithm: String = "sqlcipher-aes-256-cbc",
        val hmac: String = "sha512"
    )

    data class MediaEncMeta(
        val algorithm: String = "aes-256-gcm",
        val keySource: String = "hkdf-from-master"
    )
}
