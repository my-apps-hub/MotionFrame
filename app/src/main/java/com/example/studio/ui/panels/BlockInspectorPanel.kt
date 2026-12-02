package com.example.studio.ui.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.studio.data.FontPairingPreset
import com.example.studio.data.TextStylePreset
import com.example.studio.engine.CustomFontManager
import com.example.studio.engine.EasingFunctions
import com.example.studio.engine.MotionPresetId
import com.example.studio.model.BreakExitAnimation
import com.example.studio.model.CinematicFxConfig
import com.example.studio.model.CinematicParam
import com.example.studio.model.CubicBezierSpec
import com.example.studio.model.CustomFontEntry
import com.example.studio.model.DestructionFxConfig
import com.example.studio.model.DestructionParam
import com.example.studio.model.EasingType
import com.example.studio.model.EnterAnimation
import com.example.studio.model.KeyframeClipboard
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticFont
import com.example.studio.model.KineticProject
import com.example.studio.model.LayerBlendMode
import com.example.studio.model.LinkRelation
import com.example.studio.model.MaskKeyframe
import com.example.studio.model.MatteMode
import com.example.studio.model.MotionDirection
import com.example.studio.model.ProMotionConfig
import com.example.studio.model.ProMotionParam
import com.example.studio.model.SelectedKeyframeRef
import com.example.studio.model.ShapeLayerType
import com.example.studio.model.TextStyleConfig
import com.example.studio.model.TransformTrack
import com.example.studio.model.containsArabic
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.KineticViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.SwatchColors
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlockInspectorPanel(
    block: KineticBlock?,
    project: KineticProject,
    fontManager: CustomFontManager,
    currentTimeSec: Float,
    isFirstBlock: Boolean,
    selectedCount: Int,
    keyframeClipboard: KeyframeClipboard?,
    visibleTransformTracks: Set<TransformTrack>,
    selectedKeyframe: SelectedKeyframeRef?,
    onTextFieldFocusChanged: (Boolean) -> Unit,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onUpdateBlockText: (String) -> Unit,
    onUpdateBlock: (Boolean, (KineticBlock) -> KineticBlock) -> Unit,
    onSelectBuiltInFont: (KineticFont) -> Unit,
    onSelectCustomFont: (String) -> Unit,
    onUploadCustomFont: () -> Unit,
    onRemoveCustomFont: (CustomFontEntry) -> Unit,
    onApplyFontPairing: (FontPairingPreset, Boolean) -> Unit,
    onApplyTextStylePreset: (TextStylePreset) -> Unit,
    onUpdateBlockStyle: (Boolean, (TextStyleConfig) -> TextStyleConfig) -> Unit,
    onAddGradAngleKf: () -> Unit,
    onDeleteGradAngleKf: (String) -> Unit,
    onAddGradOffsetKf: () -> Unit,
    onDeleteGradOffsetKf: (String) -> Unit,
    onAddBadgeWipeKf: () -> Unit,
    onDeleteBadgeWipeKf: (String) -> Unit,
    onSnapStartTime: (Float) -> Float,
    onApplyMotionPreset: (MotionPresetId, Int, MotionDirection) -> Unit,
    onCopyKeyframes: () -> Unit,
    onCopyEasingCurve: () -> Unit,
    onPasteAtPlayhead: () -> Unit,
    onDeleteTrackingKeyframe: (String) -> Unit,
    onToggleTransformTrack: (TransformTrack) -> Unit,
    onRevealAllKeyframedTracks: () -> Unit,
    onPrevKeyframe: () -> Unit,
    onNextKeyframe: () -> Unit,
    onSelectKeyframe: (SelectedKeyframeRef?) -> Unit,
    onSetScalarAtPlayhead: (TransformTrack, Float) -> Unit,
    onAddScalarKeyframe: (TransformTrack) -> Unit,
    onDeleteScalarKeyframe: (TransformTrack, String) -> Unit,
    onDeleteSelectedKeyframeOrLayer: () -> Unit,
    onSetMatteMode: (MatteMode) -> Unit,
    onApplyRevealPreset: (Boolean) -> Unit,
    onUpdateMaskAtPlayhead: ((MaskKeyframe) -> MaskKeyframe) -> Unit,
    onAddMaskKeyframe: () -> Unit,
    onDeleteMaskKeyframe: (String) -> Unit,
    onCreateShapeLayer: (ShapeLayerType) -> Unit,
    onAssignShapeLayer: (String) -> Unit,
    onEnableCurvedPath: () -> Unit,
    onAddPositionKeyframe: () -> Unit,
    onDeletePositionKeyframe: (String) -> Unit,
    onClearMotionPath: () -> Unit,
    onSnapBlockToMarker: () -> Unit,
    onJumpToTime: (Float) -> Unit,
    onDeleteMarker: (String) -> Unit,
    onUpdateDestructionFx: (Boolean, (DestructionFxConfig) -> DestructionFxConfig) -> Unit,
    onSetDestructionParam: (DestructionParam, Float) -> Unit,
    onAddDestructionKeyframe: (DestructionParam) -> Unit,
    onDeleteDestructionKeyframe: (DestructionParam, String) -> Unit,
    onApplyDestructionQuickKeyframes: (String) -> Unit,
    onUpdateProMotion: (Boolean, (ProMotionConfig) -> ProMotionConfig) -> Unit,
    onSetProMotionParam: (ProMotionParam, Float) -> Unit,
    onAddProMotionKeyframe: (ProMotionParam) -> Unit,
    onDeleteProMotionKeyframe: (ProMotionParam, String) -> Unit,
    onApplyProMotionQuickKeyframes: (String) -> Unit,
    onSetBlendMode: (LayerBlendMode) -> Unit,
    onUpdateCinematicFx: (Boolean, (CinematicFxConfig) -> CinematicFxConfig) -> Unit,
    onSetCinematicParam: (CinematicParam, Float) -> Unit,
    onAddCinematicKeyframe: (CinematicParam) -> Unit,
    onDeleteCinematicKeyframe: (CinematicParam, String) -> Unit,
    onApplyCinematicQuickKeyframes: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (block == null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(StudioSurface),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Select a MotionFrame layer to inspect.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }
        return
    }

    val isArabicBlock = containsArabic(block.text)
    val activeComposeFont = fontManager.getComposeFontFamily(block.customFontFamily)
        ?: block.font.toComposeFamily()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioSurface)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Text Content + Size & Weight
        InspectorSectionCard(title = "TEXT & SIZE") {
            OutlinedTextField(
                value = block.text,
                onValueChange = onUpdateBlockText,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { onTextFieldFocusChanged(it.isFocused) }
                    .testTag("block_text_input"),
                singleLine = true,
                textStyle = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = activeComposeFont,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = KineticCyan,
                    unfocusedBorderColor = StudioBorder,
                    focusedContainerColor = StudioObsidian,
                    unfocusedContainerColor = StudioObsidian,
                    cursorColor = KineticCyan
                ),
                shape = RoundedCornerShape(8.dp)
            )

            StudioSliderRow(
                label = "Font Size",
                valueText = "${block.fontSize.toInt()} px",
                value = block.fontSize,
                valueRange = 44f..160f,
                onValueChange = { sz ->
                    onBeginEdit()
                    onUpdateBlock(false) { it.copy(fontSize = sz) }
                },
                onValueChangeFinished = onCommitEdit
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(400, 700, 800, 900).forEach { weight ->
                    FilterChip(
                        selected = block.fontWeight == weight,
                        onClick = { onUpdateBlock(true) { it.copy(fontWeight = weight) } },
                        label = { Text("$weight", style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticCyan)
                    )
                }
            }
        }

        // Module 1: Curated 21-Font Catalog + Custom Font Uploader + 1-Click Font Pairings
        CuratedFontCatalogCard(
            block = block,
            project = project,
            fontManager = fontManager,
            onSelectBuiltInFont = onSelectBuiltInFont,
            onSelectCustomFont = onSelectCustomFont,
            onUploadCustomFont = onUploadCustomFont,
            onRemoveCustomFont = onRemoveCustomFont,
            onApplyFontPairing = onApplyFontPairing
        )

        // Module 2A: Visual Text Style Presets Grid (12 Distinct Styles)
        TextStylePresetsGridCard(
            activePresetId = block.style.appliedPresetId,
            onApplyPreset = onApplyTextStylePreset
        )

        // Module 2B: Full Rich Text Appearance Controls (Fill, Gradient KF, Stroke, Shadows, Glow, Badge Box)
        RichTextAppearanceCard(
            block = block,
            currentTimeSec = currentTimeSec,
            onBeginEdit = onBeginEdit,
            onCommitEdit = onCommitEdit,
            onUpdateBlockColor = { col -> onUpdateBlock(true) { it.copy(colorHex = col) } },
            onUpdateStyle = onUpdateBlockStyle,
            onAddGradAngleKf = onAddGradAngleKf,
            onDeleteGradAngleKf = onDeleteGradAngleKf,
            onAddGradOffsetKf = onAddGradOffsetKf,
            onDeleteGradOffsetKf = onDeleteGradOffsetKf,
            onAddBadgeWipeKf = onAddBadgeWipeKf,
            onDeleteBadgeWipeKf = onDeleteBadgeWipeKf,
            onJumpToTime = onJumpToTime
        )

        // Editable Motion Presets Library (Writes Real Keyframes & Cubic-Bezier Curves at Playhead)
        MotionPresetsLibraryCard(
            selectedCount = selectedCount,
            projectFps = project.exportSettings.fps,
            currentTimeSec = currentTimeSec,
            onApplyPreset = onApplyMotionPreset
        )

        // AE-Style Transform Property Tracks (P / S / R / T / U + J / K + Copy/Paste + Del)
        TransformTracksInspectorCard(
            block = block,
            currentTimeSec = currentTimeSec,
            visibleTracks = visibleTransformTracks,
            selectedKeyframe = selectedKeyframe,
            selectedCount = selectedCount,
            keyframeClipboard = keyframeClipboard,
            onToggleTrack = onToggleTransformTrack,
            onRevealAllKeyframed = onRevealAllKeyframedTracks,
            onPrevKeyframe = onPrevKeyframe,
            onNextKeyframe = onNextKeyframe,
            onSelectKeyframe = onSelectKeyframe,
            onCopyKeyframes = onCopyKeyframes,
            onCopyEasingCurve = onCopyEasingCurve,
            onPasteAtPlayhead = onPasteAtPlayhead,
            onDeleteTrackingKeyframe = onDeleteTrackingKeyframe,
            onBeginEdit = onBeginEdit,
            onCommitEdit = onCommitEdit,
            onSetScalarAtPlayhead = onSetScalarAtPlayhead,
            onAddScalarKeyframe = onAddScalarKeyframe,
            onDeleteScalarKeyframe = onDeleteScalarKeyframe,
            onDeleteSelectedKeyframeOrLayer = onDeleteSelectedKeyframeOrLayer,
            onEnableCurvedPath = onEnableCurvedPath,
            onSetBlendMode = onSetBlendMode,
            onJumpToTime = onJumpToTime
        )

        // Tool 1: Interactive Clip / Reveal Masks (Track Mattes)
        ClipMaskAndMatteCard(
            block = block,
            project = project,
            currentTimeSec = currentTimeSec,
            onBeginEdit = onBeginEdit,
            onCommitEdit = onCommitEdit,
            onSetMatteMode = onSetMatteMode,
            onApplyRevealPreset = onApplyRevealPreset,
            onUpdateMaskAtPlayhead = onUpdateMaskAtPlayhead,
            onAddMaskKeyframe = onAddMaskKeyframe,
            onDeleteMaskKeyframe = onDeleteMaskKeyframe,
            onCreateShapeLayer = onCreateShapeLayer,
            onAssignShapeLayer = onAssignShapeLayer,
            onJumpToTime = onJumpToTime
        )

        // Tool 2: Visual Bezier Motion Paths on Canvas
        SpatialMotionPathCard(
            block = block,
            currentTimeSec = currentTimeSec,
            selectedKeyframe = selectedKeyframe,
            onSelectKeyframe = onSelectKeyframe,
            onEnableCurvedPath = onEnableCurvedPath,
            onAddPositionKeyframe = onAddPositionKeyframe,
            onDeletePositionKeyframe = onDeletePositionKeyframe,
            onClearMotionPath = onClearMotionPath,
            onJumpToTime = onJumpToTime
        )

        // Tool 3: Beat Markers & Snapping helper
        BeatMarkersInspectorCard(
            project = project,
            onSnapBlockToMarker = onSnapBlockToMarker,
            onJumpToMarker = onJumpToTime,
            onDeleteMarker = onDeleteMarker
        )

        // Per-block Tracking (Letter-Spacing Animation for English)
        InspectorSectionCard(title = "TRACKING (LETTER-SPACING ANIMATION)") {
            if (isArabicBlock) {
                Text(
                    text = "Arabic RTL text detected: tracking is locked to 0.00em so cursive ligatures remain 100% connected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = KineticAmber
                )
            } else {
                StudioSliderRow(
                    label = "Start Tracking (Enter)",
                    valueText = String.format(Locale.US, "%.2f em", block.trackingStart),
                    value = block.trackingStart,
                    valueRange = -0.04f..0.50f,
                    onValueChange = { v ->
                        onBeginEdit()
                        onUpdateBlock(false) { it.copy(trackingStart = v) }
                    },
                    onValueChangeFinished = onCommitEdit
                )
                StudioSliderRow(
                    label = "End Tracking (Settled)",
                    valueText = String.format(Locale.US, "%.2f em", block.trackingEnd),
                    value = block.trackingEnd,
                    valueRange = -0.04f..0.30f,
                    onValueChange = { v ->
                        onBeginEdit()
                        onUpdateBlock(false) { it.copy(trackingEnd = v) }
                    },
                    onValueChangeFinished = onCommitEdit
                )
            }
        }

        // Relative Link / Parenting Section
        InspectorSectionCard(title = "LINK / PARENTING TO PREVIOUS WORD") {
            val parentBlock = block.parentBlockId?.let { pid -> project.blocks.firstOrNull { it.id == pid } }
            if (parentBlock != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(7.dp))
                        .background(KineticCyan.copy(alpha = 0.14f))
                        .border(0.6.dp, KineticCyan.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Parented to Hero: \"${parentBlock.text.take(16)}\"",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCyan
                    )
                    Text(
                        text = "Unparent",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCoral,
                        modifier = Modifier.clickable {
                            onUpdateBlock(true) { it.copy(parentBlockId = null) }
                        }
                    )
                }
            }
            if (isFirstBlock) {
                Text(
                    text = "Block 01 is the world Origin Anchor (parented to Camera_Controller in AE).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LinkRelation.entries.filter { it != LinkRelation.ORIGIN }.forEach { rel ->
                        FilterChip(
                            selected = block.linkRelation == rel,
                            onClick = { onUpdateBlock(true) { it.copy(linkRelation = rel, parentBlockId = null) } },
                            label = { Text(rel.label, style = MaterialTheme.typography.labelSmall) },
                            colors = studioChipColors(KineticAmber)
                        )
                    }
                }

                StudioSliderRow(
                    label = "Link Gap",
                    valueText = "${block.gapSpacing.toInt()} px",
                    value = block.gapSpacing,
                    valueRange = 8f..90f,
                    onValueChange = { gap ->
                        onBeginEdit()
                        onUpdateBlock(false) { it.copy(gapSpacing = gap) }
                    },
                    onValueChangeFinished = onCommitEdit
                )

                StudioSliderRow(
                    label = "Follow Delay (Parent Lag)",
                    valueText = String.format(Locale.US, "%.2fs", block.followDelaySec),
                    value = block.followDelaySec,
                    valueRange = 0f..0.60f,
                    onValueChange = { delay ->
                        onBeginEdit()
                        onUpdateBlock(false) { it.copy(followDelaySec = delay) }
                    },
                    onValueChangeFinished = onCommitEdit
                )
                if (block.followDelaySec > 0.001f) {
                    Text(
                        text = "AE .jsx auto-attaches a clean valueAtTime(time - ${String.format(Locale.US, "%.2f", block.followDelaySec)}) expression so child stagger matches preview.",
                        style = MaterialTheme.typography.bodySmall,
                        color = KineticAmber
                    )
                }
            }
        }

        // Cinematic Lighting, Blend Modes, Layer Shake, Optical Lens Blur & Vector Trim Paths (4 Collapsible Modules)
        CinematicFxSuiteCard(
            block = block,
            currentTimeSec = currentTimeSec,
            onBeginEdit = onBeginEdit,
            onCommitEdit = onCommitEdit,
            onSetBlendMode = onSetBlendMode,
            onUpdateCinematicFx = onUpdateCinematicFx,
            onSetCinematicParam = onSetCinematicParam,
            onAddCinematicKeyframe = onAddCinematicKeyframe,
            onDeleteCinematicKeyframe = onDeleteCinematicKeyframe,
            onApplyQuickKeyframes = onApplyCinematicQuickKeyframes,
            onJumpToTime = onJumpToTime
        )

        // Pro Motion, 2.5D Perspective & Kinetic Physics Suite (4 Collapsible Keyframeable Modules)
        ProMotionPhysicsSuiteCard(
            project = project,
            block = block,
            currentTimeSec = currentTimeSec,
            onBeginEdit = onBeginEdit,
            onCommitEdit = onCommitEdit,
            onTextFieldFocusChanged = onTextFieldFocusChanged,
            onUpdateProMotion = onUpdateProMotion,
            onSetProMotionParam = onSetProMotionParam,
            onAddProMotionKeyframe = onAddProMotionKeyframe,
            onDeleteProMotionKeyframe = onDeleteProMotionKeyframe,
            onApplyQuickKeyframes = onApplyProMotionQuickKeyframes,
            onJumpToTime = onJumpToTime
        )

        // Destruction, Cracks & Breaking FX Suite (5 Collapsible Keyframeable Modules)
        DestructionFxSuiteCard(
            block = block,
            currentTimeSec = currentTimeSec,
            onBeginEdit = onBeginEdit,
            onCommitEdit = onCommitEdit,
            onUpdateDestructionFx = onUpdateDestructionFx,
            onSetDestructionParam = onSetDestructionParam,
            onAddDestructionKeyframe = onAddDestructionKeyframe,
            onDeleteDestructionKeyframe = onDeleteDestructionKeyframe,
            onApplyQuickKeyframes = onApplyDestructionQuickKeyframes,
            onJumpToTime = onJumpToTime
        )

        // Clean Mask Reveal Wipes & Arabic-Safe Break FX
        InspectorSectionCard(title = "MASK REVEALS & ARABIC-SAFE BREAK FX") {
            Text(
                text = "Enter Reveal (Clean Clipping Mask / Slam)",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EnterAnimation.entries.forEach { anim ->
                    FilterChip(
                        selected = block.enterAnimation == anim,
                        onClick = { onUpdateBlock(true) { it.copy(enterAnimation = anim) } },
                        label = { Text(anim.label, style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticCyan)
                    )
                }
            }

            Text(
                text = "Break / Exit Effect (Offscreen Bitmap & AE FX)",
                style = MaterialTheme.typography.labelSmall,
                color = KineticCoral
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BreakExitAnimation.entries.forEach { exitAnim ->
                    FilterChip(
                        selected = block.breakExitAnimation == exitAnim,
                        onClick = { onUpdateBlock(true) { it.copy(breakExitAnimation = exitAnim) } },
                        label = { Text(exitAnim.label, style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticCoral)
                    )
                }
            }
        }

        // Pro AE Speed-Graph Easing & Timing Section
        InspectorSectionCard(title = "SPEED-GRAPH EASING & TIMING") {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EasingType.entries.forEach { ease ->
                    FilterChip(
                        selected = block.customBezier == null && block.easing == ease,
                        onClick = { onUpdateBlock(true) { it.copy(easing = ease, customBezier = null) } },
                        label = { Text(ease.label, style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticViolet),
                        modifier = Modifier.testTag("easing_${ease.name.lowercase()}")
                    )
                }
            }

            CubicBezierCurvePreview(spec = block.effectiveBezierSpec())

            StudioSliderRow(
                label = if (project.snapToMarkers) "Start Time (Snaps to Markers)" else "Start Time",
                valueText = String.format(Locale.US, "%.2fs", block.startTime),
                value = block.startTime,
                valueRange = 0f..12f,
                onValueChange = { s ->
                    onBeginEdit()
                    val snapped = onSnapStartTime(s)
                    onUpdateBlock(false) { it.copy(startTime = snapped) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Duration",
                valueText = String.format(Locale.US, "%.2fs", block.duration),
                value = block.duration,
                valueRange = 0.4f..6.0f,
                onValueChange = { d ->
                    onBeginEdit()
                    onUpdateBlock(false) { it.copy(duration = d) }
                },
                onValueChangeFinished = onCommitEdit
            )
        }
    }
}

@Composable
private fun CubicBezierCurvePreview(
    spec: CubicBezierSpec
) {
    val shortSpec = String.format(Locale.US, "%.2f, %.2f, %.2f, %.2f", spec.x1, spec.y1, spec.x2, spec.y2)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(StudioObsidian)
            .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "cubic-bezier($shortSpec)",
                style = MaterialTheme.typography.labelSmall,
                color = KineticViolet
            )
            Text(
                text = spec.label.uppercase(Locale.US),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            val padX = 10f
            val padY = 10f
            val w = size.width - padX * 2f
            val h = size.height - padY * 2f

            drawLine(
                color = StudioBorder.copy(alpha = 0.5f),
                start = Offset(padX, padY + h),
                end = Offset(padX + w, padY),
                strokeWidth = 1f
            )

            val p0 = Offset(padX, padY + h)
            val p1 = Offset(padX + spec.x1 * w, (padY + (1f - spec.y1) * h).coerceIn(2f, size.height - 2f))
            val p2 = Offset(padX + spec.x2 * w, (padY + (1f - spec.y2) * h).coerceIn(2f, size.height - 2f))
            val p3 = Offset(padX + w, padY)

            drawLine(color = KineticCyan.copy(alpha = 0.45f), start = p0, end = p1, strokeWidth = 1.5f)
            drawLine(color = KineticCyan.copy(alpha = 0.45f), start = p3, end = p2, strokeWidth = 1.5f)

            val path = Path()
            val steps = 36
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val y = EasingFunctions.evaluate(spec, t)
                val px = padX + t * w
                val py = (padY + (1f - y) * h).coerceIn(2f, size.height - 2f)
                if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            drawPath(
                path = path,
                color = KineticViolet,
                style = Stroke(width = 3f, cap = StrokeCap.Round)
            )

            drawCircle(color = KineticCyan, radius = 4f, center = p1)
            drawCircle(color = KineticCyan, radius = 4f, center = p2)
        }
    }
}

@Composable
fun InspectorSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceHigh)
            .border(0.5.dp, StudioBorder, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = KineticCyan
        )
        content()
    }
}

@Composable
fun StudioSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (label.isNotEmpty() || valueText.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelMedium,
                    color = KineticCyan
                )
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = KineticCyan,
                activeTrackColor = KineticCyan,
                inactiveTrackColor = StudioBorder
            )
        )
    }
}

@Composable
fun studioChipColors(accent: Color) = FilterChipDefaults.filterChipColors(
    containerColor = StudioObsidian,
    labelColor = TextSecondary,
    selectedContainerColor = accent.copy(alpha = 0.22f),
    selectedLabelColor = accent
)
