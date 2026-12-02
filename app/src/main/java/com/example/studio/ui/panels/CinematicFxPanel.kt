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
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.studio.engine.LayoutAndCameraSolver
import com.example.studio.model.CinematicFxConfig
import com.example.studio.model.CinematicParam
import com.example.studio.model.CubicBezierSpec
import com.example.studio.model.DeterministicShakeConfig
import com.example.studio.model.DirectionalBlurMode
import com.example.studio.model.EasingType
import com.example.studio.model.KineticBlock
import com.example.studio.model.LayerBlendMode
import com.example.studio.model.ScalarKeyframe
import com.example.studio.model.SpringSolverConfig
import com.example.studio.model.TrimLineCap
import com.example.studio.model.TrimPathShape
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

private val CinematicAccentSwatches = listOf(
    0xFFFFFFFF.toInt(),
    0xFF00E5FF.toInt(),
    0xFFFFB300.toInt(),
    0xFFFF5252.toInt(),
    0xFF7C4DFF.toInt(),
    0xFF69F0AE.toInt(),
    0xFFFFF1C1.toInt()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CinematicFxSuiteCard(
    block: KineticBlock,
    currentTimeSec: Float,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onSetBlendMode: (LayerBlendMode) -> Unit,
    onUpdateCinematicFx: (Boolean, (CinematicFxConfig) -> CinematicFxConfig) -> Unit,
    onSetCinematicParam: (CinematicParam, Float) -> Unit,
    onAddCinematicKeyframe: (CinematicParam) -> Unit,
    onDeleteCinematicKeyframe: (CinematicParam, String) -> Unit,
    onApplyQuickKeyframes: (String) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    val fx = block.cinematicFx
    val activeCount = fx.activeCount()
    val effT = (currentTimeSec - block.followDelaySec).coerceAtLeast(0f)

    fun eval(param: CinematicParam): Float = LayoutAndCameraSolver.evaluateScalarTrack(
        keyframes = fx.keyframesFor(param),
        easing = block.easing,
        timeSec = effT,
        defaultValue = fx.baseValueFor(param),
        customBezier = block.customBezier,
        spring = block.proMotion.spring
    )

    var expandSweep by rememberSaveable(block.id) {
        mutableStateOf(fx.lightSweep.enabled || fx.blendMode != LayerBlendMode.NORMAL)
    }
    var expandShake by rememberSaveable(block.id) { mutableStateOf(fx.shake.enabled) }
    var expandBlur by rememberSaveable(block.id) { mutableStateOf(fx.lensBlur.enabled) }
    var expandTrim by rememberSaveable(block.id) { mutableStateOf(fx.trimPath.enabled) }

    InspectorSectionCard(title = "CINEMATIC LIGHTING, BLEND, BLUR & TRIM PATHS") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "100% deterministic · 180° motion-blur safe · AE .jsx export",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                modifier = Modifier.weight(1f)
            )
            if (activeCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(KineticAmber.copy(alpha = 0.20f))
                        .border(0.6.dp, KineticAmber, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$activeCount ACTIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = KineticAmber
                    )
                }
            }
        }

        // =========================================================================
        // 1. CINEMATIC LIGHT SWEEP (CC LIGHT SWEEP) & LAYER BLEND MODES
        // =========================================================================
        CinematicCollapsibleCard(
            title = "Light Sweep & Layer Blend Mode",
            subtitle = "Alpha-clipped specular sweep · 8 Canvas blend modes",
            icon = Icons.Rounded.Flare,
            accent = KineticAmber,
            enabled = fx.lightSweep.enabled || fx.blendMode != LayerBlendMode.NORMAL,
            expanded = expandSweep,
            testTagPrefix = "cine_sweep",
            onToggleExpand = { expandSweep = !expandSweep },
            onToggleEnabled = { on ->
                onUpdateCinematicFx(true) { it.copy(lightSweep = it.lightSweep.copy(enabled = on)) }
                if (on) expandSweep = true
            }
        ) {
            Text(
                text = "Layer Blend Mode (${fx.blendMode.label})",
                style = MaterialTheme.typography.labelSmall,
                color = KineticAmber
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                LayerBlendMode.entries.forEach { mode ->
                    FilterChip(
                        selected = fx.blendMode == mode,
                        onClick = { onSetBlendMode(mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticAmber),
                        modifier = Modifier.testTag("cine_blend_${mode.name.lowercase()}")
                    )
                }
            }

            HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CC Light Sweep (Clipped to Text Alpha)",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextPrimary
                )
                Switch(
                    checked = fx.lightSweep.enabled,
                    onCheckedChange = { on ->
                        onUpdateCinematicFx(true) { it.copy(lightSweep = it.lightSweep.copy(enabled = on)) }
                    },
                    colors = cineSwitchColors(KineticAmber),
                    modifier = Modifier.testTag("switch_light_sweep")
                )
            }

            CinematicQuickKeyButton(
                label = "Key Specular Light Sweep Pass",
                accent = KineticAmber,
                onClick = { onApplyQuickKeyframes("light_sweep_pass") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("btn_key_light_sweep")
            )

            if (fx.lightSweep.enabled) {
                val pos = eval(CinematicParam.SWEEP_POSITION)
                KeyframeableCinematicSlider(
                    label = "Sweep Position",
                    param = CinematicParam.SWEEP_POSITION,
                    value = pos,
                    valueText = "${pos.roundToInt()}%",
                    valueRange = -100f..200f,
                    keyframes = fx.keyframesFor(CinematicParam.SWEEP_POSITION),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetCinematicParam(CinematicParam.SWEEP_POSITION, it) },
                    onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.SWEEP_POSITION) },
                    onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.SWEEP_POSITION, it) },
                    onJumpToTime = onJumpToTime
                )

                val angle = eval(CinematicParam.SWEEP_ANGLE)
                KeyframeableCinematicSlider(
                    label = "Sweep Angle",
                    param = CinematicParam.SWEEP_ANGLE,
                    value = angle,
                    valueText = "${angle.roundToInt()}°",
                    valueRange = -85f..85f,
                    keyframes = fx.keyframesFor(CinematicParam.SWEEP_ANGLE),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetCinematicParam(CinematicParam.SWEEP_ANGLE, it) },
                    onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.SWEEP_ANGLE) },
                    onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.SWEEP_ANGLE, it) },
                    onJumpToTime = onJumpToTime
                )

                val width = eval(CinematicParam.SWEEP_WIDTH)
                KeyframeableCinematicSlider(
                    label = "Beam Width",
                    param = CinematicParam.SWEEP_WIDTH,
                    value = width,
                    valueText = "${width.roundToInt()}%",
                    valueRange = 4f..120f,
                    keyframes = fx.keyframesFor(CinematicParam.SWEEP_WIDTH),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetCinematicParam(CinematicParam.SWEEP_WIDTH, it) },
                    onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.SWEEP_WIDTH) },
                    onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.SWEEP_WIDTH, it) },
                    onJumpToTime = onJumpToTime
                )

                val softness = eval(CinematicParam.SWEEP_SOFTNESS)
                KeyframeableCinematicSlider(
                    label = "Edge Softness",
                    param = CinematicParam.SWEEP_SOFTNESS,
                    value = softness,
                    valueText = "${softness.roundToInt()}%",
                    valueRange = 0f..100f,
                    keyframes = fx.keyframesFor(CinematicParam.SWEEP_SOFTNESS),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetCinematicParam(CinematicParam.SWEEP_SOFTNESS, it) },
                    onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.SWEEP_SOFTNESS) },
                    onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.SWEEP_SOFTNESS, it) },
                    onJumpToTime = onJumpToTime
                )

                val intensity = eval(CinematicParam.SWEEP_INTENSITY)
                KeyframeableCinematicSlider(
                    label = "Intensity",
                    param = CinematicParam.SWEEP_INTENSITY,
                    value = intensity,
                    valueText = "${intensity.roundToInt()}%",
                    valueRange = 0f..160f,
                    keyframes = fx.keyframesFor(CinematicParam.SWEEP_INTENSITY),
                    accent = KineticAmber,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetCinematicParam(CinematicParam.SWEEP_INTENSITY, it) },
                    onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.SWEEP_INTENSITY) },
                    onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.SWEEP_INTENSITY, it) },
                    onJumpToTime = onJumpToTime
                )

                CinematicColorSwatchRow(
                    label = "Specular Light Color",
                    selectedColorHex = fx.lightSweep.colorHex,
                    onSelectColor = { col ->
                        onUpdateCinematicFx(true) { it.copy(lightSweep = it.lightSweep.copy(colorHex = col)) }
                    }
                )
            }
        }

        // =========================================================================
        // 2. DETERMINISTIC LAYER SHAKE (IMPACT / HANDHELD)
        // =========================================================================
        CinematicCollapsibleCard(
            title = "Deterministic Layer Shake",
            subtitle = "Impact Hit spike · Handheld drift · Seed-locked noise",
            icon = Icons.Rounded.Vibration,
            accent = KineticCoral,
            enabled = fx.shake.enabled,
            expanded = expandShake,
            testTagPrefix = "cine_layer_shake",
            onToggleExpand = { expandShake = !expandShake },
            onToggleEnabled = { on ->
                onUpdateCinematicFx(true) { it.copy(shake = it.shake.copy(enabled = on)) }
                if (on) expandShake = true
            }
        ) {
            DeterministicShakeControls(
                shake = fx.shake,
                easing = block.easing,
                customBezier = block.customBezier,
                spring = block.proMotion.spring,
                evalTimeSec = effT,
                accent = KineticCoral,
                impactPresetKey = "layer_impact_shake",
                handheldPresetKey = "layer_handheld",
                testTagPrefix = "layer_shake",
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onUpdateShake = { rec, transform ->
                    onUpdateCinematicFx(rec) { it.copy(shake = transform(it.shake)) }
                },
                onSetParam = onSetCinematicParam,
                onAddKeyframe = onAddCinematicKeyframe,
                onDeleteKeyframe = onDeleteCinematicKeyframe,
                onApplyPreset = onApplyQuickKeyframes,
                onJumpToTime = onJumpToTime
            )
        }

        // =========================================================================
        // 3. OPTICAL LENS BLUR (FOCUS PULL & DIRECTIONAL / RADIAL ZOOM BLUR)
        // =========================================================================
        CinematicCollapsibleCard(
            title = "Optical Lens & Zoom Blur",
            subtitle = "Gaussian rack-focus (0–60px) · Linear & Radial Zoom blur",
            icon = Icons.Rounded.BlurOn,
            accent = KineticViolet,
            enabled = fx.lensBlur.enabled,
            expanded = expandBlur,
            testTagPrefix = "cine_blur",
            onToggleExpand = { expandBlur = !expandBlur },
            onToggleEnabled = { on ->
                onUpdateCinematicFx(true) { it.copy(lensBlur = it.lensBlur.copy(enabled = on)) }
                if (on) expandBlur = true
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CinematicQuickKeyButton(
                    label = "Key Rack Focus",
                    accent = KineticViolet,
                    onClick = { onApplyQuickKeyframes("rack_focus_in") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_key_rack_focus")
                )
                CinematicQuickKeyButton(
                    label = "Key Whip Zoom",
                    accent = KineticCyan,
                    onClick = { onApplyQuickKeyframes("whip_zoom_blur") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_key_whip_zoom")
                )
            }

            val gauss = eval(CinematicParam.GAUSSIAN_BLUR)
            KeyframeableCinematicSlider(
                label = "Gaussian Focus Blur",
                param = CinematicParam.GAUSSIAN_BLUR,
                value = gauss,
                valueText = "${gauss.roundToInt()} px",
                valueRange = 0f..60f,
                keyframes = fx.keyframesFor(CinematicParam.GAUSSIAN_BLUR),
                accent = KineticViolet,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetCinematicParam(CinematicParam.GAUSSIAN_BLUR, it) },
                onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.GAUSSIAN_BLUR) },
                onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.GAUSSIAN_BLUR, it) },
                onJumpToTime = onJumpToTime
            )

            Text(
                text = "Directional / Zoom Mode",
                style = MaterialTheme.typography.labelSmall,
                color = KineticViolet
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DirectionalBlurMode.entries.forEach { mode ->
                    FilterChip(
                        selected = fx.lensBlur.directionalMode == mode,
                        onClick = {
                            onUpdateCinematicFx(true) {
                                it.copy(lensBlur = it.lensBlur.copy(directionalMode = mode))
                            }
                        },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticViolet),
                        modifier = Modifier.testTag("blur_mode_${mode.name.lowercase()}")
                    )
                }
            }

            val dirAmt = eval(CinematicParam.DIR_BLUR_AMOUNT)
            KeyframeableCinematicSlider(
                label = if (fx.lensBlur.directionalMode == DirectionalBlurMode.ZOOM) "Radial Zoom Blur" else "Linear Motion Blur",
                param = CinematicParam.DIR_BLUR_AMOUNT,
                value = dirAmt,
                valueText = "${dirAmt.roundToInt()} px",
                valueRange = 0f..100f,
                keyframes = fx.keyframesFor(CinematicParam.DIR_BLUR_AMOUNT),
                accent = KineticViolet,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetCinematicParam(CinematicParam.DIR_BLUR_AMOUNT, it) },
                onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.DIR_BLUR_AMOUNT) },
                onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.DIR_BLUR_AMOUNT, it) },
                onJumpToTime = onJumpToTime
            )

            if (fx.lensBlur.directionalMode == DirectionalBlurMode.LINEAR) {
                val dirAngle = eval(CinematicParam.DIR_BLUR_ANGLE)
                KeyframeableCinematicSlider(
                    label = "Directional Angle",
                    param = CinematicParam.DIR_BLUR_ANGLE,
                    value = dirAngle,
                    valueText = "${dirAngle.roundToInt()}°",
                    valueRange = 0f..360f,
                    keyframes = fx.keyframesFor(CinematicParam.DIR_BLUR_ANGLE),
                    accent = KineticViolet,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetCinematicParam(CinematicParam.DIR_BLUR_ANGLE, it) },
                    onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.DIR_BLUR_ANGLE) },
                    onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.DIR_BLUR_ANGLE, it) },
                    onJumpToTime = onJumpToTime
                )
            }
        }

        // =========================================================================
        // 4. VECTOR TRIM PATHS & KINETIC ACCENT STROKES
        // =========================================================================
        CinematicCollapsibleCard(
            title = "Vector Trim Paths & Accent Strokes",
            subtitle = "Underline · Box · Brackets · Halo · Keyframeable Trim",
            icon = Icons.Rounded.Draw,
            accent = KineticMint,
            enabled = fx.trimPath.enabled,
            expanded = expandTrim,
            testTagPrefix = "cine_trim",
            onToggleExpand = { expandTrim = !expandTrim },
            onToggleEnabled = { on ->
                onUpdateCinematicFx(true) { it.copy(trimPath = it.trimPath.copy(enabled = on)) }
                if (on) expandTrim = true
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CinematicQuickKeyButton(
                    label = "Key Draw-In",
                    accent = KineticMint,
                    onClick = { onApplyQuickKeyframes("trim_draw_in") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_key_trim_draw_in")
                )
                CinematicQuickKeyButton(
                    label = "Key Wipe-Through",
                    accent = KineticCyan,
                    onClick = { onApplyQuickKeyframes("trim_wipe_through") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_key_trim_wipe")
                )
            }

            Text(
                text = "Vector Accent Shape",
                style = MaterialTheme.typography.labelSmall,
                color = KineticMint
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                TrimPathShape.entries.forEach { shape ->
                    FilterChip(
                        selected = fx.trimPath.shape == shape,
                        onClick = {
                            onUpdateCinematicFx(true) { it.copy(trimPath = it.trimPath.copy(shape = shape)) }
                        },
                        label = { Text(shape.label, style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticMint),
                        modifier = Modifier.testTag("trim_shape_${shape.name.lowercase()}")
                    )
                }
            }

            val trimStart = eval(CinematicParam.TRIM_START)
            KeyframeableCinematicSlider(
                label = "Trim Start",
                param = CinematicParam.TRIM_START,
                value = trimStart,
                valueText = "${trimStart.roundToInt()}%",
                valueRange = 0f..100f,
                keyframes = fx.keyframesFor(CinematicParam.TRIM_START),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetCinematicParam(CinematicParam.TRIM_START, it) },
                onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.TRIM_START) },
                onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.TRIM_START, it) },
                onJumpToTime = onJumpToTime
            )

            val trimEnd = eval(CinematicParam.TRIM_END)
            KeyframeableCinematicSlider(
                label = "Trim End",
                param = CinematicParam.TRIM_END,
                value = trimEnd,
                valueText = "${trimEnd.roundToInt()}%",
                valueRange = 0f..100f,
                keyframes = fx.keyframesFor(CinematicParam.TRIM_END),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetCinematicParam(CinematicParam.TRIM_END, it) },
                onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.TRIM_END) },
                onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.TRIM_END, it) },
                onJumpToTime = onJumpToTime
            )

            val trimOffset = eval(CinematicParam.TRIM_OFFSET)
            KeyframeableCinematicSlider(
                label = "Trim Offset",
                param = CinematicParam.TRIM_OFFSET,
                value = trimOffset,
                valueText = "${trimOffset.roundToInt()}°",
                valueRange = -360f..360f,
                keyframes = fx.keyframesFor(CinematicParam.TRIM_OFFSET),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetCinematicParam(CinematicParam.TRIM_OFFSET, it) },
                onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.TRIM_OFFSET) },
                onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.TRIM_OFFSET, it) },
                onJumpToTime = onJumpToTime
            )

            val strokeW = eval(CinematicParam.TRIM_STROKE_WIDTH)
            KeyframeableCinematicSlider(
                label = "Stroke Width",
                param = CinematicParam.TRIM_STROKE_WIDTH,
                value = strokeW,
                valueText = String.format(Locale.US, "%.1f px", strokeW),
                valueRange = 1f..28f,
                keyframes = fx.keyframesFor(CinematicParam.TRIM_STROKE_WIDTH),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetCinematicParam(CinematicParam.TRIM_STROKE_WIDTH, it) },
                onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.TRIM_STROKE_WIDTH) },
                onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.TRIM_STROKE_WIDTH, it) },
                onJumpToTime = onJumpToTime
            )

            val pad = eval(CinematicParam.TRIM_PADDING)
            KeyframeableCinematicSlider(
                label = "Frame Padding",
                param = CinematicParam.TRIM_PADDING,
                value = pad,
                valueText = "${pad.roundToInt()} px",
                valueRange = 0f..90f,
                keyframes = fx.keyframesFor(CinematicParam.TRIM_PADDING),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetCinematicParam(CinematicParam.TRIM_PADDING, it) },
                onAddKeyframe = { onAddCinematicKeyframe(CinematicParam.TRIM_PADDING) },
                onDeleteKeyframe = { onDeleteCinematicKeyframe(CinematicParam.TRIM_PADDING, it) },
                onJumpToTime = onJumpToTime
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                TrimLineCap.entries.forEach { cap ->
                    FilterChip(
                        selected = fx.trimPath.lineCap == cap,
                        onClick = {
                            onUpdateCinematicFx(true) { it.copy(trimPath = it.trimPath.copy(lineCap = cap)) }
                        },
                        label = { Text(cap.label, style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticMint)
                    )
                }
            }

            CinematicColorSwatchRow(
                label = "Stroke Color",
                selectedColorHex = fx.trimPath.colorHex,
                onSelectColor = { col ->
                    onUpdateCinematicFx(true) { it.copy(trimPath = it.trimPath.copy(colorHex = col)) }
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = fx.trimPath.dashed,
                    onClick = {
                        onUpdateCinematicFx(true) { it.copy(trimPath = it.trimPath.copy(dashed = !it.trimPath.dashed)) }
                    },
                    label = { Text("Dashed", style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticMint)
                )
                FilterChip(
                    selected = fx.trimPath.glowEnabled,
                    onClick = {
                        onUpdateCinematicFx(true) {
                            it.copy(trimPath = it.trimPath.copy(glowEnabled = !it.trimPath.glowEnabled))
                        }
                    },
                    label = { Text("Neon Glow", style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticMint)
                )
                FilterChip(
                    selected = fx.trimPath.behindText,
                    onClick = {
                        onUpdateCinematicFx(true) {
                            it.copy(trimPath = it.trimPath.copy(behindText = !it.trimPath.behindText))
                        }
                    },
                    label = { Text("Behind Text", style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticMint)
                )
            }
        }
    }
}

