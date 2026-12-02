package com.example.studio.engine

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Camera
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import com.example.studio.model.CubicBezierSpec
import com.example.studio.model.EasingType
import com.example.studio.model.KineticBlock
import com.example.studio.model.MotionPathKeyframe
import com.example.studio.model.ProMotionParam
import com.example.studio.model.RangeUnitMode
import com.example.studio.model.RevealContentMode
import com.example.studio.model.ScalarKeyframe
import com.example.studio.model.SpringSolverConfig
import com.example.studio.model.TypewriterCursorStyle
import com.example.studio.model.containsArabic
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class PreparedBlockVisual(
    val raster: WordRaster,
    val ownsBitmap: Boolean
)

/**
 * 100% Deterministic, Arabic-Safe Pro Motion, 2.5D Perspective & Kinetic Physics Engine:
 * - Closed-form analytical Spring / Overshoot solver from keyframe outgoing velocity
 * - Hardware-accelerated 2.5D Perspective Tilt X/Y, Skew X/Y & 3D Extrusion / Long Shadow
 * - Arabic-safe AE-Style Range Text Animator (Words / Lines / Latin Chars)
 * - Arabic-safe Typewriter with deterministic blinking cursor, Number Counter, and Text on Arc
 */
class ProMotionEngine(
    private val bitmapPool: OffscreenBitmapPool = OffscreenBitmapPool()
) {

    private val camera3D = Camera()
    private val matrix3D = Matrix()
    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val extrudePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val blurPassPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    companion object {
        /**
         * Analytical closed-form damped harmonic spring overshoot evaluated strictly from
         * floating-point timeline time `t` and the keyframe segment's outgoing velocity.
         * Zero frame-to-frame state — 100% deterministic for scrubbing & 180° Motion Blur!
         */
        fun evaluateScalarWithSpring(
            keyframes: List<ScalarKeyframe>,
            easing: EasingType,
            timeSec: Float,
            defaultValue: Float,
            customBezier: CubicBezierSpec?,
            spring: SpringSolverConfig?
        ): Float {
            if (keyframes.isEmpty()) return defaultValue
            val sorted = keyframes.sortedBy { it.timeSec }
            val baseVal = evaluateScalarRaw(sorted, easing, timeSec, defaultValue, customBezier)
            if (spring == null || !spring.enabled || sorted.size < 2) return baseVal

            // Find the most recent keyframe `kEnd` that we have just settled past
            var settledIdx = -1
            for (i in 1 until sorted.size) {
                val kPrev = sorted[i - 1]
                val kCurr = sorted[i]
                if (timeSec >= kCurr.timeSec) {
                    val nextTime = sorted.getOrNull(i + 1)?.timeSec ?: Float.POSITIVE_INFINITY
                    // Apply spring settle after the last keyframe OR on a flat hold segment
                    val isFlatHold = i < sorted.lastIndex &&
                        abs(sorted[i + 1].value - kCurr.value) < 0.001f &&
                        timeSec < nextTime
                    if (i == sorted.lastIndex || isFlatHold) {
                        if (abs(kCurr.value - kPrev.value) > 0.001f) {
                            settledIdx = i
                        }
                    }
                }
            }
            if (settledIdx <= 0) return baseVal

            val kSettle = sorted[settledIdx]
            val dt = timeSec - kSettle.timeSec
            if (dt <= 0.0001f || dt > 3.5f) return baseVal

            // Finite-difference outgoing velocity right before kSettle
            val eps = 0.004f
            val tBefore = (kSettle.timeSec - eps).coerceAtLeast(sorted[settledIdx - 1].timeSec)
            val actualEps = (kSettle.timeSec - tBefore).coerceAtLeast(0.001f)
            val valBefore = evaluateScalarRaw(sorted, easing, tBefore, defaultValue, customBezier)
            val velocity = ((kSettle.value - valBefore) / actualEps).coerceIn(-6000f, 6000f)

            return baseVal + computeSpringOvershoot(velocity, dt, spring.stiffness, spring.damping)
        }

        fun evaluateMotionPathWithSpring(
            keyframes: List<MotionPathKeyframe>,
            easing: EasingType,
            timeSec: Float,
            customBezier: CubicBezierSpec?,
            spring: SpringSolverConfig?
        ): Pair<Float, Float> {
            if (keyframes.isEmpty()) return 0f to 0f
            val sorted = keyframes.sortedBy { it.timeSec }
            val (bx, by) = evaluateMotionPathRaw(sorted, easing, timeSec, customBezier)
            if (spring == null || !spring.enabled || sorted.size < 2) return bx to by

            val kLast = sorted.last()
            val dt = timeSec - kLast.timeSec
            if (dt <= 0.0001f || dt > 3.5f) return bx to by

            val eps = 0.004f
            val tBefore = (kLast.timeSec - eps).coerceAtLeast(sorted[sorted.lastIndex - 1].timeSec)
            val actualEps = (kLast.timeSec - tBefore).coerceAtLeast(0.001f)
            val (xPrev, yPrev) = evaluateMotionPathRaw(sorted, easing, tBefore, customBezier)
            val vx = ((kLast.offsetX - xPrev) / actualEps).coerceIn(-8000f, 8000f)
            val vy = ((kLast.offsetY - yPrev) / actualEps).coerceIn(-8000f, 8000f)

            val ox = computeSpringOvershoot(vx, dt, spring.stiffness, spring.damping)
            val oy = computeSpringOvershoot(vy, dt, spring.stiffness, spring.damping)
            return (bx + ox) to (by + oy)
        }

        private fun computeSpringOvershoot(
            velocity: Float,
            dt: Float,
            stiffnessRaw: Float,
            dampingRaw: Float
        ): Float {
            if (abs(velocity) < 0.01f) return 0f
            val k = stiffnessRaw.coerceIn(30f, 700f)
            val c = dampingRaw.coerceIn(2.5f, 60f)
            val omega0 = sqrt(k)
            val zeta = (c / (2f * omega0)).coerceIn(0.06f, 0.96f)
            val omegaD = omega0 * sqrt(max(0.01f, 1f - zeta * zeta))
            val decay = exp(-zeta * omega0 * dt)
            if (decay < 0.0004f) return 0f
            // Scale by 0.62 so high-speed Bezier arrivals overshoot crisply without wild clipping
            return (velocity * 0.62f / omegaD) * decay * sin(omegaD * dt)
        }

        internal fun evaluateScalarRaw(
            sorted: List<ScalarKeyframe>,
            easing: EasingType,
            timeSec: Float,
            defaultValue: Float,
            customBezier: CubicBezierSpec?
        ): Float {
            if (sorted.isEmpty()) return defaultValue
            if (sorted.size == 1 || timeSec <= sorted.first().timeSec) return sorted.first().value
            if (timeSec >= sorted.last().timeSec) return sorted.last().value
            for (i in 0 until sorted.lastIndex) {
                val k0 = sorted[i]
                val k1 = sorted[i + 1]
                if (timeSec in k0.timeSec..k1.timeSec) {
                    val span = (k1.timeSec - k0.timeSec).coerceAtLeast(0.001f)
                    val rawT = ((timeSec - k0.timeSec) / span).coerceIn(0f, 1f)
                    val u = if (customBezier != null) {
                        EasingFunctions.evaluate(customBezier, rawT)
                    } else {
                        EasingFunctions.evaluate(easing, rawT)
                    }
                    return EasingFunctions.lerp(k0.value, k1.value, u)
                }
            }
            return sorted.last().value
        }

        internal fun evaluateMotionPathRaw(
            sorted: List<MotionPathKeyframe>,
            easing: EasingType,
            timeSec: Float,
            customBezier: CubicBezierSpec?
        ): Pair<Float, Float> {
            if (sorted.isEmpty()) return 0f to 0f
            if (sorted.size == 1 || timeSec <= sorted.first().timeSec) {
                return sorted.first().offsetX to sorted.first().offsetY
            }
            if (timeSec >= sorted.last().timeSec) {
                return sorted.last().offsetX to sorted.last().offsetY
            }
            for (i in 0 until sorted.lastIndex) {
                val k0 = sorted[i]
                val k1 = sorted[i + 1]
                if (timeSec in k0.timeSec..k1.timeSec) {
                    val span = (k1.timeSec - k0.timeSec).coerceAtLeast(0.001f)
                    val rawT = ((timeSec - k0.timeSec) / span).coerceIn(0f, 1f)
                    val u = if (customBezier != null) {
                        EasingFunctions.evaluate(customBezier, rawT)
                    } else {
                        EasingFunctions.evaluate(easing, rawT)
                    }
                    return LayoutAndCameraSolver.evalCubicBezier2D(k0, k1, u)
                }
            }
            return sorted.last().offsetX to sorted.last().offsetY
        }
    }

    fun evalParam(block: KineticBlock, param: ProMotionParam, timeSec: Float): Float {
        val pm = block.proMotion
        return evaluateScalarWithSpring(
            keyframes = pm.keyframesFor(param),
            easing = block.easing,
            timeSec = timeSec,
            defaultValue = pm.baseValueFor(param),
            customBezier = block.customBezier,
            spring = pm.spring
        )
    }

    /**
     * Applies keyframeable 2.5D Perspective Tilt X/Y and Skew X/Y directly onto the canvas
     * around the block's center `(0, 0)`.
     */
    fun apply25DTransform(canvas: Canvas, block: KineticBlock, timeSec: Float) {
        val p = block.proMotion.perspective
        if (!p.enabled) return

        val skewXDeg = evalParam(block, ProMotionParam.SKEW_X, timeSec).coerceIn(-68f, 68f)
        val skewYDeg = evalParam(block, ProMotionParam.SKEW_Y, timeSec).coerceIn(-68f, 68f)
        val tiltXDeg = evalParam(block, ProMotionParam.TILT_X, timeSec).coerceIn(-88f, 88f)
        val tiltYDeg = evalParam(block, ProMotionParam.TILT_Y, timeSec).coerceIn(-88f, 88f)
        val perspStrength = evalParam(block, ProMotionParam.PERSPECTIVE_STRENGTH, timeSec).coerceIn(0f, 100f)

        if (abs(skewXDeg) > 0.05f || abs(skewYDeg) > 0.05f) {
            val sx = tan(skewXDeg * (PI.toFloat() / 180f)).coerceIn(-2.2f, 2.2f)
            val sy = tan(skewYDeg * (PI.toFloat() / 180f)).coerceIn(-2.2f, 2.2f)
            canvas.skew(sx, sy)
        }

        if (abs(tiltXDeg) > 0.05f || abs(tiltYDeg) > 0.05f) {
            camera3D.save()
            // Map Perspective Strength (0..100%) to Android Camera Z distance (-30f .. -4.2f)
            val camZ = -EasingFunctions.lerp(28f, 4.4f, perspStrength / 100f)
            camera3D.setLocation(0f, 0f, camZ)
            if (abs(tiltXDeg) > 0.05f) camera3D.rotateX(tiltXDeg)
            if (abs(tiltYDeg) > 0.05f) camera3D.rotateY(tiltYDeg)
            matrix3D.reset()
            camera3D.getMatrix(matrix3D)
            camera3D.restore()
            canvas.concat(matrix3D)
        }
    }

    /**
     * Resolves any active Reveal Mode (Arabic-safe Typewriter / Number Counter), Text on Arc,
     * Arabic-safe AE Range Text Animator, and 3D Extrusion / Long Shadow BEFORE Destruction FX
     * are applied so shards, slices, dust, glitch, and liquid seamlessly inherit all 3D & reveal styling!
     */
    fun prepareBlockRaster(
        block: KineticBlock,
        baseRaster: WordRaster,
        bitmapCache: WordBitmapCache,
        projectRtl: Boolean,
        trackingEm: Float,
        gradAngle: Float,
        gradOffset: Float,
        timeSec: Float
    ): PreparedBlockVisual {
        val pm = block.proMotion
        if (!pm.hasCustomRasterPipeline()) {
            return PreparedBlockVisual(baseRaster, ownsBitmap = false)
        }

        var workingRaster = baseRaster
        var ownsWorking = false
        val revealCfg = pm.revealAndArc

        // 1. Resolve effective text for Typewriter or Number Counter (100% Arabic-safe single string!)
        var effectiveText = block.text
        var showTypewriterCursor = false
        if (revealCfg.revealMode == RevealContentMode.NUMBER_COUNTER) {
            val counterVal = evalParam(block, ProMotionParam.COUNTER_VALUE, timeSec)
            effectiveText = formatCounterText(
                value = counterVal,
                prefix = revealCfg.counterPrefix,
                suffix = revealCfg.counterSuffix,
                decimals = revealCfg.counterDecimals,
                useCommas = revealCfg.counterUseCommas
            )
            workingRaster = bitmapCache.getOrRender(
                block = block,
                projectRtl = projectRtl,
                currentTrackingEm = trackingEm,
                evaluatedGradAngleDeg = gradAngle,
                evaluatedGradOffset = gradOffset,
                overrideText = effectiveText
            )
        } else if (revealCfg.revealMode == RevealContentMode.TYPEWRITER) {
            val prog = evalParam(block, ProMotionParam.TYPEWRITER_PROGRESS, timeSec).coerceIn(0f, 100f)
            val fullText = block.text
            var visibleCount = ((fullText.length * prog) / 100f).roundToInt().coerceIn(0, fullText.length)
            // Arabic RTL & diacritic safety: never slice inside a combining mark / Tashkeel cluster
            while (visibleCount > 0 && visibleCount < fullText.length) {
                val nextType = Character.getType(fullText[visibleCount])
                if (nextType == Character.NON_SPACING_MARK.toInt() || nextType == Character.COMBINING_SPACING_MARK.toInt()) {
                    visibleCount++
                } else {
                    break
                }
            }
            effectiveText = if (visibleCount <= 0) "" else fullText.substring(0, visibleCount)
            // Deterministic blinking cursor at 2.4 Hz
            val blinkOn = floor(timeSec * 2.4f).toInt() % 2 == 0
            showTypewriterCursor = revealCfg.cursorEnabled &&
                revealCfg.cursorStyle != TypewriterCursorStyle.NONE &&
                (prog < 99.5f || blinkOn)

            if (effectiveText.isNotEmpty()) {
                workingRaster = bitmapCache.getOrRender(
                    block = block,
                    projectRtl = projectRtl,
                    currentTrackingEm = trackingEm,
                    evaluatedGradAngleDeg = gradAngle,
                    evaluatedGradOffset = gradOffset,
                    overrideText = effectiveText
                )
            } else {
                // Create minimal transparent raster so cursor can still blink cleanly at 0%
                val emptyBmp = bitmapPool.acquire(64, max(64, block.fontSize.roundToInt() + 32))
                workingRaster = WordRaster(emptyBmp, 12f, block.fontSize, 26f, 16f, emptyList())
                ownsWorking = true
            }

            if (showTypewriterCursor) {
                val withCursor = bakeTypewriterCursor(
                    src = workingRaster,
                    block = block,
                    style = revealCfg.cursorStyle,
                    isRtl = projectRtl || containsArabic(fullText)
                )
                if (ownsWorking) bitmapPool.release(workingRaster.bitmap)
                workingRaster = withCursor
                ownsWorking = true
            }
        }

        // 2. Text on Path / Arc (curving whole connected Arabic words, or English chars/words)
        if (revealCfg.arcEnabled && effectiveText.isNotBlank()) {
            val radius = evalParam(block, ProMotionParam.ARC_RADIUS, timeSec)
            val pathOffsetDeg = evalParam(block, ProMotionParam.ARC_OFFSET, timeSec)
            if (abs(radius) >= 45f) {
                val arced = renderTextOnArc(
                    block = block,
                    text = effectiveText,
                    radius = radius,
                    pathOffsetDeg = pathOffsetDeg,
                    bitmapCache = bitmapCache,
                    projectRtl = projectRtl,
                    trackingEm = trackingEm,
                    gradAngle = gradAngle,
                    gradOffset = gradOffset
                )
                if (arced != null) {
                    if (ownsWorking) bitmapPool.release(workingRaster.bitmap)
                    workingRaster = arced
                    ownsWorking = true
                }
            }
        } else if (pm.rangeAnimator.enabled && effectiveText.isNotBlank()) {
            // 3. AE-Style Range Text Animator (Arabic-Safe Words / Lines / Latin Chars)
            val ranged = renderRangeAnimatedRaster(
                block = block,
                text = effectiveText,
                bitmapCache = bitmapCache,
                projectRtl = projectRtl,
                trackingEm = trackingEm,
                gradAngle = gradAngle,
                gradOffset = gradOffset,
                timeSec = timeSec
            )
            if (ranged != null) {
                if (ownsWorking) bitmapPool.release(workingRaster.bitmap)
                workingRaster = ranged
                ownsWorking = true
            }
        }

        // 4. 3D Extrusion / Long Shadow (baked cleanly behind text BEFORE Cinematic & Destruction FX)
        if (pm.perspective.extrudeEnabled) {
            val depth = evalParam(block, ProMotionParam.EXTRUDE_DEPTH, timeSec).coerceIn(0f, 80f)
            val angleDeg = evalParam(block, ProMotionParam.EXTRUDE_ANGLE, timeSec)
            if (depth > 0.5f) {
                val extruded = bake3DExtrusion(
                    src = workingRaster,
                    depthPx = depth,
                    angleDeg = angleDeg,
                    extrudeColorHex = pm.perspective.extrudeColorHex,
                    shadingGradient = pm.perspective.extrudeShadingGradient
                )
                if (ownsWorking) bitmapPool.release(workingRaster.bitmap)
                workingRaster = extruded
                ownsWorking = true
            }
        }

        return PreparedBlockVisual(workingRaster, ownsWorking)
    }

    private fun formatCounterText(
        value: Float,
        prefix: String,
        suffix: String,
        decimals: Int,
        useCommas: Boolean
    ): String {
        val dec = decimals.coerceIn(0, 3)
        val pattern = if (useCommas) "%,.${dec}f" else "%.${dec}f"
        val formatted = String.format(Locale.US, pattern, value.toDouble())
        return "$prefix$formatted$suffix"
    }

    private fun bakeTypewriterCursor(
        src: WordRaster,
        block: KineticBlock,
        style: TypewriterCursorStyle,
        isRtl: Boolean
    ): WordRaster {
        val bmp = src.bitmap
        val cursorW = if (style == TypewriterCursorStyle.BLOCK) {
            (block.fontSize * 0.42f).coerceIn(14f, 44f)
        } else {
            (block.fontSize * 0.085f).coerceIn(4f, 11f)
        }
        val extraW = (cursorW + 18f).roundToInt()
        val outW = (bmp.width + extraW).coerceAtMost(2800)
        val outH = bmp.height
        val outBmp = bitmapPool.acquire(outW, outH)
        val c = Canvas(outBmp)

        bmpPaint.alpha = 255
        val drawBmpX = if (isRtl) extraW.toFloat() else 0f
        c.drawBitmap(bmp, drawBmpX, 0f, bmpPaint)

        val cursorH = (src.textHeight * 0.82f).coerceIn(24f, outH - 8f)
        val cursorTop = (outH - cursorH) * 0.5f
        val cursorLeft = if (isRtl) {
            (drawBmpX + src.padX - cursorW - 6f).coerceAtLeast(4f)
        } else {
            (src.padX + src.textWidth + 6f).coerceAtMost(outW - cursorW - 4f)
        }
        cursorPaint.color = block.colorHex
        c.drawRoundRect(
            cursorLeft,
            cursorTop,
            cursorLeft + cursorW,
            cursorTop + cursorH,
            3f,
            3f,
            cursorPaint
        )
        return WordRaster(
            bitmap = outBmp,
            textWidth = src.textWidth + cursorW + 8f,
            textHeight = src.textHeight,
            padX = src.padX,
            padY = src.padY,
            shards = src.shards
        )
    }

    private fun bake3DExtrusion(
        src: WordRaster,
        depthPx: Float,
        angleDeg: Float,
        extrudeColorHex: Int,
        shadingGradient: Boolean
    ): WordRaster {
        val bmp = src.bitmap
        val rad = angleDeg * (PI.toFloat() / 180f)
        val dxTotal = cos(rad) * depthPx
        val dyTotal = sin(rad) * depthPx

        val padExtraX = ceil(abs(dxTotal)).toInt() + 4
        val padExtraY = ceil(abs(dyTotal)).toInt() + 4
        val outW = (bmp.width + padExtraX * 2).coerceAtMost(2800)
        val outH = (bmp.height + padExtraY * 2).coerceAtMost(1800)
        val outBmp = bitmapPool.acquire(outW, outH)
        val c = Canvas(outBmp)

        val steps = max(4, (depthPx * 1.15f).roundToInt()).coerceIn(4, 56)
        val rBase = Color.red(extrudeColorHex)
        val gBase = Color.green(extrudeColorHex)
        val bBase = Color.blue(extrudeColorHex)

        // Draw back-to-front extrusion layers
        for (s in steps downTo 1) {
            val frac = s / steps.toFloat()
            val sx = padExtraX + dxTotal * frac
            val sy = padExtraY + dyTotal * frac

            val shade = if (shadingGradient) {
                (1f - frac * 0.62f).coerceIn(0.28f, 1f)
            } else {
                0.85f
            }
            val rr = (rBase * shade).roundToInt().coerceIn(0, 255)
            val gg = (gBase * shade).roundToInt().coerceIn(0, 255)
            val bb = (bBase * shade).roundToInt().coerceIn(0, 255)
            extrudePaint.colorFilter = PorterDuffColorFilter(Color.rgb(rr, gg, bb), PorterDuff.Mode.SRC_IN)
            extrudePaint.alpha = 255
            c.drawBitmap(bmp, sx, sy, extrudePaint)
        }
        extrudePaint.colorFilter = null

        // Crisp front face on top
        bmpPaint.alpha = 255
        c.drawBitmap(bmp, padExtraX.toFloat(), padExtraY.toFloat(), bmpPaint)

        return WordRaster(
            bitmap = outBmp,
            textWidth = src.textWidth,
            textHeight = src.textHeight,
            padX = src.padX + padExtraX,
            padY = src.padY + padExtraY,
            shards = src.shards
        )
    }

    private fun renderRangeAnimatedRaster(
        block: KineticBlock,
        text: String,
        bitmapCache: WordBitmapCache,
        projectRtl: Boolean,
        trackingEm: Float,
        gradAngle: Float,
        gradOffset: Float,
        timeSec: Float
    ): WordRaster? {
        val cfg = block.proMotion.rangeAnimator
        val hasArabic = containsArabic(text)
        val isRtl = projectRtl || hasArabic

        // Arabic Safety: NEVER split Arabic text into disconnected characters!
        val effectiveMode = if (cfg.unitMode == RangeUnitMode.CHARACTERS && hasArabic) {
            RangeUnitMode.WORDS
        } else {
            cfg.unitMode
        }

        val units: List<String> = when (effectiveMode) {
            RangeUnitMode.LINES -> text.split('\n').filter { it.isNotEmpty() }
            RangeUnitMode.WORDS -> text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            RangeUnitMode.CHARACTERS -> text.map { it.toString() }
        }
        if (units.isEmpty()) return null

        val rStart = evalParam(block, ProMotionParam.RANGE_START, timeSec)
        val rEnd = evalParam(block, ProMotionParam.RANGE_END, timeSec)
        val rOffset = evalParam(block, ProMotionParam.RANGE_OFFSET, timeSec)
        val smoothness = evalParam(block, ProMotionParam.RANGE_SMOOTHNESS, timeSec).coerceIn(0f, 100f)
        val offX = evalParam(block, ProMotionParam.RANGE_OFFSET_X, timeSec)
        val offY = evalParam(block, ProMotionParam.RANGE_OFFSET_Y, timeSec)
        val unitScale = evalParam(block, ProMotionParam.RANGE_SCALE, timeSec).coerceIn(5f, 300f) / 100f
        val unitRot = evalParam(block, ProMotionParam.RANGE_ROTATION, timeSec)
        val unitOpacity = evalParam(block, ProMotionParam.RANGE_OPACITY, timeSec).coerceIn(0f, 100f) / 100f
        val unitBlur = evalParam(block, ProMotionParam.RANGE_BLUR, timeSec).coerceIn(0f, 28f)

        val unitRasters = units.map { u ->
            if (u == " ") null else bitmapCache.getOrRender(
                block = block,
                projectRtl = isRtl,
                currentTrackingEm = trackingEm,
                evaluatedGradAngleDeg = gradAngle,
                evaluatedGradOffset = gradOffset,
                overrideText = u
            )
        }

        val spaceAdv = block.fontSize * if (effectiveMode == RangeUnitMode.CHARACTERS) 0.30f else 0.28f
        val lineGap = block.fontSize * 0.22f

        // Compute resting centers for every unit
        val restX = FloatArray(units.size)
        val restY = FloatArray(units.size)
        var totalContentW = 0f
        var totalContentH = 0f

        if (effectiveMode == RangeUnitMode.LINES) {
            totalContentW = unitRasters.maxOfOrNull { it?.textWidth ?: 0f } ?: block.fontSize
            totalContentH = unitRasters.sumOf { (it?.textHeight ?: block.fontSize).toDouble() }.toFloat() +
                lineGap * (units.size - 1).coerceAtLeast(0)
            var cy = -totalContentH * 0.5f
            for (i in units.indices) {
                val h = unitRasters[i]?.textHeight ?: block.fontSize
                restX[i] = 0f
                restY[i] = cy + h * 0.5f
                cy += h + lineGap
            }
        } else {
            val widths = FloatArray(units.size) { i ->
                val r = unitRasters[i]
                if (r == null) spaceAdv else r.textWidth
            }
            val gap = if (effectiveMode == RangeUnitMode.WORDS) spaceAdv else block.fontSize * 0.03f
            totalContentW = widths.sum() + gap * (units.size - 1).coerceAtLeast(0)
            totalContentH = unitRasters.maxOfOrNull { it?.textHeight ?: block.fontSize } ?: block.fontSize

            if (isRtl) {
                var cursorRight = totalContentW * 0.5f
                for (i in units.indices) {
                    restX[i] = cursorRight - widths[i] * 0.5f
                    restY[i] = 0f
                    cursorRight -= (widths[i] + gap)
                }
            } else {
                var cursorLeft = -totalContentW * 0.5f
                for (i in units.indices) {
                    restX[i] = cursorLeft + widths[i] * 0.5f
                    restY[i] = 0f
                    cursorLeft += (widths[i] + gap)
                }
            }
        }

        val marginX = max(120f, abs(offX) + block.fontSize * 1.1f)
        val marginY = max(120f, abs(offY) + block.fontSize * 1.1f)
        val outW = (totalContentW + marginX * 2f).roundToInt().coerceIn(64, 2800)
        val outH = (totalContentH + marginY * 2f).roundToInt().coerceIn(64, 1800)
        val outBmp = bitmapPool.acquire(outW, outH)
        val c = Canvas(outBmp)
        c.translate(outW * 0.5f, outH * 0.5f)

        val lo = min(rStart, rEnd) + rOffset
        val hi = max(rStart, rEnd) + rOffset
        val softSpan = (smoothness * 0.42f).coerceAtLeast(1.5f)
        val n = units.size.coerceAtLeast(1)

        for (i in units.indices) {
            val r = unitRasters[i] ?: continue
            // Normalized unit position 0..100%
            val unitPosPct = if (n == 1) 50f else (i.toFloat() / (n - 1).toFloat()) * 100f
            // Smooth AE range selector weight: 1 inside [lo, hi], smoothly tapering across softSpan
            val wIn = ((unitPosPct - (lo - softSpan)) / softSpan).coerceIn(0f, 1f)
            val wOut = (((hi + softSpan) - unitPosPct) / softSpan).coerceIn(0f, 1f)
            val rawW = min(wIn, wOut)
            val weight = rawW * rawW * (3f - 2f * rawW) // smoothstep

            val alpha = EasingFunctions.lerp(1f, unitOpacity, weight).coerceIn(0f, 1f)
            if (alpha <= 0.01f) continue

            val ux = restX[i] + offX * weight
            val uy = restY[i] + offY * weight
            val sc = EasingFunctions.lerp(1f, unitScale, weight).coerceIn(0.05f, 4f)
            val rot = unitRot * weight
            val blur = unitBlur * weight

            c.save()
            c.translate(ux, uy)
            if (abs(rot) > 0.05f) c.rotate(rot)
            if (abs(sc - 1f) > 0.005f) c.scale(sc, sc)

            val drawPaint = if (blur > 0.8f) {
                blurPassPaint.apply {
                    this.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
                    maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
                }
            } else {
                bmpPaint.apply {
                    this.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)
                }
            }
            c.drawBitmap(r.bitmap, -r.bitmap.width * 0.5f, -r.bitmap.height * 0.5f, drawPaint)
            if (blur > 0.8f) blurPassPaint.maskFilter = null
            c.restore()
        }

        return WordRaster(
            bitmap = outBmp,
            textWidth = totalContentW,
            textHeight = totalContentH,
            padX = marginX,
            padY = marginY,
            shards = emptyList()
        )
    }

    private fun renderTextOnArc(
        block: KineticBlock,
        text: String,
        radius: Float,
        pathOffsetDeg: Float,
        bitmapCache: WordBitmapCache,
        projectRtl: Boolean,
        trackingEm: Float,
        gradAngle: Float,
        gradOffset: Float
    ): WordRaster? {
        val hasArabic = containsArabic(text)
        val isRtl = projectRtl || hasArabic

        // Arabic Safety: Curve by whole connected words for Arabic; individual chars for English!
        val units: List<String> = if (hasArabic) {
            text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        } else {
            text.map { it.toString() }
        }
        if (units.isEmpty()) return null

        val unitRasters = units.map { u ->
            if (u == " ") null else bitmapCache.getOrRender(
                block = block,
                projectRtl = isRtl,
                currentTrackingEm = trackingEm,
                evaluatedGradAngleDeg = gradAngle,
                evaluatedGradOffset = gradOffset,
                overrideText = u
            )
        }

        val spaceAdv = block.fontSize * if (hasArabic) 0.30f else 0.28f
        val gap = if (hasArabic) spaceAdv else block.fontSize * 0.02f
        val advances = FloatArray(units.size) { i ->
            unitRasters[i]?.textWidth ?: spaceAdv
        }
        val totalArcLen = advances.sum() + gap * (units.size - 1).coerceAtLeast(0)
        val maxUnitH = unitRasters.maxOfOrNull { it?.textHeight ?: block.fontSize } ?: block.fontSize

        val absR = abs(radius).coerceIn(70f, 1200f)
        val archUp = radius >= 0f // positive radius arches upward (rainbow), negative curves downward (smile)
        val totalAngleRad = totalArcLen / absR
        val offsetRad = pathOffsetDeg * (PI.toFloat() / 180f)

        // Compute tight bounding box of the curved points
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        val unitAngles = FloatArray(units.size)
        var sCursor = -totalArcLen * 0.5f
        for (i in units.indices) {
            val midS = sCursor + advances[i] * 0.5f
            val dirS = if (isRtl) -midS else midS
            val theta = (dirS / absR) + offsetRad
            unitAngles[i] = theta

            val px = sin(theta) * absR
            val py = if (archUp) {
                (1f - cos(theta)) * absR
            } else {
                -(1f - cos(theta)) * absR
            }
            val halfPad = max(advances[i], maxUnitH) * 0.65f + 24f
            minX = min(minX, px - halfPad)
            maxX = max(maxX, px + halfPad)
            minY = min(minY, py - halfPad)
            maxY = max(maxY, py + halfPad)

            sCursor += advances[i] + gap
        }

        val outW = (maxX - minX).roundToInt().coerceIn(96, 2600)
        val outH = (maxY - minY).roundToInt().coerceIn(96, 1800)
        val centerX = (minX + maxX) * 0.5f
        val centerY = (minY + maxY) * 0.5f

        val outBmp = bitmapPool.acquire(outW, outH)
        val c = Canvas(outBmp)
        c.translate(outW * 0.5f - centerX, outH * 0.5f - centerY)

        bmpPaint.alpha = 255
        for (i in units.indices) {
            val r = unitRasters[i] ?: continue
            val theta = unitAngles[i]
            val px = sin(theta) * absR
            val py = if (archUp) {
                (1f - cos(theta)) * absR
            } else {
                -(1f - cos(theta)) * absR
            }
            val rotDeg = (if (archUp) theta else -theta) * (180f / PI.toFloat())
            c.save()
            c.translate(px, py)
            c.rotate(rotDeg)
            c.drawBitmap(r.bitmap, -r.bitmap.width * 0.5f, -r.bitmap.height * 0.5f, bmpPaint)
            c.restore()
        }

        return WordRaster(
            bitmap = outBmp,
            textWidth = (maxX - minX - 48f).coerceAtLeast(totalArcLen * 0.6f),
            textHeight = (maxY - minY - 48f).coerceAtLeast(maxUnitH),
            padX = 24f,
            padY = 24f,
            shards = emptyList()
        )
    }
}
