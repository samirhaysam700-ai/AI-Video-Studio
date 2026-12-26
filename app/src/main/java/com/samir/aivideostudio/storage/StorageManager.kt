package com.samir.aivideostudio.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.samir.aivideostudio.model.AppSettings
import com.samir.aivideostudio.model.ReferenceStyleProfile
import com.samir.aivideostudio.model.VideoProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class StorageManager(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val rootDir: File by lazy {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        File(base, "AI-Video-Studio").apply { mkdirs() }
    }

    val rawVideosDir: File get() = File(rootDir, "Raw-Videos").apply { mkdirs() }
    val styleReferencesDir: File get() = File(rootDir, "Style-References").apply { mkdirs() }
    val exportsDir: File get() = File(rootDir, "Exports").apply { mkdirs() }
    val stylesDir: File get() = File(rootDir, "Styles").apply { mkdirs() }
    val voiceoversDir: File get() = File(rootDir, "Voiceovers").apply { mkdirs() }
    val subtitlesDir: File get() = File(rootDir, "Subtitles").apply { mkdirs() }
    val projectsDir: File get() = File(rootDir, "Projects").apply { mkdirs() }
    val modelsDir: File get() = File(rootDir, "Whisper-Models").apply { mkdirs() }
    val tempDir: File get() = File(context.cacheDir, "ai_video_temp").apply { mkdirs() }

    private val settingsFile: File get() = File(rootDir, "app_settings.json")
    private val crashRecoveryFile: File get() = File(projectsDir, "_autosave_recovery.json")

    fun ensureFolderStructure(): Map<String, File> {
        return mapOf(
            "Raw-Videos" to rawVideosDir,
            "Style-References" to styleReferencesDir,
            "Exports" to exportsDir,
            "Styles" to stylesDir,
            "Voiceovers" to voiceoversDir,
            "Subtitles" to subtitlesDir,
            "Projects" to projectsDir
        )
    }

    suspend fun copyUriToFolder(uri: Uri, targetDir: File, prefix: String = "media"): File =
        withContext(Dispatchers.IO) {
            val originalName = queryDisplayName(uri) ?: "${prefix}_${System.currentTimeMillis()}.mp4"
            val sanitized = originalName.replace(Regex("[^a-zA-Z0-9._\\-\\u0600-\\u06FF]"), "_")
            val destFile = File(targetDir, "${System.currentTimeMillis()}_$sanitized")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output, bufferSize = 64 * 1024)
                }
            } ?: throw IllegalStateException("تعذر قراءة الملف المختار")
            destFile
        }

    fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    suspend fun saveProject(project: VideoProject): File = withContext(Dispatchers.IO) {
        val updated = project.copy(updatedAtMs = System.currentTimeMillis())
        val file = File(projectsDir, "${updated.id}.json")
        file.writeText(json.encodeToString(updated))
        crashRecoveryFile.writeText(json.encodeToString(updated))
        file
    }

    suspend fun loadAllProjects(): List<VideoProject> = withContext(Dispatchers.IO) {
        projectsDir.listFiles { f -> f.isFile && f.extension == "json" && !f.name.startsWith("_") }
            ?.mapNotNull { file ->
                runCatching { json.decodeFromString<VideoProject>(file.readText()) }.getOrNull()
            }
            ?.sortedByDescending { it.updatedAtMs }
            ?: emptyList()
    }

    suspend fun loadRecoveryProject(): VideoProject? = withContext(Dispatchers.IO) {
        if (!crashRecoveryFile.exists()) return@withContext null
        runCatching { json.decodeFromString<VideoProject>(crashRecoveryFile.readText()) }.getOrNull()
    }

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        File(projectsDir, "$projectId.json").delete()
    }

    suspend fun saveStyleProfile(profile: ReferenceStyleProfile): File = withContext(Dispatchers.IO) {
        val file = File(stylesDir, "${profile.id}.json")
        file.writeText(json.encodeToString(profile))
        file
    }

    suspend fun loadSettings(): AppSettings = withContext(Dispatchers.IO) {
        if (!settingsFile.exists()) return@withContext AppSettings()
        runCatching { json.decodeFromString<AppSettings>(settingsFile.readText()) }
            .getOrDefault(AppSettings())
    }

    suspend fun saveSettings(settings: AppSettings) = withContext(Dispatchers.IO) {
        settingsFile.writeText(json.encodeToString(settings))
    }

    suspend fun saveVideoToGallery(sourceFile: File, displayName: String): Uri? =
        withContext(Dispatchers.IO) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/AI-Video-Studio/Exports"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: return@withContext null
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, bufferSize = 64 * 1024)
                    }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                uri
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                null
            }
        }

    suspend fun cleanupTempFiles(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        tempDir.listFiles()?.forEach { file ->
            freed += file.length()
            file.deleteRecursively()
        }
        freed
    }

    fun calculateFolderSizeMb(dir: File): Double {
        val bytes = dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return bytes / (1024.0 * 1024.0)
    }
}
