package com.kiseki.app.data.storage

import android.content.Context
import java.io.File

class VaultStorage(private val context: Context) {

    val vaultRoot: File by lazy {
        File(context.filesDir, "vault").apply { mkdirs() }
    }

    val metaFile: File by lazy {
        File(vaultRoot, "vault.meta")
    }

    val dbFile: File by lazy {
        File(vaultRoot, "vault.db")
    }

    val mediaDir: File by lazy {
        File(vaultRoot, "media/originals").apply { mkdirs() }
    }

    val cacheDir: File by lazy {
        File(context.cacheDir, "kiseki_media").apply { mkdirs() }
    }

    fun vaultExists(): Boolean {
        return metaFile.exists() && dbFile.exists()
    }

    fun initialize() {
        vaultRoot.mkdirs()
        mediaDir.mkdirs()
    }

    /**
     * Resolves [fileName] strictly within [mediaDir], preventing path traversal.
     */
    fun resolveMediaFile(fileName: String): File {
        if (fileName.isBlank()) {
            throw SecurityException("Invalid empty media file name")
        }
        val base = mediaDir.canonicalFile
        val target = File(base, fileName).canonicalFile
        if (target.parentFile != base) {
            throw SecurityException("Invalid media file path: $fileName")
        }
        return target
    }

    fun getMediaFile(fileName: String): File {
        mediaDir.mkdirs()
        return resolveMediaFile(fileName)
    }

    fun deleteMediaFile(fileName: String): Boolean {
        val f = try {
            resolveMediaFile(fileName)
        } catch (_: SecurityException) {
            return false
        }
        return if (f.exists()) f.delete() else true
    }

    fun clearTempCache() {
        try {
            cacheDir.listFiles()?.forEach { it.delete() }
            context.cacheDir.listFiles()?.forEach { file ->
                val name = file.name
                if (name.startsWith("kiseki_vid_") ||
                    name.startsWith("camera_") ||
                    name.startsWith("import_temp_") ||
                    name.startsWith("kiseki_backup_") ||
                    name.startsWith("kiseki_journal_") ||
                    name.startsWith("kiseki_export_")
                ) {
                    file.delete()
                }
            }
        } catch (_: Exception) {
        }
    }
}
