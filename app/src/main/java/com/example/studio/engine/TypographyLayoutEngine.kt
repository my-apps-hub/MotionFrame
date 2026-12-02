package com.example.studio.engine

import com.example.studio.model.AlignAction
import com.example.studio.model.AlignReferenceMode
import com.example.studio.model.AspectRatioPreset
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticProject
import com.example.studio.model.LinkRelation
import com.example.studio.model.StaggerOrder
import com.example.studio.model.TypographyBlueprint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private data class MeasuredBlockBox(
    val block: KineticBlock,
    val solved: SolvedBlockTransform,
    val centerX: Float,
    val centerY: Float,
    val rotationDeg: Float,
    val halfW: Float,
    val halfH: Float
) {
    val left: Float get() = centerX - halfW
    val right: Float get() = centerX + halfW
    val top: Float get() = centerY - halfH
    val bottom: Float get() = centerY + halfH
    val width: Float get() = halfW * 2f
    val height: Float get() = halfH * 2f
}

/**
 * 100% manual Typography Layout Organizer, Align & Distribute Engine, and Multi-Layer Stagger / Beat-Marker Sync.
 * Every operation mutates standard layer transforms (manualOffsetX, manualOffsetY, manualRotationDeg, fontSize,
 * parentBlockId) or real timeline start times & keyframes so the user retains complete manual control and AE .jsx parity.
 */
object TypographyLayoutEngine {

    fun logicalCanvasBounds(aspectRatio: AspectRatioPreset): Pair<Float, Float> = when (aspectRatio) {
        AspectRatioPreset.LANDSCAPE_16_9 -> 920f to 520f
        AspectRatioPreset.PORTRAIT_9_16 -> 540f to 920f
        AspectRatioPreset.SQUARE_1_1 -> 680f to 680f
    }

