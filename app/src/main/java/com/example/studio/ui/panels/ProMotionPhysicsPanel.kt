package com.example.studio.ui.panels

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.studio.engine.LayoutAndCameraSolver
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticProject
import com.example.studio.model.ProMotionConfig
import com.example.studio.model.ProMotionParam
import com.example.studio.model.PushAxisMode
import com.example.studio.model.RangeUnitMode
import com.example.studio.model.RevealContentMode
import com.example.studio.model.ScalarKeyframe
import com.example.studio.model.TypewriterCursorStyle
import com.example.studio.model.containsArabic
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.KineticViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val ProMotionSwatches = listOf(
    0xFF1D2C4F.toInt(),
    0xFF00E5FF.toInt(),
    0xFFFF5252.toInt(),
    0xFFFFB300.toInt(),
    0xFF7C4DFF.toInt(),
    0xFF69F0AE.toInt(),
    0xFF090B10.toInt()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProMotionPhysicsSuiteCard(
    project: KineticProject,
    block: KineticBlock,
    currentTimeSec: Float,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onTextFieldFocusChanged: (Boolean) -> Unit,
    onUpdateProMotion: (Boolean, (ProMotionConfig) -> ProMotionConfig) -> Unit,
    onSetProMotionParam: (ProMotionParam, Float) -> Unit,
    onAddProMotionKeyframe: (ProMotionParam) -> Unit,
    onDeleteProMotionKeyframe: (ProMotionParam, String) -> Unit,
    onApplyQuickKeyframes: (String) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    val pm = block.proMotion
    val activeCount = pm.activeCount()
    val effT = (currentTimeSec - block.followDelaySec).coerceAtLeast(0f)
    val isArabic = containsArabic(block.text)

    fun eval(param: ProMotionParam): Float = LayoutAndCameraSolver.evaluateScalarTrack(
        keyframes = pm.keyframesFor(param),
        easing = block.easing,
        timeSec = effT,
        defaultValue = pm.baseValueFor(param),
        customBezier = block.customBezier,
        spring = pm.spring
    )

    var expandPerspective by rememberSaveable(block.id) {
        mutableStateOf(pm.perspective.enabled || pm.perspective.extrudeEnabled)
    }
    var expandRangeSpring by rememberSaveable(block.id) {
        mutableStateOf(pm.rangeAnimator.enabled || pm.spring.enabled)
    }
    var expandPushEcho by rememberSaveable(block.id) {
        mutableStateOf(pm.autoPush.enabled || pm.echo.enabled)
    }
    var expandRevealArc by rememberSaveable(block.id) {
        mutableStateOf(pm.revealAndArc.revealMode != RevealContentMode.NORMAL || pm.revealAndArc.arcEnabled)
    }

    InspectorSectionCard(title = "PRO MOTION, 2.5D PERSPECTIVE & PHYSICS SUITE") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "100% deterministic · Arabic RTL-safe · AE .jsx compatible",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                modifier = Modifier.weight(1f)
            )
            if (activeCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(KineticCyan.copy(alpha = 0.20f))
                        .border(0.6.dp, KineticCyan, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$activeCount ACTIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = KineticCyan
                    )
                }
            }
        }

        // =========================================================================
        // 1. 2.5D PERSPECTIVE TRANSFORMS, SKEW & 3D EXTRUSION
        // =========================================================================
        ProCollapsibleModuleCard(
            title = "2.5D Perspective, Skew & 3D Extrude",
            subtitle = "Tilt X/Y · Shear Skew · Long Shadow 3D Extrusion",
            icon = Icons.Rounded.Transform,
            accent = KineticCyan,
            enabled = pm.perspective.enabled || pm.perspective.extrudeEnabled,
            expanded = expandPerspective,
            testTagPrefix = "pm_perspective",
            onToggleExpand = { expandPerspective = !expandPerspective },
            onToggleEnabled = { on ->
                onUpdateProMotion(true) {
                    it.copy(
                        perspective = it.perspective.copy(
                            enabled = on,
                            extrudeEnabled = if (!on) false else it.perspective.extrudeEnabled
                        )
                    )
                }
                if (on) expandPerspective = true
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProQuickKeyButton(
                    label = "Key 3D Flip In",
                    accent = KineticCyan,
                    onClick = { onApplyQuickKeyframes("flip_3d_in") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_key_3d_flip_in")
                )
            }

            // Enable 2.5D Transform toggle (independent of 3D Extrude)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "2.5D Tilt & Skew Projection",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Switch(
                    checked = pm.perspective.enabled,
                    onCheckedChange = { on ->
                        onUpdateProMotion(true) { it.copy(perspective = it.perspective.copy(enabled = on)) }
                    },
                    colors = proSwitchColors(KineticCyan),
                    modifier = Modifier.testTag("switch_25d_projection")
                )
            }

            if (pm.perspective.enabled) {
                val skewX = eval(ProMotionParam.SKEW_X)
                KeyframeableProSlider(
                    label = "Skew X",
                    param = ProMotionParam.SKEW_X,
                    value = skewX,
                    valueText = String.format(Locale.US, "%.1f°", skewX),
                    valueRange = -55f..55f,
                    keyframes = pm.keyframesFor(ProMotionParam.SKEW_X),
                    accent = KineticCyan,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.SKEW_X, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.SKEW_X) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.SKEW_X, it) },
                    onJumpToTime = onJumpToTime
                )

                val skewY = eval(ProMotionParam.SKEW_Y)
                KeyframeableProSlider(
                    label = "Skew Y",
                    param = ProMotionParam.SKEW_Y,
                    value = skewY,
                    valueText = String.format(Locale.US, "%.1f°", skewY),
                    valueRange = -55f..55f,
                    keyframes = pm.keyframesFor(ProMotionParam.SKEW_Y),
                    accent = KineticCyan,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.SKEW_Y, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.SKEW_Y) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.SKEW_Y, it) },
                    onJumpToTime = onJumpToTime
                )

                val tiltX = eval(ProMotionParam.TILT_X)
                KeyframeableProSlider(
                    label = "Tilt X (3D Vertical Flip)",
                    param = ProMotionParam.TILT_X,
                    value = tiltX,
                    valueText = String.format(Locale.US, "%.1f°", tiltX),
                    valueRange = -85f..85f,
                    keyframes = pm.keyframesFor(ProMotionParam.TILT_X),
                    accent = KineticCyan,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.TILT_X, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.TILT_X) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.TILT_X, it) },
                    onJumpToTime = onJumpToTime
                )

                val tiltY = eval(ProMotionParam.TILT_Y)
                KeyframeableProSlider(
                    label = "Tilt Y (3D Horizontal Flip)",
                    param = ProMotionParam.TILT_Y,
                    value = tiltY,
                    valueText = String.format(Locale.US, "%.1f°", tiltY),
                    valueRange = -85f..85f,
                    keyframes = pm.keyframesFor(ProMotionParam.TILT_Y),
                    accent = KineticCyan,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.TILT_Y, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.TILT_Y) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.TILT_Y, it) },
                    onJumpToTime = onJumpToTime
                )

                val persp = eval(ProMotionParam.PERSPECTIVE_STRENGTH)
                KeyframeableProSlider(
                    label = "Perspective Strength",
                    param = ProMotionParam.PERSPECTIVE_STRENGTH,
                    value = persp,
                    valueText = "${persp.roundToInt()}%",
                    valueRange = 0f..100f,
                    keyframes = pm.keyframesFor(ProMotionParam.PERSPECTIVE_STRENGTH),
                    accent = KineticCyan,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.PERSPECTIVE_STRENGTH, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.PERSPECTIVE_STRENGTH) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.PERSPECTIVE_STRENGTH, it) },
                    onJumpToTime = onJumpToTime
                )
            }

            HorizontalDivider(color = StudioBorder.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "3D Extrusion / Long Shadow",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Baked cleanly behind text before Destruction FX",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Switch(
                    checked = pm.perspective.extrudeEnabled,
                    onCheckedChange = { on ->
                        onUpdateProMotion(true) { it.copy(perspective = it.perspective.copy(extrudeEnabled = on)) }
                    },
                    colors = proSwitchColors(KineticCyan),
                    modifier = Modifier.testTag("switch_3d_extrude")
                )
            }

            if (pm.perspective.extrudeEnabled) {
                val depth = eval(ProMotionParam.EXTRUDE_DEPTH)
                KeyframeableProSlider(
                    label = "Extrude Depth",
                    param = ProMotionParam.EXTRUDE_DEPTH,
                    value = depth,
                    valueText = "${depth.roundToInt()} px",
                    valueRange = 0f..72f,
                    keyframes = pm.keyframesFor(ProMotionParam.EXTRUDE_DEPTH),
                    accent = KineticCyan,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.EXTRUDE_DEPTH, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.EXTRUDE_DEPTH) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.EXTRUDE_DEPTH, it) },
                    onJumpToTime = onJumpToTime
                )

                val exAngle = eval(ProMotionParam.EXTRUDE_ANGLE)
                KeyframeableProSlider(
                    label = "Extrude Angle",
                    param = ProMotionParam.EXTRUDE_ANGLE,
                    value = exAngle,
                    valueText = "${exAngle.roundToInt()}°",
                    valueRange = 0f..360f,
                    keyframes = pm.keyframesFor(ProMotionParam.EXTRUDE_ANGLE),
                    accent = KineticCyan,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.EXTRUDE_ANGLE, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.EXTRUDE_ANGLE) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.EXTRUDE_ANGLE, it) },
                    onJumpToTime = onJumpToTime
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Extrude Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProMotionSwatches.forEach { hex ->
                            val selected = pm.perspective.extrudeColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selected) 2.dp else 0.8.dp,
                                        color = if (selected) Color.White else StudioBorder,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateProMotion(true) {
                                            it.copy(perspective = it.perspective.copy(extrudeColorHex = hex))
                                        }
                                    }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Depth Shading Gradient",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Switch(
                        checked = pm.perspective.extrudeShadingGradient,
                        onCheckedChange = { on ->
                            onUpdateProMotion(true) {
                                it.copy(perspective = it.perspective.copy(extrudeShadingGradient = on))
                            }
                        },
                        colors = proSwitchColors(KineticCyan)
                    )
                }
            }
        }

        // =========================================================================
        // 2. AE-STYLE RANGE TEXT ANIMATOR (ARABIC-SAFE) & SPRING SOLVER
        // =========================================================================
        ProCollapsibleModuleCard(
            title = "Range Text Animator & Spring",
            subtitle = "Sequential Words/Lines/Chars · Analytical Overshoot",
            icon = Icons.Rounded.TextFields,
            accent = KineticAmber,
            enabled = pm.rangeAnimator.enabled || pm.spring.enabled,
            expanded = expandRangeSpring,
            testTagPrefix = "pm_range_spring",
            onToggleExpand = { expandRangeSpring = !expandRangeSpring },
            onToggleEnabled = { on ->
                onUpdateProMotion(true) {
                    it.copy(
                        rangeAnimator = it.rangeAnimator.copy(enabled = on),
                        spring = if (!on) it.spring.copy(enabled = false) else it.spring
                    )
                }
                if (on) expandRangeSpring = true
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ProQuickKeyButton(
                    label = "Key Word Cascade",
                    accent = KineticAmber,
                    onClick = { onApplyQuickKeyframes("range_cascade") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_key_word_cascade")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Range Text Animator",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Switch(
                    checked = pm.rangeAnimator.enabled,
                    onCheckedChange = { on ->
                        onUpdateProMotion(true) { it.copy(rangeAnimator = it.rangeAnimator.copy(enabled = on)) }
                    },
                    colors = proSwitchColors(KineticAmber),
                    modifier = Modifier.testTag("switch_range_animator")
                )
            }

            if (pm.rangeAnimator.enabled) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RangeUnitMode.entries.forEach { mode ->
                        FilterChip(
                            selected = pm.rangeAnimator.unitMode == mode,
                            onClick = {
                                onUpdateProMotion(true) {
                                    it.copy(rangeAnimator = it.rangeAnimator.copy(unitMode = mode))
                                }
                            },
                            label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                            colors = studioChipColors(KineticAmber)
                        )
                    }
                }
                if (isArabic && pm.rangeAnimator.unitMode == RangeUnitMode.CHARACTERS) {
                    Text(
                        text = "Arabic RTL Safety active: animating connected Words to preserve cursive ligatures.",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticMint
                    )
                }

                val rStart = eval(ProMotionParam.RANGE_START)
                KeyframeableProSlider(
                    label = "Range Start",
                    param = ProMotionParam.RANGE_START,
                    value = rStart,
                    valueText = "${rStart.roundToInt()}%",
                    valueRange = 0f..100f,
                    keyframes = pm.keyframesFor(ProMotionParam.RANGE_START),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.RANGE_START, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.RANGE_START) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.RANGE_START, it) },
                    onJumpToTime = onJumpToTime
                )

                val rEnd = eval(ProMotionParam.RANGE_END)
                KeyframeableProSlider(
                    label = "Range End",
                    param = ProMotionParam.RANGE_END,
                    value = rEnd,
                    valueText = "${rEnd.roundToInt()}%",
                    valueRange = 0f..100f,
                    keyframes = pm.keyframesFor(ProMotionParam.RANGE_END),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.RANGE_END, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.RANGE_END) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.RANGE_END, it) },
                    onJumpToTime = onJumpToTime
                )

                val rOffset = eval(ProMotionParam.RANGE_OFFSET)
                KeyframeableProSlider(
                    label = "Range Offset",
                    param = ProMotionParam.RANGE_OFFSET,
                    value = rOffset,
                    valueText = "${rOffset.roundToInt()}%",
                    valueRange = -100f..100f,
                    keyframes = pm.keyframesFor(ProMotionParam.RANGE_OFFSET),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.RANGE_OFFSET, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.RANGE_OFFSET) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.RANGE_OFFSET, it) },
                    onJumpToTime = onJumpToTime
                )

                val smooth = eval(ProMotionParam.RANGE_SMOOTHNESS)
                KeyframeableProSlider(
                    label = "Smoothness",
                    param = ProMotionParam.RANGE_SMOOTHNESS,
                    value = smooth,
                    valueText = "${smooth.roundToInt()}%",
                    valueRange = 0f..100f,
                    keyframes = pm.keyframesFor(ProMotionParam.RANGE_SMOOTHNESS),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.RANGE_SMOOTHNESS, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.RANGE_SMOOTHNESS) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.RANGE_SMOOTHNESS, it) },
                    onJumpToTime = onJumpToTime
                )

                val offX = eval(ProMotionParam.RANGE_OFFSET_X)
                KeyframeableProSlider(
                    label = "Unit Offset X",
                    param = ProMotionParam.RANGE_OFFSET_X,
                    value = offX,
                    valueText = "${offX.roundToInt()} px",
                    valueRange = -260f..260f,
                    keyframes = pm.keyframesFor(ProMotionParam.RANGE_OFFSET_X),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.RANGE_OFFSET_X, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.RANGE_OFFSET_X) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.RANGE_OFFSET_X, it) },
                    onJumpToTime = onJumpToTime
                )

                val offY = eval(ProMotionParam.RANGE_OFFSET_Y)
                KeyframeableProSlider(
                    label = "Unit Offset Y",
                    param = ProMotionParam.RANGE_OFFSET_Y,
                    value = offY,
                    valueText = "${offY.roundToInt()} px",
                    valueRange = -260f..260f,
                    keyframes = pm.keyframesFor(ProMotionParam.RANGE_OFFSET_Y),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.RANGE_OFFSET_Y, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.RANGE_OFFSET_Y) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.RANGE_OFFSET_Y, it) },
                    onJumpToTime = onJumpToTime
                )

                val rScale = eval(ProMotionParam.RANGE_SCALE)
                KeyframeableProSlider(
                    label = "Unit Scale",
                    param = ProMotionParam.RANGE_SCALE,
                    value = rScale,
                    valueText = "${rScale.roundToInt()}%",
                    valueRange = 10f..220f,
                    keyframes = pm.keyframesFor(ProMotionParam.RANGE_SCALE),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.RANGE_SCALE, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.RANGE_SCALE) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.RANGE_SCALE, it) },
                    onJumpToTime = onJumpToTime
                )

                val rRot = eval(ProMotionParam.RANGE_ROTATION)
                KeyframeableProSlider(
                    label = "Unit Rotation",
                    param = ProMotionParam.RANGE_ROTATION,
                    value = rRot,
                    valueText = "${rRot.roundToInt()}°",
                    valueRange = -90f..90f,
                    keyframes = pm.keyframesFor(ProMotionParam.RANGE_ROTATION),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.RANGE_ROTATION, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.RANGE_ROTATION) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.RANGE_ROTATION, it) },
                    onJumpToTime = onJumpToTime
                )

                val rOp = eval(ProMotionParam.RANGE_OPACITY)
                KeyframeableProSlider(
                    label = "Unit Opacity",
                    param = ProMotionParam.RANGE_OPACITY,
                    value = rOp,
                    valueText = "${rOp.roundToInt()}%",
                    valueRange = 0f..100f,
                    keyframes = pm.keyframesFor(ProMotionParam.RANGE_OPACITY),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.RANGE_OPACITY, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.RANGE_OPACITY) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.RANGE_OPACITY, it) },
                    onJumpToTime = onJumpToTime
                )

                val rBlur = eval(ProMotionParam.RANGE_BLUR)
                KeyframeableProSlider(
                    label = "Unit Blur",
                    param = ProMotionParam.RANGE_BLUR,
                    value = rBlur,
                    valueText = String.format(Locale.US, "%.1f px", rBlur),
                    valueRange = 0f..24f,
                    keyframes = pm.keyframesFor(ProMotionParam.RANGE_BLUR),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.RANGE_BLUR, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.RANGE_BLUR) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.RANGE_BLUR, it) },
                    onJumpToTime = onJumpToTime
                )
            }

            HorizontalDivider(color = StudioBorder.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Deterministic Spring / Overshoot",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Analytical velocity overshoot on P / S / R / 3D keyframes",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Switch(
                    checked = pm.spring.enabled,
                    onCheckedChange = { on ->
                        onUpdateProMotion(true) { it.copy(spring = it.spring.copy(enabled = on)) }
                    },
                    colors = proSwitchColors(KineticAmber),
                    modifier = Modifier.testTag("switch_spring_solver")
                )
            }

            if (pm.spring.enabled) {
                StudioSliderRow(
                    label = "Spring Stiffness",
                    valueText = "${pm.spring.stiffness.roundToInt()}",
                    value = pm.spring.stiffness,
                    valueRange = 40f..600f,
                    onValueChange = { v ->
                        onBeginEdit()
                        onUpdateProMotion(false) { it.copy(spring = it.spring.copy(stiffness = v)) }
                    },
                    onValueChangeFinished = onCommitEdit
                )
                StudioSliderRow(
                    label = "Spring Damping",
                    valueText = String.format(Locale.US, "%.1f", pm.spring.damping),
                    value = pm.spring.damping,
                    valueRange = 3f..45f,
                    onValueChange = { v ->
                        onBeginEdit()
                        onUpdateProMotion(false) { it.copy(spring = it.spring.copy(damping = v)) }
                    },
                    onValueChangeFinished = onCommitEdit
                )
            }
        }

        // =========================================================================
        // 3. KINETIC RELATIONSHIPS: AUTO-PUSH COLLISION & MOTION ECHO TRAILS
        // =========================================================================
        ProCollapsibleModuleCard(
            title = "Auto-Push Collision & Echo Trails",
            subtitle = "Live neighbor repel · Past-time ghost trails",
            icon = Icons.Rounded.FilterNone,
            accent = KineticViolet,
            enabled = pm.autoPush.enabled || pm.echo.enabled,
            expanded = expandPushEcho,
            testTagPrefix = "pm_push_echo",
            onToggleExpand = { expandPushEcho = !expandPushEcho },
            onToggleEnabled = { on ->
                onUpdateProMotion(true) {
                    it.copy(
                        echo = it.echo.copy(enabled = on),
                        autoPush = if (!on) it.autoPush.copy(enabled = false) else it.autoPush
                    )
                }
                if (on) expandPushEcho = true
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Push Neighbor Collision",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Pushes target layer cleanly using live bounding boxes",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Switch(
                    checked = pm.autoPush.enabled,
                    onCheckedChange = { on ->
                        onUpdateProMotion(true) { it.copy(autoPush = it.autoPush.copy(enabled = on)) }
                    },
                    colors = proSwitchColors(KineticViolet),
                    modifier = Modifier.testTag("switch_auto_push")
                )
            }

            if (pm.autoPush.enabled) {
                Text("Target Layer", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = pm.autoPush.targetBlockId == null,
                        onClick = {
                            onUpdateProMotion(true) { it.copy(autoPush = it.autoPush.copy(targetBlockId = null)) }
                        },
                        label = { Text("Auto Next", style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticViolet)
                    )
                    project.blocks.filter { it.id != block.id }.forEachIndexed { idx, other ->
                        FilterChip(
                            selected = pm.autoPush.targetBlockId == other.id,
                            onClick = {
                                onUpdateProMotion(true) {
                                    it.copy(autoPush = it.autoPush.copy(targetBlockId = other.id))
                                }
                            },
                            label = {
                                Text(
                                    text = "#${idx + 1} ${other.text.take(10)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            },
                            colors = studioChipColors(KineticViolet)
                        )
                    }
                }

                Text("Push Axis", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PushAxisMode.entries.forEach { axis ->
                        FilterChip(
                            selected = pm.autoPush.axis == axis,
                            onClick = {
                                onUpdateProMotion(true) { it.copy(autoPush = it.autoPush.copy(axis = axis)) }
                            },
                            label = { Text(axis.label, style = MaterialTheme.typography.labelSmall) },
                            colors = studioChipColors(KineticViolet)
                        )
                    }
                }

                StudioSliderRow(
                    label = "Collision Padding",
                    valueText = "${pm.autoPush.paddingPx.roundToInt()} px",
                    value = pm.autoPush.paddingPx,
                    valueRange = 0f..180f,
                    onValueChange = { v ->
                        onBeginEdit()
                        onUpdateProMotion(false) { it.copy(autoPush = it.autoPush.copy(paddingPx = v)) }
                    },
                    onValueChangeFinished = onCommitEdit
                )
            }

            HorizontalDivider(color = StudioBorder.copy(alpha = 0.7f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Kinetic Echo / Ghost Trails",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Deterministic past-time snapshots behind fast moves",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Switch(
                    checked = pm.echo.enabled,
                    onCheckedChange = { on ->
                        onUpdateProMotion(true) { it.copy(echo = it.echo.copy(enabled = on)) }
                    },
                    colors = proSwitchColors(KineticViolet),
                    modifier = Modifier.testTag("switch_echo_trails")
                )
            }

            if (pm.echo.enabled) {
                val copies = eval(ProMotionParam.ECHO_COPIES)
                KeyframeableProSlider(
                    label = "Echo Copies",
                    param = ProMotionParam.ECHO_COPIES,
                    value = copies,
                    valueText = "${copies.roundToInt()}",
                    valueRange = 0f..12f,
                    keyframes = pm.keyframesFor(ProMotionParam.ECHO_COPIES),
                    accent = KineticViolet,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.ECHO_COPIES, it.roundToInt().toFloat()) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.ECHO_COPIES) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.ECHO_COPIES, it) },
                    onJumpToTime = onJumpToTime
                )

                val delayF = eval(ProMotionParam.ECHO_FRAME_DELAY)
                KeyframeableProSlider(
                    label = "Frame Delay",
                    param = ProMotionParam.ECHO_FRAME_DELAY,
                    value = delayF,
                    valueText = String.format(Locale.US, "%.1f f", delayF),
                    valueRange = 0.5f..10f,
                    keyframes = pm.keyframesFor(ProMotionParam.ECHO_FRAME_DELAY),
                    accent = KineticViolet,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.ECHO_FRAME_DELAY, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.ECHO_FRAME_DELAY) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.ECHO_FRAME_DELAY, it) },
                    onJumpToTime = onJumpToTime
                )

                val decay = eval(ProMotionParam.ECHO_OPACITY_DECAY)
                KeyframeableProSlider(
                    label = "Opacity Decay",
                    param = ProMotionParam.ECHO_OPACITY_DECAY,
                    value = decay,
                    valueText = "${(decay * 100f).roundToInt()}%",
                    valueRange = 0.15f..0.95f,
                    keyframes = pm.keyframesFor(ProMotionParam.ECHO_OPACITY_DECAY),
                    accent = KineticViolet,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.ECHO_OPACITY_DECAY, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.ECHO_OPACITY_DECAY) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.ECHO_OPACITY_DECAY, it) },
                    onJumpToTime = onJumpToTime
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tint Echo Ghosts", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Switch(
                        checked = pm.echo.tintEnabled,
                        onCheckedChange = { on ->
                            onUpdateProMotion(true) { it.copy(echo = it.echo.copy(tintEnabled = on)) }
                        },
                        colors = proSwitchColors(KineticViolet)
                    )
                }

                if (pm.echo.tintEnabled) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProMotionSwatches.forEach { hex ->
                            val selected = pm.echo.tintColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        width = if (selected) 2.dp else 0.8.dp,
                                        color = if (selected) Color.White else StudioBorder,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        onUpdateProMotion(true) { it.copy(echo = it.echo.copy(tintColorHex = hex)) }
                                    }
                            )
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 4. REVEAL MODES (ARABIC-SAFE TYPEWRITER / COUNTER) & TEXT ON ARC
        // =========================================================================
        ProCollapsibleModuleCard(
            title = "Reveal Modes & Text on Arc",
            subtitle = "Arabic-safe Typewriter · Number Counter · Curved Path",
            icon = Icons.Rounded.Keyboard,
            accent = KineticMint,
            enabled = pm.revealAndArc.revealMode != RevealContentMode.NORMAL || pm.revealAndArc.arcEnabled,
            expanded = expandRevealArc,
            testTagPrefix = "pm_reveal_arc",
            onToggleExpand = { expandRevealArc = !expandRevealArc },
            onToggleEnabled = { on ->
                onUpdateProMotion(true) {
                    it.copy(
                        revealAndArc = if (on) {
                            it.revealAndArc.copy(
                                revealMode = if (it.revealAndArc.revealMode == RevealContentMode.NORMAL) {
                                    RevealContentMode.TYPEWRITER
                                } else {
                                    it.revealAndArc.revealMode
                                }
                            )
                        } else {
                            it.revealAndArc.copy(
                                revealMode = RevealContentMode.NORMAL,
                                arcEnabled = false
                            )
                        }
                    )
                }
                if (on) expandRevealArc = true
            }
        ) {
            Text("Content Reveal Mode", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RevealContentMode.entries.forEach { mode ->
                    FilterChip(
                        selected = pm.revealAndArc.revealMode == mode,
                        onClick = {
                            onUpdateProMotion(true) {
                                it.copy(revealAndArc = it.revealAndArc.copy(revealMode = mode))
                            }
                        },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticMint),
                        modifier = Modifier.testTag("chip_reveal_${mode.name.lowercase(Locale.US)}")
                    )
                }
            }

            // --- Arabic-Safe Typewriter ---
            if (pm.revealAndArc.revealMode == RevealContentMode.TYPEWRITER) {
                ProQuickKeyButton(
                    label = "Key Typewriter 0→100%",
                    accent = KineticMint,
                    onClick = { onApplyQuickKeyframes("typewriter_reveal") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_key_typewriter")
                )

                val prog = eval(ProMotionParam.TYPEWRITER_PROGRESS)
                KeyframeableProSlider(
                    label = "Reveal Progress",
                    param = ProMotionParam.TYPEWRITER_PROGRESS,
                    value = prog,
                    valueText = "${prog.roundToInt()}%",
                    valueRange = 0f..100f,
                    keyframes = pm.keyframesFor(ProMotionParam.TYPEWRITER_PROGRESS),
                    accent = KineticMint,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.TYPEWRITER_PROGRESS, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.TYPEWRITER_PROGRESS) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.TYPEWRITER_PROGRESS, it) },
                    onJumpToTime = onJumpToTime
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Blinking Cursor", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Switch(
                        checked = pm.revealAndArc.cursorEnabled,
                        onCheckedChange = { on ->
                            onUpdateProMotion(true) {
                                it.copy(revealAndArc = it.revealAndArc.copy(cursorEnabled = on))
                            }
                        },
                        colors = proSwitchColors(KineticMint)
                    )
                }

                if (pm.revealAndArc.cursorEnabled) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TypewriterCursorStyle.entries.forEach { st ->
                            FilterChip(
                                selected = pm.revealAndArc.cursorStyle == st,
                                onClick = {
                                    onUpdateProMotion(true) {
                                        it.copy(revealAndArc = it.revealAndArc.copy(cursorStyle = st))
                                    }
                                },
                                label = { Text(st.label, style = MaterialTheme.typography.labelSmall) },
                                colors = studioChipColors(KineticMint)
                            )
                        }
                    }
                }
            }

            // --- Number Counter Mode ---
            if (pm.revealAndArc.revealMode == RevealContentMode.NUMBER_COUNTER) {
                var counterMax by rememberSaveable(block.id) {
                    mutableStateOf(
                        maxOf(1000f, abs(pm.revealAndArc.counterValue) * 1.25f)
                            .coerceIn(100f, 1_000_000f)
                    )
                }

                ProQuickKeyButton(
                    label = "Key Counter 0 → Target",
                    accent = KineticMint,
                    onClick = { onApplyQuickKeyframes("counter_roll") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_key_counter_roll")
                )

                val cVal = eval(ProMotionParam.COUNTER_VALUE)
                val dec = pm.revealAndArc.counterDecimals.coerceIn(0, 3)
                KeyframeableProSlider(
                    label = "Counter Value",
                    param = ProMotionParam.COUNTER_VALUE,
                    value = cVal,
                    valueText = String.format(Locale.US, "%.${dec}f", cVal),
                    valueRange = 0f..counterMax,
                    keyframes = pm.keyframesFor(ProMotionParam.COUNTER_VALUE),
                    accent = KineticMint,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.COUNTER_VALUE, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.COUNTER_VALUE) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.COUNTER_VALUE, it) },
                    onJumpToTime = onJumpToTime
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(100f to "0..100", 1000f to "0..1K", 10000f to "0..10K", 100000f to "0..100K").forEach { (cap, lbl) ->
                        FilterChip(
                            selected = abs(counterMax - cap) < 1f,
                            onClick = { counterMax = cap },
                            label = { Text(lbl, style = MaterialTheme.typography.labelSmall) },
                            colors = studioChipColors(KineticMint)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = pm.revealAndArc.counterPrefix,
                        onValueChange = { v ->
                            onUpdateProMotion(false) { it.copy(revealAndArc = it.revealAndArc.copy(counterPrefix = v)) }
                        },
                        label = { Text("Prefix", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { onTextFieldFocusChanged(it.isFocused) }
                            .testTag("input_counter_prefix"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = KineticMint,
                            unfocusedBorderColor = StudioBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    OutlinedTextField(
                        value = pm.revealAndArc.counterSuffix,
                        onValueChange = { v ->
                            onUpdateProMotion(false) { it.copy(revealAndArc = it.revealAndArc.copy(counterSuffix = v)) }
                        },
                        label = { Text("Suffix", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { onTextFieldFocusChanged(it.isFocused) }
                            .testTag("input_counter_suffix"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = KineticMint,
                            unfocusedBorderColor = StudioBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Decimals", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        (0..3).forEach { d ->
                            FilterChip(
                                selected = pm.revealAndArc.counterDecimals == d,
                                onClick = {
                                    onUpdateProMotion(true) {
                                        it.copy(revealAndArc = it.revealAndArc.copy(counterDecimals = d))
                                    }
                                },
                                label = { Text("$d", style = MaterialTheme.typography.labelSmall) },
                                colors = studioChipColors(KineticMint)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Commas", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        Switch(
                            checked = pm.revealAndArc.counterUseCommas,
                            onCheckedChange = { on ->
                                onUpdateProMotion(true) {
                                    it.copy(revealAndArc = it.revealAndArc.copy(counterUseCommas = on))
                                }
                            },
                            colors = proSwitchColors(KineticMint)
                        )
                    }
                }
            }

            HorizontalDivider(color = StudioBorder.copy(alpha = 0.7f))

            // --- Text on Path / Arc ---
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Text on Path / Arc",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = if (isArabic) {
                            "Curves whole connected Arabic words cleanly"
                        } else {
                            "Curves text cleanly along a circular arc"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
                Switch(
                    checked = pm.revealAndArc.arcEnabled,
                    onCheckedChange = { on ->
                        onUpdateProMotion(true) { it.copy(revealAndArc = it.revealAndArc.copy(arcEnabled = on)) }
                    },
                    colors = proSwitchColors(KineticMint),
                    modifier = Modifier.testTag("switch_text_on_arc")
                )
            }

            if (pm.revealAndArc.arcEnabled) {
                ProQuickKeyButton(
                    label = "Key Arc Sweep",
                    accent = KineticMint,
                    onClick = { onApplyQuickKeyframes("arc_sweep") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_key_arc_sweep")
                )

                val arcR = eval(ProMotionParam.ARC_RADIUS)
                KeyframeableProSlider(
                    label = "Curve Radius (+Arch / -Smile)",
                    param = ProMotionParam.ARC_RADIUS,
                    value = arcR,
                    valueText = "${arcR.roundToInt()} px",
                    valueRange = -900f..900f,
                    keyframes = pm.keyframesFor(ProMotionParam.ARC_RADIUS),
                    accent = KineticMint,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.ARC_RADIUS, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.ARC_RADIUS) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.ARC_RADIUS, it) },
                    onJumpToTime = onJumpToTime
                )

                val arcOff = eval(ProMotionParam.ARC_OFFSET)
                KeyframeableProSlider(
                    label = "Path Offset",
                    param = ProMotionParam.ARC_OFFSET,
                    value = arcOff,
                    valueText = "${arcOff.roundToInt()}°",
                    valueRange = -180f..180f,
                    keyframes = pm.keyframesFor(ProMotionParam.ARC_OFFSET),
                    accent = KineticMint,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetProMotionParam(ProMotionParam.ARC_OFFSET, it) },
                    onAddKeyframe = { onAddProMotionKeyframe(ProMotionParam.ARC_OFFSET) },
                    onDeleteKeyframe = { onDeleteProMotionKeyframe(ProMotionParam.ARC_OFFSET, it) },
                    onJumpToTime = onJumpToTime
                )
            }
        }
    }
}