/**
 * Reusable collapsible Master Camera Shake card embedded inside `VIRTUAL 2D CAMERA`.
 */
@Composable
fun DeterministicCameraShakeCard(
    shake: DeterministicShakeConfig,
    currentTimeSec: Float,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onUpdateCameraShake: (Boolean, (DeterministicShakeConfig) -> DeterministicShakeConfig) -> Unit,
    onSetCameraShakeParam: (CinematicParam, Float) -> Unit,
    onAddCameraShakeKeyframe: (CinematicParam) -> Unit,
    onDeleteCameraShakeKeyframe: (CinematicParam, String) -> Unit,
    onApplyCameraShakePreset: (String) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(shake.enabled) }

    CinematicCollapsibleCard(
        title = "Master Camera Shake (Impact / Handheld)",
        subtitle = "Seed-locked smooth noise · Keyframeable Amp X/Y, Freq, Rot",
        icon = Icons.Rounded.Vibration,
        accent = KineticCoral,
        enabled = shake.enabled,
        expanded = expanded,
        testTagPrefix = "cam_shake",
        onToggleExpand = { expanded = !expanded },
        onToggleEnabled = { on ->
            onUpdateCameraShake(true) { it.copy(enabled = on) }
            if (on) expanded = true
        }
    ) {
        DeterministicShakeControls(
            shake = shake,
            easing = EasingType.SMOOTH_DECEL,
            customBezier = null,
            spring = null,
            evalTimeSec = currentTimeSec,
            accent = KineticCoral,
            impactPresetKey = "camera_impact_hit",
            handheldPresetKey = "camera_handheld_float",
            testTagPrefix = "camera_shake",
            onBeginEdit = onBeginEdit,
            onCommitEdit = onCommitEdit,
            onUpdateShake = onUpdateCameraShake,
            onSetParam = onSetCameraShakeParam,
            onAddKeyframe = onAddCameraShakeKeyframe,
            onDeleteKeyframe = onDeleteCameraShakeKeyframe,
            onApplyPreset = onApplyCameraShakePreset,
            onJumpToTime = onJumpToTime
        )
    }
}

