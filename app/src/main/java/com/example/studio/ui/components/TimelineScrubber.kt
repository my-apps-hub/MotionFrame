package com.example.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.studio.model.BreakExitAnimation
import com.example.studio.model.ExportRangeMode
import com.example.studio.model.KineticProject
import androidx.compose.ui.graphics.drawscope.Stroke
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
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
import java.util.Locale
import kotlin.math.abs

@Composable
fun TimelineScrubber(
    project: KineticProject,
    selectedBlockId: String?,
    selectedBlockIds: Set<String> = emptySet(),
    currentTimeSec: Float,
    isPlaying: Boolean,
    isLooping: Boolean,
    isLoadingAudio: Boolean,
    onTogglePlay: () -> Unit,
    onRestart: () -> Unit,
    onToggleLoop: () -> Unit,
    onToggleSnap: () -> Unit,
    onAddMarker: () -> Unit,
    onPickAudio: () -> Unit,
    onToggleAudioMute: () -> Unit,
    onRemoveAudio: () -> Unit,
    onSeek: (Float) -> Unit,
    onSelectBlock: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalDuration = project.totalDuration
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val audio = project.audioTrack

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(StudioSurface)
            .border(0.5.dp, StudioBorder)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Transport + Audio + Beat Marker [M] + Snap Controls Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("timeline_restart_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = stringResource(R.string.cd_restart),
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(KineticCyan)
                        .testTag("timeline_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = onTogglePlay,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = StudioObsidian,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onToggleLoop,
                    modifier = Modifier
                        .size(38.dp)
                        .testTag("timeline_loop_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = stringResource(R.string.cd_loop),
                        tint = if (isLooping) KineticCyan else TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Manual Beat Marker Drop Tool (Hotkey M)
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(KineticAmber.copy(alpha = 0.16f))
                        .border(0.8.dp, KineticAmber.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                        .clickable(onClick = onAddMarker)
                        .padding(horizontal = 7.dp)
                        .testTag("timeline_add_marker_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = "Drop beat marker (Hotkey M)",
                        tint = KineticAmber,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "M",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticAmber
                    )
                }

                // Snap-to-Markers Magnet toggle
                Box(
                    modifier = Modifier
                        .padding(start = 3.dp)
                        .size(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (project.snapToMarkers) KineticCyan.copy(alpha = 0.18f) else StudioSurfaceHigh
                        )
                        .border(
                            0.6.dp,
                            if (project.snapToMarkers) KineticCyan else StudioBorder,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable(onClick = onToggleSnap)
                        .testTag("timeline_snap_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CenterFocusStrong,
                        contentDescription = "Toggle timeline snapping to beat markers",
                        tint = if (project.snapToMarkers) KineticCyan else TextMuted,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Right side: Audio Upload chip + Timecode
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .height(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (audio != null) KineticMint.copy(alpha = 0.14f) else StudioSurfaceHigh
                        )
                        .border(
                            0.6.dp,
                            if (audio != null) KineticMint.copy(alpha = 0.65f) else StudioBorder,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable(onClick = onPickAudio)
                        .padding(horizontal = 7.dp)
                        .testTag("timeline_upload_audio_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AudioFile,
                        contentDescription = "Upload MP3 or WAV audio track",
                        tint = if (audio != null) KineticMint else TextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = when {
                            isLoadingAudio -> "Decoding..."
                            audio != null -> audio.displayName.take(10)
                            else -> "Audio"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (audio != null) KineticMint else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (audio != null) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(StudioSurfaceHigh)
                            .clickable(onClick = onToggleAudioMute),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (audio.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = "Mute or unmute audio",
                            tint = if (audio.isMuted) KineticCoral else KineticMint,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(StudioSurfaceHigh)
                            .clickable(onClick = onRemoveAudio),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Remove audio track",
                            tint = TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Text(
                    text = formatTimecode(currentTimeSec),
                    style = MaterialTheme.typography.labelMedium,
                    color = KineticCyan
                )
            }
        }

        // Combined Audio Waveform + Beat Markers + Multi-Lane Kinetic Blocks Scrubber Track
        val trackHeight = if (audio != null) 58.dp else 40.dp
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(RoundedCornerShape(6.dp))
                .background(StudioObsidian)
                .border(0.5.dp, StudioBorder, RoundedCornerShape(6.dp))
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(project, totalDuration) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        val t = ratio * totalDuration
                        onSeek(t)
                        val hit = project.blocks.lastOrNull { t in it.startTime..it.endTime }
                        if (hit != null) onSelectBlock(hit.id)
                    }
                }
                .pointerInput(totalDuration) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        val ratio = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                        onSeek(ratio * totalDuration)
                    }
                }
                .testTag("timeline_scrub_track")
        ) {
            val w = size.width
            val h = size.height
            val waveLaneH = if (audio != null) 22f else 0f

            // Top Waveform Lane (when audio track is uploaded)
            if (audio != null && audio.waveformPeaks.isNotEmpty()) {
                drawRect(
                    color = Color(0xFF0A1419),
                    topLeft = Offset.Zero,
                    size = Size(w, waveLaneH)
                )
                val peaks = audio.waveformPeaks
                val audioRatio = (audio.durationSec / totalDuration).coerceIn(0.05f, 1.5f)
                val waveW = (w * audioRatio).coerceAtMost(w)
                val barStep = waveW / peaks.size.toFloat()
                val midY = waveLaneH * 0.5f
                val waveColor = if (audio.isMuted) TextMuted.copy(alpha = 0.45f) else KineticMint.copy(alpha = 0.85f)

                peaks.forEachIndexed { idx, amp ->
                    val x = idx * barStep
                    if (x <= w) {
                        val halfBar = (amp * (waveLaneH * 0.44f)).coerceAtLeast(1.2f)
                        drawLine(
                            color = waveColor,
                            start = Offset(x, midY - halfBar),
                            end = Offset(x, midY + halfBar),
                            strokeWidth = (barStep * 0.72f).coerceIn(1.2f, 3.2f)
                        )
                    }
                }
                drawLine(
                    color = StudioBorder,
                    start = Offset(0f, waveLaneH),
                    end = Offset(w, waveLaneH),
                    strokeWidth = 1f
                )
            }

            // Second tick marks
            val secCount = totalDuration.toInt().coerceAtLeast(1)
            for (s in 1..secCount) {
                val tx = (s / totalDuration) * w
                drawLine(
                    color = StudioBorder.copy(alpha = 0.6f),
                    start = Offset(tx, waveLaneH),
                    end = Offset(tx, h),
                    strokeWidth = 1f
                )
            }

            // Kinetic block lane pills
            val blocksTop = waveLaneH + 4f
            val blocksAvailH = (h - blocksTop - 4f).coerceAtLeast(14f)
            val laneCount = 2
            val laneH = (blocksAvailH - 2f) / laneCount
            project.blocks.forEachIndexed { idx, block ->
                val x1 = (block.startTime / totalDuration) * w
                val x2 = (block.endTime / totalDuration).coerceAtMost(1f) * w
                val lane = idx % laneCount
                val y = blocksTop + lane * (laneH + 2f)
                val isPrimary = block.id == selectedBlockId
                val isMultiSelected = block.id in selectedBlockIds
                val blockColor = Color(block.colorHex)
                val barW = (x2 - x1).coerceAtLeast(6f)

                drawRoundRect(
                    color = blockColor.copy(
                        alpha = when {
                            isPrimary -> 0.90f
                            isMultiSelected -> 0.72f
                            else -> 0.34f
                        }
                    ),
                    topLeft = Offset(x1, y),
                    size = Size(barW, laneH),
                    cornerRadius = CornerRadius(4f, 4f)
                )

                if (isMultiSelected || isPrimary) {
                    drawRoundRect(
                        color = if (isPrimary) Color.White.copy(alpha = 0.9f) else KineticCyan,
                        topLeft = Offset(x1, y),
                        size = Size(barW, laneH),
                        cornerRadius = CornerRadius(4f, 4f),
                        style = Stroke(width = if (isPrimary) 1.6f else 1.2f)
                    )
                }

                // Draw real keyframe diamonds along this block bar
                val kfTimes = block.allKeyframeTimes()
                if (kfTimes.isNotEmpty()) {
                    val midY = y + laneH * 0.5f
                    for (kt in kfTimes) {
                        val kx = ((kt / totalDuration).coerceIn(0f, 1f)) * w
                        val d = 3.2f
                        val diamond = Path().apply {
                            moveTo(kx, midY - d)
                            lineTo(kx + d, midY)
                            lineTo(kx, midY + d)
                            lineTo(kx - d, midY)
                            close()
                        }
                        drawPath(
                            path = diamond,
                            color = if (isPrimary || isMultiSelected) KineticCyan else KineticViolet.copy(alpha = 0.85f)
                        )
                    }
                }

                if (block.breakExitAnimation != BreakExitAnimation.NONE) {
                    drawCircle(
                        color = KineticCoral,
                        radius = 3.2f,
                        center = Offset(x2.coerceIn(4f, w - 4f), y + laneH * 0.5f)
                    )
                }
            }

            // Master Camera keyframes strip along top edge of blocks lane
            for (ckf in project.camera.keyframes) {
                val cx = ((ckf.timeSec / totalDuration).coerceIn(0f, 1f)) * w
                val cy = waveLaneH + 4f
                val d = 4.2f
                val camDiamond = Path().apply {
                    moveTo(cx, cy - d)
                    lineTo(cx + d, cy)
                    lineTo(cx, cy + d)
                    lineTo(cx - d, cy)
                    close()
                }
                drawPath(path = camDiamond, color = KineticViolet)
            }

            // Visual Beat Markers (golden vertical snap lines + top diamond flags)
            for (marker in project.markers) {
                val mx = ((marker.timeSec / totalDuration).coerceIn(0f, 1f)) * w
                val isSnapped = abs(marker.timeSec - currentTimeSec) < 0.03f
                val mColor = if (isSnapped) Color.White else KineticAmber

                drawLine(
                    color = mColor.copy(alpha = if (isSnapped) 0.95f else 0.65f),
                    start = Offset(mx, 0f),
                    end = Offset(mx, h),
                    strokeWidth = if (isSnapped) 2.2f else 1.4f
                )

                val flag = Path().apply {
                    moveTo(mx, 0f)
                    lineTo(mx + 5.5f, 5.5f)
                    lineTo(mx, 11f)
                    lineTo(mx - 5.5f, 5.5f)
                    close()
                }
                drawPath(path = flag, color = mColor)
            }

            // Work Area Range overlay (when ExportRangeMode.WORK_AREA is active)
            if (project.exportSettings.rangeMode == ExportRangeMode.WORK_AREA) {
                val (workStart, workEnd) = project.resolvedExportRange()
                val sx = ((workStart / totalDuration).coerceIn(0f, 1f)) * w
                val ex = ((workEnd / totalDuration).coerceIn(0f, 1f)) * w

                if (sx > 0f) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.52f),
                        topLeft = Offset.Zero,
                        size = Size(sx, h)
                    )
                }
                if (ex < w) {
                    drawRect(
                        color = Color.Black.copy(alpha = 0.52f),
                        topLeft = Offset(ex, 0f),
                        size = Size(w - ex, h)
                    )
                }
                // Top cyan Work Area span bar + In/Out bracket lines
                drawLine(
                    color = KineticCyan.copy(alpha = 0.9f),
                    start = Offset(sx, 1.5f),
                    end = Offset(ex, 1.5f),
                    strokeWidth = 3f
                )
                drawLine(
                    color = KineticCyan.copy(alpha = 0.85f),
                    start = Offset(sx, 0f),
                    end = Offset(sx, h),
                    strokeWidth = 2f
                )
                drawLine(
                    color = KineticCyan.copy(alpha = 0.85f),
                    start = Offset(ex, 0f),
                    end = Offset(ex, h),
                    strokeWidth = 2f
                )
            }

            // Playhead vertical line + top cap
            val playheadX = ((currentTimeSec / totalDuration).coerceIn(0f, 1f)) * w
            drawLine(
                color = KineticCyan,
                start = Offset(playheadX, 0f),
                end = Offset(playheadX, h),
                strokeWidth = 2.5f
            )
            drawCircle(
                color = KineticCyan,
                radius = 4.8f,
                center = Offset(playheadX, 5f)
            )
        }
    }
}

fun formatTimecode(sec: Float): String {
    val clamped = sec.coerceAtLeast(0f)
    val mins = (clamped / 60f).toInt()
    val remSec = clamped % 60f
    return String.format(Locale.US, "%02d:%05.2f", mins, remSec)
}
