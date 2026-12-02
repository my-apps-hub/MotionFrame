package com.example.studio.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.DoubleArrow
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.FormatClear
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.studio.engine.MotionPresetId
import com.example.studio.model.MotionDirection
import com.example.studio.model.MotionPresetCategory
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.KineticViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Editable Motion Presets Library:
 * Writes real, fully editable Keyframes and Cubic-Bezier curves directly onto the timeline at Playhead
 * (or layer end for Exits) without wiping unrelated keyframes.
 */
@Composable
fun MotionPresetsLibraryCard(
    selectedCount: Int,
    projectFps: Int,
    currentTimeSec: Float,
    onApplyPreset: (MotionPresetId, Int, MotionDirection) -> Unit
) {
    var activeCategory by rememberSaveable { mutableStateOf(MotionPresetCategory.ENTRANCE) }
    var durationFrames by rememberSaveable { mutableIntStateOf(18) }
    var direction by rememberSaveable { mutableStateOf(MotionDirection.UP) }

    val fps = projectFps.coerceIn(24, 60)
    val durSec = durationFrames / fps.toFloat()
    val filteredPresets = MotionPresetId.entries.filter { it.category == activeCategory }

    val categoryAccent = when (activeCategory) {
        MotionPresetCategory.ENTRANCE -> KineticCyan
        MotionPresetCategory.EMPHASIS -> KineticMint
        MotionPresetCategory.EXIT -> KineticCoral
        MotionPresetCategory.CAMERA -> KineticAmber
    }

    InspectorSectionCard(title = "EDITABLE MOTION PRESETS (REAL KEYFRAMES)") {
        // Subtitle noting playhead write & multi-layer target
        Text(
            text = when (activeCategory) {
                MotionPresetCategory.CAMERA -> String.format(
                    Locale.US,
                    "Writes real Master Camera keyframes @ %.2fs (AE Camera_Controller synced)",
                    currentTimeSec
                )
                MotionPresetCategory.EXIT -> "Writes editable exit keyframes at each selected layer's end ($selectedCount selected)"
                else -> String.format(
                    Locale.US,
                    "Writes editable keyframes @ %.2fs onto %d selected layer%s",
                    currentTimeSec,
                    selectedCount.coerceAtLeast(1),
                    if (selectedCount > 1) "s" else ""
                )
            },
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted
        )

        // Category Tabs (Entrance / Emphasis / Exit / Camera)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(StudioObsidian)
                .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            MotionPresetCategory.entries.forEach { cat ->
                val isSel = activeCategory == cat
                val accent = when (cat) {
                    MotionPresetCategory.ENTRANCE -> KineticCyan
                    MotionPresetCategory.EMPHASIS -> KineticMint
                    MotionPresetCategory.EXIT -> KineticCoral
                    MotionPresetCategory.CAMERA -> KineticAmber
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isSel) accent.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { activeCategory = cat }
                        .testTag("motion_cat_${cat.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = cat.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSel) accent else TextSecondary,
                        maxLines = 1
                    )
                }
            }
        }

        // Duration (frames) & Direction (↑ ↓ ← →) controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Duration stepper + quick chips
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(7.dp))
                    .background(StudioObsidian)
                    .border(0.5.dp, StudioBorder, RoundedCornerShape(7.dp))
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(StudioSurfaceHighest)
                        .clickable { durationFrames = (durationFrames - 4).coerceAtLeast(4) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Shorter duration", tint = TextPrimary, modifier = Modifier.size(14.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${durationFrames}f",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = categoryAccent
                    )
                    Text(
                        text = String.format(Locale.US, "%.2fs", durSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(StudioSurfaceHighest)
                        .clickable { durationFrames = (durationFrames + 4).coerceAtMost(120) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Longer duration", tint = TextPrimary, modifier = Modifier.size(14.dp))
                }
            }

            // Direction pills
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(7.dp))
                    .background(StudioObsidian)
                    .border(0.5.dp, StudioBorder, RoundedCornerShape(7.dp))
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                MotionDirection.entries.forEach { dir ->
                    val sel = direction == dir
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(if (sel) categoryAccent.copy(alpha = 0.24f) else Color.Transparent)
                            .clickable { direction = dir }
                            .testTag("motion_dir_${dir.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = dir.shortArrow,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (sel) categoryAccent else TextSecondary
                        )
                    }
                }
            }
        }

        // Quick frame duration chips
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            listOf(10, 18, 24, 36).forEach { f ->
                val active = durationFrames == f
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) categoryAccent.copy(alpha = 0.2f) else StudioObsidian)
                        .border(0.6.dp, if (active) categoryAccent else StudioBorder, RoundedCornerShape(6.dp))
                        .clickable { durationFrames = f }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${f}f",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) categoryAccent else TextMuted
                    )
                }
            }
        }

        // 2-Column Visual Preset Cards Grid
        val rows = filteredPresets.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { preset ->
                        MotionPresetTile(
                            preset = preset,
                            accent = categoryAccent,
                            onClick = { onApplyPreset(preset, durationFrames, direction) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MotionPresetTile(
    preset: MotionPresetId,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(StudioObsidian)
            .border(0.7.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag("motion_preset_${preset.name.lowercase()}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = presetIconFor(preset),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(KineticViolet.copy(alpha = 0.18f))
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = preset.tracksBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = KineticViolet
                )
            }
        }
        Text(
            text = preset.title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = preset.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun presetIconFor(preset: MotionPresetId): ImageVector = when (preset) {
    MotionPresetId.MASK_SLIDE_REVEAL -> Icons.Rounded.Flip
    MotionPresetId.HEAVY_SLAM -> Icons.Rounded.Bolt
    MotionPresetId.WHIP_PAN_IN -> Icons.Rounded.DoubleArrow
    MotionPresetId.TRACKING_EXPAND_REVEAL -> Icons.Rounded.SpaceBar
    MotionPresetId.ELASTIC_SNAP_POP -> Icons.Rounded.Compress
    MotionPresetId.TILT_AND_SLIDE -> Icons.Rounded.ScreenRotation
    MotionPresetId.HIGHLIGHT_BAR_WIPE -> Icons.Rounded.BorderColor
    MotionPresetId.FOCUS_SCALE_PULSE -> Icons.Rounded.CenterFocusStrong
    MotionPresetId.MICRO_DRIFT_FLOAT -> Icons.Rounded.Air
    MotionPresetId.WHIP_PAN_OUT -> Icons.Rounded.SwipeRight
    MotionPresetId.MASK_SLIDE_HIDE -> Icons.Rounded.FormatClear
    MotionPresetId.CAMERA_PUNCH_ZOOM -> Icons.Rounded.ZoomIn
    MotionPresetId.CAMERA_SMOOTH_DRIFT -> Icons.Rounded.Camera
    MotionPresetId.CAMERA_WHIP_ROTATE -> Icons.Rounded.Animation
}
