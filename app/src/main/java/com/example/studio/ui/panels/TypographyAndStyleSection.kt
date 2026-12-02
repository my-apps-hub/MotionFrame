package com.example.studio.ui.panels

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.data.FontPairingPreset
import com.example.studio.data.TextStylePreset
import com.example.studio.data.VisualPresetsLibrary
import com.example.studio.engine.CustomFontManager
import com.example.studio.engine.LayoutAndCameraSolver
import com.example.studio.model.CustomFontEntry
import com.example.studio.model.FontCategory
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticFont
import com.example.studio.model.KineticProject
import com.example.studio.model.ScalarKeyframe
import com.example.studio.model.TextFillMode
import com.example.studio.model.TextStyleConfig
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.KineticViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.SwatchColors
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.kineticFontFamily
import java.util.Locale
import kotlin.math.roundToInt

private val ExtendedStyleSwatches = listOf(
    0xFFFFFFFF.toInt(),
    0xFF0A0D14.toInt(),
    0xFF00E5FF.toInt(),
    0xFFFFD670.toInt(),
    0xFFFFB300.toInt(),
    0xFFFF5252.toInt(),
    0xFFD90429.toInt(),
    0xFFD9FF00.toInt(),
    0xFF00E676.toInt(),
    0xFF7C4DFF.toInt(),
    0xFFF4EBD9.toInt(),
    0xFF94A3B8.toInt()
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CuratedFontCatalogCard(
    block: KineticBlock,
    project: KineticProject,
    fontManager: CustomFontManager,
    onSelectBuiltInFont: (KineticFont) -> Unit,
    onSelectCustomFont: (String) -> Unit,
    onUploadCustomFont: () -> Unit,
    onRemoveCustomFont: (CustomFontEntry) -> Unit,
    onApplyFontPairing: (FontPairingPreset, Boolean) -> Unit
) {
    var selectedCategoryIdx by rememberSaveable {
        mutableIntStateOf(if (project.isRtl) 0 else 2)
    }
    var showPairings by rememberSaveable { mutableStateOf(false) }

    val categories = FontCategory.entries
    val activeCategory = categories[selectedCategoryIdx.coerceIn(0, categories.lastIndex)]
    val categoryFonts = KineticFont.entries.filter { it.category == activeCategory }

    InspectorSectionCard(title = "FONT CATALOG & PAIRINGS (21+ FONTS)") {
        // Category Tabs + Pairings Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            categories.forEachIndexed { idx, cat ->
                val active = !showPairings && selectedCategoryIdx == idx
                FilterChip(
                    selected = active,
                    onClick = {
                        showPairings = false
                        selectedCategoryIdx = idx
                    },
                    label = {
                        Text(cat.shortLabel, style = MaterialTheme.typography.labelSmall)
                    },
                    colors = studioChipColors(KineticCyan),
                    modifier = Modifier.testTag("font_cat_${cat.name}")
                )
            }
            FilterChip(
                selected = showPairings,
                onClick = { showPairings = !showPairings },
                label = {
                    Text("Pairings", style = MaterialTheme.typography.labelSmall)
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                },
                colors = studioChipColors(KineticAmber),
                modifier = Modifier.testTag("font_pairings_toggle")
            )
        }

        if (showPairings) {
            Text(
                text = "1-click Title + Subtitle font pairings (harmonious weight & size ratio):",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                VisualPresetsLibrary.fontPairings.forEach { pairing ->
                    FontPairingRow(
                        pairing = pairing,
                        onApplyPair = { onApplyFontPairing(pairing, false) },
                        onApplyAll = { onApplyFontPairing(pairing, true) }
                    )
                }
            }
        } else {
            // 2-column live visual font preview grid
            val rows = categoryFonts.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pair.forEach { font ->
                            val isSelected = block.customFontFamily == null && block.font == font
                            FontPreviewTile(
                                font = font,
                                selected = isSelected,
                                onClick = { onSelectBuiltInFont(font) },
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

        HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

        // Custom Font Uploader (.ttf / .otf / .woff2)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Custom Fonts (${project.customFonts.size})",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            OutlinedButton(
                onClick = onUploadCustomFont,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(32.dp)
                    .testTag("upload_custom_font_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.UploadFile,
                    contentDescription = null,
                    tint = KineticCyan,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "+ Upload .ttf/.otf",
                    style = MaterialTheme.typography.labelSmall,
                    color = KineticCyan
                )
            }
        }

        if (project.customFonts.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                project.customFonts.forEach { entry ->
                    val selected = block.customFontFamily.equals(entry.familyName, ignoreCase = true)
                    val previewFamily = fontManager.getComposeFontFamily(entry.familyName)
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectCustomFont(entry.familyName) },
                        label = {
                            Text(
                                text = entry.familyName,
                                fontFamily = previewFamily,
                                maxLines = 1
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove font ${entry.familyName}",
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { onRemoveCustomFont(entry) }
                            )
                        },
                        colors = studioChipColors(KineticAmber),
                        modifier = Modifier.testTag("custom_font_${entry.id}")
                    )
                }
            }
        }
    }
}

