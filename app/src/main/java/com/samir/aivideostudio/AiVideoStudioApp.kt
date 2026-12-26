package com.samir.aivideostudio

import android.app.Application
import com.samir.aivideostudio.storage.StorageManager

class AiVideoStudioApp : Application() {
    lateinit var storageManager: StorageManager
        private set

    override fun onCreate() {
        super.onCreate()
        storageManager = StorageManager(this)
        storageManager.ensureFolderStructure()
    }
}
