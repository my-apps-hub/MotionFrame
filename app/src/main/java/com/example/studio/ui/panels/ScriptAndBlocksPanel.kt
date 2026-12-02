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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.studio.engine.CustomFontManager
import com.example.studio.model.AlignAction
import com.example.studio.model.AlignReferenceMode
import com.example.studio.model.BreakExitAnimation
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticFont
import com.example.studio.model.KineticProject
import com.example.studio.model.StaggerOrder
import com.example.studio.model.TypographyBlueprint
import com.example.ui.theme.AlexandriaFamily
import com.example.ui.theme.CairoFamily
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.MontserratFamily
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.StudioSurfaceHighest
import com.example.ui.theme.TajawalFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.kineticFontFamily
import java.util.Locale

@Composable
fun ScriptAndBlocksPanel(
    project: KineticProject,
    fontManager: CustomFontManager,
    selectedBlockId: String?,
    selectedBlockIds: Set<String>,
    isMultiSelectMode: Boolean,
    isShiftHeld: Boolean,
    isCtrlOrMetaHeld: Boolean,
    onTextFieldFocusChanged: (Boolean) -> Unit,
    onScriptChange: (String) -> Unit,
    onSplitWords: () -> Unit,
    onSplitPhrases: () -> Unit,
    onAddBlock: () -> Unit,
    onToggleMultiSelectMode: () -> Unit,
    onSelectAllBlocks: () -> Unit,
    onClearMultiSelection: () -> Unit,
    onSelectBlock: (blockId: String, toggleMulti: Boolean, rangeSelect: Boolean) -> Unit,
    onEditBlockFx: (String) -> Unit,
    onMoveBlock: (String, Int) -> Unit,
    onDuplicateBlock: (String) -> Unit,
    onDeleteBlock: (String) -> Unit,
    onApplyAlign: (AlignAction, AlignReferenceMode, Float) -> Unit,
    onApplyBlueprint: (TypographyBlueprint, Float, Float, Boolean) -> Unit,
    onApplyStagger: (Int, StaggerOrder) -> Unit,
    onSnapSelectedToBeatMarkers: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(StudioSurface),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Script Input Section
        item(key = "script_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(StudioSurfaceHigh)
                    .border(0.5.dp, StudioBorder, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SCRIPT INPUT (AR / EN)",
                        style = MaterialTheme.typography.titleSmall,
                        color = KineticCyan
                    )
                    Text(
                        text = if (project.isRtl) "RTL Auto" else "LTR Auto",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                }

                OutlinedTextField(
                    value = project.scriptText,
                    onValueChange = onScriptChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onTextFieldFocusChanged(it.isFocused) }
                        .testTag("script_input_field"),
                    placeholder = {
                        Text(
                            text = "اكتب نصك هنا أو اكتب بالإنكليزية...",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted
                        )
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = if (project.isRtl) CairoFamily else MontserratFamily,
                        color = TextPrimary
                    ),
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = KineticCyan,
                        unfocusedBorderColor = StudioBorder,
                        focusedContainerColor = StudioObsidian,
                        unfocusedContainerColor = StudioObsidian,
                        cursorColor = KineticCyan
                    ),
                    shape = RoundedCornerShape(8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = onSplitWords,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("split_words_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = KineticCyan,
                            contentColor = StudioObsidian
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_split_words),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }

                    OutlinedButton(
                        onClick = onSplitPhrases,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("split_phrases_button"),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_split_phrases),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Typography Layout Organizer, Align & Distribute, Stagger & Beat-Marker Sync
        item(key = "layout_organizer") {
            LayoutAndStaggerOrganizerCard(
                selectedCount = selectedBlockIds.size,
                totalBlocks = project.blocks.size,
                markerCount = project.markers.size,
                projectFps = project.exportSettings.fps,
                onTextFieldFocusChanged = onTextFieldFocusChanged,
                onApplyAlign = onApplyAlign,
                onApplyBlueprint = onApplyBlueprint,
                onApplyStagger = onApplyStagger,
                onSnapSelectedToBeatMarkers = onSnapSelectedToBeatMarkers
            )
        }

        // Block List Header + Multi-Select Toolbar
        item(key = "blocks_header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "KINETIC BLOCKS (${project.blocks.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = onAddBlock,
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("add_block_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = KineticCyan
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_add_block),
                            style = MaterialTheme.typography.labelLarge,
                            color = KineticCyan
                        )
                    }
                }

                // Multi-select bar (touch-friendly + Shift/Ctrl+Click supported)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isMultiSelectMode) KineticCyan.copy(alpha = 0.22f) else StudioObsidian)
                            .border(
                                0.7.dp,
                                if (isMultiSelectMode) KineticCyan else StudioBorder,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable(onClick = onToggleMultiSelectMode)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("toggle_multi_select_mode"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isMultiSelectMode) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                            contentDescription = "Toggle multi-select mode",
                            tint = if (isMultiSelectMode) KineticCyan else TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Multi",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isMultiSelectMode) KineticCyan else TextSecondary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(StudioObsidian)
                            .border(0.6.dp, StudioBorder, RoundedCornerShape(6.dp))
                            .clickable(onClick = onSelectAllBlocks)
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                            .testTag("select_all_blocks_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SelectAll,
                            contentDescription = "Select all layers",
                            tint = KineticAmber,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "All",
                            style = MaterialTheme.typography.labelSmall,
                            color = KineticAmber
                        )
                    }

                    if (selectedBlockIds.size > 1) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(StudioObsidian)
                                .border(0.6.dp, StudioBorder, RoundedCornerShape(6.dp))
                                .clickable(onClick = onClearMultiSelection)
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                                .testTag("clear_multi_select_btn"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "1-Only",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    Text(
                        text = "${selectedBlockIds.size} selected",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selectedBlockIds.size > 1) KineticCyan else TextMuted
                    )
                }
            }
        }

        // Blocks List
        itemsIndexed(project.blocks, key = { _, b -> b.id }) { index, block ->
            val blockFamily = fontManager.getComposeFontFamily(block.customFontFamily)
                ?: block.font.toComposeFamily()
            val isPrimary = block.id == selectedBlockId
            val isChecked = block.id in selectedBlockIds
            KineticBlockRowCard(
                index = index,
                totalCount = project.blocks.size,
                block = block,
                resolvedFontFamily = blockFamily,
                isPrimarySelected = isPrimary,
                isMultiSelected = isChecked,
                onSelect = {
                    onSelectBlock(block.id, isCtrlOrMetaHeld, isShiftHeld)
                },
                onToggleCheckbox = {
                    onSelectBlock(block.id, true, false)
                },
                onEditFx = { onEditBlockFx(block.id) },
                onMoveUp = { onMoveBlock(block.id, -1) },
                onMoveDown = { onMoveBlock(block.id, 1) },
                onDuplicate = { onDuplicateBlock(block.id) },
                onDelete = { onDeleteBlock(block.id) }
            )
        }
    }
}

