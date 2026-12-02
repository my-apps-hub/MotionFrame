package com.example.studio.ui.panels

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.KineticViolet
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceHigh
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

/**
 * Minimal pro-editor frame-bracket emblem for MotionFrame.
 */
@Composable
fun MotionFrameBracketIcon(
    modifier: Modifier = Modifier,
    bracketColor: Color = KineticCyan,
    coreColor: Color = TextPrimary
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = w * 0.14f
        val arm = w * 0.25f
        val stroke = (w * 0.105f).coerceAtLeast(1.8f)

        val bracketStyle = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Top-Left corner bracket
        drawPath(
            path = Path().apply {
                moveTo(pad, pad + arm)
                lineTo(pad, pad)
                lineTo(pad + arm, pad)
            },
            color = bracketColor,
            style = bracketStyle
        )
        // Top-Right corner bracket
        drawPath(
            path = Path().apply {
                moveTo(w - pad - arm, pad)
                lineTo(w - pad, pad)
                lineTo(w - pad, pad + arm)
            },
            color = bracketColor,
            style = bracketStyle
        )
        // Bottom-Right corner bracket
        drawPath(
            path = Path().apply {
                moveTo(w - pad, h - pad - arm)
                lineTo(w - pad, h - pad)
                lineTo(w - pad - arm, h - pad)
            },
            color = bracketColor,
            style = bracketStyle
        )
        // Bottom-Left corner bracket
        drawPath(
            path = Path().apply {
                moveTo(pad + arm, h - pad)
                lineTo(pad, h - pad)
                lineTo(pad, h - pad - arm)
            },
            color = bracketColor,
            style = bracketStyle
        )

        // Subtle inner kinetic play/keyframe chevron
        val cx = w * 0.50f
        val cy = h * 0.50f
        val triR = w * 0.17f
        val corePath = Path().apply {
            moveTo(cx - triR * 0.65f, cy - triR)
            lineTo(cx + triR * 0.95f, cy)
            lineTo(cx - triR * 0.65f, cy + triR)
            close()
        }
        drawPath(path = corePath, color = coreColor)
        drawCircle(
            color = bracketColor,
            radius = stroke * 0.42f,
            center = Offset(cx + triR * 0.95f, cy)
        )
    }
}

private data class ShortcutEntry(
    val keys: String,
    val description: String
)

@Composable
fun ShortcutsCheatSheetModal(
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(StudioSurface)
                .border(1.dp, StudioBorder, RoundedCornerShape(16.dp))
                .testTag("shortcuts_cheat_sheet_modal")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioSurfaceHigh)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(StudioObsidian)
                            .border(0.8.dp, KineticCyan.copy(alpha = 0.65f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        MotionFrameBracketIcon(modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = "MOTIONFRAME SHORTCUTS",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = TextPrimary
                        )
                        Text(
                            text = "After Effects & NLE workflow keys · Disabled while typing",
                            style = MaterialTheme.typography.labelSmall,
                            color = KineticCyan
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("shortcuts_modal_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close_shortcuts),
                        tint = TextSecondary
                    )
                }
            }

            HorizontalDivider(color = StudioBorder, thickness = 0.5.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ShortcutSection(
                    title = "PLAYBACK & TIMELINE",
                    accent = KineticCyan,
                    entries = listOf(
                        ShortcutEntry("Space", "Play / Pause preview & synced audio"),
                        ShortcutEntry("← / →", "Step backward / forward 1 frame"),
                        ShortcutEntry("Shift + ← / →", "Jump backward / forward 10 frames"),
                        ShortcutEntry("M", "Drop Beat / Voiceover Marker at playhead"),
                        ShortcutEntry("J / K", "Jump to previous / next keyframe")
                    )
                )

                ShortcutSection(
                    title = "TRANSFORM TRACKS (AE STYLE)",
                    accent = KineticViolet,
                    entries = listOf(
                        ShortcutEntry("P", "Toggle Position & Motion Path track"),
                        ShortcutEntry("S", "Toggle Scale track"),
                        ShortcutEntry("R", "Toggle Rotation track"),
                        ShortcutEntry("T", "Toggle Opacity track"),
                        ShortcutEntry("U", "Reveal all keyframed properties")
                    )
                )

                ShortcutSection(
                    title = "EDITING, HISTORY & MULTI-SELECT",
                    accent = KineticAmber,
                    entries = listOf(
                        ShortcutEntry("Ctrl/Cmd + Z", "Undo last edit transaction"),
                        ShortcutEntry("Ctrl/Cmd + Shift + Z", "Redo (or Ctrl/Cmd + Y)"),
                        ShortcutEntry("Ctrl/Cmd + C / V", "Copy & Paste keyframes at playhead"),
                        ShortcutEntry("Shift / Ctrl + Click", "Multi-select layers for Align, Blueprints & Stagger"),
                        ShortcutEntry("Delete / Backspace", "Delete selected keyframe or layer")
                    )
                )

                ShortcutSection(
                    title = "PROJECT & WORKSPACE",
                    accent = KineticMint,
                    entries = listOf(
                        ShortcutEntry("Ctrl/Cmd + S", "Save MotionFrame project (.mframe.json)"),
                        ShortcutEntry("Ctrl/Cmd + O", "Open project (.mframe.json or legacy .kine.json)"),
                        ShortcutEntry("? / F1", "Open this MotionFrame shortcuts cheat-sheet")
                    )
                )
            }
        }
    }
}

@Composable
private fun ShortcutSection(
    title: String,
    accent: Color,
    entries: List<ShortcutEntry>
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(StudioSurfaceHigh)
            .border(0.5.dp, StudioBorder, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
        entries.forEach { entry ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.size(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(StudioObsidian)
                        .border(0.7.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = entry.keys,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = TextPrimary
                    )
                }
            }
        }
    }
}
