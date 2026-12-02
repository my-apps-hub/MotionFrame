package com.example.studio.engine

import com.example.studio.model.BreakExitAnimation
import com.example.studio.model.CameraKeyframe
import com.example.studio.model.CubicBezierSpec
import com.example.studio.model.EasingType
import com.example.studio.model.EnterAnimation
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticProject
import com.example.studio.model.LinkRelation
import com.example.studio.model.MaskKeyframe
import com.example.studio.model.MotionPathKeyframe
import com.example.studio.model.PushAxisMode
import com.example.studio.model.ScalarKeyframe
import com.example.studio.model.SpringSolverConfig
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class EvaluatedMask(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
    val rotationDeg: Float
)

data class EvaluatedCameraOffset(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val zoomMultiplier: Float = 1f,
    val rotationDeg: Float = 0f
)

data class SolvedBlockTransform(
    val block: KineticBlock,
    val index: Int,
    val parentIndex: Int,
    val raster: WordRaster,
    val baseWorldX: Float,
    val baseWorldY: Float,
    val worldX: Float,
    val worldY: Float,
    val worldRotationDeg: Float,
    val localOffsetX: Float,
    val localOffsetY: Float,
    val localRotationDeg: Float,
    val motionPathOffsetX: Float,
    val motionPathOffsetY: Float,
    val pushOffsetX: Float,
    val pushOffsetY: Float,
    val pushedOutProgress: Float
)

data class CameraState(
    val x: Float,
    val y: Float,
    val zoom: Float,
    val rotationDeg: Float,
    val shakeX: Float,
    val shakeY: Float,
    val activeBlockIndex: Int
)

object LayoutAndCameraSolver {

    fun evaluateScalarTrack(
        keyframes: List<ScalarKeyframe>,
        easing: EasingType,
        timeSec: Float,
        defaultValue: Float,
        customBezier: CubicBezierSpec? = null,
        spring: SpringSolverConfig? = null
    ): Float {
        return ProMotionEngine.evaluateScalarWithSpring(
            keyframes = keyframes,
            easing = easing,
            timeSec = timeSec,
            defaultValue = defaultValue,
            customBezier = customBezier,
            spring = spring
        )
    }

    fun evaluateMotionPath(
        keyframes: List<MotionPathKeyframe>,
        easing: EasingType,
        timeSec: Float,
        customBezier: CubicBezierSpec? = null,
        spring: SpringSolverConfig? = null
    ): Pair<Float, Float> {
        return ProMotionEngine.evaluateMotionPathWithSpring(
            keyframes = keyframes,
            easing = easing,
            timeSec = timeSec,
            customBezier = customBezier,
            spring = spring
        )
    }

    fun evalCubicBezier2D(
        k0: MotionPathKeyframe,
        k1: MotionPathKeyframe,
        u: Float
    ): Pair<Float, Float> {
        val inv = 1f - u
        val inv2 = inv * inv
        val inv3 = inv2 * inv
        val u2 = u * u
        val u3 = u2 * u

        val p0x = k0.offsetX
        val p0y = k0.offsetY
        val p1x = k0.offsetX + k0.handleOutX
        val p1y = k0.offsetY + k0.handleOutY
        val p2x = k1.offsetX + k1.handleInX
        val p2y = k1.offsetY + k1.handleInY
        val p3x = k1.offsetX
        val p3y = k1.offsetY

        val x = inv3 * p0x + 3f * inv2 * u * p1x + 3f * inv * u2 * p2x + u3 * p3x
        val y = inv3 * p0y + 3f * inv2 * u * p1y + 3f * inv * u2 * p2y + u3 * p3y
        return x to y
    }