    fun applyAlignOrDistribute(
        project: KineticProject,
        selectedIds: Set<String>,
        action: AlignAction,
        refMode: AlignReferenceMode,
        gapPx: Float,
        bitmapCache: WordBitmapCache,
        timeSec: Float
    ): Pair<KineticProject, String> {
        val targetIds = resolveTargetIds(project, selectedIds, requireAtLeastTwo = false)
        if (targetIds.isEmpty()) return project to "Select at least one layer"

        val solvedList = LayoutAndCameraSolver.solveBlocks(project, bitmapCache, timeSec)
        val solvedMap = solvedList.associateBy { it.block.id }
        val boxes = project.blocks.filter { it.id in targetIds }.mapNotNull { blk ->
            val s = solvedMap[blk.id] ?: return@mapNotNull null
            measureBox(blk, s)
        }
        if (boxes.isEmpty()) return project to "No layers measured"

        // Match Width / Match Height directly modifies fontSize proportionally
        if (action == AlignAction.MATCH_WIDTH || action == AlignAction.MATCH_HEIGHT) {
            if (boxes.size < 2) return project to "Select 2+ layers to match size"
            val refBox = boxes.first()
            val targetW = refBox.solved.raster.textWidth.coerceAtLeast(40f)
            val targetH = refBox.solved.raster.textHeight.coerceAtLeast(24f)
            val sizeUpdates = mutableMapOf<String, Float>()
            for (b in boxes.drop(1)) {
                val curMeasure = if (action == AlignAction.MATCH_WIDTH) {
                    b.solved.raster.textWidth.coerceAtLeast(20f)
                } else {
                    b.solved.raster.textHeight.coerceAtLeast(16f)
                }
                val ratio = (if (action == AlignAction.MATCH_WIDTH) targetW else targetH) / curMeasure
                sizeUpdates[b.block.id] = (b.block.fontSize * ratio).coerceIn(36f, 210f)
            }
            val updated = project.blocks.map { blk ->
                val ns = sizeUpdates[blk.id]
                if (ns != null) blk.copy(fontSize = ns) else blk
            }
            val label = if (action == AlignAction.MATCH_WIDTH) "Matched width" else "Matched height"
            return project.copy(blocks = updated) to "$label across ${boxes.size} layers"
        }

        // Compute target world center X/Y for each selected layer
        val (canvasW, canvasH) = logicalCanvasBounds(project.aspectRatio)
        val selMinX = boxes.minOf { it.left }
        val selMaxX = boxes.maxOf { it.right }
        val selMinY = boxes.minOf { it.top }
        val selMaxY = boxes.maxOf { it.bottom }

        val refMinX = if (refMode == AlignReferenceMode.CANVAS) -canvasW * 0.5f else selMinX
        val refMaxX = if (refMode == AlignReferenceMode.CANVAS) canvasW * 0.5f else selMaxX
        val refMinY = if (refMode == AlignReferenceMode.CANVAS) -canvasH * 0.5f else selMinY
        val refMaxY = if (refMode == AlignReferenceMode.CANVAS) canvasH * 0.5f else selMaxY
        val refMidX = (refMinX + refMaxX) * 0.5f
        val refMidY = (refMinY + refMaxY) * 0.5f

        val newCenters = mutableMapOf<String, Pair<Float, Float>>()

        when (action) {
            AlignAction.LEFT -> boxes.forEach { newCenters[it.block.id] = (refMinX + it.halfW) to it.centerY }
            AlignAction.CENTER_H -> boxes.forEach { newCenters[it.block.id] = refMidX to it.centerY }
            AlignAction.RIGHT -> boxes.forEach { newCenters[it.block.id] = (refMaxX - it.halfW) to it.centerY }
            AlignAction.TOP -> boxes.forEach { newCenters[it.block.id] = it.centerX to (refMinY + it.halfH) }
            AlignAction.MIDDLE_V -> boxes.forEach { newCenters[it.block.id] = it.centerX to refMidY }
            AlignAction.BOTTOM -> boxes.forEach { newCenters[it.block.id] = it.centerX to (refMaxY - it.halfH) }

            AlignAction.DISTRIBUTE_H -> {
                if (boxes.size < 2) return project to "Select 2+ layers to distribute"
                val ordered = if (project.isRtl) boxes.sortedByDescending { it.centerX } else boxes.sortedBy { it.centerX }
                val totalW = ordered.sumOf { it.width.toDouble() }.toFloat() + gapPx * (ordered.size - 1)
                if (project.isRtl) {
                    var cursorRight = refMidX + totalW * 0.5f
                    for (b in ordered) {
                        val cx = cursorRight - b.halfW
                        newCenters[b.block.id] = cx to b.centerY
                        cursorRight -= (b.width + gapPx)
                    }
                } else {
                    var cursorLeft = refMidX - totalW * 0.5f
                    for (b in ordered) {
                        val cx = cursorLeft + b.halfW
                        newCenters[b.block.id] = cx to b.centerY
                        cursorLeft += (b.width + gapPx)
                    }
                }
            }

            AlignAction.DISTRIBUTE_V -> {
                if (boxes.size < 2) return project to "Select 2+ layers to distribute"
                val ordered = boxes.sortedBy { it.centerY }
                val totalH = ordered.sumOf { it.height.toDouble() }.toFloat() + gapPx * (ordered.size - 1)
                var cursorTop = refMidY - totalH * 0.5f
                for (b in ordered) {
                    val cy = cursorTop + b.halfH
                    newCenters[b.block.id] = b.centerX to cy
                    cursorTop += (b.height + gapPx)
                }
            }

            AlignAction.MATCH_WIDTH, AlignAction.MATCH_HEIGHT -> Unit
        }

        // Convert every affected block to explicit FREE_CANVAS world coordinates so non-selected linked blocks stay intact
        val boxMap = boxes.associateBy { it.block.id }
        val updatedBlocks = project.blocks.map { blk ->
            val targetPos = newCenters[blk.id]
            val measured = boxMap[blk.id]
            if (targetPos != null && measured != null) {
                blk.copy(
                    linkRelation = LinkRelation.FREE_CANVAS,
                    parentBlockId = null,
                    manualOffsetX = targetPos.first,
                    manualOffsetY = targetPos.second,
                    manualRotationDeg = measured.rotationDeg
                )
            } else blk
        }

        val scopeLabel = if (refMode == AlignReferenceMode.CANVAS) "Canvas" else "Selection"
        return project.copy(blocks = updatedBlocks) to "${action.label} ($scopeLabel)"
    }

