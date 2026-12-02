package com.example.studio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.provider.OpenableColumns
import com.example.studio.model.EasingType
import com.example.studio.model.ImageScaleMode
import com.example.studio.model.MotionGridPattern
import com.example.studio.model.SpotlightKeyframe
import com.example.studio.model.StageBackgroundConfig
import com.example.studio.model.StageBackgroundType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

data class EvaluatedSpotlight(
    val posX: Float,
    val posY: Float,
    val angleDeg: Float,
    val spreadDeg: Float,
    val intensity: Float
)

data class ImportedStageImage(
    val localPath: String,
    val displayName: String
)

/**
 * 100% Deterministic Dynamic Stage Background & Finishing Overlay Renderer.
 * Every particle, orb, grid scroll, spotlight cone, Ken Burns scale, and film grain pattern
 * is computed purely from `(timeSec, seed)` — zero frame flicker during timeline scrubbing
 * or 180-degree multi-sample Motion Blur offline export.
 */
class StageBackgroundRenderer(
    private val context: Context
) {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val grainPaint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val grainMatrix = Matrix()

    // Cached deterministic grain tile per seed
    private var cachedGrainSeed: Int = Int.MIN_VALUE
    private var cachedGrainShader: BitmapShader? = null
    private var cachedGrainBitmap: Bitmap? = null

    // Cached custom stage background image + blurred variant
    private var cachedImagePath: String? = null
    private var cachedImageRaw: Bitmap? = null
    private var cachedImageBlurRadius: Int = -1
    private var cachedImageBlurred: Bitmap? = null

    fun evaluateSpotlight(config: StageBackgroundConfig, timeSec: Float): EvaluatedSpotlight {
        val kfs = config.spotlightKeyframes.sortedBy { it.timeSec }
        if (kfs.isEmpty()) {
            return EvaluatedSpotlight(
                posX = config.spotlightPosX,
                posY = config.spotlightPosY,
                angleDeg = config.spotlightAngleDeg,
                spreadDeg = config.spotlightSpreadDeg,
                intensity = config.spotlightIntensity
            )
        }
        if (kfs.size == 1 || timeSec <= kfs.first().timeSec) {
            val k = kfs.first()
            return EvaluatedSpotlight(k.posX, k.posY, k.angleDeg, k.spreadDeg, k.intensity)
        }
        if (timeSec >= kfs.last().timeSec) {
            val k = kfs.last()
            return EvaluatedSpotlight(k.posX, k.posY, k.angleDeg, k.spreadDeg, k.intensity)
        }
        for (i in 0 until kfs.lastIndex) {
            val a = kfs[i]
            val b = kfs[i + 1]
            if (timeSec in a.timeSec..b.timeSec) {
                val span = (b.timeSec - a.timeSec).coerceAtLeast(0.001f)
                val u = EasingFunctions.evaluate(EasingType.SMOOTH_DECEL, ((timeSec - a.timeSec) / span).coerceIn(0f, 1f))
                return EvaluatedSpotlight(
                    posX = EasingFunctions.lerp(a.posX, b.posX, u),
                    posY = EasingFunctions.lerp(a.posY, b.posY, u),
                    angleDeg = EasingFunctions.lerp(a.angleDeg, b.angleDeg, u),
                    spreadDeg = EasingFunctions.lerp(a.spreadDeg, b.spreadDeg, u),
                    intensity = EasingFunctions.lerp(a.intensity, b.intensity, u)
                )
            }
        }
        val last = kfs.last()
        return EvaluatedSpotlight(last.posX, last.posY, last.angleDeg, last.spreadDeg, last.intensity)
    }

    fun drawStageBackground(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: StageBackgroundConfig,
        timeSec: Float,
        totalDuration: Float
    ) {
        // Base canvas color
        fillPaint.shader = null
        fillPaint.color = config.baseColorHex
        canvas.drawRect(0f, 0f, width, height, fillPaint)

        when (config.type) {
            StageBackgroundType.SOLID -> {
                // Subtle studio radial depth on dark solids
                val lum = luminance(config.baseColorHex)
                if (lum < 0.25f) {
                    val r = max(width, height) * 0.75f
                    fillPaint.shader = RadialGradient(
                        width * 0.5f, height * 0.45f, r.coerceAtLeast(1f),
                        intArrayOf(
                            lightenColor(config.baseColorHex, 0.08f),
                            config.baseColorHex,
                            darkenColor(config.baseColorHex, 0.25f)
                        ),
                        floatArrayOf(0f, 0.6f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawRect(0f, 0f, width, height, fillPaint)
                    fillPaint.shader = null
                }
            }

            StageBackgroundType.SPOTLIGHT_STAGE -> {
                drawSpotlightStage(canvas, width, height, config, timeSec)
            }

            StageBackgroundType.GRADIENT_AURA -> {
                drawGradientAura(canvas, width, height, config, timeSec)
            }

            StageBackgroundType.MOTION_GRID -> {
                drawMotionGrid(canvas, width, height, config, timeSec)
            }

            StageBackgroundType.CUSTOM_IMAGE -> {
                drawCustomImageBackground(canvas, width, height, config, timeSec, totalDuration)
            }
        }

        // Optional editorial/motion grid overlay on non-grid modes
        if (config.type != StageBackgroundType.MOTION_GRID && config.gridOverlayEnabled) {
            drawMotionGrid(canvas, width, height, config, timeSec)
        }
    }

    /**
     * Global finishing pass drawn OVER the scene (Film Grain + Edge Vignette).
     * Strictly omitted when exporting Transparent Alpha or Chroma Green overrides.
     */
    fun drawFinishingOverlays(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: StageBackgroundConfig,
        timeSec: Float
    ) {
        if (config.vignetteIntensity > 0.01f) {
            drawVignette(canvas, width, height, config.vignetteIntensity)
        }
        if (config.filmGrainIntensity > 0.01f) {
            drawDeterministicFilmGrain(canvas, width, height, config.seed, config.filmGrainIntensity, timeSec)
        }
    }

    private fun drawSpotlightStage(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: StageBackgroundConfig,
        timeSec: Float
    ) {
        val spot = evaluateSpotlight(config, timeSec)
        val sx = width * spot.posX
        val sy = height * spot.posY
        val maxLen = kotlin.math.hypot(width, height) * 1.35f
        val centerRad = spot.angleDeg * (PI.toFloat() / 180f)
        val halfSpreadRad = (spot.spreadDeg.coerceIn(10f, 95f) * 0.5f) * (PI.toFloat() / 180f)
        val intensity = spot.intensity.coerceIn(0f, 1f)

        val r = Color.red(config.spotlightColorHex)
        val g = Color.green(config.spotlightColorHex)
        val b = Color.blue(config.spotlightColorHex)

        // 1. Soft atmospheric outer cone (wide volumetric halo)
        drawSpotlightConePass(
            canvas = canvas,
            sx = sx,
            sy = sy,
            centerRad = centerRad,
            halfSpreadRad = (halfSpreadRad * 1.42f).coerceAtMost(PI.toFloat() * 0.48f),
            length = maxLen,
            colorR = r,
            colorG = g,
            colorB = b,
            peakAlpha = (intensity * 78f).roundToInt().coerceIn(0, 255)
        )

        // 2. Primary sculpted spotlight beam
        drawSpotlightConePass(
            canvas = canvas,
            sx = sx,
            sy = sy,
            centerRad = centerRad,
            halfSpreadRad = halfSpreadRad,
            length = maxLen * 0.96f,
            colorR = r,
            colorG = g,
            colorB = b,
            peakAlpha = (intensity * 118f).roundToInt().coerceIn(0, 255)
        )

        // 3. Hot core beam along center axis
        drawSpotlightConePass(
            canvas = canvas,
            sx = sx,
            sy = sy,
            centerRad = centerRad,
            halfSpreadRad = halfSpreadRad * 0.48f,
            length = maxLen * 0.82f,
            colorR = min(255, r + 35),
            colorG = min(255, g + 35),
            colorB = min(255, b + 35),
            peakAlpha = (intensity * 92f).roundToInt().coerceIn(0, 255)
        )

        // 4. Lamp head radial bloom near origin
        val lampRadius = max(width, height) * 0.28f
        fillPaint.shader = RadialGradient(
            sx, sy, lampRadius.coerceAtLeast(1f),
            intArrayOf(
                Color.argb((intensity * 130f).roundToInt().coerceIn(0, 255), min(255, r + 40), min(255, g + 40), min(255, b + 40)),
                Color.argb((intensity * 42f).roundToInt().coerceIn(0, 255), r, g, b),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.4f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(sx, sy, lampRadius, fillPaint)
        fillPaint.shader = null

        // 5. Deterministic drifting volumetric dust particles
        if (config.spotlightDustEnabled && config.spotlightDustDensity > 0.02f) {
            val count = (24 + config.spotlightDustDensity * 68f).roundToInt().coerceIn(16, 96)
            val scaleRef = min(width, height) / 1080f
            for (i in 0 until count) {
                val h1 = hashFloat(config.seed, i * 7 + 1)
                val h2 = hashFloat(config.seed, i * 7 + 2)
                val h3 = hashFloat(config.seed, i * 7 + 3)
                val h4 = hashFloat(config.seed, i * 7 + 4)
                val h5 = hashFloat(config.seed, i * 7 + 5)

                val vx = (h3 - 0.5f) * 0.035f
                val vy = -0.012f - h4 * 0.028f // slow upward thermal drift
                val wobbleX = sin(timeSec * (0.6f + h5 * 1.1f) + h1 * 6.283f) * 0.012f
                val pxNorm = positiveMod(h1 + vx * timeSec + wobbleX, 1f)
                val pyNorm = positiveMod(h2 + vy * timeSec, 1f)

                val px = pxNorm * width
                val py = pyNorm * height

                // Brighter when inside spotlight cone!
                val dx = px - sx
                val dy = py - sy
                val pAngle = kotlin.math.atan2(dy.toDouble(), dx.toDouble()).toFloat()
                val angleDiff = abs(normalizeAngleRad(pAngle - centerRad))
                val inCone = (1f - (angleDiff / (halfSpreadRad * 1.35f))).coerceIn(0f, 1f)
                val distFade = (1f - kotlin.math.hypot(dx, dy) / (maxLen * 0.9f)).coerceIn(0.15f, 1f)
                val twinkle = 0.65f + 0.35f * sin(timeSec * (1.4f + h4 * 2.2f) + h2 * 12f)

                val alpha = ((14f + inCone * 175f * intensity) * distFade * twinkle).roundToInt().coerceIn(0, 220)
                if (alpha < 6) continue

                val radius = (1.4f + h5 * 3.1f) * scaleRef.coerceAtLeast(0.55f)
                dustPaint.color = Color.argb(alpha, min(255, r + 30), min(255, g + 30), min(255, b + 30))
                canvas.drawCircle(px, py, radius, dustPaint)
            }
        }
    }

    private fun drawSpotlightConePass(
        canvas: Canvas,
        sx: Float,
        sy: Float,
        centerRad: Float,
        halfSpreadRad: Float,
        length: Float,
        colorR: Int,
        colorG: Int,
        colorB: Int,
        peakAlpha: Int
    ) {
        if (peakAlpha <= 1) return
        val leftRad = centerRad - halfSpreadRad
        val rightRad = centerRad + halfSpreadRad
        val lx = sx + cos(leftRad) * length
        val ly = sy + sin(leftRad) * length
        val rx = sx + cos(rightRad) * length
        val ry = sy + sin(rightRad) * length

        val conePath = Path().apply {
            moveTo(sx, sy)
            lineTo(lx, ly)
            lineTo(rx, ry)
            close()
        }

        fillPaint.shader = RadialGradient(
            sx, sy, length.coerceAtLeast(1f),
            intArrayOf(
                Color.argb(peakAlpha, colorR, colorG, colorB),
                Color.argb((peakAlpha * 0.56f).roundToInt(), colorR, colorG, colorB),
                Color.argb((peakAlpha * 0.18f).roundToInt(), colorR, colorG, colorB),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.36f, 0.72f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(conePath, fillPaint)
        fillPaint.shader = null
    }

    private fun drawGradientAura(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: StageBackgroundConfig,
        timeSec: Float
    ) {
        val colors = buildList {
            add(config.auraColor1Hex)
            add(config.auraColor2Hex)
            add(config.auraColor3Hex)
            config.auraColor4Hex?.let { add(it) }
        }
        val intensity = config.auraIntensity.coerceIn(0.08f, 1f)
        val speed = config.auraSpeed.coerceIn(0f, 2.5f)
        val baseRadius = max(width, height) * 0.58f

        colors.forEachIndexed { idx, col ->
            val p1 = hashFloat(config.seed, idx * 13 + 3) * 6.28318f
            val p2 = hashFloat(config.seed, idx * 13 + 7) * 6.28318f
            val f1 = 0.38f + idx * 0.13f
            val f2 = 0.29f + idx * 0.17f

            val baseCx = when (idx) {
                0 -> 0.26f
                1 -> 0.76f
                2 -> 0.52f
                else -> 0.28f
            }
            val baseCy = when (idx) {
                0 -> 0.30f
                1 -> 0.32f
                2 -> 0.74f
                else -> 0.72f
            }

            val cx = width * (baseCx + 0.18f * cos(timeSec * speed * f1 + p1))
            val cy = height * (baseCy + 0.16f * sin(timeSec * speed * f2 + p2))
            val orbRadius = baseRadius * (0.78f + 0.16f * sin(timeSec * speed * 0.5f + p1))

            val r = Color.red(col)
            val g = Color.green(col)
            val b = Color.blue(col)
            val peakAlpha = (intensity * 155f).roundToInt().coerceIn(0, 235)

            fillPaint.shader = RadialGradient(
                cx, cy, orbRadius.coerceAtLeast(1f),
                intArrayOf(
                    Color.argb(peakAlpha, r, g, b),
                    Color.argb((peakAlpha * 0.45f).roundToInt(), r, g, b),
                    Color.TRANSPARENT
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, orbRadius, fillPaint)
        }
        fillPaint.shader = null
    }

    private fun drawMotionGrid(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: StageBackgroundConfig,
        timeSec: Float
    ) {
        val scale = (min(width, height) / 1080f).coerceAtLeast(0.45f)
        val spacing = (config.gridSpacing.coerceIn(24f, 180f)) * scale
        val opacity = config.gridOpacity.coerceIn(0.03f, 0.9f)
        val pan = (timeSec * config.gridPanSpeed * scale)
        val r = Color.red(config.gridColorHex)
        val g = Color.green(config.gridColorHex)
        val b = Color.blue(config.gridColorHex)
        val alphaMain = (opacity * 255f).roundToInt().coerceIn(6, 235)

        when (config.gridPattern) {
            MotionGridPattern.BLUEPRINT -> {
                val ox = positiveMod(pan, spacing)
                val oy = positiveMod(pan * 0.65f, spacing)

                // Minor lines
                strokePaint.color = Color.argb((alphaMain * 0.48f).roundToInt().coerceAtLeast(4), r, g, b)
                strokePaint.strokeWidth = 1.1f * scale
                var x = ox - spacing
                var col = 0
                while (x <= width + spacing) {
                    canvas.drawLine(x, 0f, x, height, strokePaint)
                    x += spacing
                    col++
                }
                var y = oy - spacing
                while (y <= height + spacing) {
                    canvas.drawLine(0f, y, width, y, strokePaint)
                    y += spacing
                }

                // Major lines every 4 cells
                val majorStep = spacing * 4f
                val mOx = positiveMod(pan, majorStep)
                val mOy = positiveMod(pan * 0.65f, majorStep)
                strokePaint.color = Color.argb(alphaMain, r, g, b)
                strokePaint.strokeWidth = 1.8f * scale
                x = mOx - majorStep
                while (x <= width + majorStep) {
                    canvas.drawLine(x, 0f, x, height, strokePaint)
                    x += majorStep
                }
                y = mOy - majorStep
                while (y <= height + majorStep) {
                    canvas.drawLine(0f, y, width, y, strokePaint)
                    y += majorStep
                }
            }

            MotionGridPattern.DOT_MATRIX -> {
                val ox = positiveMod(pan, spacing)
                val oy = positiveMod(pan * 0.5f, spacing)
                fillPaint.shader = null
                fillPaint.color = Color.argb(alphaMain, r, g, b)
                val dotR = (2.2f * scale).coerceAtLeast(1.2f)
                var y = oy - spacing
                while (y <= height + spacing) {
                    var x = ox - spacing
                    while (x <= width + spacing) {
                        canvas.drawCircle(x, y, dotR, fillPaint)
                        x += spacing
                    }
                    y += spacing
                }
            }

            MotionGridPattern.PERSPECTIVE -> {
                val horizonY = height * 0.42f
                val vanishX = width * 0.5f
                strokePaint.strokeWidth = 1.5f * scale

                // Horizon glow line
                strokePaint.color = Color.argb((alphaMain * 1.15f).roundToInt().coerceAtMost(255), r, g, b)
                canvas.drawLine(0f, horizonY, width, horizonY, strokePaint)

                // Radial rays from vanishing point down to bottom floor
                val rayCount = 16
                val floorSpan = width * 2.2f
                for (i in -rayCount..rayCount) {
                    val bx = vanishX + (i.toFloat() / rayCount) * floorSpan
                    val edgeFade = (1f - abs(i).toFloat() / (rayCount + 2f)).coerceIn(0.15f, 1f)
                    strokePaint.color = Color.argb((alphaMain * edgeFade).roundToInt().coerceAtLeast(4), r, g, b)
                    canvas.drawLine(vanishX, horizonY, bx, height, strokePaint)
                }

                // Scrolling horizontal perspective depth lines
                val depthRows = 14
                val scrollPhase = positiveMod(timeSec * (config.gridPanSpeed / 40f), 1f)
                val floorH = height - horizonY
                for (row in 0 until depthRows) {
                    val u = ((row.toFloat() + scrollPhase) / depthRows.toFloat()).coerceIn(0.01f, 1f)
                    val depth = u * u * u // foreshortening
                    val py = horizonY + floorH * depth
                    strokePaint.color = Color.argb((alphaMain * (0.25f + 0.75f * u)).roundToInt().coerceIn(4, 255), r, g, b)
                    canvas.drawLine(0f, py, width, py, strokePaint)
                }
            }

            MotionGridPattern.KINETIC_LINES -> {
                val diagSpan = width + height
                val ox = positiveMod(pan * 1.35f, spacing)
                strokePaint.strokeWidth = 1.4f * scale
                var pos = -height + ox - spacing
                var idx = 0
                while (pos <= diagSpan + spacing) {
                    val weightBoost = if (idx % 3 == 0) 1f else 0.45f
                    strokePaint.color = Color.argb((alphaMain * weightBoost).roundToInt().coerceAtLeast(4), r, g, b)
                    canvas.drawLine(pos, 0f, pos + height * 0.48f, height, strokePaint)
                    pos += spacing
                    idx++
                }
            }
        }
    }

    private fun drawCustomImageBackground(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: StageBackgroundConfig,
        timeSec: Float,
        totalDuration: Float
    ) {
        val path = config.imageLocalPath
        if (path.isNullOrBlank()) return
        val bmp = getOrLoadStageBitmap(path, config.imageBlurRadius.roundToInt().coerceIn(0, 25)) ?: return

        val bw = bmp.width.toFloat().coerceAtLeast(1f)
        val bh = bmp.height.toFloat().coerceAtLeast(1f)
        val sxBase = width / bw
        val syBase = height / bh

        val kenBurnsScale = if (config.imageKenBurnsEnabled) {
            val prog = (timeSec / totalDuration.coerceAtLeast(1f)).coerceIn(0f, 1.5f)
            1f + config.imageKenBurnsSpeed.coerceIn(0f, 0.35f) * prog
        } else 1f

        val (drawW, drawH) = when (config.imageScaleMode) {
            ImageScaleMode.COVER -> {
                val s = max(sxBase, syBase) * kenBurnsScale
                (bw * s) to (bh * s)
            }
            ImageScaleMode.CONTAIN -> {
                val s = min(sxBase, syBase) * kenBurnsScale
                (bw * s) to (bh * s)
            }
            ImageScaleMode.FILL -> {
                (width * kenBurnsScale) to (height * kenBurnsScale)
            }
        }

        val left = (width - drawW) * 0.5f
        val top = (height - drawH) * 0.5f
        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), imagePaint)

        // Darken / Tint overlay
        val overlayAlpha = (config.imageDarkenOpacity.coerceIn(0f, 0.94f) * 255f).roundToInt()
        if (overlayAlpha > 1) {
            fillPaint.shader = null
            fillPaint.color = Color.argb(
                overlayAlpha,
                Color.red(config.imageTintColorHex),
                Color.green(config.imageTintColorHex),
                Color.blue(config.imageTintColorHex)
            )
            canvas.drawRect(0f, 0f, width, height, fillPaint)
        }
    }

    private fun drawVignette(canvas: Canvas, width: Float, height: Float, intensity: Float) {
        val clamped = intensity.coerceIn(0f, 1f)
        val radius = max(width, height) * 0.72f
        val edgeAlpha = (clamped * 210f).roundToInt().coerceIn(0, 230)
        fillPaint.shader = RadialGradient(
            width * 0.5f,
            height * 0.5f,
            radius.coerceAtLeast(1f),
            intArrayOf(
                Color.TRANSPARENT,
                Color.argb((edgeAlpha * 0.25f).roundToInt(), 0, 0, 0),
                Color.argb(edgeAlpha, 0, 0, 0)
            ),
            floatArrayOf(0.42f, 0.76f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, height, fillPaint)
        fillPaint.shader = null
    }

    private fun drawDeterministicFilmGrain(
        canvas: Canvas,
        width: Float,
        height: Float,
        seed: Int,
        intensity: Float,
        timeSec: Float
    ) {
        val shader = getOrBuildGrainShader(seed)
        // Quantized 24fps film gate cadence strictly from timeSec + seed -> zero sub-frame motion blur flicker!
        val frameIdx = floor(timeSec * 24f).toInt()
        val shiftX = hashFloat(seed xor 0x5A17, frameIdx * 3 + 1) * 256f
        val shiftY = hashFloat(seed xor 0x3C91, frameIdx * 3 + 2) * 256f
        val tileScale = (min(width, height) / 720f).coerceIn(0.85f, 2.2f)

        grainMatrix.reset()
        grainMatrix.postScale(tileScale, tileScale)
        grainMatrix.postTranslate(shiftX, shiftY)
        shader.setLocalMatrix(grainMatrix)

        grainPaint.shader = shader
        grainPaint.alpha = (intensity.coerceIn(0f, 1f) * 140f).roundToInt().coerceIn(0, 160)
        canvas.drawRect(0f, 0f, width, height, grainPaint)
        grainPaint.shader = null
    }

    private fun getOrBuildGrainShader(seed: Int): BitmapShader {
        val existing = cachedGrainShader
        if (existing != null && cachedGrainSeed == seed) {
            return existing
        }
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        val rng = Random(seed * 9973 + 4219)
        for (i in pixels.indices) {
            val v = rng.nextInt(256)
            // Centered organic monochrome grain (bright and dark specks)
            val isLight = v >= 128
            val c = if (isLight) 245 else 10
            val a = abs(v - 128) * 2
            pixels[i] = (a shl 24) or (c shl 16) or (c shl 8) or c
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        cachedGrainBitmap?.takeIf { !it.isRecycled }?.recycle()
        cachedGrainBitmap = bmp
        cachedGrainSeed = seed
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).also {
            cachedGrainShader = it
        }
    }

    @Synchronized
    private fun getOrLoadStageBitmap(localPath: String, blurRadius: Int): Bitmap? {
        val file = File(localPath)
        if (!file.exists()) return null

        if (cachedImagePath != localPath || cachedImageRaw == null || cachedImageRaw?.isRecycled == true) {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(localPath, opts)
            val maxDim = max(opts.outWidth, opts.outHeight).coerceAtLeast(1)
            val sampleSize = (maxDim / 1920).coerceAtLeast(1)
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val loaded = BitmapFactory.decodeFile(localPath, decodeOpts) ?: return null
            cachedImageRaw?.takeIf { !it.isRecycled }?.recycle()
            cachedImageBlurred?.takeIf { !it.isRecycled }?.recycle()
            cachedImagePath = localPath
            cachedImageRaw = loaded
            cachedImageBlurred = null
            cachedImageBlurRadius = -1
        }

        val raw = cachedImageRaw ?: return null
        if (blurRadius <= 0) return raw

        if (cachedImageBlurRadius == blurRadius && cachedImageBlurred != null && cachedImageBlurred?.isRecycled == false) {
            return cachedImageBlurred
        }

        // Fast deterministic downscale + multi-pass box blur (smooth at 60fps & 4K export)
        val blurred = createFastBlurredBitmap(raw, blurRadius)
        cachedImageBlurred?.takeIf { !it.isRecycled }?.recycle()
        cachedImageBlurred = blurred
        cachedImageBlurRadius = blurRadius
        return blurred
    }

    private fun createFastBlurredBitmap(source: Bitmap, radius: Int): Bitmap {
        val scale = (1f / (1f + radius * 0.22f)).coerceIn(0.12f, 0.55f)
        val w = (source.width * scale).roundToInt().coerceAtLeast(24)
        val h = (source.height * scale).roundToInt().coerceAtLeast(24)
        val small = Bitmap.createScaledBitmap(source, w, h, true)
        val r = (radius / 4).coerceIn(1, 7)
        val pixels = IntArray(w * h)
        val temp = IntArray(w * h)
        small.getPixels(pixels, 0, w, 0, 0, w, h)

        repeat(2) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                for (x in 0 until w) {
                    var sr = 0; var sg = 0; var sb = 0; var cnt = 0
                    val x0 = max(0, x - r)
                    val x1 = min(w - 1, x + r)
                    for (kx in x0..x1) {
                        val p = pixels[rowOff + kx]
                        sr += (p ushr 16) and 0xFF
                        sg += (p ushr 8) and 0xFF
                        sb += p and 0xFF
                        cnt++
                    }
                    temp[rowOff + x] = (0xFF shl 24) or ((sr / cnt) shl 16) or ((sg / cnt) shl 8) or (sb / cnt)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                for (y in 0 until h) {
                    var sr = 0; var sg = 0; var sb = 0; var cnt = 0
                    val y0 = max(0, y - r)
                    val y1 = min(h - 1, y + r)
                    for (ky in y0..y1) {
                        val p = temp[ky * w + x]
                        sr += (p ushr 16) and 0xFF
                        sg += (p ushr 8) and 0xFF
                        sb += p and 0xFF
                        cnt++
                    }
                    pixels[y * w + x] = (0xFF shl 24) or ((sr / cnt) shl 16) or ((sg / cnt) shl 8) or (sb / cnt)
                }
            }
        }
        small.setPixels(pixels, 0, w, 0, 0, w, h)
        return small
    }

    suspend fun importStageImageFromUri(uri: Uri): Result<ImportedStageImage> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: "StageBackground.jpg"
            val dir = File(context.filesDir, "stage_backgrounds").apply { mkdirs() }
            val ext = displayName.substringAfterLast('.', "jpg").lowercase().take(5)
            val target = File(dir, "bg_${UUID.randomUUID().toString().take(8)}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { out ->
                    input.copyTo(out)
                }
            } ?: throw IllegalStateException("Unable to read selected image.")
            // Verify valid image decodable
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(target.absolutePath, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) {
                target.delete()
                throw IllegalArgumentException("Selected file is not a supported image.")
            }
            ImportedStageImage(localPath = target.absolutePath, displayName = displayName)
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun hashFloat(seed: Int, index: Int): Float {
        var x = seed * 0x45d9f3b xor (index * 0x27d4eb2d)
        x = ((x ushr 16) xor x) * 0x45d9f3b
        x = ((x ushr 16) xor x) * 0x45d9f3b
        x = (x ushr 16) xor x
        return ((x and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat())
    }

    private fun positiveMod(v: Float, m: Float): Float {
        if (m <= 0f) return 0f
        val r = v % m
        return if (r < 0f) r + m else r
    }

    private fun normalizeAngleRad(rad: Float): Float {
        var a = rad
        val twoPi = (PI * 2.0).toFloat()
        while (a > PI) a -= twoPi
        while (a < -PI) a += twoPi
        return a
    }

    private fun luminance(color: Int): Float {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }

    private fun lightenColor(color: Int, amount: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * amount).roundToInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * amount).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * amount).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun darkenColor(color: Int, amount: Float): Int {
        val factor = (1f - amount).coerceIn(0f, 1f)
        return Color.rgb(
            (Color.red(color) * factor).roundToInt(),
            (Color.green(color) * factor).roundToInt(),
            (Color.blue(color) * factor).roundToInt()
        )
    }
}
