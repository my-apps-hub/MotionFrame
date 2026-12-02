package com.example.studio.engine

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import com.example.studio.model.BackgroundMode
import com.example.studio.model.BreakExitAnimation
import com.example.studio.model.EnterAnimation
import com.example.studio.model.ExportBackgroundOverride
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticProject
import com.example.studio.model.LayerBlendMode
import com.example.studio.model.MatteMode
import com.example.studio.model.ProMotionParam
import com.example.studio.model.ShapeLayerType
import com.example.studio.model.containsArabic
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class RenderFrameResult(
    val camera: CameraState,
    val solvedBlocks: List<SolvedBlockTransform>
)

/**
 * Shared 2D Canvas rendering engine supporting:
 * - Dynamic deterministic Stage Background Studio (Spotlight, Gradient Aura, Motion Grids, Custom Image, Grain & Vignette)
 *   with 1-click Export Studio Transparent Alpha / Chroma Key override
 * - Rich Arabic-safe offscreen bitmap typography, Highlight/Badge Boxes with keyframeable wipe width, Slice Split & Shatter Break
 * - Interactive Clip / Reveal Mask Boxes & Shape Layer Track Mattes (Alpha & Alpha Inverted via PorterDuff)
 * - Live on-canvas Bezier Motion Path visualization with timing dots & draggable control handles (preview only)
 */
