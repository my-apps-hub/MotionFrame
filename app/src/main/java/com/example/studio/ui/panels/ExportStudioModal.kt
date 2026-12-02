package com.example.studio.ui.panels

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.studio.model.BackgroundMode
import com.example.studio.model.ExportBackgroundOverride
import com.example.studio.model.ExportRangeMode
import com.example.studio.model.ExportResolution
import com.example.studio.model.ExportSettings
import com.example.studio.model.ExportState
import com.example.studio.model.KineticProject
import com.example.studio.model.MatteMode
import com.example.studio.model.MotionBlurSamples
import com.example.ui.theme.BackgroundSwatches
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.KineticViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportStudioModal(
    project: KineticProject,
    currentTimeSec: Float,
    exportState: ExportState,
    onDismiss: () -> Unit,
    onSetBackgroundMode: (BackgroundMode) -> Unit,
    onSetCustomBgColor: (Int) -> Unit,
    onUpdateExportSettings: ((ExportSettings) -> ExportSettings) -> Unit,
    onSetWorkAreaIn: () -> Unit,
    onSetWorkAreaOut: () -> Unit,
    onStartPngSequence: () -> Unit,
    onExportAeScript: () -> Unit,
    onStartFastPreview: () -> Unit,
    onCancelExport: () -> Unit,
    onShareFile: (ExportState.Completed) -> Unit,
    onDismissResult: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val (rangeStart, rangeEnd) = project.resolvedExportRange()
    val rangeDuration = (rangeEnd - rangeStart).coerceAtLeast(0.25f)
    val estFrames = ceil(rangeDuration * project.exportSettings.fps).toInt().coerceAtLeast(1)
    val (targetW, targetH) = project.aspectRatio.dimensionsFor(project.exportSettings.resolution)
    val isExporting = exportState is ExportState.Exporting

    Dialog(
        onDismissRequest = { if (!isExporting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 580.dp)
                .heightIn(max = 760.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(StudioSurface)
                .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
        ) {
            // Modal Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurfaceHigh)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioObsidian)
                            .border(1.dp, KineticCyan.copy(alpha = 0.7f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        MotionFrameBracketIcon(modifier = Modifier.size(21.dp))
                    }
                    Column {
                        Text(
                            text = "MOTIONFRAME EXPORT STUDIO",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "${targetW}×${targetH} · ${project.exportSettings.fps}fps · ${String.format(Locale.US, "%.2fs", rangeDuration)} ($estFrames frames)",
                            style = MaterialTheme.typography.labelSmall,
                            color = KineticCyan
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    enabled = !isExporting,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("export_modal_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_export_modal),
                        tint = if (isExporting) TextMuted else TextSecondary
                    )
                }
            }

            HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

            // 3-Module Segmented Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioObsidian)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ExportModalTabButton(
                    label = "PNG Seq (.zip)",
                    icon = Icons.Rounded.FolderZip,
                    accent = KineticAmber,
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    testTag = "export_tab_png_seq",
                    modifier = Modifier.weight(1f)
                )
                ExportModalTabButton(
                    label = "AE Script (.jsx)",
                    icon = Icons.Rounded.Code,
                    accent = KineticViolet,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    testTag = "export_tab_ae_jsx",
                    modifier = Modifier.weight(1f)
                )
                ExportModalTabButton(
                    label = "Fast Preview",
                    icon = Icons.Rounded.Speed,
                    accent = KineticMint,
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    testTag = "export_tab_fast_preview",
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

            // Scrollable Body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    0 -> PngSequenceTabContent(
                        project = project,
                        currentTimeSec = currentTimeSec,
                        rangeStart = rangeStart,
                        rangeEnd = rangeEnd,
                        estFrames = estFrames,
                        onSetBackgroundMode = onSetBackgroundMode,
                        onSetCustomBgColor = onSetCustomBgColor,
                        onUpdateExportSettings = onUpdateExportSettings,
                        onSetWorkAreaIn = onSetWorkAreaIn,
                        onSetWorkAreaOut = onSetWorkAreaOut
                    )

                    1 -> AfterEffectsScriptTabContent(
                        project = project,
                        rangeStart = rangeStart,
                        rangeEnd = rangeEnd,
                        onUpdateExportSettings = onUpdateExportSettings
                    )

                    else -> FastPreviewTabContent(
                        project = project,
                        currentTimeSec = currentTimeSec,
                        rangeStart = rangeStart,
                        rangeEnd = rangeEnd,
                        onUpdateExportSettings = onUpdateExportSettings,
                        onSetWorkAreaIn = onSetWorkAreaIn,
                        onSetWorkAreaOut = onSetWorkAreaOut
                    )
                }

                // Shared Live Progress / Completed / Error / Primary CTA Card
                ExportExecutionFooter(
                    selectedTab = selectedTab,
                    project = project,
                    exportState = exportState,
                    onStartPngSequence = onStartPngSequence,
                    onExportAeScript = onExportAeScript,
                    onStartFastPreview = onStartFastPreview,
                    onCancelExport = onCancelExport,
                    onShareFile = onShareFile,
                    onDismissResult = onDismissResult
                )
            }
        }
    }
}

