package com.example.studio.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.studio.model.AspectRatioPreset
import com.example.studio.model.ExportState
import com.example.studio.model.TransformTrack
import com.example.studio.ui.components.StudioCanvasPreview
import com.example.studio.ui.components.TimelineScrubber
import com.example.studio.ui.panels.BlockInspectorPanel
import com.example.studio.ui.panels.CameraAndBgPanel
import com.example.studio.ui.panels.ColorPalettesPanel
import com.example.studio.ui.panels.CombinedRightStudioPanel
import com.example.studio.ui.panels.ExportOnlyPanel
import com.example.studio.ui.panels.ExportStudioModal
import com.example.studio.ui.panels.MotionFrameBracketIcon
import com.example.studio.ui.panels.ScriptAndBlocksPanel
import com.example.studio.ui.panels.ShortcutsCheatSheetModal
import com.example.studio.viewmodel.StudioInspectorTab
import com.example.studio.viewmodel.StudioUiState
import com.example.studio.viewmodel.StudioViewModel
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun KineticStudioScreen(
    viewModel: StudioViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var isTextInputFocused by remember { mutableStateOf(false) }
    var isShiftHeld by remember { mutableStateOf(false) }
    var isCtrlOrMetaHeld by remember { mutableStateOf(false) }
    var isShortcutsModalOpen by rememberSaveable { mutableStateOf(false) }

    // Zero-permission SAF audio file picker (MP3 / WAV / M4A / OGG)
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            viewModel.loadAudioTrack(uri)
        }
    }

    // Zero-permission SAF Save Project (.kine.json)
    val saveProjectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.saveProjectToUri(uri)
        }
    }

    // Zero-permission SAF Open Project (.kine.json)
    val openProjectLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.loadProjectFromUri(uri)
        }
    }

    // Zero-permission SAF Custom Font picker (.ttf / .otf / .woff2)
    val fontPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importCustomFont(uri)
        }
    }

    // Zero-permission Android Photo Picker for Custom Stage Background Image
    val stageImagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importStageBackgroundImage(uri)
        }
    }

    fun pickAudioFile() {
        audioPickerLauncher.launch(arrayOf("audio/*"))
    }

    fun pickStageImage() {
        stageImagePickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    fun saveProjectFile() {
        saveProjectLauncher.launch(viewModel.suggestedProjectFileName())
    }

    fun openProjectFile() {
        openProjectLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream", "*/*"))
    }

    fun pickCustomFontFile() {
        fontPickerLauncher.launch(
            arrayOf(
                "font/*",
                "application/x-font-ttf",
                "application/x-font-otf",
                "application/font-woff2",
                "application/octet-stream",
                "*/*"
            )
        )
    }

    fun shareExportedFile(completed: ExportState.Completed) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = completed.mimeType
            putExtra(Intent.EXTRA_STREAM, completed.shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share MotionFrame Export"))
    }

    Scaffold(
        containerColor = StudioObsidian,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { _ ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(StudioObsidian)
                .statusBarsPadding()
                // Input-safe After Effects keyboard shortcuts + Shift/Ctrl multi-select & Copy/Paste (strictly disabled while typing in any text field or modal)
                .onPreviewKeyEvent { event ->
                    when (event.key) {
                        Key.ShiftLeft, Key.ShiftRight -> {
                            isShiftHeld = event.type == KeyEventType.KeyDown
                            return@onPreviewKeyEvent false
                        }
                        Key.CtrlLeft, Key.CtrlRight, Key.MetaLeft, Key.MetaRight -> {
                            isCtrlOrMetaHeld = event.type == KeyEventType.KeyDown
                            return@onPreviewKeyEvent false
                        }
                        else -> Unit
                    }
                    if (isTextInputFocused || state.isExportModalOpen || isShortcutsModalOpen) {
                        return@onPreviewKeyEvent false
                    }
                    if (event.type != KeyEventType.KeyDown) {
                        return@onPreviewKeyEvent false
                    }
                    val cmdOrCtrl = event.isCtrlPressed || event.isMetaPressed
                    when (event.key) {
                        Key.Z -> if (cmdOrCtrl) {
                            if (event.isShiftPressed) viewModel.redo() else viewModel.undo()
                            true
                        } else false

                        Key.Y -> if (cmdOrCtrl) {
                            viewModel.redo()
                            true
                        } else false

                        Key.C -> if (cmdOrCtrl) {
                            viewModel.copySelectedKeyframes()
                            true
                        } else false

                        Key.V -> if (cmdOrCtrl) {
                            viewModel.pasteClipboardAtPlayhead()
                            true
                        } else false

                        Key.S -> if (cmdOrCtrl) {
                            saveProjectFile()
                            true
                        } else {
                            viewModel.toggleTransformTrack(TransformTrack.SCALE)
                            true
                        }

                        Key.O -> if (cmdOrCtrl) {
                            openProjectFile()
                            true
                        } else false

                        Key.Spacebar -> {
                            viewModel.togglePlay()
                            true
                        }

                        Key.DirectionLeft -> {
                            viewModel.stepFrames(if (event.isShiftPressed) -10 else -1)
                            true
                        }

                        Key.DirectionRight -> {
                            viewModel.stepFrames(if (event.isShiftPressed) 10 else 1)
                            true
                        }

                        Key.J -> {
                            viewModel.jumpToPreviousKeyframe()
                            true
                        }

                        Key.K -> {
                            viewModel.jumpToNextKeyframe()
                            true
                        }

                        Key.P -> {
                            viewModel.toggleTransformTrack(TransformTrack.POSITION)
                            true
                        }

                        Key.R -> {
                            viewModel.toggleTransformTrack(TransformTrack.ROTATION)
                            true
                        }

                        Key.T -> {
                            viewModel.toggleTransformTrack(TransformTrack.OPACITY)
                            true
                        }

                        Key.U -> {
                            viewModel.revealAllKeyframedTracks()
                            true
                        }

                        Key.Delete, Key.Backspace -> {
                            viewModel.deleteSelectedKeyframeOrLayer()
                            true
                        }

                        Key.M -> {
                            viewModel.addMarkerAtPlayhead()
                            true
                        }

                        Key.F1 -> {
                            isShortcutsModalOpen = true
                            true
                        }

                        Key.Slash -> if (event.isShiftPressed) {
                            isShortcutsModalOpen = true
                            true
                        } else false

                        else -> false
                    }
                }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                StudioTopBar(
                    state = state,
                    onUndo = viewModel::undo,
                    onRedo = viewModel::redo,
                    onOpenProject = ::openProjectFile,
                    onSaveProject = ::saveProjectFile,
                    onOpenShortcuts = { isShortcutsModalOpen = true },
                    onLoadArabic = viewModel::loadArabicPreset,
                    onLoadEnglish = viewModel::loadEnglishPreset,
                    onSetAspectRatio = viewModel::setAspectRatio,
                    onQuickExportClick = viewModel::openExportModal
                )

                HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

                // Clean Audio Relink Banner when an auto-saved or opened .kine.json project references an audio file
                val relinkName = state.project.audioRelinkName
                if (relinkName != null && state.project.audioTrack == null) {
                    AudioRelinkBanner(
                        fileName = relinkName,
                        onRelinkClick = ::pickAudioFile,
                        onDismiss = viewModel::dismissAudioRelinkPrompt
                    )
                    HorizontalDivider(color = KineticAmber.copy(alpha = 0.4f), thickness = 0.5.dp)
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    val isExpanded = maxWidth >= 840.dp
                    if (isExpanded) {
                        ExpandedThreePaneStudio(
                            state = state,
                            viewModel = viewModel,
                            isShiftHeld = isShiftHeld,
                            isCtrlOrMetaHeld = isCtrlOrMetaHeld,
                            onTextFieldFocusChanged = { isTextInputFocused = it },
                            onPickAudio = ::pickAudioFile,
                            onUploadCustomFont = ::pickCustomFontFile,
                            onPickStageImage = ::pickStageImage,
                            onShareFile = ::shareExportedFile
                        )
                    } else {
                        CompactMobileStudio(
                            state = state,
                            viewModel = viewModel,
                            isShiftHeld = isShiftHeld,
                            isCtrlOrMetaHeld = isCtrlOrMetaHeld,
                            onTextFieldFocusChanged = { isTextInputFocused = it },
                            onPickAudio = ::pickAudioFile,
                            onUploadCustomFont = ::pickCustomFontFile,
                            onPickStageImage = ::pickStageImage,
                            onShareFile = ::shareExportedFile
                        )
                    }
                }
            }

            // Floating HUD status toast for Undo/Redo, .kine.json Save/Open, Font Upload, and AE Shortcuts
            AnimatedVisibility(
                visible = state.statusToast != null,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 66.dp, start = 16.dp, end = 16.dp)
            ) {
                state.statusToast?.let { message ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(StudioSurfaceHighest.copy(alpha = 0.96f))
                            .border(1.dp, KineticCyan.copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("studio_status_toast"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(KineticCyan)
                        )
                        Text(
                            text = message,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (state.isExportModalOpen) {
        ExportStudioModal(
            project = state.project,
            currentTimeSec = state.currentTimeSec,
            exportState = state.exportState,
            onDismiss = viewModel::closeExportModal,
            onSetBackgroundMode = viewModel::setBackgroundMode,
            onSetCustomBgColor = viewModel::setCustomBgColor,
            onUpdateExportSettings = viewModel::updateExportSettings,
            onSetWorkAreaIn = viewModel::setWorkAreaStartToPlayhead,
            onSetWorkAreaOut = viewModel::setWorkAreaEndToPlayhead,
            onStartPngSequence = viewModel::startPngSequenceExport,
            onExportAeScript = viewModel::exportAfterEffectsScript,
            onStartFastPreview = viewModel::startFastPreviewExport,
            onCancelExport = viewModel::cancelExport,
            onShareFile = ::shareExportedFile,
            onDismissResult = viewModel::dismissExportResult
        )
    }

    if (isShortcutsModalOpen) {
        ShortcutsCheatSheetModal(onDismiss = { isShortcutsModalOpen = false })
    }
}

@Composable
private fun AudioRelinkBanner(
    fileName: String,
    onRelinkClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(KineticAmber.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("audio_relink_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AudioFile,
            contentDescription = null,
            tint = KineticAmber,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Audio offline · Relink required",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = KineticAmber
            )
            Text(
                text = fileName,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Button(
            onClick = onRelinkClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = KineticAmber,
                contentColor = StudioObsidian
            ),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier
                .height(34.dp)
                .testTag("relink_audio_button")
        ) {
            Text(
                text = stringResource(R.string.action_relink_audio),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(34.dp)
                .testTag("dismiss_relink_audio_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.cd_dismiss_relink),
                tint = TextSecondary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun StudioTopBar(
    state: StudioUiState,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onOpenProject: () -> Unit,
    onSaveProject: () -> Unit,
    onOpenShortcuts: () -> Unit,
    onLoadArabic: () -> Unit,
    onLoadEnglish: () -> Unit,
    onSetAspectRatio: (AspectRatioPreset) -> Unit,
    onQuickExportClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // MotionFrame minimal pro-editor wordmark badge with custom frame-bracket icon & auto-save dot
        Row(
            modifier = Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(StudioObsidian)
                .border(0.8.dp, KineticCyan.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                .padding(start = 6.dp, end = 8.dp)
                .testTag("motionframe_brand_badge"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier.size(20.dp),
                contentAlignment = Alignment.Center
            ) {
                MotionFrameBracketIcon(modifier = Modifier.size(18.dp))
                if (state.hasAutoSaved) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(KineticMint)
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Motion",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = "Frame",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = KineticCyan,
                    maxLines = 1
                )
            }
        }

        // Scrollable NLE toolbar strip so Undo/Redo, Open/Save, Shortcuts, Presets, and Ratios never clip on phones
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Undo / Redo group
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioObsidian)
                    .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TopIconPillButton(
                    icon = Icons.AutoMirrored.Rounded.Undo,
                    contentDescription = stringResource(R.string.cd_undo),
                    enabled = state.canUndo,
                    onClick = onUndo,
                    testTag = "top_undo_button"
                )
                TopIconPillButton(
                    icon = Icons.AutoMirrored.Rounded.Redo,
                    contentDescription = stringResource(R.string.cd_redo),
                    enabled = state.canRedo,
                    onClick = onRedo,
                    testTag = "top_redo_button"
                )
            }

            // Open / Save (.mframe.json & .kine.json) + Keyboard Shortcuts group
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioObsidian)
                    .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                TopIconPillButton(
                    icon = Icons.Rounded.FolderOpen,
                    contentDescription = stringResource(R.string.cd_open_project),
                    enabled = true,
                    onClick = onOpenProject,
                    testTag = "top_open_project_button"
                )
                TopIconPillButton(
                    icon = Icons.Rounded.Save,
                    contentDescription = stringResource(R.string.cd_save_project),
                    enabled = true,
                    onClick = onSaveProject,
                    testTag = "top_save_project_button"
                )
                TopIconPillButton(
                    icon = Icons.Rounded.Keyboard,
                    contentDescription = stringResource(R.string.cd_shortcuts),
                    enabled = true,
                    onClick = onOpenShortcuts,
                    testTag = "top_shortcuts_button"
                )
            }

            // AR / EN Showcase presets
            val isArActive = state.project.id == "preset_arabic"
            val isEnActive = state.project.id == "preset_english"
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioObsidian)
                    .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                CompactPillButton(
                    label = stringResource(R.string.preset_arabic),
                    selected = isArActive,
                    onClick = onLoadArabic,
                    testTag = "preset_arabic_button"
                )
                CompactPillButton(
                    label = stringResource(R.string.preset_english),
                    selected = isEnActive,
                    onClick = onLoadEnglish,
                    testTag = "preset_english_button"
                )
            }

            // Aspect ratio switcher
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioObsidian)
                    .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp))
                    .padding(2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                AspectRatioPreset.entries.forEach { preset ->
                    CompactPillButton(
                        label = preset.label,
                        selected = state.project.aspectRatio == preset,
                        onClick = { onSetAspectRatio(preset) },
                        testTag = "ratio_${preset.label}"
                    )
                }
            }
        }

        // Pinned Export Studio CTA
        Box(
            modifier = Modifier
                .height(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (state.exportState is ExportState.Exporting) KineticAmber else KineticCyan
                )
                .clickable(onClick = onQuickExportClick)
                .padding(horizontal = 9.dp)
                .testTag("top_export_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.MovieCreation,
                contentDescription = stringResource(R.string.cd_export_quick),
                tint = StudioObsidian,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun TopIconPillButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (enabled) StudioSurfaceHigh else StudioObsidian)
            .alpha(if (enabled) 1f else 0.36f)
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) TextPrimary else TextMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun CompactPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .height(28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) StudioSurfaceHighest else StudioObsidian)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) KineticCyan else TextSecondary
        )
    }
}