    fun applyLayoutBlueprint(
        project: KineticProject,
        selectedIds: Set<String>,
        blueprint: TypographyBlueprint,
        gapPx: Float,
        lockupAngleDeg: Float,
        autoParentToHero: Boolean,
        bitmapCache: WordBitmapCache,
        timeSec: Float
    ): Pair<KineticProject, String> {
        val targetIds = resolveTargetIds(project, selectedIds, requireAtLeastTwo = true)
        val targets = project.blocks.filter { it.id in targetIds }
        if (targets.size < 2) {
            return project to "Add or select 2+ text layers for layout blueprints"
        }

        val solvedMap = LayoutAndCameraSolver.solveBlocks(project, bitmapCache, timeSec).associateBy { it.block.id }
        val anchorSolved = solvedMap[targets.first().id]
        val anchorX = anchorSolved?.baseWorldX ?: 0f
        val anchorY = anchorSolved?.baseWorldY ?: 0f
        val isRtl = project.isRtl
        val dirSign = if (isRtl) -1f else 1f
        val (canvasW, _) = logicalCanvasBounds(project.aspectRatio)

        val updates = mutableMapOf<String, KineticBlock>()

        when (blueprint) {
            TypographyBlueprint.JUSTIFIED_POSTER -> {
                // Measure every row at a reference font size (100px) and scale each row so ALL rows match targetWidth
                val targetWidth = (canvasW * 0.70f).coerceIn(360f, 680f)
                val scaledRows = targets.map { blk ->
                    val probe = blk.copy(fontSize = 100f)
                    val probeRaster = bitmapCache.getOrRender(probe, isRtl, blk.trackingEnd)
                    val ratio = targetWidth / probeRaster.textWidth.coerceAtLeast(48f)
                    val fittedSize = (100f * ratio).coerceIn(38f, 200f)
                    val fittedBlock = blk.copy(fontSize = fittedSize)
                    val finalRaster = bitmapCache.getOrRender(fittedBlock, isRtl, blk.trackingEnd)
                    fittedBlock to finalRaster
                }

                val effectiveGap = gapPx.coerceIn(4f, 90f)
                val totalH = scaledRows.sumOf { it.second.textHeight.toDouble() }.toFloat() +
                    effectiveGap * (scaledRows.size - 1)
                var cursorY = anchorY - totalH * 0.5f

                for ((fittedBlock, raster) in scaledRows) {
                    val cy = cursorY + raster.textHeight * 0.5f
                    updates[fittedBlock.id] = fittedBlock.copy(
                        linkRelation = LinkRelation.FREE_CANVAS,
                        parentBlockId = null,
                        manualOffsetX = anchorX,
                        manualOffsetY = cy,
                        manualRotationDeg = 0f
                    )
                    cursorY += raster.textHeight + effectiveGap
                }
            }

            TypographyBlueprint.KINETIC_90_LOCKUP -> {
                val hero = targets.first()
                val heroSized = hero.copy(fontSize = hero.fontSize.coerceAtLeast(108f))
                val heroRaster = bitmapCache.getOrRender(heroSized, isRtl, heroSized.trackingEnd)

                updates[hero.id] = heroSized.copy(
                    linkRelation = LinkRelation.FREE_CANVAS,
                    parentBlockId = null,
                    manualOffsetX = anchorX,
                    manualOffsetY = anchorY,
                    manualRotationDeg = 0f
                )

                val sideGap = gapPx.coerceIn(8f, 100f)
                val rotAngle = if (lockupAngleDeg >= 0f) 90f else -90f
                var lateralCursor = heroRaster.textWidth * 0.5f + sideGap

                for (sec in targets.drop(1)) {
                    // Auto-fit rotated secondary word's length nicely against hero height
                    val secProbe = bitmapCache.getOrRender(sec.copy(fontSize = 80f), isRtl, sec.trackingEnd)
                    val desiredLen = (heroRaster.textHeight * 1.15f).coerceIn(90f, 360f)
                    val fittedSize = (80f * (desiredLen / secProbe.textWidth.coerceAtLeast(40f))).coerceIn(44f, 88f)
                    val secSized = sec.copy(fontSize = fittedSize)
                    val secRaster = bitmapCache.getOrRender(secSized, isRtl, secSized.trackingEnd)

                    // Because it is rotated ±90°, its horizontal thickness on canvas equals secRaster.textHeight
                    val relX = (lateralCursor + secRaster.textHeight * 0.5f) * dirSign
                    val relY = 0f
                    lateralCursor += secRaster.textHeight + sideGap * 0.7f

                    updates[sec.id] = secSized.copy(
                        linkRelation = LinkRelation.FREE_CANVAS,
                        parentBlockId = if (autoParentToHero) hero.id else null,
                        manualOffsetX = if (autoParentToHero) relX else anchorX + relX,
                        manualOffsetY = if (autoParentToHero) relY else anchorY + relY,
                        manualRotationDeg = rotAngle
                    )
                }
            }

            TypographyBlueprint.EDITORIAL_MAGAZINE -> {
                val hero = targets.first()
                val heroSized = hero.copy(fontSize = max(hero.fontSize, 130f).coerceAtMost(185f))
                val heroRaster = bitmapCache.getOrRender(heroSized, isRtl, heroSized.trackingEnd)
                val padY = gapPx.coerceIn(8f, 64f)

                updates[hero.id] = heroSized.copy(
                    linkRelation = LinkRelation.FREE_CANVAS,
                    parentBlockId = null,
                    manualOffsetX = anchorX,
                    manualOffsetY = anchorY,
                    manualRotationDeg = 0f
                )

                val secondaries = targets.drop(1)
                secondaries.forEachIndexed { idx, sec ->
                    val secSize = (heroSized.fontSize * 0.44f).coerceIn(44f, 74f)
                    val secSized = sec.copy(fontSize = secSize)
                    val secRaster = bitmapCache.getOrRender(secSized, isRtl, secSized.trackingEnd)

                    val isTop = idx % 2 == 0
                    val tier = idx / 2
                    val alignStart = (idx % 4 == 0) || (idx % 4 == 3)
                    val startSide = if (isRtl) 1f else -1f
                    val edgeSign = if (alignStart) startSide else -startSide
                    val x = anchorX + edgeSign * (heroRaster.textWidth * 0.5f - secRaster.textWidth * 0.5f)
                    val yOffset = heroRaster.textHeight * 0.5f + secRaster.textHeight * 0.5f + padY +
                        tier * (secRaster.textHeight + padY * 0.6f)
                    val y = if (isTop) anchorY - yOffset else anchorY + yOffset

                    updates[sec.id] = secSized.copy(
                        linkRelation = LinkRelation.FREE_CANVAS,
                        parentBlockId = null,
                        manualOffsetX = x,
                        manualOffsetY = y,
                        manualRotationDeg = 0f
                    )
                }
            }

            TypographyBlueprint.DIAGONAL_STAIRCASE -> {
                val stepGapY = gapPx.coerceIn(8f, 80f)
                val stepShiftX = (74f + gapPx * 0.9f) * dirSign
                val rasters = targets.map { bitmapCache.getOrRender(it, isRtl, it.trackingEnd) }
                val totalH = rasters.sumOf { it.textHeight.toDouble() }.toFloat() + stepGapY * (targets.size - 1)
                val totalStepX = stepShiftX * (targets.size - 1)
                var curY = anchorY - totalH * 0.5f
                var curX = anchorX - totalStepX * 0.5f

                targets.forEachIndexed { idx, blk ->
                    val r = rasters[idx]
                    val cy = curY + r.textHeight * 0.5f
                    updates[blk.id] = blk.copy(
                        linkRelation = LinkRelation.FREE_CANVAS,
                        parentBlockId = null,
                        manualOffsetX = curX,
                        manualOffsetY = cy,
                        manualRotationDeg = 0f
                    )
                    curY += r.textHeight + stepGapY
                    curX += stepShiftX
                }
            }

            TypographyBlueprint.CLEAN_HORIZONTAL_ROW -> {
                val rowGap = gapPx.coerceIn(6f, 120f)
                val rasters = targets.map { bitmapCache.getOrRender(it, isRtl, it.trackingEnd) }
                val totalW = rasters.sumOf { it.textWidth.toDouble() }.toFloat() + rowGap * (targets.size - 1)
                var cursorX = if (isRtl) anchorX + totalW * 0.5f else anchorX - totalW * 0.5f

                targets.forEachIndexed { idx, blk ->
                    val r = rasters[idx]
                    val cx = if (isRtl) cursorX - r.textWidth * 0.5f else cursorX + r.textWidth * 0.5f
                    updates[blk.id] = blk.copy(
                        linkRelation = LinkRelation.FREE_CANVAS,
                        parentBlockId = null,
                        manualOffsetX = cx,
                        manualOffsetY = anchorY,
                        manualRotationDeg = 0f
                    )
                    cursorX += (r.textWidth + rowGap) * dirSign
                }
            }
        }

        val updatedBlocks = project.blocks.map { updates[it.id] ?: it }
        val parentTag = if (blueprint == TypographyBlueprint.KINETIC_90_LOCKUP && autoParentToHero) " (Parented)" else ""
        return project.copy(blocks = updatedBlocks) to "Applied ${blueprint.label}$parentTag to ${targets.size} layers"
    }

