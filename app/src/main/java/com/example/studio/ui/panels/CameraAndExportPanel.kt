package com.example.studio.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.studio.data.StudioColorPalette
import com.example.studio.engine.StageBackgroundRenderer
import com.example.studio.model.BackgroundMode
import com.example.studio.model.CameraSettings
import com.example.studio.model.CinematicParam
import com.example.studio.model.DeterministicShakeConfig
import com.example.studio.model.ExportFormat
import com.example.studio.model.ExportRangeMode
import com.example.studio.model.ExportResolution
import com.example.studio.model.ExportSettings
import com.example.studio.model.ExportState
import com.example.studio.model.KineticProject
import com.example.studio.model.MotionBlurSamples
import com.example.studio.model.SpotlightKeyframe
import com.example.studio.model.StageBackgroundConfig
import com.example.ui.theme.BackgroundSwatches
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.KineticViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CameraAndBackgroundSection(
    project: KineticProject,
    stageRenderer: StageBackgroundRenderer,
    currentTimeSec: Float,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onUpdateCamera: (Boolean, (CameraSettings) -> CameraSettings) -> Unit,
    onSetBackgroundMode: (BackgroundMode) -> Unit,
    onSetCustomBgColor: (Int) -> Unit,
    onUpdateStageBackground: (Boolean, (StageBackgroundConfig) -> StageBackgroundConfig) -> Unit,
    onRandomizeSeed: () -> Unit,
    onUpsertSpotlightAtPlayhead: ((SpotlightKeyframe) -> SpotlightKeyframe) -> Unit,
    onAddSpotlightKeyframe: () -> Unit,
    onDeleteSpotlightKeyframe: (String) -> Unit,
    onPickStageImage: () -> Unit,
    onClearStageImage: () -> Unit,
    onAddCameraKeyframe: () -> Unit,
    onDeleteCameraKeyframe: (String) -> Unit,
    onClearCameraKeyframes: () -> Unit,
    onUpdateCameraShake: (Boolean, (DeterministicShakeConfig) -> DeterministicShakeConfig) -> Unit,
    onSetCameraShakeParam: (CinematicParam, Float) -> Unit,
    onAddCameraShakeKeyframe: (CinematicParam) -> Unit,
    onDeleteCameraShakeKeyframe: (CinematicParam, String) -> Unit,
    onApplyCameraShakePreset: (String) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    StageBackgroundStudioSection(
        project = project,
        stageRenderer = stageRenderer,
        currentTimeSec = currentTimeSec,
        onBeginEdit = onBeginEdit,
        onCommitEdit = onCommitEdit,
        onSetBackgroundMode = onSetBackgroundMode,
        onSetCustomBgColor = onSetCustomBgColor,
        onUpdateStageBackground = onUpdateStageBackground,
        onRandomizeSeed = onRandomizeSeed,
        onUpsertSpotlightAtPlayhead = onUpsertSpotlightAtPlayhead,
        onAddSpotlightKeyframe = onAddSpotlightKeyframe,
        onDeleteSpotlightKeyframe = onDeleteSpotlightKeyframe,
        onPickStageImage = onPickStageImage,
        onClearStageImage = onClearStageImage,
        onJumpToTime = onJumpToTime
    )

    InspectorSectionCard(title = "VIRTUAL 2D CAMERA") {
        StudioSliderRow(
            label = "Glide Smoothness",
            valueText = "${(project.camera.smoothness * 100).roundToInt()}%",
            value = project.camera.smoothness,
            valueRange = 0.15f..1.0f,
            onValueChange = { v ->
                onBeginEdit()
                onUpdateCamera(false) { it.copy(smoothness = v) }
            },
            onValueChangeFinished = onCommitEdit
        )

        StudioSliderRow(
            label = "Zoom Intensity",
            valueText = String.format(Locale.US, "%.2fx", project.camera.zoomIntensity),
            value = project.camera.zoomIntensity,
            valueRange = 0.65f..1.75f,
            onValueChange = { v ->
                onBeginEdit()
                onUpdateCamera(false) { it.copy(zoomIntensity = v) }
            },
            onValueChangeFinished = onCommitEdit
        )

        StudioSliderRow(
            label = "Impact Shake",
            valueText = "${(project.camera.impactShake * 100).roundToInt()}%",
            value = project.camera.impactShake,
            valueRange = 0f..1.0f,
            onValueChange = { v ->
                onBeginEdit()
                onUpdateCamera(false) { it.copy(impactShake = v) }
            },
            onValueChangeFinished = onCommitEdit
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Auto-Rotate on 90° Link",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Swings camera upright for sideways blocks",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            Switch(
                checked = project.camera.autoRotateOn90Link,
                onCheckedChange = { v -> onUpdateCamera(true) { it.copy(autoRotateOn90Link = v) } },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = StudioObsidian,
                    checkedTrackColor = KineticCyan
                )
            )
        }

        // Master Camera Keyframes Strip (from Camera Motion Presets or manual keys)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Camera Keyframes (${project.camera.keyframes.size})",
                style = MaterialTheme.typography.labelSmall,
                color = KineticViolet
            )
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                OutlinedButton(
                    onClick = onAddCameraKeyframe,
                    modifier = Modifier
                        .height(32.dp)
                        .testTag("add_camera_keyframe_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Icon(Icons.Rounded.Diamond, contentDescription = null, tint = KineticViolet, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = String.format(Locale.US, "Key @ %.2fs", currentTimeSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticViolet
                    )
                }
                if (project.camera.keyframes.isNotEmpty()) {
                    OutlinedButton(
                        onClick = onClearCameraKeyframes,
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("clear_camera_keyframes_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Text("Clear", style = MaterialTheme.typography.labelSmall, color = KineticCoral)
                    }
                }
            }
        }

        if (project.camera.keyframes.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                project.camera.keyframes.sortedBy { it.timeSec }.forEach { ckf ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(StudioObsidian)
                            .border(0.7.dp, KineticViolet.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                            .clickable { onJumpToTime(ckf.timeSec) }
                            .padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.2fs · %.2fx · %d°",
                                ckf.timeSec,
                                ckf.zoomMultiplier,
                                ckf.rotationDeg.roundToInt()
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onDeleteCameraKeyframe(ckf.id) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove camera keyframe",
                                tint = KineticCoral,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Deterministic Master Camera Shake (Impact Hit / Handheld Float)
        DeterministicCameraShakeCard(
            shake = project.camera.shake,
            currentTimeSec = currentTimeSec,
            onBeginEdit = onBeginEdit,
            onCommitEdit = onCommitEdit,
            onUpdateCameraShake = onUpdateCameraShake,
            onSetCameraShakeParam = onSetCameraShakeParam,
            onAddCameraShakeKeyframe = onAddCameraShakeKeyframe,
            onDeleteCameraShakeKeyframe = onDeleteCameraShakeKeyframe,
            onApplyCameraShakePreset = onApplyCameraShakePreset,
            onJumpToTime = onJumpToTime
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportStudioSection(
    project: KineticProject,
    exportState: ExportState,
    onOpenExportModal: () -> Unit,
    onUpdateExportSettings: ((ExportSettings) -> ExportSettings) -> Unit,
    onStartExport: () -> Unit,
    onExportAeScript: () -> Unit,
    onCancelExport: () -> Unit,
    onShareFile: (ExportState.Completed) -> Unit,
    onDismissResult: () -> Unit
) {
    val (targetW, targetH) = project.aspectRatio.dimensionsFor(project.exportSettings.resolution)
    val (rangeStart, rangeEnd) = project.resolvedExportRange()
    val rangeDuration = (rangeEnd - rangeStart).coerceAtLeast(0.25f)
    val rangeTag = if (project.exportSettings.rangeMode == ExportRangeMode.WORK_AREA) {
        "Work Area ${String.format(Locale.US, "%.1f–%.1fs", rangeStart, rangeEnd)}"
    } else {
        "Full ${String.format(Locale.US, "%.2fs", rangeDuration)}"
    }

    InspectorSectionCard(title = "PREMIERE PRO & AFTER EFFECTS EXPORT") {
        // Resolution, FPS & Shutter Summary
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(StudioObsidian)
                .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${targetW} × ${targetH} px",
                    style = MaterialTheme.typography.labelMedium,
                    color = KineticCyan
                )
                Text(
                    text = "${project.aspectRatio.label} · $rangeTag · ${project.exportSettings.motionBlur.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Text(
                text = "${project.exportSettings.fps} FPS",
                style = MaterialTheme.typography.labelMedium,
                color = KineticAmber
            )
        }

        // Launch full Export Studio Modal (PNG Seq 4K + Work Area / Audited AE .jsx / Fast Preview + Audio)
        Button(
            onClick = onOpenExportModal,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("open_export_studio_modal_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = KineticAmber,
                contentColor = StudioObsidian
            ),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.action_open_export_modal),
                style = MaterialTheme.typography.labelLarge
            )
        }

        Text(
            text = "Resolution",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ExportResolution.entries.forEach { res ->
                FilterChip(
                    selected = project.exportSettings.resolution == res,
                    onClick = { onUpdateExportSettings { it.copy(resolution = res) } },
                    label = { Text(res.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(
                        if (res == ExportResolution.UHD_4K) KineticAmber else KineticCyan
                    ),
                    modifier = Modifier.testTag("res_${res.name.lowercase()}")
                )
            }
        }

        Text(
            text = "Frame Rate",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60, 30).forEach { fps ->
                FilterChip(
                    selected = project.exportSettings.fps == fps,
                    onClick = { onUpdateExportSettings { it.copy(fps = fps) } },
                    label = { Text("$fps FPS", style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticCyan)
                )
            }
        }

        // Genuine Multi-Sample Motion Blur (180° Cinema Shutter)
        Text(
            text = "Multi-Sample Motion Blur (180° Shutter)",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MotionBlurSamples.entries.forEach { mb ->
                FilterChip(
                    selected = project.exportSettings.motionBlur == mb,
                    onClick = { onUpdateExportSettings { it.copy(motionBlur = mb) } },
                    label = { Text(mb.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticViolet),
                    modifier = Modifier.testTag("motion_blur_${mb.name.lowercase()}")
                )
            }
        }

        Text(
            text = "Offline Render Output",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ExportFormat.entries.forEach { fmt ->
                FilterChip(
                    selected = project.exportSettings.format == fmt,
                    onClick = { onUpdateExportSettings { it.copy(format = fmt) } },
                    label = { Text(fmt.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(
                        if (fmt == ExportFormat.PNG_ALPHA_ZIP) KineticAmber else KineticCyan
                    ),
                    modifier = Modifier.testTag("format_${fmt.name.lowercase()}")
                )
            }
        }
        Text(
            text = project.exportSettings.format.subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )

        // Export Action / Progress / Result area
        when (exportState) {
            is ExportState.Idle -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onStartExport,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("start_export_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KineticCyan,
                            contentColor = StudioObsidian
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MovieCreation,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (project.exportSettings.format == ExportFormat.PNG_ALPHA_ZIP) {
                                stringResource(R.string.action_export_png_seq)
                            } else {
                                stringResource(R.string.action_export_video)
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    // Native Adobe After Effects ExtendScript (.jsx) Exporter CTA
                    OutlinedButton(
                        onClick = onExportAeScript,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_ae_jsx_button"),
                        border = androidx.compose.foundation.BorderStroke(1.2.dp, KineticViolet),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = KineticViolet.copy(alpha = 0.12f),
                            contentColor = KineticViolet
                        ),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_export_ae_jsx),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Text(
                        text = "Generates UTF-8 BOM .jsx with Comp, Camera_Controller Null, linked Text Layers, dimension-safe KeyframeEase, and Linear Wipe / Shatter FX.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                }
            }

            is ExportState.Exporting -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(StudioObsidian)
                        .border(0.5.dp, KineticCyan.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = exportState.statusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "${(exportState.progress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = KineticCyan
                        )
                    }
                    LinearProgressIndicator(
                        progress = { exportState.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = KineticCyan,
                        trackColor = StudioBorder
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Frame ${exportState.currentFrame} / ${exportState.totalFrames}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            Text(
                                text = formatEta(exportState.etaSeconds),
                                style = MaterialTheme.typography.labelSmall,
                                color = KineticAmber
                            )
                        }
                        OutlinedButton(
                            onClick = onCancelExport,
                            modifier = Modifier.height(36.dp),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.action_cancel_export),
                                style = MaterialTheme.typography.labelSmall,
                                color = KineticCoral
                            )
                        }
                    }
                }
            }

            is ExportState.Completed -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(KineticMint.copy(alpha = 0.12f))
                        .border(1.dp, KineticMint.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = KineticMint,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${exportState.badge} · ${exportState.displayLocation}",
                                style = MaterialTheme.typography.labelLarge,
                                color = KineticMint
                            )
                            Text(
                                text = "${exportState.fileName} (${formatFileSize(exportState.fileSizeKb)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onShareFile(exportState) },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .testTag("share_export_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = KineticMint,
                                contentColor = StudioObsidian
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_share_export),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        OutlinedButton(
                            onClick = onDismissResult,
                            modifier = Modifier.height(42.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss export notice",
                                tint = TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            is ExportState.Failed -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(KineticCoral.copy(alpha = 0.14f))
                        .border(1.dp, KineticCoral.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = KineticCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = exportState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                    OutlinedButton(
                        onClick = onDismissResult,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Back to Export Settings", color = KineticCyan)
                    }
                }
            }
        }
    }
}

@Composable
fun CameraAndBgPanel(
    project: KineticProject,
    stageRenderer: StageBackgroundRenderer,
    currentTimeSec: Float,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onUpdateCamera: (Boolean, (CameraSettings) -> CameraSettings) -> Unit,
    onSetBackgroundMode: (BackgroundMode) -> Unit,
    onSetCustomBgColor: (Int) -> Unit,
    onUpdateStageBackground: (Boolean, (StageBackgroundConfig) -> StageBackgroundConfig) -> Unit,
    onRandomizeSeed: () -> Unit,
    onUpsertSpotlightAtPlayhead: ((SpotlightKeyframe) -> SpotlightKeyframe) -> Unit,
    onAddSpotlightKeyframe: () -> Unit,
    onDeleteSpotlightKeyframe: (String) -> Unit,
    onPickStageImage: () -> Unit,
    onClearStageImage: () -> Unit,
    onAddCameraKeyframe: () -> Unit,
    onDeleteCameraKeyframe: (String) -> Unit,
    onClearCameraKeyframes: () -> Unit,
    onUpdateCameraShake: (Boolean, (DeterministicShakeConfig) -> DeterministicShakeConfig) -> Unit,
    onSetCameraShakeParam: (CinematicParam, Float) -> Unit,
    onAddCameraShakeKeyframe: (CinematicParam) -> Unit,
    onDeleteCameraShakeKeyframe: (CinematicParam, String) -> Unit,
    onApplyCameraShakePreset: (String) -> Unit,
    onJumpToTime: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioSurface)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CameraAndBackgroundSection(
            project = project,
            stageRenderer = stageRenderer,
            currentTimeSec = currentTimeSec,
            onBeginEdit = onBeginEdit,
            onCommitEdit = onCommitEdit,
            onUpdateCamera = onUpdateCamera,
            onSetBackgroundMode = onSetBackgroundMode,
            onSetCustomBgColor = onSetCustomBgColor,
            onUpdateStageBackground = onUpdateStageBackground,
            onRandomizeSeed = onRandomizeSeed,
            onUpsertSpotlightAtPlayhead = onUpsertSpotlightAtPlayhead,
            onAddSpotlightKeyframe = onAddSpotlightKeyframe,
            onDeleteSpotlightKeyframe = onDeleteSpotlightKeyframe,
            onPickStageImage = onPickStageImage,
            onClearStageImage = onClearStageImage,
            onAddCameraKeyframe = onAddCameraKeyframe,
            onDeleteCameraKeyframe = onDeleteCameraKeyframe,
            onClearCameraKeyframes = onClearCameraKeyframes,
            onUpdateCameraShake = onUpdateCameraShake,
            onSetCameraShakeParam = onSetCameraShakeParam,
            onAddCameraShakeKeyframe = onAddCameraShakeKeyframe,
            onDeleteCameraShakeKeyframe = onDeleteCameraShakeKeyframe,
            onApplyCameraShakePreset = onApplyCameraShakePreset,
            onJumpToTime = onJumpToTime
        )
    }
}

