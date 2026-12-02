package com.example.studio.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import com.example.studio.model.DestructionFxConfig
import com.example.studio.model.DestructionParam
import com.example.studio.model.DustDisintegrationConfig
import com.example.studio.model.KineticBlock
import com.example.studio.model.LiquidDistortionConfig
import com.example.studio.model.LiquidDistortionMode
import com.example.studio.model.MultiSliceConfig
import com.example.studio.model.ProGlitchConfig
import com.example.studio.model.VoronoiShatterConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private data class Vec2(val x: Float, val y: Float)

private data class VoronoiMeshKey(
    val bmpW: Int,
    val bmpH: Int,
    val padX: Int,
    val padY: Int,
    val shardCount: Int,
    val seed: Int
)

private data class VoronoiShard(
    val id: Int,
    val siteX: Float,
    val siteY: Float,
    val cx: Float,
    val cy: Float,
    val path: Path,
    val angleJitterRad: Float,
    val speedMult: Float,
    val spinDir: Float,
    val spinMult: Float,
    val zDepth: Float
)

private data class CrackSegment(
    val points: List<Vec2>,
    val midX: Float,
    val midY: Float,
    val widthMult: Float
)

private data class VoronoiMesh(
    val shards: List<VoronoiShard>,
    val crackSegments: List<CrackSegment>
)

private data class DustCacheKey(
    val bmpIdentity: Int,
    val bmpW: Int,
    val bmpH: Int,
    val seed: Int
)

private data class DustParticle(
    val x: Float,
    val y: Float,
    val color: Int,
    val sizeMult: Float,
    val speedMult: Float,
    val phase: Float,
    val liftBias: Float,
    val driftPerp: Float
)

/**
 * 100% Deterministic, Arabic-safe Offscreen Canvas Destruction, Cracks & Breaking FX Engine.
 * Every polygon, fracture line, particle, glitch tear, and liquid wave is computed strictly from
 * floating-point timeline time `t` and a user-editable `Seed` (zero Math.random() calls).
 */
