package com.samir.aivideostudio.whisper

object WhisperNative {
    @Volatile
    var isLibraryLoaded: Boolean = false
        private set

    init {
        isLibraryLoaded = try {
            System.loadLibrary("whisper_jni")
            true
        } catch (t: Throwable) {
            false
        }
    }

    external fun initContext(modelPath: String): Long
    external fun freeContext(contextPtr: Long)
    external fun getSystemInfo(): String
    external fun fullTranscribe(
        contextPtr: Long,
        numThreads: Int,
        audioData: FloatArray,
        language: String
    ): String
}