@Composable
private fun FontPreviewTile(
    font: KineticFont,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) KineticCyan.copy(alpha = 0.14f) else StudioSurfaceHigh)
            .border(
                width = if (selected) 1.2.dp else 0.5.dp,
                color = if (selected) KineticCyan else StudioBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp)
            .testTag("font_${font.name}"),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = font.samplePreview,
            fontFamily = kineticFontFamily(font),
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = if (selected) KineticCyan else TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = font.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) KineticCyan.copy(alpha = 0.9f) else TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FontPairingRow(
    pairing: FontPairingPreset,
    onApplyPair: () -> Unit,
    onApplyAll: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(StudioSurfaceHigh)
            .border(0.5.dp, StudioBorder, RoundedCornerShape(8.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pairing.name,
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pairing.titleFont.samplePreview,
                        fontFamily = kineticFontFamily(pairing.titleFont),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = KineticAmber,
                        maxLines = 1
                    )
                    Text(
                        text = "+",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Text(
                        text = pairing.subFont.samplePreview,
                        fontFamily = kineticFontFamily(pairing.subFont),
                        fontSize = 11.sp,
                        color = TextSecondary,
                        maxLines = 1
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CompactActionPill(
                    label = "Pair",
                    accent = KineticCyan,
                    onClick = onApplyPair,
                    testTag = "apply_pair_${pairing.id}"
                )
                CompactActionPill(
                    label = "All",
                    accent = KineticAmber,
                    onClick = onApplyAll,
                    testTag = "apply_pair_all_${pairing.id}"
                )
            }
        }
    }
}

