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

    fun getMediaFile(fileName: String): File {
        mediaDir.mkdirs()
        return File(mediaDir, fileName)
    }

    fun deleteMediaFile(fileName: String): Boolean {
        val f = File(mediaDir, fileName)
        return if (f.exists()) f.delete() else true
    }

    fun clearTempCache() {
        try {
            cacheDir.listFiles()?.forEach { it.delete() }
            context.cacheDir.listFiles()?.filter { it.name.startsWith("kiseki_vid_") }?.forEach { it.delete() }
        } catch (_: Exception) {}
    }
}