@Composable
private fun DeterministicShakeControls(
    shake: DeterministicShakeConfig,
    easing: EasingType,
    customBezier: CubicBezierSpec?,
    spring: SpringSolverConfig?,
    evalTimeSec: Float,
    accent: Color,
    impactPresetKey: String,
    handheldPresetKey: String,
    testTagPrefix: String,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onUpdateShake: (Boolean, (DeterministicShakeConfig) -> DeterministicShakeConfig) -> Unit,
    onSetParam: (CinematicParam, Float) -> Unit,
    onAddKeyframe: (CinematicParam) -> Unit,
    onDeleteKeyframe: (CinematicParam, String) -> Unit,
    onApplyPreset: (String) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    fun eval(param: CinematicParam): Float = LayoutAndCameraSolver.evaluateScalarTrack(
        keyframes = shake.keyframesFor(param),
        easing = easing,
        timeSec = evalTimeSec,
        defaultValue = shake.baseValueFor(param),
        customBezier = customBezier,
        spring = spring
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CinematicQuickKeyButton(
            label = "Key Impact Hit",
            accent = accent,
            onClick = { onApplyPreset(impactPresetKey) },
            modifier = Modifier
                .weight(1f)
                .testTag("${testTagPrefix}_impact_btn")
        )
        CinematicQuickKeyButton(
            label = "Handheld Float",
            accent = KineticCyan,
            onClick = { onApplyPreset(handheldPresetKey) },
            modifier = Modifier
                .weight(1f)
                .testTag("${testTagPrefix}_handheld_btn")
        )
    }

    val ampX = eval(CinematicParam.SHAKE_AMP_X)
    KeyframeableCinematicSlider(
        label = "Amplitude X",
        param = CinematicParam.SHAKE_AMP_X,
        value = ampX,
        valueText = "${ampX.roundToInt()} px",
        valueRange = 0f..140f,
        keyframes = shake.keyframesFor(CinematicParam.SHAKE_AMP_X),
        accent = accent,
        onBeginEdit = onBeginEdit,
        onCommitEdit = onCommitEdit,
        onValueChange = { onSetParam(CinematicParam.SHAKE_AMP_X, it) },
        onAddKeyframe = { onAddKeyframe(CinematicParam.SHAKE_AMP_X) },
        onDeleteKeyframe = { onDeleteKeyframe(CinematicParam.SHAKE_AMP_X, it) },
        onJumpToTime = onJumpToTime
    )

    val ampY = eval(CinematicParam.SHAKE_AMP_Y)
    KeyframeableCinematicSlider(
        label = "Amplitude Y",
        param = CinematicParam.SHAKE_AMP_Y,
        value = ampY,
        valueText = "${ampY.roundToInt()} px",
        valueRange = 0f..140f,
        keyframes = shake.keyframesFor(CinematicParam.SHAKE_AMP_Y),
        accent = accent,
        onBeginEdit = onBeginEdit,
        onCommitEdit = onCommitEdit,
        onValueChange = { onSetParam(CinematicParam.SHAKE_AMP_Y, it) },
        onAddKeyframe = { onAddKeyframe(CinematicParam.SHAKE_AMP_Y) },
        onDeleteKeyframe = { onDeleteKeyframe(CinematicParam.SHAKE_AMP_Y, it) },
        onJumpToTime = onJumpToTime
    )

    val freq = eval(CinematicParam.SHAKE_FREQUENCY)
    KeyframeableCinematicSlider(
        label = "Frequency",
        param = CinematicParam.SHAKE_FREQUENCY,
        value = freq,
        valueText = String.format(Locale.US, "%.1f Hz", freq),
        valueRange = 0.5f..28f,
        keyframes = shake.keyframesFor(CinematicParam.SHAKE_FREQUENCY),
        accent = accent,
        onBeginEdit = onBeginEdit,
        onCommitEdit = onCommitEdit,
        onValueChange = { onSetParam(CinematicParam.SHAKE_FREQUENCY, it) },
        onAddKeyframe = { onAddKeyframe(CinematicParam.SHAKE_FREQUENCY) },
        onDeleteKeyframe = { onDeleteKeyframe(CinematicParam.SHAKE_FREQUENCY, it) },
        onJumpToTime = onJumpToTime
    )

    val rot = eval(CinematicParam.SHAKE_ROTATION)
    KeyframeableCinematicSlider(
        label = "Rotation Shake",
        param = CinematicParam.SHAKE_ROTATION,
        value = rot,
        valueText = String.format(Locale.US, "%.1f°", rot),
        valueRange = 0f..20f,
        keyframes = shake.keyframesFor(CinematicParam.SHAKE_ROTATION),
        accent = accent,
        onBeginEdit = onBeginEdit,
        onCommitEdit = onCommitEdit,
        onValueChange = { onSetParam(CinematicParam.SHAKE_ROTATION, it) },
        onAddKeyframe = { onAddKeyframe(CinematicParam.SHAKE_ROTATION) },
        onDeleteKeyframe = { onDeleteKeyframe(CinematicParam.SHAKE_ROTATION, it) },
        onJumpToTime = onJumpToTime
    )

    // Deterministic Seed stepper
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(StudioObsidian)
            .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Deterministic Seed #${shake.seed}",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            OutlinedButton(
                onClick = { onUpdateShake(true) { it.copy(seed = (it.seed - 1).coerceAtLeast(1)) } },
                modifier = Modifier.height(28.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("-", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
            OutlinedButton(
                onClick = { onUpdateShake(true) { it.copy(seed = it.seed + 1) } },
                modifier = Modifier.height(28.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("+", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
            }
            OutlinedButton(
                onClick = {
                    val nextSeed = ((shake.seed * 1103515245 + 12345) ushr 16) and 0x1FFF
                    onUpdateShake(true) { it.copy(seed = nextSeed.coerceAtLeast(1)) }
                },
                modifier = Modifier.height(28.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text("Roll", style = MaterialTheme.typography.labelSmall, color = accent)
            }
        }
    }
}

@Composable
private fun CinematicCollapsibleCard(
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
            .clip(RoundedCornerShape(9.dp))
            .background(StudioObsidian)
            .border(
                width = if (enabled) 1.dp else 0.5.dp,
                color = if (enabled) accent.copy(alpha = 0.65f) else StudioBorder,
                shape = RoundedCornerShape(9.dp)
            )
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .testTag("${testTagPrefix}_header"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(accent.copy(alpha = if (enabled) 0.22f else 0.10f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) accent else TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) TextPrimary else TextSecondary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggleEnabled,
                colors = cineSwitchColors(accent),
                modifier = Modifier.testTag("${testTagPrefix}_switch")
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
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)
                content()
            }
        }
    }
}

