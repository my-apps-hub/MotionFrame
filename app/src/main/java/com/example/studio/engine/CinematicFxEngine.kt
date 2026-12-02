package com.example.studio.engine

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import com.example.studio.model.CinematicParam
import com.example.studio.model.CubicBezierSpec
import com.example.studio.model.DeterministicShakeConfig
import com.example.studio.model.DirectionalBlurMode
import com.example.studio.model.EasingType
import com.example.studio.model.KineticBlock
import com.example.studio.model.LayerBlendMode
import com.example.studio.model.SpringSolverConfig
import com.example.studio.model.TrimLineCap
import com.example.studio.model.TrimPathShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class EvaluatedShake(
    val dx: Float = 0f,
    val dy: Float = 0f,
    val rotationDeg: Float = 0f
)

/**
 * 100% Deterministic Cinematic Lighting, Blend Modes, Camera/Layer Shake,
 * Optical Lens Blur & Vector Trim Paths Engine:
 * - Zero per-frame randomness: every Light Sweep, Smooth Value-Noise Shake, Gaussian/Directional/Zoom Blur,
 *   and Trim Path segment is computed strictly from floating-point timeline time `t` and a Seed so scrubbing
 *   and 180° multi-sample Motion Blur offline exports remain completely flicker-free.
 */