    fun applyStagger(
        project: KineticProject,
        selectedIds: Set<String>,
        offsetFrames: Int,
        order: StaggerOrder
    ): Pair<KineticProject, String> {
        val targetIds = resolveTargetIds(project, selectedIds, requireAtLeastTwo = true)
        val targets = project.blocks.filter { it.id in targetIds }
        if (targets.size < 2) return project to "Select 2+ layers to stagger"

        val fps = project.exportSettings.fps.coerceIn(24, 60)
        val stepSec = offsetFrames.coerceIn(1, 180) / fps.toFloat()
        val baseStart = targets.minOf { it.startTime }

        val ranks: List<Int> = when (order) {
            StaggerOrder.FORWARD -> targets.indices.toList()
            StaggerOrder.REVERSE -> targets.indices.map { targets.lastIndex - it }
            StaggerOrder.CENTER_OUT -> {
                val mid = (targets.size - 1) * 0.5f
                val sortedByDist = targets.indices.sortedBy { abs(it - mid) }
                val rankArr = IntArray(targets.size)
                sortedByDist.forEachIndexed { r, originalIdx -> rankArr[originalIdx] = r }
                rankArr.toList()
            }
        }

        val shiftedById = mutableMapOf<String, KineticBlock>()
        targets.forEachIndexed { idx, blk ->
            val newStart = (baseStart + ranks[idx] * stepSec).coerceAtLeast(0f)
            val delta = newStart - blk.startTime
            shiftedById[blk.id] = shiftBlockAndAllKeyframes(blk, delta)
        }

        val updatedBlocks = project.blocks.map { shiftedById[it.id] ?: it }
        return project.copy(blocks = updatedBlocks) to
            "Staggered ${targets.size} layers by ${offsetFrames}f (${order.label})"
    }

