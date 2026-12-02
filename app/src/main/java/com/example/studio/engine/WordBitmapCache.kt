package com.example.studio.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticFont
import com.example.studio.model.TextFillMode
import com.example.studio.model.TextStyleConfig
import com.example.studio.model.containsArabic
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

data class ShatterShard(
    val path: Path,
    val centerX: Float,
    val centerY: Float,
    val velocityX: Float,
    val velocityY: Float,
    val angularVelocityDeg: Float,
    val scaleDecay: Float
)

data class WordRaster(
    val bitmap: Bitmap,
    val textWidth: Float,
    val textHeight: Float,
    val padX: Float,
    val padY: Float,
    val shards: List<ShatterShard>
)

private data class RasterKey(
    val text: String,
    val font: KineticFont,
    val customFontFamily: String?,
    val fontSize: Int,
    val fontWeight: Int,
    val colorHex: Int,
    val isRtl: Boolean,
    val trackingStep: Int,
    // Rich appearance fields
    val fillMode: TextFillMode,
    val fillOpacityStep: Int,
    val gradStart: Int,
    val gradMid: Int?,
    val gradEnd: Int,
    val gradAngleStep: Int,
    val gradOffsetStep: Int,
    val strokeEnabled: Boolean,
    val strokeWidthStep: Int,
    val strokeColor: Int,
    val shadowEnabled: Boolean,
    val shadowX: Int,
    val shadowY: Int,
    val shadowBlur: Int,
    val shadowColor: Int,
    val hardShadowEnabled: Boolean,
    val hardShadowX: Int,
    val hardShadowY: Int,
    val hardShadowColor: Int,
    val glowEnabled: Boolean,
    val glowRadius: Int,
    val glowIntensityStep: Int,
    val glowColor: Int
)

/**
 * Arabic-safe offscreen text rasterizer and shard mesh cache.
 * Uses Android's StaticLayout + HarfBuzz text shaper so Arabic cursive ligatures
 * remain 100% intact across Solid, Gradient, Metallic, Paper Texture, Stroke, Hollow Outline,
 * Hard Retro Shadow, Drop Shadow, Multi-Pass Neon Glow, Slice Split, and Shatter effects.
 */
