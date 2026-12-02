package com.example.studio.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.studio.engine.StageBackgroundRenderer
import com.example.studio.model.BackgroundMode
import com.example.studio.model.ImageScaleMode
import com.example.studio.model.KineticProject
import com.example.studio.model.MotionGridPattern
import com.example.studio.model.SpotlightKeyframe
import com.example.studio.model.StageBackgroundConfig
import com.example.studio.model.StageBackgroundType
import com.example.ui.theme.BackgroundSwatches
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.KineticViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

private val StageAccentSwatches = listOf(
    0xFFFFDCA8.toInt(),
    0xFF00E5FF.toInt(),
    0xFF7C4DFF.toInt(),
    0xFFFF5252.toInt(),
    0xFFFFB300.toInt(),
    0xFF10F5A2.toInt(),
    0xFFD9FF00.toInt(),
    0xFFFF2E4C.toInt(),
    0xFFFFFFFF.toInt(),
    0xFF2B2D35.toInt()
)

private val StageBaseSwatches = BackgroundSwatches + listOf(
    0xFFF3EFE6.toInt(),
    0xFFEEF2F7.toInt(),
    0xFF17120E.toInt(),
    0xFF061410.toInt()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StageBackgroundStudioSection(
    project: KineticProject,
    stageRenderer: StageBackgroundRenderer,
    currentTimeSec: Float,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onSetBackgroundMode: (BackgroundMode) -> Unit,
    onSetCustomBgColor: (Int) -> Unit,
    onUpdateStageBackground: (Boolean, (StageBackgroundConfig) -> StageBackgroundConfig) -> Unit,
    onRandomizeSeed: () -> Unit,
    onUpsertSpotlightAtPlayhead: ((SpotlightKeyframe) -> SpotlightKeyframe) -> Unit,
    onAddSpotlightKeyframe: () -> Unit,
    onDeleteSpotlightKeyframe: (String) -> Unit,
    onPickStageImage: () -> Unit,
    onClearStageImage: () -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    val stage = project.stageBackground

    InspectorSectionCard(title = "DYNAMIC STAGE BACKGROUND STUDIO") {
        // Preview Output Mode (Stage Studio vs quick Alpha/Chroma check)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            BackgroundMode.entries.forEach { mode ->
                FilterChip(
                    selected = project.backgroundMode == mode,
                    onClick = { onSetBackgroundMode(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticCyan),
                    modifier = Modifier.testTag("bg_mode_${mode.name}")
                )
            }
        }

        if (project.backgroundMode == BackgroundMode.CUSTOM_SOLID) {
            Text("Solid Background Swatch", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            ColorSwatchStrip(
                swatches = StageBaseSwatches,
                selectedColor = project.customBgColor,
                onSelect = onSetCustomBgColor
            )
        }

        if (project.backgroundMode == BackgroundMode.TRANSPARENT_ALPHA) {
            Text(
                text = "Previewing checkerboard alpha. Export Studio also lets you override any Stage Background to 100% Transparent Alpha with 1 click.",
                style = MaterialTheme.typography.bodySmall,
                color = KineticMint
            )
        }

        if (project.backgroundMode == BackgroundMode.DARK_STUDIO) {
            HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

            Text("Stage Engine Type", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                StageBackgroundType.entries.forEach { type ->
                    FilterChip(
                        selected = stage.type == type,
                        onClick = { onUpdateStageBackground(true) { it.copy(type = type) } },
                        label = { Text(type.label, style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticAmber),
                        modifier = Modifier.testTag("stage_type_${type.name}")
                    )
                }
            }

            // Base Stage Canvas Color
            Text("Stage Base Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            ColorSwatchStrip(
                swatches = StageBaseSwatches,
                selectedColor = stage.baseColorHex,
                onSelect = { c -> onUpdateStageBackground(true) { it.copy(baseColorHex = c) } }
            )

            HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

            when (stage.type) {
                StageBackgroundType.SPOTLIGHT_STAGE -> {
                    val evalSpot = stageRenderer.evaluateSpotlight(stage, currentTimeSec)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Directional Spotlight Cone",
                            style = MaterialTheme.typography.labelMedium,
                            color = KineticAmber
                        )
                        CompactActionPill(
                            label = "+ Beam KF (${stage.spotlightKeyframes.size})",
                            accent = KineticAmber,
                            onClick = onAddSpotlightKeyframe,
                            testTag = "add_spotlight_kf_button"
                        )
                    }
                    Text("Beam Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    ColorSwatchStrip(
                        swatches = StageAccentSwatches,
                        selectedColor = stage.spotlightColorHex,
                        onSelect = { c -> onUpdateStageBackground(true) { it.copy(spotlightColorHex = c) } }
                    )

                    val updateSpotParam: ((SpotlightKeyframe) -> SpotlightKeyframe, (StageBackgroundConfig) -> StageBackgroundConfig) -> Unit =
                        { kfEdit, staticEdit ->
                            onBeginEdit()
                            if (stage.spotlightKeyframes.isNotEmpty()) {
                                onUpsertSpotlightAtPlayhead(kfEdit)
                            } else {
                                onUpdateStageBackground(false, staticEdit)
                            }
                        }

                    StudioSliderRow(
                        label = "Lamp Position X",
                        valueText = "${(evalSpot.posX * 100).roundToInt()}%",
                        value = evalSpot.posX.coerceIn(-0.2f, 1.2f),
                        valueRange = -0.2f..1.2f,
                        onValueChange = { v ->
                            updateSpotParam({ it.copy(posX = v) }, { it.copy(spotlightPosX = v) })
                        },
                        onValueChangeFinished = onCommitEdit
                    )
                    StudioSliderRow(
                        label = "Lamp Position Y",
                        valueText = "${(evalSpot.posY * 100).roundToInt()}%",
                        value = evalSpot.posY.coerceIn(-0.25f, 1.15f),
                        valueRange = -0.25f..1.15f,
                        onValueChange = { v ->
                            updateSpotParam({ it.copy(posY = v) }, { it.copy(spotlightPosY = v) })
                        },
                        onValueChangeFinished = onCommitEdit
                    )
                    StudioSliderRow(
                        label = "Beam Angle",
                        valueText = "${evalSpot.angleDeg.roundToInt()}°",
                        value = evalSpot.angleDeg.coerceIn(0f, 360f),
                        valueRange = 0f..360f,
                        onValueChange = { v ->
                            updateSpotParam({ it.copy(angleDeg = v) }, { it.copy(spotlightAngleDeg = v) })
                        },
                        onValueChangeFinished = onCommitEdit
                    )
                    StudioSliderRow(
                        label = "Cone Spread",
                        valueText = "${evalSpot.spreadDeg.roundToInt()}°",
                        value = evalSpot.spreadDeg.coerceIn(12f, 92f),
                        valueRange = 12f..92f,
                        onValueChange = { v ->
                            updateSpotParam({ it.copy(spreadDeg = v) }, { it.copy(spotlightSpreadDeg = v) })
                        },
                        onValueChangeFinished = onCommitEdit
                    )
                    StudioSliderRow(
                        label = "Beam Intensity",
                        valueText = "${(evalSpot.intensity * 100).roundToInt()}%",
                        value = evalSpot.intensity.coerceIn(0f, 1f),
                        valueRange = 0f..1f,
                        onValueChange = { v ->
                            updateSpotParam({ it.copy(intensity = v) }, { it.copy(spotlightIntensity = v) })
                        },
                        onValueChangeFinished = onCommitEdit
                    )

                    if (stage.spotlightKeyframes.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            stage.spotlightKeyframes.sortedBy { it.timeSec }.forEach { kf ->
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(StudioSurfaceHighest)
                                        .border(0.5.dp, StudioBorder, RoundedCornerShape(6.dp))
                                        .clickable { onJumpToTime(kf.timeSec) }
                                        .padding(horizontal = 6.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = String.format(Locale.US, "◆ %.2fs", kf.timeSec),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = KineticAmber
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Delete spotlight keyframe",
                                        tint = TextMuted,
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clickable { onDeleteSpotlightKeyframe(kf.id) }
                                    )
                                }
                            }
                        }
                    }

                    StyleToggleRow(
                        title = "Volumetric Dust Particles",
                        subtitle = "Deterministic drifting motes lit inside cone",
                        checked = stage.spotlightDustEnabled,
                        accent = KineticAmber,
                        onCheckedChange = { v ->
                            onUpdateStageBackground(true) { it.copy(spotlightDustEnabled = v) }
                        }
                    )
                    if (stage.spotlightDustEnabled) {
                        StudioSliderRow(
                            label = "Dust Density",
                            valueText = "${(stage.spotlightDustDensity * 100).roundToInt()}%",
                            value = stage.spotlightDustDensity,
                            valueRange = 0.05f..1f,
                            onValueChange = { v ->
                                onBeginEdit()
                                onUpdateStageBackground(false) { it.copy(spotlightDustDensity = v) }
                            },
                            onValueChangeFinished = onCommitEdit
                        )
                    }
                }

                StageBackgroundType.GRADIENT_AURA -> {
                    Text("Orb 1 Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    ColorSwatchStrip(
                        swatches = StageAccentSwatches,
                        selectedColor = stage.auraColor1Hex,
                        onSelect = { c -> onUpdateStageBackground(true) { it.copy(auraColor1Hex = c) } }
                    )
                    Text("Orb 2 Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    ColorSwatchStrip(
                        swatches = StageAccentSwatches,
                        selectedColor = stage.auraColor2Hex,
                        onSelect = { c -> onUpdateStageBackground(true) { it.copy(auraColor2Hex = c) } }
                    )
                    Text("Orb 3 Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    ColorSwatchStrip(
                        swatches = StageAccentSwatches,
                        selectedColor = stage.auraColor3Hex,
                        onSelect = { c -> onUpdateStageBackground(true) { it.copy(auraColor3Hex = c) } }
                    )
                    StudioSliderRow(
                        label = "Aura Drift Speed",
                        valueText = String.format(Locale.US, "%.2fx", stage.auraSpeed),
                        value = stage.auraSpeed,
                        valueRange = 0f..2f,
                        onValueChange = { v ->
                            onBeginEdit()
                            onUpdateStageBackground(false) { it.copy(auraSpeed = v) }
                        },
                        onValueChangeFinished = onCommitEdit
                    )
                    StudioSliderRow(
                        label = "Aura Intensity",
                        valueText = "${(stage.auraIntensity * 100).roundToInt()}%",
                        value = stage.auraIntensity,
                        valueRange = 0.1f..1f,
                        onValueChange = { v ->
                            onBeginEdit()
                            onUpdateStageBackground(false) { it.copy(auraIntensity = v) }
                        },
                        onValueChangeFinished = onCommitEdit
                    )
                }

                StageBackgroundType.MOTION_GRID -> {
                    MotionGridControls(
                        stage = stage,
                        onBeginEdit = onBeginEdit,
                        onCommitEdit = onCommitEdit,
                        onUpdateStageBackground = onUpdateStageBackground
                    )
                }

                StageBackgroundType.CUSTOM_IMAGE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onPickStageImage,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .testTag("pick_stage_image_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = KineticCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (stage.imageLocalPath != null) "Change Image" else "Pick Stage Image",
                                style = MaterialTheme.typography.labelMedium,
                                color = KineticCyan
                            )
                        }
                        if (stage.imageLocalPath != null) {
                            CompactActionPill(
                                label = "Clear",
                                accent = KineticCoral,
                                onClick = onClearStageImage,
                                testTag = "clear_stage_image_button"
                            )
                        }
                    }
                    stage.imageDisplayName?.let { name ->
                        Text(
                            text = "Active image: $name",
                            style = MaterialTheme.typography.labelSmall,
                            color = KineticMint,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        ImageScaleMode.entries.forEach { sm ->
                            FilterChip(
                                selected = stage.imageScaleMode == sm,
                                onClick = { onUpdateStageBackground(true) { it.copy(imageScaleMode = sm) } },
                                label = { Text(sm.label, style = MaterialTheme.typography.labelSmall) },
                                colors = studioChipColors(KineticCyan)
                            )
                        }
                    }
                    StudioSliderRow(
                        label = "Background Blur",
                        valueText = "${stage.imageBlurRadius.roundToInt()} px",
                        value = stage.imageBlurRadius,
                        valueRange = 0f..24f,
                        onValueChange = { v ->
                            onBeginEdit()
                            onUpdateStageBackground(false) { it.copy(imageBlurRadius = v) }
                        },
                        onValueChangeFinished = onCommitEdit
                    )
                    StudioSliderRow(
                        label = "Darken / Tint Overlay",
                        valueText = "${(stage.imageDarkenOpacity * 100).roundToInt()}%",
                        value = stage.imageDarkenOpacity,
                        valueRange = 0f..0.9f,
                        onValueChange = { v ->
                            onBeginEdit()
                            onUpdateStageBackground(false) { it.copy(imageDarkenOpacity = v) }
                        },
                        onValueChangeFinished = onCommitEdit
                    )
                    StyleToggleRow(
                        title = "Slow Ken Burns Zoom",
                        subtitle = "Deterministic cinema push-in across timeline",
                        checked = stage.imageKenBurnsEnabled,
                        accent = KineticCyan,
                        onCheckedChange = { v ->
                            onUpdateStageBackground(true) { it.copy(imageKenBurnsEnabled = v) }
                        }
                    )
                    if (stage.imageKenBurnsEnabled) {
                        StudioSliderRow(
                            label = "Ken Burns Drift",
                            valueText = "+${(stage.imageKenBurnsSpeed * 100).roundToInt()}%",
                            value = stage.imageKenBurnsSpeed,
                            valueRange = 0.02f..0.32f,
                            onValueChange = { v ->
                                onBeginEdit()
                                onUpdateStageBackground(false) { it.copy(imageKenBurnsSpeed = v) }
                            },
                            onValueChangeFinished = onCommitEdit
                        )
                    }
                }

                StageBackgroundType.SOLID -> Unit
            }

            if (stage.type != StageBackgroundType.MOTION_GRID) {
                HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)
                StyleToggleRow(
                    title = "Editorial Grid Overlay",
                    subtitle = "Layer blueprint/dots/lines above stage",
                    checked = stage.gridOverlayEnabled,
                    accent = KineticCyan,
                    onCheckedChange = { v -> onUpdateStageBackground(true) { it.copy(gridOverlayEnabled = v) } }
                )
                if (stage.gridOverlayEnabled) {
                    MotionGridControls(
                        stage = stage,
                        onBeginEdit = onBeginEdit,
                        onCommitEdit = onCommitEdit,
                        onUpdateStageBackground = onUpdateStageBackground
                    )
                }
            }

            HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

            // Global Finishing Overlay (100% Deterministic Film Grain & Edge Vignette)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "FINISHING OVERLAY (DETERMINISTIC)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = KineticViolet
                    )
                    Text(
                        text = "Seed #${stage.seed} · Zero flicker on 180° motion blur",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(StudioSurfaceHigh)
                        .border(0.6.dp, StudioBorder, RoundedCornerShape(6.dp))
                        .clickable(onClick = onRandomizeSeed)
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("randomize_stage_seed_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Casino,
                        contentDescription = "Randomize deterministic seed",
                        tint = KineticViolet,
                        modifier = Modifier.size(14.dp)
                    )
                    Text("Seed", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                }
            }

            StudioSliderRow(
                label = "Film Grain",
                valueText = "${(stage.filmGrainIntensity * 100).roundToInt()}%",
                value = stage.filmGrainIntensity,
                valueRange = 0f..1f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStageBackground(false) { it.copy(filmGrainIntensity = v) }
                },
                onValueChangeFinished = onCommitEdit
            )

            StudioSliderRow(
                label = "Edge Vignette",
                valueText = "${(stage.vignetteIntensity * 100).roundToInt()}%",
                value = stage.vignetteIntensity,
                valueRange = 0f..1f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStageBackground(false) { it.copy(vignetteIntensity = v) }
                },
                onValueChangeFinished = onCommitEdit
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MotionGridControls(
    stage: StageBackgroundConfig,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onUpdateStageBackground: (Boolean, (StageBackgroundConfig) -> StageBackgroundConfig) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        MotionGridPattern.entries.forEach { pat ->
            FilterChip(
                selected = stage.gridPattern == pat,
                onClick = { onUpdateStageBackground(true) { it.copy(gridPattern = pat) } },
                label = { Text(pat.label, style = MaterialTheme.typography.labelSmall) },
                colors = studioChipColors(KineticCyan),
                modifier = Modifier.testTag("grid_pattern_${pat.name}")
            )
        }
    }
    Text("Grid Accent Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
    ColorSwatchStrip(
        swatches = StageAccentSwatches,
        selectedColor = stage.gridColorHex,
        onSelect = { c -> onUpdateStageBackground(true) { it.copy(gridColorHex = c) } }
    )
    StudioSliderRow(
        label = "Grid Spacing",
        valueText = "${stage.gridSpacing.roundToInt()} px",
        value = stage.gridSpacing,
        valueRange = 28f..160f,
        onValueChange = { v ->
            onBeginEdit()
            onUpdateStageBackground(false) { it.copy(gridSpacing = v) }
        },
        onValueChangeFinished = onCommitEdit
    )
    StudioSliderRow(
        label = "Grid Opacity",
        valueText = "${(stage.gridOpacity * 100).roundToInt()}%",
        value = stage.gridOpacity,
        valueRange = 0.04f..0.85f,
        onValueChange = { v ->
            onBeginEdit()
            onUpdateStageBackground(false) { it.copy(gridOpacity = v) }
        },
        onValueChangeFinished = onCommitEdit
    )
    StudioSliderRow(
        label = "Pan Speed",
        valueText = "${stage.gridPanSpeed.roundToInt()} px/s",
        value = stage.gridPanSpeed,
        valueRange = 0f..110f,
        onValueChange = { v ->
            onBeginEdit()
            onUpdateStageBackground(false) { it.copy(gridPanSpeed = v) }
        },
        onValueChangeFinished = onCommitEdit
    )
}