class DestructionFxEngine(
    private val bitmapPool: OffscreenBitmapPool = OffscreenBitmapPool()
) {

    private val voronoiCache = object : LinkedHashMap<VoronoiMeshKey, VoronoiMesh>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<VoronoiMeshKey, VoronoiMesh>?): Boolean =
            size > 24
    }

    private val dustCache = object : LinkedHashMap<DustCacheKey, List<DustParticle>>(24, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<DustCacheKey, List<DustParticle>>?): Boolean =
            size > 24
    }

    private val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val crackGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    private val crackCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
    }
    private val dustParticlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val wipeMaskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val redChannelPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, 0f,
                    0f, 0.12f, 0f, 0f, 0f,
                    0f, 0f, 0.12f, 0f, 0f,
                    0f, 0f, 0f, 0.82f, 0f
                )
            )
        )
    }
    private val cyanChannelPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        colorFilter = ColorMatrixColorFilter(
            ColorMatrix(
                floatArrayOf(
                    0.12f, 0f, 0f, 0f, 0f,
                    0f, 1f, 0f, 0f, 0f,
                    0f, 0f, 1f, 0f, 0f,
                    0f, 0f, 0f, 0.82f, 0f
                )
            )
        )
    }

    // --- Deterministic Murmur-Style Integer Hash PRNG ---

    private fun hash32(seed: Int, a: Int, b: Int = 0): Int {
        var h = seed * 374761393 + a * 668265263 + b * 2147483647
        h = (h xor (h ushr 13)) * 1274126177
        return h xor (h ushr 16)
    }

    private fun rand01(seed: Int, a: Int, b: Int = 0): Float {
        return (hash32(seed, a, b) and 0x7FFFFFFF).toFloat() / 2147483648f
    }

    private fun randSigned(seed: Int, a: Int, b: Int = 0): Float {
        return rand01(seed, a, b) * 2f - 1f
    }

    fun evalParam(block: KineticBlock, param: DestructionParam, timeSec: Float): Float {
        val fx = block.destructionFx
        return LayoutAndCameraSolver.evaluateScalarTrack(
            keyframes = fx.keyframesFor(param),
            easing = block.easing,
            timeSec = timeSec,
            defaultValue = fx.baseValueFor(param),
            customBezier = block.customBezier
        )
    }

    /**
     * Renders an Arabic-safe offscreen word bitmap through any enabled modules of the
     * Destruction, Cracks & Breaking FX Suite.
     */
    fun drawWithDestructionFx(
        canvas: Canvas,
        block: KineticBlock,
        raster: WordRaster,
        timeSec: Float,
        baseAlpha: Float
    ) {
        if (baseAlpha <= 0.005f) return
        val fx: DestructionFxConfig = block.destructionFx
        val tempBitmaps = mutableListOf<Bitmap>()

        try {
            var currentBmp = raster.bitmap
            var extraPadTop = 0f
            var extraPadBottom = 0f

            // Stage A: Liquid / Wave / Melt Distortion (pre-pass into offscreen bitmap when active)
            if (fx.liquid.enabled) {
                val amp = evalParam(block, DestructionParam.LIQUID_AMPLITUDE, timeSec).coerceIn(0f, 100f)
                val freq = evalParam(block, DestructionParam.LIQUID_FREQUENCY, timeSec).coerceIn(0.2f, 12f)
                val phase = evalParam(block, DestructionParam.LIQUID_PHASE, timeSec)
                val drip = evalParam(block, DestructionParam.LIQUID_DRIP_PROGRESS, timeSec).coerceIn(0f, 100f)
                val isLiquidActive = if (fx.liquid.mode == LiquidDistortionMode.WAVE_RIPPLE) {
                    amp > 0.25f
                } else {
                    drip > 0.25f && amp > 0.25f
                }
                if (isLiquidActive) {
                    val hasDownstream = fx.glitch.enabled || fx.shatter.enabled || fx.multiSlice.enabled || fx.dust.enabled
                    if (!hasDownstream) {
                        drawLiquidDistortionDirect(
                            canvas = canvas,
                            src = currentBmp,
                            cfg = fx.liquid,
                            amp = amp,
                            freq = freq,
                            phaseDeg = phase,
                            dripProgress = drip,
                            alpha = baseAlpha
                        )
                        return
                    } else {
                        val extraSide = ceil(amp).toInt() + 6
                        val extraBot = if (fx.liquid.mode == LiquidDistortionMode.VERTICAL_MELT) {
                            ceil((drip / 100f) * (amp * 2.8f + 40f)).toInt()
                        } else 0
                        val outW = (currentBmp.width + extraSide * 2).coerceAtMost(2400)
                        val outH = (currentBmp.height + extraBot).coerceAtMost(2400)
                        val buf = bitmapPool.acquire(outW, outH)
                        tempBitmaps.add(buf)
                        val c = Canvas(buf)
                        c.translate(outW * 0.5f, (currentBmp.height * 0.5f))
                        drawLiquidDistortionDirect(c, currentBmp, fx.liquid, amp, freq, phase, drip, 1f)
                        currentBmp = buf
                        extraPadBottom += extraBot * 0.5f
                        extraPadTop -= extraBot * 0.5f
                    }
                }
            }

            // Stage B: Pro Glitch, RGB Split & Scanline Tear
            if (fx.glitch.enabled) {
                val rgbX = evalParam(block, DestructionParam.GLITCH_RGB_X, timeSec).coerceIn(-64f, 64f)
                val rgbY = evalParam(block, DestructionParam.GLITCH_RGB_Y, timeSec).coerceIn(-48f, 48f)
                val tear = evalParam(block, DestructionParam.GLITCH_TEAR_INTENSITY, timeSec).coerceIn(0f, 100f)
                val blockDisp = evalParam(block, DestructionParam.GLITCH_BLOCK_DISPLACEMENT, timeSec).coerceIn(0f, 100f)
                val isGlitchActive = abs(rgbX) > 0.2f || abs(rgbY) > 0.2f || tear > 0.2f || blockDisp > 0.2f
                if (isGlitchActive) {
                    val hasDownstream = fx.shatter.enabled || fx.multiSlice.enabled || fx.dust.enabled
                    if (!hasDownstream) {
                        canvas.save()
                        canvas.translate(0f, extraPadBottom)
                        drawProGlitchDirect(canvas, currentBmp, fx.glitch, rgbX, rgbY, tear, blockDisp, timeSec, baseAlpha)
                        canvas.restore()
                        return
                    } else {
                        val margin = (max(abs(rgbX), abs(rgbY)) + tear * 0.9f + blockDisp * 0.8f + 16f).roundToInt().coerceIn(16, 160)
                        val outW = (currentBmp.width + margin * 2).coerceAtMost(2400)
                        val outH = (currentBmp.height + margin * 2).coerceAtMost(2400)
                        val buf = bitmapPool.acquire(outW, outH)
                        tempBitmaps.add(buf)
                        val c = Canvas(buf)
                        c.translate(outW * 0.5f, outH * 0.5f)
                        drawProGlitchDirect(c, currentBmp, fx.glitch, rgbX, rgbY, tear, blockDisp, timeSec, 1f)
                        currentBmp = buf
                    }
                }
            }

            // Stage C: Pre-Break Surface Cracks + Voronoi Polygon Shatter
            if (fx.shatter.enabled) {
                val crackSpread = evalParam(block, DestructionParam.CRACK_SPREAD, timeSec).coerceIn(0f, 100f)
                val crackWidth = evalParam(block, DestructionParam.CRACK_WIDTH, timeSec).coerceIn(0.5f, 14f)
                val shatterProg = evalParam(block, DestructionParam.SHATTER_PROGRESS, timeSec).coerceIn(0f, 100f)
                val force = evalParam(block, DestructionParam.SHATTER_FORCE, timeSec).coerceIn(20f, 1800f)
                val gravity = evalParam(block, DestructionParam.SHATTER_GRAVITY, timeSec).coerceIn(-800f, 2200f)
                val spin = evalParam(block, DestructionParam.SHATTER_SPIN, timeSec).coerceIn(0f, 1200f)
                val zScatter = evalParam(block, DestructionParam.SHATTER_Z_SCATTER, timeSec).coerceIn(0f, 1.8f)
                val shockwave = evalParam(block, DestructionParam.SHATTER_SHOCKWAVE_RADIUS, timeSec).coerceIn(0.15f, 2.0f)

                val padX = ((currentBmp.width - raster.textWidth) * 0.5f).roundToInt().coerceAtLeast(8)
                val padY = ((currentBmp.height - raster.textHeight) * 0.5f).roundToInt().coerceAtLeast(8)
                val mesh = getOrBuildVoronoiMesh(
                    bmpW = currentBmp.width,
                    bmpH = currentBmp.height,
                    padX = padX,
                    padY = padY,
                    shardCount = fx.shatter.shardCount.coerceIn(4, 80),
                    seed = fx.shatter.seed
                )

                val impactBmpX = currentBmp.width * 0.5f + fx.shatter.impactX.coerceIn(-1.2f, 1.2f) * (raster.textWidth * 0.5f)
                val impactBmpY = currentBmp.height * 0.5f + fx.shatter.impactY.coerceIn(-1.2f, 1.2f) * (raster.textHeight * 0.5f)

                // Bake alpha-clipped surface cracks onto bitmap if cracks are visible
                if (crackSpread > 0.25f) {
                    val cracked = bitmapPool.acquire(currentBmp.width, currentBmp.height)
                    tempBitmaps.add(cracked)
                    val cc = Canvas(cracked)
                    drawCracksOntoBitmap(
                        canvas = cc,
                        src = currentBmp,
                        mesh = mesh,
                        cfg = fx.shatter,
                        impactBmpX = impactBmpX,
                        impactBmpY = impactBmpY,
                        textW = raster.textWidth,
                        textH = raster.textHeight,
                        crackSpread = crackSpread,
                        crackWidth = crackWidth
                    )
                    currentBmp = cracked
                }

                // If shattering is active, shatter directly onto output canvas!
                if (shatterProg > 0.1f) {
                    canvas.save()
                    canvas.translate(0f, extraPadBottom)
                    drawVoronoiShatterShards(
                        canvas = canvas,
                        src = currentBmp,
                        mesh = mesh,
                        impactBmpX = impactBmpX,
                        impactBmpY = impactBmpY,
                        textW = raster.textWidth,
                        textH = raster.textHeight,
                        shatterProgress = shatterProg,
                        explosionForce = force,
                        gravity = gravity,
                        spinTorque = spin,
                        zScatterScale = zScatter,
                        shockwaveRadius = shockwave,
                        baseAlpha = baseAlpha
                    )
                    canvas.restore()
                    return
                }
            }

            // Stage D: Multi-Slice / Strips Cut
            if (fx.multiSlice.enabled) {
                val angle = evalParam(block, DestructionParam.SLICE_ANGLE, timeSec)
                val gap = evalParam(block, DestructionParam.SLICE_GAP, timeSec).coerceIn(0f, 220f)
                val slide = evalParam(block, DestructionParam.SLICE_ALTERNATE_SLIDE, timeSec).coerceIn(-450f, 450f)
                val skew = evalParam(block, DestructionParam.SLICE_STAGGER_SKEW, timeSec).coerceIn(-55f, 55f)
                val falloff = evalParam(block, DestructionParam.SLICE_OPACITY_FALLOFF, timeSec).coerceIn(0f, 100f)

                if (gap > 0.1f || abs(slide) > 0.1f || abs(skew) > 0.1f || falloff > 0.1f) {
                    canvas.save()
                    canvas.translate(0f, extraPadBottom)
                    drawMultiSliceDirect(
                        canvas = canvas,
                        src = currentBmp,
                        cfg = fx.multiSlice,
                        cutAngleDeg = angle,
                        splitGap = gap,
                        alternateSlide = slide,
                        staggerSkewDeg = skew,
                        opacityFalloff = falloff,
                        baseAlpha = baseAlpha
                    )
                    canvas.restore()
                    return
                }
            }

            // Stage E: Dust / Ash Particle Disintegration
            if (fx.dust.enabled) {
                val dissolve = evalParam(block, DestructionParam.DUST_PROGRESS, timeSec).coerceIn(0f, 100f)
                if (dissolve > 0.1f) {
                    val wipeAngle = evalParam(block, DestructionParam.DUST_WIPE_ANGLE, timeSec)
                    val softness = evalParam(block, DestructionParam.DUST_EDGE_SOFTNESS, timeSec).coerceIn(0.04f, 0.90f)
                    val wind = evalParam(block, DestructionParam.DUST_WIND_FORCE, timeSec).coerceIn(0f, 800f)
                    val turb = evalParam(block, DestructionParam.DUST_TURBULENCE, timeSec).coerceIn(0f, 260f)
                    val pSize = evalParam(block, DestructionParam.DUST_PARTICLE_SIZE, timeSec).coerceIn(1.0f, 14f)
                    val grav = evalParam(block, DestructionParam.DUST_GRAVITY, timeSec).coerceIn(-500f, 800f)

                    canvas.save()
                    canvas.translate(0f, extraPadBottom)
                    drawDustDisintegrationDirect(
                        canvas = canvas,
                        src = currentBmp,
                        sourceIdentityBmp = raster.bitmap,
                        cfg = fx.dust,
                        dissolveProgress = dissolve,
                        wipeAngleDeg = wipeAngle,
                        edgeSoftness = softness,
                        windForce = wind,
                        turbulence = turb,
                        particleSize = pSize,
                        gravity = grav,
                        timeSec = timeSec,
                        baseAlpha = baseAlpha
                    )
                    canvas.restore()
                    return
                }
            }

            // Fallback / Intact with Pre-Break Cracks (or zero-progress active module)
            bmpPaint.alpha = (baseAlpha * 255f).roundToInt().coerceIn(0, 255)
            canvas.drawBitmap(
                currentBmp,
                -currentBmp.width * 0.5f,
                -currentBmp.height * 0.5f + extraPadBottom,
                bmpPaint
            )
        } finally {
            for (b in tempBitmaps) {
                bitmapPool.release(b)
            }
        }
    }

    // ============================================================================================
    // MODULE 1: VORONOI POLYGON SHATTER + PRE-BREAK SURFACE CRACKS
    // ============================================================================================

    private fun getOrBuildVoronoiMesh(
        bmpW: Int,
        bmpH: Int,
        padX: Int,
        padY: Int,
        shardCount: Int,
        seed: Int
    ): VoronoiMesh {
        val key = VoronoiMeshKey(bmpW, bmpH, padX, padY, shardCount, seed)
        synchronized(voronoiCache) {
            voronoiCache[key]?.let { return it }
        }

        val count = shardCount.coerceIn(4, 80)
        val innerLeft = (padX * 0.45f).coerceIn(4f, bmpW * 0.25f)
        val innerRight = (bmpW - innerLeft).coerceAtLeast(innerLeft + 10f)
        val innerTop = (padY * 0.45f).coerceIn(4f, bmpH * 0.25f)
        val innerBottom = (bmpH - innerTop).coerceAtLeast(innerTop + 10f)
        val innerW = innerRight - innerLeft
        val innerH = innerBottom - innerTop

        // Stratified deterministic site placement so shards cover the whole word naturally
        val aspect = (innerW / innerH.coerceAtLeast(1f)).coerceIn(0.4f, 6f)
        val cols = max(2, sqrt(count * aspect).roundToInt())
        val rows = max(2, ceil(count / cols.toFloat()).toInt())
        val sites = ArrayList<Vec2>(count)
        var idx = 0
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (sites.size >= count) break
                val u = (c + 0.16f + rand01(seed, idx, 1) * 0.68f) / cols.toFloat()
                val v = (r + 0.16f + rand01(seed, idx, 2) * 0.68f) / rows.toFloat()
                sites.add(Vec2(innerLeft + u * innerW, innerTop + v * innerH))
                idx++
            }
        }
        while (sites.size < count) {
            val i = sites.size
            sites.add(
                Vec2(
                    innerLeft + rand01(seed, i, 3) * innerW,
                    innerTop + rand01(seed, i, 4) * innerH
                )
            )
        }

        val boundsPoly = listOf(
            Vec2(0f, 0f),
            Vec2(bmpW.toFloat(), 0f),
            Vec2(bmpW.toFloat(), bmpH.toFloat()),
            Vec2(0f, bmpH.toFloat())
        )

        val shards = ArrayList<VoronoiShard>(sites.size)
        val uniqueEdges = HashMap<Long, Pair<Vec2, Vec2>>()

        for (i in sites.indices) {
            val si = sites[i]
            var poly = boundsPoly
            for (j in sites.indices) {
                if (i == j) continue
                val sj = sites[j]
                val mx = (si.x + sj.x) * 0.5f
                val my = (si.y + sj.y) * 0.5f
                val nx = sj.x - si.x
                val ny = sj.y - si.y
                poly = clipPolygonHalfPlane(poly, mx, my, nx, ny)
                if (poly.size < 3) break
            }
            if (poly.size < 3) continue

            // Compute polygon centroid & Path
            var sumX = 0f
            var sumY = 0f
            val path = Path()
            for (k in poly.indices) {
                val p = poly[k]
                sumX += p.x
                sumY += p.y
                if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            val cx = sumX / poly.size
            val cy = sumY / poly.size

            // Collect interior Voronoi fracture edges (skipping outer bitmap border edges)
            for (k in poly.indices) {
                val a = poly[k]
                val b = poly[(k + 1) % poly.size]
                val onBorder = (a.x < 1f && b.x < 1f) ||
                    (a.x > bmpW - 1f && b.x > bmpW - 1f) ||
                    (a.y < 1f && b.y < 1f) ||
                    (a.y > bmpH - 1f && b.y > bmpH - 1f)
                if (!onBorder && hypot(b.x - a.x, b.y - a.y) > 4f) {
                    val ax = a.x.roundToInt()
                    val ay = a.y.roundToInt()
                    val bx = b.x.roundToInt()
                    val by = b.y.roundToInt()
                    val k1 = ((ax.toLong() and 0xFFFF) shl 16) or (ay.toLong() and 0xFFFF)
                    val k2 = ((bx.toLong() and 0xFFFF) shl 16) or (by.toLong() and 0xFFFF)
                    val edgeKey = if (k1 <= k2) (k1 shl 32) or k2 else (k2 shl 32) or k1
                    if (!uniqueEdges.containsKey(edgeKey)) {
                        uniqueEdges[edgeKey] = a to b
                    }
                }
            }

            shards.add(
                VoronoiShard(
                    id = i,
                    siteX = si.x,
                    siteY = si.y,
                    cx = cx,
                    cy = cy,
                    path = path,
                    angleJitterRad = randSigned(seed, i, 11) * 0.42f,
                    speedMult = 0.68f + rand01(seed, i, 12) * 0.85f,
                    spinDir = if (rand01(seed, i, 13) >= 0.5f) 1f else -1f,
                    spinMult = 0.55f + rand01(seed, i, 14) * 1.15f,
                    zDepth = randSigned(seed, i, 15)
                )
            )
        }

        // Convert unique interior Voronoi edges into deterministic jagged fracture polylines
        val crackSegments = ArrayList<CrackSegment>(uniqueEdges.size)
        var edgeIndex = 0
        for ((_, pair) in uniqueEdges) {
            val (a, b) = pair
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy).coerceAtLeast(1f)
            val perpX = -dy / len
            val perpY = dx / len
            val steps = 4
            val pts = ArrayList<Vec2>(steps + 1)
            pts.add(a)
            for (s in 1 until steps) {
                val f = s / steps.toFloat()
                val jagAmp = min(4.2f, len * 0.14f)
                val jitter = randSigned(seed, edgeIndex * 17 + s, 29) * jagAmp
                pts.add(Vec2(a.x + dx * f + perpX * jitter, a.y + dy * f + perpY * jitter))
            }
            pts.add(b)
            crackSegments.add(
                CrackSegment(
                    points = pts,
                    midX = (a.x + b.x) * 0.5f,
                    midY = (a.y + b.y) * 0.5f,
                    widthMult = 0.72f + rand01(seed, edgeIndex, 31) * 0.65f
                )
            )
            edgeIndex++
        }

        val mesh = VoronoiMesh(shards = shards, crackSegments = crackSegments)
        synchronized(voronoiCache) {
            voronoiCache[key] = mesh
        }
        return mesh
    }

    private fun clipPolygonHalfPlane(
        poly: List<Vec2>,
        mx: Float,
        my: Float,
        nx: Float,
        ny: Float
    ): List<Vec2> {
        if (poly.isEmpty()) return emptyList()
        val out = ArrayList<Vec2>(poly.size + 1)
        var prev = poly.last()
        var prevDot = (prev.x - mx) * nx + (prev.y - my) * ny
        var prevInside = prevDot <= 0f

        for (curr in poly) {
            val currDot = (curr.x - mx) * nx + (curr.y - my) * ny
            val currInside = currDot <= 0f

            if (currInside != prevInside) {
                val denom = prevDot - currDot
                val t = if (abs(denom) > 1e-6f) (prevDot / denom).coerceIn(0f, 1f) else 0.5f
                out.add(Vec2(prev.x + (curr.x - prev.x) * t, prev.y + (curr.y - prev.y) * t))
            }
            if (currInside) {
                out.add(curr)
            }
            prev = curr
            prevDot = currDot
            prevInside = currInside
        }
        return out
    }

    private fun drawCracksOntoBitmap(
        canvas: Canvas,
        src: Bitmap,
        mesh: VoronoiMesh,
        cfg: VoronoiShatterConfig,
        impactBmpX: Float,
        impactBmpY: Float,
        textW: Float,
        textH: Float,
        crackSpread: Float,
        crackWidth: Float
    ) {
        val bounds = RectF(0f, 0f, src.width.toFloat(), src.height.toFloat())
        val saveCount = canvas.saveLayer(bounds, null)
        try {
            bmpPaint.alpha = 255
            canvas.drawBitmap(src, 0f, 0f, bmpPaint)

            val spreadFrac = (crackSpread / 100f).coerceIn(0f, 1f)
            val maxRadius = hypot(textW * 0.65f, textH * 0.65f).coerceAtLeast(60f)
            val reachDist = spreadFrac * maxRadius * 1.28f

            val baseR = Color.red(cfg.crackColorHex)
            val baseG = Color.green(cfg.crackColorHex)
            val baseB = Color.blue(cfg.crackColorHex)

            val crackPath = Path()

            for (seg in mesh.crackSegments) {
                val dist = hypot(seg.midX - impactBmpX, seg.midY - impactBmpY)
                val segVisibility = ((reachDist - dist) / (maxRadius * 0.22f).coerceAtLeast(18f)).coerceIn(0f, 1f)
                if (segVisibility <= 0.02f) continue

                val pts = seg.points
                if (pts.size < 2) continue
                crackPath.reset()
                crackPath.moveTo(pts[0].x, pts[0].y)
                val drawCount = max(2, ceil(pts.size * segVisibility).toInt()).coerceAtMost(pts.size)
                for (k in 1 until drawCount) {
                    crackPath.lineTo(pts[k].x, pts[k].y)
                }

                val w = (crackWidth * seg.widthMult * (0.45f + 0.55f * segVisibility)).coerceAtLeast(0.6f)
                if (cfg.crackGlowEnabled) {
                    crackGlowPaint.color = Color.argb((115 * segVisibility).roundToInt(), baseR, baseG, baseB)
                    crackGlowPaint.strokeWidth = w * 2.9f
                    canvas.drawPath(crackPath, crackGlowPaint)
                }

                crackCorePaint.color = Color.argb((245 * segVisibility).roundToInt(), baseR, baseG, baseB)
                crackCorePaint.strokeWidth = w
                canvas.drawPath(crackPath, crackCorePaint)
            }
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    private fun drawVoronoiShatterShards(
        canvas: Canvas,
        src: Bitmap,
        mesh: VoronoiMesh,
        impactBmpX: Float,
        impactBmpY: Float,
        textW: Float,
        textH: Float,
        shatterProgress: Float,
        explosionForce: Float,
        gravity: Float,
        spinTorque: Float,
        zScatterScale: Float,
        shockwaveRadius: Float,
        baseAlpha: Float
    ) {
        val halfW = src.width * 0.5f
        val halfH = src.height * 0.5f
        val p = (shatterProgress / 100f).coerceIn(0f, 1f)
        val maxImpactDist = hypot(textW * 0.65f, textH * 0.65f).coerceAtLeast(60f)
        val waveFalloff = shockwaveRadius.coerceIn(0.15f, 2.0f)

        for (shard in mesh.shards) {
            val rx = shard.cx - impactBmpX
            val ry = shard.cy - impactBmpY
            val dist = hypot(rx, ry)
            val normDist = (dist / maxImpactDist).coerceIn(0f, 1.35f)

            // Radial Shockwave Falloff: shards nearest Impact Point detach first, 100% reversible
            val localU = (p * (1f + waveFalloff) - normDist * waveFalloff).coerceIn(0f, 1f)
            val fadeOut = (1f - ((localU - 0.72f) / 0.28f).coerceIn(0f, 1f))
            val shardAlpha = (fadeOut * baseAlpha).coerceIn(0f, 1f)
            if (shardAlpha <= 0.01f) continue

            val baseAngle = if (dist > 1f) {
                kotlin.math.atan2(ry.toDouble(), rx.toDouble()).toFloat()
            } else {
                shard.angleJitterRad * 6f
            }
            val blastAngle = baseAngle + shard.angleJitterRad
            val vx = cos(blastAngle) * explosionForce * shard.speedMult
            val vy = sin(blastAngle) * explosionForce * shard.speedMult

            val dx = vx * localU
            val dy = vy * localU + 0.5f * gravity * localU * localU
            val rotDeg = shard.spinDir * spinTorque * shard.spinMult * localU
            val zScale = (1f + shard.zDepth * zScatterScale * localU).coerceIn(0.18f, 2.8f)

            bmpPaint.alpha = (shardAlpha * 255f).roundToInt().coerceIn(0, 255)
            canvas.save()
            canvas.translate(shard.cx - halfW + dx, shard.cy - halfH + dy)
            if (abs(rotDeg) > 0.05f) canvas.rotate(rotDeg)
            if (abs(zScale - 1f) > 0.005f) canvas.scale(zScale, zScale)
            canvas.translate(-shard.cx, -shard.cy)
            canvas.clipPath(shard.path)
            canvas.drawBitmap(src, 0f, 0f, bmpPaint)
            canvas.restore()
        }
    }

    // ============================================================================================
    // MODULE 2: MULTI-SLICE / STRIPS CUT
    // ============================================================================================

    private fun drawMultiSliceDirect(
        canvas: Canvas,
        src: Bitmap,
        cfg: MultiSliceConfig,
        cutAngleDeg: Float,
        splitGap: Float,
        alternateSlide: Float,
        staggerSkewDeg: Float,
        opacityFalloff: Float,
        baseAlpha: Float
    ) {
        val count = cfg.stripCount.coerceIn(2, 24)
        val diag = hypot(src.width.toFloat(), src.height.toFloat())
        val halfSpan = diag * 0.52f
        val stripThick = (diag * 1.04f) / count.toFloat()
        val centerIdx = (count - 1) * 0.5f
        val skewTan = tan(staggerSkewDeg * (PI.toFloat() / 180f)).coerceIn(-1.2f, 1.2f)
        val falloffFrac = (opacityFalloff / 100f).coerceIn(0f, 1f)

        canvas.save()
        canvas.rotate(cutAngleDeg)

        for (i in 0 until count) {
            val stripTop = -halfSpan + i * stripThick
            val stripBot = stripTop + stripThick + 0.6f
            val distFromCenter = i - centerIdx
            val normEdge = if (centerIdx > 0.01f) abs(distFromCenter) / centerIdx else 0f

            val gapShiftY = distFromCenter * splitGap
            val altSign = if (i % 2 == 0) 1f else -1f
            val slideX = altSign * alternateSlide * (0.65f + 0.35f * normEdge)
            val stripAlpha = (baseAlpha * (1f - normEdge * falloffFrac * 0.92f)).coerceIn(0f, 1f)
            if (stripAlpha <= 0.01f) continue

            bmpPaint.alpha = (stripAlpha * 255f).roundToInt().coerceIn(0, 255)
            canvas.save()
            canvas.translate(slideX, gapShiftY)
            if (abs(skewTan) > 0.002f) {
                canvas.skew(skewTan * altSign, 0f)
            }
            canvas.clipRect(-halfSpan - 40f, stripTop, halfSpan + 40f, stripBot)
            canvas.rotate(-cutAngleDeg)
            canvas.drawBitmap(src, -src.width * 0.5f, -src.height * 0.5f, bmpPaint)
            canvas.restore()
        }

        canvas.restore()
    }

    // ============================================================================================
    // MODULE 3: DUST / ASH PARTICLE DISINTEGRATION
    // ============================================================================================

    private fun getOrSampleDustParticles(
        src: Bitmap,
        sourceIdentityBmp: Bitmap,
        seed: Int
    ): List<DustParticle> {
        val key = DustCacheKey(System.identityHashCode(sourceIdentityBmp), src.width, src.height, seed)
        synchronized(dustCache) {
            dustCache[key]?.let { return it }
        }

        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        // Adaptive stride so we consistently get ~700–1200 crisp visible ash particles
        var visibleApprox = 0
        val probeStep = 4
        var py = 0
        while (py < h) {
            var px = 0
            while (px < w) {
                if (Color.alpha(pixels[py * w + px]) > 48) visibleApprox++
                px += probeStep
            }
            py += probeStep
        }
        val estimatedTotalOpaque = visibleApprox * probeStep * probeStep
        val stride = max(2, sqrt(estimatedTotalOpaque / 980.0).roundToInt()).coerceIn(2, 10)

        val particles = ArrayList<DustParticle>(1100)
        var pIdx = 0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val c = pixels[y * w + x]
                val a = Color.alpha(c)
                if (a > 48) {
                    val jitterX = randSigned(seed, pIdx, 1) * (stride * 0.45f)
                    val jitterY = randSigned(seed, pIdx, 2) * (stride * 0.45f)
                    particles.add(
                        DustParticle(
                            x = (x + jitterX) - w * 0.5f,
                            y = (y + jitterY) - h * 0.5f,
                            color = c,
                            sizeMult = 0.65f + rand01(seed, pIdx, 3) * 0.95f,
                            speedMult = 0.55f + rand01(seed, pIdx, 4) * 1.15f,
                            phase = rand01(seed, pIdx, 5) * (2f * PI.toFloat()),
                            liftBias = randSigned(seed, pIdx, 6),
                            driftPerp = randSigned(seed, pIdx, 7)
                        )
                    )
                    pIdx++
                }
                x += stride
            }
            y += stride
        }

        synchronized(dustCache) {
            dustCache[key] = particles
        }
        return particles
    }

    private fun drawDustDisintegrationDirect(
        canvas: Canvas,
        src: Bitmap,
        sourceIdentityBmp: Bitmap,
        cfg: DustDisintegrationConfig,
        dissolveProgress: Float,
        wipeAngleDeg: Float,
        edgeSoftness: Float,
        windForce: Float,
        turbulence: Float,
        particleSize: Float,
        gravity: Float,
        timeSec: Float,
        baseAlpha: Float
    ) {
        val halfW = src.width * 0.5f
        val halfH = src.height * 0.5f
        val angleRad = wipeAngleDeg * (PI.toFloat() / 180f)
        val dirX = cos(angleRad)
        val dirY = sin(angleRad)
        val perpX = -dirY
        val perpY = dirX

        // Project bitmap half-extents onto wipe axis so wipe spans 0..1 across exact text
        val projHalf = (abs(dirX) * halfW + abs(dirY) * halfH).coerceAtLeast(32f)
        val p = (dissolveProgress / 100f).coerceIn(0f, 1f)
        val soft = edgeSoftness.coerceIn(0.05f, 0.85f)

        // Wipe front travels from -soft to 1 + soft so at 0% text is 100% solid and at 100% fully dissolved
        val wipeFront = -soft + p * (1f + soft * 2.15f)

        // 1. Draw the undissolved intact portion of the Arabic/English text with a soft directional wipe mask
        if (p < 0.985f) {
            val layerRect = RectF(-halfW - 4f, -halfH - 4f, halfW + 4f, halfH + 4f)
            val saveCount = canvas.saveLayer(layerRect, null)
            try {
                bmpPaint.alpha = (baseAlpha * 255f).roundToInt().coerceIn(0, 255)
                canvas.drawBitmap(src, -halfW, -halfH, bmpPaint)

                val gStartDist = -projHalf + (wipeFront - soft * 0.55f) * (projHalf * 2f)
                val gEndDist = -projHalf + (wipeFront + soft * 0.45f) * (projHalf * 2f)
                wipeMaskPaint.shader = LinearGradient(
                    dirX * gStartDist,
                    dirY * gStartDist,
                    dirX * gEndDist,
                    dirY * gEndDist,
                    Color.TRANSPARENT,
                    Color.WHITE,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(layerRect, wipeMaskPaint)
                wipeMaskPaint.shader = null
            } finally {
                canvas.restoreToCount(saveCount)
            }
        }

        // 2. Draw deterministic drifting ash / dust particles spawned across the dissolved front
        val particles = getOrSampleDustParticles(src, sourceIdentityBmp, cfg.seed)
        val invSpan = 1f / (projHalf * 2f)
        val ageDenom = (soft * 0.85f).coerceAtLeast(0.14f)

        for (pt in particles) {
            val wCoord = ((pt.x * dirX + pt.y * dirY) + projHalf) * invSpan
            val delta = wipeFront - wCoord
            if (delta <= 0f) continue

            val age = (delta / ageDenom).coerceIn(0f, 1.9f)
            if (age >= 1.55f) continue

            // Smooth alpha fade-in right at the edge, then fade-out as ash disperses
            val fadeIn = (age / 0.14f).coerceIn(0f, 1f)
            val fadeOut = (1f - ((age - 0.35f) / 1.18f).coerceIn(0f, 1f))
            val pAlpha = (fadeIn * fadeOut * baseAlpha * (Color.alpha(pt.color) / 255f)).coerceIn(0f, 1f)
            if (pAlpha <= 0.015f) continue

            // Deterministic wind + curl turbulence + gravity
            val curlWave = sin(age * 4.8f + pt.phase + timeSec * 1.6f) * turbulence * age
            val curlWave2 = cos(age * 3.7f + pt.phase * 1.3f) * turbulence * 0.65f * age
            val travel = windForce * pt.speedMult * age * (0.75f + 0.25f * age)
            val px = pt.x + dirX * travel + perpX * (curlWave + pt.driftPerp * windForce * 0.22f * age)
            val py = pt.y + dirY * travel + perpY * curlWave2 +
                0.5f * gravity * age * age + pt.liftBias * turbulence * 0.35f * age

            val radius = (particleSize * pt.sizeMult * (1.05f - age * 0.42f)).coerceIn(0.6f, 14f)

            // Slightly desaturate toward warm ash as age increases
            val ashBlend = (age * 0.42f).coerceIn(0f, 0.55f)
            val r0 = Color.red(pt.color)
            val g0 = Color.green(pt.color)
            val b0 = Color.blue(pt.color)
            val luma = ((r0 * 77 + g0 * 150 + b0 * 29) shr 8).coerceIn(80, 235)
            val rr = (r0 + (luma - r0) * ashBlend).roundToInt().coerceIn(0, 255)
            val gg = (g0 + (luma - g0) * ashBlend).roundToInt().coerceIn(0, 255)
            val bb = (b0 + (luma - b0) * ashBlend).roundToInt().coerceIn(0, 255)

            dustParticlePaint.color = Color.argb((pAlpha * 255f).roundToInt().coerceIn(0, 255), rr, gg, bb)
            canvas.drawCircle(px, py, radius, dustParticlePaint)
        }
    }

    // ============================================================================================
    // MODULE 4: PRO GLITCH, RGB SPLIT & SCANLINE TEAR
    // ============================================================================================

    private fun drawProGlitchDirect(
        canvas: Canvas,
        src: Bitmap,
        cfg: ProGlitchConfig,
        rgbOffsetX: Float,
        rgbOffsetY: Float,
        tearIntensity: Float,
        blockDisplacement: Float,
        timeSec: Float,
        baseAlpha: Float
    ) {
        val halfW = src.width * 0.5f
        val halfH = src.height * 0.5f
        val fps = cfg.glitchFps.coerceIn(4, 60)
        // Strictly deterministic stepped glitch clock
        val step = floor(timeSec * fps).toInt()
        val seed = cfg.seed

        // 1. Chromatic Aberration (Red & Cyan offset passes)
        if (abs(rgbOffsetX) > 0.25f || abs(rgbOffsetY) > 0.25f) {
            val jitter = 0.82f + rand01(seed, step, 1) * 0.36f
            val ox = rgbOffsetX * jitter
            val oy = rgbOffsetY * jitter
            val rgbAlpha = (baseAlpha * 210f).roundToInt().coerceIn(0, 255)

            redChannelPaint.alpha = rgbAlpha
            canvas.drawBitmap(src, -halfW + ox, -halfH + oy, redChannelPaint)

            cyanChannelPaint.alpha = rgbAlpha
            canvas.drawBitmap(src, -halfW - ox, -halfH - oy, cyanChannelPaint)
        }

        // 2. Horizontal Scanline Tear Bands
        val tearFrac = (tearIntensity / 100f).coerceIn(0f, 1f)
        bmpPaint.alpha = (baseAlpha * 255f).roundToInt().coerceIn(0, 255)
        if (tearFrac > 0.01f) {
            val bandCount = 14
            val bandH = src.height.toFloat() / bandCount.toFloat()
            val srcRect = Rect()
            val dstRect = RectF()
            for (b in 0 until bandCount) {
                val y0 = (b * bandH).roundToInt().coerceIn(0, src.height)
                val y1 = ((b + 1) * bandH).roundToInt().coerceIn(y0, src.height)
                if (y1 <= y0) continue
                val trigger = rand01(seed, step * 31 + b, 7)
                val shiftX = if (trigger < 0.26f + tearFrac * 0.42f) {
                    randSigned(seed, step * 31 + b, 8) * tearFrac * 78f
                } else 0f
                srcRect.set(0, y0, src.width, y1)
                dstRect.set(-halfW + shiftX, -halfH + y0, halfW + shiftX, -halfH + y1)
                canvas.drawBitmap(src, srcRect, dstRect, bmpPaint)
            }
        } else {
            canvas.drawBitmap(src, -halfW, -halfH, bmpPaint)
        }

        // 3. Deterministic Rectangular Block Displacement Chunks
        val blockFrac = (blockDisplacement / 100f).coerceIn(0f, 1f)
        if (blockFrac > 0.02f) {
            val chunkCount = (3 + (blockFrac * 9f).roundToInt()).coerceIn(2, 12)
            val srcRect = Rect()
            val dstRect = RectF()
            for (k in 0 until chunkCount) {
                val cw = (src.width * (0.08f + rand01(seed, step * 53 + k, 15) * 0.22f)).roundToInt().coerceAtLeast(10)
                val ch = (src.height * (0.08f + rand01(seed, step * 53 + k, 16) * 0.18f)).roundToInt().coerceAtLeast(8)
                val sx = (rand01(seed, step * 53 + k, 17) * (src.width - cw).coerceAtLeast(1)).roundToInt()
                val sy = (rand01(seed, step * 53 + k, 18) * (src.height - ch).coerceAtLeast(1)).roundToInt()
                val dx = randSigned(seed, step * 53 + k, 19) * blockFrac * 85f
                val dy = randSigned(seed, step * 53 + k, 20) * blockFrac * 26f
                srcRect.set(sx, sy, (sx + cw).coerceAtMost(src.width), (sy + ch).coerceAtMost(src.height))
                dstRect.set(-halfW + sx + dx, -halfH + sy + dy, -halfW + sx + cw + dx, -halfH + sy + ch + dy)
                canvas.drawBitmap(src, srcRect, dstRect, bmpPaint)
            }
        }
    }

    // ============================================================================================
    // MODULE 5: LIQUID / WAVE / MELT DISTORTION
    // ============================================================================================

    private fun drawLiquidDistortionDirect(
        canvas: Canvas,
        src: Bitmap,
        cfg: LiquidDistortionConfig,
        amp: Float,
        freq: Float,
        phaseDeg: Float,
        dripProgress: Float,
        alpha: Float
    ) {
        val halfW = src.width * 0.5f
        val halfH = src.height * 0.5f
        val phaseRad = phaseDeg * (PI.toFloat() / 180f)
        bmpPaint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)

        val srcRect = Rect()
        val dstRect = RectF()

        when (cfg.mode) {
            LiquidDistortionMode.WAVE_RIPPLE -> {
                val stripH = max(2, (src.height / 72).coerceIn(2, 5))
                val invH = 1f / src.height.toFloat().coerceAtLeast(1f)
                var y = 0
                while (y < src.height) {
                    val yEnd = min(src.height, y + stripH)
                    val normY = y * invH
                    val primary = sin(normY * freq * 2f * PI.toFloat() + phaseRad)
                    val harmonic = 0.28f * sin(normY * freq * 4.3f * PI.toFloat() - phaseRad * 0.7f + cfg.seed * 0.13f)
                    val shiftX = (primary + harmonic) * amp
                    srcRect.set(0, y, src.width, yEnd)
                    dstRect.set(-halfW + shiftX, -halfH + y, halfW + shiftX, -halfH + yEnd)
                    canvas.drawBitmap(src, srcRect, dstRect, bmpPaint)
                    y = yEnd
                }
            }

            LiquidDistortionMode.VERTICAL_MELT -> {
                val colW = max(2, (src.width / 88).coerceIn(2, 5))
                val invW = 1f / src.width.toFloat().coerceAtLeast(1f)
                val dripFrac = (dripProgress / 100f).coerceIn(0f, 1f)
                val seedPhase1 = rand01(cfg.seed, 1, 1) * 6.283f
                val seedPhase2 = rand01(cfg.seed, 2, 2) * 6.283f
                val seedPhase3 = rand01(cfg.seed, 3, 3) * 6.283f

                var x = 0
                while (x < src.width) {
                    val xEnd = min(src.width, x + colW)
                    val nx = x * invW
                    // Deterministic smooth multi-harmonic stalactite melt curve
                    val w1 = 0.5f + 0.5f * sin(nx * freq * 2f * PI.toFloat() + phaseRad + seedPhase1)
                    val w2 = 0.5f + 0.5f * sin(nx * freq * 5.1f * PI.toFloat() - phaseRad * 0.5f + seedPhase2)
                    val w3 = 0.5f + 0.5f * sin(nx * freq * 9.3f * PI.toFloat() + seedPhase3)
                    val dripProfile = (w1 * 0.52f + w2 * 0.33f + w3 * 0.15f)
                    // Sharpen drip peaks gently so viscous strands form realistically
                    val shaped = dripProfile * dripProfile
                    val dropOffset = shaped * dripFrac * (amp * 2.2f + 22f)
                    val stretchY = 1f + shaped * dripFrac * (amp * 0.018f + 0.25f)

                    srcRect.set(x, 0, xEnd, src.height)
                    val topY = -halfH + dropOffset * 0.35f
                    val botY = topY + src.height * stretchY
                    dstRect.set(-halfW + x, topY, -halfW + xEnd, botY)
                    canvas.drawBitmap(src, srcRect, dstRect, bmpPaint)
                    x = xEnd
                }
            }
        }
    }
}