@Composable
private fun KineticBlockRowCard(
    index: Int,
    totalCount: Int,
    block: KineticBlock,
    resolvedFontFamily: FontFamily,
    isPrimarySelected: Boolean,
    isMultiSelected: Boolean,
    onSelect: () -> Unit,
    onToggleCheckbox: () -> Unit,
    onEditFx: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val bgColor = when {
        isPrimarySelected -> StudioSurfaceHighest
        isMultiSelected -> KineticCyan.copy(alpha = 0.09f)
        else -> StudioSurfaceHigh
    }
    val borderColor = when {
        isPrimarySelected -> KineticCyan
        isMultiSelected -> KineticCyan.copy(alpha = 0.65f)
        else -> StudioBorder
    }
    val blockColor = Color(block.colorHex)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(if (isPrimarySelected || isMultiSelected) 1.2.dp else 0.5.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onSelect)
            .padding(10.dp)
            .testTag("block_card_$index"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            // Direct touch multi-select checkbox
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (isMultiSelected) KineticCyan.copy(alpha = 0.16f) else StudioObsidian)
                    .border(
                        0.6.dp,
                        if (isMultiSelected) KineticCyan else StudioBorder,
                        RoundedCornerShape(6.dp)
                    )
                    .clickable(onClick = onToggleCheckbox)
                    .testTag("block_checkbox_$index"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isMultiSelected) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = "Toggle layer selection",
                    tint = if (isMultiSelected) KineticCyan else TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }

            // Index badge
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(StudioObsidian)
                    .border(0.5.dp, StudioBorder, RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", index + 1),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isPrimarySelected || isMultiSelected) KineticCyan else TextSecondary
                )
            }

            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(blockColor)
            )

            Text(
                text = block.text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = resolvedFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            // Quick FX edit shortcut
            IconButton(
                onClick = onEditFx,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Edit block effects",
                    tint = KineticCyan,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Metadata chips row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Link badge
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(StudioObsidian)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = KineticAmber,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = block.linkRelation.shortBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = KineticAmber
                )
            }

            // Break / Exit badge
            if (block.breakExitAnimation != BreakExitAnimation.NONE) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(KineticCoral.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = KineticCoral,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = block.breakExitAnimation.label.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCoral
                    )
                }
            }

            Spacer(Modifier.weight(1f))

            Text(
                text = String.format(Locale.US, "%.2fs · %.2fs", block.startTime, block.duration),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        // Actions row when primary selected
        if (isPrimarySelected) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onMoveUp,
                    enabled = index > 0,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = stringResource(R.string.cd_move_up),
                        tint = if (index > 0) TextSecondary else TextMuted.copy(alpha = 0.35f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = index < totalCount - 1,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = stringResource(R.string.cd_move_down),
                        tint = if (index < totalCount - 1) TextSecondary else TextMuted.copy(alpha = 0.35f),
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(
                    onClick = onDuplicate,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.cd_duplicate_block),
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    enabled = totalCount > 1,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_block),
                        tint = if (totalCount > 1) KineticCoral else TextMuted.copy(alpha = 0.35f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

fun KineticFont.toComposeFamily(): FontFamily = kineticFontFamily(this)