@Composable
private fun ProCollapsibleModuleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    enabled: Boolean,
    expanded: Boolean,
    testTagPrefix: String,
    onToggleExpand: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) accent.copy(alpha = 0.08f) else StudioObsidian.copy(alpha = 0.55f))
            .border(
                width = if (enabled) 1.dp else 0.6.dp,
                color = if (enabled) accent.copy(alpha = 0.65f) else StudioBorder,
                shape = RoundedCornerShape(10.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .testTag("${testTagPrefix}_header"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accent.copy(alpha = if (enabled) 0.24f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accent else TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (enabled) TextPrimary else TextSecondary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggleEnabled,
                colors = proSwitchColors(accent),
                modifier = Modifier.testTag("${testTagPrefix}_toggle")
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse $title" else "Expand $title",
                tint = TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun KeyframeableProSlider(
    label: String,
    param: ProMotionParam,
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    keyframes: List<ScalarKeyframe>,
    accent: Color,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onValueChange: (Float) -> Unit,
    onAddKeyframe: () -> Unit,
    onDeleteKeyframe: (String) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                color = accent
            )
            Spacer(Modifier.width(6.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (keyframes.isNotEmpty()) accent.copy(alpha = 0.22f) else StudioSurfaceHigh)
                    .border(
                        width = 0.6.dp,
                        color = if (keyframes.isNotEmpty()) accent else StudioBorder,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable(onClick = onAddKeyframe)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .testTag("key_${param.name.lowercase(Locale.US)}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = "Keyframe $label",
                    tint = if (keyframes.isNotEmpty()) accent else TextSecondary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (keyframes.isEmpty()) "Key" else "${keyframes.size}k",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (keyframes.isNotEmpty()) accent else TextSecondary
                )
            }
        }

        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { v ->
                onBeginEdit()
                onValueChange(v)
            },
            onValueChangeFinished = onCommitEdit,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = StudioBorder
            )
        )

        if (keyframes.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                keyframes.sortedBy { it.timeSec }.forEach { kf ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(accent.copy(alpha = 0.14f))
                            .border(0.5.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                            .clickable { onJumpToTime(kf.timeSec) }
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "◆ %.2fs", kf.timeSec),
                            style = MaterialTheme.typography.labelSmall,
                            color = accent
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Delete keyframe",
                            tint = TextSecondary,
                            modifier = Modifier
                                .size(12.dp)
                                .clickable { onDeleteKeyframe(kf.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProQuickKeyButton(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        modifier = modifier.height(34.dp),
        shape = RoundedCornerShape(7.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(14.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun proSwitchColors(accent: Color) = SwitchDefaults.colors(
    checkedThumbColor = StudioObsidian,
    checkedTrackColor = accent,
    uncheckedThumbColor = TextMuted,
    uncheckedTrackColor = StudioSurfaceHigh
)