class KineticCanvasRenderer(
    private val bitmapCache: WordBitmapCache,
    private val stageRenderer: StageBackgroundRenderer? = null
) {
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(65, 0, 229, 255)
        strokeWidth = 1.4f
        style = Paint.Style.STROKE
    }
    private val slashFlashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val matteDstInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val matteDstOutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }
    private val maskGizmoStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f
        pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
    }
    private val motionPathCurvePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(215, 0, 229, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
    }
    private val motionHandleLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 255, 82, 82)
        style = Paint.Style.STROKE
        strokeWidth = 1.8f
    }
    private val motionDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val shapeVisiblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val multiBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(235, 0, 229, 255)
        style = Paint.Style.STROKE
        strokeWidth = 2.2f
    }
    private val multiSubBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(135, 255, 179, 0)
        style = Paint.Style.STROKE
        strokeWidth = 1.6f
        pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
    }
    private val multiHandleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0, 229, 255)
        style = Paint.Style.FILL
    }
    private val multiLabelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(215, 10, 14, 22)
        style = Paint.Style.FILL
    }
    private val multiLabelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0, 229, 255)
        textSize = 22f
        isFakeBoldText = true
    }
    private val checkerLight = Paint().apply { color = Color.rgb(34, 39, 50) }
    private val checkerDark = Paint().apply { color = Color.rgb(22, 26, 35) }
    private val bitmapPool = OffscreenBitmapPool()
    private val destructionEngine = DestructionFxEngine(bitmapPool)
    private val proMotionEngine = ProMotionEngine(bitmapPool)
    private val cinematicEngine = CinematicFxEngine(bitmapPool)
    private val echoTintLayerPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val blendLayerPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    fun releasePools() {
        bitmapPool.clear()
    }
    private val impactRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(190, 255, 82, 82)
        style = Paint.Style.STROKE
        strokeWidth = 2.0f
        pathEffect = DashPathEffect(floatArrayOf(10f, 7f), 0f)
    }
    private val impactCrossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(255, 82, 82)
        style = Paint.Style.STROKE
        strokeWidth = 2.6f
        strokeCap = Paint.Cap.ROUND
    }
    private val impactCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(0, 229, 255)
        style = Paint.Style.FILL
    }

    fun renderFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        project: KineticProject,
        timeSec: Float,
        isPreview: Boolean,
        selectedBlockId: String? = null,
        selectedBlockIds: Set<String> = emptySet()
    ): RenderFrameResult {
        val effectiveBgMode = resolveEffectiveBackgroundMode(project, isPreview)
        drawBackground(canvas, width, height, project, effectiveBgMode, timeSec, isPreview)

        val solvedBlocks = LayoutAndCameraSolver.solveBlocks(project, bitmapCache, timeSec)
        val camera = LayoutAndCameraSolver.solveCamera(
            project = project,
            solvedBlocks = solvedBlocks,
            timeSec = timeSec,
            viewportWidth = width,
            viewportHeight = height
        )

        canvas.save()
        canvas.translate(width * 0.5f + camera.shakeX, height * 0.5f + camera.shakeY)
        canvas.scale(camera.zoom, camera.zoom)
        canvas.rotate(-camera.rotationDeg)
        canvas.translate(-camera.x, -camera.y)

        // Render visible standalone Shape Layers (if toggled visible)
        for (shape in project.shapeLayers) {
            if (!shape.visibleAsLayer) continue
            val m = LayoutAndCameraSolver.evaluateMaskKeyframes(shape.keyframes, com.example.studio.model.EasingType.SNAPPY_EXPO, timeSec)
            shapeVisiblePaint.color = shape.colorHex
            canvas.save()
            canvas.translate(m.x, m.y)
            canvas.rotate(m.rotationDeg)
            drawMatteGeometry(canvas, shape.type, m.width, m.height, shapeVisiblePaint)
            canvas.restore()
        }

        // Draw every visible kinetic text block (with optional Track Matte / Clip Mask compositing)
        for (solved in solvedBlocks) {
            drawBlockWithOptionalMatte(
                canvas = canvas,
                solved = solved,
                project = project,
                timeSec = timeSec
            )
        }

        // Draw interactive Editor Gizmos (Multi-Select Combined Bounding Box + Mask + Motion Path) ONLY in preview mode!
        if (isPreview) {
            val effectiveSelectedIds = if (selectedBlockIds.isNotEmpty()) {
                selectedBlockIds
            } else if (selectedBlockId != null) {
                setOf(selectedBlockId)
            } else emptySet()

            if (effectiveSelectedIds.size >= 2) {
                drawMultiSelectBoundingBox(canvas, solvedBlocks, effectiveSelectedIds, timeSec, camera.zoom)
            }

            if (selectedBlockId != null) {
                val selectedSolved = solvedBlocks.firstOrNull { it.block.id == selectedBlockId }
                if (selectedSolved != null) {
                    drawMaskGizmoOverlay(canvas, selectedSolved, project, timeSec, camera.zoom)
                    drawMotionPathOverlay(canvas, selectedSolved, camera.zoom)
                    drawImpactPointGizmo(canvas, selectedSolved, timeSec, camera.zoom)
                }
            }
        }

        canvas.restore()

        // Global Finishing Overlay (Deterministic Film Grain + Edge Vignette) ONLY when Stage Studio background is active
        if (effectiveBgMode == BackgroundMode.DARK_STUDIO && stageRenderer != null) {
            stageRenderer.drawFinishingOverlays(canvas, width, height, project.stageBackground, timeSec)
        }

        if (isPreview && project.camera.showSafeGuides) {
            drawSafeGuides(canvas, width, height)
        }

        return RenderFrameResult(camera = camera, solvedBlocks = solvedBlocks)
    }

    private fun drawMultiSelectBoundingBox(
        canvas: Canvas,
        solvedBlocks: List<SolvedBlockTransform>,
        selectedIds: Set<String>,
        timeSec: Float,
        camZoom: Float
    ) {
        val selectedSolved = solvedBlocks.filter { it.block.id in selectedIds }
        if (selectedSolved.size < 2) return

        val invZ = 1f / camZoom.coerceAtLeast(0.35f)
        multiBoxPaint.strokeWidth = 2.2f * invZ
        multiSubBoxPaint.strokeWidth = 1.5f * invZ

        var minX = Float.POSITIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        for (item in selectedSolved) {
            val blk = item.block
            val effT = (timeSec - blk.followDelaySec).coerceAtLeast(0f)
            val mScale = (LayoutAndCameraSolver.evaluateScalarTrack(
                blk.scaleKeyframes, blk.easing, effT, 100f, blk.customBezier, blk.proMotion.spring
            ) / 100f).coerceIn(0.05f, 5f)
            val mRot = LayoutAndCameraSolver.evaluateScalarTrack(
                blk.rotationKeyframes, blk.easing, effT, 0f, blk.customBezier, blk.proMotion.spring
            )
            val hw = item.raster.textWidth * 0.5f * mScale
            val hh = item.raster.textHeight * 0.5f * mScale
            val cx = item.worldX + item.pushOffsetX
            val cy = item.worldY + item.pushOffsetY
            val totalRot = item.worldRotationDeg + mRot

            // Individual dashed frame
            canvas.save()
            canvas.translate(cx, cy)
            canvas.rotate(totalRot)
            canvas.drawRect(-hw, -hh, hw, hh, multiSubBoxPaint)
            canvas.restore()

            val rad = totalRot * (PI.toFloat() / 180f)
            val c = abs(cos(rad))
            val s = abs(sin(rad))
            val aabbHw = hw * c + hh * s
            val aabbHh = hw * s + hh * c
            if (cx - aabbHw < minX) minX = cx - aabbHw
            if (cx + aabbHw > maxX) maxX = cx + aabbHw
            if (cy - aabbHh < minY) minY = cy - aabbHh
            if (cy + aabbHh > maxY) maxY = cy + aabbHh
        }

        if (!minX.isFinite() || !minY.isFinite()) return

        val pad = 10f * invZ
        val boxRect = RectF(minX - pad, minY - pad, maxX + pad, maxY + pad)
        canvas.drawRect(boxRect, multiBoxPaint)

        // 8 bounding box control squares
        val hs = 5.5f * invZ
        val midX = boxRect.centerX()
        val midY = boxRect.centerY()
        val pts = listOf(
            boxRect.left to boxRect.top,
            midX to boxRect.top,
            boxRect.right to boxRect.top,
            boxRect.right to midY,
            boxRect.right to boxRect.bottom,
            midX to boxRect.bottom,
            boxRect.left to boxRect.bottom,
            boxRect.left to midY
        )
        for ((px, py) in pts) {
            canvas.drawRect(px - hs, py - hs, px + hs, py + hs, multiHandleFillPaint)
        }

        // Dimension & selection count pill above combined box
        val wPx = (maxX - minX).roundToInt().coerceAtLeast(1)
        val hPx = (maxY - minY).roundToInt().coerceAtLeast(1)
        val tag = "${selectedSolved.size} LAYERS · ${wPx}×${hPx}"
        multiLabelTextPaint.textSize = 18f * invZ
        val tw = multiLabelTextPaint.measureText(tag)
        val lh = 24f * invZ
        val lx = boxRect.left
        val ly = boxRect.top - lh - 6f * invZ
        canvas.drawRoundRect(
            RectF(lx, ly, lx + tw + 16f * invZ, ly + lh),
            5f * invZ,
            5f * invZ,
            multiLabelBgPaint
        )
        canvas.drawText(tag, lx + 8f * invZ, ly + lh * 0.72f, multiLabelTextPaint)
    }

    private fun resolveEffectiveBackgroundMode(project: KineticProject, isPreview: Boolean): BackgroundMode {
        if (isPreview) return project.backgroundMode
        return when (project.exportSettings.backgroundOverride) {
            ExportBackgroundOverride.USE_STAGE -> project.backgroundMode
            ExportBackgroundOverride.TRANSPARENT_ALPHA -> BackgroundMode.TRANSPARENT_ALPHA
            ExportBackgroundOverride.CHROMA_GREEN -> BackgroundMode.CHROMA_GREEN
            ExportBackgroundOverride.SOLID_COLOR -> BackgroundMode.CUSTOM_SOLID
        }
    }

    private fun drawBlockWithOptionalMatte(
        canvas: Canvas,
        solved: SolvedBlockTransform,
        project: KineticProject,
        timeSec: Float
    ) {
        val block = solved.block
        val matteMode = block.matteMode
        if (matteMode == MatteMode.NONE) {
            drawBlockWithOptionalEcho(canvas, solved, project, timeSec)
            return
        }

        val (maskEval, shapeType, isLocalToBlock) = when (matteMode) {
            MatteMode.MASK_BOX_ADD,
            MatteMode.MASK_BOX_INVERTED -> {
                val m = LayoutAndCameraSolver.evaluateMaskKeyframes(block.maskKeyframes, block.easing, timeSec)
                Triple(m, ShapeLayerType.RECTANGLE, true)
            }

            MatteMode.SHAPE_ALPHA,
            MatteMode.SHAPE_ALPHA_INVERTED -> {
                val shape = project.shapeLayers.firstOrNull { it.id == block.trackMatteShapeId }
                    ?: project.shapeLayers.firstOrNull()
                if (shape != null) {
                    val m = LayoutAndCameraSolver.evaluateMaskKeyframes(shape.keyframes, block.easing, timeSec)
                    Triple(m, shape.type, true)
                } else {
                    val m = LayoutAndCameraSolver.evaluateMaskKeyframes(block.maskKeyframes, block.easing, timeSec)
                    Triple(m, ShapeLayerType.RECTANGLE, true)
                }
            }

            MatteMode.NONE -> return
        }

        val layerBounds = RectF(
            solved.baseWorldX - 1800f,
            solved.baseWorldY - 1800f,
            solved.baseWorldX + 1800f,
            solved.baseWorldY + 1800f
        )
        val saveCount = canvas.saveLayer(layerBounds, null)
        try {
            drawBlockWithOptionalEcho(canvas, solved, project, timeSec)

            val xferPaint = when (matteMode) {
                MatteMode.MASK_BOX_ADD,
                MatteMode.SHAPE_ALPHA -> matteDstInPaint
                MatteMode.MASK_BOX_INVERTED,
                MatteMode.SHAPE_ALPHA_INVERTED -> matteDstOutPaint
                MatteMode.NONE -> matteDstInPaint
            }

            canvas.save()
            if (isLocalToBlock) {
                canvas.translate(solved.baseWorldX, solved.baseWorldY)
                canvas.rotate(solved.worldRotationDeg)
            }
            canvas.translate(maskEval.x, maskEval.y)
            canvas.rotate(maskEval.rotationDeg)
            drawMatteGeometry(canvas, shapeType, maskEval.width, maskEval.height, xferPaint)
            canvas.restore()
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    /**
     * Deterministically renders Kinetic Echo / Ghost Trails from past-time snapshots
     * strictly derived from `(timeSec - k * frameDelay / fps)` before drawing the live block.
     */
    private fun drawBlockWithOptionalEcho(
        canvas: Canvas,
        solved: SolvedBlockTransform,
        project: KineticProject,
        timeSec: Float
    ) {
        val block = solved.block
        val echo = block.proMotion.echo
        if (echo.enabled) {
            val effT = (timeSec - block.followDelaySec).coerceAtLeast(0f)
            val copies = proMotionEngine.evalParam(block, ProMotionParam.ECHO_COPIES, effT)
                .roundToInt()
                .coerceIn(0, 12)
            val frameDelay = proMotionEngine.evalParam(block, ProMotionParam.ECHO_FRAME_DELAY, effT)
                .coerceIn(0.25f, 12f)
            val opacityDecay = proMotionEngine.evalParam(block, ProMotionParam.ECHO_OPACITY_DECAY, effT)
                .coerceIn(0.12f, 0.96f)
            val fps = project.exportSettings.fps.coerceIn(24, 60).toFloat()
            val dtStep = frameDelay / fps

            if (copies > 0 && dtStep > 0.0005f) {
                val wRad = solved.worldRotationDeg * (PI.toFloat() / 180f)
                val cosW = cos(wRad)
                val sinW = sin(wRad)

                for (k in copies downTo 1) {
                    val tGhost = timeSec - k * dtStep
                    if (tGhost < block.startTime) continue
                    val ghostAlpha = opacityDecay.pow(k).coerceIn(0.02f, 0.95f)
                    val ghostEffT = (tGhost - block.followDelaySec).coerceAtLeast(0f)
                    val (mpX, mpY) = LayoutAndCameraSolver.evaluateMotionPath(
                        keyframes = block.positionKeyframes,
                        easing = block.easing,
                        timeSec = ghostEffT,
                        customBezier = block.customBezier,
                        spring = block.proMotion.spring
                    )
                    val gx = solved.baseWorldX + mpX * cosW - mpY * sinW + solved.pushOffsetX
                    val gy = solved.baseWorldY + mpX * sinW + mpY * cosW + solved.pushOffsetY

                    if (echo.tintEnabled) {
                        echoTintLayerPaint.colorFilter = PorterDuffColorFilter(
                            echo.tintColorHex,
                            PorterDuff.Mode.SRC_ATOP
                        )
                        val bounds = RectF(gx - 1200f, gy - 1200f, gx + 1200f, gy + 1200f)
                        val sc = canvas.saveLayer(bounds, echoTintLayerPaint)
                        try {
                            drawBlock(
                                canvas = canvas,
                                solved = solved,
                                projectRtl = project.isRtl,
                                timeSec = tGhost,
                                alphaMultiplier = ghostAlpha,
                                overrideWorldPos = gx to gy
                            )
                        } finally {
                            canvas.restoreToCount(sc)
                            echoTintLayerPaint.colorFilter = null
                        }
                    } else {
                        drawBlock(
                            canvas = canvas,
                            solved = solved,
                            projectRtl = project.isRtl,
                            timeSec = tGhost,
                            alphaMultiplier = ghostAlpha,
                            overrideWorldPos = gx to gy
                        )
                    }
                }
            }
        }

        drawBlock(canvas, solved, project.isRtl, timeSec)
    }

    private fun drawMatteGeometry(
        canvas: Canvas,
        type: ShapeLayerType,
        width: Float,
        height: Float,
        paint: Paint
    ) {
        val hw = width * 0.5f
        val hh = height * 0.5f
        when (type) {
            ShapeLayerType.RECTANGLE -> canvas.drawRect(-hw, -hh, hw, hh, paint)
            ShapeLayerType.ELLIPSE -> canvas.drawOval(-hw, -hh, hw, hh, paint)
            ShapeLayerType.ANGLED_BAR -> {
                val skew = height * 0.22f
                val path = Path().apply {
                    moveTo(-hw + skew, -hh)
                    lineTo(hw + skew, -hh)
                    lineTo(hw - skew, hh)
                    lineTo(-hw - skew, hh)
                    close()
                }
                canvas.drawPath(path, paint)
            }
        }
    }

    private fun drawMaskGizmoOverlay(
        canvas: Canvas,
        solved: SolvedBlockTransform,
        project: KineticProject,
        timeSec: Float,
        camZoom: Float
    ) {
        val block = solved.block
        if (block.matteMode == MatteMode.NONE) return

        val (maskEval, shapeType) = when (block.matteMode) {
            MatteMode.MASK_BOX_ADD,
            MatteMode.MASK_BOX_INVERTED -> {
                LayoutAndCameraSolver.evaluateMaskKeyframes(block.maskKeyframes, block.easing, timeSec) to ShapeLayerType.RECTANGLE
            }
            MatteMode.SHAPE_ALPHA,
            MatteMode.SHAPE_ALPHA_INVERTED -> {
                val shape = project.shapeLayers.firstOrNull { it.id == block.trackMatteShapeId }
                    ?: project.shapeLayers.firstOrNull()
                if (shape != null) {
                    LayoutAndCameraSolver.evaluateMaskKeyframes(shape.keyframes, block.easing, timeSec) to shape.type
                } else {
                    LayoutAndCameraSolver.evaluateMaskKeyframes(block.maskKeyframes, block.easing, timeSec) to ShapeLayerType.RECTANGLE
                }
            }
            MatteMode.NONE -> return
        }

        val invZ = 1f / camZoom.coerceAtLeast(0.35f)
        val isInverted = block.matteMode == MatteMode.MASK_BOX_INVERTED || block.matteMode == MatteMode.SHAPE_ALPHA_INVERTED
        maskGizmoStrokePaint.color = if (isInverted) Color.rgb(255, 82, 82) else Color.rgb(255, 179, 0)
        maskGizmoStrokePaint.strokeWidth = 2.2f * invZ

        canvas.save()
        canvas.translate(solved.baseWorldX, solved.baseWorldY)
        canvas.rotate(solved.worldRotationDeg)
        canvas.translate(maskEval.x, maskEval.y)
        canvas.rotate(maskEval.rotationDeg)
        drawMatteGeometry(canvas, shapeType, maskEval.width, maskEval.height, maskGizmoStrokePaint)

        val cross = 9f * invZ
        canvas.drawLine(-cross, 0f, cross, 0f, maskGizmoStrokePaint)
        canvas.drawLine(0f, -cross, 0f, cross, maskGizmoStrokePaint)
        canvas.restore()
    }

    private fun drawMotionPathOverlay(
        canvas: Canvas,
        solved: SolvedBlockTransform,
        camZoom: Float
    ) {
        val kfs = solved.block.positionKeyframes.sortedBy { it.timeSec }
        if (kfs.size < 2) return

        val invZ = 1f / camZoom.coerceAtLeast(0.35f)
        motionPathCurvePaint.strokeWidth = 2.4f * invZ
        motionHandleLinePaint.strokeWidth = 1.8f * invZ

        canvas.save()
        canvas.translate(solved.baseWorldX, solved.baseWorldY)
        canvas.rotate(solved.worldRotationDeg)

        for (i in 0 until kfs.lastIndex) {
            val k0 = kfs[i]
            val k1 = kfs[i + 1]

            val spline = Path().apply {
                moveTo(k0.offsetX, k0.offsetY)
                cubicTo(
                    k0.offsetX + k0.handleOutX,
                    k0.offsetY + k0.handleOutY,
                    k1.offsetX + k1.handleInX,
                    k1.offsetY + k1.handleInY,
                    k1.offsetX,
                    k1.offsetY
                )
            }
            canvas.drawPath(spline, motionPathCurvePaint)

            motionDotPaint.color = Color.argb(175, 0, 229, 255)
            val tickSteps = 14
            for (s in 1 until tickSteps) {
                val rawT = s / tickSteps.toFloat()
                val u = EasingFunctions.evaluate(solved.block.easing, rawT)
                val (tx, ty) = LayoutAndCameraSolver.evalCubicBezier2D(k0, k1, u)
                canvas.drawCircle(tx, ty, 2.8f * invZ, motionDotPaint)
            }

            val hOutX = k0.offsetX + k0.handleOutX
            val hOutY = k0.offsetY + k0.handleOutY
            val hInX = k1.offsetX + k1.handleInX
            val hInY = k1.offsetY + k1.handleInY

            canvas.drawLine(k0.offsetX, k0.offsetY, hOutX, hOutY, motionHandleLinePaint)
            canvas.drawLine(k1.offsetX, k1.offsetY, hInX, hInY, motionHandleLinePaint)

            motionDotPaint.color = Color.rgb(255, 82, 82)
            canvas.drawCircle(hOutX, hOutY, 8.5f * invZ, motionDotPaint)
            canvas.drawCircle(hInX, hInY, 8.5f * invZ, motionDotPaint)
            motionDotPaint.color = Color.WHITE
            canvas.drawCircle(hOutX, hOutY, 3.2f * invZ, motionDotPaint)
            canvas.drawCircle(hInX, hInY, 3.2f * invZ, motionDotPaint)
        }

        val dSize = 9.5f * invZ
        for (k in kfs) {
            val diamond = Path().apply {
                moveTo(k.offsetX, k.offsetY - dSize)
                lineTo(k.offsetX + dSize, k.offsetY)
                lineTo(k.offsetX, k.offsetY + dSize)
                lineTo(k.offsetX - dSize, k.offsetY)
                close()
            }
            motionDotPaint.color = Color.rgb(0, 229, 255)
            canvas.drawPath(diamond, motionDotPaint)
            motionDotPaint.color = Color.rgb(10, 14, 22)
            canvas.drawCircle(k.offsetX, k.offsetY, 3f * invZ, motionDotPaint)
        }

        canvas.restore()
    }

    private fun drawBackground(
        canvas: Canvas,
        width: Float,
        height: Float,
        project: KineticProject,
        effectiveMode: BackgroundMode,
        timeSec: Float,
        isPreview: Boolean
    ) {
        when (effectiveMode) {
            BackgroundMode.DARK_STUDIO -> {
                if (stageRenderer != null) {
                    stageRenderer.drawStageBackground(
                        canvas = canvas,
                        width = width,
                        height = height,
                        config = project.stageBackground,
                        timeSec = timeSec,
                        totalDuration = project.totalDuration
                    )
                } else {
                    bgPaint.shader = null
                    bgPaint.color = project.stageBackground.baseColorHex
                    canvas.drawRect(0f, 0f, width, height, bgPaint)
                }
            }

            BackgroundMode.CUSTOM_SOLID -> {
                bgPaint.shader = null
                bgPaint.color = project.customBgColor
                canvas.drawRect(0f, 0f, width, height, bgPaint)
            }

            BackgroundMode.CHROMA_GREEN -> {
                bgPaint.shader = null
                bgPaint.color = Color.rgb(0, 255, 0)
                canvas.drawRect(0f, 0f, width, height, bgPaint)
            }

            BackgroundMode.TRANSPARENT_ALPHA -> {
                if (isPreview) {
                    val cell = (minOf(width, height) / 22f).coerceIn(14f, 36f)
                    canvas.drawRect(0f, 0f, width, height, checkerDark)
                    var y = 0f
                    var row = 0
                    while (y < height) {
                        var x = if (row % 2 == 0) 0f else cell
                        while (x < width) {
                            canvas.drawRect(x, y, x + cell, y + cell, checkerLight)
                            x += cell * 2f
                        }
                        y += cell
                        row++
                    }
                } else {
                    canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
                }
            }
        }
    }

    private fun drawBlock(
        canvas: Canvas,
        solved: SolvedBlockTransform,
        projectRtl: Boolean,
        timeSec: Float,
        alphaMultiplier: Float = 1f,
        overrideWorldPos: Pair<Float, Float>? = null
    ) {
        val block = solved.block
        val age = timeSec - block.startTime
        if (age < 0f) return

        val exitDuration = when (block.breakExitAnimation) {
            BreakExitAnimation.SHATTER_BREAK -> 0.68f
            BreakExitAnimation.SLICE_HORIZONTAL,
            BreakExitAnimation.SLICE_DIAGONAL -> 0.54f
            BreakExitAnimation.PUSH_OUT,
            BreakExitAnimation.MASK_WIPE_OUT -> 0.42f
            BreakExitAnimation.NONE -> 0f
        }

        val exitAge = timeSec - block.endTime
        if (block.breakExitAnimation != BreakExitAnimation.NONE && exitAge >= exitDuration) {
            return
        }

        val effectiveBlockTime = (timeSec - block.followDelaySec).coerceAtLeast(0f)
        val customBez = block.customBezier
        val springCfg = block.proMotion.spring
        val manualScale = (LayoutAndCameraSolver.evaluateScalarTrack(
            block.scaleKeyframes, block.easing, effectiveBlockTime, 100f, customBez, springCfg
        ) / 100f).coerceIn(0.05f, 5.0f)
        val manualRotDeg = LayoutAndCameraSolver.evaluateScalarTrack(
            block.rotationKeyframes, block.easing, effectiveBlockTime, 0f, customBez, springCfg
        )
        val manualOpacity = (LayoutAndCameraSolver.evaluateScalarTrack(
            block.opacityKeyframes, block.easing, effectiveBlockTime, 100f, customBez, springCfg
        ) / 100f).coerceIn(0f, 1f)

        val replaceAlpha = ((1f - solved.pushedOutProgress * 1.15f) * manualOpacity * alphaMultiplier)
            .coerceIn(0f, 1f)
        if (replaceAlpha <= 0.01f) return

        val enterDuration = 0.52f
        val enterRaw = (age / enterDuration).coerceIn(0f, 1f)
        val enterEased = if (customBez != null) {
            EasingFunctions.evaluate(customBez, enterRaw)
        } else {
            EasingFunctions.evaluate(block.easing, enterRaw)
        }

        val isArabic = containsArabic(block.text)
        val hasKeyframeTracking = !isArabic && block.trackingKeyframes.isNotEmpty()
        val hasAnimatedTracking = !isArabic &&
            abs(block.trackingStart - block.trackingEnd) > 0.005f &&
            enterRaw < 1f
        val hasAnimatedGradient = block.style.gradientAngleKeyframes.isNotEmpty() ||
            block.style.gradientOffsetKeyframes.isNotEmpty()

        val activeTracking = when {
            hasKeyframeTracking -> LayoutAndCameraSolver.evaluateScalarTrack(
                block.trackingKeyframes, block.easing, effectiveBlockTime, block.trackingEnd, customBez, springCfg
            )
            hasAnimatedTracking -> EasingFunctions.lerp(block.trackingStart, block.trackingEnd, enterEased)
            else -> block.trackingEnd
        }
        val activeGradAngle = LayoutAndCameraSolver.evaluateScalarTrack(
            block.style.gradientAngleKeyframes,
            block.easing,
            effectiveBlockTime,
            block.style.gradientAngleDeg,
            customBez,
            springCfg
        )
        val activeGradOffset = LayoutAndCameraSolver.evaluateScalarTrack(
            block.style.gradientOffsetKeyframes,
            block.easing,
            effectiveBlockTime,
            block.style.gradientOffset,
            customBez,
            springCfg
        )

        val baseRaster = if (hasKeyframeTracking || hasAnimatedTracking || hasAnimatedGradient) {
            bitmapCache.getOrRender(block, projectRtl, activeTracking, activeGradAngle, activeGradOffset)
        } else {
            solved.raster
        }

        // Pro Motion Pipeline: Reveal Modes (Arabic-Safe Typewriter / Counter), Text on Arc,
        // Arabic-Safe Range Text Animator, and 3D Extrusion / Long Shadow baked BEFORE Cinematic & Destruction FX
        val proPrepared = proMotionEngine.prepareBlockRaster(
            block = block,
            baseRaster = baseRaster,
            bitmapCache = bitmapCache,
            projectRtl = projectRtl,
            trackingEm = activeTracking,
            gradAngle = activeGradAngle,
            gradOffset = activeGradOffset,
            timeSec = effectiveBlockTime
        )
        // Cinematic Lighting & Optical Lens Blur Pipeline (Light Sweep clipped to alpha + Gaussian & Directional/Zoom Blur)
        val prepared = cinematicEngine.applyPostRasterEffects(
            block = block,
            input = proPrepared,
            timeSec = effectiveBlockTime
        )
        val raster = prepared.raster

        var blendSave = -1
        try {
            val bmp = raster.bitmap
            val halfBmpW = bmp.width * 0.5f
            val halfBmpH = bmp.height * 0.5f

            val isExiting = block.breakExitAnimation != BreakExitAnimation.NONE && exitAge >= 0f
            val exitT = if (isExiting && exitDuration > 0f) (exitAge / exitDuration).coerceIn(0f, 1f) else 0f

            val layerShake = CinematicFxEngine.evaluateShake(
                config = block.cinematicFx.shake,
                easing = block.easing,
                customBezier = customBez,
                spring = springCfg,
                timeSec = effectiveBlockTime
            )
            val worldX = (overrideWorldPos?.first ?: (solved.worldX + solved.pushOffsetX)) + layerShake.dx
            val worldY = (overrideWorldPos?.second ?: (solved.worldY + solved.pushOffsetY)) + layerShake.dy

            if (block.cinematicFx.blendMode != LayerBlendMode.NORMAL) {
                CinematicFxEngine.configureBlendPaint(blendLayerPaint, block.cinematicFx.blendMode)
                blendSave = canvas.saveLayer(
                    RectF(worldX - 1800f, worldY - 1800f, worldX + 1800f, worldY + 1800f),
                    blendLayerPaint
                )
            }

            canvas.save()
            canvas.translate(worldX, worldY)
            canvas.rotate(solved.worldRotationDeg + manualRotDeg + layerShake.rotationDeg)
            if (abs(manualScale - 1f) > 0.001f) {
                canvas.scale(manualScale, manualScale)
            }

            // Apply 2.5D Perspective Tilt X/Y & Skew X/Y
            proMotionEngine.apply25DTransform(canvas, block, effectiveBlockTime)

            val isRtlBlock = projectRtl || containsArabic(block.text)
            val exitFade = if (isExiting) (1f - EasingFunctions.snappyExpo(exitT)).coerceIn(0f, 1f) else 1f
            val accentAlpha = (replaceAlpha * exitFade).coerceIn(0f, 1f)

            // Optional Highlight / Badge Box tightly hugging text with keyframeable wipe width
            if (block.style.badgeEnabled) {
                val badgeWipe = LayoutAndCameraSolver.evaluateScalarTrack(
                    block.style.badgeWipeKeyframes,
                    block.easing,
                    effectiveBlockTime,
                    block.style.badgeWipeWidth,
                    customBez,
                    springCfg
                ).coerceIn(0f, 1f)
                val enterBadgeFactor = if (block.style.badgeWipeKeyframes.isEmpty()) enterEased else 1f
                drawHighlightBadgeBox(
                    canvas = canvas,
                    block = block,
                    raster = raster,
                    wipeProgress = (badgeWipe * enterBadgeFactor).coerceIn(0f, 1f),
                    alphaFactor = accentAlpha,
                    isRtl = isRtlBlock
                )
            }

            // Vector Trim Paths rendered behind text when enabled
            if (block.cinematicFx.trimPath.enabled && block.cinematicFx.trimPath.behindText) {
                cinematicEngine.drawTrimPath(
                    canvas = canvas,
                    block = block,
                    raster = raster,
                    timeSec = effectiveBlockTime,
                    alphaFactor = accentAlpha,
                    isRtl = isRtlBlock
                )
            }

            if (isExiting) {
                when (block.breakExitAnimation) {
                    BreakExitAnimation.SLICE_HORIZONTAL -> {
                        drawSliceSplit(canvas, raster, exitT, false, block.colorHex, replaceAlpha)
                    }
                    BreakExitAnimation.SLICE_DIAGONAL -> {
                        drawSliceSplit(canvas, raster, exitT, true, block.colorHex, replaceAlpha)
                    }
                    BreakExitAnimation.SHATTER_BREAK -> {
                        drawShatterBreak(canvas, raster, exitAge, exitT, replaceAlpha)
                    }
                    BreakExitAnimation.PUSH_OUT -> {
                        val pushEased = EasingFunctions.expoIn(exitT)
                        val dir = if (projectRtl) 1f else -1f
                        val shiftX = dir * (raster.textWidth + 240f) * pushEased
                        val alpha = ((1f - pushEased * 1.1f) * replaceAlpha).coerceIn(0f, 1f)
                        bitmapPaint.alpha = (alpha * 255).toInt()
                        canvas.translate(shiftX, 0f)
                        canvas.drawBitmap(bmp, -halfBmpW, -halfBmpH, bitmapPaint)
                    }
                    BreakExitAnimation.MASK_WIPE_OUT -> {
                        val wipeEased = EasingFunctions.snappyExpo(exitT)
                        val clipHalfW = raster.textWidth * 0.54f + raster.padX
                        val clipHalfH = raster.textHeight * 0.55f + 6f
                        canvas.clipRect(-clipHalfW, -clipHalfH, clipHalfW, clipHalfH)
                        val offsetY = (raster.textHeight + raster.padY) * wipeEased
                        bitmapPaint.alpha = ((1f - wipeEased * 0.85f) * replaceAlpha * 255).toInt()
                        canvas.drawBitmap(bmp, -halfBmpW, -halfBmpH + offsetY, bitmapPaint)
                    }
                    BreakExitAnimation.NONE -> Unit
                }
            } else if (block.destructionFx.hasAnyActiveEffect()) {
                val enterAlpha = (EasingFunctions.smoothDecel((enterRaw * 2.6f).coerceAtMost(1f)) * replaceAlpha)
                    .coerceIn(0f, 1f)
                canvas.save()
                if (enterRaw < 0.995f) {
                    when (block.enterAnimation) {
                        EnterAnimation.MASK_REVEAL_UP -> {
                            canvas.translate(0f, (1f - enterEased) * (raster.textHeight * 0.65f))
                        }
                        EnterAnimation.MASK_REVEAL_DOWN -> {
                            canvas.translate(0f, -(1f - enterEased) * (raster.textHeight * 0.65f))
                        }
                        EnterAnimation.MASK_REVEAL_LEFT -> {
                            canvas.translate((1f - enterEased) * (raster.textWidth * 0.45f), 0f)
                        }
                        EnterAnimation.MASK_REVEAL_RIGHT -> {
                            canvas.translate(-(1f - enterEased) * (raster.textWidth * 0.45f), 0f)
                        }
                        EnterAnimation.HEAVY_SLAM -> {
                            val sc = EasingFunctions.lerp(2.1f, 1f, enterEased).coerceAtLeast(0.5f)
                            canvas.scale(sc, sc)
                        }
                        EnterAnimation.KINETIC_PUSH -> {
                            canvas.translate((1f - enterEased) * 140f, 0f)
                        }
                    }
                }
                destructionEngine.drawWithDestructionFx(
                    canvas = canvas,
                    block = block,
                    raster = raster,
                    timeSec = effectiveBlockTime,
                    baseAlpha = enterAlpha
                )
                canvas.restore()
            } else {
                drawEnteringOrSteady(canvas, raster, block.enterAnimation, enterRaw, enterEased, replaceAlpha)
            }

            // Vector Trim Paths rendered over text when enabled
            if (block.cinematicFx.trimPath.enabled && !block.cinematicFx.trimPath.behindText) {
                cinematicEngine.drawTrimPath(
                    canvas = canvas,
                    block = block,
                    raster = raster,
                    timeSec = effectiveBlockTime,
                    alphaFactor = accentAlpha,
                    isRtl = isRtlBlock
                )
            }

            canvas.restore()
        } finally {
            if (blendSave >= 0) {
                canvas.restoreToCount(blendSave)
            }
            if (prepared.ownsBitmap) {
                bitmapPool.release(raster.bitmap)
            }
        }
    }

    private fun drawImpactPointGizmo(
        canvas: Canvas,
        solved: SolvedBlockTransform,
        timeSec: Float,
        camZoom: Float
    ) {
        val block = solved.block
        val shatter = block.destructionFx.shatter
        if (!shatter.enabled) return

        val invZ = 1f / camZoom.coerceAtLeast(0.35f)
        val effT = (timeSec - block.followDelaySec).coerceAtLeast(0f)
        val customBez = block.customBezier
        val mScale = (LayoutAndCameraSolver.evaluateScalarTrack(
            block.scaleKeyframes, block.easing, effT, 100f, customBez, block.proMotion.spring
        ) / 100f).coerceIn(0.05f, 5f)
        val mRot = LayoutAndCameraSolver.evaluateScalarTrack(
            block.rotationKeyframes, block.easing, effT, 0f, customBez, block.proMotion.spring
        )

        val localX = shatter.impactX.coerceIn(-1.2f, 1.2f) * (solved.raster.textWidth * 0.5f)
        val localY = shatter.impactY.coerceIn(-1.2f, 1.2f) * (solved.raster.textHeight * 0.5f)

        val shockRadiusNorm = destructionEngine.evalParam(
            block,
            com.example.studio.model.DestructionParam.SHATTER_SHOCKWAVE_RADIUS,
            effT
        ).coerceIn(0.15f, 2.0f)
        val ringR = (minOf(solved.raster.textWidth, solved.raster.textHeight) * 0.42f * shockRadiusNorm)
            .coerceIn(24f * invZ, 240f * invZ)

        canvas.save()
        canvas.translate(solved.worldX + solved.pushOffsetX, solved.worldY + solved.pushOffsetY)
        canvas.rotate(solved.worldRotationDeg + mRot)
        if (abs(mScale - 1f) > 0.001f) {
            canvas.scale(mScale, mScale)
        }
        canvas.translate(localX, localY)

        val arm = 18f * invZ / mScale
        val innerGap = 6f * invZ / mScale
        impactRingPaint.strokeWidth = 1.8f * invZ / mScale
        impactCrossPaint.strokeWidth = 2.5f * invZ / mScale

        // Dashed shockwave preview ring
        canvas.drawCircle(0f, 0f, ringR, impactRingPaint)
        // Outer crisp target ring
        canvas.drawCircle(0f, 0f, 13f * invZ / mScale, impactCrossPaint)
        // Crosshair arms
        canvas.drawLine(-arm, 0f, -innerGap, 0f, impactCrossPaint)
        canvas.drawLine(innerGap, 0f, arm, 0f, impactCrossPaint)
        canvas.drawLine(0f, -arm, 0f, -innerGap, impactCrossPaint)
        canvas.drawLine(0f, innerGap, 0f, arm, impactCrossPaint)
        // Cyan center dot
        canvas.drawCircle(0f, 0f, 3.8f * invZ / mScale, impactCorePaint)

        // IMPACT tag
        val label = "IMPACT"
        multiLabelTextPaint.textSize = 15f * invZ / mScale
        val tw = multiLabelTextPaint.measureText(label)
        val lh = 20f * invZ / mScale
        val lx = 16f * invZ / mScale
        val ly = -lh - 6f * invZ / mScale
        canvas.drawRoundRect(
            RectF(lx, ly, lx + tw + 12f * invZ / mScale, ly + lh),
            4f * invZ / mScale,
            4f * invZ / mScale,
            multiLabelBgPaint
        )
        canvas.drawText(label, lx + 6f * invZ / mScale, ly + lh * 0.74f, multiLabelTextPaint)
        canvas.restore()
    }

    private fun drawHighlightBadgeBox(
        canvas: Canvas,
        block: KineticBlock,
        raster: WordRaster,
        wipeProgress: Float,
        alphaFactor: Float,
        isRtl: Boolean
    ) {
        if (wipeProgress <= 0.01f || alphaFactor <= 0.01f) return
        val st = block.style
        val fullW = raster.textWidth + st.badgePaddingX * 2f
        val fullH = raster.textHeight + st.badgePaddingY * 2f
        val halfW = fullW * 0.5f
        val halfH = fullH * 0.5f

        val rect = if (isRtl) {
            RectF(halfW - fullW * wipeProgress, -halfH, halfW, halfH)
        } else {
            RectF(-halfW, -halfH, -halfW + fullW * wipeProgress, halfH)
        }

        val alpha = (st.badgeOpacity.coerceIn(0f, 1f) * alphaFactor * 255f).roundToInt().coerceIn(0, 255)
        badgePaint.color = Color.argb(
            alpha,
            Color.red(st.badgeColorHex),
            Color.green(st.badgeColorHex),
            Color.blue(st.badgeColorHex)
        )
        val radius = st.badgeCornerRadius.coerceIn(0f, halfH)
        canvas.drawRoundRect(rect, radius, radius, badgePaint)
    }

    private fun drawEnteringOrSteady(
        canvas: Canvas,
        raster: WordRaster,
        enterAnimation: EnterAnimation,
        enterRaw: Float,
        enterEased: Float,
        baseAlpha: Float
    ) {
        val bmp = raster.bitmap
        val halfW = bmp.width * 0.5f
        val halfH = bmp.height * 0.5f

        when (enterAnimation) {
            EnterAnimation.MASK_REVEAL_UP -> {
                val clipHalfW = raster.textWidth * 0.56f + raster.padX
                val clipHalfH = raster.textHeight * 0.55f + 8f
                canvas.save()
                canvas.clipRect(-clipHalfW, -clipHalfH, clipHalfW, clipHalfH)
                val offsetY = (1f - enterEased) * (raster.textHeight + raster.padY * 0.7f)
                val alpha = (EasingFunctions.smoothDecel((enterRaw * 2.2f).coerceAtMost(1f)) * baseAlpha).coerceIn(0f, 1f)
                bitmapPaint.alpha = (alpha * 255).toInt()
                canvas.drawBitmap(bmp, -halfW, -halfH + offsetY, bitmapPaint)
                canvas.restore()
            }
            EnterAnimation.MASK_REVEAL_DOWN -> {
                val clipHalfW = raster.textWidth * 0.56f + raster.padX
                val clipHalfH = raster.textHeight * 0.55f + 8f
                canvas.save()
                canvas.clipRect(-clipHalfW, -clipHalfH, clipHalfW, clipHalfH)
                val offsetY = -(1f - enterEased) * (raster.textHeight + raster.padY * 0.7f)
                val alpha = (EasingFunctions.smoothDecel((enterRaw * 2.2f).coerceAtMost(1f)) * baseAlpha).coerceIn(0f, 1f)
                bitmapPaint.alpha = (alpha * 255).toInt()
                canvas.drawBitmap(bmp, -halfW, -halfH + offsetY, bitmapPaint)
                canvas.restore()
            }
            EnterAnimation.MASK_REVEAL_LEFT -> {
                val clipHalfW = raster.textWidth * 0.54f + raster.padX
                val clipHalfH = raster.textHeight * 0.58f + raster.padY
                canvas.save()
                canvas.clipRect(-clipHalfW, -clipHalfH, clipHalfW, clipHalfH)
                val offsetX = (1f - enterEased) * (raster.textWidth + raster.padX)
                val alpha = (EasingFunctions.smoothDecel((enterRaw * 2.2f).coerceAtMost(1f)) * baseAlpha).coerceIn(0f, 1f)
                bitmapPaint.alpha = (alpha * 255).toInt()
                canvas.drawBitmap(bmp, -halfW + offsetX, -halfH, bitmapPaint)
                canvas.restore()
            }
            EnterAnimation.MASK_REVEAL_RIGHT -> {
                val clipHalfW = raster.textWidth * 0.54f + raster.padX
                val clipHalfH = raster.textHeight * 0.58f + raster.padY
                canvas.save()
                canvas.clipRect(-clipHalfW, -clipHalfH, clipHalfW, clipHalfH)
                val offsetX = -(1f - enterEased) * (raster.textWidth + raster.padX)
                val alpha = (EasingFunctions.smoothDecel((enterRaw * 2.2f).coerceAtMost(1f)) * baseAlpha).coerceIn(0f, 1f)
                bitmapPaint.alpha = (alpha * 255).toInt()
                canvas.drawBitmap(bmp, -halfW + offsetX, -halfH, bitmapPaint)
                canvas.restore()
            }
            EnterAnimation.HEAVY_SLAM -> {
                val scale = EasingFunctions.lerp(2.35f, 1f, enterEased).coerceAtLeast(0.5f)
                val alpha = (EasingFunctions.smoothDecel((enterRaw * 3.2f).coerceAtMost(1f)) * baseAlpha).coerceIn(0f, 1f)
                bitmapPaint.alpha = (alpha * 255).toInt()
                canvas.scale(scale, scale)
                canvas.drawBitmap(bmp, -halfW, -halfH, bitmapPaint)
            }
            EnterAnimation.KINETIC_PUSH -> {
                val scale = EasingFunctions.lerp(0.72f, 1f, enterEased)
                val alpha = (EasingFunctions.smoothDecel((enterRaw * 2.6f).coerceAtMost(1f)) * baseAlpha).coerceIn(0f, 1f)
                bitmapPaint.alpha = (alpha * 255).toInt()
                canvas.scale(scale, scale)
                canvas.drawBitmap(bmp, -halfW, -halfH, bitmapPaint)
            }
        }
    }

    private fun drawSliceSplit(
        canvas: Canvas,
        raster: WordRaster,
        exitT: Float,
        diagonal: Boolean,
        accentColor: Int,
        baseAlpha: Float
    ) {
        val bmp = raster.bitmap
        val halfW = bmp.width * 0.5f
        val halfH = bmp.height * 0.5f
        val slide = EasingFunctions.snappyExpo(exitT)
        val alpha = ((1f - EasingFunctions.smoothDecel((exitT - 0.20f).coerceAtLeast(0f) / 0.80f)) * baseAlpha)
            .coerceIn(0f, 1f)

        val angleDeg = if (diagonal) -18f else 0f
        val rad = angleDeg * (PI.toFloat() / 180f)
        val alongX = cos(rad)
        val alongY = sin(rad)
        val perpX = -sin(rad)
        val perpY = cos(rad)

        val shearDist = (raster.textWidth * 0.42f + 70f) * slide
        val gapDist = (24f + raster.textHeight * 0.14f) * slide
        val bigClip = max(bmp.width, bmp.height) * 2.2f

        bitmapPaint.alpha = (alpha * 255).toInt()

        canvas.save()
        canvas.translate(-alongX * shearDist - perpX * gapDist, -alongY * shearDist - perpY * gapDist)
        canvas.rotate(angleDeg)
        canvas.clipRect(-bigClip, -bigClip, bigClip, 0f)
        canvas.rotate(-angleDeg)
        canvas.drawBitmap(bmp, -halfW, -halfH, bitmapPaint)
        canvas.restore()

        canvas.save()
        canvas.translate(alongX * shearDist + perpX * gapDist, alongY * shearDist + perpY * gapDist)
        canvas.rotate(angleDeg)
        canvas.clipRect(-bigClip, 0f, bigClip, bigClip)
        canvas.rotate(-angleDeg)
        canvas.drawBitmap(bmp, -halfW, -halfH, bitmapPaint)
        canvas.restore()

        if (exitT < 0.34f) {
            val flashAlpha = ((1f - exitT / 0.34f) * 235).toInt().coerceIn(0, 255)
            val lineHalf = raster.textWidth * 0.62f * EasingFunctions.cinematicQuint((exitT * 4.5f).coerceAtMost(1f))
            canvas.save()
            canvas.rotate(angleDeg)
            slashFlashPaint.strokeWidth = (4.5f * (1f - exitT / 0.34f)).coerceAtLeast(1f)
            slashFlashPaint.shader = LinearGradient(
                -lineHalf, 0f, lineHalf, 0f,
                intArrayOf(
                    Color.TRANSPARENT,
                    Color.argb(flashAlpha, 255, 255, 255),
                    Color.argb(flashAlpha, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.3f, 0.7f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawLine(-lineHalf, 0f, lineHalf, 0f, slashFlashPaint)
            slashFlashPaint.shader = null
            canvas.restore()
        }
    }

    private fun drawShatterBreak(
        canvas: Canvas,
        raster: WordRaster,
        exitAge: Float,
        exitT: Float,
        baseAlpha: Float
    ) {
        val bmp = raster.bitmap
        val halfW = bmp.width * 0.5f
        val halfH = bmp.height * 0.5f
        val gravity = 1150f
        val alpha = ((1f - EasingFunctions.smoothDecel((exitT - 0.15f).coerceAtLeast(0f) / 0.85f)) * baseAlpha)
            .coerceIn(0f, 1f)
        bitmapPaint.alpha = (alpha * 255).toInt()

        for (shard in raster.shards) {
            val dx = shard.velocityX * exitAge
            val dy = shard.velocityY * exitAge + 0.5f * gravity * exitAge * exitAge
            val rotDeg = shard.angularVelocityDeg * exitAge
            val scale = EasingFunctions.lerp(1f, shard.scaleDecay, exitT)

            val localCx = shard.centerX - halfW
            val localCy = shard.centerY - halfH

            canvas.save()
            canvas.translate(localCx + dx, localCy + dy)
            canvas.rotate(rotDeg)
            canvas.scale(scale, scale)
            canvas.translate(-shard.centerX, -shard.centerY)
            canvas.clipPath(shard.path)
            canvas.drawBitmap(bmp, 0f, 0f, bitmapPaint)
            canvas.restore()
        }
    }

    private fun drawSafeGuides(canvas: Canvas, width: Float, height: Float) {
        val titleMarginX = width * 0.08f
        val titleMarginY = height * 0.08f
        guidePaint.color = Color.argb(50, 0, 229, 255)
        canvas.drawRect(
            RectF(titleMarginX, titleMarginY, width - titleMarginX, height - titleMarginY),
            guidePaint
        )
        val cx = width * 0.5f
        val cy = height * 0.5f
        val arm = 12f
        guidePaint.color = Color.argb(90, 0, 229, 255)
        canvas.drawLine(cx - arm, cy, cx + arm, cy, guidePaint)
        canvas.drawLine(cx, cy - arm, cx, cy + arm, guidePaint)
    }
}
