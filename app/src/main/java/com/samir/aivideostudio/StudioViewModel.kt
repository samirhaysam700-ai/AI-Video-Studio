package com.samir.aivideostudio

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.samir.aivideostudio.model.*
import com.samir.aivideostudio.storage.StorageManager
import com.samir.aivideostudio.video.*
import com.samir.aivideostudio.voiceover.VoiceoverEngine
import com.samir.aivideostudio.whisper.SubtitleExporter
import com.samir.aivideostudio.whisper.WhisperEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class StudioUiState(
    val currentProject: VideoProject = VideoProject(),
    val savedProjects: List<VideoProject> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val deviceCapabilities: DeviceVideoCapabilities = DeviceVideoCapabilities(false, false, false, 1920, 1080),
    val deviceRamGb: Double = 4.0,
    val recommendedModel: WhisperModelSpec = WhisperModelSpec.BASE,
    val downloadedModels: Set<WhisperModelSpec> = emptySet(),
    val modelDownloadProgress: Float = 0f,
    val modelDownloadLabel: String = "",
    val isDownloadingModel: Boolean = false,
    val isProcessing: Boolean = false,
    val processingProgress: Float = 0f,
    val processingStatus: String = "",
    val exportState: ExportProgressState = ExportProgressState(),
    val lastAnalysisSummary: String = "",
    val snackbarMessage: String? = null,
    val exportedSubtitlesPaths: Map<String, String> = emptyMap()
)

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    val storage = StorageManager(application)
    val whisperEngine = WhisperEngine(application, storage)
    val voiceoverEngine = VoiceoverEngine(application, storage)
    val exportEngine = VideoExportEngine(application, storage)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var exportJob: Job? = null
    private var downloadJob: Job? = null

    init {
        storage.ensureFolderStructure()
        refreshEnvironmentAndProjects()
    }

    fun refreshEnvironmentAndProjects() {
        viewModelScope.launch {
            val caps = VideoMetadataExtractor.detectDeviceCapabilities()
            val ram = whisperEngine.getTotalRamGb()
            val rec = whisperEngine.recommendModel()
            val downloaded = WhisperModelSpec.entries.filter { whisperEngine.isModelDownloaded(it) }.toSet()
            val settings = storage.loadSettings()
            val projects = storage.loadAllProjects()
            val recovery = storage.loadRecoveryProject()

            _uiState.update { state ->
                state.copy(
                    deviceCapabilities = caps,
                    deviceRamGb = ram,
                    recommendedModel = rec,
                    downloadedModels = downloaded,
                    settings = settings,
                    savedProjects = projects,
                    currentProject = if (state.currentProject.video.localPath.isBlank() && recovery != null) {
                        recovery
                    } else state.currentProject
                )
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun updateProject(transform: (VideoProject) -> VideoProject) {
        _uiState.update { state ->
            val updated = transform(state.currentProject).copy(updatedAtMs = System.currentTimeMillis())
            state.copy(currentProject = updated)
        }
        autoSaveCurrentProject()
    }

    fun createNewProject(name: String, aspectRatio: AspectRatioOption) {
        val project = VideoProject(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { "مشروع مونتاج جديد" },
            exportConfig = ExportConfig(aspectRatio = aspectRatio)
        )
        _uiState.update { it.copy(currentProject = project, lastAnalysisSummary = "", exportedSubtitlesPaths = emptyMap()) }
        autoSaveCurrentProject()
        showMessage("تم إنشاء المشروع: ${project.name}")
    }

    fun openProject(project: VideoProject) {
        _uiState.update { it.copy(currentProject = project) }
        showMessage("تم فتح المشروع: ${project.name}")
    }

    fun duplicateProject(project: VideoProject) {
        viewModelScope.launch {
            val copy = project.copy(
                id = UUID.randomUUID().toString(),
                name = "${project.name} (نسخة)",
                createdAtMs = System.currentTimeMillis(),
                updatedAtMs = System.currentTimeMillis()
            )
            storage.saveProject(copy)
            val all = storage.loadAllProjects()
            _uiState.update { it.copy(savedProjects = all, snackbarMessage = "تم نسخ المشروع") }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            storage.deleteProject(projectId)
            val all = storage.loadAllProjects()
            _uiState.update { it.copy(savedProjects = all, snackbarMessage = "تم حذف المشروع") }
        }
    }

    private fun autoSaveCurrentProject() {
        val proj = _uiState.value.currentProject
        if (!_uiState.value.settings.autoSaveEnabled) return
        viewModelScope.launch {
            storage.saveProject(proj)
            val all = storage.loadAllProjects()
            _uiState.update { it.copy(savedProjects = all) }
        }
    }

    fun importVideoFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, processingProgress = 0.2f, processingStatus = "جاري استيراد الفيديو من المعرض...") }
            try {
                val copied = storage.copyUriToFolder(uri, storage.rawVideosDir, "video")
                val displayName = storage.queryDisplayName(uri) ?: copied.name
                val meta = VideoMetadataExtractor.extract(copied, uri.toString(), displayName)
                updateProject { p ->
                    p.copy(
                        name = if (p.name == "مشروع جديد") displayName.substringBeforeLast('.') else p.name,
                        video = meta,
                        keepSegments = emptyList()
                    )
                }
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingProgress = 1f,
                        processingStatus = "",
                        snackbarMessage = "تم تحميل الفيديو بنجاح (${meta.width}x${meta.height})"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        snackbarMessage = "فشل استيراد الفيديو: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun importBackgroundMusic(uri: Uri) {
        viewModelScope.launch {
            try {
                val copied = storage.copyUriToFolder(uri, storage.voiceoversDir, "bgm")
                val name = storage.queryDisplayName(uri) ?: copied.name
                updateProject { p ->
                    p.copy(autoEdit = p.autoEdit.copy(backgroundMusicPath = copied.absolutePath, backgroundMusicName = name))
                }
                showMessage("تم إضافة موسيقى الخلفية: $name")
            } catch (e: Exception) {
                showMessage("فشل تحميل الموسيقى: ${e.localizedMessage}")
            }
        }
    }

    fun analyzeReferenceVideoFromUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, processingProgress = 0.1f, processingStatus = "جاري تحليل ألوان وسرعة الفيديو المرجعي...") }
            try {
                val copied = storage.copyUriToFolder(uri, storage.styleReferencesDir, "ref")
                val name = storage.queryDisplayName(uri) ?: copied.name
                val profile = StyleAnalyzer.analyzeReferenceVideo(copied.absolutePath, name) { p ->
                    _uiState.update { it.copy(processingProgress = 0.1f + p * 0.85f) }
                }
                storage.saveStyleProfile(profile)
                updateProject { it.copy(referenceStyle = profile) }
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingProgress = 1f,
                        snackbarMessage = "تم تحليل الستايل المرجعي بنجاح — تقدر تعدله أو تطبقه على الفيديو"
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isProcessing = false, snackbarMessage = "فشل تحليل الفيديو المرجعي: ${e.localizedMessage}") }
            }
        }
    }

    fun applyReferenceStyleToProject() {
        val style = _uiState.value.currentProject.referenceStyle ?: return
        updateProject { p ->
            p.copy(
                colorGrade = p.colorGrade.copy(
                    presetName = style.name,
                    brightness = style.brightness,
                    contrast = style.contrast,
                    saturation = style.saturation,
                    warmth = style.warmth
                ),
                autoEdit = p.autoEdit.copy(
                    autoZoomIntensity = style.zoomIntensity,
                    transitionType = style.recommendedTransition
                ),
                captionConfig = p.captionConfig.copy(
                    style = style.recommendedCaptionStyle,
                    positionY = style.subtitlePositionY
                )
            )
        }
        showMessage("تم تطبيق ستايل الفيديو المرجعي على مشروعك!")
    }

    /**
     * One-tap full AI automatic editing pipeline ("مونتاج تلقائي بالذكاء الاصطناعي"):
     * 1) Silence removal & smart jump cuts
     * 2) On-device ML Kit face tracking & smart reframing
     * 3) Local Whisper.cpp transcription (if model downloaded)
     * 4) Apply style, color grade, and motion graphics
     */
    fun runFullAutoEditPipeline(onCompleteNavigateToPreview: () -> Unit = {}) {
        val project = _uiState.value.currentProject
        if (project.video.localPath.isBlank() || !File(project.video.localPath).exists()) {
            showMessage("اختار فيديو من المعرض الأول عشان نبدأ المونتاج التلقائي")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, processingProgress = 0.05f, processingStatus = "بدء المونتاج التلقائي بالذكاء الاصطناعي...") }
            val summaryParts = mutableListOf<String>()

            try {
                // Step 1: Silence Removal & Smart Jump Cuts
                if (project.autoEdit.removeSilence || project.autoEdit.smartJumpCuts) {
                    _uiState.update { it.copy(processingStatus = "1/4 تحليل الصوت وإزالة فترات الصمت...", processingProgress = 0.15f) }
                    val report = AudioAnalyzer.analyzeSilenceAndPacing(
                        videoPath = project.video.localPath,
                        durationMs = project.video.durationMs,
                        silenceThresholdDb = project.autoEdit.silenceThresholdDb,
                        minSilenceMs = project.autoEdit.minSilenceMs
                    ) { p ->
                        _uiState.update { it.copy(processingProgress = 0.15f + p * 0.25f) }
                    }
                    updateProject { it.copy(keepSegments = report.keepSegments) }
                    val removedSec = report.removedSilenceMs / 1000.0
                    summaryParts.add("قص ${report.jumpCutCount} لقطة وإزالة ${String.format("%.1f", removedSec)} ثانية صمت")
                }

                // Step 2: On-device Face Tracking
                if (project.autoEdit.faceTracking || project.autoEdit.smartReframing) {
                    _uiState.update { it.copy(processingStatus = "2/4 تتبع الوجه وضبط الكادر الذكي...", processingProgress = 0.45f) }
                    val face = FaceTrackerAnalyzer.analyzeFaces(project.video.localPath, project.video.durationMs)
                    updateProject { it.copy(faceTrack = face) }
                    summaryParts.add(if (face.detected) "تم تتبع الوجه وضبط الكادر تلقائياً" else "تم ضبط الكادر على المنتصف")
                }

                // Step 3: Whisper.cpp local transcription if model is downloaded
                val model = _uiState.value.settings.selectedWhisperModel
                if (project.autoEdit.autoSubtitles && whisperEngine.isModelDownloaded(model)) {
                    _uiState.update { it.copy(processingStatus = "3/4 تفريغ الصوت وكتابة الكابشن العربي...", processingProgress = 0.65f) }
                    val tr = whisperEngine.transcribeVideo(
                        videoPath = project.video.localPath,
                        modelSpec = model,
                        languageCode = project.detectedLanguage
                    ) { status, p ->
                        _uiState.update { it.copy(processingStatus = "3/4 $status", processingProgress = 0.65f + p * 0.25f) }
                    }
                    tr.onSuccess { res ->
                        updateProject { it.copy(captions = res.cues, detectedLanguage = res.detectedLanguage) }
                        summaryParts.add("توليد ${res.cues.size} جملة كابشن عربي")
                    }
                } else if (project.autoEdit.autoSubtitles) {
                    summaryParts.add("الكابشن: حمل موديل Whisper من شاشة التفريغ الصوتي للتفريغ التلقائي")
                }

                // Step 4: Finalize
                _uiState.update { it.copy(processingStatus = "4/4 تطبيق الألوان والموشن جرافيك...", processingProgress = 0.96f) }
                val summary = summaryParts.joinToString(" • ")
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        processingProgress = 1f,
                        processingStatus = "",
                        lastAnalysisSummary = summary,
                        snackbarMessage = "المونتاج التلقائي جاهز! شوف المعاينة أو صدّر الفيديو"
                    )
                }
                onCompleteNavigateToPreview()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        snackbarMessage = "حصل خطأ أثناء المونتاج التلقائي: ${e.localizedMessage}"
                    )
                }
            }
        }
    }

    fun downloadWhisperModel(spec: WhisperModelSpec) {
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            _uiState.update { it.copy(isDownloadingModel = true, modelDownloadProgress = 0f, modelDownloadLabel = "بدء تحميل ${spec.id.uppercase()}...") }
            val result = whisperEngine.downloadModel(spec) { p, label ->
                _uiState.update { it.copy(modelDownloadProgress = p, modelDownloadLabel = label) }
            }
            val downloaded = WhisperModelSpec.entries.filter { whisperEngine.isModelDownloaded(it) }.toSet()
            _uiState.update {
                it.copy(
                    isDownloadingModel = false,
                    modelDownloadProgress = if (result.isSuccess) 1f else 0f,
                    downloadedModels = downloaded,
                    snackbarMessage = if (result.isSuccess) {
                        "تم تحميل وحفظ موديل ${spec.id.uppercase()} بنجاح — جاهز للتفريغ بدون إنترنت!"
                    } else {
                        "فشل التحميل: ${result.exceptionOrNull()?.localizedMessage}"
                    }
                )
            }
            if (result.isSuccess) {
                updateSettings { it.copy(selectedWhisperModel = spec) }
            }
        }
    }

    fun deleteWhisperModel(spec: WhisperModelSpec) {
        whisperEngine.deleteModel(spec)
        val downloaded = WhisperModelSpec.entries.filter { whisperEngine.isModelDownloaded(it) }.toSet()
        _uiState.update {
            it.copy(
                downloadedModels = downloaded,
                snackbarMessage = "تم حذف موديل ${spec.id.uppercase()}"
            )
        }
    }

    fun cancelModelDownload() {
        downloadJob?.cancel()
        _uiState.update { it.copy(isDownloadingModel = false, modelDownloadLabel = "تم إلغاء التحميل") }
    }

    fun runWhisperTranscription(spec: WhisperModelSpec, languageCode: String) {
        val videoPath = _uiState.value.currentProject.video.localPath
        if (videoPath.isBlank()) {
            showMessage("اختار فيديو الأول عشان نفرّغ الصوت بتاعه")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, processingProgress = 0.05f, processingStatus = "بدء التفريغ الصوتي...") }
            val res = whisperEngine.transcribeVideo(videoPath, spec, languageCode) { status, p ->
                _uiState.update { it.copy(processingStatus = status, processingProgress = p) }
            }
            res.onSuccess { tr ->
                updateProject { it.copy(captions = tr.cues, detectedLanguage = tr.detectedLanguage) }
                val exported = SubtitleExporter.exportAllFormats(
                    storage.subtitlesDir,
                    _uiState.value.currentProject.name,
                    tr.cues,
                    _uiState.value.currentProject.captionConfig
                )
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        exportedSubtitlesPaths = exported.mapValues { e -> e.value.absolutePath },
                        snackbarMessage = "تم التفريغ بنجاح (${tr.cues.size} جملة) وحفظ SRT / ASS / TXT / JSON"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isProcessing = false, snackbarMessage = err.localizedMessage ?: "فشل التفريغ الصوتي")
                }
            }
        }
    }

    fun exportSubtitlesNow() {
        val proj = _uiState.value.currentProject
        if (proj.captions.isEmpty()) {
            showMessage("مفيش ترجمة حالياً للتصدير")
            return
        }
        viewModelScope.launch {
            val exported = SubtitleExporter.exportAllFormats(
                storage.subtitlesDir,
                proj.name,
                proj.captions,
                proj.captionConfig
            )
            _uiState.update {
                it.copy(
                    exportedSubtitlesPaths = exported.mapValues { e -> e.value.absolutePath },
                    snackbarMessage = "تم حفظ ملفات SRT و ASS و TXT و JSON في مجلد Subtitles"
                )
            }
        }
    }

    fun generateVoiceover() {
        val cfg = _uiState.value.currentProject.voiceover
        val customUrl = _uiState.value.settings.customEdgeTtsEndpoint
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, processingProgress = 0.35f, processingStatus = "جاري توليد التعليق الصوتي العربي...") }
            val res = voiceoverEngine.synthesize(cfg, customUrl)
            res.onSuccess { file ->
                updateProject { it.copy(voiceover = it.voiceover.copy(generatedAudioPath = file.absolutePath)) }
                _uiState.update {
                    it.copy(
                        isProcessing = false,
                        snackbarMessage = "تم توليد التعليق الصوتي بنجاح وحفظه في Voiceovers!"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(isProcessing = false, snackbarMessage = "فشل توليد التعليق الصوتي: ${err.localizedMessage}")
                }
            }
        }
    }

    fun previewVoiceover() {
        val path = _uiState.value.currentProject.voiceover.generatedAudioPath
        if (path.isNullOrBlank() || !File(path).exists()) {
            showMessage("ولّد التعليق الصوتي الأول عشان تسمعه")
            return
        }
        voiceoverEngine.playPreview(path, _uiState.value.currentProject.voiceover.volume)
    }

    fun stopVoiceoverPreview() {
        voiceoverEngine.stopPreview()
    }

    fun startExport() {
        val project = _uiState.value.currentProject
        if (project.video.localPath.isBlank()) {
            showMessage("اختار فيديو الأول قبل التصدير")
            return
        }
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    exportState = ExportProgressState(
                        isExporting = true,
                        progress = 0.01f,
                        statusMessage = "جاري بدء محرك Media3 Transformer..."
                    )
                )
            }
            val res = exportEngine.exportProject(project) { progress, eta, msg ->
                _uiState.update { state ->
                    state.copy(
                        exportState = state.exportState.copy(
                            isExporting = true,
                            progress = progress,
                            etaSeconds = eta,
                            statusMessage = msg
                        )
                    )
                }
            }
            res.onSuccess { (file, gallerySaved) ->
                updateProject { it.copy(lastExportedPath = file.absolutePath) }
                if (_uiState.value.settings.autoCleanupTempFiles) {
                    storage.cleanupTempFiles()
                }
                _uiState.update {
                    it.copy(
                        exportState = ExportProgressState(
                            isExporting = false,
                            progress = 1f,
                            statusMessage = if (gallerySaved) "تم التصدير والحفظ في المعرض بنجاح!" else "تم التصدير بنجاح!",
                            outputFilePath = file.absolutePath,
                            gallerySaved = gallerySaved
                        ),
                        snackbarMessage = "الفيديو جاهز! تم حفظه بدون علامة مائية"
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        exportState = ExportProgressState(
                            isExporting = false,
                            errorMessage = err.localizedMessage ?: "حصل خطأ أثناء التصدير"
                        ),
                        snackbarMessage = "فشل التصدير: ${err.localizedMessage}"
                    )
                }
            }
        }
    }

    fun cancelExport() {
        exportEngine.cancelExport()
        exportJob?.cancel()
        _uiState.update {
            it.copy(
                exportState = ExportProgressState(isExporting = false, statusMessage = "تم إلغاء التصدير"),
                snackbarMessage = "تم إلغاء عملية التصدير"
            )
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_uiState.value.settings)
        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch { storage.saveSettings(updated) }
    }

    fun cleanupTempFiles() {
        viewModelScope.launch {
            val freed = storage.cleanupTempFiles()
            val mb = freed / (1024.0 * 1024.0)
            showMessage("تم تنظيف الملفات المؤقتة (توفير ${String.format("%.2f", mb)} MB)")
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceoverEngine.stopPreview()
    }
}
