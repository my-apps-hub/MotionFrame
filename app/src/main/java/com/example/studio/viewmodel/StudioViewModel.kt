package com.example.studio.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.studio.data.DemoPresets
import com.example.studio.data.FontPairingPreset
import com.example.studio.data.ProjectStorageManager
import com.example.studio.data.StudioColorPalette
import com.example.studio.data.TextStylePreset
import com.example.studio.engine.AfterEffectsScriptExporter
import com.example.studio.engine.AudioTrackEngine
import com.example.studio.engine.CustomFontManager
import com.example.studio.engine.KineticCanvasRenderer
import com.example.studio.engine.LayoutAndCameraSolver
import com.example.studio.engine.MotionPresetId
import com.example.studio.engine.MotionPresetsEngine
import com.example.studio.engine.StageBackgroundRenderer
import com.example.studio.engine.TypographyLayoutEngine
import com.example.studio.engine.VideoExporter
import com.example.studio.engine.WordBitmapCache
import com.example.studio.model.AlignAction
import com.example.studio.model.AlignReferenceMode
import com.example.studio.model.AspectRatioPreset
import com.example.studio.model.BackgroundMode
import com.example.studio.model.BreakExitAnimation
import com.example.studio.model.CameraKeyframe
import com.example.studio.model.CameraSettings
import com.example.studio.model.CinematicFxConfig
import com.example.studio.model.CinematicParam
import com.example.studio.model.CustomFontEntry
import com.example.studio.model.DestructionFxConfig
import com.example.studio.model.DestructionParam
import com.example.studio.model.DeterministicShakeConfig
import com.example.studio.model.DirectionalBlurMode
import com.example.studio.model.EasingType
import com.example.studio.model.EnterAnimation
import com.example.studio.model.ExportBackgroundOverride
import com.example.studio.model.ExportFormat
import com.example.studio.model.ExportRangeMode
import com.example.studio.model.ExportSettings
import com.example.studio.model.ExportState
import com.example.studio.model.KeyframeClipboard
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticFont
import com.example.studio.model.KineticProject
import com.example.studio.model.LayerBlendMode
import com.example.studio.model.LinkRelation
import com.example.studio.model.MaskKeyframe
import com.example.studio.model.MatteMode
import com.example.studio.model.MotionDirection
import com.example.studio.model.MotionHandleKind
import com.example.studio.model.MotionPathKeyframe
import com.example.studio.model.ProMotionConfig
import com.example.studio.model.ProMotionParam
import com.example.studio.model.RevealContentMode
import com.example.studio.model.ScalarKeyframe
import com.example.studio.model.SelectedKeyframeRef
import com.example.studio.model.ShapeLayer
import com.example.studio.model.ShapeLayerType
import com.example.studio.model.SpotlightKeyframe
import com.example.studio.model.StageBackgroundConfig
import com.example.studio.model.StageBackgroundType
import com.example.studio.model.StaggerOrder
import com.example.studio.model.TextStyleConfig
import com.example.studio.model.TimelineMarker
import com.example.studio.model.TransformTrack
import com.example.studio.model.TypographyBlueprint
import com.example.studio.model.containsArabic
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil

enum class StudioInspectorTab {
    SCRIPT_BLOCKS,
    BLOCK_FX,
    CAMERA_BG,
    THEMES,
    EXPORT
}