@Composable
private fun ExpandedThreePaneStudio(
    state: StudioUiState,
    viewModel: StudioViewModel,
    isShiftHeld: Boolean,
    isCtrlOrMetaHeld: Boolean,
    onTextFieldFocusChanged: (Boolean) -> Unit,
    onPickAudio: () -> Unit,
    onUploadCustomFont: () -> Unit,
    onPickStageImage: () -> Unit,
    onShareFile: (ExportState.Completed) -> Unit
) {
    var leftSubTab by rememberSaveable { mutableIntStateOf(0) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .width(316.dp)
                .fillMaxHeight()
                .background(StudioSurface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurfaceHigh)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioSegmentTab(
                    label = "Script & Layout",
                    icon = Icons.Rounded.Subject,
                    selected = leftSubTab == 0,
                    onClick = { leftSubTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                StudioSegmentTab(
                    label = "FX & Presets",
                    icon = Icons.Rounded.Tune,
                    selected = leftSubTab == 1,
                    onClick = { leftSubTab = 1 },
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

            if (leftSubTab == 0) {
                ScriptAndBlocksPanel(
                    project = state.project,
                    fontManager = viewModel.fontManager,
                    selectedBlockId = state.selectedBlock?.id,
                    selectedBlockIds = state.selectedBlockIds,
                    isMultiSelectMode = state.isMultiSelectMode,
                    isShiftHeld = isShiftHeld,
                    isCtrlOrMetaHeld = isCtrlOrMetaHeld,
                    onTextFieldFocusChanged = onTextFieldFocusChanged,
                    onScriptChange = viewModel::updateScriptText,
                    onSplitWords = { viewModel.splitScript(byPhrases = false) },
                    onSplitPhrases = { viewModel.splitScript(byPhrases = true) },
                    onAddBlock = viewModel::addBlock,
                    onToggleMultiSelectMode = viewModel::toggleMultiSelectMode,
                    onSelectAllBlocks = viewModel::selectAllBlocks,
                    onClearMultiSelection = viewModel::clearMultiSelection,
                    onSelectBlock = { id, toggleMulti, rangeSelect ->
                        viewModel.selectBlock(
                            blockId = id,
                            jumpPlayhead = true,
                            toggleMulti = toggleMulti,
                            rangeSelect = rangeSelect
                        )
                    },
                    onEditBlockFx = { id ->
                        viewModel.selectBlock(id, jumpPlayhead = true)
                        leftSubTab = 1
                    },
                    onMoveBlock = viewModel::moveBlock,
                    onDuplicateBlock = viewModel::duplicateBlock,
                    onDeleteBlock = viewModel::deleteBlock,
                    onApplyAlign = viewModel::applyAlignOrDistribute,
                    onApplyBlueprint = viewModel::applyLayoutBlueprint,
                    onApplyStagger = viewModel::applyStagger,
                    onSnapSelectedToBeatMarkers = viewModel::snapSelectedLayersToBeatMarkers
                )
            } else {
                val selIdx = state.project.blocks.indexOfFirst { it.id == state.selectedBlock?.id }
                BlockInspectorPanel(
                    block = state.selectedBlock,
                    project = state.project,
                    fontManager = viewModel.fontManager,
                    currentTimeSec = state.currentTimeSec,
                    isFirstBlock = selIdx == 0,
                    selectedCount = state.selectedBlockIds.size,
                    keyframeClipboard = state.keyframeClipboard,
                    visibleTransformTracks = state.visibleTransformTracks,
                    selectedKeyframe = state.selectedKeyframe,
                    onTextFieldFocusChanged = onTextFieldFocusChanged,
                    onBeginEdit = viewModel::beginEditTransaction,
                    onCommitEdit = viewModel::commitEditTransaction,
                    onUpdateBlockText = viewModel::updateSelectedBlockText,
                    onUpdateBlock = { recordHistory, transform ->
                        viewModel.updateSelectedBlock(recordHistory, transform)
                    },
                    onSelectBuiltInFont = viewModel::selectBuiltInFont,
                    onSelectCustomFont = viewModel::selectCustomFont,
                    onUploadCustomFont = onUploadCustomFont,
                    onRemoveCustomFont = viewModel::removeCustomFont,
                    onApplyFontPairing = viewModel::applyFontPairing,
                    onApplyTextStylePreset = viewModel::applyTextStylePreset,
                    onUpdateBlockStyle = { rec, transform -> viewModel.updateSelectedBlockStyle(rec, transform) },
                    onAddGradAngleKf = viewModel::addGradientAngleKeyframeAtPlayhead,
                    onDeleteGradAngleKf = viewModel::deleteGradientAngleKeyframe,
                    onAddGradOffsetKf = viewModel::addGradientOffsetKeyframeAtPlayhead,
                    onDeleteGradOffsetKf = viewModel::deleteGradientOffsetKeyframe,
                    onAddBadgeWipeKf = viewModel::addBadgeWipeKeyframeAtPlayhead,
                    onDeleteBadgeWipeKf = viewModel::deleteBadgeWipeKeyframe,
                    onSnapStartTime = { t -> viewModel.snapTimeIfEnabled(t) },
                    onApplyMotionPreset = viewModel::applyMotionPreset,
                    onCopyKeyframes = viewModel::copySelectedKeyframes,
                    onCopyEasingCurve = viewModel::copyEasingCurveOnly,
                    onPasteAtPlayhead = viewModel::pasteClipboardAtPlayhead,
                    onDeleteTrackingKeyframe = viewModel::deleteTrackingKeyframe,
                    onToggleTransformTrack = viewModel::toggleTransformTrack,
                    onRevealAllKeyframedTracks = viewModel::revealAllKeyframedTracks,
                    onPrevKeyframe = viewModel::jumpToPreviousKeyframe,
                    onNextKeyframe = viewModel::jumpToNextKeyframe,
                    onSelectKeyframe = viewModel::selectKeyframe,
                    onSetScalarAtPlayhead = { track, value ->
                        viewModel.upsertScalarKeyframeAtPlayhead(track, value, recordHistory = false)
                    },
                    onAddScalarKeyframe = viewModel::addScalarKeyframeAtPlayhead,
                    onDeleteScalarKeyframe = viewModel::deleteScalarKeyframe,
                    onDeleteSelectedKeyframeOrLayer = viewModel::deleteSelectedKeyframeOrLayer,
                    onSetMatteMode = viewModel::setBlockMatteMode,
                    onApplyRevealPreset = viewModel::applyMaskRevealPreset,
                    onUpdateMaskAtPlayhead = { transform ->
                        viewModel.upsertMaskKeyframeAtPlayhead(recordHistory = false, transform = transform)
                    },
                    onAddMaskKeyframe = viewModel::addMaskKeyframeAtPlayhead,
                    onDeleteMaskKeyframe = viewModel::deleteMaskKeyframe,
                    onCreateShapeLayer = viewModel::createShapeMatteLayer,
                    onAssignShapeLayer = viewModel::assignTrackMatteShape,
                    onEnableCurvedPath = viewModel::enableCurvedMotionPathForSelected,
                    onAddPositionKeyframe = viewModel::addMotionPathKeyframeAtPlayhead,
                    onDeletePositionKeyframe = viewModel::deleteMotionPathKeyframe,
                    onClearMotionPath = viewModel::clearMotionPathForSelected,
                    onSnapBlockToMarker = viewModel::snapSelectedBlockStartToNearestMarker,
                    onJumpToTime = { t ->
                        viewModel.pause()
                        viewModel.seekTo(t, applySnap = false)
                    },
                    onDeleteMarker = viewModel::deleteMarker,
                    onUpdateDestructionFx = { rec, transform ->
                        viewModel.updateSelectedBlockDestructionFx(rec, transform)
                    },
                    onSetDestructionParam = viewModel::setDestructionParamValue,
                    onAddDestructionKeyframe = viewModel::addDestructionKeyframeAtPlayhead,
                    onDeleteDestructionKeyframe = viewModel::deleteDestructionKeyframe,
                    onApplyDestructionQuickKeyframes = viewModel::applyDestructionQuickKeyframes,
                    onUpdateProMotion = { rec, transform ->
                        viewModel.updateSelectedBlockProMotion(rec, transform)
                    },
                    onSetProMotionParam = viewModel::setProMotionParamValue,
                    onAddProMotionKeyframe = viewModel::addProMotionKeyframeAtPlayhead,
                    onDeleteProMotionKeyframe = viewModel::deleteProMotionKeyframe,
                    onApplyProMotionQuickKeyframes = viewModel::applyProMotionQuickKeyframes,
                    onSetBlendMode = viewModel::setSelectedBlockBlendMode,
                    onUpdateCinematicFx = { rec, transform ->
                        viewModel.updateSelectedBlockCinematicFx(rec, transform)
                    },
                    onSetCinematicParam = viewModel::setCinematicParamValue,
                    onAddCinematicKeyframe = viewModel::addCinematicKeyframeAtPlayhead,
                    onDeleteCinematicKeyframe = viewModel::deleteCinematicKeyframe,
                    onApplyCinematicQuickKeyframes = viewModel::applyCinematicQuickKeyframes
                )
            }
        }

        VerticalDivider(color = StudioBorder, thickness = 0.5.dp)

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            StudioCanvasPreview(
                project = state.project,
                selectedBlockId = state.selectedBlock?.id,
                selectedBlockIds = state.selectedBlockIds,
                isMultiSelectMode = state.isMultiSelectMode,
                isShiftHeld = isShiftHeld,
                isCtrlOrMetaHeld = isCtrlOrMetaHeld,
                renderer = viewModel.renderer,
                currentTimeSec = state.currentTimeSec,
                isPlaying = state.isPlaying,
                onAdvancePlayback = viewModel::advancePlayback,
                onTogglePlay = viewModel::togglePlay,
                onPauseForDrag = viewModel::pause,
                onToggleSafeGuides = {
                    viewModel.updateCamera(recordHistory = false) { it.copy(showSafeGuides = !it.showSafeGuides) }
                },
                onBeginDragTransaction = viewModel::beginEditTransaction,
                onEndDragTransaction = viewModel::commitEditTransaction,
                onDragMotionHandle = viewModel::updateMotionPathHandle,
                onDragImpactPoint = viewModel::updateImpactPointLive,
                onSelectBlockOnCanvas = { id, toggleMulti, rangeSelect ->
                    viewModel.selectBlock(
                        blockId = id,
                        jumpPlayhead = false,
                        toggleMulti = toggleMulti,
                        rangeSelect = rangeSelect
                    )
                },
                modifier = Modifier.weight(1f)
            )
            TimelineScrubber(
                project = state.project,
                selectedBlockId = state.selectedBlock?.id,
                selectedBlockIds = state.selectedBlockIds,
                currentTimeSec = state.currentTimeSec,
                isPlaying = state.isPlaying,
                isLooping = state.isLooping,
                isLoadingAudio = state.isLoadingAudio,
                onTogglePlay = viewModel::togglePlay,
                onRestart = viewModel::restart,
                onToggleLoop = viewModel::toggleLoop,
                onToggleSnap = viewModel::toggleSnapToMarkers,
                onAddMarker = { viewModel.addMarkerAtPlayhead() },
                onPickAudio = onPickAudio,
                onToggleAudioMute = viewModel::toggleAudioMute,
                onRemoveAudio = viewModel::removeAudioTrack,
                onSeek = { t ->
                    viewModel.pause()
                    viewModel.seekTo(t, applySnap = true)
                },
                onSelectBlock = { id -> viewModel.selectBlock(id, jumpPlayhead = false) }
            )
        }

        VerticalDivider(color = StudioBorder, thickness = 0.5.dp)

        CombinedRightStudioPanel(
            project = state.project,
            selectedBlockText = state.selectedBlock?.text,
            stageRenderer = viewModel.stageRenderer,
            currentTimeSec = state.currentTimeSec,
            exportState = state.exportState,
            onOpenExportModal = viewModel::openExportModal,
            onBeginEdit = viewModel::beginEditTransaction,
            onCommitEdit = viewModel::commitEditTransaction,
            onUpdateCamera = { rec, transform -> viewModel.updateCamera(rec, transform) },
            onSetBackgroundMode = viewModel::setBackgroundMode,
            onSetCustomBgColor = viewModel::setCustomBgColor,
            onUpdateStageBackground = { rec, transform -> viewModel.updateStageBackground(rec, transform) },
            onRandomizeSeed = viewModel::randomizeStageSeed,
            onUpsertSpotlightAtPlayhead = { transform ->
                viewModel.upsertSpotlightKeyframeAtPlayhead(recordHistory = false, transform = transform)
            },
            onAddSpotlightKeyframe = viewModel::addSpotlightKeyframeAtPlayhead,
            onDeleteSpotlightKeyframe = viewModel::deleteSpotlightKeyframe,
            onPickStageImage = onPickStageImage,
            onClearStageImage = viewModel::clearStageBackgroundImage,
            onAddCameraKeyframe = viewModel::addCameraKeyframeAtPlayhead,
            onDeleteCameraKeyframe = viewModel::deleteCameraKeyframe,
            onClearCameraKeyframes = viewModel::clearCameraKeyframes,
            onUpdateCameraShake = { rec, transform -> viewModel.updateCameraShake(rec, transform) },
            onSetCameraShakeParam = viewModel::setCameraShakeParam,
            onAddCameraShakeKeyframe = viewModel::addCameraShakeKeyframeAtPlayhead,
            onDeleteCameraShakeKeyframe = viewModel::deleteCameraShakeKeyframe,
            onApplyCameraShakePreset = viewModel::applyCameraShakeQuickPreset,
            onJumpToTime = { t ->
                viewModel.pause()
                viewModel.seekTo(t, applySnap = false)
            },
            onApplyPaletteLayer = viewModel::applyPaletteToSelectedLayer,
            onRestyleWholeComp = viewModel::applyPaletteToWholeComposition,
            onUpdateExportSettings = viewModel::updateExportSettings,
            onStartExport = viewModel::startExport,
            onExportAeScript = viewModel::exportAfterEffectsScript,
            onCancelExport = viewModel::cancelExport,
            onShareFile = onShareFile,
            onDismissResult = viewModel::dismissExportResult,
            modifier = Modifier
                .width(304.dp)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun CompactMobileStudio(
    state: StudioUiState,
    viewModel: StudioViewModel,
    isShiftHeld: Boolean,
    isCtrlOrMetaHeld: Boolean,
    onTextFieldFocusChanged: (Boolean) -> Unit,
    onPickAudio: () -> Unit,
    onUploadCustomFont: () -> Unit,
    onPickStageImage: () -> Unit,
    onShareFile: (ExportState.Completed) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        StudioCanvasPreview(
            project = state.project,
            selectedBlockId = state.selectedBlock?.id,
            selectedBlockIds = state.selectedBlockIds,
            isMultiSelectMode = state.isMultiSelectMode,
            isShiftHeld = isShiftHeld,
            isCtrlOrMetaHeld = isCtrlOrMetaHeld,
            renderer = viewModel.renderer,
            currentTimeSec = state.currentTimeSec,
            isPlaying = state.isPlaying,
            onAdvancePlayback = viewModel::advancePlayback,
            onTogglePlay = viewModel::togglePlay,
            onPauseForDrag = viewModel::pause,
            onToggleSafeGuides = {
                viewModel.updateCamera(recordHistory = false) { it.copy(showSafeGuides = !it.showSafeGuides) }
            },
            onBeginDragTransaction = viewModel::beginEditTransaction,
            onEndDragTransaction = viewModel::commitEditTransaction,
            onDragMotionHandle = viewModel::updateMotionPathHandle,
            onDragImpactPoint = viewModel::updateImpactPointLive,
            onSelectBlockOnCanvas = { id, toggleMulti, rangeSelect ->
                viewModel.selectBlock(
                    blockId = id,
                    jumpPlayhead = false,
                    toggleMulti = toggleMulti,
                    rangeSelect = rangeSelect
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.38f)
        )

        TimelineScrubber(
            project = state.project,
            selectedBlockId = state.selectedBlock?.id,
            selectedBlockIds = state.selectedBlockIds,
            currentTimeSec = state.currentTimeSec,
            isPlaying = state.isPlaying,
            isLooping = state.isLooping,
            isLoadingAudio = state.isLoadingAudio,
            onTogglePlay = viewModel::togglePlay,
            onRestart = viewModel::restart,
            onToggleLoop = viewModel::toggleLoop,
            onToggleSnap = viewModel::toggleSnapToMarkers,
            onAddMarker = { viewModel.addMarkerAtPlayhead() },
            onPickAudio = onPickAudio,
            onToggleAudioMute = viewModel::toggleAudioMute,
            onRemoveAudio = viewModel::removeAudioTrack,
            onSeek = { t ->
                viewModel.pause()
                viewModel.seekTo(t, applySnap = true)
            },
            onSelectBlock = { id -> viewModel.selectBlock(id, jumpPlayhead = false) }
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.62f)
        ) {
            when (state.activeTab) {
                StudioInspectorTab.SCRIPT_BLOCKS -> {
                    ScriptAndBlocksPanel(
                        project = state.project,
                        fontManager = viewModel.fontManager,
                        selectedBlockId = state.selectedBlock?.id,
                        selectedBlockIds = state.selectedBlockIds,
                        isMultiSelectMode = state.isMultiSelectMode,
                        isShiftHeld = isShiftHeld,
                        isCtrlOrMetaHeld = isCtrlOrMetaHeld,
                        onTextFieldFocusChanged = onTextFieldFocusChanged,
                        onScriptChange = viewModel::updateScriptText,
                        onSplitWords = { viewModel.splitScript(byPhrases = false) },
                        onSplitPhrases = { viewModel.splitScript(byPhrases = true) },
                        onAddBlock = viewModel::addBlock,
                        onToggleMultiSelectMode = viewModel::toggleMultiSelectMode,
                        onSelectAllBlocks = viewModel::selectAllBlocks,
                        onClearMultiSelection = viewModel::clearMultiSelection,
                        onSelectBlock = { id, toggleMulti, rangeSelect ->
                            viewModel.selectBlock(
                                blockId = id,
                                jumpPlayhead = true,
                                toggleMulti = toggleMulti,
                                rangeSelect = rangeSelect
                            )
                        },
                        onEditBlockFx = { id ->
                            viewModel.selectBlock(id, jumpPlayhead = true)
                            viewModel.selectTab(StudioInspectorTab.BLOCK_FX)
                        },
                        onMoveBlock = viewModel::moveBlock,
                        onDuplicateBlock = viewModel::duplicateBlock,
                        onDeleteBlock = viewModel::deleteBlock,
                        onApplyAlign = viewModel::applyAlignOrDistribute,
                        onApplyBlueprint = viewModel::applyLayoutBlueprint,
                        onApplyStagger = viewModel::applyStagger,
                        onSnapSelectedToBeatMarkers = viewModel::snapSelectedLayersToBeatMarkers
                    )
                }

                StudioInspectorTab.BLOCK_FX -> {
                    val selIdx = state.project.blocks.indexOfFirst { it.id == state.selectedBlock?.id }
                    BlockInspectorPanel(
                        block = state.selectedBlock,
                        project = state.project,
                        fontManager = viewModel.fontManager,
                        currentTimeSec = state.currentTimeSec,
                        isFirstBlock = selIdx == 0,
                        selectedCount = state.selectedBlockIds.size,
                        keyframeClipboard = state.keyframeClipboard,
                        visibleTransformTracks = state.visibleTransformTracks,
                        selectedKeyframe = state.selectedKeyframe,
                        onTextFieldFocusChanged = onTextFieldFocusChanged,
                        onBeginEdit = viewModel::beginEditTransaction,
                        onCommitEdit = viewModel::commitEditTransaction,
                        onUpdateBlockText = viewModel::updateSelectedBlockText,
                        onUpdateBlock = { recordHistory, transform ->
                            viewModel.updateSelectedBlock(recordHistory, transform)
                        },
                        onSelectBuiltInFont = viewModel::selectBuiltInFont,
                        onSelectCustomFont = viewModel::selectCustomFont,
                        onUploadCustomFont = onUploadCustomFont,
                        onRemoveCustomFont = viewModel::removeCustomFont,
                        onApplyFontPairing = viewModel::applyFontPairing,
                        onApplyTextStylePreset = viewModel::applyTextStylePreset,
                        onUpdateBlockStyle = { rec, transform -> viewModel.updateSelectedBlockStyle(rec, transform) },
                        onAddGradAngleKf = viewModel::addGradientAngleKeyframeAtPlayhead,
                        onDeleteGradAngleKf = viewModel::deleteGradientAngleKeyframe,
                        onAddGradOffsetKf = viewModel::addGradientOffsetKeyframeAtPlayhead,
                        onDeleteGradOffsetKf = viewModel::deleteGradientOffsetKeyframe,
                        onAddBadgeWipeKf = viewModel::addBadgeWipeKeyframeAtPlayhead,
                        onDeleteBadgeWipeKf = viewModel::deleteBadgeWipeKeyframe,
                        onSnapStartTime = { t -> viewModel.snapTimeIfEnabled(t) },
                        onApplyMotionPreset = viewModel::applyMotionPreset,
                        onCopyKeyframes = viewModel::copySelectedKeyframes,
                        onCopyEasingCurve = viewModel::copyEasingCurveOnly,
                        onPasteAtPlayhead = viewModel::pasteClipboardAtPlayhead,
                        onDeleteTrackingKeyframe = viewModel::deleteTrackingKeyframe,
                        onToggleTransformTrack = viewModel::toggleTransformTrack,
                        onRevealAllKeyframedTracks = viewModel::revealAllKeyframedTracks,
                        onPrevKeyframe = viewModel::jumpToPreviousKeyframe,
                        onNextKeyframe = viewModel::jumpToNextKeyframe,
                        onSelectKeyframe = viewModel::selectKeyframe,
                        onSetScalarAtPlayhead = { track, value ->
                            viewModel.upsertScalarKeyframeAtPlayhead(track, value, recordHistory = false)
                        },
                        onAddScalarKeyframe = viewModel::addScalarKeyframeAtPlayhead,
                        onDeleteScalarKeyframe = viewModel::deleteScalarKeyframe,
                        onDeleteSelectedKeyframeOrLayer = viewModel::deleteSelectedKeyframeOrLayer,
                        onSetMatteMode = viewModel::setBlockMatteMode,
                        onApplyRevealPreset = viewModel::applyMaskRevealPreset,
                        onUpdateMaskAtPlayhead = { transform ->
                            viewModel.upsertMaskKeyframeAtPlayhead(recordHistory = false, transform = transform)
                        },
                        onAddMaskKeyframe = viewModel::addMaskKeyframeAtPlayhead,
                        onDeleteMaskKeyframe = viewModel::deleteMaskKeyframe,
                        onCreateShapeLayer = viewModel::createShapeMatteLayer,
                        onAssignShapeLayer = viewModel::assignTrackMatteShape,
                        onEnableCurvedPath = viewModel::enableCurvedMotionPathForSelected,
                        onAddPositionKeyframe = viewModel::addMotionPathKeyframeAtPlayhead,
                        onDeletePositionKeyframe = viewModel::deleteMotionPathKeyframe,
                        onClearMotionPath = viewModel::clearMotionPathForSelected,
                        onSnapBlockToMarker = viewModel::snapSelectedBlockStartToNearestMarker,
                        onJumpToTime = { t ->
                            viewModel.pause()
                            viewModel.seekTo(t, applySnap = false)
                        },
                        onDeleteMarker = viewModel::deleteMarker,
                        onUpdateDestructionFx = { rec, transform ->
                            viewModel.updateSelectedBlockDestructionFx(rec, transform)
                        },
                        onSetDestructionParam = viewModel::setDestructionParamValue,
                        onAddDestructionKeyframe = viewModel::addDestructionKeyframeAtPlayhead,
                        onDeleteDestructionKeyframe = viewModel::deleteDestructionKeyframe,
                        onApplyDestructionQuickKeyframes = viewModel::applyDestructionQuickKeyframes,
                        onUpdateProMotion = { rec, transform ->
                            viewModel.updateSelectedBlockProMotion(rec, transform)
                        },
                        onSetProMotionParam = viewModel::setProMotionParamValue,
                        onAddProMotionKeyframe = viewModel::addProMotionKeyframeAtPlayhead,
                        onDeleteProMotionKeyframe = viewModel::deleteProMotionKeyframe,
                        onApplyProMotionQuickKeyframes = viewModel::applyProMotionQuickKeyframes,
                        onSetBlendMode = viewModel::setSelectedBlockBlendMode,
                        onUpdateCinematicFx = { rec, transform ->
                            viewModel.updateSelectedBlockCinematicFx(rec, transform)
                        },
                        onSetCinematicParam = viewModel::setCinematicParamValue,
                        onAddCinematicKeyframe = viewModel::addCinematicKeyframeAtPlayhead,
                        onDeleteCinematicKeyframe = viewModel::deleteCinematicKeyframe,
                        onApplyCinematicQuickKeyframes = viewModel::applyCinematicQuickKeyframes
                    )
                }

                StudioInspectorTab.CAMERA_BG -> {
                    CameraAndBgPanel(
                        project = state.project,
                        stageRenderer = viewModel.stageRenderer,
                        currentTimeSec = state.currentTimeSec,
                        onBeginEdit = viewModel::beginEditTransaction,
                        onCommitEdit = viewModel::commitEditTransaction,
                        onUpdateCamera = { rec, transform -> viewModel.updateCamera(rec, transform) },
                        onSetBackgroundMode = viewModel::setBackgroundMode,
                        onSetCustomBgColor = viewModel::setCustomBgColor,
                        onUpdateStageBackground = { rec, transform -> viewModel.updateStageBackground(rec, transform) },
                        onRandomizeSeed = viewModel::randomizeStageSeed,
                        onUpsertSpotlightAtPlayhead = { transform ->
                            viewModel.upsertSpotlightKeyframeAtPlayhead(recordHistory = false, transform = transform)
                        },
                        onAddSpotlightKeyframe = viewModel::addSpotlightKeyframeAtPlayhead,
                        onDeleteSpotlightKeyframe = viewModel::deleteSpotlightKeyframe,
                        onPickStageImage = onPickStageImage,
                        onClearStageImage = viewModel::clearStageBackgroundImage,
                        onAddCameraKeyframe = viewModel::addCameraKeyframeAtPlayhead,
                        onDeleteCameraKeyframe = viewModel::deleteCameraKeyframe,
                        onClearCameraKeyframes = viewModel::clearCameraKeyframes,
                        onUpdateCameraShake = { rec, transform -> viewModel.updateCameraShake(rec, transform) },
                        onSetCameraShakeParam = viewModel::setCameraShakeParam,
                        onAddCameraShakeKeyframe = viewModel::addCameraShakeKeyframeAtPlayhead,
                        onDeleteCameraShakeKeyframe = viewModel::deleteCameraShakeKeyframe,
                        onApplyCameraShakePreset = viewModel::applyCameraShakeQuickPreset,
                        onJumpToTime = { t ->
                            viewModel.pause()
                            viewModel.seekTo(t, applySnap = false)
                        }
                    )
                }

                StudioInspectorTab.THEMES -> {
                    ColorPalettesPanel(
                        project = state.project,
                        selectedBlockText = state.selectedBlock?.text,
                        onApplyToSelectedLayer = viewModel::applyPaletteToSelectedLayer,
                        onRestyleWholeComposition = viewModel::applyPaletteToWholeComposition
                    )
                }

                StudioInspectorTab.EXPORT -> {
                    ExportOnlyPanel(
                        project = state.project,
                        exportState = state.exportState,
                        onOpenExportModal = viewModel::openExportModal,
                        onUpdateExportSettings = viewModel::updateExportSettings,
                        onStartExport = viewModel::startExport,
                        onExportAeScript = viewModel::exportAfterEffectsScript,
                        onCancelExport = viewModel::cancelExport,
                        onShareFile = onShareFile,
                        onDismissResult = viewModel::dismissExportResult
                    )
                }
            }
        }

        HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioSurface)
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            StudioSegmentTab(
                label = stringResource(R.string.tab_script_blocks),
                icon = Icons.Rounded.Subject,
                selected = state.activeTab == StudioInspectorTab.SCRIPT_BLOCKS,
                onClick = { viewModel.selectTab(StudioInspectorTab.SCRIPT_BLOCKS) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_script_blocks")
            )
            StudioSegmentTab(
                label = stringResource(R.string.tab_block_fx),
                icon = Icons.Rounded.Tune,
                selected = state.activeTab == StudioInspectorTab.BLOCK_FX,
                onClick = { viewModel.selectTab(StudioInspectorTab.BLOCK_FX) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_block_fx")
            )
            StudioSegmentTab(
                label = stringResource(R.string.tab_camera_bg),
                icon = Icons.Rounded.Videocam,
                selected = state.activeTab == StudioInspectorTab.CAMERA_BG,
                onClick = { viewModel.selectTab(StudioInspectorTab.CAMERA_BG) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_camera_bg")
            )
            StudioSegmentTab(
                label = stringResource(R.string.tab_themes),
                icon = Icons.Rounded.Palette,
                selected = state.activeTab == StudioInspectorTab.THEMES,
                onClick = { viewModel.selectTab(StudioInspectorTab.THEMES) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_themes")
            )
            StudioSegmentTab(
                label = stringResource(R.string.tab_export),
                icon = Icons.Rounded.MovieCreation,
                selected = state.activeTab == StudioInspectorTab.EXPORT,
                onClick = { viewModel.selectTab(StudioInspectorTab.EXPORT) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_export")
            )
        }
    }
}

@Composable
private fun StudioSegmentTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) KineticCyan.copy(alpha = 0.16f) else StudioSurfaceHigh)
            .border(
                width = if (selected) 1.dp else 0.5.dp,
                color = if (selected) KineticCyan.copy(alpha = 0.7f) else StudioBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) KineticCyan else TextMuted,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) KineticCyan else TextSecondary,
            maxLines = 1
        )
    }
}