class WordBitmapCache(
    private val context: Context,
    private val customFontManager: CustomFontManager? = null
) {

    private val typefaces = mutableMapOf<KineticFont, Typeface>()
    private val cache = LinkedHashMap<RasterKey, WordRaster>(96, 0.75f, true)
    private val maxEntries = 140

    // Deterministic procedural texture bitmaps (zero frame flicker)
    private var metallicTileCache: Pair<Triple<Int, Int?, Int>, Bitmap>? = null
    private var paperTileCache: Pair<Int, Bitmap>? = null

    fun getTypeface(font: KineticFont, customFontFamily: String? = null): Typeface {
        if (!customFontFamily.isNullOrBlank()) {
            customFontManager?.getTypeface(customFontFamily)?.let { return it }
        }
        return typefaces.getOrPut(font) {
            ResourcesCompat.getFont(context, font.fontRes) ?: Typeface.DEFAULT_BOLD
        }
    }

    fun clearCache() {
        synchronized(cache) {
            cache.clear()
        }
    }

    fun getOrRender(
        block: KineticBlock,
        projectRtl: Boolean,
        currentTrackingEm: Float = block.trackingEnd,
        evaluatedGradAngleDeg: Float? = null,
        evaluatedGradOffset: Float? = null,
        overrideText: String? = null
    ): WordRaster {
        val renderText = overrideText ?: block.text
        val hasArabic = containsArabic(renderText)
        val textIsRtl = projectRtl || hasArabic
        val hasCustomFont = !block.customFontFamily.isNullOrBlank() &&
            customFontManager?.getTypeface(block.customFontFamily) != null
        val effectiveFont = if (!hasCustomFont && hasArabic && !block.font.supportsArabic) {
            KineticFont.CAIRO
        } else {
            block.font
        }
        // Strictly lock tracking to 0 for Arabic so cursive letters never disconnect
        val safeTrackingEm = if (hasArabic) 0f else currentTrackingEm.coerceIn(-0.08f, 0.65f)
        val trackingStep = (safeTrackingEm * 50f).roundToInt()

        val st: TextStyleConfig = block.style
        val effGlowEnabled = st.glowEnabled || block.hasGlow
        val effGlowColor = st.glowColorHex ?: if (st.fillOpacity < 0.1f && st.strokeEnabled) {
            st.strokeColorHex
        } else {
            block.colorHex
        }
        val effAngle = evaluatedGradAngleDeg ?: st.gradientAngleDeg
        val effOffset = evaluatedGradOffset ?: st.gradientOffset

        val key = RasterKey(
            text = renderText.ifBlank { " " },
            font = effectiveFont,
            customFontFamily = if (hasCustomFont) block.customFontFamily else null,
            fontSize = block.fontSize.toInt(),
            fontWeight = block.fontWeight,
            colorHex = block.colorHex,
            isRtl = textIsRtl,
            trackingStep = trackingStep,
            fillMode = st.fillMode,
            fillOpacityStep = (st.fillOpacity.coerceIn(0f, 1f) * 50f).roundToInt(),
            gradStart = st.gradientStartHex,
            gradMid = st.gradientMidHex,
            gradEnd = st.gradientEndHex,
            gradAngleStep = (effAngle / 2f).roundToInt() * 2,
            gradOffsetStep = (effOffset.coerceIn(-1f, 1f) * 25f).roundToInt(),
            strokeEnabled = st.strokeEnabled && st.strokeWidth > 0.2f,
            strokeWidthStep = (st.strokeWidth.coerceIn(0f, 26f) * 2f).roundToInt(),
            strokeColor = st.strokeColorHex,
            shadowEnabled = st.shadowEnabled,
            shadowX = st.shadowOffsetX.roundToInt(),
            shadowY = st.shadowOffsetY.roundToInt(),
            shadowBlur = st.shadowBlur.roundToInt().coerceIn(0, 48),
            shadowColor = st.shadowColorHex,
            hardShadowEnabled = st.hardShadowEnabled,
            hardShadowX = st.hardShadowOffsetX.roundToInt(),
            hardShadowY = st.hardShadowOffsetY.roundToInt(),
            hardShadowColor = st.hardShadowColorHex,
            glowEnabled = effGlowEnabled,
            glowRadius = st.glowRadius.roundToInt().coerceIn(2, 54),
            glowIntensityStep = (st.glowIntensity.coerceIn(0f, 1f) * 20f).roundToInt(),
            glowColor = effGlowColor
        )

        synchronized(cache) {
            cache[key]?.let { existing ->
                if (!existing.bitmap.isRecycled) return existing
            }
        }

        val raster = renderOffscreen(key, trackingStep / 50f)
        synchronized(cache) {
            cache[key] = raster
            if (cache.size > maxEntries) {
                val eldestKey = cache.entries.firstOrNull()?.key
                if (eldestKey != null && eldestKey != key) {
                    cache.remove(eldestKey)
                }
            }
        }
        return raster
    }

    private fun renderOffscreen(key: RasterKey, trackingEm: Float): WordRaster {
        val typeface = getTypeface(key.font, key.customFontFamily)
        val basePaint = createBaseTextPaint(typeface, key, trackingEm)

        val measuredWidth = ceil(Layout.getDesiredWidth(key.text, basePaint)).toInt().coerceAtLeast(16)
        val direction = if (key.isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.FIRSTSTRONG_LTR
        val layoutWidth = measuredWidth + 16

        val measureLayout = buildStaticLayout(key.text, basePaint, layoutWidth, direction)
        val textWidth = max(measureLayout.width.toFloat(), measuredWidth.toFloat())
        val textHeight = measureLayout.height.toFloat().coerceAtLeast(key.fontSize.toFloat())

        // Compute generous padding so glow, drop shadow, hard shadow, and thick strokes never clip
        val strokePad = if (key.strokeEnabled) (key.strokeWidthStep * 0.5f) * 1.4f else 0f
        val glowPad = if (key.glowEnabled) key.glowRadius * 1.65f else 0f
        val dropPadX = if (key.shadowEnabled) abs(key.shadowX) + key.shadowBlur * 1.3f else 0f
        val dropPadY = if (key.shadowEnabled) abs(key.shadowY) + key.shadowBlur * 1.3f else 0f
        val hardPadX = if (key.hardShadowEnabled) abs(key.hardShadowX).toFloat() + 6f else 0f
        val hardPadY = if (key.hardShadowEnabled) abs(key.hardShadowY).toFloat() + 6f else 0f

        val extraX = max(max(strokePad, glowPad), max(dropPadX, hardPadX))
        val extraY = max(max(strokePad, glowPad), max(dropPadY, hardPadY))
        val padX = max((key.fontSize * 0.34f).coerceAtLeast(24f), extraX + 12f)
        val padY = max((key.fontSize * 0.36f).coerceAtLeast(24f), extraY + 12f)

        val bmpW = (textWidth + padX * 2f).toInt().coerceIn(32, 2800)
        val bmpH = (textHeight + padY * 2f).toInt().coerceIn(32, 1300)

        val bitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Pass 1: Hard Retro Offset Shadow (crisp, zero blur)
        if (key.hardShadowEnabled) {
            val hardPaint = createBaseTextPaint(typeface, key, trackingEm).apply {
                style = if (key.strokeEnabled && key.fillOpacityStep == 0) Paint.Style.STROKE else Paint.Style.FILL_AND_STROKE
                if (key.strokeEnabled) {
                    strokeWidth = key.strokeWidthStep * 0.5f
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                }
                color = key.hardShadowColor
            }
            val hardLayout = buildStaticLayout(key.text, hardPaint, layoutWidth, direction)
            canvas.save()
            canvas.translate(padX + key.hardShadowX, padY + key.hardShadowY)
            hardLayout.draw(canvas)
            canvas.restore()
        }

        // Pass 2: Multi-Pass Soft Neon / Cinematic Glow
        if (key.glowEnabled) {
            val intensity = key.glowIntensityStep / 20f
            val r = Color.red(key.glowColor)
            val g = Color.green(key.glowColor)
            val b = Color.blue(key.glowColor)
            val radii = floatArrayOf(key.glowRadius * 1.55f, key.glowRadius.toFloat(), key.glowRadius * 0.5f)
            val alphas = intArrayOf(
                (intensity * 95f).roundToInt().coerceIn(10, 220),
                (intensity * 155f).roundToInt().coerceIn(15, 240),
                (intensity * 195f).roundToInt().coerceIn(20, 255)
            )
            val isHollow = key.fillOpacityStep <= 4 && key.strokeEnabled
            for (pass in radii.indices) {
                val glowPaint = createBaseTextPaint(typeface, key, trackingEm).apply {
                    style = if (isHollow) Paint.Style.STROKE else Paint.Style.FILL
                    if (isHollow) {
                        strokeWidth = (key.strokeWidthStep * 0.5f).coerceAtLeast(2f)
                        strokeJoin = Paint.Join.ROUND
                        strokeCap = Paint.Cap.ROUND
                    }
                    color = Color.argb(12, r, g, b)
                    setShadowLayer(radii[pass].coerceAtLeast(1f), 0f, 0f, Color.argb(alphas[pass], r, g, b))
                }
                val glowLayout = buildStaticLayout(key.text, glowPaint, layoutWidth, direction)
                canvas.save()
                canvas.translate(padX, padY)
                glowLayout.draw(canvas)
                canvas.restore()
            }
        }

        // Pass 3: Soft Drop Shadow
        if (key.shadowEnabled) {
            val shadowPaint = createBaseTextPaint(typeface, key, trackingEm).apply {
                val isHollow = key.fillOpacityStep <= 4 && key.strokeEnabled
                style = if (isHollow) Paint.Style.STROKE else Paint.Style.FILL
                if (isHollow) {
                    strokeWidth = (key.strokeWidthStep * 0.5f).coerceAtLeast(2f)
                    strokeJoin = Paint.Join.ROUND
                    strokeCap = Paint.Cap.ROUND
                }
                color = Color.argb(8, 0, 0, 0)
                setShadowLayer(
                    key.shadowBlur.toFloat().coerceAtLeast(0.5f),
                    key.shadowX.toFloat(),
                    key.shadowY.toFloat(),
                    key.shadowColor
                )
            }
            val shadowLayout = buildStaticLayout(key.text, shadowPaint, layoutWidth, direction)
            canvas.save()
            canvas.translate(padX, padY)
            shadowLayout.draw(canvas)
            canvas.restore()
        }

        val fillOpacity = key.fillOpacityStep / 50f

        // Pass 4: Outer Stroke (drawn behind fill when filled so interior letterform stays razor crisp)
        if (key.strokeEnabled && fillOpacity > 0.04f) {
            val strokePaint = createBaseTextPaint(typeface, key, trackingEm).apply {
                style = Paint.Style.STROKE
                strokeWidth = (key.strokeWidthStep * 0.5f) * 2f
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = key.strokeColor
            }
            val strokeLayout = buildStaticLayout(key.text, strokePaint, layoutWidth, direction)
            canvas.save()
            canvas.translate(padX, padY)
            strokeLayout.draw(canvas)
            canvas.restore()
        }

        // Pass 5: Rich Fill Pass (Solid, Linear Gradient, Radial Gradient, Metallic Texture, Paper Texture)
        if (fillOpacity > 0.01f) {
            val fillPaint = createBaseTextPaint(typeface, key, trackingEm).apply {
                if (key.fontWeight >= 850 && !key.strokeEnabled) {
                    style = Paint.Style.FILL_AND_STROKE
                    strokeWidth = (key.fontSize * 0.022f).coerceAtLeast(1.1f)
                    strokeJoin = Paint.Join.ROUND
                } else {
                    style = Paint.Style.FILL
                }
                applyFillShaderOrColor(this, key, textWidth, textHeight, fillOpacity)
            }
            val fillLayout = buildStaticLayout(key.text, fillPaint, layoutWidth, direction)
            canvas.save()
            canvas.translate(padX, padY)
            fillLayout.draw(canvas)
            canvas.restore()
        }

        // Pass 6: Pure Hollow Outline (when fillOpacity is 0% or nearly hollow, render exact stroke cleanly on top)
        if (key.strokeEnabled && fillOpacity <= 0.04f) {
            val hollowPaint = createBaseTextPaint(typeface, key, trackingEm).apply {
                style = Paint.Style.STROKE
                strokeWidth = (key.strokeWidthStep * 0.5f).coerceAtLeast(1f)
                strokeJoin = Paint.Join.ROUND
                strokeCap = Paint.Cap.ROUND
                color = key.strokeColor
            }
            val hollowLayout = buildStaticLayout(key.text, hollowPaint, layoutWidth, direction)
            canvas.save()
            canvas.translate(padX, padY)
            hollowLayout.draw(canvas)
            canvas.restore()
        }

        val shards = buildShatterShards(
            bmpWidth = bmpW.toFloat(),
            bmpHeight = bmpH.toFloat(),
            seed = key.text.hashCode() * 31 + key.fontSize
        )

        return WordRaster(
            bitmap = bitmap,
            textWidth = textWidth,
            textHeight = textHeight,
            padX = padX,
            padY = padY,
            shards = shards
        )
    }

    private fun createBaseTextPaint(typeface: Typeface, key: RasterKey, trackingEm: Float): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            this.typeface = typeface
            textSize = key.fontSize.toFloat()
            if (!key.isRtl && trackingEm != 0f) {
                letterSpacing = trackingEm
            }
            isFakeBoldText = key.fontWeight >= 700
        }
    }

    private fun buildStaticLayout(
        text: String,
        paint: TextPaint,
        width: Int,
        direction: android.text.TextDirectionHeuristic
    ): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(direction)
            .setIncludePad(true)
            .setMaxLines(1)
            .build()
    }

    private fun applyFillShaderOrColor(
        paint: TextPaint,
        key: RasterKey,
        textWidth: Float,
        textHeight: Float,
        fillOpacity: Float
    ) {
        val alphaByte = (fillOpacity.coerceIn(0f, 1f) * 255f).roundToInt()
        val gradOffset = key.gradOffsetStep / 25f
        val angleRad = key.gradAngleStep * (PI.toFloat() / 180f)

        val stopColors = if (key.gradMid != null) {
            intArrayOf(key.gradStart, key.gradMid, key.gradEnd)
        } else {
            intArrayOf(key.gradStart, key.gradEnd)
        }
        val stopPos = if (key.gradMid != null) floatArrayOf(0f, 0.5f, 1f) else floatArrayOf(0f, 1f)

        when (key.fillMode) {
            TextFillMode.SOLID -> {
                paint.shader = null
                paint.color = Color.argb(
                    alphaByte,
                    Color.red(key.colorHex),
                    Color.green(key.colorHex),
                    Color.blue(key.colorHex)
                )
            }

            TextFillMode.LINEAR_GRADIENT -> {
                val cx = textWidth * 0.5f
                val cy = textHeight * 0.5f
                val span = hypot(textWidth, textHeight) * 0.55f
                val dx = cos(angleRad) * span
                val dy = sin(angleRad) * span
                val shiftX = cos(angleRad) * (gradOffset * span)
                val shiftY = sin(angleRad) * (gradOffset * span)
                paint.shader = LinearGradient(
                    cx - dx + shiftX, cy - dy + shiftY,
                    cx + dx + shiftX, cy + dy + shiftY,
                    stopColors,
                    stopPos,
                    Shader.TileMode.MIRROR
                )
                paint.alpha = alphaByte
            }

            TextFillMode.RADIAL_GRADIENT -> {
                val cx = textWidth * (0.5f + gradOffset * 0.35f)
                val cy = textHeight * 0.48f
                val r = max(textWidth, textHeight) * 0.68f
                paint.shader = RadialGradient(
                    cx, cy, r.coerceAtLeast(1f),
                    stopColors,
                    stopPos,
                    Shader.TileMode.CLAMP
                )
                paint.alpha = alphaByte
            }

            TextFillMode.METALLIC_TEXTURE -> {
                val tile = getOrCreateMetallicTile(key.gradStart, key.gradMid, key.gradEnd)
                val shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                val mat = Matrix().apply {
                    postRotate(key.gradAngleStep.toFloat(), 64f, 64f)
                    postTranslate(gradOffset * 128f, gradOffset * 48f)
                }
                shader.setLocalMatrix(mat)
                paint.shader = shader
                paint.alpha = alphaByte
            }

            TextFillMode.PAPER_TEXTURE -> {
                val tile = getOrCreatePaperTile(key.colorHex)
                val shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
                val mat = Matrix().apply {
                    postTranslate(gradOffset * 96f, 0f)
                }
                shader.setLocalMatrix(mat)
                paint.shader = shader
                paint.alpha = alphaByte
            }
        }
    }

    @Synchronized
    private fun getOrCreateMetallicTile(cStart: Int, cMid: Int?, cEnd: Int): Bitmap {
        val triple = Triple(cStart, cMid, cEnd)
        metallicTileCache?.let { (cachedKey, bmp) ->
            if (cachedKey == triple && !bmp.isRecycled) return bmp
        }
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val mid = cMid ?: blendColors(cStart, cEnd, 0.5f)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, size.toFloat(),
                intArrayOf(cStart, mid, cStart, cEnd, mid, cStart),
                floatArrayOf(0f, 0.22f, 0.42f, 0.65f, 0.84f, 1f),
                Shader.TileMode.REPEAT
            )
        }
        c.drawRect(0f, 0f, size.toFloat(), size.toFloat(), sheenPaint)

        // Fine brushed micro-streaks (100% deterministic)
        val rng = Random(7741)
        val streakPaint = Paint().apply { strokeWidth = 1f }
        for (y in 0 until size) {
            val delta = rng.nextInt(-18, 19)
            streakPaint.color = if (delta >= 0) Color.argb(delta * 2, 255, 255, 255) else Color.argb(-delta * 2, 0, 0, 0)
            c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), streakPaint)
        }
        metallicTileCache = triple to bmp
        return bmp
    }

    @Synchronized
    private fun getOrCreatePaperTile(baseColor: Int): Bitmap {
        paperTileCache?.let { (cachedColor, bmp) ->
            if (cachedColor == baseColor && !bmp.isRecycled) return bmp
        }
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        val r0 = Color.red(baseColor)
        val g0 = Color.green(baseColor)
        val b0 = Color.blue(baseColor)
        val rng = Random(3319)
        for (i in pixels.indices) {
            val speck = rng.nextInt(-22, 20)
            val fiber = if (rng.nextInt(14) == 0) -24 else 0
            val d = speck + fiber
            val r = (r0 + d).coerceIn(0, 255)
            val g = (g0 + d - 2).coerceIn(0, 255)
            val b = (b0 + d - 5).coerceIn(0, 255)
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        paperTileCache = baseColor to bmp
        return bmp
    }

    private fun blendColors(c1: Int, c2: Int, t: Float): Int {
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).roundToInt().coerceIn(0, 255)
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun buildShatterShards(
        bmpWidth: Float,
        bmpHeight: Float,
        seed: Int
    ): List<ShatterShard> {
        val rng = Random(seed)
        val cols = 4
        val rows = 2
        val grid = Array(rows + 1) { r ->
            Array(cols + 1) { c ->
                val baseX = (c.toFloat() / cols) * bmpWidth
                val baseY = (r.toFloat() / rows) * bmpHeight
                val jitterX = if (c == 0 || c == cols) 0f else (rng.nextFloat() - 0.5f) * (bmpWidth / cols) * 0.45f
                val jitterY = if (r == 0 || r == rows) 0f else (rng.nextFloat() - 0.5f) * (bmpHeight / rows) * 0.45f
                (baseX + jitterX) to (baseY + jitterY)
            }
        }

        val originX = bmpWidth * (0.42f + rng.nextFloat() * 0.16f)
        val originY = bmpHeight * (0.45f + rng.nextFloat() * 0.15f)
        val shards = mutableListOf<ShatterShard>()

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val p00 = grid[r][c]
                val p10 = grid[r][c + 1]
                val p01 = grid[r + 1][c]
                val p11 = grid[r + 1][c + 1]

                val flipDiag = (r + c) % 2 == 0
                val tris = if (flipDiag) {
                    listOf(
                        listOf(p00, p10, p11),
                        listOf(p00, p11, p01)
                    )
                } else {
                    listOf(
                        listOf(p00, p10, p01),
                        listOf(p10, p11, p01)
                    )
                }

                for (tri in tris) {
                    val path = Path().apply {
                        moveTo(tri[0].first, tri[0].second)
                        lineTo(tri[1].first, tri[1].second)
                        lineTo(tri[2].first, tri[2].second)
                        close()
                    }
                    val cx = (tri[0].first + tri[1].first + tri[2].first) / 3f
                    val cy = (tri[0].second + tri[1].second + tri[2].second) / 3f
                    val dx = cx - originX
                    val dy = cy - originY
                    val angle = atan2(dy.toDouble(), dx.toDouble()).toFloat() + (rng.nextFloat() - 0.5f) * 0.4f
                    val distFactor = (hypot(dx, dy) / max(bmpWidth, 1f)).coerceIn(0.15f, 1.0f)
                    val speed = (280f + rng.nextFloat() * 440f) * (0.75f + distFactor * 0.65f)
                    val vx = cos(angle) * speed
                    val vy = sin(angle) * speed - (110f + rng.nextFloat() * 140f)
                    val spin = (if (rng.nextBoolean()) 1f else -1f) * (140f + rng.nextFloat() * 340f)

                    shards.add(
                        ShatterShard(
                            path = path,
                            centerX = cx,
                            centerY = cy,
                            velocityX = vx,
                            velocityY = vy,
                            angularVelocityDeg = spin,
                            scaleDecay = 0.72f + rng.nextFloat() * 0.25f
                        )
                    )
                }
            }
        }
        return shards
    }
}