@Composable
private fun ExportModalTabButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else StudioSurface)
            .border(
                width = if (selected) 1.dp else 0.6.dp,
                color = if (selected) accent else StudioBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) accent else TextMuted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) accent else TextSecondary,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PngSequenceTabContent(
    project: KineticProject,
    currentTimeSec: Float,
    rangeStart: Float,
    rangeEnd: Float,
    estFrames: Int,
    onSetBackgroundMode: (BackgroundMode) -> Unit,
    onSetCustomBgColor: (Int) -> Unit,
    onUpdateExportSettings: ((ExportSettings) -> ExportSettings) -> Unit,
    onSetWorkAreaIn: () -> Unit,
    onSetWorkAreaOut: () -> Unit
) {
    val es = project.exportSettings

    InspectorSectionCard(title = "OFFLINE PNG SEQUENCE (MotionFrame_Sequence.zip)") {
        Text(
            text = "Renders strictly frame-by-frame (frame_00001.png…) with zero dropped frames, pooled offscreen FX buffers, and strip-tiled 4K memory protection.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )

        Text("Resolution", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ExportResolution.entries.forEach { res ->
                FilterChip(
                    selected = es.resolution == res,
                    onClick = { onUpdateExportSettings { it.copy(resolution = res) } },
                    label = { Text(res.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(if (res == ExportResolution.UHD_4K) KineticAmber else KineticCyan),
                    modifier = Modifier.testTag("modal_res_${res.name.lowercase()}")
                )
            }
        }

        Text("Frame Rate", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(60, 30).forEach { fps ->
                FilterChip(
                    selected = es.fps == fps,
                    onClick = { onUpdateExportSettings { it.copy(fps = fps) } },
                    label = { Text("$fps FPS", style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticCyan),
                    modifier = Modifier.testTag("modal_fps_$fps")
                )
            }
        }

        Text("Export Background Override (Premiere Pro & AE)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ExportBackgroundOverride.entries.forEach { override ->
                val accent = when (override) {
                    ExportBackgroundOverride.TRANSPARENT_ALPHA -> KineticAmber
                    ExportBackgroundOverride.CHROMA_GREEN -> KineticMint
                    else -> KineticCyan
                }
                FilterChip(
                    selected = es.backgroundOverride == override,
                    onClick = {
                        onUpdateExportSettings { it.copy(backgroundOverride = override) }
                        if (override == ExportBackgroundOverride.SOLID_COLOR) {
                            onSetBackgroundMode(BackgroundMode.CUSTOM_SOLID)
                        }
                    },
                    label = {
                        Text(
                            text = if (override == ExportBackgroundOverride.TRANSPARENT_ALPHA) {
                                "Transparent Alpha 100%"
                            } else {
                                override.label
                            },
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    colors = studioChipColors(accent),
                    modifier = Modifier.testTag("modal_bg_${override.name.lowercase()}")
                )
            }
        }

        if (es.backgroundOverride == ExportBackgroundOverride.TRANSPARENT_ALPHA) {
            Text(
                text = "Overrides Stage Background, Grain & Vignette during render so Premiere Pro receives pure 100% RGBA alpha PNGs.",
                style = MaterialTheme.typography.bodySmall,
                color = KineticAmber
            )
        }

        if (es.backgroundOverride == ExportBackgroundOverride.SOLID_COLOR) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BackgroundSwatches.forEach { swatch ->
                    val isSel = project.customBgColor == swatch
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(swatch))
                            .border(
                                width = if (isSel) 2.5.dp else 1.dp,
                                color = if (isSel) KineticCyan else StudioBorder,
                                shape = CircleShape
                            )
                            .clickable { onSetCustomBgColor(swatch) }
                    )
                }
            }
        }

        Text("Multi-Sample Motion Blur (180° Shutter)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MotionBlurSamples.entries.forEach { mb ->
                FilterChip(
                    selected = es.motionBlur == mb,
                    onClick = { onUpdateExportSettings { it.copy(motionBlur = mb) } },
                    label = { Text(mb.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticViolet),
                    modifier = Modifier.testTag("modal_mb_${mb.name.lowercase()}")
                )
            }
        }

        if (es.resolution == ExportResolution.UHD_4K && es.motionBlur != MotionBlurSamples.OFF) {
            Text(
                text = "4K strip-tiled shutter accumulator active ($estFrames frames × ${es.motionBlur.sampleCount} samples) — releases buffers cleanly every frame.",
                style = MaterialTheme.typography.bodySmall,
                color = KineticAmber
            )
        }
    }

    ExportRangeCard(
        project = project,
        currentTimeSec = currentTimeSec,
        rangeStart = rangeStart,
        rangeEnd = rangeEnd,
        onUpdateExportSettings = onUpdateExportSettings,
        onSetWorkAreaIn = onSetWorkAreaIn,
        onSetWorkAreaOut = onSetWorkAreaOut
    )
}

@Composable
private fun AfterEffectsScriptTabContent(
    project: KineticProject,
    rangeStart: Float,
    rangeEnd: Float,
    onUpdateExportSettings: ((ExportSettings) -> ExportSettings) -> Unit
) {
    val es = project.exportSettings
    val (w, h) = project.aspectRatio.dimensionsFor(es.resolution)
    val motionPathCount = project.blocks.count { it.positionKeyframes.size >= 2 }
    val matteCount = project.blocks.count { it.matteMode != MatteMode.NONE }
    val delayedChildCount = project.blocks.drop(1).count { it.followDelaySec > 0.001f }

    InspectorSectionCard(title = "AFTER EFFECTS EXTENDSCRIPT (.JSX) AUDIT") {
        Text(
            text = "Exports a ready-to-run ExtendScript encoded with UTF-8 BOM (0xEF BB BF) so Arabic RTL ligatures stay 100% intact inside After Effects.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ExportResolution.entries.forEach { res ->
                FilterChip(
                    selected = es.resolution == res,
                    onClick = { onUpdateExportSettings { it.copy(resolution = res) } },
                    label = { Text(res.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticViolet)
                )
            }
            listOf(60, 30).forEach { fps ->
                FilterChip(
                    selected = es.fps == fps,
                    onClick = { onUpdateExportSettings { it.copy(fps = fps) } },
                    label = { Text("${fps}fps", style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticCyan)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(StudioObsidian)
                .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            AeAuditCheckRow("Comp & Work Area", "${w}×${h} · ${es.fps}fps · ${String.format(Locale.US, "%.2fs–%.2fs", rangeStart, rangeEnd)}")
            AeAuditCheckRow("Golden Beat Markers", "${project.markers.size} native AE Composition Markers")
            AeAuditCheckRow("Linked Layers & Camera Null", "${project.blocks.size} Text + ${project.shapeLayers.size} Shape + Camera_Controller")
            AeAuditCheckRow("Follow Delay Expressions", "$delayedChildCount child layers with valueAtTime lag")
            AeAuditCheckRow("Bezier Paths & Speed Graph", "$motionPathCount paths · setSpatialTangentsAtKey + dimension-safe KeyframeEase")
            AeAuditCheckRow("Track Mattes & Break FX", "$matteCount Alpha Mattes · Linear Wipe / Shatter keyframed")
        }
    }
}

@Composable
private fun AeAuditCheckRow(title: String, detail: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = KineticMint,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(14.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun FastPreviewTabContent(
    project: KineticProject,
    currentTimeSec: Float,
    rangeStart: Float,
    rangeEnd: Float,
    onUpdateExportSettings: ((ExportSettings) -> ExportSettings) -> Unit,
    onSetWorkAreaIn: () -> Unit,
    onSetWorkAreaOut: () -> Unit
) {
    val es = project.exportSettings
    val audio = project.audioTrack

    InspectorSectionCard(title = "FAST PREVIEW (MotionFrame_Preview.mp4) + AUDIO") {
        Text(
            text = "Hardware H.264 review video for quick client review and mobile sharing, with your uploaded voiceover/music track muxed directly into MotionFrame_Preview.mp4.",
            style = MaterialTheme.typography.bodySmall,
            color = TextMuted
        )

        Text("Preview Resolution & FPS", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(ExportResolution.HD_720P, ExportResolution.FULL_HD_1080P).forEach { res ->
                FilterChip(
                    selected = es.resolution == res,
                    onClick = { onUpdateExportSettings { it.copy(resolution = res) } },
                    label = { Text(res.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticMint)
                )
            }
            listOf(30, 60).forEach { fps ->
                FilterChip(
                    selected = es.fps == fps,
                    onClick = { onUpdateExportSettings { it.copy(fps = fps) } },
                    label = { Text("${fps}fps", style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticCyan)
                )
            }
        }

        Text("Preview Motion Blur", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(MotionBlurSamples.OFF, MotionBlurSamples.SAMPLES_4X).forEach { mb ->
                FilterChip(
                    selected = es.motionBlur == mb,
                    onClick = { onUpdateExportSettings { it.copy(motionBlur = mb) } },
                    label = { Text(mb.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticViolet)
                )
            }
        }

        // Audio Track Mixing Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(StudioObsidian)
                .border(
                    0.6.dp,
                    if (audio != null && es.includeAudioInPreview) KineticMint.copy(alpha = 0.6f) else StudioBorder,
                    RoundedCornerShape(8.dp)
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AudioFile,
                    contentDescription = null,
                    tint = if (audio != null) KineticMint else TextMuted,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Mix Uploaded Audio Track",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = when {
                            audio == null -> "No MP3/WAV uploaded (video only)"
                            audio.isMuted -> "${audio.displayName} (currently muted on timeline)"
                            else -> "Ready to mux: ${audio.displayName}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (audio != null && !audio.isMuted) KineticMint else TextMuted
                    )
                }
            }
            Switch(
                checked = es.includeAudioInPreview && audio != null,
                enabled = audio != null,
                onCheckedChange = { checked ->
                    onUpdateExportSettings { it.copy(includeAudioInPreview = checked) }
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = StudioObsidian,
                    checkedTrackColor = KineticMint
                ),
                modifier = Modifier.testTag("modal_mix_audio_switch")
            )
        }
    }

    ExportRangeCard(
        project = project,
        currentTimeSec = currentTimeSec,
        rangeStart = rangeStart,
        rangeEnd = rangeEnd,
        onUpdateExportSettings = onUpdateExportSettings,
        onSetWorkAreaIn = onSetWorkAreaIn,
        onSetWorkAreaOut = onSetWorkAreaOut
    )
}

@Composable
private fun ExportRangeCard(
    project: KineticProject,
    currentTimeSec: Float,
    rangeStart: Float,
    rangeEnd: Float,
    onUpdateExportSettings: ((ExportSettings) -> ExportSettings) -> Unit,
    onSetWorkAreaIn: () -> Unit,
    onSetWorkAreaOut: () -> Unit
) {
    val es = project.exportSettings
    val total = project.totalDuration

    InspectorSectionCard(title = "EXPORT RANGE (FULL TIMELINE / WORK AREA)") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ExportRangeMode.entries.forEach { mode ->
                FilterChip(
                    selected = es.rangeMode == mode,
                    onClick = { onUpdateExportSettings { it.copy(rangeMode = mode) } },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticCyan),
                    modifier = Modifier.testTag("modal_range_${mode.name.lowercase()}")
                )
            }
        }

        if (es.rangeMode == ExportRangeMode.WORK_AREA) {
            StudioSliderRow(
                label = "Work Area In",
                valueText = String.format(Locale.US, "%.2fs", rangeStart),
                value = rangeStart,
                valueRange = 0f..(total - 0.25f).coerceAtLeast(0.05f),
                onValueChange = { v ->
                    onUpdateExportSettings {
                        val safeEnd = it.workAreaEndSec.coerceAtLeast(v + 0.25f).coerceAtMost(total)
                        it.copy(workAreaStartSec = v, workAreaEndSec = safeEnd)
                    }
                }
            )
            StudioSliderRow(
                label = "Work Area Out",
                valueText = String.format(Locale.US, "%.2fs", rangeEnd),
                value = rangeEnd,
                valueRange = (rangeStart + 0.25f).coerceAtMost(total)..total,
                onValueChange = { v ->
                    onUpdateExportSettings { it.copy(workAreaEndSec = v) }
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSetWorkAreaIn,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("modal_set_in_playhead"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "In @ ${String.format(Locale.US, "%.2fs", currentTimeSec)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCyan
                    )
                }
                OutlinedButton(
                    onClick = onSetWorkAreaOut,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .testTag("modal_set_out_playhead"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Out @ ${String.format(Locale.US, "%.2fs", currentTimeSec)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCyan
                    )
                }
            }
        } else {
            Text(
                text = "Exporting full timeline from 0.00s to ${String.format(Locale.US, "%.2fs", total)}.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun ExportExecutionFooter(
    selectedTab: Int,
    project: KineticProject,
    exportState: ExportState,
    onStartPngSequence: () -> Unit,
    onExportAeScript: () -> Unit,
    onStartFastPreview: () -> Unit,
    onCancelExport: () -> Unit,
    onShareFile: (ExportState.Completed) -> Unit,
    onDismissResult: () -> Unit
) {
    when (exportState) {
        is ExportState.Idle -> {
            when (selectedTab) {
                0 -> Button(
                    onClick = onStartPngSequence,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("modal_cta_export_png"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KineticAmber,
                        contentColor = StudioObsidian
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.FolderZip, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_export_png_seq),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                1 -> Button(
                    onClick = onExportAeScript,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("modal_cta_export_ae"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KineticViolet,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.action_export_ae_jsx),
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                else -> Button(
                    onClick = onStartFastPreview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("modal_cta_export_preview"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KineticMint,
                        contentColor = StudioObsidian
                    ),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Rounded.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (project.audioTrack != null && project.exportSettings.includeAudioInPreview && !project.audioTrack.isMuted) {
                            "Export Preview (.mp4 + Audio)"
                        } else {
                            stringResource(R.string.action_export_video)
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        is ExportState.Exporting -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioObsidian)
                    .border(1.dp, KineticCyan.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = exportState.statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(exportState.progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = KineticCyan
                    )
                }

                LinearProgressIndicator(
                    progress = { exportState.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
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
                            color = TextSecondary
                        )
                        Text(
                            text = formatEta(exportState.etaSeconds),
                            style = MaterialTheme.typography.labelSmall,
                            color = KineticAmber
                        )
                    }
                    OutlinedButton(
                        onClick = onCancelExport,
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("modal_cancel_export_button"),
                        border = BorderStroke(1.dp, KineticCoral.copy(alpha = 0.75f)),
                        shape = RoundedCornerShape(8.dp)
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
                    .clip(RoundedCornerShape(10.dp))
                    .background(KineticMint.copy(alpha = 0.12f))
                    .border(1.dp, KineticMint.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(12.dp),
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
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${exportState.badge} · ${exportState.displayLocation}",
                            style = MaterialTheme.typography.labelLarge,
                            color = KineticMint
                        )
                        Text(
                            text = "${exportState.fileName} (${formatModalFileSize(exportState.fileSizeKb)})",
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
                            .height(48.dp)
                            .testTag("modal_share_export_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KineticMint,
                            contentColor = StudioObsidian
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_share_export),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    OutlinedButton(
                        onClick = onDismissResult,
                        modifier = Modifier.height(48.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("New Export", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
            }
        }

        is ExportState.Failed -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(KineticCoral.copy(alpha = 0.14f))
                    .border(1.dp, KineticCoral.copy(alpha = 0.65f), RoundedCornerShape(10.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                    Text("Dismiss & Adjust Settings", color = KineticCyan)
                }
            }
        }
    }
}

fun formatEta(etaSeconds: Float?): String {
    if (etaSeconds == null || etaSeconds.isNaN() || etaSeconds.isInfinite()) {
        return "Estimating time remaining..."
    }
    val sec = etaSeconds.roundToInt().coerceAtLeast(0)
    val mins = sec / 60
    val rem = sec % 60
    return if (mins > 0) {
        String.format(Locale.US, "ETA ~%dm %02ds remaining", mins, rem)
    } else {
        String.format(Locale.US, "ETA ~%ds remaining", rem)
    }
}

private fun formatModalFileSize(sizeKb: Long): String {
    return if (sizeKb >= 1024L) {
        String.format(Locale.US, "%.2f MB", sizeKb / 1024f)
    } else {
        "$sizeKb KB"
    }
}
