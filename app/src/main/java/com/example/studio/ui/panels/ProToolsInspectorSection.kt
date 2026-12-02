package com.example.studio.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timeline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.studio.engine.LayoutAndCameraSolver
import com.example.studio.model.KeyframeClipboard
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticProject
import com.example.studio.model.LayerBlendMode
import com.example.studio.model.MaskKeyframe
import com.example.studio.model.MatteMode
import com.example.studio.model.SelectedKeyframeRef
import com.example.studio.model.ShapeLayerType
import com.example.studio.model.TransformTrack
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.KineticViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransformTracksInspectorCard(
    block: KineticBlock,
    currentTimeSec: Float,
    visibleTracks: Set<TransformTrack>,
    selectedKeyframe: SelectedKeyframeRef?,
    selectedCount: Int,
    keyframeClipboard: KeyframeClipboard?,
    onToggleTrack: (TransformTrack) -> Unit,
    onRevealAllKeyframed: () -> Unit,
    onPrevKeyframe: () -> Unit,
    onNextKeyframe: () -> Unit,
    onSelectKeyframe: (SelectedKeyframeRef?) -> Unit,
    onCopyKeyframes: () -> Unit,
    onCopyEasingCurve: () -> Unit,
    onPasteAtPlayhead: () -> Unit,
    onDeleteTrackingKeyframe: (String) -> Unit,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onSetScalarAtPlayhead: (TransformTrack, Float) -> Unit,
    onAddScalarKeyframe: (TransformTrack) -> Unit,
    onDeleteScalarKeyframe: (TransformTrack, String) -> Unit,
    onDeleteSelectedKeyframeOrLayer: () -> Unit,
    onEnableCurvedPath: () -> Unit,
    onSetBlendMode: (LayerBlendMode) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    InspectorSectionCard(title = "TRANSFORM TRACKS (P · S · R · T · U)") {
        // Layer Blend Mode quick selector right inside the Layer Transform header
        val activeBlend = block.cinematicFx.blendMode
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Blend Mode",
                style = MaterialTheme.typography.labelSmall,
                color = if (activeBlend != LayerBlendMode.NORMAL) KineticAmber else TextSecondary
            )
            Text(
                text = activeBlend.label,
                style = MaterialTheme.typography.labelSmall,
                color = if (activeBlend != LayerBlendMode.NORMAL) KineticAmber else TextMuted
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            LayerBlendMode.entries.forEach { mode ->
                FilterChip(
                    selected = activeBlend == mode,
                    onClick = { onSetBlendMode(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticAmber),
                    modifier = Modifier.testTag("header_blend_${mode.name.lowercase()}")
                )
            }
        }

        // AE Hotkey Strip: P S R T U + J/K Keyframe Navigators
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TransformTrack.entries.forEach { track ->
                val isOpen = track in visibleTracks
                val hasKeys = when (track) {
                    TransformTrack.POSITION -> block.positionKeyframes.isNotEmpty()
                    TransformTrack.SCALE -> block.scaleKeyframes.isNotEmpty()
                    TransformTrack.ROTATION -> block.rotationKeyframes.isNotEmpty()
                    TransformTrack.OPACITY -> block.opacityKeyframes.isNotEmpty()
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(34.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(
                            when {
                                isOpen -> KineticCyan.copy(alpha = 0.22f)
                                hasKeys -> KineticAmber.copy(alpha = 0.14f)
                                else -> StudioObsidian
                            }
                        )
                        .border(
                            width = if (isOpen) 1.dp else 0.6.dp,
                            color = when {
                                isOpen -> KineticCyan
                                hasKeys -> KineticAmber.copy(alpha = 0.7f)
                                else -> StudioBorder
                            },
                            shape = RoundedCornerShape(7.dp)
                        )
                        .clickable { onToggleTrack(track) }
                        .testTag("track_toggle_${track.shortcutKey.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (hasKeys) "${track.shortcutKey}◆" else track.shortcutKey,
                        style = MaterialTheme.typography.labelMedium,
                        color = when {
                            isOpen -> KineticCyan
                            hasKeys -> KineticAmber
                            else -> TextSecondary
                        }
                    )
                }
            }

            // U = Reveal all keyframed properties
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(if (visibleTracks.isNotEmpty()) KineticViolet.copy(alpha = 0.2f) else StudioObsidian)
                    .border(
                        width = 0.8.dp,
                        color = if (visibleTracks.isNotEmpty()) KineticViolet else StudioBorder,
                        shape = RoundedCornerShape(7.dp)
                    )
                    .clickable(onClick = onRevealAllKeyframed)
                    .testTag("track_toggle_u"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "U",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (visibleTracks.isNotEmpty()) KineticViolet else TextSecondary
                )
            }
        }

        // J / K Keyframe Jump + Delete Selected Keyframe row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onPrevKeyframe,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .testTag("jump_prev_keyframe_button"),
                contentPadding = PaddingValues(horizontal = 6.dp),
                shape = RoundedCornerShape(7.dp)
            ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = KineticCyan, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text("Prev (J)", style = MaterialTheme.typography.labelSmall, color = KineticCyan)
            }
            OutlinedButton(
                onClick = onNextKeyframe,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .testTag("jump_next_keyframe_button"),
                contentPadding = PaddingValues(horizontal = 6.dp),
                shape = RoundedCornerShape(7.dp)
            ) {
                Text("Next (K)", style = MaterialTheme.typography.labelSmall, color = KineticCyan)
                Spacer(Modifier.width(3.dp))
                Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = KineticCyan, modifier = Modifier.size(14.dp))
            }
            if (selectedKeyframe != null) {
                OutlinedButton(
                    onClick = onDeleteSelectedKeyframeOrLayer,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("delete_selected_keyframe_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete selected keyframe", tint = KineticCoral, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Del", style = MaterialTheme.typography.labelSmall, color = KineticCoral)
                }
            }
        }

        // Keyframe & Easing Copy / Paste Bar (Ctrl+C / Ctrl+V)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onCopyKeyframes,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .testTag("copy_keyframes_button"),
                contentPadding = PaddingValues(horizontal = 5.dp),
                shape = RoundedCornerShape(7.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = KineticCyan, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text("Copy Keys", style = MaterialTheme.typography.labelSmall, color = KineticCyan, maxLines = 1)
            }
            OutlinedButton(
                onClick = onCopyEasingCurve,
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .testTag("copy_easing_curve_button"),
                contentPadding = PaddingValues(horizontal = 5.dp),
                shape = RoundedCornerShape(7.dp)
            ) {
                Icon(Icons.Rounded.Timeline, contentDescription = null, tint = KineticViolet, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text("Copy Curve", style = MaterialTheme.typography.labelSmall, color = KineticViolet, maxLines = 1)
            }
            Button(
                onClick = onPasteAtPlayhead,
                enabled = keyframeClipboard != null,
                modifier = Modifier
                    .weight(1.1f)
                    .height(34.dp)
                    .testTag("paste_keyframes_button"),
                contentPadding = PaddingValues(horizontal = 5.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KineticMint,
                    contentColor = StudioObsidian,
                    disabledContainerColor = StudioObsidian,
                    disabledContentColor = TextMuted
                ),
                shape = RoundedCornerShape(7.dp)
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(3.dp))
                Text(
                    text = if (selectedCount > 1) "Paste (${selectedCount}L)" else "Paste",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
        }

        if (keyframeClipboard != null) {
            Text(
                text = "Clipboard: ${keyframeClipboard.summary} · Ctrl+V pastes @ ${String.format(Locale.US, "%.2fs", currentTimeSec)}",
                style = MaterialTheme.typography.labelSmall,
                color = KineticMint
            )
        }

        // Revealed Track Controls
        if (TransformTrack.POSITION in visibleTracks) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(StudioObsidian)
                    .border(0.6.dp, KineticCyan.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Position (P): ${block.positionKeyframes.size} spatial keys",
                    style = MaterialTheme.typography.labelSmall,
                    color = KineticCyan
                )
                if (block.positionKeyframes.size < 2) {
                    Text(
                        text = "+ Add Path",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticAmber,
                        modifier = Modifier.clickable(onClick = onEnableCurvedPath)
                    )
                }
            }
        }

        if (TransformTrack.SCALE in visibleTracks) {
            val curScale = LayoutAndCameraSolver.evaluateScalarTrack(block.scaleKeyframes, block.easing, currentTimeSec, 100f)
            ScalarTrackEditorBlock(
                track = TransformTrack.SCALE,
                label = "Scale (S)",
                valueText = "${curScale.roundToInt()}%",
                value = curScale,
                valueRange = 20f..250f,
                keyframes = block.scaleKeyframes,
                blockId = block.id,
                selectedKeyframe = selectedKeyframe,
                currentTimeSec = currentTimeSec,
                accent = KineticMint,
                unitSuffix = "%",
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { v -> onSetScalarAtPlayhead(TransformTrack.SCALE, v) },
                onAddKeyframe = { onAddScalarKeyframe(TransformTrack.SCALE) },
                onSelectKeyframe = onSelectKeyframe,
                onDeleteKeyframe = { id -> onDeleteScalarKeyframe(TransformTrack.SCALE, id) },
                onJumpToTime = onJumpToTime
            )
        }

        if (TransformTrack.ROTATION in visibleTracks) {
            val curRot = LayoutAndCameraSolver.evaluateScalarTrack(block.rotationKeyframes, block.easing, currentTimeSec, 0f)
            ScalarTrackEditorBlock(
                track = TransformTrack.ROTATION,
                label = "Rotation (R)",
                valueText = "${curRot.roundToInt()}°",
                value = curRot,
                valueRange = -180f..180f,
                keyframes = block.rotationKeyframes,
                blockId = block.id,
                selectedKeyframe = selectedKeyframe,
                currentTimeSec = currentTimeSec,
                accent = KineticAmber,
                unitSuffix = "°",
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { v -> onSetScalarAtPlayhead(TransformTrack.ROTATION, v) },
                onAddKeyframe = { onAddScalarKeyframe(TransformTrack.ROTATION) },
                onSelectKeyframe = onSelectKeyframe,
                onDeleteKeyframe = { id -> onDeleteScalarKeyframe(TransformTrack.ROTATION, id) },
                onJumpToTime = onJumpToTime
            )
        }

        if (TransformTrack.OPACITY in visibleTracks) {
            val curOp = LayoutAndCameraSolver.evaluateScalarTrack(block.opacityKeyframes, block.easing, currentTimeSec, 100f)
            ScalarTrackEditorBlock(
                track = TransformTrack.OPACITY,
                label = "Opacity (T)",
                valueText = "${curOp.roundToInt()}%",
                value = curOp,
                valueRange = 0f..100f,
                keyframes = block.opacityKeyframes,
                blockId = block.id,
                selectedKeyframe = selectedKeyframe,
                currentTimeSec = currentTimeSec,
                accent = KineticViolet,
                unitSuffix = "%",
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { v -> onSetScalarAtPlayhead(TransformTrack.OPACITY, v) },
                onAddKeyframe = { onAddScalarKeyframe(TransformTrack.OPACITY) },
                onSelectKeyframe = onSelectKeyframe,
                onDeleteKeyframe = { id -> onDeleteScalarKeyframe(TransformTrack.OPACITY, id) },
                onJumpToTime = onJumpToTime
            )
        }

        if (block.trackingKeyframes.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioObsidian)
                    .border(0.6.dp, KineticCyan.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "Tracking Keyframes (${block.trackingKeyframes.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = KineticCyan
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    block.trackingKeyframes.sortedBy { it.timeSec }.forEach { kf ->
                        KeyframePillChip(
                            label = String.format(Locale.US, "%.2fs (%.2fem)", kf.timeSec, kf.value),
                            canDelete = true,
                            accent = KineticCyan,
                            onJump = { onJumpToTime(kf.timeSec) },
                            onDelete = { onDeleteTrackingKeyframe(kf.id) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScalarTrackEditorBlock(
    track: TransformTrack,
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    keyframes: List<com.example.studio.model.ScalarKeyframe>,
    blockId: String,
    selectedKeyframe: SelectedKeyframeRef?,
    currentTimeSec: Float,
    accent: androidx.compose.ui.graphics.Color,
    unitSuffix: String,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onValueChange: (Float) -> Unit,
    onAddKeyframe: () -> Unit,
    onSelectKeyframe: (SelectedKeyframeRef?) -> Unit,
    onDeleteKeyframe: (String) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(StudioObsidian)
            .border(0.6.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StudioSliderRow(
            label = label,
            valueText = valueText,
            value = value,
            valueRange = valueRange,
            onValueChange = { v ->
                onBeginEdit()
                onValueChange(v)
            },
            onValueChangeFinished = onCommitEdit
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${keyframes.size} keyframes",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            OutlinedButton(
                onClick = onAddKeyframe,
                modifier = Modifier.height(30.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                shape = RoundedCornerShape(6.dp)
            ) {
                Icon(Icons.Rounded.Diamond, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    text = String.format(Locale.US, "Key @ %.2fs", currentTimeSec),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }
        if (keyframes.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                keyframes.sortedBy { it.timeSec }.forEach { kf ->
                    val isSel = selectedKeyframe?.blockId == blockId &&
                        selectedKeyframe.track == track &&
                        selectedKeyframe.keyframeId == kf.id
                    KeyframePillChip(
                        label = "${String.format(Locale.US, "%.2fs", kf.timeSec)} (${kf.value.roundToInt()}$unitSuffix)",
                        canDelete = true,
                        isSelected = isSel,
                        accent = accent,
                        onJump = {
                            onSelectKeyframe(SelectedKeyframeRef(blockId, track, kf.id))
                            onJumpToTime(kf.timeSec)
                        },
                        onDelete = { onDeleteKeyframe(kf.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClipMaskAndMatteCard(
    block: KineticBlock,
    project: KineticProject,
    currentTimeSec: Float,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onSetMatteMode: (MatteMode) -> Unit,
    onApplyRevealPreset: (Boolean) -> Unit,
    onUpdateMaskAtPlayhead: ((MaskKeyframe) -> MaskKeyframe) -> Unit,
    onAddMaskKeyframe: () -> Unit,
    onDeleteMaskKeyframe: (String) -> Unit,
    onCreateShapeLayer: (ShapeLayerType) -> Unit,
    onAssignShapeLayer: (String) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    val isShapeMode = block.matteMode == MatteMode.SHAPE_ALPHA ||
        block.matteMode == MatteMode.SHAPE_ALPHA_INVERTED
    val activeShape = if (isShapeMode) {
        project.shapeLayers.firstOrNull { it.id == block.trackMatteShapeId } ?: project.shapeLayers.firstOrNull()
    } else null
    val activeKeyframes = if (isShapeMode) activeShape?.keyframes.orEmpty() else block.maskKeyframes

    InspectorSectionCard(title = "CLIP / REVEAL MASK (TRACK MATTE)") {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MatteMode.entries.forEach { mode ->
                val accent = when (mode) {
                    MatteMode.MASK_BOX_INVERTED, MatteMode.SHAPE_ALPHA_INVERTED -> KineticCoral
                    MatteMode.NONE -> KineticCyan
                    else -> KineticAmber
                }
                FilterChip(
                    selected = block.matteMode == mode,
                    onClick = { onSetMatteMode(mode) },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(accent),
                    modifier = Modifier.testTag("matte_mode_${mode.name.lowercase()}")
                )
            }
        }

        // Quick 1-tap animated reveal mask presets
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { onApplyRevealPreset(false) },
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .testTag("preset_mask_box_slide"),
                contentPadding = PaddingValues(horizontal = 6.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Edge Slide Mask", style = MaterialTheme.typography.labelSmall, color = KineticAmber)
            }
            OutlinedButton(
                onClick = { onApplyRevealPreset(true) },
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .testTag("preset_mask_box_angled"),
                contentPadding = PaddingValues(horizontal = 6.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Angled 18° Wipe", style = MaterialTheme.typography.labelSmall, color = KineticAmber)
            }
        }

        if (block.matteMode != MatteMode.NONE) {
            // Shape Layer selector when in Shape Track Matte mode
            if (isShapeMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = KineticAmber,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Source Shape Layer",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    project.shapeLayers.forEach { shape ->
                        FilterChip(
                            selected = activeShape?.id == shape.id,
                            onClick = { onAssignShapeLayer(shape.id) },
                            label = { Text(shape.name, style = MaterialTheme.typography.labelSmall) },
                            colors = studioChipColors(KineticAmber)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShapeLayerType.entries.forEach { st ->
                        OutlinedButton(
                            onClick = { onCreateShapeLayer(st) },
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text("+ ${st.label.substringBefore(" ")}", style = MaterialTheme.typography.labelSmall, color = KineticCyan)
                        }
                    }
                }
            }

            // Evaluate mask transform at current playhead
            val evalMask = LayoutAndCameraSolver.evaluateMaskKeyframes(activeKeyframes, block.easing, currentTimeSec)

            StudioSliderRow(
                label = "Mask Position X",
                valueText = "${evalMask.x.roundToInt()} px",
                value = evalMask.x,
                valueRange = -420f..420f,
                onValueChange = { nx ->
                    onBeginEdit()
                    onUpdateMaskAtPlayhead { it.copy(x = nx) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Mask Position Y",
                valueText = "${evalMask.y.roundToInt()} px",
                value = evalMask.y,
                valueRange = -320f..320f,
                onValueChange = { ny ->
                    onBeginEdit()
                    onUpdateMaskAtPlayhead { it.copy(y = ny) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Mask Width",
                valueText = "${evalMask.width.roundToInt()} px",
                value = evalMask.width,
                valueRange = 40f..900f,
                onValueChange = { nw ->
                    onBeginEdit()
                    onUpdateMaskAtPlayhead { it.copy(width = nw) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Mask Height",
                valueText = "${evalMask.height.roundToInt()} px",
                value = evalMask.height,
                valueRange = 30f..550f,
                onValueChange = { nh ->
                    onBeginEdit()
                    onUpdateMaskAtPlayhead { it.copy(height = nh) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Mask Angle",
                valueText = "${evalMask.rotationDeg.roundToInt()}°",
                value = evalMask.rotationDeg,
                valueRange = -90f..90f,
                onValueChange = { nr ->
                    onBeginEdit()
                    onUpdateMaskAtPlayhead { it.copy(rotationDeg = nr) }
                },
                onValueChangeFinished = onCommitEdit
            )

            // Mask Keyframes strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mask Keyframes (${activeKeyframes.size})",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                OutlinedButton(
                    onClick = onAddMaskKeyframe,
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("add_mask_keyframe_button"),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    shape = RoundedCornerShape(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Diamond,
                        contentDescription = null,
                        tint = KineticAmber,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = String.format(Locale.US, "Key @ %.2fs", currentTimeSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticAmber
                    )
                }
            }

            if (activeKeyframes.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    activeKeyframes.sortedBy { it.timeSec }.forEach { kf ->
                        KeyframePillChip(
                            label = String.format(Locale.US, "%.2fs", kf.timeSec),
                            canDelete = activeKeyframes.size > 1,
                            accent = KineticAmber,
                            onJump = { onJumpToTime(kf.timeSec) },
                            onDelete = { onDeleteMaskKeyframe(kf.id) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpatialMotionPathCard(
    block: KineticBlock,
    currentTimeSec: Float,
    selectedKeyframe: SelectedKeyframeRef?,
    onSelectKeyframe: (SelectedKeyframeRef?) -> Unit,
    onEnableCurvedPath: () -> Unit,
    onAddPositionKeyframe: () -> Unit,
    onDeletePositionKeyframe: (String) -> Unit,
    onClearMotionPath: () -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    val kfs = block.positionKeyframes.sortedBy { it.timeSec }

    InspectorSectionCard(title = "VISUAL BEZIER MOTION PATH") {
        if (kfs.size < 2) {
            Text(
                text = "Add spatial Position keyframes to draw a curved Bezier path with draggable handles directly on the canvas.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Button(
                onClick = onEnableCurvedPath,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .testTag("enable_motion_path_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = KineticCyan,
                    contentColor = StudioObsidian
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Gesture,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Add Curved Motion Path", style = MaterialTheme.typography.labelLarge)
            }
        } else {
            Text(
                text = "Drag the coral Bezier handles or cyan anchor diamonds directly on the canvas to sculpt the trajectory.",
                style = MaterialTheme.typography.bodySmall,
                color = KineticCyan
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onAddPositionKeyframe,
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("add_motion_keyframe_button"),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = KineticCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = String.format(Locale.US, "Key @ %.2fs", currentTimeSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCyan
                    )
                }
                OutlinedButton(
                    onClick = onClearMotionPath,
                    modifier = Modifier.height(36.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Clear", style = MaterialTheme.typography.labelSmall, color = KineticCoral)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                kfs.forEach { kf ->
                    val isSel = selectedKeyframe?.blockId == block.id &&
                        selectedKeyframe.track == TransformTrack.POSITION &&
                        selectedKeyframe.keyframeId == kf.id
                    KeyframePillChip(
                        label = String.format(Locale.US, "%.2fs (%d,%d)", kf.timeSec, kf.offsetX.roundToInt(), kf.offsetY.roundToInt()),
                        canDelete = kfs.size > 2,
                        isSelected = isSel,
                        accent = KineticCyan,
                        onJump = {
                            onSelectKeyframe(SelectedKeyframeRef(block.id, TransformTrack.POSITION, kf.id))
                            onJumpToTime(kf.timeSec)
                        },
                        onDelete = { onDeletePositionKeyframe(kf.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BeatMarkersInspectorCard(
    project: KineticProject,
    onSnapBlockToMarker: () -> Unit,
    onJumpToMarker: (Float) -> Unit,
    onDeleteMarker: (String) -> Unit
) {
    InspectorSectionCard(title = "BEAT MARKERS & TIMELINE SYNC") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Press 'M' or tap [M] on timeline to drop beat markers.",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                modifier = Modifier.weight(1f)
            )
        }

        OutlinedButton(
            onClick = onSnapBlockToMarker,
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .testTag("snap_block_to_marker_button"),
            shape = RoundedCornerShape(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CenterFocusStrong,
                contentDescription = null,
                tint = KineticAmber,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Snap Block Start to Nearest Marker / Playhead",
                style = MaterialTheme.typography.labelSmall,
                color = KineticAmber
            )
        }

        if (project.markers.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                project.markers.forEach { mk ->
                    KeyframePillChip(
                        label = "${mk.label} · ${String.format(Locale.US, "%.2fs", mk.timeSec)}",
                        canDelete = true,
                        accent = KineticAmber,
                        onJump = { onJumpToMarker(mk.timeSec) },
                        onDelete = { onDeleteMarker(mk.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyframePillChip(
    label: String,
    canDelete: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onJump: () -> Unit,
    onDelete: () -> Unit,
    isSelected: Boolean = false
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isSelected) accent.copy(alpha = 0.24f) else StudioObsidian)
            .border(
                width = if (isSelected) 1.3.dp else 0.7.dp,
                color = if (isSelected) accent else accent.copy(alpha = 0.65f),
                shape = RoundedCornerShape(6.dp)
            )
            .clickable(onClick = onJump)
            .padding(horizontal = 7.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected) accent else TextPrimary
        )
        if (canDelete) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove keyframe or marker",
                    tint = KineticCoral,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}
