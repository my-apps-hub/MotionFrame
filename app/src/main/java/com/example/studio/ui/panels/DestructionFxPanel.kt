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
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.FilterChip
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
import com.example.studio.model.DestructionFxConfig
import com.example.studio.model.DestructionParam
import com.example.studio.model.KineticBlock
import com.example.studio.model.LiquidDistortionMode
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
import kotlin.math.roundToInt

private val CrackSwatches = listOf(
    0xFF00E5FF.toInt(),
    0xFFFF5252.toInt(),
    0xFFFFB300.toInt(),
    0xFFFFFFFF.toInt(),
    0xFFE040FB.toInt(),
    0xFF69F0AE.toInt(),
    0xFF090B10.toInt()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DestructionFxSuiteCard(
    block: KineticBlock,
    currentTimeSec: Float,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onUpdateDestructionFx: (Boolean, (DestructionFxConfig) -> DestructionFxConfig) -> Unit,
    onSetDestructionParam: (DestructionParam, Float) -> Unit,
    onAddDestructionKeyframe: (DestructionParam) -> Unit,
    onDeleteDestructionKeyframe: (DestructionParam, String) -> Unit,
    onApplyQuickKeyframes: (String) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    val fx = block.destructionFx
    val activeCount = fx.activeCount()
    val effT = (currentTimeSec - block.followDelaySec).coerceAtLeast(0f)

    fun eval(param: DestructionParam): Float = LayoutAndCameraSolver.evaluateScalarTrack(
        keyframes = fx.keyframesFor(param),
        easing = block.easing,
        timeSec = effT,
        defaultValue = fx.baseValueFor(param),
        customBezier = block.customBezier
    )

    var expandShatter by rememberSaveable(block.id) { mutableStateOf(fx.shatter.enabled) }
    var expandSlice by rememberSaveable(block.id) { mutableStateOf(fx.multiSlice.enabled) }
    var expandDust by rememberSaveable(block.id) { mutableStateOf(fx.dust.enabled) }
    var expandGlitch by rememberSaveable(block.id) { mutableStateOf(fx.glitch.enabled) }
    var expandLiquid by rememberSaveable(block.id) { mutableStateOf(fx.liquid.enabled) }

    InspectorSectionCard(title = "DESTRUCTION, CRACKS & BREAKING FX SUITE") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "100% deterministic offscreen FX · Arabic-safe · Keyframeable",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                modifier = Modifier.weight(1f)
            )
            if (activeCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(KineticCoral.copy(alpha = 0.2f))
                        .border(0.6.dp, KineticCoral, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$activeCount ACTIVE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = KineticCoral
                    )
                }
            }
        }

        // =========================================================================
        // 1. VORONOI POLYGON SHATTER + PRE-BREAK SURFACE CRACKS
        // =========================================================================
        CollapsibleFxModuleCard(
            title = "Voronoi Shatter & Cracks",
            subtitle = "Polygonal shards · Radial shockwave · Surface fractures",
            icon = Icons.Rounded.BrokenImage,
            accent = KineticCoral,
            enabled = fx.shatter.enabled,
            expanded = expandShatter,
            testTagPrefix = "fx_shatter",
            onToggleExpand = { expandShatter = !expandShatter },
            onToggleEnabled = { on ->
                onUpdateDestructionFx(true) { it.copy(shatter = it.shatter.copy(enabled = on)) }
                if (on) expandShatter = true
            }
        ) {
            // Quick editable keyframe writers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FxQuickKeyButton(
                    label = "Key Crack→Shatter",
                    accent = KineticCoral,
                    onClick = { onApplyQuickKeyframes("crack_shatter") },
                    modifier = Modifier.weight(1f).testTag("btn_key_crack_shatter")
                )
                FxQuickKeyButton(
                    label = "Key Reassemble",
                    accent = KineticCyan,
                    onClick = { onApplyQuickKeyframes("reassemble") },
                    modifier = Modifier.weight(1f).testTag("btn_key_reassemble")
                )
            }

            // Impact Point readout & Reset (draggable crosshair on canvas!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(7.dp))
                    .background(KineticCoral.copy(alpha = 0.11f))
                    .border(0.5.dp, KineticCoral.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = null,
                        tint = KineticCoral,
                        modifier = Modifier.size(16.dp)
                    )
                    Column {
                        Text(
                            text = String.format(
                                Locale.US,
                                "Impact Point (%.2f, %.2f)",
                                fx.shatter.impactX,
                                fx.shatter.impactY
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "Drag red IMPACT crosshair directly on canvas",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
                Text(
                    text = "Center",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = KineticCyan,
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .clickable {
                            onUpdateDestructionFx(true) {
                                it.copy(shatter = it.shatter.copy(impactX = 0f, impactY = 0f))
                            }
                        }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }

            // Pre-Break Surface Cracks Controls
            Text(
                text = "PRE-BREAK SURFACE CRACKS",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = KineticCyan
            )
            KeyframeableDestructionSlider(
                label = "Crack Spread",
                param = DestructionParam.CRACK_SPREAD,
                value = eval(DestructionParam.CRACK_SPREAD),
                valueText = "${eval(DestructionParam.CRACK_SPREAD).roundToInt()}%",
                valueRange = 0f..100f,
                keyframes = fx.keyframesFor(DestructionParam.CRACK_SPREAD),
                accent = KineticCyan,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.CRACK_SPREAD, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.CRACK_SPREAD) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.CRACK_SPREAD, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Crack Width",
                param = DestructionParam.CRACK_WIDTH,
                value = eval(DestructionParam.CRACK_WIDTH),
                valueText = String.format(Locale.US, "%.1f px", eval(DestructionParam.CRACK_WIDTH)),
                valueRange = 0.5f..12f,
                keyframes = fx.keyframesFor(DestructionParam.CRACK_WIDTH),
                accent = KineticCyan,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.CRACK_WIDTH, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.CRACK_WIDTH) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.CRACK_WIDTH, it) },
                onJumpToTime = onJumpToTime
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CrackSwatches.forEach { hex ->
                        val selected = fx.shatter.crackColorHex == hex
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
                                    onUpdateDestructionFx(true) {
                                        it.copy(shatter = it.shatter.copy(crackColorHex = hex))
                                    }
                                }
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Glow", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    Switch(
                        checked = fx.shatter.crackGlowEnabled,
                        onCheckedChange = { g ->
                            onUpdateDestructionFx(true) {
                                it.copy(shatter = it.shatter.copy(crackGlowEnabled = g))
                            }
                        },
                        colors = fxSwitchColors(KineticCyan)
                    )
                }
            }

            // Voronoi Shatter Physics Controls
            Text(
                text = "VORONOI SHATTER PHYSICS (REVERSIBLE)",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = KineticCoral
            )
            KeyframeableDestructionSlider(
                label = "Shatter Progress",
                param = DestructionParam.SHATTER_PROGRESS,
                value = eval(DestructionParam.SHATTER_PROGRESS),
                valueText = "${eval(DestructionParam.SHATTER_PROGRESS).roundToInt()}%",
                valueRange = 0f..100f,
                keyframes = fx.keyframesFor(DestructionParam.SHATTER_PROGRESS),
                accent = KineticCoral,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SHATTER_PROGRESS, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SHATTER_PROGRESS) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SHATTER_PROGRESS, it) },
                onJumpToTime = onJumpToTime
            )
            StudioSliderRow(
                label = "Shard Count",
                valueText = "${fx.shatter.shardCount} shards",
                value = fx.shatter.shardCount.toFloat(),
                valueRange = 4f..80f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateDestructionFx(false) { it.copy(shatter = it.shatter.copy(shardCount = v.roundToInt().coerceIn(4, 80))) }
                },
                onValueChangeFinished = onCommitEdit
            )
            KeyframeableDestructionSlider(
                label = "Explosion Force",
                param = DestructionParam.SHATTER_FORCE,
                value = eval(DestructionParam.SHATTER_FORCE),
                valueText = "${eval(DestructionParam.SHATTER_FORCE).roundToInt()} px/s",
                valueRange = 50f..1400f,
                keyframes = fx.keyframesFor(DestructionParam.SHATTER_FORCE),
                accent = KineticCoral,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SHATTER_FORCE, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SHATTER_FORCE) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SHATTER_FORCE, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Gravity",
                param = DestructionParam.SHATTER_GRAVITY,
                value = eval(DestructionParam.SHATTER_GRAVITY),
                valueText = "${eval(DestructionParam.SHATTER_GRAVITY).roundToInt()}",
                valueRange = -600f..1800f,
                keyframes = fx.keyframesFor(DestructionParam.SHATTER_GRAVITY),
                accent = KineticCoral,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SHATTER_GRAVITY, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SHATTER_GRAVITY) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SHATTER_GRAVITY, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Spin / Torque",
                param = DestructionParam.SHATTER_SPIN,
                value = eval(DestructionParam.SHATTER_SPIN),
                valueText = "${eval(DestructionParam.SHATTER_SPIN).roundToInt()}°",
                valueRange = 0f..900f,
                keyframes = fx.keyframesFor(DestructionParam.SHATTER_SPIN),
                accent = KineticCoral,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SHATTER_SPIN, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SHATTER_SPIN) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SHATTER_SPIN, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Z-Scatter Scale",
                param = DestructionParam.SHATTER_Z_SCATTER,
                value = eval(DestructionParam.SHATTER_Z_SCATTER),
                valueText = String.format(Locale.US, "%.2fx", eval(DestructionParam.SHATTER_Z_SCATTER)),
                valueRange = 0f..1.5f,
                keyframes = fx.keyframesFor(DestructionParam.SHATTER_Z_SCATTER),
                accent = KineticCoral,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SHATTER_Z_SCATTER, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SHATTER_Z_SCATTER) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SHATTER_Z_SCATTER, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Shockwave Falloff",
                param = DestructionParam.SHATTER_SHOCKWAVE_RADIUS,
                value = eval(DestructionParam.SHATTER_SHOCKWAVE_RADIUS),
                valueText = String.format(Locale.US, "%.2f", eval(DestructionParam.SHATTER_SHOCKWAVE_RADIUS)),
                valueRange = 0.15f..2.0f,
                keyframes = fx.keyframesFor(DestructionParam.SHATTER_SHOCKWAVE_RADIUS),
                accent = KineticCoral,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SHATTER_SHOCKWAVE_RADIUS, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SHATTER_SHOCKWAVE_RADIUS) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SHATTER_SHOCKWAVE_RADIUS, it) },
                onJumpToTime = onJumpToTime
            )
            SeedControlRow(
                seed = fx.shatter.seed,
                accent = KineticCoral,
                onChangeSeed = { next ->
                    onUpdateDestructionFx(true) { it.copy(shatter = it.shatter.copy(seed = next)) }
                }
            )
        }

        // =========================================================================
        // 2. MULTI-SLICE / STRIPS CUT
        // =========================================================================
        CollapsibleFxModuleCard(
            title = "Multi-Slice / Strips Cut",
            subtitle = "2–24 angled strips · Alternating slide · Skew & falloff",
            icon = Icons.Rounded.ContentCut,
            accent = KineticAmber,
            enabled = fx.multiSlice.enabled,
            expanded = expandSlice,
            testTagPrefix = "fx_slice",
            onToggleExpand = { expandSlice = !expandSlice },
            onToggleEnabled = { on ->
                onUpdateDestructionFx(true) { it.copy(multiSlice = it.multiSlice.copy(enabled = on)) }
                if (on) expandSlice = true
            }
        ) {
            FxQuickKeyButton(
                label = "Key Multi-Slice Split @ Playhead",
                accent = KineticAmber,
                onClick = { onApplyQuickKeyframes("multi_slice") },
                modifier = Modifier.fillMaxWidth().testTag("btn_key_multi_slice")
            )
            StudioSliderRow(
                label = "Strip Count",
                valueText = "${fx.multiSlice.stripCount} strips",
                value = fx.multiSlice.stripCount.toFloat(),
                valueRange = 2f..24f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateDestructionFx(false) { it.copy(multiSlice = it.multiSlice.copy(stripCount = v.roundToInt().coerceIn(2, 24))) }
                },
                onValueChangeFinished = onCommitEdit
            )
            KeyframeableDestructionSlider(
                label = "Cut Angle",
                param = DestructionParam.SLICE_ANGLE,
                value = eval(DestructionParam.SLICE_ANGLE),
                valueText = "${eval(DestructionParam.SLICE_ANGLE).roundToInt()}°",
                valueRange = 0f..360f,
                keyframes = fx.keyframesFor(DestructionParam.SLICE_ANGLE),
                accent = KineticAmber,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SLICE_ANGLE, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SLICE_ANGLE) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SLICE_ANGLE, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Split Gap",
                param = DestructionParam.SLICE_GAP,
                value = eval(DestructionParam.SLICE_GAP),
                valueText = "${eval(DestructionParam.SLICE_GAP).roundToInt()} px",
                valueRange = 0f..180f,
                keyframes = fx.keyframesFor(DestructionParam.SLICE_GAP),
                accent = KineticAmber,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SLICE_GAP, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SLICE_GAP) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SLICE_GAP, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Alternate Slide",
                param = DestructionParam.SLICE_ALTERNATE_SLIDE,
                value = eval(DestructionParam.SLICE_ALTERNATE_SLIDE),
                valueText = "${eval(DestructionParam.SLICE_ALTERNATE_SLIDE).roundToInt()} px",
                valueRange = -320f..320f,
                keyframes = fx.keyframesFor(DestructionParam.SLICE_ALTERNATE_SLIDE),
                accent = KineticAmber,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SLICE_ALTERNATE_SLIDE, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SLICE_ALTERNATE_SLIDE) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SLICE_ALTERNATE_SLIDE, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Stagger Skew",
                param = DestructionParam.SLICE_STAGGER_SKEW,
                value = eval(DestructionParam.SLICE_STAGGER_SKEW),
                valueText = "${eval(DestructionParam.SLICE_STAGGER_SKEW).roundToInt()}°",
                valueRange = -45f..45f,
                keyframes = fx.keyframesFor(DestructionParam.SLICE_STAGGER_SKEW),
                accent = KineticAmber,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SLICE_STAGGER_SKEW, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SLICE_STAGGER_SKEW) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SLICE_STAGGER_SKEW, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Strip Opacity Falloff",
                param = DestructionParam.SLICE_OPACITY_FALLOFF,
                value = eval(DestructionParam.SLICE_OPACITY_FALLOFF),
                valueText = "${eval(DestructionParam.SLICE_OPACITY_FALLOFF).roundToInt()}%",
                valueRange = 0f..100f,
                keyframes = fx.keyframesFor(DestructionParam.SLICE_OPACITY_FALLOFF),
                accent = KineticAmber,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.SLICE_OPACITY_FALLOFF, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.SLICE_OPACITY_FALLOFF) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.SLICE_OPACITY_FALLOFF, it) },
                onJumpToTime = onJumpToTime
            )
        }

        // =========================================================================
        // 3. DUST / ASH PARTICLE DISINTEGRATION
        // =========================================================================
        CollapsibleFxModuleCard(
            title = "Dust / Ash Disintegration",
            subtitle = "Directional pixel-sampled ash particles · Wind & curl",
            icon = Icons.Rounded.Grain,
            accent = KineticMint,
            enabled = fx.dust.enabled,
            expanded = expandDust,
            testTagPrefix = "fx_dust",
            onToggleExpand = { expandDust = !expandDust },
            onToggleEnabled = { on ->
                onUpdateDestructionFx(true) { it.copy(dust = it.dust.copy(enabled = on)) }
                if (on) expandDust = true
            }
        ) {
            FxQuickKeyButton(
                label = "Key Dust Dissolve (0→100%) @ Playhead",
                accent = KineticMint,
                onClick = { onApplyQuickKeyframes("dust_dissolve") },
                modifier = Modifier.fillMaxWidth().testTag("btn_key_dust_dissolve")
            )
            KeyframeableDestructionSlider(
                label = "Dissolve Progress",
                param = DestructionParam.DUST_PROGRESS,
                value = eval(DestructionParam.DUST_PROGRESS),
                valueText = "${eval(DestructionParam.DUST_PROGRESS).roundToInt()}%",
                valueRange = 0f..100f,
                keyframes = fx.keyframesFor(DestructionParam.DUST_PROGRESS),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.DUST_PROGRESS, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.DUST_PROGRESS) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.DUST_PROGRESS, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Wipe Angle",
                param = DestructionParam.DUST_WIPE_ANGLE,
                value = eval(DestructionParam.DUST_WIPE_ANGLE),
                valueText = "${eval(DestructionParam.DUST_WIPE_ANGLE).roundToInt()}°",
                valueRange = 0f..360f,
                keyframes = fx.keyframesFor(DestructionParam.DUST_WIPE_ANGLE),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.DUST_WIPE_ANGLE, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.DUST_WIPE_ANGLE) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.DUST_WIPE_ANGLE, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Edge Softness",
                param = DestructionParam.DUST_EDGE_SOFTNESS,
                value = eval(DestructionParam.DUST_EDGE_SOFTNESS),
                valueText = "${(eval(DestructionParam.DUST_EDGE_SOFTNESS) * 100f).roundToInt()}%",
                valueRange = 0.05f..0.85f,
                keyframes = fx.keyframesFor(DestructionParam.DUST_EDGE_SOFTNESS),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.DUST_EDGE_SOFTNESS, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.DUST_EDGE_SOFTNESS) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.DUST_EDGE_SOFTNESS, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Wind Force",
                param = DestructionParam.DUST_WIND_FORCE,
                value = eval(DestructionParam.DUST_WIND_FORCE),
                valueText = "${eval(DestructionParam.DUST_WIND_FORCE).roundToInt()} px",
                valueRange = 0f..600f,
                keyframes = fx.keyframesFor(DestructionParam.DUST_WIND_FORCE),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.DUST_WIND_FORCE, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.DUST_WIND_FORCE) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.DUST_WIND_FORCE, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Turbulence",
                param = DestructionParam.DUST_TURBULENCE,
                value = eval(DestructionParam.DUST_TURBULENCE),
                valueText = "${eval(DestructionParam.DUST_TURBULENCE).roundToInt()}",
                valueRange = 0f..180f,
                keyframes = fx.keyframesFor(DestructionParam.DUST_TURBULENCE),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.DUST_TURBULENCE, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.DUST_TURBULENCE) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.DUST_TURBULENCE, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Particle Size",
                param = DestructionParam.DUST_PARTICLE_SIZE,
                value = eval(DestructionParam.DUST_PARTICLE_SIZE),
                valueText = String.format(Locale.US, "%.1f px", eval(DestructionParam.DUST_PARTICLE_SIZE)),
                valueRange = 1.2f..10f,
                keyframes = fx.keyframesFor(DestructionParam.DUST_PARTICLE_SIZE),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.DUST_PARTICLE_SIZE, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.DUST_PARTICLE_SIZE) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.DUST_PARTICLE_SIZE, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Gravity",
                param = DestructionParam.DUST_GRAVITY,
                value = eval(DestructionParam.DUST_GRAVITY),
                valueText = "${eval(DestructionParam.DUST_GRAVITY).roundToInt()}",
                valueRange = -400f..600f,
                keyframes = fx.keyframesFor(DestructionParam.DUST_GRAVITY),
                accent = KineticMint,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.DUST_GRAVITY, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.DUST_GRAVITY) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.DUST_GRAVITY, it) },
                onJumpToTime = onJumpToTime
            )
            SeedControlRow(
                seed = fx.dust.seed,
                accent = KineticMint,
                onChangeSeed = { next ->
                    onUpdateDestructionFx(true) { it.copy(dust = it.dust.copy(seed = next)) }
                }
            )
        }

        // =========================================================================
        // 4. PRO GLITCH, RGB SPLIT & SCANLINE TEAR
        // =========================================================================
        CollapsibleFxModuleCard(
            title = "Pro Glitch, RGB Split & Tear",
            subtitle = "Chromatic aberration · Stepped scanline tear · Block displace",
            icon = Icons.Rounded.FlashOn,
            accent = KineticViolet,
            enabled = fx.glitch.enabled,
            expanded = expandGlitch,
            testTagPrefix = "fx_glitch",
            onToggleExpand = { expandGlitch = !expandGlitch },
            onToggleEnabled = { on ->
                onUpdateDestructionFx(true) { it.copy(glitch = it.glitch.copy(enabled = on)) }
                if (on) expandGlitch = true
            }
        ) {
            FxQuickKeyButton(
                label = "Key Glitch Burst @ Playhead",
                accent = KineticViolet,
                onClick = { onApplyQuickKeyframes("glitch_burst") },
                modifier = Modifier.fillMaxWidth().testTag("btn_key_glitch_burst")
            )
            KeyframeableDestructionSlider(
                label = "RGB Chromatic X",
                param = DestructionParam.GLITCH_RGB_X,
                value = eval(DestructionParam.GLITCH_RGB_X),
                valueText = "${eval(DestructionParam.GLITCH_RGB_X).roundToInt()} px",
                valueRange = -48f..48f,
                keyframes = fx.keyframesFor(DestructionParam.GLITCH_RGB_X),
                accent = KineticViolet,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.GLITCH_RGB_X, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.GLITCH_RGB_X) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.GLITCH_RGB_X, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "RGB Chromatic Y",
                param = DestructionParam.GLITCH_RGB_Y,
                value = eval(DestructionParam.GLITCH_RGB_Y),
                valueText = "${eval(DestructionParam.GLITCH_RGB_Y).roundToInt()} px",
                valueRange = -32f..32f,
                keyframes = fx.keyframesFor(DestructionParam.GLITCH_RGB_Y),
                accent = KineticViolet,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.GLITCH_RGB_Y, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.GLITCH_RGB_Y) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.GLITCH_RGB_Y, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Horizontal Tear Intensity",
                param = DestructionParam.GLITCH_TEAR_INTENSITY,
                value = eval(DestructionParam.GLITCH_TEAR_INTENSITY),
                valueText = "${eval(DestructionParam.GLITCH_TEAR_INTENSITY).roundToInt()}%",
                valueRange = 0f..100f,
                keyframes = fx.keyframesFor(DestructionParam.GLITCH_TEAR_INTENSITY),
                accent = KineticViolet,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.GLITCH_TEAR_INTENSITY, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.GLITCH_TEAR_INTENSITY) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.GLITCH_TEAR_INTENSITY, it) },
                onJumpToTime = onJumpToTime
            )
            StudioSliderRow(
                label = "Glitch Step FPS",
                valueText = "${fx.glitch.glitchFps} fps",
                value = fx.glitch.glitchFps.toFloat(),
                valueRange = 4f..60f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateDestructionFx(false) { it.copy(glitch = it.glitch.copy(glitchFps = v.roundToInt().coerceIn(4, 60))) }
                },
                onValueChangeFinished = onCommitEdit
            )
            KeyframeableDestructionSlider(
                label = "Block Displacement",
                param = DestructionParam.GLITCH_BLOCK_DISPLACEMENT,
                value = eval(DestructionParam.GLITCH_BLOCK_DISPLACEMENT),
                valueText = "${eval(DestructionParam.GLITCH_BLOCK_DISPLACEMENT).roundToInt()}%",
                valueRange = 0f..100f,
                keyframes = fx.keyframesFor(DestructionParam.GLITCH_BLOCK_DISPLACEMENT),
                accent = KineticViolet,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.GLITCH_BLOCK_DISPLACEMENT, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.GLITCH_BLOCK_DISPLACEMENT) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.GLITCH_BLOCK_DISPLACEMENT, it) },
                onJumpToTime = onJumpToTime
            )
            SeedControlRow(
                seed = fx.glitch.seed,
                accent = KineticViolet,
                onChangeSeed = { next ->
                    onUpdateDestructionFx(true) { it.copy(glitch = it.glitch.copy(seed = next)) }
                }
            )
        }

        // =========================================================================
        // 5. LIQUID / WAVE / MELT DISTORTION
        // =========================================================================
        CollapsibleFxModuleCard(
            title = "Liquid / Wave / Melt",
            subtitle = "Wave ripple warp · Seeded vertical melt & viscous drips",
            icon = Icons.Rounded.WaterDrop,
            accent = KineticCyan,
            enabled = fx.liquid.enabled,
            expanded = expandLiquid,
            testTagPrefix = "fx_liquid",
            onToggleExpand = { expandLiquid = !expandLiquid },
            onToggleEnabled = { on ->
                onUpdateDestructionFx(true) { it.copy(liquid = it.liquid.copy(enabled = on)) }
                if (on) expandLiquid = true
            }
        ) {
            FxQuickKeyButton(
                label = "Key Liquid Warp @ Playhead",
                accent = KineticCyan,
                onClick = { onApplyQuickKeyframes("liquid_wave") },
                modifier = Modifier.fillMaxWidth().testTag("btn_key_liquid_wave")
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LiquidDistortionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = fx.liquid.mode == mode,
                        onClick = {
                            onUpdateDestructionFx(true) { it.copy(liquid = it.liquid.copy(mode = mode)) }
                        },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                        colors = studioChipColors(KineticCyan)
                    )
                }
            }
            KeyframeableDestructionSlider(
                label = "Amplitude",
                param = DestructionParam.LIQUID_AMPLITUDE,
                value = eval(DestructionParam.LIQUID_AMPLITUDE),
                valueText = "${eval(DestructionParam.LIQUID_AMPLITUDE).roundToInt()} px",
                valueRange = 0f..80f,
                keyframes = fx.keyframesFor(DestructionParam.LIQUID_AMPLITUDE),
                accent = KineticCyan,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.LIQUID_AMPLITUDE, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.LIQUID_AMPLITUDE) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.LIQUID_AMPLITUDE, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Frequency",
                param = DestructionParam.LIQUID_FREQUENCY,
                value = eval(DestructionParam.LIQUID_FREQUENCY),
                valueText = String.format(Locale.US, "%.1f Hz", eval(DestructionParam.LIQUID_FREQUENCY)),
                valueRange = 0.3f..10f,
                keyframes = fx.keyframesFor(DestructionParam.LIQUID_FREQUENCY),
                accent = KineticCyan,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.LIQUID_FREQUENCY, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.LIQUID_FREQUENCY) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.LIQUID_FREQUENCY, it) },
                onJumpToTime = onJumpToTime
            )
            KeyframeableDestructionSlider(
                label = "Phase",
                param = DestructionParam.LIQUID_PHASE,
                value = eval(DestructionParam.LIQUID_PHASE),
                valueText = "${eval(DestructionParam.LIQUID_PHASE).roundToInt()}°",
                valueRange = 0f..720f,
                keyframes = fx.keyframesFor(DestructionParam.LIQUID_PHASE),
                accent = KineticCyan,
                onBeginEdit = onBeginEdit,
                onCommitEdit = onCommitEdit,
                onValueChange = { onSetDestructionParam(DestructionParam.LIQUID_PHASE, it) },
                onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.LIQUID_PHASE) },
                onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.LIQUID_PHASE, it) },
                onJumpToTime = onJumpToTime
            )
            if (fx.liquid.mode == LiquidDistortionMode.VERTICAL_MELT) {
                KeyframeableDestructionSlider(
                    label = "Drip Progress",
                    param = DestructionParam.LIQUID_DRIP_PROGRESS,
                    value = eval(DestructionParam.LIQUID_DRIP_PROGRESS),
                    valueText = "${eval(DestructionParam.LIQUID_DRIP_PROGRESS).roundToInt()}%",
                    valueRange = 0f..100f,
                    keyframes = fx.keyframesFor(DestructionParam.LIQUID_DRIP_PROGRESS),
                    accent = KineticCyan,
                    onBeginEdit = onBeginEdit,
                    onCommitEdit = onCommitEdit,
                    onValueChange = { onSetDestructionParam(DestructionParam.LIQUID_DRIP_PROGRESS, it) },
                    onAddKeyframe = { onAddDestructionKeyframe(DestructionParam.LIQUID_DRIP_PROGRESS) },
                    onDeleteKeyframe = { onDeleteDestructionKeyframe(DestructionParam.LIQUID_DRIP_PROGRESS, it) },
                    onJumpToTime = onJumpToTime
                )
            }
            SeedControlRow(
                seed = fx.liquid.seed,
                accent = KineticCyan,
                onChangeSeed = { next ->
                    onUpdateDestructionFx(true) { it.copy(liquid = it.liquid.copy(seed = next)) }
                }
            )
        }
    }
}

