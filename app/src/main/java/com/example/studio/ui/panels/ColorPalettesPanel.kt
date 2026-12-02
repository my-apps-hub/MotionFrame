package com.example.studio.ui.panels

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.studio.data.StudioColorPalette
import com.example.studio.data.VisualPresetsLibrary
import com.example.studio.model.KineticProject
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ColorPalettesPanel(
    project: KineticProject,
    selectedBlockText: String?,
    onApplyToSelectedLayer: (StudioColorPalette) -> Unit,
    onRestyleWholeComposition: (StudioColorPalette) -> Unit,
    modifier: Modifier = Modifier
) {
    var inspectedId by rememberSaveable {
        mutableStateOf(project.activePaletteId ?: VisualPresetsLibrary.colorPalettes.first().id)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(StudioSurface)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = KineticCyan,
                modifier = Modifier.size(18.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "COLOR PALETTES & THEMES",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = TextPrimary
                )
                Text(
                    text = "Tap a palette to preview swatches, then style 1 layer or the whole composition (all animations stay untouched).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted
                )
            }
        }

        VisualPresetsLibrary.colorPalettes.forEach { palette ->
            val isExpanded = inspectedId == palette.id
            val isActive = project.activePaletteId == palette.id
            PaletteThemeCard(
                palette = palette,
                isExpanded = isExpanded,
                isActive = isActive,
                selectedBlockText = selectedBlockText,
                onSelectCard = { inspectedId = palette.id },
                onApplyLayer = { onApplyToSelectedLayer(palette) },
                onRestyleComp = { onRestyleWholeComposition(palette) }
            )
        }
    }
}

@Composable
private fun PaletteThemeCard(
    palette: StudioColorPalette,
    isExpanded: Boolean,
    isActive: Boolean,
    selectedBlockText: String?,
    onSelectCard: () -> Unit,
    onApplyLayer: () -> Unit,
    onRestyleComp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceHigh)
            .border(
                width = if (isExpanded || isActive) 1.2.dp else 0.6.dp,
                color = when {
                    isActive -> KineticAmber
                    isExpanded -> KineticCyan
                    else -> StudioBorder
                },
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onSelectCard)
            .padding(10.dp)
            .testTag("palette_card_${palette.id}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = palette.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isActive) {
                        Text(
                            text = "ACTIVE",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
                            color = KineticAmber
                        )
                    }
                }
                Text(
                    text = "${palette.moodTag} · ${palette.stageBackground.type.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }

            // 4 live swatches bar
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                SwatchDot(palette.bgHex)
                SwatchDot(palette.primaryTextHex)
                SwatchDot(palette.accentTextHex)
                SwatchDot(palette.shapeHighlightHex)
            }
        }

        if (isExpanded) {
            // Labeled swatch breakdown
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(StudioObsidian)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LabeledSwatchChip("BG", palette.bgHex)
                LabeledSwatchChip("Primary", palette.primaryTextHex)
                LabeledSwatchChip("Accent", palette.accentTextHex)
                LabeledSwatchChip("Badge", palette.shapeHighlightHex)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onApplyLayer,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(36.dp)
                        .testTag("palette_apply_layer_${palette.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Layers,
                        contentDescription = null,
                        tint = KineticCyan,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (!selectedBlockText.isNullOrBlank()) "Layer Only" else "Selected Layer",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = KineticCyan,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = onRestyleComp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KineticCyan,
                        contentColor = StudioObsidian
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1.2f)
                        .height(36.dp)
                        .testTag("palette_restyle_comp_${palette.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Restyle Whole Comp",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SwatchDot(colorHex: Int) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(Color(colorHex))
            .border(0.8.dp, StudioBorder, CircleShape)
    )
}

@Composable
private fun LabeledSwatchChip(label: String, colorHex: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(Color(colorHex))
                .border(0.7.dp, StudioBorder, CircleShape)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}