@Composable
fun TextStylePresetsGridCard(
    activePresetId: String?,
    onApplyPreset: (TextStylePreset) -> Unit
) {
    InspectorSectionCard(title = "TEXT STYLE PRESETS (12 STYLES)") {
        val rows = VisualPresetsLibrary.textStylePresets.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pair.forEach { preset ->
                        val isSelected = activePresetId == preset.id
                        TextStylePresetTile(
                            preset = preset,
                            selected = isSelected,
                            onClick = { onApplyPreset(preset) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun TextStylePresetTile(
    preset: TextStylePreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val st = preset.style
    val previewBrush = when (st.fillMode) {
        TextFillMode.LINEAR_GRADIENT,
        TextFillMode.RADIAL_GRADIENT,
        TextFillMode.METALLIC_TEXTURE -> Brush.horizontalGradient(
            listOfNotNull(
                Color(st.gradientStartHex),
                st.gradientMidHex?.let { Color(it) },
                Color(st.gradientEndHex)
            )
        )
        else -> null
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(preset.previewBgHex))
            .border(
                width = if (selected) 1.5.dp else 0.7.dp,
                color = if (selected) KineticCyan else StudioBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 7.dp)
            .testTag("text_style_preset_${preset.id}"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .then(
                        if (st.badgeEnabled) {
                            Modifier
                                .background(Color(st.badgeColorHex).copy(alpha = st.badgeOpacity))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        } else {
                            Modifier.padding(vertical = 2.dp)
                        }
                    )
            ) {
                val sampleTextColor = if (st.fillOpacity <= 0.1f && st.strokeEnabled) {
                    Color(st.strokeColorHex)
                } else {
                    Color(preset.primaryColorHex)
                }
                Text(
                    text = if (st.fillOpacity <= 0.1f) "Aa ○" else "Aa",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Black,
                        brush = previewBrush
                    ),
                    color = if (previewBrush == null) sampleTextColor else Color.Unspecified
                )
            }
            Text(
                text = preset.badgeTag,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                color = if (selected) KineticCyan else TextMuted
            )
        }
        Text(
            text = preset.name,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (preset.previewBgHex == 0xFFF3EFE6.toInt()) Color(0xFF18191C) else TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RichTextAppearanceCard(
    block: KineticBlock,
    currentTimeSec: Float,
    onBeginEdit: () -> Unit,
    onCommitEdit: () -> Unit,
    onUpdateBlockColor: (Int) -> Unit,
    onUpdateStyle: (Boolean, (TextStyleConfig) -> TextStyleConfig) -> Unit,
    onAddGradAngleKf: () -> Unit,
    onDeleteGradAngleKf: (String) -> Unit,
    onAddGradOffsetKf: () -> Unit,
    onDeleteGradOffsetKf: (String) -> Unit,
    onAddBadgeWipeKf: () -> Unit,
    onDeleteBadgeWipeKf: (String) -> Unit,
    onJumpToTime: (Float) -> Unit
) {
    val st = block.style
    val effTime = (currentTimeSec - block.followDelaySec).coerceAtLeast(0f)
    val evalGradAngle = LayoutAndCameraSolver.evaluateScalarTrack(
        st.gradientAngleKeyframes, block.easing, effTime, st.gradientAngleDeg
    )
    val evalGradOffset = LayoutAndCameraSolver.evaluateScalarTrack(
        st.gradientOffsetKeyframes, block.easing, effTime, st.gradientOffset
    )
    val evalBadgeWipe = LayoutAndCameraSolver.evaluateScalarTrack(
        st.badgeWipeKeyframes, block.easing, effTime, st.badgeWipeWidth
    )

    InspectorSectionCard(title = "RICH TEXT APPEARANCE & FX") {
        // 1. Fill Modes
        Text("Fill Mode", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            TextFillMode.entries.forEach { mode ->
                FilterChip(
                    selected = st.fillMode == mode,
                    onClick = { onUpdateStyle(true) { it.copy(fillMode = mode, appliedPresetId = null) } },
                    label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                    colors = studioChipColors(KineticCyan),
                    modifier = Modifier.testTag("fill_mode_${mode.name}")
                )
            }
        }

        // Independent Fill Opacity (0% - 100%)
        StudioSliderRow(
            label = "Fill Opacity (Hollow ↔ Solid)",
            valueText = "${(st.fillOpacity * 100).roundToInt()}%",
            value = st.fillOpacity,
            valueRange = 0f..1f,
            onValueChange = { v ->
                onBeginEdit()
                onUpdateStyle(false) { it.copy(fillOpacity = v, appliedPresetId = null) }
            },
            onValueChangeFinished = onCommitEdit
        )

        // Primary Fill Color OR Gradient Stops
        if (st.fillMode == TextFillMode.SOLID || st.fillMode == TextFillMode.PAPER_TEXTURE) {
            Text("Primary Fill Color", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            ColorSwatchStrip(
                swatches = SwatchColors,
                selectedColor = block.colorHex,
                onSelect = onUpdateBlockColor
            )
        } else {
            Text("Gradient Start Stop", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            ColorSwatchStrip(
                swatches = ExtendedStyleSwatches,
                selectedColor = st.gradientStartHex,
                onSelect = { c -> onUpdateStyle(true) { it.copy(gradientStartHex = c, appliedPresetId = null) } }
            )
            Text("Gradient End Stop", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            ColorSwatchStrip(
                swatches = ExtendedStyleSwatches,
                selectedColor = st.gradientEndHex,
                onSelect = { c -> onUpdateStyle(true) { it.copy(gradientEndHex = c, appliedPresetId = null) } }
            )

            // Keyframeable Gradient Angle
            KeyframeableSliderHeader(
                label = "Gradient Angle",
                valueText = "${evalGradAngle.roundToInt()}°",
                kfCount = st.gradientAngleKeyframes.size,
                accent = KineticCyan,
                onAddKeyframe = onAddGradAngleKf
            )
            StudioSliderRow(
                label = "",
                valueText = "",
                value = evalGradAngle.coerceIn(0f, 360f),
                valueRange = 0f..360f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { cur ->
                        val nextKfs = if (cur.gradientAngleKeyframes.isNotEmpty()) {
                            upsertLocalScalarKf(cur.gradientAngleKeyframes, currentTimeSec, v)
                        } else cur.gradientAngleKeyframes
                        cur.copy(gradientAngleDeg = v, gradientAngleKeyframes = nextKfs, appliedPresetId = null)
                    }
                },
                onValueChangeFinished = onCommitEdit
            )
            if (st.gradientAngleKeyframes.isNotEmpty()) {
                ScalarKfChipsRow(st.gradientAngleKeyframes, onJumpToTime, onDeleteGradAngleKf)
            }

            // Keyframeable Gradient Offset
            KeyframeableSliderHeader(
                label = "Gradient Offset",
                valueText = String.format(Locale.US, "%+.2f", evalGradOffset),
                kfCount = st.gradientOffsetKeyframes.size,
                accent = KineticAmber,
                onAddKeyframe = onAddGradOffsetKf
            )
            StudioSliderRow(
                label = "",
                valueText = "",
                value = evalGradOffset.coerceIn(-1f, 1f),
                valueRange = -1f..1f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { cur ->
                        val nextKfs = if (cur.gradientOffsetKeyframes.isNotEmpty()) {
                            upsertLocalScalarKf(cur.gradientOffsetKeyframes, currentTimeSec, v)
                        } else cur.gradientOffsetKeyframes
                        cur.copy(gradientOffset = v, gradientOffsetKeyframes = nextKfs, appliedPresetId = null)
                    }
                },
                onValueChangeFinished = onCommitEdit
            )
            if (st.gradientOffsetKeyframes.isNotEmpty()) {
                ScalarKfChipsRow(st.gradientOffsetKeyframes, onJumpToTime, onDeleteGradOffsetKf)
            }
        }

        HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

        // 2. Outline / Stroke
        StyleToggleRow(
            title = "Outline / Stroke",
            subtitle = "Crisp outer stroke (0% fill = hollow neon)",
            checked = st.strokeEnabled,
            accent = KineticCyan,
            onCheckedChange = { v -> onUpdateStyle(true) { it.copy(strokeEnabled = v, appliedPresetId = null) } }
        )
        if (st.strokeEnabled) {
            StudioSliderRow(
                label = "Stroke Width",
                valueText = String.format(Locale.US, "%.1f px", st.strokeWidth),
                value = st.strokeWidth,
                valueRange = 0.5f..22f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(strokeWidth = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
            ColorSwatchStrip(
                swatches = ExtendedStyleSwatches,
                selectedColor = st.strokeColorHex,
                onSelect = { c -> onUpdateStyle(true) { it.copy(strokeColorHex = c, appliedPresetId = null) } }
            )
        }

        HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

        // 3. Depth & Glow: Drop Shadow, Hard Retro Shadow, Multi-Pass Glow
        StyleToggleRow(
            title = "Soft Drop Shadow",
            subtitle = "Offset X/Y, blur radius & color",
            checked = st.shadowEnabled,
            accent = KineticViolet,
            onCheckedChange = { v -> onUpdateStyle(true) { it.copy(shadowEnabled = v, appliedPresetId = null) } }
        )
        if (st.shadowEnabled) {
            StudioSliderRow(
                label = "Shadow X",
                valueText = "${st.shadowOffsetX.roundToInt()} px",
                value = st.shadowOffsetX,
                valueRange = -28f..28f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(shadowOffsetX = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Shadow Y",
                valueText = "${st.shadowOffsetY.roundToInt()} px",
                value = st.shadowOffsetY,
                valueRange = -28f..28f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(shadowOffsetY = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Shadow Blur",
                valueText = "${st.shadowBlur.roundToInt()} px",
                value = st.shadowBlur,
                valueRange = 1f..40f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(shadowBlur = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
        }

        StyleToggleRow(
            title = "Hard Retro Offset Shadow",
            subtitle = "Zero-blur graphic brutalist extrusion",
            checked = st.hardShadowEnabled,
            accent = KineticCoral,
            onCheckedChange = { v -> onUpdateStyle(true) { it.copy(hardShadowEnabled = v, appliedPresetId = null) } }
        )
        if (st.hardShadowEnabled) {
            StudioSliderRow(
                label = "Hard Offset X",
                valueText = "${st.hardShadowOffsetX.roundToInt()} px",
                value = st.hardShadowOffsetX,
                valueRange = -24f..24f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(hardShadowOffsetX = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Hard Offset Y",
                valueText = "${st.hardShadowOffsetY.roundToInt()} px",
                value = st.hardShadowOffsetY,
                valueRange = -24f..24f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(hardShadowOffsetY = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
            ColorSwatchStrip(
                swatches = ExtendedStyleSwatches,
                selectedColor = st.hardShadowColorHex,
                onSelect = { c -> onUpdateStyle(true) { it.copy(hardShadowColorHex = c, appliedPresetId = null) } }
            )
        }

        StyleToggleRow(
            title = "Multi-Pass Neon / Cinema Glow",
            subtitle = "3-pass bloom radius & intensity",
            checked = st.glowEnabled || block.hasGlow,
            accent = KineticCyan,
            onCheckedChange = { v -> onUpdateStyle(true) { it.copy(glowEnabled = v, appliedPresetId = null) } }
        )
        if (st.glowEnabled || block.hasGlow) {
            StudioSliderRow(
                label = "Glow Radius",
                valueText = "${st.glowRadius.roundToInt()} px",
                value = st.glowRadius,
                valueRange = 4f..48f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(glowRadius = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Glow Intensity",
                valueText = "${(st.glowIntensity * 100).roundToInt()}%",
                value = st.glowIntensity,
                valueRange = 0.1f..1f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(glowIntensity = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
            ColorSwatchStrip(
                swatches = ExtendedStyleSwatches,
                selectedColor = st.glowColorHex ?: block.colorHex,
                onSelect = { c -> onUpdateStyle(true) { it.copy(glowColorHex = c, appliedPresetId = null) } }
            )
        }

        HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

        // 4. Highlight / Badge Box (tightly hugging text with keyframeable wipe width)
        StyleToggleRow(
            title = "Highlight / Badge Box",
            subtitle = "Pill bar hugging text with keyframeable wipe",
            checked = st.badgeEnabled,
            accent = KineticAmber,
            onCheckedChange = { v -> onUpdateStyle(true) { it.copy(badgeEnabled = v, appliedPresetId = null) } }
        )
        if (st.badgeEnabled) {
            ColorSwatchStrip(
                swatches = ExtendedStyleSwatches,
                selectedColor = st.badgeColorHex,
                onSelect = { c -> onUpdateStyle(true) { it.copy(badgeColorHex = c, appliedPresetId = null) } }
            )
            StudioSliderRow(
                label = "Badge Opacity",
                valueText = "${(st.badgeOpacity * 100).roundToInt()}%",
                value = st.badgeOpacity,
                valueRange = 0.1f..1f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(badgeOpacity = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Pad X / Corner Radius",
                valueText = "${st.badgePaddingX.roundToInt()} / ${st.badgeCornerRadius.roundToInt()}px",
                value = st.badgePaddingX,
                valueRange = 4f..90f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(badgePaddingX = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
            StudioSliderRow(
                label = "Corner Radius",
                valueText = "${st.badgeCornerRadius.roundToInt()} px",
                value = st.badgeCornerRadius,
                valueRange = 0f..48f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { it.copy(badgeCornerRadius = v, appliedPresetId = null) }
                },
                onValueChangeFinished = onCommitEdit
            )
            KeyframeableSliderHeader(
                label = "Badge Wipe Width",
                valueText = "${(evalBadgeWipe * 100).roundToInt()}%",
                kfCount = st.badgeWipeKeyframes.size,
                accent = KineticMint,
                onAddKeyframe = onAddBadgeWipeKf
            )
            StudioSliderRow(
                label = "",
                valueText = "",
                value = evalBadgeWipe.coerceIn(0f, 1f),
                valueRange = 0f..1f,
                onValueChange = { v ->
                    onBeginEdit()
                    onUpdateStyle(false) { cur ->
                        val nextKfs = if (cur.badgeWipeKeyframes.isNotEmpty()) {
                            upsertLocalScalarKf(cur.badgeWipeKeyframes, currentTimeSec, v)
                        } else cur.badgeWipeKeyframes
                        cur.copy(badgeWipeWidth = v, badgeWipeKeyframes = nextKfs, appliedPresetId = null)
                    }
                },
                onValueChangeFinished = onCommitEdit
            )
            if (st.badgeWipeKeyframes.isNotEmpty()) {
                ScalarKfChipsRow(st.badgeWipeKeyframes, onJumpToTime, onDeleteBadgeWipeKf)
            }
        }
    }
}

@Composable
internal fun StyleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = StudioObsidian,
                checkedTrackColor = accent
            )
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColorSwatchStrip(
    swatches: List<Int>,
    selectedColor: Int,
    onSelect: (Int) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        swatches.forEach { argb ->
            val selected = selectedColor == argb
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color(argb))
                    .border(
                        width = if (selected) 2.2.dp else 1.dp,
                        color = if (selected) KineticCyan else StudioBorder,
                        shape = CircleShape
                    )
                    .clickable { onSelect(argb) }
            )
        }
    }
}

@Composable
private fun KeyframeableSliderHeader(
    label: String,
    valueText: String,
    kfCount: Int,
    accent: Color,
    onAddKeyframe: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = accent)
        }
        CompactActionPill(
            label = if (kfCount > 0) "+ KF ($kfCount)" else "+ KF",
            accent = accent,
            onClick = onAddKeyframe,
            testTag = "add_kf_${label.lowercase().replace(' ', '_')}"
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScalarKfChipsRow(
    keyframes: List<ScalarKeyframe>,
    onJumpToTime: (Float) -> Unit,
    onDelete: (String) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        keyframes.sortedBy { it.timeSec }.forEach { kf ->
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
                    color = KineticCyan
                )
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Delete keyframe",
                    tint = TextMuted,
                    modifier = Modifier
                        .size(12.dp)
                        .clickable { onDelete(kf.id) }
                )
            }
        }
    }
}

@Composable
internal fun CompactActionPill(
    label: String,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .height(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(accent.copy(alpha = 0.16f))
            .border(0.8.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
    }
}

private fun upsertLocalScalarKf(
    existing: List<ScalarKeyframe>,
    timeSec: Float,
    value: Float
): List<ScalarKeyframe> {
    val idx = existing.indexOfFirst { kotlin.math.abs(it.timeSec - timeSec) < 0.08f }
    if (idx >= 0) {
        val m = existing.toMutableList()
        m[idx] = m[idx].copy(value = value)
        return m.sortedBy { it.timeSec }
    }
    return (existing + ScalarKeyframe("kf_${java.util.UUID.randomUUID().toString().take(6)}", timeSec, value))
        .sortedBy { it.timeSec }
}
