package com.kiseki.app

import android.app.Application
import com.kiseki.app.data.storage.VaultStorage
import java.util.concurrent.Executors

class MainApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Purge any orphaned plaintext temp files (video playback, camera, backup imports)
        // left behind if the OS killed a previous unlocked session.
        Executors.newSingleThreadExecutor().execute {
            VaultStorage(this).clearTempCache()
        }
    }
}