data class StudioUiState(
    val project: KineticProject = DemoPresets.arabicShowcase(),
    val selectedBlockId: String? = DemoPresets.arabicShowcase().blocks.getOrNull(1)?.id,
    val selectedBlockIds: Set<String> = DemoPresets.arabicShowcase().blocks.getOrNull(1)?.id?.let { setOf(it) } ?: emptySet(),
    val isMultiSelectMode: Boolean = false,
    val keyframeClipboard: KeyframeClipboard? = null,
    val currentTimeSec: Float = 0f,
    val isPlaying: Boolean = true,
    val isLooping: Boolean = true,
    val isLoadingAudio: Boolean = false,
    val audioStatusMessage: String? = null,
    val activeTab: StudioInspectorTab = StudioInspectorTab.SCRIPT_BLOCKS,
    val exportState: ExportState = ExportState.Idle,
    val isExportModalOpen: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val visibleTransformTracks: Set<TransformTrack> = emptySet(),
    val selectedKeyframe: SelectedKeyframeRef? = null,
    val statusToast: String? = null,
    val hasAutoSaved: Boolean = false
) {
    val selectedBlock: KineticBlock?
        get() = project.blocks.firstOrNull { it.id == selectedBlockId } ?: project.blocks.firstOrNull()
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    val fontManager = CustomFontManager(application.applicationContext)
    val bitmapCache = WordBitmapCache(application.applicationContext, fontManager)
    val stageRenderer = StageBackgroundRenderer(application.applicationContext)
    val renderer = KineticCanvasRenderer(bitmapCache, stageRenderer)
    private val storageManager = ProjectStorageManager(application.applicationContext)
    private val exporter = VideoExporter(application.applicationContext, bitmapCache, stageRenderer)
    private val aeExporter = AfterEffectsScriptExporter(application.applicationContext, bitmapCache)
    private val audioEngine = AudioTrackEngine(application.applicationContext)

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val undoStack = ArrayDeque<KineticProject>()
    private val redoStack = ArrayDeque<KineticProject>()
    private val maxHistorySize = 60
    private var pendingTransactionBefore: KineticProject? = null

    private var exportJob: Job? = null
    private var autoSaveJob: Job? = null
    private var toastClearJob: Job? = null
    private var textTypingCommitJob: Job? = null

    init {
        val restoredFonts = fontManager.restoreSavedFonts()
        viewModelScope.launch {
            val autoSaved = storageManager.loadAutoSave(restoredFonts)
            if (autoSaved != null) {
                val firstId = autoSaved.blocks.firstOrNull()?.id
                _uiState.update { state ->
                    state.copy(
                        project = autoSaved,
                        selectedBlockId = firstId,
                        selectedBlockIds = firstId?.let { setOf(it) } ?: emptySet(),
                        currentTimeSec = 0f,
                        hasAutoSaved = true,
                        statusToast = "Restored auto-saved session"
                    )
                }
                scheduleToastClear()
            } else if (restoredFonts.isNotEmpty()) {
                _uiState.update { state ->
                    state.copy(project = state.project.copy(customFonts = restoredFonts))
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.releasePlayer()
        renderer.releasePools()
        bitmapCache.clearCache()
    }

    // --- Undo / Redo History & Clean Edit Transactions ---

    fun beginEditTransaction() {
        if (pendingTransactionBefore == null) {
            pendingTransactionBefore = _uiState.value.project
        }
    }

    fun commitEditTransaction() {
        val before = pendingTransactionBefore ?: return
        pendingTransactionBefore = null
        val after = _uiState.value.project
        if (before != after) {
            pushUndoSnapshot(before)
            scheduleAutoSave()
        }
    }

    private fun pushUndoSnapshot(snapshot: KineticProject) {
        undoStack.addLast(snapshot)
        while (undoStack.size > maxHistorySize) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        syncHistoryFlags()
    }

    private fun syncHistoryFlags() {
        _uiState.update {
            it.copy(
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun undo() {
        commitEditTransaction()
        if (undoStack.isEmpty()) return
        val current = _uiState.value.project
        val previous = undoStack.removeLast()
        redoStack.addLast(current)
        val preservedAudio = current.audioTrack
        val restored = previous.copy(
            audioTrack = preservedAudio ?: previous.audioTrack,
            customFonts = current.customFonts
        )
        _uiState.update { state ->
            val validSel = restored.blocks.firstOrNull { it.id == state.selectedBlockId }?.id
                ?: restored.blocks.firstOrNull()?.id
            val validIds = state.selectedBlockIds.filter { id -> restored.blocks.any { it.id == id } }.toSet()
                .ifEmpty { validSel?.let { setOf(it) } ?: emptySet() }
            state.copy(
                project = restored,
                selectedBlockId = validSel,
                selectedBlockIds = validIds,
                selectedKeyframe = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusToast = "Undo"
            )
        }
        scheduleAutoSave()
        scheduleToastClear()
    }

    fun redo() {
        commitEditTransaction()
        if (redoStack.isEmpty()) return
        val current = _uiState.value.project
        val next = redoStack.removeLast()
        undoStack.addLast(current)
        val preservedAudio = current.audioTrack
        val restored = next.copy(
            audioTrack = preservedAudio ?: next.audioTrack,
            customFonts = current.customFonts
        )
        _uiState.update { state ->
            val validSel = restored.blocks.firstOrNull { it.id == state.selectedBlockId }?.id
                ?: restored.blocks.firstOrNull()?.id
            val validIds = state.selectedBlockIds.filter { id -> restored.blocks.any { it.id == id } }.toSet()
                .ifEmpty { validSel?.let { setOf(it) } ?: emptySet() }
            state.copy(
                project = restored,
                selectedBlockId = validSel,
                selectedBlockIds = validIds,
                selectedKeyframe = null,
                canUndo = undoStack.isNotEmpty(),
                canRedo = redoStack.isNotEmpty(),
                statusToast = "Redo"
            )
        }
        scheduleAutoSave()
        scheduleToastClear()
    }

    private fun mutateProject(
        recordHistory: Boolean = true,
        transform: (KineticProject) -> KineticProject
    ) {
        val before = _uiState.value.project
        val after = transform(before)
        if (after == before) return
        if (recordHistory && pendingTransactionBefore == null) {
            pushUndoSnapshot(before)
        }
        _uiState.update { it.copy(project = after) }
        if (pendingTransactionBefore == null) {
            scheduleAutoSave()
        }
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(750L)
            storageManager.saveAutoSave(_uiState.value.project)
            _uiState.update { it.copy(hasAutoSaved = true) }
        }
    }

    fun showStatusToast(message: String) {
        _uiState.update { it.copy(statusToast = message) }
        scheduleToastClear()
    }

    private fun scheduleToastClear() {
        toastClearJob?.cancel()
        toastClearJob = viewModelScope.launch {
            delay(2600L)
            _uiState.update { it.copy(statusToast = null) }
        }
    }

    // --- Project Save / Load (.mframe.json + legacy .kine.json) & Audio Relink ---

    fun suggestedProjectFileName(): String {
        val safe = _uiState.value.project.name
            .replace(Regex("[^A-Za-z0-9_\\-]"), "_")
            .ifBlank { "Project" }
        val prefixed = if (safe.startsWith("MotionFrame", ignoreCase = true)) safe else "MotionFrame_$safe"
        return "$prefixed.mframe.json"
    }

    fun saveProjectToUri(uri: Uri) {
        val snapshot = _uiState.value.project
        viewModelScope.launch {
            val res = storageManager.writeProjectToUri(uri, snapshot)
            res.onSuccess {
                showStatusToast("Saved .mframe.json project")
            }.onFailure { err ->
                showStatusToast("Save failed: ${err.message ?: "error"}")
            }
        }
    }

    fun loadProjectFromUri(uri: Uri) {
        viewModelScope.launch {
            val availableFonts = fontManager.restoreSavedFonts()
            val res = storageManager.readProjectFromUri(uri, availableFonts)
            res.onSuccess { loaded ->
                pushUndoSnapshot(_uiState.value.project)
                audioEngine.clear()
                bitmapCache.clearCache()
                val firstId = loaded.blocks.firstOrNull()?.id
                _uiState.update { state ->
                    state.copy(
                        project = loaded,
                        selectedBlockId = firstId,
                        selectedBlockIds = firstId?.let { setOf(it) } ?: emptySet(),
                        currentTimeSec = 0f,
                        isPlaying = false,
                        selectedKeyframe = null,
                        exportState = ExportState.Idle,
                        statusToast = "Opened \"${loaded.name}\""
                    )
                }
                scheduleAutoSave()
                scheduleToastClear()
            }.onFailure { err ->
                showStatusToast("Open failed: ${err.message ?: "Invalid .mframe.json / .kine.json"}")
            }
        }
    }

    fun dismissAudioRelinkPrompt() {
        mutateProject(recordHistory = false) { it.copy(audioRelinkName = null) }
    }

    // --- Custom Font Uploader (.ttf / .otf / .woff2) ---

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            val result = fontManager.importFontFromUri(uri)
            result.onSuccess { entry ->
                bitmapCache.clearCache()
                val selId = _uiState.value.selectedBlock?.id
                mutateProject(recordHistory = true) { proj ->
                    val existing = proj.customFonts.filterNot {
                        it.familyName.equals(entry.familyName, ignoreCase = true)
                    }
                    val updatedBlocks = proj.blocks.map { blk ->
                        if (blk.id == selId) blk.copy(customFontFamily = entry.familyName) else blk
                    }
                    proj.copy(
                        customFonts = existing + entry,
                        blocks = updatedBlocks
                    )
                }
                showStatusToast("Loaded font: ${entry.familyName}")
            }.onFailure { err ->
                showStatusToast(err.message ?: "Unable to load custom font")
            }
        }
    }

    fun removeCustomFont(entry: CustomFontEntry) {
        fontManager.removeFont(entry)
        bitmapCache.clearCache()
        mutateProject(recordHistory = true) { proj ->
            proj.copy(
                customFonts = proj.customFonts.filterNot { it.id == entry.id },
                blocks = proj.blocks.map { blk ->
                    if (blk.customFontFamily.equals(entry.familyName, ignoreCase = true)) {
                        blk.copy(customFontFamily = null)
                    } else blk
                }
            )
        }
        showStatusToast("Removed font: ${entry.familyName}")
    }

    fun selectBuiltInFont(font: KineticFont) {
        updateSelectedBlock(recordHistory = true) { it.copy(font = font, customFontFamily = null) }
    }

    fun selectCustomFont(familyName: String) {
        updateSelectedBlock(recordHistory = true) { it.copy(customFontFamily = familyName) }
    }

    // --- Presets & Navigation ---

    fun loadArabicPreset() {
        val currentAudio = _uiState.value.project.audioTrack
        val currentFonts = _uiState.value.project.customFonts
        val preset = DemoPresets.arabicShowcase().copy(audioTrack = currentAudio, customFonts = currentFonts)
        pushUndoSnapshot(_uiState.value.project)
        val selId = preset.blocks.getOrNull(1)?.id ?: preset.blocks.firstOrNull()?.id
        _uiState.update {
            it.copy(
                project = preset,
                selectedBlockId = selId,
                selectedBlockIds = selId?.let { id -> setOf(id) } ?: emptySet(),
                currentTimeSec = 0f,
                isPlaying = true,
                selectedKeyframe = null,
                exportState = ExportState.Idle
            )
        }
        scheduleAutoSave()
        audioEngine.seekTo(0f)
        audioEngine.syncPlayback(true, 0f)
    }

    fun loadEnglishPreset() {
        val currentAudio = _uiState.value.project.audioTrack
        val currentFonts = _uiState.value.project.customFonts
        val preset = DemoPresets.englishShowcase().copy(audioTrack = currentAudio, customFonts = currentFonts)
        pushUndoSnapshot(_uiState.value.project)
        val selId = preset.blocks.getOrNull(1)?.id ?: preset.blocks.firstOrNull()?.id
        _uiState.update {
            it.copy(
                project = preset,
                selectedBlockId = selId,
                selectedBlockIds = selId?.let { id -> setOf(id) } ?: emptySet(),
                currentTimeSec = 0f,
                isPlaying = true,
                selectedKeyframe = null,
                exportState = ExportState.Idle
            )
        }
        scheduleAutoSave()
        audioEngine.seekTo(0f)
        audioEngine.syncPlayback(true, 0f)
    }

    fun selectTab(tab: StudioInspectorTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    // --- Playback & AE Frame/Keyframe Navigation ---

    fun togglePlay() {
        var newPlaying = false
        var newTime = 0f
        _uiState.update { state ->
            val atEnd = state.currentTimeSec >= state.project.totalDuration - 0.05f
            newPlaying = !state.isPlaying
            newTime = if (newPlaying && atEnd) 0f else state.currentTimeSec
            state.copy(isPlaying = newPlaying, currentTimeSec = newTime)
        }
        if (newPlaying && newTime == 0f) {
            audioEngine.seekTo(0f)
        }
        audioEngine.syncPlayback(newPlaying, newTime)
    }

    fun pause() {
        _uiState.update { it.copy(isPlaying = false) }
        audioEngine.syncPlayback(false, _uiState.value.currentTimeSec)
    }

    fun restart() {
        _uiState.update { it.copy(currentTimeSec = 0f, isPlaying = true) }
        audioEngine.seekTo(0f)
        audioEngine.syncPlayback(true, 0f)
    }

    fun toggleLoop() {
        _uiState.update { it.copy(isLooping = !it.isLooping) }
    }

    fun stepFrames(deltaFrames: Int) {
        pause()
        val fps = _uiState.value.project.exportSettings.fps.coerceIn(24, 60)
        val dt = deltaFrames.toFloat() / fps.toFloat()
        val target = (_uiState.value.currentTimeSec + dt).coerceIn(0f, _uiState.value.project.totalDuration)
        seekTo(target, applySnap = false)
    }

    fun jumpToPreviousKeyframe() {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val times = blk.allKeyframeTimes()
        val prev = times.lastOrNull { it < state.currentTimeSec - 0.015f }
        if (prev != null) {
            pause()
            seekTo(prev, applySnap = false)
            showStatusToast("Prev Keyframe (J) · ${String.format(java.util.Locale.US, "%.2fs", prev)}")
        } else {
            showStatusToast("No earlier keyframe on layer")
        }
    }

    fun jumpToNextKeyframe() {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val times = blk.allKeyframeTimes()
        val next = times.firstOrNull { it > state.currentTimeSec + 0.015f }
        if (next != null) {
            pause()
            seekTo(next, applySnap = false)
            showStatusToast("Next Keyframe (K) · ${String.format(java.util.Locale.US, "%.2fs", next)}")
        } else {
            showStatusToast("No later keyframe on layer")
        }
    }

    fun toggleTransformTrack(track: TransformTrack) {
        _uiState.update { state ->
            val nextSet = if (track in state.visibleTransformTracks) {
                state.visibleTransformTracks - track
            } else {
                state.visibleTransformTracks + track
            }
            state.copy(
                visibleTransformTracks = nextSet,
                activeTab = if (nextSet.isNotEmpty()) StudioInspectorTab.BLOCK_FX else state.activeTab
            )
        }
        showStatusToast("${track.label} Track (${track.shortcutKey})")
    }

    fun revealAllKeyframedTracks() {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val animatedTracks = buildSet {
            if (blk.positionKeyframes.isNotEmpty()) add(TransformTrack.POSITION)
            if (blk.scaleKeyframes.isNotEmpty()) add(TransformTrack.SCALE)
            if (blk.rotationKeyframes.isNotEmpty()) add(TransformTrack.ROTATION)
            if (blk.opacityKeyframes.isNotEmpty()) add(TransformTrack.OPACITY)
        }
        val targetSet = if (animatedTracks.isEmpty()) {
            if (state.visibleTransformTracks.size == TransformTrack.entries.size) emptySet()
            else TransformTrack.entries.toSet()
        } else {
            if (state.visibleTransformTracks == animatedTracks) emptySet() else animatedTracks
        }
        _uiState.update {
            it.copy(
                visibleTransformTracks = targetSet,
                activeTab = if (targetSet.isNotEmpty()) StudioInspectorTab.BLOCK_FX else it.activeTab
            )
        }
        val msg = when {
            targetSet.isEmpty() -> "Collapsed transform tracks (U)"
            animatedTracks.isEmpty() -> "No keyframes yet — showing P/S/R/T (U)"
            else -> "Revealed ${animatedTracks.joinToString("/") { it.shortcutKey }} keyframes (U)"
        }
        showStatusToast(msg)
    }

    fun selectKeyframe(ref: SelectedKeyframeRef?) {
        _uiState.update { it.copy(selectedKeyframe = ref) }
    }

    fun upsertScalarKeyframeAtPlayhead(
        track: TransformTrack,
        value: Float,
        recordHistory: Boolean = false
    ) {
        val t = _uiState.value.currentTimeSec
        updateSelectedBlock(recordHistory = recordHistory) { blk ->
            when (track) {
                TransformTrack.SCALE -> blk.copy(scaleKeyframes = upsertScalarInList(blk.scaleKeyframes, t, value))
                TransformTrack.ROTATION -> blk.copy(rotationKeyframes = upsertScalarInList(blk.rotationKeyframes, t, value))
                TransformTrack.OPACITY -> blk.copy(opacityKeyframes = upsertScalarInList(blk.opacityKeyframes, t, value.coerceIn(0f, 100f)))
                TransformTrack.POSITION -> blk
            }
        }
    }

    fun addScalarKeyframeAtPlayhead(track: TransformTrack) {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t = state.currentTimeSec
        val currentVal = when (track) {
            TransformTrack.SCALE -> LayoutAndCameraSolver.evaluateScalarTrack(blk.scaleKeyframes, blk.easing, t, 100f)
            TransformTrack.ROTATION -> LayoutAndCameraSolver.evaluateScalarTrack(blk.rotationKeyframes, blk.easing, t, 0f)
            TransformTrack.OPACITY -> LayoutAndCameraSolver.evaluateScalarTrack(blk.opacityKeyframes, blk.easing, t, 100f)
            TransformTrack.POSITION -> return
        }
        upsertScalarKeyframeAtPlayhead(track, currentVal, recordHistory = true)
    }

    fun deleteScalarKeyframe(track: TransformTrack, keyframeId: String) {
        updateSelectedBlock(recordHistory = true) { blk ->
            when (track) {
                TransformTrack.SCALE -> blk.copy(scaleKeyframes = blk.scaleKeyframes.filterNot { it.id == keyframeId })
                TransformTrack.ROTATION -> blk.copy(rotationKeyframes = blk.rotationKeyframes.filterNot { it.id == keyframeId })
                TransformTrack.OPACITY -> blk.copy(opacityKeyframes = blk.opacityKeyframes.filterNot { it.id == keyframeId })
                TransformTrack.POSITION -> blk.copy(positionKeyframes = blk.positionKeyframes.filterNot { it.id == keyframeId })
            }
        }
        _uiState.update { st ->
            if (st.selectedKeyframe?.keyframeId == keyframeId) st.copy(selectedKeyframe = null) else st
        }
    }

    fun deleteSelectedKeyframeOrLayer() {
        val state = _uiState.value
        val selKf = state.selectedKeyframe
        if (selKf != null) {
            when (selKf.track) {
                TransformTrack.POSITION -> deleteMotionPathKeyframe(selKf.keyframeId)
                TransformTrack.SCALE,
                TransformTrack.ROTATION,
                TransformTrack.OPACITY -> deleteScalarKeyframe(selKf.track, selKf.keyframeId)
            }
            _uiState.update { it.copy(selectedKeyframe = null) }
            showStatusToast("Deleted selected keyframe")
            return
        }
        val selBlk = state.selectedBlock ?: return
        if (state.project.blocks.size > 1) {
            deleteBlock(selBlk.id)
            showStatusToast("Deleted layer \"${selBlk.text.take(14)}\"")
        } else {
            showStatusToast("Cannot delete the last remaining layer")
        }
    }

    private fun upsertScalarInList(
        existing: List<ScalarKeyframe>,
        timeSec: Float,
        value: Float
    ): List<ScalarKeyframe> {
        val idx = existing.indexOfFirst { abs(it.timeSec - timeSec) < 0.08f }
        if (idx >= 0) {
            val mut = existing.toMutableList()
            mut[idx] = mut[idx].copy(value = value)
            return mut.sortedBy { it.timeSec }
        }
        val created = ScalarKeyframe(
            id = "kf_${UUID.randomUUID().toString().take(6)}",
            timeSec = timeSec,
            value = value
        )
        return (existing + created).sortedBy { it.timeSec }
    }

    fun toggleSnapToMarkers() {
        mutateProject(recordHistory = false) { it.copy(snapToMarkers = !it.snapToMarkers) }
    }

    fun snapTimeIfEnabled(rawTime: Float, thresholdSec: Float = 0.11f): Float {
        val proj = _uiState.value.project
        if (!proj.snapToMarkers || proj.markers.isEmpty()) return rawTime
        val nearest = proj.markers.minByOrNull { abs(it.timeSec - rawTime) }
        return if (nearest != null && abs(nearest.timeSec - rawTime) <= thresholdSec) {
            nearest.timeSec
        } else {
            rawTime
        }
    }

    fun seekTo(timeSec: Float, applySnap: Boolean = true) {
        val snapped = if (applySnap) snapTimeIfEnabled(timeSec) else timeSec
        val clamped = snapped.coerceIn(0f, _uiState.value.project.totalDuration)
        _uiState.update { it.copy(currentTimeSec = clamped) }
        audioEngine.seekTo(clamped)
    }

    fun advancePlayback(deltaSec: Float) {
        if (deltaSec <= 0f) return
        var playingNow = false
        var timeNow = 0f
        var wrapped = false
        _uiState.update { state ->
            if (!state.isPlaying) return@update state
            val duration = state.project.totalDuration
            val next = state.currentTimeSec + deltaSec
            if (next >= duration) {
                if (state.isLooping) {
                    wrapped = true
                    playingNow = true
                    timeNow = next % duration
                    state.copy(currentTimeSec = timeNow)
                } else {
                    playingNow = false
                    timeNow = duration
                    state.copy(currentTimeSec = duration, isPlaying = false)
                }
            } else {
                playingNow = true
                timeNow = next
                state.copy(currentTimeSec = next)
            }
        }
        if (wrapped) {
            audioEngine.seekTo(timeNow)
        }
        audioEngine.syncPlayback(playingNow, timeNow)
    }

    // --- Manual Audio Track & Beat Markers ---

    fun loadAudioTrack(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAudio = true, audioStatusMessage = null) }
            val result = audioEngine.loadAudio(uri)
            result.onSuccess { audioData ->
                _uiState.update { state ->
                    state.copy(
                        isLoadingAudio = false,
                        audioStatusMessage = null,
                        project = state.project.copy(
                            audioTrack = audioData,
                            audioRelinkName = null
                        ),
                        statusToast = "Audio linked: ${audioData.displayName}"
                    )
                }
                scheduleAutoSave()
                scheduleToastClear()
                audioEngine.seekTo(_uiState.value.currentTimeSec)
                audioEngine.syncPlayback(_uiState.value.isPlaying, _uiState.value.currentTimeSec)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoadingAudio = false,
                        audioStatusMessage = err.message ?: "Unable to decode audio file"
                    )
                }
            }
        }
    }

    fun toggleAudioMute() {
        val track = _uiState.value.project.audioTrack ?: return
        val nextMuted = !track.isMuted
        audioEngine.setMuted(nextMuted)
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    audioTrack = state.project.audioTrack?.copy(isMuted = nextMuted)
                )
            )
        }
    }

    fun removeAudioTrack() {
        audioEngine.clear()
        mutateProject(recordHistory = false) {
            it.copy(audioTrack = null, audioRelinkName = null)
        }
        _uiState.update { it.copy(audioStatusMessage = null) }
    }

    fun addMarkerAtPlayhead(customLabel: String? = null) {
        val t = _uiState.value.currentTimeSec
        if (_uiState.value.project.markers.any { abs(it.timeSec - t) < 0.06f }) return
        mutateProject(recordHistory = true) { proj ->
            val count = proj.markers.size + 1
            val marker = TimelineMarker(
                id = "mk_${UUID.randomUUID().toString().take(8)}",
                timeSec = t,
                label = customLabel ?: "Beat $count"
            )
            proj.copy(markers = (proj.markers + marker).sortedBy { it.timeSec })
        }
    }

    fun deleteMarker(markerId: String) {
        mutateProject(recordHistory = true) { proj ->
            proj.copy(markers = proj.markers.filterNot { it.id == markerId })
        }
    }

    fun clearAllMarkers() {
        mutateProject(recordHistory = true) { it.copy(markers = emptyList()) }
    }

    fun snapSelectedBlockStartToNearestMarker() {
        val state = _uiState.value
        val markers = state.project.markers
        val targetTime = if (markers.isNotEmpty()) {
            markers.minByOrNull { abs(it.timeSec - state.currentTimeSec) }?.timeSec ?: state.currentTimeSec
        } else {
            state.currentTimeSec
        }
        updateSelectedBlock(recordHistory = true) { it.copy(startTime = targetTime) }
    }

    // --- Tool 1: Interactive Clip / Reveal Masks & Shape Track Mattes ---

    fun setBlockMatteMode(mode: MatteMode) {
        val targetId = _uiState.value.selectedBlock?.id ?: return
        mutateProject(recordHistory = true) { proj ->
            var shapeLayers = proj.shapeLayers
            val selBlk = proj.blocks.firstOrNull { it.id == targetId }
            var assignedShapeId = selBlk?.trackMatteShapeId

            if ((mode == MatteMode.SHAPE_ALPHA || mode == MatteMode.SHAPE_ALPHA_INVERTED) && shapeLayers.isEmpty()) {
                val created = ShapeLayer(
                    id = "shape_${UUID.randomUUID().toString().take(6)}",
                    name = "Shape Matte 1",
                    type = ShapeLayerType.RECTANGLE,
                    keyframes = listOf(MaskKeyframe("sk_0", 0f, 0f, 0f, 440f, 200f, 0f))
                )
                shapeLayers = listOf(created)
                assignedShapeId = created.id
            } else if ((mode == MatteMode.SHAPE_ALPHA || mode == MatteMode.SHAPE_ALPHA_INVERTED) && assignedShapeId == null) {
                assignedShapeId = shapeLayers.firstOrNull()?.id
            }

            val updatedBlocks = proj.blocks.map { block ->
                if (block.id != targetId) return@map block
                val ensuredKeyframes = if (
                    (mode == MatteMode.MASK_BOX_ADD || mode == MatteMode.MASK_BOX_INVERTED) &&
                    block.maskKeyframes.isEmpty()
                ) {
                    listOf(
                        MaskKeyframe(
                            id = "mk_${UUID.randomUUID().toString().take(6)}",
                            timeSec = block.startTime,
                            x = 0f,
                            y = 0f,
                            width = 400f,
                            height = 175f,
                            rotationDeg = 0f
                        )
                    )
                } else {
                    block.maskKeyframes
                }
                block.copy(
                    matteMode = mode,
                    trackMatteShapeId = assignedShapeId,
                    maskKeyframes = ensuredKeyframes
                )
            }
            proj.copy(blocks = updatedBlocks, shapeLayers = shapeLayers)
        }
    }

    fun applyMaskRevealPreset(angled: Boolean) {
        val blk = _uiState.value.selectedBlock ?: return
        val k0 = MaskKeyframe(
            id = "mk_${UUID.randomUUID().toString().take(6)}",
            timeSec = blk.startTime,
            x = if (angled) -140f else 0f,
            y = if (angled) 0f else 120f,
            width = 360f,
            height = 165f,
            rotationDeg = if (angled) -18f else 0f
        )
        val k1 = MaskKeyframe(
            id = "mk_${UUID.randomUUID().toString().take(6)}",
            timeSec = blk.startTime + 0.55f,
            x = 0f,
            y = 0f,
            width = 460f,
            height = 195f,
            rotationDeg = 0f
        )
        updateSelectedBlock(recordHistory = true) {
            it.copy(
                matteMode = MatteMode.MASK_BOX_ADD,
                maskKeyframes = listOf(k0, k1)
            )
        }
    }

    fun upsertMaskKeyframeAtPlayhead(
        recordHistory: Boolean = false,
        transform: (MaskKeyframe) -> MaskKeyframe
    ) {
        val state = _uiState.value
        val block = state.selectedBlock ?: return
        val t = state.currentTimeSec
        val isShapeMode = block.matteMode == MatteMode.SHAPE_ALPHA ||
            block.matteMode == MatteMode.SHAPE_ALPHA_INVERTED

        if (isShapeMode) {
            val shapeId = block.trackMatteShapeId ?: state.project.shapeLayers.firstOrNull()?.id ?: return
            mutateProject(recordHistory = recordHistory) { proj ->
                val updatedShapes = proj.shapeLayers.map { shape ->
                    if (shape.id != shapeId) return@map shape
                    shape.copy(keyframes = upsertMaskKeyframeInList(shape.keyframes, block.easing, t, transform))
                }
                proj.copy(shapeLayers = updatedShapes)
            }
        } else {
            updateSelectedBlock(recordHistory = recordHistory) { blk ->
                blk.copy(
                    maskKeyframes = upsertMaskKeyframeInList(blk.maskKeyframes, blk.easing, t, transform)
                )
            }
        }
    }

    fun addMaskKeyframeAtPlayhead() {
        upsertMaskKeyframeAtPlayhead(recordHistory = true) { it }
    }

    fun deleteMaskKeyframe(keyframeId: String) {
        val state = _uiState.value
        val block = state.selectedBlock ?: return
        val isShapeMode = block.matteMode == MatteMode.SHAPE_ALPHA ||
            block.matteMode == MatteMode.SHAPE_ALPHA_INVERTED
        if (isShapeMode) {
            val shapeId = block.trackMatteShapeId ?: return
            mutateProject(recordHistory = true) { proj ->
                val updated = proj.shapeLayers.map { s ->
                    if (s.id == shapeId && s.keyframes.size > 1) {
                        s.copy(keyframes = s.keyframes.filterNot { it.id == keyframeId })
                    } else s
                }
                proj.copy(shapeLayers = updated)
            }
        } else {
            updateSelectedBlock(recordHistory = true) { blk ->
                if (blk.maskKeyframes.size <= 1) blk
                else blk.copy(maskKeyframes = blk.maskKeyframes.filterNot { it.id == keyframeId })
            }
        }
    }

    fun createShapeMatteLayer(type: ShapeLayerType) {
        val nextNum = _uiState.value.project.shapeLayers.size + 1
        val newShape = ShapeLayer(
            id = "shape_${UUID.randomUUID().toString().take(6)}",
            name = "${type.label} $nextNum",
            type = type,
            visibleAsLayer = false,
            keyframes = listOf(
                MaskKeyframe(
                    id = "sk_${UUID.randomUUID().toString().take(6)}",
                    timeSec = _uiState.value.selectedBlock?.startTime ?: 0f,
                    x = 0f,
                    y = 0f,
                    width = 440f,
                    height = 190f,
                    rotationDeg = if (type == ShapeLayerType.ANGLED_BAR) -14f else 0f
                )
            )
        )
        val selId = _uiState.value.selectedBlock?.id
        mutateProject(recordHistory = true) { proj ->
            val updatedBlocks = proj.blocks.map { blk ->
                if (blk.id == selId) {
                    blk.copy(
                        matteMode = if (blk.matteMode == MatteMode.SHAPE_ALPHA_INVERTED) {
                            MatteMode.SHAPE_ALPHA_INVERTED
                        } else {
                            MatteMode.SHAPE_ALPHA
                        },
                        trackMatteShapeId = newShape.id
                    )
                } else blk
            }
            proj.copy(shapeLayers = proj.shapeLayers + newShape, blocks = updatedBlocks)
        }
    }

    fun assignTrackMatteShape(shapeId: String) {
        updateSelectedBlock(recordHistory = true) { it.copy(trackMatteShapeId = shapeId) }
    }

    private fun upsertMaskKeyframeInList(
        existing: List<MaskKeyframe>,
        easing: EasingType,
        timeSec: Float,
        transform: (MaskKeyframe) -> MaskKeyframe
    ): List<MaskKeyframe> {
        val matchIdx = existing.indexOfFirst { abs(it.timeSec - timeSec) < 0.09f }
        if (matchIdx >= 0) {
            val updated = existing.toMutableList()
            updated[matchIdx] = transform(updated[matchIdx])
            return updated.sortedBy { it.timeSec }
        }
        val eval = LayoutAndCameraSolver.evaluateMaskKeyframes(existing, easing, timeSec)
        val created = transform(
            MaskKeyframe(
                id = "mk_${UUID.randomUUID().toString().take(6)}",
                timeSec = timeSec,
                x = eval.x,
                y = eval.y,
                width = eval.width,
                height = eval.height,
                rotationDeg = eval.rotationDeg
            )
        )
        return (existing + created).sortedBy { it.timeSec }
    }

    // --- Tool 2: Visual Spatial Motion Paths & Draggable Bezier Handles ---

    fun enableCurvedMotionPathForSelected() {
        val blk = _uiState.value.selectedBlock ?: return
        val dir = if (_uiState.value.project.isRtl) -1f else 1f
        val k0 = MotionPathKeyframe(
            id = "mp_${UUID.randomUUID().toString().take(6)}",
            timeSec = blk.startTime,
            offsetX = 165f * dir,
            offsetY = -115f,
            handleInX = -50f,
            handleInY = 0f,
            handleOutX = -55f * dir,
            handleOutY = -75f
        )
        val k1 = MotionPathKeyframe(
            id = "mp_${UUID.randomUUID().toString().take(6)}",
            timeSec = blk.startTime + 0.56f,
            offsetX = 0f,
            offsetY = 0f,
            handleInX = 85f * dir,
            handleInY = -35f,
            handleOutX = 55f * dir,
            handleOutY = 0f
        )
        updateSelectedBlock(recordHistory = true) { it.copy(positionKeyframes = listOf(k0, k1)) }
        seekTo(blk.startTime + 0.28f, applySnap = false)
    }

    fun addMotionPathKeyframeAtPlayhead() {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t = state.currentTimeSec
        val (curX, curY) = LayoutAndCameraSolver.evaluateMotionPath(blk.positionKeyframes, blk.easing, t)
        val newKf = MotionPathKeyframe(
            id = "mp_${UUID.randomUUID().toString().take(6)}",
            timeSec = t,
            offsetX = curX + 45f,
            offsetY = curY - 40f,
            handleInX = -60f,
            handleInY = 0f,
            handleOutX = 60f,
            handleOutY = 0f
        )
        updateSelectedBlock(recordHistory = true) { b ->
            val filtered = b.positionKeyframes.filterNot { abs(it.timeSec - t) < 0.08f }
            b.copy(positionKeyframes = (filtered + newKf).sortedBy { it.timeSec })
        }
    }

    fun clearMotionPathForSelected() {
        updateSelectedBlock(recordHistory = true) { it.copy(positionKeyframes = emptyList()) }
    }

    fun deleteMotionPathKeyframe(keyframeId: String) {
        updateSelectedBlock(recordHistory = true) { blk ->
            blk.copy(positionKeyframes = blk.positionKeyframes.filterNot { it.id == keyframeId })
        }
    }

    fun updateMotionPathHandle(
        blockId: String,
        keyframeId: String,
        handleKind: MotionHandleKind,
        localX: Float,
        localY: Float
    ) {
        // Mutate live without pushing per-pixel history; commitEditTransaction() fires on drag end!
        mutateProject(recordHistory = false) { proj ->
            val updatedBlocks = proj.blocks.map { block ->
                if (block.id != blockId) return@map block
                val updatedKfs = block.positionKeyframes.map { kf ->
                    if (kf.id != keyframeId) return@map kf
                    when (handleKind) {
                        MotionHandleKind.ANCHOR -> kf.copy(
                            offsetX = localX.coerceIn(-900f, 900f),
                            offsetY = localY.coerceIn(-700f, 700f)
                        )
                        MotionHandleKind.HANDLE_IN -> kf.copy(
                            handleInX = (localX - kf.offsetX).coerceIn(-450f, 450f),
                            handleInY = (localY - kf.offsetY).coerceIn(-450f, 450f)
                        )
                        MotionHandleKind.HANDLE_OUT -> kf.copy(
                            handleOutX = (localX - kf.offsetX).coerceIn(-450f, 450f),
                            handleOutY = (localY - kf.offsetY).coerceIn(-450f, 450f)
                        )
                    }
                }
                block.copy(positionKeyframes = updatedKfs)
            }
            proj.copy(blocks = updatedBlocks)
        }
    }

    // --- Core Script & Block CRUD ---

    fun updateScriptText(script: String) {
        beginEditTransaction()
        mutateProject(recordHistory = false) { it.copy(scriptText = script) }
        scheduleDebouncedTypingCommit()
    }

    fun updateSelectedBlockText(text: String) {
        beginEditTransaction()
        updateSelectedBlock(recordHistory = false) { it.copy(text = text) }
        scheduleDebouncedTypingCommit()
    }

    private fun scheduleDebouncedTypingCommit() {
        textTypingCommitJob?.cancel()
        textTypingCommitJob = viewModelScope.launch {
            delay(650L)
            commitEditTransaction()
        }
    }

    fun splitScript(byPhrases: Boolean) {
        commitEditTransaction()
        val before = _uiState.value.project
        val (isRtl, newBlocks) = DemoPresets.splitScriptIntoBlocks(
            script = before.scriptText,
            byPhrases = byPhrases
        )
        pushUndoSnapshot(before)
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(isRtl = isRtl, blocks = newBlocks),
                selectedBlockId = newBlocks.firstOrNull()?.id,
                selectedBlockIds = newBlocks.map { it.id }.toSet(),
                selectedKeyframe = null,
                currentTimeSec = 0f,
                isPlaying = true,
                statusToast = "Split into ${newBlocks.size} layers (all selected for layout)"
            )
        }
        scheduleAutoSave()
        scheduleToastClear()
        audioEngine.seekTo(0f)
    }

    fun selectBlock(
        blockId: String,
        jumpPlayhead: Boolean = false,
        toggleMulti: Boolean = false,
        rangeSelect: Boolean = false
    ) {
        var newTime: Float? = null
        _uiState.update { state ->
            val blocks = state.project.blocks
            val blk = blocks.firstOrNull { it.id == blockId }
            val nextSet = when {
                rangeSelect && state.selectedBlockId != null -> {
                    val anchorIdx = blocks.indexOfFirst { it.id == state.selectedBlockId }
                    val targetIdx = blocks.indexOfFirst { it.id == blockId }
                    if (anchorIdx >= 0 && targetIdx >= 0) {
                        val lo = minOf(anchorIdx, targetIdx)
                        val hi = maxOf(anchorIdx, targetIdx)
                        state.selectedBlockIds + blocks.subList(lo, hi + 1).map { it.id }
                    } else {
                        setOf(blockId)
                    }
                }
                toggleMulti || state.isMultiSelectMode -> {
                    if (blockId in state.selectedBlockIds) {
                        if (state.selectedBlockIds.size > 1) state.selectedBlockIds - blockId
                        else state.selectedBlockIds
                    } else {
                        state.selectedBlockIds + blockId
                    }
                }
                else -> setOf(blockId)
            }
            val primaryId = if (blockId in nextSet) blockId else nextSet.firstOrNull() ?: blockId
            val shouldJump = jumpPlayhead && !toggleMulti && !rangeSelect && !state.isMultiSelectMode && blk != null
            val t = if (shouldJump && blk != null) {
                (blk.startTime + 0.24f).coerceAtMost(state.project.totalDuration)
            } else {
                state.currentTimeSec
            }
            if (shouldJump) newTime = t
            state.copy(
                selectedBlockId = primaryId,
                selectedBlockIds = nextSet,
                selectedKeyframe = if (state.selectedKeyframe?.blockId == primaryId) state.selectedKeyframe else null,
                currentTimeSec = t
            )
        }
        newTime?.let { audioEngine.seekTo(it) }
    }

    fun toggleMultiSelectMode() {
        _uiState.update { state ->
            val nextMode = !state.isMultiSelectMode
            val ensuredSet = if (state.selectedBlockIds.isEmpty()) {
                state.selectedBlock?.id?.let { setOf(it) } ?: emptySet()
            } else {
                state.selectedBlockIds
            }
            state.copy(isMultiSelectMode = nextMode, selectedBlockIds = ensuredSet)
        }
    }

    fun selectAllBlocks() {
        _uiState.update { state ->
            val allIds = state.project.blocks.map { it.id }.toSet()
            state.copy(
                selectedBlockId = state.selectedBlockId ?: state.project.blocks.firstOrNull()?.id,
                selectedBlockIds = allIds,
                statusToast = "Selected all ${allIds.size} layers"
            )
        }
        scheduleToastClear()
    }

    fun clearMultiSelection() {
        _uiState.update { state ->
            val primary = state.selectedBlock?.id
            state.copy(
                isMultiSelectMode = false,
                selectedBlockIds = primary?.let { setOf(it) } ?: emptySet()
            )
        }
    }

    fun addBlock() {
        val before = _uiState.value.project
        val last = before.blocks.lastOrNull()
        val isRtl = before.isRtl
        val newBlock = KineticBlock(
            id = "blk_${UUID.randomUUID().toString().take(8)}",
            text = if (isRtl) "إبداع" else "IMPACT",
            colorHex = 0xFF00E5FF.toInt(),
            font = last?.font ?: if (isRtl) KineticFont.CAIRO else KineticFont.MONTSERRAT,
            customFontFamily = last?.customFontFamily,
            fontSize = 104f,
            fontWeight = 900,
            enterAnimation = EnterAnimation.MASK_REVEAL_UP,
            breakExitAnimation = BreakExitAnimation.SLICE_DIAGONAL,
            linkRelation = if (last == null) LinkRelation.ORIGIN else LinkRelation.NEXT_TO,
            startTime = ((last?.startTime ?: -0.8f) + 0.85f).coerceAtLeast(0f),
            duration = 1.6f,
            easing = EasingType.SNAPPY_EXPO,
            trackingStart = if (isRtl) 0f else 0.24f,
            trackingEnd = if (isRtl) 0f else 0.02f
        )
        pushUndoSnapshot(before)
        val updated = before.blocks + newBlock
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    blocks = updated,
                    scriptText = updated.joinToString(" ") { it.text }
                ),
                selectedBlockId = newBlock.id,
                selectedBlockIds = setOf(newBlock.id),
                selectedKeyframe = null
            )
        }
        scheduleAutoSave()
    }

    fun duplicateBlock(blockId: String) {
        val before = _uiState.value.project
        val idx = before.blocks.indexOfFirst { it.id == blockId }
        if (idx < 0) return
        val src = before.blocks[idx]
        val copy = src.copy(
            id = "blk_${UUID.randomUUID().toString().take(8)}",
            startTime = src.startTime + 0.8f,
            linkRelation = if (src.linkRelation == LinkRelation.ORIGIN) LinkRelation.BELOW else src.linkRelation
        )
        pushUndoSnapshot(before)
        val updated = before.blocks.toMutableList().apply { add(idx + 1, copy) }
        _uiState.update { state ->
            state.copy(
                project = state.project.copy(
                    blocks = updated,
                    scriptText = updated.joinToString(" ") { it.text }
                ),
                selectedBlockId = copy.id,
                selectedBlockIds = setOf(copy.id)
            )
        }
        scheduleAutoSave()
    }

    fun deleteBlock(blockId: String) {
        val before = _uiState.value.project
        if (before.blocks.size <= 1) return
        pushUndoSnapshot(before)
        val updated = before.blocks.filterNot { it.id == blockId }.mapIndexed { i, b ->
            if (i == 0) b.copy(linkRelation = LinkRelation.ORIGIN) else b
        }
        _uiState.update { state ->
            val nextSel = if (state.selectedBlockId == blockId) updated.firstOrNull()?.id else state.selectedBlockId
            val nextSet = (state.selectedBlockIds - blockId).ifEmpty { nextSel?.let { setOf(it) } ?: emptySet() }
            val nextProj = state.project.copy(
                blocks = updated,
                scriptText = updated.joinToString(" ") { it.text }
            )
            state.copy(
                project = nextProj,
                selectedBlockId = nextSel,
                selectedBlockIds = nextSet,
                selectedKeyframe = null,
                currentTimeSec = state.currentTimeSec.coerceAtMost(nextProj.totalDuration)
            )
        }
        scheduleAutoSave()
    }

    fun moveBlock(blockId: String, delta: Int) {
        mutateProject(recordHistory = true) { proj ->
            val list = proj.blocks.toMutableList()
            val idx = list.indexOfFirst { it.id == blockId }
            val targetIdx = idx + delta
            if (idx < 0 || targetIdx !in list.indices) return@mutateProject proj
            val item = list.removeAt(idx)
            list.add(targetIdx, item)
            val normalized = list.mapIndexed { i, b ->
                if (i == 0) b.copy(linkRelation = LinkRelation.ORIGIN)
                else if (b.linkRelation == LinkRelation.ORIGIN) b.copy(linkRelation = LinkRelation.NEXT_TO)
                else b
            }
            proj.copy(
                blocks = normalized,
                scriptText = normalized.joinToString(" ") { it.text }
            )
        }
    }

    fun updateSelectedBlock(
        recordHistory: Boolean = true,
        transform: (KineticBlock) -> KineticBlock
    ) {
        val targetId = _uiState.value.selectedBlock?.id ?: return
        mutateProject(recordHistory = recordHistory) { proj ->
            val updated = proj.blocks.map { block ->
                if (block.id == targetId) transform(block) else block
            }
            val anyArabic = updated.any { containsArabic(it.text) }
            proj.copy(
                blocks = updated,
                isRtl = anyArabic,
                scriptText = updated.joinToString(" ") { it.text }
            )
        }
    }

    fun setAspectRatio(preset: AspectRatioPreset) {
        mutateProject(recordHistory = true) { it.copy(aspectRatio = preset) }
    }

    fun setBackgroundMode(mode: BackgroundMode) {
        mutateProject(recordHistory = true) { proj ->
            val updatedExport = if (mode == BackgroundMode.TRANSPARENT_ALPHA) {
                proj.exportSettings.copy(format = ExportFormat.PNG_ALPHA_ZIP)
            } else {
                proj.exportSettings
            }
            proj.copy(backgroundMode = mode, exportSettings = updatedExport)
        }
    }

    fun setCustomBgColor(colorHex: Int) {
        mutateProject(recordHistory = true) {
            it.copy(customBgColor = colorHex, backgroundMode = BackgroundMode.CUSTOM_SOLID)
        }
    }

    fun updateCamera(
        recordHistory: Boolean = true,
        transform: (CameraSettings) -> CameraSettings
    ) {
        mutateProject(recordHistory = recordHistory) { proj ->
            proj.copy(camera = transform(proj.camera))
        }
    }

    fun updateExportSettings(transform: (ExportSettings) -> ExportSettings) {
        mutateProject(recordHistory = false) { proj ->
            proj.copy(exportSettings = transform(proj.exportSettings))
        }
    }

    // --- Export Studio Modal & Execution ---

    fun openExportModal() {
        _uiState.update { state ->
            val total = state.project.totalDuration
            val es = state.project.exportSettings
            val normalizedEnd = if (es.workAreaEndSec <= es.workAreaStartSec + 0.25f || es.workAreaEndSec > total) {
                total
            } else {
                es.workAreaEndSec
            }
            state.copy(
                isExportModalOpen = true,
                project = state.project.copy(
                    exportSettings = es.copy(
                        workAreaStartSec = es.workAreaStartSec.coerceIn(0f, (total - 0.25f).coerceAtLeast(0f)),
                        workAreaEndSec = normalizedEnd.coerceIn(0.25f, total)
                    )
                )
            )
        }
    }

    fun closeExportModal() {
        _uiState.update { it.copy(isExportModalOpen = false) }
    }

    fun setWorkAreaStartToPlayhead() {
        mutateProject(recordHistory = false) { proj ->
            val total = proj.totalDuration
            val inSec = _uiState.value.currentTimeSec.coerceIn(0f, (total - 0.25f).coerceAtLeast(0f))
            val curOut = proj.exportSettings.workAreaEndSec.coerceIn(inSec + 0.25f, total)
            proj.copy(
                exportSettings = proj.exportSettings.copy(
                    rangeMode = ExportRangeMode.WORK_AREA,
                    workAreaStartSec = inSec,
                    workAreaEndSec = curOut
                )
            )
        }
    }

    fun setWorkAreaEndToPlayhead() {
        mutateProject(recordHistory = false) { proj ->
            val total = proj.totalDuration
            val outSec = _uiState.value.currentTimeSec.coerceIn(0.25f, total)
            val curIn = proj.exportSettings.workAreaStartSec.coerceIn(0f, (outSec - 0.25f).coerceAtLeast(0f))
            proj.copy(
                exportSettings = proj.exportSettings.copy(
                    rangeMode = ExportRangeMode.WORK_AREA,
                    workAreaStartSec = curIn,
                    workAreaEndSec = outSec
                )
            )
        }
    }

    fun startPngSequenceExport() {
        updateExportSettings { it.copy(format = ExportFormat.PNG_ALPHA_ZIP) }
        startExport()
    }

    fun startFastPreviewExport() {
        updateExportSettings { it.copy(format = ExportFormat.MP4_H264) }
        startExport()
    }

    fun startExport() {
        if (_uiState.value.exportState is ExportState.Exporting) return
        pause()
        val snapshot = _uiState.value.project
        val (rangeStart, rangeEnd) = snapshot.resolvedExportRange()
        val exportDur = (rangeEnd - rangeStart).coerceAtLeast(0.25f)
        val estFrames = ceil(exportDur * snapshot.exportSettings.fps).toInt().coerceAtLeast(1)

        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    exportState = ExportState.Exporting(
                        currentFrame = 0,
                        totalFrames = estFrames,
                        statusLabel = "Initializing offline render pipeline...",
                        etaSeconds = null
                    )
                )
            }
            val result = exporter.export(snapshot) { progressState ->
                _uiState.update { it.copy(exportState = progressState) }
            }
            _uiState.update { it.copy(exportState = result) }
        }
    }

    fun exportAfterEffectsScript() {
        if (_uiState.value.exportState is ExportState.Exporting) return
        val snapshot = _uiState.value.project
        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    exportState = ExportState.Exporting(
                        currentFrame = 1,
                        totalFrames = 1,
                        statusLabel = "Building UTF-8 BOM AE ExtendScript (.jsx)...",
                        etaSeconds = null
                    )
                )
            }
            val result = aeExporter.exportScript(snapshot)
            _uiState.update { it.copy(exportState = result) }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    fun dismissExportResult() {
        _uiState.update { it.copy(exportState = ExportState.Idle) }
    }

    // --- Module 1: Font Pairing Presets ---

    fun applyFontPairing(preset: FontPairingPreset, applyToAll: Boolean = false) {
        val selId = _uiState.value.selectedBlock?.id
        mutateProject(recordHistory = true) { proj ->
            val selIdx = proj.blocks.indexOfFirst { it.id == selId }.coerceAtLeast(0)
            val updated = proj.blocks.mapIndexed { idx, blk ->
                if (applyToAll) {
                    val isTitle = idx % 2 == 0
                    blk.copy(
                        font = if (isTitle) preset.titleFont else preset.subFont,
                        customFontFamily = null,
                        fontWeight = if (isTitle) preset.titleWeight else preset.subWeight,
                        fontSize = if (isTitle) preset.titleSize else preset.subSize
                    )
                } else {
                    when (idx) {
                        selIdx -> blk.copy(
                            font = preset.titleFont,
                            customFontFamily = null,
                            fontWeight = preset.titleWeight,
                            fontSize = preset.titleSize
                        )
                        selIdx + 1 -> blk.copy(
                            font = preset.subFont,
                            customFontFamily = null,
                            fontWeight = preset.subWeight,
                            fontSize = preset.subSize
                        )
                        else -> blk
                    }
                }
            }
            proj.copy(blocks = updated)
        }
        showStatusToast(
            if (applyToAll) "Applied pairing \"${preset.name}\" to all layers"
            else "Applied pairing \"${preset.name}\" to Title + Sub"
        )
    }

    // --- Module 2: Rich Text Appearance & Reusable Text Style Presets ---

    fun applyTextStylePreset(preset: TextStylePreset) {
        updateSelectedBlock(recordHistory = true) { blk ->
            blk.copy(
                colorHex = preset.primaryColorHex,
                hasGlow = preset.style.glowEnabled,
                style = preset.style.copy(
                    gradientAngleKeyframes = blk.style.gradientAngleKeyframes,
                    gradientOffsetKeyframes = blk.style.gradientOffsetKeyframes,
                    badgeWipeKeyframes = blk.style.badgeWipeKeyframes
                )
            )
        }
        showStatusToast("Applied style: ${preset.name}")
    }

    fun updateSelectedBlockStyle(
        recordHistory: Boolean = true,
        transform: (TextStyleConfig) -> TextStyleConfig
    ) {
        updateSelectedBlock(recordHistory = recordHistory) { blk ->
            val nextStyle = transform(blk.style)
            blk.copy(
                hasGlow = nextStyle.glowEnabled,
                style = nextStyle
            )
        }
    }

    fun addGradientAngleKeyframeAtPlayhead() {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t = state.currentTimeSec
        val currentVal = LayoutAndCameraSolver.evaluateScalarTrack(
            blk.style.gradientAngleKeyframes, blk.easing, t, blk.style.gradientAngleDeg
        )
        updateSelectedBlockStyle(recordHistory = true) { st ->
            st.copy(gradientAngleKeyframes = upsertScalarInList(st.gradientAngleKeyframes, t, currentVal))
        }
        showStatusToast("Keyframed Gradient Angle")
    }

    fun deleteGradientAngleKeyframe(id: String) {
        updateSelectedBlockStyle(recordHistory = true) { st ->
            st.copy(gradientAngleKeyframes = st.gradientAngleKeyframes.filterNot { it.id == id })
        }
    }

    fun addGradientOffsetKeyframeAtPlayhead() {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t = state.currentTimeSec
        val currentVal = LayoutAndCameraSolver.evaluateScalarTrack(
            blk.style.gradientOffsetKeyframes, blk.easing, t, blk.style.gradientOffset
        )
        updateSelectedBlockStyle(recordHistory = true) { st ->
            st.copy(gradientOffsetKeyframes = upsertScalarInList(st.gradientOffsetKeyframes, t, currentVal))
        }
        showStatusToast("Keyframed Gradient Offset")
    }

    fun deleteGradientOffsetKeyframe(id: String) {
        updateSelectedBlockStyle(recordHistory = true) { st ->
            st.copy(gradientOffsetKeyframes = st.gradientOffsetKeyframes.filterNot { it.id == id })
        }
    }

    fun addBadgeWipeKeyframeAtPlayhead() {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t = state.currentTimeSec
        val currentVal = LayoutAndCameraSolver.evaluateScalarTrack(
            blk.style.badgeWipeKeyframes, blk.easing, t, blk.style.badgeWipeWidth
        )
        updateSelectedBlockStyle(recordHistory = true) { st ->
            st.copy(badgeWipeKeyframes = upsertScalarInList(st.badgeWipeKeyframes, t, currentVal))
        }
        showStatusToast("Keyframed Badge Wipe Width")
    }

    fun deleteBadgeWipeKeyframe(id: String) {
        updateSelectedBlockStyle(recordHistory = true) { st ->
            st.copy(badgeWipeKeyframes = st.badgeWipeKeyframes.filterNot { it.id == id })
        }
    }

    // --- Module 3: Dynamic Stage Background Studio (100% Deterministic) ---

    fun updateStageBackground(
        recordHistory: Boolean = true,
        transform: (StageBackgroundConfig) -> StageBackgroundConfig
    ) {
        mutateProject(recordHistory = recordHistory) { proj ->
            proj.copy(
                backgroundMode = BackgroundMode.DARK_STUDIO,
                stageBackground = transform(proj.stageBackground)
            )
        }
    }

    fun randomizeStageSeed() {
        val nextSeed = (1000..99999).random()
        updateStageBackground(recordHistory = true) { it.copy(seed = nextSeed) }
        showStatusToast("Stage Seed #$nextSeed")
    }

    fun upsertSpotlightKeyframeAtPlayhead(
        recordHistory: Boolean = false,
        transform: (SpotlightKeyframe) -> SpotlightKeyframe
    ) {
        val t = _uiState.value.currentTimeSec
        updateStageBackground(recordHistory = recordHistory) { bg ->
            val current = stageRenderer.evaluateSpotlight(bg, t)
            val existing = bg.spotlightKeyframes.toMutableList()
            val nearIdx = existing.indexOfFirst { abs(it.timeSec - t) < 0.08f }
            val seedKf = if (nearIdx >= 0) {
                existing[nearIdx]
            } else {
                SpotlightKeyframe(
                    id = "sp_${UUID.randomUUID().toString().take(6)}",
                    timeSec = t,
                    posX = current.posX,
                    posY = current.posY,
                    angleDeg = current.angleDeg,
                    spreadDeg = current.spreadDeg,
                    intensity = current.intensity
                )
            }
            val updated = transform(seedKf)
            if (nearIdx >= 0) {
                existing[nearIdx] = updated
            } else {
                existing.add(updated)
            }
            bg.copy(
                spotlightPosX = updated.posX,
                spotlightPosY = updated.posY,
                spotlightAngleDeg = updated.angleDeg,
                spotlightSpreadDeg = updated.spreadDeg,
                spotlightIntensity = updated.intensity,
                spotlightKeyframes = existing.sortedBy { it.timeSec }
            )
        }
    }

    fun addSpotlightKeyframeAtPlayhead() {
        upsertSpotlightKeyframeAtPlayhead(recordHistory = true) { it }
        showStatusToast("Added Spotlight keyframe")
    }

    fun deleteSpotlightKeyframe(id: String) {
        updateStageBackground(recordHistory = true) { bg ->
            bg.copy(spotlightKeyframes = bg.spotlightKeyframes.filterNot { it.id == id })
        }
    }

    fun importStageBackgroundImage(uri: Uri) {
        viewModelScope.launch {
            val res = stageRenderer.importStageImageFromUri(uri)
            res.onSuccess { imported ->
                updateStageBackground(recordHistory = true) { bg ->
                    bg.copy(
                        type = StageBackgroundType.CUSTOM_IMAGE,
                        imageLocalPath = imported.localPath,
                        imageDisplayName = imported.displayName
                    )
                }
                showStatusToast("Loaded stage image: ${imported.displayName}")
            }.onFailure { err ->
                showStatusToast(err.message ?: "Failed to load stage image")
            }
        }
    }

    fun clearStageBackgroundImage() {
        updateStageBackground(recordHistory = true) { bg ->
            bg.copy(
                type = StageBackgroundType.SPOTLIGHT_STAGE,
                imageLocalPath = null,
                imageDisplayName = null
            )
        }
        showStatusToast("Cleared stage image")
    }

    fun setExportBackgroundOverride(override: ExportBackgroundOverride) {
        updateExportSettings { it.copy(backgroundOverride = override) }
    }

    // --- Module 4: Curated Theme & Color Palette Switcher ---

    fun applyPaletteToSelectedLayer(palette: StudioColorPalette) {
        updateSelectedBlock(recordHistory = true) { blk ->
            blk.copy(
                colorHex = palette.primaryTextHex,
                style = blk.style.copy(
                    gradientStartHex = palette.primaryTextHex,
                    gradientEndHex = palette.accentTextHex,
                    strokeColorHex = if (blk.style.fillOpacity < 0.1f) palette.accentTextHex else blk.style.strokeColorHex,
                    glowColorHex = if (blk.style.glowEnabled) palette.accentTextHex else blk.style.glowColorHex,
                    badgeColorHex = palette.shapeHighlightHex
                )
            )
        }
        showStatusToast("Applied \"${palette.name}\" to selected layer")
    }

    fun applyPaletteToWholeComposition(palette: StudioColorPalette) {
        mutateProject(recordHistory = true) { proj ->
            val styledBlocks = proj.blocks.mapIndexed { idx, blk ->
                val isAccent = idx % 2 == 1
                val mainColor = if (isAccent) palette.accentTextHex else palette.primaryTextHex
                val secondaryColor = if (isAccent) palette.primaryTextHex else palette.accentTextHex
                blk.copy(
                    colorHex = mainColor,
                    style = blk.style.copy(
                        gradientStartHex = mainColor,
                        gradientEndHex = secondaryColor,
                        strokeColorHex = if (blk.style.fillOpacity < 0.1f) mainColor else palette.bgHex,
                        glowColorHex = if (blk.style.glowEnabled) palette.accentTextHex else blk.style.glowColorHex,
                        badgeColorHex = palette.shapeHighlightHex
                    )
                )
            }
            val styledShapes = proj.shapeLayers.map { shape ->
                shape.copy(colorHex = palette.shapeHighlightHex)
            }
            proj.copy(
                backgroundMode = BackgroundMode.DARK_STUDIO,
                customBgColor = palette.bgHex,
                stageBackground = palette.stageBackground.copy(
                    // Preserve user's custom image path if they switch back later
                    imageLocalPath = proj.stageBackground.imageLocalPath,
                    imageDisplayName = proj.stageBackground.imageDisplayName
                ),
                activePaletteId = palette.id,
                blocks = styledBlocks,
                shapeLayers = styledShapes
            )
        }
        showStatusToast("Restyled composition: ${palette.name}")
    }

    // --- Module 5: Typography Layout Organizer, Align & Distribute, Stagger & Beat-Marker Sync ---

    fun applyAlignOrDistribute(
        action: AlignAction,
        refMode: AlignReferenceMode,
        gapPx: Float
    ) {
        val state = _uiState.value
        val (updatedProj, message) = TypographyLayoutEngine.applyAlignOrDistribute(
            project = state.project,
            selectedIds = state.selectedBlockIds,
            action = action,
            refMode = refMode,
            gapPx = gapPx.coerceIn(0f, 240f),
            bitmapCache = bitmapCache,
            timeSec = state.currentTimeSec
        )
        if (updatedProj != state.project) {
            mutateProject(recordHistory = true) { updatedProj }
        }
        showStatusToast(message)
    }

    fun applyLayoutBlueprint(
        blueprint: TypographyBlueprint,
        gapPx: Float,
        lockupAngleDeg: Float,
        autoParentToHero: Boolean
    ) {
        val state = _uiState.value
        val (updatedProj, message) = TypographyLayoutEngine.applyLayoutBlueprint(
            project = state.project,
            selectedIds = state.selectedBlockIds,
            blueprint = blueprint,
            gapPx = gapPx.coerceIn(4f, 140f),
            lockupAngleDeg = lockupAngleDeg,
            autoParentToHero = autoParentToHero,
            bitmapCache = bitmapCache,
            timeSec = state.currentTimeSec
        )
        if (updatedProj != state.project) {
            mutateProject(recordHistory = true) { updatedProj }
        }
        showStatusToast(message)
    }

    fun applyStagger(offsetFrames: Int, order: StaggerOrder) {
        val state = _uiState.value
        val (updatedProj, message) = TypographyLayoutEngine.applyStagger(
            project = state.project,
            selectedIds = state.selectedBlockIds,
            offsetFrames = offsetFrames,
            order = order
        )
        if (updatedProj != state.project) {
            mutateProject(recordHistory = true) { updatedProj }
        }
        showStatusToast(message)
    }

    fun snapSelectedLayersToBeatMarkers() {
        val state = _uiState.value
        val (updatedProj, message) = TypographyLayoutEngine.snapSelectedToBeatMarkers(
            project = state.project,
            selectedIds = state.selectedBlockIds,
            playheadSec = state.currentTimeSec
        )
        if (updatedProj != state.project) {
            mutateProject(recordHistory = true) { updatedProj }
        }
        showStatusToast(message)
    }

    // --- Module 6: Editable Motion Presets, Master Camera Keyframes & Keyframe Copy/Paste ---

    fun applyMotionPreset(
        preset: MotionPresetId,
        durationFrames: Int,
        direction: MotionDirection
    ) {
        val state = _uiState.value
        val targetIds = state.selectedBlockIds.ifEmpty {
            state.selectedBlock?.id?.let { setOf(it) } ?: emptySet()
        }
        val (updatedProj, message) = MotionPresetsEngine.applyPreset(
            project = state.project,
            targetBlockIds = targetIds,
            preset = preset,
            durationFrames = durationFrames,
            direction = direction,
            playheadSec = state.currentTimeSec,
            bitmapCache = bitmapCache
        )
        if (updatedProj != state.project) {
            mutateProject(recordHistory = true) { updatedProj }
        }
        showStatusToast(message)
    }

    fun addCameraKeyframeAtPlayhead() {
        val state = _uiState.value
        val t = state.currentTimeSec
        val eval = LayoutAndCameraSolver.evaluateCameraKeyframes(state.project.camera.keyframes, t)
        val newKf = CameraKeyframe(
            id = "cam_${UUID.randomUUID().toString().take(6)}",
            timeSec = t,
            offsetX = eval.offsetX,
            offsetY = eval.offsetY,
            zoomMultiplier = eval.zoomMultiplier,
            rotationDeg = eval.rotationDeg,
            easing = EasingType.SNAPPY_EXPO
        )
        updateCamera(recordHistory = true) { cam ->
            val filtered = cam.keyframes.filterNot { abs(it.timeSec - t) < 0.06f }
            cam.copy(keyframes = (filtered + newKf).sortedBy { it.timeSec })
        }
        showStatusToast("Added Master Camera key @ ${String.format(java.util.Locale.US, "%.2fs", t)}")
    }

    fun deleteCameraKeyframe(id: String) {
        updateCamera(recordHistory = true) { cam ->
            cam.copy(keyframes = cam.keyframes.filterNot { it.id == id })
        }
        showStatusToast("Removed Camera keyframe")
    }

    fun clearCameraKeyframes() {
        updateCamera(recordHistory = true) { cam -> cam.copy(keyframes = emptyList()) }
        showStatusToast("Cleared Master Camera keyframes")
    }

    fun deleteTrackingKeyframe(id: String) {
        updateSelectedBlock(recordHistory = true) { blk ->
            blk.copy(trackingKeyframes = blk.trackingKeyframes.filterNot { it.id == id })
        }
    }

    fun copySelectedKeyframes() {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val selKf = state.selectedKeyframe

        val clipboard: KeyframeClipboard? = if (selKf != null && selKf.blockId == blk.id) {
            when (selKf.track) {
                TransformTrack.POSITION -> {
                    val keys = blk.positionKeyframes.sortedBy { it.timeSec }
                    if (keys.isEmpty()) null else {
                        val t0 = keys.first().timeSec
                        KeyframeClipboard(
                            summary = "Position (${keys.size}k)",
                            easing = blk.easing,
                            customBezier = blk.customBezier,
                            positionKeyframes = keys.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) }
                        )
                    }
                }
                TransformTrack.SCALE -> {
                    val keys = blk.scaleKeyframes.sortedBy { it.timeSec }
                    if (keys.isEmpty()) null else {
                        val t0 = keys.first().timeSec
                        KeyframeClipboard(
                            summary = "Scale (${keys.size}k)",
                            easing = blk.easing,
                            customBezier = blk.customBezier,
                            scaleKeyframes = keys.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) }
                        )
                    }
                }
                TransformTrack.ROTATION -> {
                    val keys = blk.rotationKeyframes.sortedBy { it.timeSec }
                    if (keys.isEmpty()) null else {
                        val t0 = keys.first().timeSec
                        KeyframeClipboard(
                            summary = "Rotation (${keys.size}k)",
                            easing = blk.easing,
                            customBezier = blk.customBezier,
                            rotationKeyframes = keys.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) }
                        )
                    }
                }
                TransformTrack.OPACITY -> {
                    val keys = blk.opacityKeyframes.sortedBy { it.timeSec }
                    if (keys.isEmpty()) null else {
                        val t0 = keys.first().timeSec
                        KeyframeClipboard(
                            summary = "Opacity (${keys.size}k)",
                            easing = blk.easing,
                            customBezier = blk.customBezier,
                            opacityKeyframes = keys.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) }
                        )
                    }
                }
            }
        } else {
            val allTimes = buildList {
                blk.positionKeyframes.forEach { add(it.timeSec) }
                blk.scaleKeyframes.forEach { add(it.timeSec) }
                blk.rotationKeyframes.forEach { add(it.timeSec) }
                blk.opacityKeyframes.forEach { add(it.timeSec) }
                blk.trackingKeyframes.forEach { add(it.timeSec) }
                blk.style.badgeWipeKeyframes.forEach { add(it.timeSec) }
                blk.maskKeyframes.forEach { add(it.timeSec) }
            }
            if (allTimes.isEmpty()) {
                null
            } else {
                val t0 = allTimes.min()
                val totalKeys = allTimes.size
                KeyframeClipboard(
                    summary = "$totalKeys keys + ${blk.effectiveBezierSpec().label}",
                    easing = blk.easing,
                    customBezier = blk.customBezier,
                    positionKeyframes = blk.positionKeyframes.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) },
                    scaleKeyframes = blk.scaleKeyframes.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) },
                    rotationKeyframes = blk.rotationKeyframes.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) },
                    opacityKeyframes = blk.opacityKeyframes.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) },
                    trackingKeyframes = blk.trackingKeyframes.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) },
                    badgeWipeKeyframes = blk.style.badgeWipeKeyframes.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) },
                    maskKeyframes = blk.maskKeyframes.map { it.copy(timeSec = (it.timeSec - t0).coerceAtLeast(0f)) }
                )
            }
        }

        if (clipboard == null) {
            // Fallback gracefully to copying easing curve when layer has no explicit keyframes yet
            copyEasingCurveOnly()
            return
        }

        _uiState.update { it.copy(keyframeClipboard = clipboard) }
        showStatusToast("Copied ${clipboard.summary}")
    }

    fun copyEasingCurveOnly() {
        val blk = _uiState.value.selectedBlock ?: return
        val spec = blk.effectiveBezierSpec()
        val clip = KeyframeClipboard(
            summary = "Curve: ${spec.label}",
            easingOnly = true,
            easing = blk.easing,
            customBezier = spec
        )
        _uiState.update { it.copy(keyframeClipboard = clip) }
        showStatusToast("Copied easing curve (${spec.label})")
    }

    fun pasteClipboardAtPlayhead() {
        val state = _uiState.value
        val clip = state.keyframeClipboard
        if (clip == null) {
            showStatusToast("Clipboard empty — copy keyframes or easing first")
            return
        }
        val targetIds = state.selectedBlockIds.ifEmpty {
            state.selectedBlock?.id?.let { setOf(it) } ?: emptySet()
        }
        if (targetIds.isEmpty()) return
        val tPlay = state.currentTimeSec

        mutateProject(recordHistory = true) { proj ->
            val updatedBlocks = proj.blocks.map { blk ->
                if (blk.id !in targetIds) return@map blk
                if (clip.easingOnly) {
                    blk.copy(
                        easing = clip.easing,
                        customBezier = clip.customBezier
                    )
                } else {
                    val shiftedPos = clip.positionKeyframes.map { it.copy(timeSec = it.timeSec + tPlay) }
                    val shiftedScale = clip.scaleKeyframes.map { it.copy(timeSec = it.timeSec + tPlay) }
                    val shiftedRot = clip.rotationKeyframes.map { it.copy(timeSec = it.timeSec + tPlay) }
                    val shiftedOp = clip.opacityKeyframes.map { it.copy(timeSec = it.timeSec + tPlay) }
                    val shiftedTrk = if (containsArabic(blk.text)) {
                        emptyList()
                    } else {
                        clip.trackingKeyframes.map { it.copy(timeSec = it.timeSec + tPlay) }
                    }
                    val shiftedBadge = clip.badgeWipeKeyframes.map { it.copy(timeSec = it.timeSec + tPlay) }
                    val shiftedMask = clip.maskKeyframes.map { it.copy(timeSec = it.timeSec + tPlay) }

                    blk.copy(
                        easing = clip.easing,
                        customBezier = clip.customBezier,
                        positionKeyframes = if (shiftedPos.isNotEmpty()) {
                            MotionPresetsEngine.mergePastedMotion(blk.positionKeyframes, shiftedPos)
                        } else blk.positionKeyframes,
                        scaleKeyframes = if (shiftedScale.isNotEmpty()) {
                            MotionPresetsEngine.mergePastedScalar(blk.scaleKeyframes, shiftedScale)
                        } else blk.scaleKeyframes,
                        rotationKeyframes = if (shiftedRot.isNotEmpty()) {
                            MotionPresetsEngine.mergePastedScalar(blk.rotationKeyframes, shiftedRot)
                        } else blk.rotationKeyframes,
                        opacityKeyframes = if (shiftedOp.isNotEmpty()) {
                            MotionPresetsEngine.mergePastedScalar(blk.opacityKeyframes, shiftedOp)
                        } else blk.opacityKeyframes,
                        trackingKeyframes = if (shiftedTrk.isNotEmpty()) {
                            MotionPresetsEngine.mergePastedScalar(blk.trackingKeyframes, shiftedTrk)
                        } else blk.trackingKeyframes,
                        matteMode = if (shiftedMask.isNotEmpty() && blk.matteMode == MatteMode.NONE) {
                            MatteMode.MASK_BOX_ADD
                        } else blk.matteMode,
                        maskKeyframes = if (shiftedMask.isNotEmpty()) {
                            MotionPresetsEngine.mergePastedMask(blk.maskKeyframes, shiftedMask)
                        } else blk.maskKeyframes,
                        style = if (shiftedBadge.isNotEmpty()) {
                            blk.style.copy(
                                badgeEnabled = true,
                                badgeWipeKeyframes = MotionPresetsEngine.mergePastedScalar(
                                    blk.style.badgeWipeKeyframes,
                                    shiftedBadge
                                )
                            )
                        } else blk.style
                    )
                }
            }
            proj.copy(blocks = updatedBlocks)
        }
        val n = targetIds.size
        showStatusToast("Pasted ${clip.summary} onto $n layer${if (n == 1) "" else "s"}")
    }

    // --- Destruction, Cracks & Breaking FX Suite (100% Deterministic, Manual & Keyframeable) ---

    fun updateSelectedBlockDestructionFx(
        recordHistory: Boolean = true,
        transform: (DestructionFxConfig) -> DestructionFxConfig
    ) {
        updateSelectedBlock(recordHistory = recordHistory) { blk ->
            blk.copy(destructionFx = transform(blk.destructionFx))
        }
    }

    fun setDestructionParamValue(param: DestructionParam, value: Float) {
        val state = _uiState.value
        val t = state.currentTimeSec
        updateSelectedBlock(recordHistory = false) { blk ->
            val fx = blk.destructionFx
            val existingKfs = fx.keyframesFor(param)
            if (existingKfs.isNotEmpty()) {
                blk.copy(
                    destructionFx = fx.withKeyframes(
                        param,
                        upsertScalarInList(existingKfs, t, value)
                    )
                )
            } else {
                blk.copy(destructionFx = fx.withBaseValue(param, value))
            }
        }
    }

    fun addDestructionKeyframeAtPlayhead(param: DestructionParam) {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t = state.currentTimeSec
        val currentVal = LayoutAndCameraSolver.evaluateScalarTrack(
            keyframes = blk.destructionFx.keyframesFor(param),
            easing = blk.easing,
            timeSec = t,
            defaultValue = blk.destructionFx.baseValueFor(param),
            customBezier = blk.customBezier
        )
        updateSelectedBlock(recordHistory = true) { b ->
            val existing = b.destructionFx.keyframesFor(param)
            b.copy(
                destructionFx = b.destructionFx.withKeyframes(
                    param,
                    upsertScalarInList(existing, t, currentVal)
                )
            )
        }
        showStatusToast("Keyframed ${param.label} @ ${String.format(java.util.Locale.US, "%.2fs", t)}")
    }

    fun deleteDestructionKeyframe(param: DestructionParam, keyframeId: String) {
        updateSelectedBlock(recordHistory = true) { b ->
            val existing = b.destructionFx.keyframesFor(param)
            b.copy(
                destructionFx = b.destructionFx.withKeyframes(
                    param,
                    existing.filterNot { it.id == keyframeId }
                )
            )
        }
    }

    fun updateImpactPointLive(blockId: String, normX: Float, normY: Float) {
        // Live canvas drag without per-pixel undo snapshots; commitEditTransaction() commits 1 step on release
        mutateProject(recordHistory = false) { proj ->
            val updated = proj.blocks.map { blk ->
                if (blk.id != blockId) blk
                else blk.copy(
                    destructionFx = blk.destructionFx.copy(
                        shatter = blk.destructionFx.shatter.copy(
                            impactX = normX.coerceIn(-1.2f, 1.2f),
                            impactY = normY.coerceIn(-1.2f, 1.2f)
                        )
                    )
                )
            }
            proj.copy(blocks = updated)
        }
    }

    fun applyDestructionQuickKeyframes(presetKey: String) {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t0 = state.currentTimeSec.coerceAtLeast(blk.startTime)

        fun kf(t: Float, v: Float) = ScalarKeyframe(
            id = "dkf_${UUID.randomUUID().toString().take(6)}",
            timeSec = t.coerceAtLeast(0f),
            value = v
        )

        val message: String = when (presetKey) {
            "crack_shatter" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val sh = b.destructionFx.shatter
                    b.copy(
                        destructionFx = b.destructionFx.copy(
                            shatter = sh.copy(
                                enabled = true,
                                keyframes = sh.keyframes + mapOf(
                                    DestructionParam.CRACK_SPREAD to listOf(kf(t0, 0f), kf(t0 + 0.42f, 100f)),
                                    DestructionParam.SHATTER_PROGRESS to listOf(kf(t0 + 0.36f, 0f), kf(t0 + 1.05f, 100f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Crack -> Shatter @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "reassemble" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val sh = b.destructionFx.shatter
                    b.copy(
                        destructionFx = b.destructionFx.copy(
                            shatter = sh.copy(
                                enabled = true,
                                keyframes = sh.keyframes + mapOf(
                                    DestructionParam.SHATTER_PROGRESS to listOf(kf(t0, 100f), kf(t0 + 0.78f, 0f)),
                                    DestructionParam.CRACK_SPREAD to listOf(kf(t0, 90f), kf(t0 + 0.85f, 0f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Reverse Reassembly @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "multi_slice" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val ms = b.destructionFx.multiSlice
                    b.copy(
                        destructionFx = b.destructionFx.copy(
                            multiSlice = ms.copy(
                                enabled = true,
                                stripCount = ms.stripCount.coerceAtLeast(6),
                                keyframes = ms.keyframes + mapOf(
                                    DestructionParam.SLICE_GAP to listOf(kf(t0, 0f), kf(t0 + 0.52f, 34f)),
                                    DestructionParam.SLICE_ALTERNATE_SLIDE to listOf(kf(t0, 0f), kf(t0 + 0.56f, 165f)),
                                    DestructionParam.SLICE_OPACITY_FALLOFF to listOf(kf(t0, 0f), kf(t0 + 0.60f, 80f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Multi-Slice Split @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "dust_dissolve" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val du = b.destructionFx.dust
                    b.copy(
                        destructionFx = b.destructionFx.copy(
                            dust = du.copy(
                                enabled = true,
                                keyframes = du.keyframes + mapOf(
                                    DestructionParam.DUST_PROGRESS to listOf(kf(t0, 0f), kf(t0 + 0.95f, 100f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Dust Disintegration @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "glitch_burst" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val gl = b.destructionFx.glitch
                    b.copy(
                        destructionFx = b.destructionFx.copy(
                            glitch = gl.copy(
                                enabled = true,
                                keyframes = gl.keyframes + mapOf(
                                    DestructionParam.GLITCH_RGB_X to listOf(kf(t0, 0f), kf(t0 + 0.08f, 24f), kf(t0 + 0.24f, -18f), kf(t0 + 0.38f, 0f)),
                                    DestructionParam.GLITCH_TEAR_INTENSITY to listOf(kf(t0, 0f), kf(t0 + 0.12f, 82f), kf(t0 + 0.36f, 0f)),
                                    DestructionParam.GLITCH_BLOCK_DISPLACEMENT to listOf(kf(t0, 0f), kf(t0 + 0.14f, 65f), kf(t0 + 0.36f, 0f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Glitch Burst @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "liquid_wave" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val lq = b.destructionFx.liquid
                    b.copy(
                        destructionFx = b.destructionFx.copy(
                            liquid = lq.copy(
                                enabled = true,
                                keyframes = lq.keyframes + mapOf(
                                    DestructionParam.LIQUID_AMPLITUDE to listOf(kf(t0, 0f), kf(t0 + 0.35f, 26f), kf(t0 + 0.85f, 0f)),
                                    DestructionParam.LIQUID_PHASE to listOf(kf(t0, 0f), kf(t0 + 0.85f, 360f)),
                                    DestructionParam.LIQUID_DRIP_PROGRESS to listOf(kf(t0, 0f), kf(t0 + 0.75f, 85f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Liquid Distortion @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            else -> return
        }
        showStatusToast(message)
    }

    // --- Pro Motion, 2.5D Perspective & Kinetic Physics Suite (100% Deterministic, Manual & Keyframeable) ---

    fun updateSelectedBlockProMotion(
        recordHistory: Boolean = true,
        transform: (ProMotionConfig) -> ProMotionConfig
    ) {
        updateSelectedBlock(recordHistory = recordHistory) { blk ->
            blk.copy(proMotion = transform(blk.proMotion))
        }
    }

    fun setProMotionParamValue(param: ProMotionParam, value: Float) {
        val state = _uiState.value
        val t = state.currentTimeSec
        updateSelectedBlock(recordHistory = false) { blk ->
            val pm = blk.proMotion
            val existingKfs = pm.keyframesFor(param)
            if (existingKfs.isNotEmpty()) {
                blk.copy(
                    proMotion = pm.withKeyframes(
                        param,
                        upsertScalarInList(existingKfs, t, value)
                    )
                )
            } else {
                blk.copy(proMotion = pm.withBaseValue(param, value))
            }
        }
    }

    fun addProMotionKeyframeAtPlayhead(param: ProMotionParam) {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t = state.currentTimeSec
        val currentVal = LayoutAndCameraSolver.evaluateScalarTrack(
            keyframes = blk.proMotion.keyframesFor(param),
            easing = blk.easing,
            timeSec = t,
            defaultValue = blk.proMotion.baseValueFor(param),
            customBezier = blk.customBezier,
            spring = blk.proMotion.spring
        )
        updateSelectedBlock(recordHistory = true) { b ->
            val existing = b.proMotion.keyframesFor(param)
            b.copy(
                proMotion = b.proMotion.withKeyframes(
                    param,
                    upsertScalarInList(existing, t, currentVal)
                )
            )
        }
        showStatusToast("Keyframed ${param.label} @ ${String.format(java.util.Locale.US, "%.2fs", t)}")
    }

    fun deleteProMotionKeyframe(param: ProMotionParam, keyframeId: String) {
        updateSelectedBlock(recordHistory = true) { b ->
            val existing = b.proMotion.keyframesFor(param)
            b.copy(
                proMotion = b.proMotion.withKeyframes(
                    param,
                    existing.filterNot { it.id == keyframeId }
                )
            )
        }
    }

    fun applyProMotionQuickKeyframes(presetKey: String) {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t0 = state.currentTimeSec.coerceAtLeast(blk.startTime)

        fun kf(t: Float, v: Float) = ScalarKeyframe(
            id = "pkf_${UUID.randomUUID().toString().take(6)}",
            timeSec = t.coerceAtLeast(0f),
            value = v
        )

        val message: String = when (presetKey) {
            "flip_3d_in" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val p = b.proMotion.perspective
                    b.copy(
                        proMotion = b.proMotion.copy(
                            perspective = p.copy(
                                enabled = true,
                                keyframes = p.keyframes + mapOf(
                                    ProMotionParam.TILT_X to listOf(kf(t0, -78f), kf(t0 + 0.62f, 0f)),
                                    ProMotionParam.TILT_Y to listOf(kf(t0, 34f), kf(t0 + 0.62f, 0f))
                                )
                            )
                        )
                    )
                }
                "Keyframed 3D Flip In @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "range_cascade" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val ra = b.proMotion.rangeAnimator
                    b.copy(
                        proMotion = b.proMotion.copy(
                            rangeAnimator = ra.copy(
                                enabled = true,
                                keyframes = ra.keyframes + mapOf(
                                    ProMotionParam.RANGE_START to listOf(kf(t0, 0f), kf(t0 + 0.72f, 100f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Word Cascade @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "typewriter_reveal" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val rv = b.proMotion.revealAndArc
                    b.copy(
                        proMotion = b.proMotion.copy(
                            revealAndArc = rv.copy(
                                revealMode = RevealContentMode.TYPEWRITER,
                                keyframes = rv.keyframes + mapOf(
                                    ProMotionParam.TYPEWRITER_PROGRESS to listOf(kf(t0, 0f), kf(t0 + 1.0f, 100f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Typewriter Reveal @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "counter_roll" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val rv = b.proMotion.revealAndArc
                    val target = if (rv.counterValue > 1f) rv.counterValue else 1000f
                    b.copy(
                        proMotion = b.proMotion.copy(
                            revealAndArc = rv.copy(
                                revealMode = RevealContentMode.NUMBER_COUNTER,
                                keyframes = rv.keyframes + mapOf(
                                    ProMotionParam.COUNTER_VALUE to listOf(kf(t0, 0f), kf(t0 + 1.1f, target))
                                )
                            )
                        )
                    )
                }
                "Keyframed Number Counter Roll @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "arc_sweep" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val rv = b.proMotion.revealAndArc
                    b.copy(
                        proMotion = b.proMotion.copy(
                            revealAndArc = rv.copy(
                                arcEnabled = true,
                                keyframes = rv.keyframes + mapOf(
                                    ProMotionParam.ARC_OFFSET to listOf(kf(t0, -35f), kf(t0 + 0.75f, 0f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Text-on-Arc Sweep @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            else -> return
        }
        showStatusToast(message)
    }

    // --- Cinematic Lighting, Blend Modes, Camera/Layer Shake, Lens Blur & Trim Paths ---

    fun setSelectedBlockBlendMode(mode: LayerBlendMode) {
        updateSelectedBlock(recordHistory = true) { blk ->
            blk.copy(cinematicFx = blk.cinematicFx.copy(blendMode = mode))
        }
        showStatusToast("Blend Mode: ${mode.label}")
    }

    fun updateSelectedBlockCinematicFx(
        recordHistory: Boolean = true,
        transform: (CinematicFxConfig) -> CinematicFxConfig
    ) {
        updateSelectedBlock(recordHistory = recordHistory) { blk ->
            blk.copy(cinematicFx = transform(blk.cinematicFx))
        }
    }

    fun setCinematicParamValue(param: CinematicParam, value: Float) {
        val state = _uiState.value
        val t = state.currentTimeSec
        updateSelectedBlock(recordHistory = false) { blk ->
            val fx = blk.cinematicFx
            val existingKfs = fx.keyframesFor(param)
            if (existingKfs.isNotEmpty()) {
                blk.copy(
                    cinematicFx = fx.withKeyframes(
                        param,
                        upsertScalarInList(existingKfs, t, value)
                    )
                )
            } else {
                blk.copy(cinematicFx = fx.withBaseValue(param, value))
            }
        }
    }

    fun addCinematicKeyframeAtPlayhead(param: CinematicParam) {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t = state.currentTimeSec
        val currentVal = LayoutAndCameraSolver.evaluateScalarTrack(
            keyframes = blk.cinematicFx.keyframesFor(param),
            easing = blk.easing,
            timeSec = t,
            defaultValue = blk.cinematicFx.baseValueFor(param),
            customBezier = blk.customBezier,
            spring = blk.proMotion.spring
        )
        updateSelectedBlock(recordHistory = true) { b ->
            val existing = b.cinematicFx.keyframesFor(param)
            b.copy(
                cinematicFx = b.cinematicFx.withKeyframes(
                    param,
                    upsertScalarInList(existing, t, currentVal)
                )
            )
        }
        showStatusToast("Keyframed ${param.label} @ ${String.format(java.util.Locale.US, "%.2fs", t)}")
    }

    fun deleteCinematicKeyframe(param: CinematicParam, keyframeId: String) {
        updateSelectedBlock(recordHistory = true) { b ->
            val existing = b.cinematicFx.keyframesFor(param)
            b.copy(
                cinematicFx = b.cinematicFx.withKeyframes(
                    param,
                    existing.filterNot { it.id == keyframeId }
                )
            )
        }
    }

    fun applyCinematicQuickKeyframes(presetKey: String) {
        val state = _uiState.value
        val blk = state.selectedBlock ?: return
        val t0 = state.currentTimeSec.coerceAtLeast(blk.startTime)

        fun kf(t: Float, v: Float) = ScalarKeyframe(
            id = "ckf_${UUID.randomUUID().toString().take(6)}",
            timeSec = t.coerceAtLeast(0f),
            value = v
        )

        val message: String = when (presetKey) {
            "light_sweep_pass" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val ls = b.cinematicFx.lightSweep
                    b.copy(
                        cinematicFx = b.cinematicFx.copy(
                            lightSweep = ls.copy(
                                enabled = true,
                                keyframes = ls.keyframes + mapOf(
                                    CinematicParam.SWEEP_POSITION to listOf(kf(t0, -65f), kf(t0 + 0.75f, 165f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Light Sweep Pass @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "layer_impact_shake" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val sh = b.cinematicFx.shake
                    b.copy(
                        cinematicFx = b.cinematicFx.copy(
                            shake = sh.copy(
                                enabled = true,
                                frequencyHz = 18f,
                                keyframes = sh.keyframes + mapOf(
                                    CinematicParam.SHAKE_AMP_X to listOf(kf(t0, 42f), kf(t0 + 0.42f, 0f)),
                                    CinematicParam.SHAKE_AMP_Y to listOf(kf(t0, 32f), kf(t0 + 0.42f, 0f)),
                                    CinematicParam.SHAKE_ROTATION to listOf(kf(t0, 4.5f), kf(t0 + 0.42f, 0f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Layer Impact Hit @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "layer_handheld" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val sh = b.cinematicFx.shake
                    b.copy(
                        cinematicFx = b.cinematicFx.copy(
                            shake = sh.copy(
                                enabled = true,
                                amplitudeX = 8f,
                                amplitudeY = 6f,
                                frequencyHz = 1.6f,
                                rotationDeg = 0.9f,
                                keyframes = emptyMap()
                            )
                        )
                    )
                }
                "Applied Layer Handheld Float"
            }

            "rack_focus_in" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val lb = b.cinematicFx.lensBlur
                    b.copy(
                        cinematicFx = b.cinematicFx.copy(
                            lensBlur = lb.copy(
                                enabled = true,
                                keyframes = lb.keyframes + mapOf(
                                    CinematicParam.GAUSSIAN_BLUR to listOf(kf(t0, 32f), kf(t0 + 0.65f, 0f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Rack Focus In @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "whip_zoom_blur" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val lb = b.cinematicFx.lensBlur
                    b.copy(
                        cinematicFx = b.cinematicFx.copy(
                            lensBlur = lb.copy(
                                enabled = true,
                                directionalMode = DirectionalBlurMode.ZOOM,
                                keyframes = lb.keyframes + mapOf(
                                    CinematicParam.DIR_BLUR_AMOUNT to listOf(kf(t0, 68f), kf(t0 + 0.45f, 0f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Whip Zoom Blur @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "trim_draw_in" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val tp = b.cinematicFx.trimPath
                    b.copy(
                        cinematicFx = b.cinematicFx.copy(
                            trimPath = tp.copy(
                                enabled = true,
                                trimStartPct = 0f,
                                keyframes = (tp.keyframes - CinematicParam.TRIM_START) + mapOf(
                                    CinematicParam.TRIM_END to listOf(kf(t0, 0f), kf(t0 + 0.65f, 100f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Trim Path Draw-In @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            "trim_wipe_through" -> {
                updateSelectedBlock(recordHistory = true) { b ->
                    val tp = b.cinematicFx.trimPath
                    b.copy(
                        cinematicFx = b.cinematicFx.copy(
                            trimPath = tp.copy(
                                enabled = true,
                                keyframes = tp.keyframes + mapOf(
                                    CinematicParam.TRIM_END to listOf(kf(t0, 0f), kf(t0 + 0.55f, 100f)),
                                    CinematicParam.TRIM_START to listOf(kf(t0 + 0.25f, 0f), kf(t0 + 0.80f, 100f))
                                )
                            )
                        )
                    )
                }
                "Keyframed Trim Path Wipe-Through @ ${String.format(java.util.Locale.US, "%.2fs", t0)}"
            }

            else -> return
        }
        showStatusToast(message)
    }

    // --- Master Camera Deterministic Shake (Impact / Handheld) ---

    fun updateCameraShake(
        recordHistory: Boolean = true,
        transform: (DeterministicShakeConfig) -> DeterministicShakeConfig
    ) {
        updateCamera(recordHistory = recordHistory) { cam ->
            cam.copy(shake = transform(cam.shake))
        }
    }

    fun setCameraShakeParam(param: CinematicParam, value: Float) {
        val t = _uiState.value.currentTimeSec
        updateCamera(recordHistory = false) { cam ->
            val sh = cam.shake
            val existingKfs = sh.keyframesFor(param)
            if (existingKfs.isNotEmpty()) {
                cam.copy(shake = sh.withKeyframes(param, upsertScalarInList(existingKfs, t, value)))
            } else {
                cam.copy(shake = sh.withBaseValue(param, value))
            }
        }
    }

    fun addCameraShakeKeyframeAtPlayhead(param: CinematicParam) {
        val state = _uiState.value
        val t = state.currentTimeSec
        val sh = state.project.camera.shake
        val currentVal = LayoutAndCameraSolver.evaluateScalarTrack(
            keyframes = sh.keyframesFor(param),
            easing = EasingType.SMOOTH_DECEL,
            timeSec = t,
            defaultValue = sh.baseValueFor(param)
        )
        updateCamera(recordHistory = true) { cam ->
            val existing = cam.shake.keyframesFor(param)
            cam.copy(shake = cam.shake.withKeyframes(param, upsertScalarInList(existing, t, currentVal)))
        }
        showStatusToast("Keyframed Camera ${param.label} @ ${String.format(java.util.Locale.US, "%.2fs", t)}")
    }

    fun deleteCameraShakeKeyframe(param: CinematicParam, keyframeId: String) {
        updateCamera(recordHistory = true) { cam ->
            val existing = cam.shake.keyframesFor(param)
            cam.copy(shake = cam.shake.withKeyframes(param, existing.filterNot { it.id == keyframeId }))
        }
    }

    fun applyCameraShakeQuickPreset(presetKey: String) {
        val t0 = _uiState.value.currentTimeSec.coerceAtLeast(0f)
        fun kf(t: Float, v: Float) = ScalarKeyframe(
            id = "camsh_${UUID.randomUUID().toString().take(6)}",
            timeSec = t.coerceAtLeast(0f),
            value = v
        )

        when (presetKey) {
            "camera_impact_hit" -> {
                updateCameraShake(recordHistory = true) { sh ->
                    sh.copy(
                        enabled = true,
                        frequencyHz = 19f,
                        keyframes = sh.keyframes + mapOf(
                            CinematicParam.SHAKE_AMP_X to listOf(kf(t0, 56f), kf(t0 + 0.42f, 0f)),
                            CinematicParam.SHAKE_AMP_Y to listOf(kf(t0, 44f), kf(t0 + 0.42f, 0f)),
                            CinematicParam.SHAKE_ROTATION to listOf(kf(t0, 4.8f), kf(t0 + 0.42f, 0f))
                        )
                    )
                }
                showStatusToast("Keyframed Camera Impact Hit @ ${String.format(java.util.Locale.US, "%.2fs", t0)}")
            }

            "camera_handheld_float" -> {
                updateCameraShake(recordHistory = true) { sh ->
                    sh.copy(
                        enabled = true,
                        amplitudeX = 11f,
                        amplitudeY = 9f,
                        frequencyHz = 1.4f,
                        rotationDeg = 0.85f,
                        keyframes = emptyMap()
                    )
                }
                showStatusToast("Applied Camera Handheld Float")
            }
        }
    }
}
