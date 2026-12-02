package com.example.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.studio.engine.CameraState
import com.example.studio.engine.KineticCanvasRenderer
import com.example.studio.engine.SolvedBlockTransform
import com.example.studio.model.BackgroundMode
import com.example.studio.model.KineticProject
import com.example.studio.model.MatteMode
import com.example.studio.model.MotionHandleKind
import com.example.ui.theme.KineticAmber
import com.example.ui.theme.KineticCoral
import com.example.ui.theme.KineticCyan
import com.example.ui.theme.KineticMint
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurface
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private data class ActiveBezierDrag(
    val blockId: String,
    val keyframeId: String,
    val handleKind: MotionHandleKind
)

private data class ActiveImpactDrag(
    val blockId: String
)

@Composable
fun StudioCanvasPreview(
    project: KineticProject,
    selectedBlockId: String?,
    selectedBlockIds: Set<String>,
    isMultiSelectMode: Boolean,
    isShiftHeld: Boolean,
    isCtrlOrMetaHeld: Boolean,
    renderer: KineticCanvasRenderer,
    currentTimeSec: Float,
    isPlaying: Boolean,
    onAdvancePlayback: (Float) -> Unit,
    onTogglePlay: () -> Unit,
    onPauseForDrag: () -> Unit,
    onToggleSafeGuides: () -> Unit,
    onBeginDragTransaction: () -> Unit,
    onEndDragTransaction: () -> Unit,
    onDragMotionHandle: (blockId: String, keyframeId: String, kind: MotionHandleKind, localX: Float, localY: Float) -> Unit,
    onDragImpactPoint: (blockId: String, normX: Float, normY: Float) -> Unit,
    onSelectBlockOnCanvas: (blockId: String, toggleMulti: Boolean, rangeSelect: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (lastNanos != 0L) {
                    val deltaSec = ((frameNanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    onAdvancePlayback(deltaSec)
                }
                lastNanos = frameNanos
            }
        }
    }

    var hudZoom by remember { mutableFloatStateOf(1f) }
    var hudRot by remember { mutableFloatStateOf(0f) }
    var canvasPxSize by remember { mutableStateOf(IntSize(1, 1)) }
    var lastCamera by remember { mutableStateOf<CameraState?>(null) }
    var lastSolvedBlocks by remember { mutableStateOf<List<SolvedBlockTransform>>(emptyList()) }
    var activeDrag by remember { mutableStateOf<ActiveBezierDrag?>(null) }
    var activeImpactDrag by remember { mutableStateOf<ActiveImpactDrag?>(null) }

    val latestSelectedId by rememberUpdatedState(selectedBlockId)
    val latestMultiMode by rememberUpdatedState(isMultiSelectMode)
    val latestShiftHeld by rememberUpdatedState(isShiftHeld)
    val latestCtrlHeld by rememberUpdatedState(isCtrlOrMetaHeld)
    val latestIsPlaying by rememberUpdatedState(isPlaying)
    val latestOnDrag by rememberUpdatedState(onDragMotionHandle)
    val latestOnDragImpact by rememberUpdatedState(onDragImpactPoint)
    val latestOnPause by rememberUpdatedState(onPauseForDrag)
    val latestOnTogglePlay by rememberUpdatedState(onTogglePlay)
    val latestOnBeginTx by rememberUpdatedState(onBeginDragTransaction)
    val latestOnEndTx by rememberUpdatedState(onEndDragTransaction)
    val latestOnSelectBlock by rememberUpdatedState(onSelectBlockOnCanvas)

    fun screenToBlockLocal(
        screenPos: Offset,
        cam: CameraState,
        solved: SolvedBlockTransform
    ): Pair<Float, Float> {
        val w = canvasPxSize.width.toFloat().coerceAtLeast(1f)
        val h = canvasPxSize.height.toFloat().coerceAtLeast(1f)

        // Invert camera transform: translate(w/2 + shake) -> scale(zoom) -> rotate(-camRot) -> translate(-camX, -camY)
        val dx = (screenPos.x - (w * 0.5f + cam.shakeX)) / cam.zoom.coerceAtLeast(0.05f)
        val dy = (screenPos.y - (h * 0.5f + cam.shakeY)) / cam.zoom.coerceAtLeast(0.05f)
        val camRad = cam.rotationDeg * (PI.toFloat() / 180f)
        val worldX = dx * cos(camRad) - dy * sin(camRad) + cam.x
        val worldY = dx * sin(camRad) + dy * cos(camRad) + cam.y

        // Invert block base transform: translate(baseWorld) -> rotate(worldRotationDeg)
        val bx = worldX - solved.baseWorldX
        val by = worldY - solved.baseWorldY
        val invBlockRad = -solved.worldRotationDeg * (PI.toFloat() / 180f)
        val localX = bx * cos(invBlockRad) - by * sin(invBlockRad)
        val localY = bx * sin(invBlockRad) + by * cos(invBlockRad)
        return localX to localY
    }

    fun blockLocalToScreen(
        localX: Float,
        localY: Float,
        cam: CameraState,
        solved: SolvedBlockTransform
    ): Offset {
        val w = canvasPxSize.width.toFloat().coerceAtLeast(1f)
        val h = canvasPxSize.height.toFloat().coerceAtLeast(1f)

        val blkRad = solved.worldRotationDeg * (PI.toFloat() / 180f)
        val worldX = solved.baseWorldX + localX * cos(blkRad) - localY * sin(blkRad)
        val worldY = solved.baseWorldY + localX * sin(blkRad) + localY * cos(blkRad)

        val relX = worldX - cam.x
        val relY = worldY - cam.y
        val negCamRad = -cam.rotationDeg * (PI.toFloat() / 180f)
        val rx = relX * cos(negCamRad) - relY * sin(negCamRad)
        val ry = relX * sin(negCamRad) + relY * cos(negCamRad)

        return Offset(
            x = w * 0.5f + cam.shakeX + rx * cam.zoom,
            y = h * 0.5f + cam.shakeY + ry * cam.zoom
        )
    }

    fun hitTestMotionHandle(touchPos: Offset): ActiveBezierDrag? {
        val cam = lastCamera ?: return null
        val selId = latestSelectedId ?: return null
        val solved = lastSolvedBlocks.firstOrNull { it.block.id == selId } ?: return null
        val kfs = solved.block.positionKeyframes.sortedBy { it.timeSec }
        if (kfs.size < 2) return null

        val hitRadiusPx = 46f
        var bestDist = hitRadiusPx
        var bestHit: ActiveBezierDrag? = null

        // Prioritize Bezier tangent handles first so handles close to anchors are easy to grab
        for (i in 0 until kfs.lastIndex) {
            val k0 = kfs[i]
            val k1 = kfs[i + 1]

            val outScreen = blockLocalToScreen(k0.offsetX + k0.handleOutX, k0.offsetY + k0.handleOutY, cam, solved)
            val dOut = hypot(touchPos.x - outScreen.x, touchPos.y - outScreen.y)
            if (dOut < bestDist) {
                bestDist = dOut
                bestHit = ActiveBezierDrag(solved.block.id, k0.id, MotionHandleKind.HANDLE_OUT)
            }

            val inScreen = blockLocalToScreen(k1.offsetX + k1.handleInX, k1.offsetY + k1.handleInY, cam, solved)
            val dIn = hypot(touchPos.x - inScreen.x, touchPos.y - inScreen.y)
            if (dIn < bestDist) {
                bestDist = dIn
                bestHit = ActiveBezierDrag(solved.block.id, k1.id, MotionHandleKind.HANDLE_IN)
            }
        }

        if (bestHit != null) return bestHit

        // Check keyframe anchor diamonds
        for (kf in kfs) {
            val ancScreen = blockLocalToScreen(kf.offsetX, kf.offsetY, cam, solved)
            val dAnc = hypot(touchPos.x - ancScreen.x, touchPos.y - ancScreen.y)
            if (dAnc < bestDist) {
                bestDist = dAnc
                bestHit = ActiveBezierDrag(solved.block.id, kf.id, MotionHandleKind.ANCHOR)
            }
        }
        return bestHit
    }

    fun hitTestImpactPoint(touchPos: Offset): ActiveImpactDrag? {
        val cam = lastCamera ?: return null
        val selId = latestSelectedId ?: return null
        val solved = lastSolvedBlocks.firstOrNull { it.block.id == selId } ?: return null
        val shatter = solved.block.destructionFx.shatter
        if (!shatter.enabled) return null

        val lx = shatter.impactX.coerceIn(-1.2f, 1.2f) * (solved.raster.textWidth * 0.5f)
        val ly = shatter.impactY.coerceIn(-1.2f, 1.2f) * (solved.raster.textHeight * 0.5f)
        val screenPt = blockLocalToScreen(lx, ly, cam, solved)
        val d = hypot(touchPos.x - screenPt.x, touchPos.y - screenPt.y)
        return if (d < 54f) ActiveImpactDrag(solved.block.id) else null
    }

    fun hitTestBlockAt(touchPos: Offset): String? {
        val cam = lastCamera ?: return null
        val blocks = lastSolvedBlocks
        // Search topmost rendered layer first
        for (i in blocks.lastIndex downTo 0) {
            val solved = blocks[i]
            val (lx, ly) = screenToBlockLocal(touchPos, cam, solved)
            val halfW = solved.raster.textWidth * 0.5f + 22f
            val halfH = solved.raster.textHeight * 0.5f + 18f
            if (kotlin.math.abs(lx) <= halfW && kotlin.math.abs(ly) <= halfH) {
                return solved.block.id
            }
        }
        return null
    }

    val selectedBlock = project.blocks.firstOrNull { it.id == selectedBlockId }
    val hasMotionPath = (selectedBlock?.positionKeyframes?.size ?: 0) >= 2
    val hasMatte = (selectedBlock?.matteMode ?: MatteMode.NONE) != MatteMode.NONE
    val hasDestructionFx = selectedBlock?.destructionFx?.hasAnyActiveEffect() == true
    val hasShatterImpact = selectedBlock?.destructionFx?.shatter?.enabled == true

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val containerAspect = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 16f / 9f
        val targetRatio = project.aspectRatio.ratio
        val frameModifier = if (containerAspect > targetRatio) {
            Modifier
                .fillMaxHeight()
                .aspectRatio(targetRatio)
        } else {
            Modifier
                .fillMaxWidth()
                .aspectRatio(targetRatio)
        }

        Box(
            modifier = frameModifier
                .clip(RoundedCornerShape(10.dp))
                .border(
                    width = 1.dp,
                    color = when {
                        activeDrag != null || activeImpactDrag != null -> KineticCoral
                        isPlaying -> KineticCyan.copy(alpha = 0.55f)
                        else -> StudioBorder
                    },
                    shape = RoundedCornerShape(10.dp)
                )
                .onSizeChanged { canvasPxSize = it }
                .pointerInput(Unit) {
                    detectTapGestures { tapOffset ->
                        if (hitTestImpactPoint(tapOffset) != null) return@detectTapGestures
                        if (hitTestMotionHandle(tapOffset) != null) return@detectTapGestures
                        val wantsCanvasSelect = latestShiftHeld || latestCtrlHeld || latestMultiMode || !latestIsPlaying
                        if (wantsCanvasSelect) {
                            val hitBlockId = hitTestBlockAt(tapOffset)
                            if (hitBlockId != null) {
                                latestOnSelectBlock(
                                    hitBlockId,
                                    latestCtrlHeld || latestMultiMode,
                                    latestShiftHeld
                                )
                                return@detectTapGestures
                            }
                        }
                        latestOnTogglePlay()
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { startOffset ->
                            val impactHit = hitTestImpactPoint(startOffset)
                            if (impactHit != null) {
                                activeImpactDrag = impactHit
                                latestOnPause()
                                latestOnBeginTx()
                                return@detectDragGestures
                            }
                            val hit = hitTestMotionHandle(startOffset)
                            if (hit != null) {
                                activeDrag = hit
                                latestOnPause()
                                latestOnBeginTx()
                            }
                        },
                        onDragEnd = {
                            if (activeImpactDrag != null) {
                                activeImpactDrag = null
                                latestOnEndTx()
                            }
                            if (activeDrag != null) {
                                activeDrag = null
                                latestOnEndTx()
                            }
                        },
                        onDragCancel = {
                            if (activeImpactDrag != null) {
                                activeImpactDrag = null
                                latestOnEndTx()
                            }
                            if (activeDrag != null) {
                                activeDrag = null
                                latestOnEndTx()
                            }
                        },
                        onDrag = { change, _ ->
                            val impact = activeImpactDrag
                            if (impact != null) {
                                val cam = lastCamera ?: return@detectDragGestures
                                val solved = lastSolvedBlocks.firstOrNull { it.block.id == impact.blockId }
                                    ?: return@detectDragGestures
                                change.consume()
                                val (lx, ly) = screenToBlockLocal(change.position, cam, solved)
                                val halfW = (solved.raster.textWidth * 0.5f).coerceAtLeast(24f)
                                val halfH = (solved.raster.textHeight * 0.5f).coerceAtLeast(18f)
                                latestOnDragImpact(
                                    impact.blockId,
                                    (lx / halfW).coerceIn(-1.2f, 1.2f),
                                    (ly / halfH).coerceIn(-1.2f, 1.2f)
                                )
                                return@detectDragGestures
                            }
                            val drag = activeDrag ?: return@detectDragGestures
                            val cam = lastCamera ?: return@detectDragGestures
                            val solved = lastSolvedBlocks.firstOrNull { it.block.id == drag.blockId }
                                ?: return@detectDragGestures
                            change.consume()
                            val (lx, ly) = screenToBlockLocal(change.position, cam, solved)
                            latestOnDrag(drag.blockId, drag.keyframeId, drag.handleKind, lx, ly)
                        }
                    )
                }
                .testTag("canvas_preview_stage")
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawIntoCanvas { composeCanvas ->
                    val res = renderer.renderFrame(
                        canvas = composeCanvas.nativeCanvas,
                        width = size.width,
                        height = size.height,
                        project = project,
                        timeSec = currentTimeSec,
                        isPreview = true,
                        selectedBlockId = selectedBlockId,
                        selectedBlockIds = selectedBlockIds
                    )
                    hudZoom = res.camera.zoom
                    hudRot = res.camera.rotationDeg
                    lastCamera = res.camera
                    lastSolvedBlocks = res.solvedBlocks
                }
            }

            // Top-left technical telemetry & gizmo status HUD
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(StudioSurface.copy(alpha = 0.80f))
                    .border(0.5.dp, StudioBorder, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (project.isRtl) "RTL AR" else "LTR EN",
                    style = MaterialTheme.typography.labelSmall,
                    color = KineticCyan
                )
                Text(
                    text = String.format(Locale.US, "Z %.2fx", hudZoom),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (hudRot.roundToInt() != 0) {
                    Text(
                        text = "${hudRot.roundToInt()}°",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticAmber
                    )
                }
                if (activeImpactDrag != null) {
                    Text(
                        text = "DRAGGING IMPACT",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCoral
                    )
                } else if (activeDrag != null) {
                    Text(
                        text = "DRAGGING BEZIER",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCoral
                    )
                } else if (hasShatterImpact) {
                    Text(
                        text = "IMPACT",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCoral
                    )
                } else if (hasMotionPath) {
                    Text(
                        text = "PATH",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCoral
                    )
                }
                if (hasDestructionFx && !hasShatterImpact) {
                    Text(
                        text = "BREAK FX",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCoral
                    )
                }
                if (selectedBlockIds.size >= 2) {
                    Text(
                        text = "${selectedBlockIds.size} SEL",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticCyan
                    )
                }
                if (hasMatte) {
                    Text(
                        text = "MATTE",
                        style = MaterialTheme.typography.labelSmall,
                        color = KineticAmber
                    )
                }
                if (project.backgroundMode == BackgroundMode.CHROMA_GREEN) {
                    Text(text = "KEY", style = MaterialTheme.typography.labelSmall, color = KineticMint)
                } else if (project.backgroundMode == BackgroundMode.TRANSPARENT_ALPHA) {
                    Text(text = "ALPHA", style = MaterialTheme.typography.labelSmall, color = KineticAmber)
                }
            }

            // Top-right safe guides toggle
            IconButton(
                onClick = onToggleSafeGuides,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(48.dp)
                    .testTag("toggle_safe_guides_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(StudioSurface.copy(alpha = 0.75f))
                        .border(
                            0.5.dp,
                            if (project.camera.showSafeGuides) KineticCyan else StudioBorder,
                            RoundedCornerShape(6.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (project.camera.showSafeGuides) Icons.Rounded.GridOn else Icons.Outlined.GridOn,
                        contentDescription = stringResource(R.string.cd_safe_guides),
                        tint = if (project.camera.showSafeGuides) KineticCyan else Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