class CinematicFxEngine(
    private val bitmapPool: OffscreenBitmapPool = OffscreenBitmapPool()
) {

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val sweepBandPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sweepMaskInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val sweepAddPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
    }
    private val trimStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }
    private val trimGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
    }

    companion object {
        /**
         * Configures a layer Paint with the requested Canvas Blend Mode (full API 29+ BlendMode
         * with graceful PorterDuff fallback on older API levels).
         */
        fun configureBlendPaint(paint: Paint, mode: LayerBlendMode) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                paint.xfermode = null
                paint.blendMode = when (mode) {
                    LayerBlendMode.NORMAL -> BlendMode.SRC_OVER
                    LayerBlendMode.SCREEN -> BlendMode.SCREEN
                    LayerBlendMode.ADD -> BlendMode.PLUS
                    LayerBlendMode.MULTIPLY -> BlendMode.MULTIPLY
                    LayerBlendMode.OVERLAY -> BlendMode.OVERLAY
                    LayerBlendMode.HARD_LIGHT -> BlendMode.HARD_LIGHT
                    LayerBlendMode.DIFFERENCE -> BlendMode.DIFFERENCE
                    LayerBlendMode.EXCLUSION -> BlendMode.EXCLUSION
                }
            } else {
                paint.xfermode = when (mode) {
                    LayerBlendMode.NORMAL -> null
                    LayerBlendMode.SCREEN -> PorterDuffXfermode(PorterDuff.Mode.SCREEN)
                    LayerBlendMode.ADD -> PorterDuffXfermode(PorterDuff.Mode.ADD)
                    LayerBlendMode.MULTIPLY -> PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
                    LayerBlendMode.OVERLAY,
                    LayerBlendMode.HARD_LIGHT -> PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
                    LayerBlendMode.DIFFERENCE,
                    LayerBlendMode.EXCLUSION -> PorterDuffXfermode(PorterDuff.Mode.XOR)
                }
            }
        }

        /**
         * Deterministic 2-octave smooth cubic Hermite value-noise shake solver.
         * Supports both Master Camera Shake and individual Layer Shake with keyframeable
         * Amplitude X/Y, Frequency, Rotation Shake, and Seed.
         */
        fun evaluateShake(
            config: DeterministicShakeConfig,
            easing: EasingType,
            customBezier: CubicBezierSpec?,
            spring: SpringSolverConfig?,
            timeSec: Float
        ): EvaluatedShake {
            if (!config.enabled) return EvaluatedShake()

            val ampX = LayoutAndCameraSolver.evaluateScalarTrack(
                keyframes = config.keyframesFor(CinematicParam.SHAKE_AMP_X),
                easing = easing,
                timeSec = timeSec,
                defaultValue = config.amplitudeX,
                customBezier = customBezier,
                spring = spring
            ).coerceIn(0f, 240f)

            val ampY = LayoutAndCameraSolver.evaluateScalarTrack(
                keyframes = config.keyframesFor(CinematicParam.SHAKE_AMP_Y),
                easing = easing,
                timeSec = timeSec,
                defaultValue = config.amplitudeY,
                customBezier = customBezier,
                spring = spring
            ).coerceIn(0f, 240f)

            val freq = LayoutAndCameraSolver.evaluateScalarTrack(
                keyframes = config.keyframesFor(CinematicParam.SHAKE_FREQUENCY),
                easing = easing,
                timeSec = timeSec,
                defaultValue = config.frequencyHz,
                customBezier = customBezier,
                spring = spring
            ).coerceIn(0.2f, 36f)

            val rotAmp = LayoutAndCameraSolver.evaluateScalarTrack(
                keyframes = config.keyframesFor(CinematicParam.SHAKE_ROTATION),
                easing = easing,
                timeSec = timeSec,
                defaultValue = config.rotationDeg,
                customBezier = customBezier,
                spring = spring
            ).coerceIn(0f, 45f)

            if (ampX < 0.05f && ampY < 0.05f && rotAmp < 0.02f) {
                return EvaluatedShake()
            }

            val phase = timeSec * freq
            val s = config.seed
            val nx = smoothFbm1D(phase, s * 31 + 11)
            val ny = smoothFbm1D(phase + 19.37f, s * 53 + 29)
            val nr = smoothFbm1D(phase * 0.85f + 43.11f, s * 79 + 47)

            return EvaluatedShake(
                dx = nx * ampX,
                dy = ny * ampY,
                rotationDeg = nr * rotAmp
            )
        }

        private fun smoothFbm1D(x: Float, seed: Int): Float {
            val o1 = smoothValueNoise1D(x, seed)
            val o2 = smoothValueNoise1D(x * 2.13f + 7.41f, seed * 17 + 101)
            return (o1 * 0.72f + o2 * 0.28f).coerceIn(-1f, 1f)
        }

        private fun smoothValueNoise1D(x: Float, seed: Int): Float {
            val i0 = floor(x).toInt()
            val f = x - i0
            // Quintic C2 smoothstep for buttery derivative continuity during 180° motion blur
            val u = f * f * f * (f * (f * 6f - 15f) + 10f)
            val v0 = hashSigned(i0, seed)
            val v1 = hashSigned(i0 + 1, seed)
            return v0 + (v1 - v0) * u
        }

        private fun hashSigned(n: Int, seed: Int): Float {
            var h = n * 374761393 + seed * 668265263
            h = (h xor (h ushr 13)) * 1274126177
            h = h xor (h ushr 16)
            val unit = (h and 0x7FFFFFFF).toFloat() / 0x7FFFFFFF.toFloat()
            return unit * 2f - 1f
        }
    }

    fun evalParam(block: KineticBlock, param: CinematicParam, timeSec: Float): Float {
        val fx = block.cinematicFx
        return LayoutAndCameraSolver.evaluateScalarTrack(
            keyframes = fx.keyframesFor(param),
            easing = block.easing,
            timeSec = timeSec,
            defaultValue = fx.baseValueFor(param),
            customBezier = block.customBezier,
            spring = block.proMotion.spring
        )
    }

    /**
     * Applies Cinematic Light Sweep (strictly clipped to the layer's alpha) and Optical Lens Blur
     * (Gaussian Rack-Focus Blur + Directional / Radial Zoom Blur) onto the layer's offscreen raster.
     */
    fun applyPostRasterEffects(
        block: KineticBlock,
        input: PreparedBlockVisual,
        timeSec: Float
    ): PreparedBlockVisual {
        val fx = block.cinematicFx
        if (!fx.hasRasterFx()) return input

        var working = input.raster
        var ownsWorking = input.ownsBitmap

        // 1. Cinematic Light Sweep (CC Light Sweep style, clipped strictly to rendered alpha)
        if (fx.lightSweep.enabled) {
            val swept = bakeLightSweep(working, block, timeSec)
            if (swept != null) {
                if (ownsWorking) bitmapPool.release(working.bitmap)
                working = swept
                ownsWorking = true
            }
        }

        // 2. Optical Lens Blur (Gaussian Focus Pull + Directional / Radial Zoom Blur)
        if (fx.lensBlur.enabled) {
            val gaussR = evalParam(block, CinematicParam.GAUSSIAN_BLUR, timeSec).coerceIn(0f, 60f)
            val dirAmt = evalParam(block, CinematicParam.DIR_BLUR_AMOUNT, timeSec).coerceIn(0f, 100f)
            val dirAng = evalParam(block, CinematicParam.DIR_BLUR_ANGLE, timeSec)

            if (gaussR > 0.6f) {
                val blurred = bakeGaussianBlur(working, gaussR)
                if (blurred != null) {
                    if (ownsWorking) bitmapPool.release(working.bitmap)
                    working = blurred
                    ownsWorking = true
                }
            }
            if (dirAmt > 0.8f) {
                val dirBlurred = bakeDirectionalOrZoomBlur(
                    src = working,
                    mode = fx.lensBlur.directionalMode,
                    amountPx = dirAmt,
                    angleDeg = dirAng
                )
                if (dirBlurred != null) {
                    if (ownsWorking) bitmapPool.release(working.bitmap)
                    working = dirBlurred
                    ownsWorking = true
                }
            }
        }

        return PreparedBlockVisual(working, ownsWorking)
    }

    private fun bakeLightSweep(
        src: WordRaster,
        block: KineticBlock,
        timeSec: Float
    ): WordRaster? {
        val cfg = block.cinematicFx.lightSweep
        val intensity = (evalParam(block, CinematicParam.SWEEP_INTENSITY, timeSec) / 100f).coerceIn(0f, 1.8f)
        if (intensity <= 0.01f) return null

        val posPct = evalParam(block, CinematicParam.SWEEP_POSITION, timeSec).coerceIn(-120f, 220f)
        val angleDeg = evalParam(block, CinematicParam.SWEEP_ANGLE, timeSec).coerceIn(-85f, 85f)
        val widthPct = evalParam(block, CinematicParam.SWEEP_WIDTH, timeSec).coerceIn(4f, 140f)
        val softness = (evalParam(block, CinematicParam.SWEEP_SOFTNESS, timeSec) / 100f).coerceIn(0.05f, 1f)

        val bmp = src.bitmap
        val w = bmp.width
        val h = bmp.height
        val outBmp = bitmapPool.acquire(w, h)
        val c = Canvas(outBmp)

        // Base rendered text bitmap
        bmpPaint.alpha = 255
        c.drawBitmap(bmp, 0f, 0f, bmpPaint)

        // Create alpha-clipped specular band buffer from pool
        val bandBmp = bitmapPool.acquire(w, h)
        try {
            val bc = Canvas(bandBmp)
            val spanW = max(src.textWidth, w * 0.65f)
            val centerX = (w - spanW) * 0.5f + spanW * (posPct / 100f)
            val centerY = h * 0.5f
            val bandHalfW = max(14f, spanW * (widthPct / 200f))
            val rad = angleDeg * (PI.toFloat() / 180f)
            val nx = cos(rad)
            val ny = sin(rad)

            val rCol = Color.red(cfg.colorHex)
            val gCol = Color.green(cfg.colorHex)
            val bCol = Color.blue(cfg.colorHex)

            val peakAlpha = (intensity.coerceAtMost(1f) * 245f).roundToInt().coerceIn(0, 255)
            val shoulderAlpha = (peakAlpha * (0.28f + 0.34f * (1f - softness))).roundToInt().coerceIn(0, 255)
            val innerStop = (0.5f - (0.36f * (1f - softness * 0.72f))).coerceIn(0.08f, 0.46f)

            sweepBandPaint.shader = LinearGradient(
                centerX - nx * bandHalfW,
                centerY - ny * bandHalfW,
                centerX + nx * bandHalfW,
                centerY + ny * bandHalfW,
                intArrayOf(
                    Color.argb(0, rCol, gCol, bCol),
                    Color.argb(shoulderAlpha, rCol, gCol, bCol),
                    Color.argb(peakAlpha, rCol, gCol, bCol),
                    Color.argb(shoulderAlpha, rCol, gCol, bCol),
                    Color.argb(0, rCol, gCol, bCol)
                ),
                floatArrayOf(0f, innerStop, 0.5f, 1f - innerStop, 1f),
                Shader.TileMode.CLAMP
            )
            bc.drawRect(0f, 0f, w.toFloat(), h.toFloat(), sweepBandPaint)
            sweepBandPaint.shader = null

            // Clip specular light band STRICTLY to source layer's rendered alpha!
            bc.drawBitmap(bmp, 0f, 0f, sweepMaskInPaint)

            // Composite specular band cleanly over text (Screen + extra hot-core pass for >100% intensity)
            sweepAddPaint.alpha = 255
            c.drawBitmap(bandBmp, 0f, 0f, sweepAddPaint)
            if (intensity > 1.02f) {
                sweepAddPaint.alpha = ((intensity - 1f).coerceIn(0f, 0.8f) * 235f).roundToInt()
                c.drawBitmap(bandBmp, 0f, 0f, sweepAddPaint)
            }
        } finally {
            bitmapPool.release(bandBmp)
        }

        return src.copy(bitmap = outBmp)
    }

    /**
     * Fast, 100% deterministic separable 3-pass sliding-window RGBA Gaussian Blur (0–60 px)
     * preserving true RGB + Alpha on every Android API level with zero RenderScript dependency.
     */
    private fun bakeGaussianBlur(src: WordRaster, radiusPx: Float): WordRaster? {
        val clampedR = radiusPx.coerceIn(0.5f, 60f)
        val pad = ceil(clampedR * 1.45f).toInt().coerceIn(2, 92)
        val bmp = src.bitmap
        val fullW = (bmp.width + pad * 2).coerceAtMost(2800)
        val fullH = (bmp.height + pad * 2).coerceAtMost(1800)

        // Downscale cleanly for large radii (>14 px) so even 60 px Depth-of-Field blur runs in ~2-4ms
        val scale = when {
            clampedR > 26f -> 0.38f
            clampedR > 12f -> 0.55f
            else -> 1f
        }
        val workW = max(16, (fullW * scale).roundToInt())
        val workH = max(16, (fullH * scale).roundToInt())
        val workRadius = max(1, (clampedR * scale * 0.72f).roundToInt()).coerceAtMost(32)

        val workBmp = bitmapPool.acquire(workW, workH)
        val wc = Canvas(workBmp)
        wc.save()
        wc.scale(scale, scale)
        bmpPaint.alpha = 255
        wc.drawBitmap(bmp, pad.toFloat(), pad.toFloat(), bmpPaint)
        wc.restore()

        val pixelCount = workW * workH
        val pixels = bitmapPool.acquireIntArray(pixelCount)
        val temp = bitmapPool.acquireIntArray(pixelCount)
        try {
            workBmp.getPixels(pixels, 0, workW, 0, 0, workW, workH)

            // 3 separable box blur passes converge tightly to an optical Gaussian kernel
            repeat(3) {
                boxBlurHorizontal(pixels, temp, workW, workH, workRadius)
                boxBlurVertical(temp, pixels, workW, workH, workRadius)
            }
            workBmp.setPixels(pixels, 0, workW, 0, 0, workW, workH)
        } finally {
            bitmapPool.releaseIntArray(pixels)
            bitmapPool.releaseIntArray(temp)
        }

        val outBmp = if (scale < 0.99f) {
            val upscaled = bitmapPool.acquire(fullW, fullH)
            val uc = Canvas(upscaled)
            bmpPaint.alpha = 255
            uc.drawBitmap(workBmp, null, RectF(0f, 0f, fullW.toFloat(), fullH.toFloat()), bmpPaint)
            bitmapPool.release(workBmp)
            upscaled
        } else {
            workBmp
        }

        return WordRaster(
            bitmap = outBmp,
            textWidth = src.textWidth,
            textHeight = src.textHeight,
            padX = src.padX + pad,
            padY = src.padY + pad,
            shards = src.shards
        )
    }

    private fun boxBlurHorizontal(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = r * 2 + 1
        for (y in 0 until h) {
            val row = y * w
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -r..r) {
                val p = src[row + i.coerceIn(0, w - 1)]
                aSum += (p ushr 24) and 0xFF
                rSum += (p ushr 16) and 0xFF
                gSum += (p ushr 8) and 0xFF
                bSum += p and 0xFF
            }
            for (x in 0 until w) {
                dst[row + x] = ((aSum / div) shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)
                val addP = src[row + min(w - 1, x + r + 1)]
                val subP = src[row + max(0, x - r)]
                aSum += ((addP ushr 24) and 0xFF) - ((subP ushr 24) and 0xFF)
                rSum += ((addP ushr 16) and 0xFF) - ((subP ushr 16) and 0xFF)
                gSum += ((addP ushr 8) and 0xFF) - ((subP ushr 8) and 0xFF)
                bSum += (addP and 0xFF) - (subP and 0xFF)
            }
        }
    }

    private fun boxBlurVertical(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int) {
        val div = r * 2 + 1
        for (x in 0 until w) {
            var aSum = 0
            var rSum = 0
            var gSum = 0
            var bSum = 0
            for (i in -r..r) {
                val p = src[i.coerceIn(0, h - 1) * w + x]
                aSum += (p ushr 24) and 0xFF
                rSum += (p ushr 16) and 0xFF
                gSum += (p ushr 8) and 0xFF
                bSum += p and 0xFF
            }
            for (y in 0 until h) {
                dst[y * w + x] = ((aSum / div) shl 24) or
                    ((rSum / div) shl 16) or
                    ((gSum / div) shl 8) or
                    (bSum / div)
                val addP = src[min(h - 1, y + r + 1) * w + x]
                val subP = src[max(0, y - r) * w + x]
                aSum += ((addP ushr 24) and 0xFF) - ((subP ushr 24) and 0xFF)
                rSum += ((addP ushr 16) and 0xFF) - ((subP ushr 16) and 0xFF)
                gSum += ((addP ushr 8) and 0xFF) - ((subP ushr 8) and 0xFF)
                bSum += (addP and 0xFF) - (subP and 0xFF)
            }
        }
    }

    /**
     * Deterministic multi-tap Directional (Linear Motion) & Radial Zoom Optical Blur.
     */
    private fun bakeDirectionalOrZoomBlur(
        src: WordRaster,
        mode: DirectionalBlurMode,
        amountPx: Float,
        angleDeg: Float
    ): WordRaster? {
        val bmp = src.bitmap
        val clamped = amountPx.coerceIn(1f, 100f)
        val taps = (7 + (clamped / 11f).roundToInt() * 2).coerceIn(7, 17) // odd count
        val half = taps / 2

        val rad = angleDeg * (PI.toFloat() / 180f)
        val dirX = cos(rad)
        val dirY = sin(rad)

        val padXExtra = if (mode == DirectionalBlurMode.LINEAR) {
            ceil(abs(dirX) * clamped).toInt() + 6
        } else {
            ceil(bmp.width * (clamped / 240f)).toInt() + 8
        }
        val padYExtra = if (mode == DirectionalBlurMode.LINEAR) {
            ceil(abs(dirY) * clamped).toInt() + 6
        } else {
            ceil(bmp.height * (clamped / 240f)).toInt() + 8
        }

        val outW = (bmp.width + padXExtra * 2).coerceAtMost(2800)
        val outH = (bmp.height + padYExtra * 2).coerceAtMost(1800)
        val outBmp = bitmapPool.acquire(outW, outH)
        val c = Canvas(outBmp)

        val weights = FloatArray(taps) { idx ->
            val u = (idx - half).toFloat() / max(1, half).toFloat()
            exp(-u * u * 1.45f)
        }
        val weightSum = weights.sum().coerceAtLeast(0.01f)
        val cx = outW * 0.5f
        val cy = outH * 0.5f
        val halfSrcW = bmp.width * 0.5f
        val halfSrcH = bmp.height * 0.5f

        for (i in 0 until taps) {
            val u = (i - half).toFloat() / max(1, half).toFloat()
            val wNorm = weights[i] / weightSum
            // Boost slight overlap coverage so translucent blur streaks look rich and optical
            val alphaInt = ((wNorm * 1.65f).coerceIn(0.05f, 1f) * 255f).roundToInt()
            bmpPaint.alpha = alphaInt
            c.save()
            if (mode == DirectionalBlurMode.LINEAR) {
                c.translate(cx + dirX * clamped * u, cy + dirY * clamped * u)
                c.drawBitmap(bmp, -halfSrcW, -halfSrcH, bmpPaint)
            } else {
                val zoomScale = (1f + u * (clamped / 160f)).coerceIn(0.42f, 2.1f)
                c.translate(cx, cy)
                c.scale(zoomScale, zoomScale)
                c.drawBitmap(bmp, -halfSrcW, -halfSrcH, bmpPaint)
            }
            c.restore()
        }
        bmpPaint.alpha = 255

        return WordRaster(
            bitmap = outBmp,
            textWidth = src.textWidth,
            textHeight = src.textHeight,
            padX = src.padX + padXExtra,
            padY = src.padY + padYExtra,
            shards = src.shards
        )
    }

    /**
     * Draws deterministic AE-style Vector Trim Paths (Underline, Double Line, Frame Box,
     * Corner Brackets, Circle Halo, Cross Slash) around the text block in local transform space.
     */
    fun drawTrimPath(
        canvas: Canvas,
        block: KineticBlock,
        raster: WordRaster,
        timeSec: Float,
        alphaFactor: Float,
        isRtl: Boolean
    ) {
        val cfg = block.cinematicFx.trimPath
        if (!cfg.enabled || alphaFactor <= 0.01f) return

        val startPct = evalParam(block, CinematicParam.TRIM_START, timeSec).coerceIn(0f, 100f)
        val endPct = evalParam(block, CinematicParam.TRIM_END, timeSec).coerceIn(0f, 100f)
        val offsetDeg = evalParam(block, CinematicParam.TRIM_OFFSET, timeSec)
        val strokeW = evalParam(block, CinematicParam.TRIM_STROKE_WIDTH, timeSec).coerceIn(1f, 32f)
        val pad = evalParam(block, CinematicParam.TRIM_PADDING, timeSec).coerceIn(0f, 100f)

        val loPct = min(startPct, endPct)
        val hiPct = max(startPct, endPct)
        val spanPct = hiPct - loPct
        if (spanPct <= 0.15f) return

        val hw = raster.textWidth * 0.5f + pad
        val hh = raster.textHeight * 0.5f + pad * 0.72f
        val fullPaths = buildTrimPathsGeometry(cfg.shape, hw, hh, isRtl)

        val cap = when (cfg.lineCap) {
            TrimLineCap.ROUND -> Paint.Cap.ROUND
            TrimLineCap.BUTT -> Paint.Cap.BUTT
            TrimLineCap.SQUARE -> Paint.Cap.SQUARE
        }

        val alphaInt = (alphaFactor.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        val rCol = Color.red(cfg.colorHex)
        val gCol = Color.green(cfg.colorHex)
        val bCol = Color.blue(cfg.colorHex)

        trimStrokePaint.color = Color.argb(alphaInt, rCol, gCol, bCol)
        trimStrokePaint.strokeWidth = strokeW
        trimStrokePaint.strokeCap = cap
        trimStrokePaint.pathEffect = if (cfg.dashed) {
            DashPathEffect(floatArrayOf(strokeW * 2.6f, strokeW * 1.8f), 0f)
        } else {
            null
        }

        val offsetFrac = ((offsetDeg / 360f) % 1f + 1f) % 1f
        val segStartFrac = (loPct / 100f + offsetFrac) % 1f
        val spanFrac = (spanPct / 100f).coerceIn(0f, 1f)

        val trimmedPath = Path()
        val pm = PathMeasure()
        for (p in fullPaths) {
            pm.setPath(p, false)
            do {
                val len = pm.length
                if (len <= 0.5f) continue
                val d0 = segStartFrac * len
                val dLen = spanFrac * len
                if (d0 + dLen <= len) {
                    pm.getSegment(d0, d0 + dLen, trimmedPath, true)
                } else {
                    pm.getSegment(d0, len, trimmedPath, true)
                    val rem = (d0 + dLen) - len
                    if (rem > 0.5f) {
                        pm.getSegment(0f, rem, trimmedPath, true)
                    }
                }
            } while (pm.nextContour())
        }

        if (cfg.glowEnabled) {
            trimGlowPaint.color = Color.argb((alphaInt * 0.62f).roundToInt(), rCol, gCol, bCol)
            trimGlowPaint.strokeWidth = strokeW * 2.2f
            trimGlowPaint.strokeCap = cap
            trimGlowPaint.pathEffect = trimStrokePaint.pathEffect
            trimGlowPaint.maskFilter = BlurMaskFilter(max(4f, strokeW * 1.9f), BlurMaskFilter.Blur.NORMAL)
            canvas.drawPath(trimmedPath, trimGlowPaint)
            trimGlowPaint.maskFilter = null
        }

        canvas.drawPath(trimmedPath, trimStrokePaint)
    }

    private fun buildTrimPathsGeometry(
        shape: TrimPathShape,
        hw: Float,
        hh: Float,
        isRtl: Boolean
    ): List<Path> {
        return when (shape) {
            TrimPathShape.UNDERLINE -> listOf(
                Path().apply {
                    val y = hh
                    if (isRtl) {
                        moveTo(hw, y)
                        lineTo(-hw, y)
                    } else {
                        moveTo(-hw, y)
                        lineTo(hw, y)
                    }
                }
            )

            TrimPathShape.DOUBLE_LINE -> listOf(
                Path().apply {
                    if (isRtl) {
                        moveTo(hw, -hh)
                        lineTo(-hw, -hh)
                    } else {
                        moveTo(-hw, -hh)
                        lineTo(hw, -hh)
                    }
                },
                Path().apply {
                    if (isRtl) {
                        moveTo(-hw, hh)
                        lineTo(hw, hh)
                    } else {
                        moveTo(hw, hh)
                        lineTo(-hw, hh)
                    }
                }
            )

            TrimPathShape.FRAME_BOX -> listOf(
                Path().apply {
                    val radius = min(hw, hh) * 0.16f
                    addRoundRect(RectF(-hw, -hh, hw, hh), radius, radius, Path.Direction.CW)
                }
            )

            TrimPathShape.CORNER_BRACKETS -> {
                val bLen = min(hw * 0.42f, hh * 0.68f).coerceAtLeast(18f)
                listOf(
                    Path().apply {
                        moveTo(-hw, -hh + bLen)
                        lineTo(-hw, -hh)
                        lineTo(-hw + bLen, -hh)
                    },
                    Path().apply {
                        moveTo(hw - bLen, -hh)
                        lineTo(hw, -hh)
                        lineTo(hw, -hh + bLen)
                    },
                    Path().apply {
                        moveTo(hw, hh - bLen)
                        lineTo(hw, hh)
                        lineTo(hw - bLen, hh)
                    },
                    Path().apply {
                        moveTo(-hw + bLen, hh)
                        lineTo(-hw, hh)
                        lineTo(-hw, hh - bLen)
                    }
                )
            }

            TrimPathShape.CIRCLE_HALO -> listOf(
                Path().apply {
                    val rx = hw * 1.12f
                    val ry = max(hh * 1.28f, sqrt(hw * hh) * 0.72f)
                    addOval(RectF(-rx, -ry, rx, ry), Path.Direction.CW)
                }
            )

            TrimPathShape.CROSS_SLASH -> listOf(
                Path().apply {
                    if (isRtl) {
                        moveTo(hw * 1.06f, -hh * 0.82f)
                        lineTo(-hw * 1.06f, hh * 0.82f)
                    } else {
                        moveTo(-hw * 1.06f, hh * 0.82f)
                        lineTo(hw * 1.06f, -hh * 0.82f)
                    }
                }
            )
        }
    }
}
