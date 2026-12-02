package com.example.studio.ui.panels

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AlignHorizontalCenter
import androidx.compose.material.icons.rounded.AlignVerticalBottom
import androidx.compose.material.icons.rounded.AlignVerticalCenter
import androidx.compose.material.icons.rounded.AlignVerticalTop
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HorizontalDistribute
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Rotate90DegreesCw
import androidx.compose.material.icons.rounded.Stairs
import androidx.compose.material.icons.rounded.VerticalDistribute
import androidx.compose.material.icons.rounded.ViewColumn
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material.icons.rounded.ViewQuilt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.studio.model.AlignAction
import com.example.studio.model.AlignReferenceMode
import com.example.studio.model.StaggerOrder
import com.example.studio.model.TypographyBlueprint
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.KineticViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.roundToInt

/**
 * 100% Manual Typography Layout Organizer, Pro Align & Distribute Bar,
 * 1-Click Typography Layout Blueprints, Multi-Layer Stagger & Beat-Marker Sync.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LayoutAndStaggerOrganizerCard(
    selectedCount: Int,
    totalBlocks: Int,
    markerCount: Int,
    projectFps: Int,
    onTextFieldFocusChanged: (Boolean) -> Unit,
    onApplyAlign: (AlignAction, AlignReferenceMode, Float) -> Unit,
    onApplyBlueprint: (TypographyBlueprint, Float, Float, Boolean) -> Unit,
    onApplyStagger: (Int, StaggerOrder) -> Unit,
    onSnapSelectedToBeatMarkers: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    var refMode by rememberSaveable { mutableStateOf(AlignReferenceMode.SELECTION) }
    var gapPxText by rememberSaveable { mutableStateOf("24") }
    var lockupAngleDeg by rememberSaveable { mutableFloatStateOf(90f) }
    var autoParentToHero by rememberSaveable { mutableStateOf(true) }
    var staggerFrames by rememberSaveable { mutableIntStateOf(6) }
    var staggerText by rememberSaveable { mutableStateOf("6") }

    val parsedGapPx = gapPxText.toFloatOrNull()?.coerceIn(0f, 200f) ?: 24f
    val activeTargetCount = if (selectedCount >= 2) selectedCount else totalBlocks

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceHigh)
            .border(0.7.dp, KineticCyan.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
            .padding(10.dp)
            .testTag("layout_organizer_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Collapsible Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .testTag("layout_organizer_header"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesomeMosaic,
                    contentDescription = null,
                    tint = KineticCyan,
                    modifier = Modifier.size(16.dp)
                )
                Column {
                    Text(
                        text = "LAYOUT ORGANIZER & STAGGER",
                        style = MaterialTheme.typography.titleSmall,
                        color = KineticCyan
                    )
                    Text(
                        text = if (selectedCount >= 2) {
                            "Targeting $selectedCount selected layers"
                        } else {
                            "Blueprints & Stagger target all $totalBlocks layers (or multi-select)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse layout organizer" else "Expand layout organizer",
                tint = TextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(visible = expanded) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

                // --- 1. Pro Align & Distribute Bar ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ALIGN & DISTRIBUTE",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = TextSecondary
                    )
                    // Relative to Selection vs Relative to Canvas toggle
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(StudioObsidian)
                            .border(0.5.dp, StudioBorder, RoundedCornerShape(6.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        AlignReferenceMode.entries.forEach { mode ->
                            val isSel = refMode == mode
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (isSel) KineticCyan.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { refMode = mode }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                    .testTag("align_ref_${mode.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isSel) KineticCyan else TextMuted
                                )
                            }
                        }
                    }
                }

                // 6 Align buttons (Left, Center H, Right, Top, Middle V, Bottom)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AlignIconButton(
                        icon = Icons.AutoMirrored.Rounded.FormatAlignLeft,
                        contentDescription = "Align Left",
                        onClick = { onApplyAlign(AlignAction.LEFT, refMode, parsedGapPx) },
                        modifier = Modifier.weight(1f).testTag("align_left_btn")
                    )
                    AlignIconButton(
                        icon = Icons.Rounded.AlignHorizontalCenter,
                        contentDescription = "Align Center Horizontally",
                        onClick = { onApplyAlign(AlignAction.CENTER_H, refMode, parsedGapPx) },
                        modifier = Modifier.weight(1f).testTag("align_center_h_btn")
                    )
                    AlignIconButton(
                        icon = Icons.AutoMirrored.Rounded.FormatAlignRight,
                        contentDescription = "Align Right",
                        onClick = { onApplyAlign(AlignAction.RIGHT, refMode, parsedGapPx) },
                        modifier = Modifier.weight(1f).testTag("align_right_btn")
                    )
                    AlignIconButton(
                        icon = Icons.Rounded.AlignVerticalTop,
                        contentDescription = "Align Top",
                        onClick = { onApplyAlign(AlignAction.TOP, refMode, parsedGapPx) },
                        modifier = Modifier.weight(1f).testTag("align_top_btn")
                    )
                    AlignIconButton(
                        icon = Icons.Rounded.AlignVerticalCenter,
                        contentDescription = "Align Middle Vertically",
                        onClick = { onApplyAlign(AlignAction.MIDDLE_V, refMode, parsedGapPx) },
                        modifier = Modifier.weight(1f).testTag("align_middle_v_btn")
                    )
                    AlignIconButton(
                        icon = Icons.Rounded.AlignVerticalBottom,
                        contentDescription = "Align Bottom",
                        onClick = { onApplyAlign(AlignAction.BOTTOM, refMode, parsedGapPx) },
                        modifier = Modifier.weight(1f).testTag("align_bottom_btn")
                    )
                }

                // Distribute H / V + Editable Gap (px) + Match W / H
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SmallActionPill(
                        label = "Dist H",
                        icon = Icons.Rounded.HorizontalDistribute,
                        accent = KineticCyan,
                        onClick = { onApplyAlign(AlignAction.DISTRIBUTE_H, refMode, parsedGapPx) },
                        modifier = Modifier.weight(1f).testTag("distribute_h_btn")
                    )
                    SmallActionPill(
                        label = "Dist V",
                        icon = Icons.Rounded.VerticalDistribute,
                        accent = KineticCyan,
                        onClick = { onApplyAlign(AlignAction.DISTRIBUTE_V, refMode, parsedGapPx) },
                        modifier = Modifier.weight(1f).testTag("distribute_v_btn")
                    )
                    SmallActionPill(
                        label = "Match W",
                        icon = null,
                        accent = KineticAmber,
                        onClick = { onApplyAlign(AlignAction.MATCH_WIDTH, refMode, parsedGapPx) },
                        modifier = Modifier.weight(1f).testTag("match_width_btn")
                    )
                    SmallActionPill(
                        label = "Match H",
                        icon = null,
                        accent = KineticAmber,
                        onClick = { onApplyAlign(AlignAction.MATCH_HEIGHT, refMode, parsedGapPx) },
                        modifier = Modifier.weight(1f).testTag("match_height_btn")
                    )
                }

                // Editable Gap (px) input with - / + steppers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Gap (px)",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    SmallStepButton(
                        icon = Icons.Rounded.Remove,
                        contentDescription = "Decrease gap",
                        onClick = {
                            val next = (parsedGapPx - 4f).coerceAtLeast(0f).roundToInt()
                            gapPxText = next.toString()
                        }
                    )
                    OutlinedTextField(
                        value = gapPxText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(3)
                            gapPxText = clean
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.labelMedium.copy(color = KineticCyan),
                        modifier = Modifier
                            .width(66.dp)
                            .height(44.dp)
                            .onFocusChanged { onTextFieldFocusChanged(it.isFocused) }
                            .testTag("layout_gap_px_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = KineticCyan,
                            unfocusedBorderColor = StudioBorder,
                            focusedContainerColor = StudioObsidian,
                            unfocusedContainerColor = StudioObsidian,
                            cursorColor = KineticCyan
                        ),
                        shape = RoundedCornerShape(7.dp)
                    )
                    SmallStepButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Increase gap",
                        onClick = {
                            val next = (parsedGapPx + 4f).coerceAtMost(200f).roundToInt()
                            gapPxText = next.toString()
                        }
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = "${activeTargetCount}L ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticMint
                    )
                }

                HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

                // --- 2. 1-Click Typography Layout Blueprints ---
                Text(
                    text = "1-CLICK TYPOGRAPHY BLUEPRINTS",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = KineticAmber
                )

                // 90° Lockup options row (+90° / -90° toggle + Auto-Parent to Hero checkbox)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(StudioObsidian)
                            .border(0.5.dp, StudioBorder, RoundedCornerShape(6.dp))
                            .padding(2.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        listOf(90f to "+90°", -90f to "-90°").forEach { (deg, lbl) ->
                            val sel = (lockupAngleDeg >= 0f) == (deg >= 0f)
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(if (sel) KineticAmber.copy(alpha = 0.22f) else Color.Transparent)
                                    .clickable { lockupAngleDeg = deg }
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                                    .testTag("lockup_angle_${if (deg > 0) "pos90" else "neg90"}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = lbl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (sel) KineticAmber else TextMuted
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(StudioObsidian)
                            .border(
                                0.6.dp,
                                if (autoParentToHero) KineticCyan.copy(alpha = 0.55f) else StudioBorder,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { autoParentToHero = !autoParentToHero }
                            .padding(horizontal = 7.dp, vertical = 5.dp)
                            .testTag("lockup_auto_parent_checkbox"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (autoParentToHero) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = "Auto-Parent secondary word to hero word",
                            tint = if (autoParentToHero) KineticCyan else TextMuted,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Auto-Parent to Hero",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (autoParentToHero) TextPrimary else TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TypographyBlueprint.entries.forEach { bp ->
                        val bpIcon = when (bp) {
                            TypographyBlueprint.JUSTIFIED_POSTER -> Icons.Rounded.ViewHeadline
                            TypographyBlueprint.KINETIC_90_LOCKUP -> Icons.Rounded.Rotate90DegreesCw
                            TypographyBlueprint.EDITORIAL_MAGAZINE -> Icons.Rounded.ViewQuilt
                            TypographyBlueprint.DIAGONAL_STAIRCASE -> Icons.Rounded.Stairs
                            TypographyBlueprint.CLEAN_HORIZONTAL_ROW -> Icons.Rounded.ViewColumn
                        }
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioObsidian)
                                .border(0.7.dp, KineticAmber.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                                .clickable {
                                    onApplyBlueprint(bp, parsedGapPx, lockupAngleDeg, autoParentToHero)
                                }
                                .padding(horizontal = 9.dp, vertical = 7.dp)
                                .testTag("blueprint_${bp.name.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = bpIcon,
                                contentDescription = null,
                                tint = KineticAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = bp.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = TextPrimary
                            )
                        }
                    }
                }

                HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

                // --- 3. Multi-Layer Sequence & Stagger + Beat-Marker Sync ---
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SEQUENCE & STAGGER",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = KineticViolet
                    )
                    Text(
                        text = String.format(
                            java.util.Locale.US,
                            "%df (%.2fs @ %dfps)",
                            staggerFrames,
                            staggerFrames / projectFps.coerceIn(24, 60).toFloat(),
                            projectFps
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }

                // Quick frame offset chips + custom numeric field
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(4, 6, 10, 15).forEach { f ->
                        val active = staggerFrames == f
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) KineticViolet.copy(alpha = 0.22f) else StudioObsidian)
                                .border(
                                    0.7.dp,
                                    if (active) KineticViolet else StudioBorder,
                                    RoundedCornerShape(6.dp)
                                )
                                .clickable {
                                    staggerFrames = f
                                    staggerText = f.toString()
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${f}f",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) KineticViolet else TextSecondary
                            )
                        }
                    }

                    OutlinedTextField(
                        value = staggerText,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }.take(3)
                            staggerText = clean
                            clean.toIntOrNull()?.let { staggerFrames = it.coerceIn(1, 180) }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = MaterialTheme.typography.labelMedium.copy(color = KineticViolet),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .onFocusChanged { onTextFieldFocusChanged(it.isFocused) }
                            .testTag("stagger_frames_input"),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = KineticViolet,
                            unfocusedBorderColor = StudioBorder,
                            focusedContainerColor = StudioObsidian,
                            unfocusedContainerColor = StudioObsidian,
                            cursorColor = KineticViolet
                        ),
                        shape = RoundedCornerShape(7.dp)
                    )
                }

                // Forward / Reverse / Center-Out Stagger Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    StaggerOrder.entries.forEach { order ->
                        OutlinedButton(
                            onClick = { onApplyStagger(staggerFrames, order) },
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp)
                                .testTag("stagger_${order.name.lowercase()}_btn"),
                            contentPadding = PaddingValues(horizontal = 4.dp),
                            shape = RoundedCornerShape(7.dp)
                        ) {
                            Text(
                                text = order.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = KineticViolet,
                                maxLines = 1
                            )
                        }
                    }
                }

                // 1-Click Snap Selected Layers to Golden Beat Markers
                Button(
                    onClick = onSnapSelectedToBeatMarkers,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(40.dp)
                        .testTag("snap_selected_to_beat_markers_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = KineticAmber,
                        contentColor = StudioObsidian
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bookmark,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (markerCount > 0) {
                            "Snap Selected to Beat Markers ($markerCount)"
                        } else {
                            "Snap to Beat Markers (Press M to drop beats)"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun AlignIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(StudioObsidian)
            .border(0.6.dp, StudioBorder, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = TextPrimary,
            modifier = Modifier.size(17.dp)
        )
    }
}

@Composable
private fun SmallActionPill(
    label: String,
    icon: ImageVector?,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(StudioObsidian)
            .border(0.6.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Spacer(Modifier.width(3.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun SmallStepButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(StudioSurfaceHighest)
            .border(0.5.dp, StudioBorder, RoundedCornerShape(7.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = TextPrimary,
            modifier = Modifier.size(15.dp)
        )
    }
}