    fun evaluateMaskKeyframes(
        keyframes: List<MaskKeyframe>,
        easing: EasingType,
        timeSec: Float,
        customBezier: CubicBezierSpec? = null
    ): EvaluatedMask {
        if (keyframes.isEmpty()) {
            return EvaluatedMask(0f, 0f, 380f, 170f, 0f)
        }
        val sorted = keyframes.sortedBy { it.timeSec }
        if (sorted.size == 1 || timeSec <= sorted.first().timeSec) {
            val k = sorted.first()
            return EvaluatedMask(k.x, k.y, k.width, k.height, k.rotationDeg)
        }
        if (timeSec >= sorted.last().timeSec) {
            val k = sorted.last()
            return EvaluatedMask(k.x, k.y, k.width, k.height, k.rotationDeg)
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
                return EvaluatedMask(
                    x = EasingFunctions.lerp(k0.x, k1.x, u),
                    y = EasingFunctions.lerp(k0.y, k1.y, u),
                    width = EasingFunctions.lerp(k0.width, k1.width, u).coerceAtLeast(16f),
                    height = EasingFunctions.lerp(k0.height, k1.height, u).coerceAtLeast(16f),
                    rotationDeg = EasingFunctions.lerp(k0.rotationDeg, k1.rotationDeg, u)
                )
            }
        }
        val last = sorted.last()
        return EvaluatedMask(last.x, last.y, last.width, last.height, last.rotationDeg)
    }

    fun evaluateCameraKeyframes(
        keyframes: List<CameraKeyframe>,
        timeSec: Float
    ): EvaluatedCameraOffset {
        if (keyframes.isEmpty()) return EvaluatedCameraOffset()
        val sorted = keyframes.sortedBy { it.timeSec }
        if (sorted.size == 1 || timeSec <= sorted.first().timeSec) {
            val k = sorted.first()
            return EvaluatedCameraOffset(k.offsetX, k.offsetY, k.zoomMultiplier, k.rotationDeg)
        }
        if (timeSec >= sorted.last().timeSec) {
            val k = sorted.last()
            return EvaluatedCameraOffset(k.offsetX, k.offsetY, k.zoomMultiplier, k.rotationDeg)
        }
        for (i in 0 until sorted.lastIndex) {
            val k0 = sorted[i]
            val k1 = sorted[i + 1]
            if (timeSec in k0.timeSec..k1.timeSec) {
                val span = (k1.timeSec - k0.timeSec).coerceAtLeast(0.001f)
                val rawT = ((timeSec - k0.timeSec) / span).coerceIn(0f, 1f)
                val u = EasingFunctions.evaluate(k1.easing, rawT)
                return EvaluatedCameraOffset(
                    offsetX = EasingFunctions.lerp(k0.offsetX, k1.offsetX, u),
                    offsetY = EasingFunctions.lerp(k0.offsetY, k1.offsetY, u),
                    zoomMultiplier = EasingFunctions.lerp(k0.zoomMultiplier, k1.zoomMultiplier, u).coerceIn(0.35f, 3.0f),
                    rotationDeg = EasingFunctions.lerp(k0.rotationDeg, k1.rotationDeg, u)
                )
            }
        }
        val last = sorted.last()
        return EvaluatedCameraOffset(last.offsetX, last.offsetY, last.zoomMultiplier, last.rotationDeg)
    }

    fun solveBlocks(
        project: KineticProject,
        bitmapCache: WordBitmapCache,
        timeSec: Float
    ): List<SolvedBlockTransform> {
        if (project.blocks.isEmpty()) return emptyList()

        val rasters = project.blocks.map { bitmapCache.getOrRender(it, project.isRtl, it.trackingEnd) }
        val baseX = FloatArray(project.blocks.size)
        val baseY = FloatArray(project.blocks.size)
        val baseRot = FloatArray(project.blocks.size)
        val localX = FloatArray(project.blocks.size)
        val localY = FloatArray(project.blocks.size)
        val localRot = FloatArray(project.blocks.size)
        val parentIdxArr = IntArray(project.blocks.size) { -1 }
        val idToIndex = project.blocks.withIndex().associate { (idx, blk) -> blk.id to idx }

        val dirSign = if (project.isRtl) -1f else 1f

        for (i in project.blocks.indices) {
            val block = project.blocks[i]
            val raster = rasters[i]

            if (block.linkRelation == LinkRelation.FREE_CANVAS) {
                val explicitParentIdx = block.parentBlockId?.let { idToIndex[it] }
                if (explicitParentIdx != null && explicitParentIdx != i && explicitParentIdx < i) {
                    val pX = baseX[explicitParentIdx]
                    val pY = baseY[explicitParentIdx]
                    val pRot = baseRot[explicitParentIdx]
                    val pRad = pRot * (PI.toFloat() / 180f)
                    val rightX = cos(pRad)
                    val rightY = sin(pRad)
                    val downX = -sin(pRad)
                    val downY = cos(pRad)
                    baseX[i] = pX + rightX * block.manualOffsetX + downX * block.manualOffsetY
                    baseY[i] = pY + rightY * block.manualOffsetX + downY * block.manualOffsetY
                    baseRot[i] = pRot + block.manualRotationDeg
                    localX[i] = block.manualOffsetX
                    localY[i] = block.manualOffsetY
                    localRot[i] = block.manualRotationDeg
                    parentIdxArr[i] = explicitParentIdx
                } else {
                    baseX[i] = block.manualOffsetX
                    baseY[i] = block.manualOffsetY
                    baseRot[i] = block.manualRotationDeg
                    localX[i] = block.manualOffsetX
                    localY[i] = block.manualOffsetY
                    localRot[i] = block.manualRotationDeg
                    parentIdxArr[i] = -1
                }
                continue
            }

            if (i == 0 || block.linkRelation == LinkRelation.ORIGIN) {
                baseX[i] = block.manualOffsetX
                baseY[i] = block.manualOffsetY
                baseRot[i] = block.manualRotationDeg
                localX[i] = block.manualOffsetX
                localY[i] = block.manualOffsetY
                localRot[i] = block.manualRotationDeg
                parentIdxArr[i] = -1
                continue
            }

            val prevIdx = i - 1
            parentIdxArr[i] = prevIdx
            val prevX = baseX[prevIdx]
            val prevY = baseY[prevIdx]
            val prevRot = baseRot[prevIdx]
            val prevRaster = rasters[prevIdx]

            val rad = prevRot * (PI.toFloat() / 180f)
            val rightX = cos(rad)
            val rightY = sin(rad)
            val downX = -sin(rad)
            val downY = cos(rad)
            val gap = block.gapSpacing

            when (block.linkRelation) {
                LinkRelation.ORIGIN, LinkRelation.FREE_CANVAS -> {
                    baseX[i] = block.manualOffsetX
                    baseY[i] = block.manualOffsetY
                    baseRot[i] = block.manualRotationDeg
                    localX[i] = block.manualOffsetX
                    localY[i] = block.manualOffsetY
                    localRot[i] = block.manualRotationDeg
                    parentIdxArr[i] = -1
                }

                LinkRelation.NEXT_TO -> {
                    val dist = (prevRaster.textWidth * 0.5f + raster.textWidth * 0.5f + gap) * dirSign
                    val lx = dist + block.manualOffsetX
                    val ly = block.manualOffsetY
                    baseX[i] = prevX + rightX * lx + downX * ly
                    baseY[i] = prevY + rightY * lx + downY * ly
                    baseRot[i] = prevRot + block.manualRotationDeg
                    localX[i] = lx
                    localY[i] = ly
                    localRot[i] = block.manualRotationDeg
                }

                LinkRelation.BELOW -> {
                    val dist = prevRaster.textHeight * 0.5f + raster.textHeight * 0.5f + gap * 0.65f
                    val lx = block.manualOffsetX
                    val ly = dist + block.manualOffsetY
                    baseX[i] = prevX + rightX * lx + downX * ly
                    baseY[i] = prevY + rightY * lx + downY * ly
                    baseRot[i] = prevRot + block.manualRotationDeg
                    localX[i] = lx
                    localY[i] = ly
                    localRot[i] = block.manualRotationDeg
                }

                LinkRelation.ABOVE -> {
                    val dist = -(prevRaster.textHeight * 0.5f + raster.textHeight * 0.5f + gap * 0.65f)
                    val lx = block.manualOffsetX
                    val ly = dist + block.manualOffsetY
                    baseX[i] = prevX + rightX * lx + downX * ly
                    baseY[i] = prevY + rightY * lx + downY * ly
                    baseRot[i] = prevRot + block.manualRotationDeg
                    localX[i] = lx
                    localY[i] = ly
                    localRot[i] = block.manualRotationDeg
                }

                LinkRelation.ROTATED_90_SIDE -> {
                    val rotDelta = 90f * dirSign + block.manualRotationDeg
                    val newRot = prevRot + rotDelta
                    val lateralDist = (prevRaster.textWidth * 0.5f + raster.textHeight * 0.5f + gap) * dirSign
                    val lx = lateralDist + block.manualOffsetX
                    val ly = block.manualOffsetY
                    baseX[i] = prevX + rightX * lx + downX * ly
                    baseY[i] = prevY + rightY * lx + downY * ly
                    baseRot[i] = newRot
                    localX[i] = lx
                    localY[i] = ly
                    localRot[i] = rotDelta
                }

                LinkRelation.REPLACE_PUSH -> {
                    val lx = block.manualOffsetX
                    val ly = block.manualOffsetY
                    baseX[i] = prevX + rightX * lx + downX * ly
                    baseY[i] = prevY + rightY * lx + downY * ly
                    baseRot[i] = prevRot + block.manualRotationDeg
                    localX[i] = lx
                    localY[i] = ly
                    localRot[i] = block.manualRotationDeg
                }
            }
        }

        // Resolve FREE_CANVAS blocks whose explicit parent appeared after them in list order
        for (i in project.blocks.indices) {
            val block = project.blocks[i]
            if (block.linkRelation == LinkRelation.FREE_CANVAS && block.parentBlockId != null) {
                val explicitParentIdx = idToIndex[block.parentBlockId]
                if (explicitParentIdx != null && explicitParentIdx != i && explicitParentIdx > i) {
                    val pX = baseX[explicitParentIdx]
                    val pY = baseY[explicitParentIdx]
                    val pRot = baseRot[explicitParentIdx]
                    val pRad = pRot * (PI.toFloat() / 180f)
                    val rightX = cos(pRad)
                    val rightY = sin(pRad)
                    val downX = -sin(pRad)
                    val downY = cos(pRad)
                    baseX[i] = pX + rightX * block.manualOffsetX + downX * block.manualOffsetY
                    baseY[i] = pY + rightY * block.manualOffsetX + downY * block.manualOffsetY
                    baseRot[i] = pRot + block.manualRotationDeg
                    localX[i] = block.manualOffsetX
                    localY[i] = block.manualOffsetY
                    localRot[i] = block.manualRotationDeg
                    parentIdxArr[i] = explicitParentIdx
                }
            }
        }

        // Dynamic architectural push impulses
        val pushX = FloatArray(project.blocks.size)
        val pushY = FloatArray(project.blocks.size)
        val pushedOut = FloatArray(project.blocks.size)

        for (i in 1 until project.blocks.size) {
            val child = project.blocks[i]
            if (child.linkRelation == LinkRelation.FREE_CANVAS || child.linkRelation == LinkRelation.ORIGIN) continue
            val prevIdx = i - 1
            val dt = timeSec - child.startTime
            if (dt < 0f) continue

            val prevRad = baseRot[prevIdx] * (PI.toFloat() / 180f)
            val rightX = cos(prevRad)
            val rightY = sin(prevRad)
            val downX = -sin(prevRad)
            val downY = cos(prevRad)

            if (child.linkRelation == LinkRelation.REPLACE_PUSH) {
                val p = EasingFunctions.snappyExpo((dt / 0.44f).coerceIn(0f, 1f))
                val pushDist = (rasters[prevIdx].textWidth + 160f) * -dirSign * p
                pushX[prevIdx] += rightX * pushDist
                pushY[prevIdx] += rightY * pushDist
                pushedOut[prevIdx] = max(pushedOut[prevIdx], p)
            } else if (child.enterAnimation == EnterAnimation.KINETIC_PUSH && dt < 0.65f) {
                val u = (dt / 0.50f).coerceIn(0f, 1f)
                val pulse = sin(u * PI.toFloat()) * (1f - u * 0.65f) * 28f
                when (child.linkRelation) {
                    LinkRelation.NEXT_TO, LinkRelation.ROTATED_90_SIDE -> {
                        pushX[prevIdx] -= rightX * dirSign * pulse
                        pushY[prevIdx] -= rightY * dirSign * pulse
                    }
                    LinkRelation.BELOW -> {
                        pushX[prevIdx] -= downX * pulse
                        pushY[prevIdx] -= downY * pulse
                    }
                    LinkRelation.ABOVE -> {
                        pushX[prevIdx] += downX * pulse
                        pushY[prevIdx] += downY * pulse
                    }
                    else -> Unit
                }
            }
        }

        // Propagate parent motion paths + Follow Delay stagger + Deterministic Spring cleanly
        val followWorldX = FloatArray(project.blocks.size)
        val followWorldY = FloatArray(project.blocks.size)
        val mpLocalXArr = FloatArray(project.blocks.size)
        val mpLocalYArr = FloatArray(project.blocks.size)

        for (i in project.blocks.indices) {
            val block = project.blocks[i]
            val effectiveTime = (timeSec - block.followDelaySec).coerceAtLeast(0f)
            val (mpLocalX, mpLocalY) = evaluateMotionPath(
                block.positionKeyframes, block.easing, effectiveTime, block.customBezier, block.proMotion.spring
            )
            mpLocalXArr[i] = mpLocalX
            mpLocalYArr[i] = mpLocalY

            val rotRad = baseRot[i] * (PI.toFloat() / 180f)
            var worldMpX = mpLocalX * cos(rotRad) - mpLocalY * sin(rotRad)
            var worldMpY = mpLocalX * sin(rotRad) + mpLocalY * cos(rotRad)

            val pIdx = parentIdxArr[i]
            if (pIdx >= 0 && pIdx < i) {
                val parent = project.blocks[pIdx]
                val inheritParent = block.followDelaySec > 0.001f || block.parentBlockId != null
                if (inheritParent) {
                    val delayedParentTime = (timeSec - block.followDelaySec).coerceAtLeast(0f)
                    val (pMpX, pMpY) = evaluateMotionPath(
                        parent.positionKeyframes, parent.easing, delayedParentTime, parent.customBezier, parent.proMotion.spring
                    )
                    val pRad = baseRot[pIdx] * (PI.toFloat() / 180f)
                    worldMpX += (pMpX * cos(pRad) - pMpY * sin(pRad)) + followWorldX[pIdx]
                    worldMpY += (pMpX * sin(pRad) + pMpY * cos(pRad)) + followWorldY[pIdx]
                }
            }
            followWorldX[i] = worldMpX
            followWorldY[i] = worldMpY
        }

        // Real-time Deterministic Auto-Push / Repel Collision based on live bounding boxes
        val liveScales = FloatArray(project.blocks.size) { i ->
            val blk = project.blocks[i]
            val effT = (timeSec - blk.followDelaySec).coerceAtLeast(0f)
            (evaluateScalarTrack(
                blk.scaleKeyframes, blk.easing, effT, 100f, blk.customBezier, blk.proMotion.spring
            ) / 100f).coerceIn(0.05f, 5f)
        }

        for (pass in 0 until 2) {
            for (i in project.blocks.indices) {
                val pusher = project.blocks[i]
                val ap = pusher.proMotion.autoPush
                if (!ap.enabled) continue

                val ageA = timeSec - pusher.startTime
                if (ageA <= 0f) continue
                val enterWeight = EasingFunctions.snappyExpo((ageA / 0.34f).coerceIn(0f, 1f))

                val targetIdx = if (!ap.targetBlockId.isNullOrBlank()) {
                    idToIndex[ap.targetBlockId]
                } else {
                    if (i + 1 < project.blocks.size) i + 1 else if (i - 1 >= 0) i - 1 else null
                } ?: continue
                if (targetIdx == i) continue

                val ax = baseX[i] + followWorldX[i] + pushX[i]
                val ay = baseY[i] + followWorldY[i] + pushY[i]
                val bx = baseX[targetIdx] + followWorldX[targetIdx] + pushX[targetIdx]
                val by = baseY[targetIdx] + followWorldY[targetIdx] + pushY[targetIdx]

                val aRotRad = baseRot[i] * (PI.toFloat() / 180f)
                val bRotRad = baseRot[targetIdx] * (PI.toFloat() / 180f)
                val aRawHw = rasters[i].textWidth * 0.5f * liveScales[i]
                val aRawHh = rasters[i].textHeight * 0.5f * liveScales[i]
                val bRawHw = rasters[targetIdx].textWidth * 0.5f * liveScales[targetIdx]
                val bRawHh = rasters[targetIdx].textHeight * 0.5f * liveScales[targetIdx]

                val aHw = aRawHw * abs(cos(aRotRad)) + aRawHh * abs(sin(aRotRad))
                val aHh = aRawHw * abs(sin(aRotRad)) + aRawHh * abs(cos(aRotRad))
                val bHw = bRawHw * abs(cos(bRotRad)) + bRawHh * abs(sin(bRotRad))
                val bHh = bRawHw * abs(sin(bRotRad)) + bRawHh * abs(cos(bRotRad))

                val pad = ap.paddingPx.coerceIn(0f, 220f)
                val dx = bx - ax
                val dy = by - ay
                val overlapX = (aHw + bHw + pad) - abs(dx)
                val overlapY = (aHh + bHh + pad) - abs(dy)

                if (overlapX > 0f && overlapY > 0f) {
                    val signX = when {
                        abs(dx) > 1f -> if (dx >= 0f) 1f else -1f
                        else -> dirSign
                    }
                    val signY = when {
                        abs(dy) > 1f -> if (dy >= 0f) 1f else -1f
                        else -> 1f
                    }
                    when (ap.axis) {
                        PushAxisMode.X -> {
                            pushX[targetIdx] += signX * overlapX * enterWeight
                        }
                        PushAxisMode.Y -> {
                            pushY[targetIdx] += signY * overlapY * enterWeight
                        }
                        PushAxisMode.BOTH -> {
                            if (overlapX <= overlapY) {
                                pushX[targetIdx] += signX * overlapX * enterWeight
                            } else {
                                pushY[targetIdx] += signY * overlapY * enterWeight
                            }
                        }
                    }
                }
            }
        }

        return project.blocks.indices.map { i ->
            val block = project.blocks[i]
            SolvedBlockTransform(
                block = block,
                index = i,
                parentIndex = parentIdxArr[i],
                raster = rasters[i],
                baseWorldX = baseX[i],
                baseWorldY = baseY[i],
                worldX = baseX[i] + followWorldX[i],
                worldY = baseY[i] + followWorldY[i],
                worldRotationDeg = baseRot[i],
                localOffsetX = localX[i],
                localOffsetY = localY[i],
                localRotationDeg = localRot[i],
                motionPathOffsetX = mpLocalXArr[i],
                motionPathOffsetY = mpLocalYArr[i],
                pushOffsetX = pushX[i],
                pushOffsetY = pushY[i],
                pushedOutProgress = pushedOut[i]
            )
        }
    }

    fun solveCamera(
        project: KineticProject,
        solvedBlocks: List<SolvedBlockTransform>,
        timeSec: Float,
        viewportWidth: Float,
        viewportHeight: Float
    ): CameraState {
        if (solvedBlocks.isEmpty()) {
            return CameraState(0f, 0f, 1f, 0f, 0f, 0f, -1)
        }

        val ordered = solvedBlocks.sortedBy { it.block.startTime }
        var activeIdxInOrdered = 0
        for (i in ordered.indices) {
            if (timeSec >= ordered[i].block.startTime) {
                activeIdxInOrdered = i
            } else {
                break
            }
        }

        val camSettings = project.camera
        val transitionSec = (0.20f + camSettings.smoothness * 0.52f).coerceIn(0.18f, 0.72f)

        fun idealZoomFor(target: SolvedBlockTransform): Float {
            val fitW = (viewportWidth * 0.62f) / max(target.raster.textWidth, 160f)
            val fitH = (viewportHeight * 0.42f) / max(target.raster.textHeight, 90f)
            val baseFit = min(fitW, fitH).coerceIn(0.42f, 2.2f)
            return (baseFit * camSettings.zoomIntensity).coerceIn(0.32f, 3.0f)
        }

        var curX = ordered[0].baseWorldX
        var curY = ordered[0].baseWorldY
        var curZoom = idealZoomFor(ordered[0])
        var curRot = if (camSettings.autoRotateOn90Link) ordered[0].worldRotationDeg else 0f

        for (i in 1 until ordered.size) {
            val target = ordered[i]
            val dt = timeSec - target.block.startTime
            if (dt <= 0f) break

            val rawT = (dt / transitionSec).coerceIn(0f, 1f)
            val eased = if (camSettings.smoothness >= 0.55f) {
                EasingFunctions.snappyExpo(rawT)
            } else {
                EasingFunctions.cinematicQuint(rawT)
            }

            val targetX = if (target.block.linkRelation == LinkRelation.NEXT_TO) {
                val prev = ordered[i - 1]
                EasingFunctions.lerp(prev.baseWorldX, target.baseWorldX, 0.76f)
            } else {
                target.baseWorldX
            }
            val targetY = if (target.block.linkRelation == LinkRelation.NEXT_TO) {
                val prev = ordered[i - 1]
                EasingFunctions.lerp(prev.baseWorldY, target.baseWorldY, 0.76f)
            } else {
                target.baseWorldY
            }

            val targetZoom = idealZoomFor(target)
            val targetRot = if (camSettings.autoRotateOn90Link) target.worldRotationDeg else 0f

            curX = EasingFunctions.lerp(curX, targetX, eased)
            curY = EasingFunctions.lerp(curY, targetY, eased)
            curZoom = EasingFunctions.lerp(curZoom, targetZoom, eased)
            curRot = EasingFunctions.lerpAngleDeg(curRot, targetRot, eased)
        }

        val activeTarget = ordered[activeIdxInOrdered]
        val activeAge = (timeSec - activeTarget.block.startTime).coerceAtLeast(0f)
        val driftZoom = 1f + (activeAge * 0.030f).coerceAtMost(0.10f)
        curZoom *= driftZoom

        // Apply manual Master Camera keyframes (from Camera Moves presets or manual keyframing)
        if (camSettings.keyframes.isNotEmpty()) {
            val camOffset = evaluateCameraKeyframes(camSettings.keyframes, timeSec)
            curX += camOffset.offsetX
            curY += camOffset.offsetY
            curZoom = (curZoom * camOffset.zoomMultiplier).coerceIn(0.25f, 4.5f)
            curRot += camOffset.rotationDeg
        }

        var shakeX = 0f
        var shakeY = 0f
        if (camSettings.impactShake > 0.01f) {
            for (item in solvedBlocks) {
                val b = item.block
                val enterDt = timeSec - b.startTime
                val enterWeight = when (b.enterAnimation) {
                    EnterAnimation.HEAVY_SLAM -> 1.0f
                    EnterAnimation.KINETIC_PUSH -> 0.52f
                    else -> if (b.linkRelation == LinkRelation.REPLACE_PUSH) 0.68f else 0f
                }
                if (enterWeight > 0f && enterDt in 0f..0.38f) {
                    val (sx, sy) = EasingFunctions.impactShakeOffset(
                        dt = enterDt,
                        intensity = camSettings.impactShake * enterWeight,
                        seed = item.index * 17 + 3
                    )
                    shakeX += sx
                    shakeY += sy
                }

                val exitDt = timeSec - b.endTime
                val exitWeight = when (b.breakExitAnimation) {
                    BreakExitAnimation.SHATTER_BREAK -> 1.15f
                    BreakExitAnimation.SLICE_HORIZONTAL,
                    BreakExitAnimation.SLICE_DIAGONAL -> 0.78f
                    else -> 0f
                }
                if (exitWeight > 0f && exitDt in 0f..0.38f) {
                    val (sx, sy) = EasingFunctions.impactShakeOffset(
                        dt = exitDt,
                        intensity = camSettings.impactShake * exitWeight,
                        seed = item.index * 31 + 11
                    )
                    shakeX += sx
                    shakeY += sy
                }
            }
        }

        // Deterministic Master Camera Shake (Impact / Handheld value noise)
        if (camSettings.shake.enabled) {
            val camShake = CinematicFxEngine.evaluateShake(
                config = camSettings.shake,
                easing = EasingType.SMOOTH_DECEL,
                customBezier = null,
                spring = null,
                timeSec = timeSec
            )
            shakeX += camShake.dx
            shakeY += camShake.dy
            curRot += camShake.rotationDeg
        }

        return CameraState(
            x = curX,
            y = curY,
            zoom = curZoom,
            rotationDeg = curRot,
            shakeX = shakeX,
            shakeY = shakeY,
            activeBlockIndex = activeTarget.index
        )
    }
}