@Composable
fun ExportOnlyPanel(
    project: KineticProject,
    exportState: ExportState,
    onOpenExportModal: () -> Unit,
    onUpdateExportSettings: ((ExportSettings) -> ExportSettings) -> Unit,
    onStartExport: () -> Unit,
    onExportAeScript: () -> Unit,
    onCancelExport: () -> Unit,
    onShareFile: (ExportState.Completed) -> Unit,
    onDismissResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioSurface)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ExportStudioSection(
            project = project,
            exportState = exportState,
            onOpenExportModal = onOpenExportModal,
            onUpdateExportSettings = onUpdateExportSettings,
            onStartExport = onStartExport,
            onExportAeScript = onExportAeScript,
            onCancelExport = onCancelExport,
            onShareFile = onShareFile,
            onDismissResult = onDismissResult
        )
    }
}

@Composable
fun CombinedRightStudioPanel(
    project: KineticProject,
    selectedBlockText: String?,
    stageRenderer: StageBackgroundRenderer,
    currentTimeSec: Float,
    exportState: ExportState,
    onOpenExportModal: () -> Unit,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onUpdateCamera: (Boolean, (CameraSettings) -> CameraSettings) -> Unit,
    onSetBackgroundMode: (BackgroundMode) -> Unit,
    onSetCustomBgColor: (Int) -> Unit,
    onUpdateStageBackground: (Boolean, (StageBackgroundConfig) -> StageBackgroundConfig) -> Unit,
    onRandomizeSeed: () -> Unit,
    onUpsertSpotlightAtPlayhead: ((SpotlightKeyframe) -> SpotlightKeyframe) -> Unit,
    onAddSpotlightKeyframe: () -> Unit,
    onDeleteSpotlightKeyframe: (String) -> Unit,
    onPickStageImage: () -> Unit,
    onClearStageImage: () -> Unit,
    onAddCameraKeyframe: () -> Unit,
    onDeleteCameraKeyframe: (String) -> Unit,
    onClearCameraKeyframes: () -> Unit,
    onUpdateCameraShake: (Boolean, (DeterministicShakeConfig) -> DeterministicShakeConfig) -> Unit,
    onSetCameraShakeParam: (CinematicParam, Float) -> Unit,
    onAddCameraShakeKeyframe: (CinematicParam) -> Unit,
    onDeleteCameraShakeKeyframe: (CinematicParam, String) -> Unit,
    onApplyCameraShakePreset: (String) -> Unit,
    onJumpToTime: (Float) -> Unit,
    onApplyPaletteLayer: (StudioColorPalette) -> Unit,
    onRestyleWholeComp: (StudioColorPalette) -> Unit,
    onUpdateExportSettings: ((ExportSettings) -> ExportSettings) -> Unit,
    onStartExport: () -> Unit,
    onExportAeScript: () -> Unit,
    onCancelExport: () -> Unit,
    onShareFile: (ExportState.Completed) -> Unit,
    onDismissResult: () -> Unit,
    modifier: Modifier = Modifier
) {
    var rightTab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioSurface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(StudioObsidian)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf("Stage" to 0, "Palettes" to 1, "Export" to 2).forEach { (title, idx) ->
                val active = rightTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) KineticCyan.copy(alpha = 0.18f) else StudioSurface)
                        .border(
                            width = if (active) 1.dp else 0.5.dp,
                            color = if (active) KineticCyan else StudioBorder,
                            shape = RoundedCornerShape(7.dp)
                        )
                        .clickable { rightTab = idx }
                        .testTag("right_tab_${title.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) KineticCyan else TextSecondary
                    )
                }
            }
        }

        when (rightTab) {
            0 -> CameraAndBgPanel(
                project = project,
                stageRenderer = stageRenderer,
                currentTimeSec = currentTimeSec,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onUpdateCamera = onUpdateCamera,
                onSetBackgroundMode = onSetBackgroundMode,
                onSetCustomBgColor = onSetCustomBgColor,
                onUpdateStageBackground = onUpdateStageBackground,
                onRandomizeSeed = onRandomizeSeed,
                onUpsertSpotlightAtPlayhead = onUpsertSpotlightAtPlayhead,
                onAddSpotlightKeyframe = onAddSpotlightKeyframe,
                onDeleteSpotlightKeyframe = onDeleteSpotlightKeyframe,
                onPickStageImage = onPickStageImage,
                onClearStageImage = onClearStageImage,
                onAddCameraKeyframe = onAddCameraKeyframe,
                onDeleteCameraKeyframe = onDeleteCameraKeyframe,
                onClearCameraKeyframes = onClearCameraKeyframes,
                onUpdateCameraShake = onUpdateCameraShake,
                onSetCameraShakeParam = onSetCameraShakeParam,
                onAddCameraShakeKeyframe = onAddCameraShakeKeyframe,
                onDeleteCameraShakeKeyframe = onDeleteCameraShakeKeyframe,
                onApplyCameraShakePreset = onApplyCameraShakePreset,
                onJumpToTime = onJumpToTime,
                modifier = Modifier.weight(1f)
            )
            1 -> ColorPalettesPanel(
                project = project,
                selectedBlockText = selectedBlockText,
                onApplyToSelectedLayer = onApplyPaletteLayer,
                onRestyleWholeComposition = onRestyleWholeComp,
                modifier = Modifier.weight(1f)
            )
            else -> ExportOnlyPanel(
                project = project,
                exportState = exportState,
                onOpenExportModal = onOpenExportModal,
                onUpdateExportSettings = onUpdateExportSettings,
                onStartExport = onStartExport,
                onExportAeScript = onExportAeScript,
                onCancelExport = onCancelExport,
                onShareFile = onShareFile,
                onDismissResult = onDismissResult,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun formatFileSize(sizeKb: Long): String {
    return if (sizeKb >= 1024L) {
        String.format(Locale.US, "%.2f MB", sizeKb / 1024f)
    } else {
        "$sizeKb KB"
    }
}