@Composable
private fun KeyframeableCinematicSlider(
    label: String,
    param: CinematicParam,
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
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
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
            Box(
                modifier = Modifier
                    .height(26.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (keyframes.isNotEmpty()) accent.copy(alpha = 0.22f) else StudioSurfaceHigh)
                    .border(
                        width = 0.6.dp,
                        color = if (keyframes.isNotEmpty()) accent else StudioBorder,
                        shape = RoundedCornerShape(6.dp)
                    )
                    .clickable(onClick = onAddKeyframe)
                    .padding(horizontal = 7.dp)
                    .testTag("kf_cine_${param.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Row(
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
                        text = if (keyframes.isEmpty()) "Key" else "${keyframes.size}◆",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (keyframes.isNotEmpty()) accent else TextSecondary
                    )
                }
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
                            .background(StudioSurfaceHigh)
                            .border(0.6.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(5.dp))
                            .clickable { onJumpToTime(kf.timeSec) }
                            .padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.2fs:%s",
                                kf.timeSec,
                                if (abs(kf.value) >= 10f) "${kf.value.roundToInt()}" else String.format(Locale.US, "%.1f", kf.value)
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Delete keyframe",
                            tint = KineticCoral,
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
private fun CinematicQuickKeyButton(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(34.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        shape = RoundedCornerShape(7.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoFixHigh,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun CinematicColorSwatchRow(
    label: String,
    selectedColorHex: Int,
    onSelectColor: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            CinematicAccentSwatches.forEach { hex ->
                val selected = selectedColorHex == hex
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (selected) 2.2.dp else 0.8.dp,
                            color = if (selected) KineticCyan else StudioBorder,
                            shape = CircleShape
                        )
                        .clickable { onSelectColor(hex) }
                )
            }
        }
    }
}

@Composable
private fun cineSwitchColors(accent: Color) = SwitchDefaults.colors(
    checkedThumbColor = StudioObsidian,
    checkedTrackColor = accent,
    uncheckedThumbColor = TextSecondary,
    uncheckedTrackColor = StudioSurfaceHigh
)