    fun snapSelectedToBeatMarkers(
        project: KineticProject,
        selectedIds: Set<String>,
        playheadSec: Float
    ): Pair<KineticProject, String> {
        if (project.markers.isEmpty()) {
            return project to "Drop golden Beat Markers (M) on timeline first"
        }
        val targetIds = resolveTargetIds(project, selectedIds, requireAtLeastTwo = false)
        val targets = project.blocks.filter { it.id in targetIds }
        if (targets.isEmpty()) return project to "Select layers to snap"

        val sortedMarkers = project.markers.sortedBy { it.timeSec }
        val startIdx = sortedMarkers.indexOfFirst { it.timeSec >= playheadSec - 0.04f }
            .takeIf { it >= 0 } ?: 0
        val availableMarkers = sortedMarkers.drop(startIdx)
        if (availableMarkers.isEmpty()) return project to "No markers available"

        val shiftedById = mutableMapOf<String, KineticBlock>()
        var snappedCount = 0
        targets.forEachIndexed { idx, blk ->
            val marker = availableMarkers.getOrNull(idx) ?: return@forEachIndexed
            val delta = marker.timeSec - blk.startTime
            shiftedById[blk.id] = shiftBlockAndAllKeyframes(blk, delta)
            snappedCount++
        }

        val updatedBlocks = project.blocks.map { shiftedById[it.id] ?: it }
        return project.copy(blocks = updatedBlocks) to
            "Snapped $snappedCount layer${if (snappedCount == 1) "" else "s"} to Beat Markers"
    }