@Composable
private fun CollapsibleFxModuleCard(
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
                    .background(if (enabled) accent.copy(alpha = 0.2f) else StudioSurfaceHigh),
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
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (enabled) accent else TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggleEnabled,
                colors = fxSwitchColors(accent),
                modifier = Modifier.testTag("${testTagPrefix}_switch")
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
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
private fun KeyframeableDestructionSlider(
    label: String,
    param: DestructionParam,
    value: Float,
    valueText: String,
    valueRange: ClosedFloatingPointRange<Float>,
    keyframes: List<com.example.studio.model.ScalarKeyframe>,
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
private fun SeedControlRow(
    seed: Int,
    accent: Color,
    onChangeSeed: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(7.dp))
            .background(StudioSurfaceHigh)
            .border(0.5.dp, StudioBorder, RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Deterministic Seed: #$seed",
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "-1",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(StudioObsidian)
                    .clickable { onChangeSeed((seed - 1).coerceAtLeast(1)) }
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
            Text(
                text = "+1",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = TextPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(StudioObsidian)
                    .clickable { onChangeSeed(seed + 1) }
                    .padding(horizontal = 7.dp, vertical = 3.dp)
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(accent.copy(alpha = 0.2f))
                    .clickable {
                        val next = ((seed * 1103515245 + 12345) ushr 16) and 0x1FFF
                        onChangeSeed(next.coerceAtLeast(1))
                    }
                    .padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Casino,
                    contentDescription = "Randomize seed",
                    tint = accent,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Roll",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
        }
    }
}

@Composable
private fun FxQuickKeyButton(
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
private fun fxSwitchColors(accent: Color) = SwitchDefaults.colors(
    checkedThumbColor = StudioObsidian,
    checkedTrackColor = accent,
    uncheckedThumbColor = TextMuted,
    uncheckedTrackColor = StudioSurfaceHigh
)
