package com.example.studio.engine

import com.example.studio.model.CubicBezierSpec
import com.example.studio.model.EasingType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

object EasingFunctions {

    fun evaluate(type: EasingType, rawT: Float): Float {
        val t = rawT.coerceIn(0f, 1f)
        return cubicBezier(type.x1, type.y1, type.x2, type.y2, t)
    }

    fun evaluate(spec: CubicBezierSpec, rawT: Float): Float {
        val t = rawT.coerceIn(0f, 1f)
        return cubicBezier(spec.x1, spec.y1, spec.x2, spec.y2, t)
    }

    /**
     * Exact 2D Cubic-Bezier speed-graph evaluator using Newton-Raphson with binary search fallback.
     * Matches Adobe After Effects and CSS cubic-bezier(x1, y1, x2, y2) timing curves.
     */
    fun cubicBezier(x1: Float, y1: Float, x2: Float, y2: Float, x: Float): Float {
        if (x <= 0f) return 0f
        if (x >= 1f) return 1f

        val cx = 3f * x1
        val bx = 3f * (x2 - x1) - cx
        val ax = 1f - cx - bx

        val cy = 3f * y1
        val by = 3f * (y2 - y1) - cy
        val ay = 1f - cy - by

        fun sampleCurveX(u: Float): Float = ((ax * u + bx) * u + cx) * u
        fun sampleCurveY(u: Float): Float = ((ay * u + by) * u + cy) * u
        fun sampleDerivativeX(u: Float): Float = (3f * ax * u + 2f * bx) * u + cx

        // Newton-Raphson iterations
        var u = x
        for (i in 0 until 6) {
            val err = sampleCurveX(u) - x
            if (abs(err) < 1e-5f) return sampleCurveY(u)
            val deriv = sampleDerivativeX(u)
            if (abs(deriv) < 1e-6f) break
            u -= err / deriv
        }

        // Guaranteed monotonic binary search fallback
        var lo = 0f
        var hi = 1f
        u = x.coerceIn(0f, 1f)
        for (i in 0 until 12) {
            val valX = sampleCurveX(u)
            if (abs(valX - x) < 1e-5f) break
            if (x > valX) lo = u else hi = u
            u = 0.5f * (lo + hi)
        }
        return sampleCurveY(u)
    }

    fun snappyExpo(t: Float): Float = evaluate(EasingType.SNAPPY_EXPO, t)

    fun cinematicQuint(t: Float): Float = evaluate(EasingType.CINEMATIC_QUINT, t)

    fun smoothDecel(t: Float): Float = evaluate(EasingType.SMOOTH_DECEL, t)

    fun expoIn(t: Float): Float {
        val c = t.coerceIn(0f, 1f)
        if (c <= 0f) return 0f
        if (c >= 1f) return 1f
        return 2f.pow(10f * (c - 1f))
    }

    fun impactShakeOffset(dt: Float, intensity: Float, seed: Int): Pair<Float, Float> {
        if (dt < 0f || dt > 0.38f || intensity <= 0.001f) return 0f to 0f
        val decay = exp(-12.5f * dt)
        val amp = intensity * 24f * decay
        val x = sin(dt * 82f + seed * 1.7f) * amp
        val y = cos(dt * 66f + seed * 2.9f) * amp * 0.78f
        return x to y
    }

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    fun lerpAngleDeg(fromDeg: Float, toDeg: Float, t: Float): Float {
        var delta = (toDeg - fromDeg) % 360f
        if (delta > 180f) delta -= 360f
        if (delta < -180f) delta += 360f
        return fromDeg + delta * t
    }
}