    fun shiftBlockAndAllKeyframes(block: KineticBlock, deltaSec: Float): KineticBlock {
        if (abs(deltaSec) < 0.0005f) return block
        fun shiftT(t: Float): Float = (t + deltaSec).coerceAtLeast(0f)
        return block.copy(
            startTime = shiftT(block.startTime),
            positionKeyframes = block.positionKeyframes.map { it.copy(timeSec = shiftT(it.timeSec)) },
            scaleKeyframes = block.scaleKeyframes.map { it.copy(timeSec = shiftT(it.timeSec)) },
            rotationKeyframes = block.rotationKeyframes.map { it.copy(timeSec = shiftT(it.timeSec)) },
            opacityKeyframes = block.opacityKeyframes.map { it.copy(timeSec = shiftT(it.timeSec)) },
            trackingKeyframes = block.trackingKeyframes.map { it.copy(timeSec = shiftT(it.timeSec)) },
            maskKeyframes = block.maskKeyframes.map { it.copy(timeSec = shiftT(it.timeSec)) },
            style = block.style.copy(
                gradientAngleKeyframes = block.style.gradientAngleKeyframes.map { it.copy(timeSec = shiftT(it.timeSec)) },
                gradientOffsetKeyframes = block.style.gradientOffsetKeyframes.map { it.copy(timeSec = shiftT(it.timeSec)) },
                badgeWipeKeyframes = block.style.badgeWipeKeyframes.map { it.copy(timeSec = shiftT(it.timeSec)) }
            ),
            destructionFx = block.destructionFx.shiftKeyframes(deltaSec),
            proMotion = block.proMotion.shiftKeyframes(deltaSec),
            cinematicFx = block.cinematicFx.shiftKeyframes(deltaSec)
        )
    }

    private fun resolveTargetIds(
        project: KineticProject,
        selectedIds: Set<String>,
        requireAtLeastTwo: Boolean
    ): Set<String> {
        val valid = selectedIds.filter { id -> project.blocks.any { it.id == id } }.toSet()
        if (valid.size >= 2) return valid
        if (requireAtLeastTwo && project.blocks.size >= 2) {
            return project.blocks.map { it.id }.toSet()
        }
        return valid.ifEmpty { project.blocks.firstOrNull()?.let { setOf(it.id) } ?: emptySet() }
    }

    private fun measureBox(block: KineticBlock, solved: SolvedBlockTransform): MeasuredBlockBox {
        val hw = solved.raster.textWidth * 0.5f
        val hh = solved.raster.textHeight * 0.5f
        val rad = solved.worldRotationDeg * (PI.toFloat() / 180f)
        val c = abs(cos(rad))
        val s = abs(sin(rad))
        return MeasuredBlockBox(
            block = block,
            solved = solved,
            centerX = solved.baseWorldX,
            centerY = solved.baseWorldY,
            rotationDeg = solved.worldRotationDeg,
            halfW = hw * c + hh * s,
            halfH = hw * s + hh * c
        )
    }
}
