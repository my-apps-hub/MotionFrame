package com.example.studio.engine

import com.example.studio.model.CameraKeyframe
import com.example.studio.model.EasingType
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticProject
import com.example.studio.model.MaskKeyframe
import com.example.studio.model.MatteMode
import com.example.studio.model.MotionDirection
import com.example.studio.model.MotionPathKeyframe
import com.example.studio.model.MotionPresetCategory
import com.example.studio.model.ScalarKeyframe
import com.example.studio.model.containsArabic
import java.util.UUID
import kotlin.math.abs

enum class MotionPresetId(
    val title: String,
    val subtitle: String,
    val category: MotionPresetCategory,
    val tracksBadge: String
) {
    // Entrance (6)
    MASK_SLIDE_REVEAL(
        "Mask Slide Reveal",
        "Auto-creates Clip Mask + snappy slide keyframes",
        MotionPresetCategory.ENTRANCE,
        "MASK + P"
    ),
    HEAVY_SLAM(
        "Heavy Slam",
        "Fast 215%→100% scale impact + crisp decel",
        MotionPresetCategory.ENTRANCE,
        "S + T"
    ),
    WHIP_PAN_IN(
        "Whip Pan In",
        "High-velocity spatial Bezier entrance",
        MotionPresetCategory.ENTRANCE,
        "P + T"
    ),
    TRACKING_EXPAND_REVEAL(
        "Tracking Expand",
        "Smooth tracking + opacity reveal (AR-safe)",
        MotionPresetCategory.ENTRANCE,
        "TRK + T"
    ),
    ELASTIC_SNAP_POP(
        "Elastic Snap Pop",
        "Controlled 108% overshoot snap curve",
        MotionPresetCategory.ENTRANCE,
        "S + T"
    ),
    TILT_AND_SLIDE(
        "Tilt & Slide",
        "Angled spatial entrance with rotation settle",
        MotionPresetCategory.ENTRANCE,
        "P + R + T"
    ),

    // Emphasis (3)
    HIGHLIGHT_BAR_WIPE(
        "Highlight Bar Wipe",
        "Animates Highlight Badge wipe width 0→100%",
        MotionPresetCategory.EMPHASIS,
        "BADGE"
    ),
    FOCUS_SCALE_PULSE(
        "Focus Scale Pulse",
        "Clean cinematic 100%→114%→100% emphasis",
        MotionPresetCategory.EMPHASIS,
        "S"
    ),
    MICRO_DRIFT_FLOAT(
        "Micro Drift Float",
        "Subtle directional spatial glide drift",
        MotionPresetCategory.EMPHASIS,
        "P"
    ),

    // Exit (2)
    WHIP_PAN_OUT(
        "Whip Pan Out",
        "Sharp Bezier directional exit at layer end",
        MotionPresetCategory.EXIT,
        "P + T"
    ),
    MASK_SLIDE_HIDE(
        "Mask Slide Hide",
        "Slides text cleanly behind clip mask at end",
        MotionPresetCategory.EXIT,
        "MASK + P + T"
    ),

    // Camera Moves (3) — writes real keyframes onto Master Camera / Null
    CAMERA_PUNCH_ZOOM(
        "Camera Punch Zoom",
        "Master Camera 1.00x→1.24x→1.04x impact",
        MotionPresetCategory.CAMERA,
        "CAM ZOOM"
    ),
    CAMERA_SMOOTH_DRIFT(
        "Camera Smooth Drift",
        "Directional Master Camera glide + slow push",
        MotionPresetCategory.CAMERA,
        "CAM POS + Z"
    ),
    CAMERA_WHIP_ROTATE(
        "Camera Whip Rotate",
        "Master Camera ±12° whip tilt & settle",
        MotionPresetCategory.CAMERA,
        "CAM ROT + Z"
    )
}

/**
 * Editable Motion Presets Engine:
 * Every preset writes real, editable keyframes (Position, Scale, Rotation, Opacity, Mask, Tracking, Badge Wipe,
 * or Master Camera Keyframes) and real Cubic-Bezier curves directly onto the timeline without wiping unrelated keys.
 */
object MotionPresetsEngine {

    fun applyPreset(
        project: KineticProject,
        targetBlockIds: Set<String>,
        preset: MotionPresetId,
        durationFrames: Int,
        direction: MotionDirection,
        playheadSec: Float,
        bitmapCache: WordBitmapCache
    ): Pair<KineticProject, String> {
        val fps = project.exportSettings.fps.coerceIn(24, 60)
        val durSec = (durationFrames.coerceIn(4, 180) / fps.toFloat()).coerceAtLeast(0.10f)

        // Master Camera presets write real CameraKeyframes onto project.camera.keyframes
        if (preset.category == MotionPresetCategory.CAMERA) {
            val t0 = playheadSec.coerceAtLeast(0f)
            val tMid = t0 + durSec * 0.42f
            val tEnd = t0 + durSec
            val (dx, dy) = dirVector(direction)
            val rotSign = if (direction == MotionDirection.LEFT || direction == MotionDirection.UP) -1f else 1f

            val newCamKeys = when (preset) {
                MotionPresetId.CAMERA_PUNCH_ZOOM -> listOf(
                    CameraKeyframe(uid("cam"), t0, 0f, 0f, 1.00f, 0f, EasingType.HEAVY_SLAM),
                    CameraKeyframe(uid("cam"), tMid, 0f, 0f, 1.24f, 0f, EasingType.HEAVY_SLAM),
                    CameraKeyframe(uid("cam"), tEnd, 0f, 0f, 1.04f, 0f, EasingType.CINEMATIC_QUINT)
                )

                MotionPresetId.CAMERA_SMOOTH_DRIFT -> listOf(
                    CameraKeyframe(uid("cam"), t0, 0f, 0f, 1.00f, 0f, EasingType.SMOOTH_DECEL),
                    CameraKeyframe(uid("cam"), tEnd, dx * 95f, dy * 75f, 1.10f, 0f, EasingType.SMOOTH_DECEL)
                )

                MotionPresetId.CAMERA_WHIP_ROTATE -> listOf(
                    CameraKeyframe(uid("cam"), t0, 0f, 0f, 1.00f, 0f, EasingType.WHIP_PEAK),
                    CameraKeyframe(uid("cam"), tMid, dx * 40f, dy * 30f, 1.12f, 12f * rotSign, EasingType.WHIP_PEAK),
                    CameraKeyframe(uid("cam"), tEnd, 0f, 0f, 1.00f, 0f, EasingType.SNAPPY_EXPO)
                )

                else -> emptyList()
            }

            val mergedCam = mergeCameraKeyframes(project.camera.keyframes, newCamKeys, t0, tEnd)
            val nextProj = project.copy(camera = project.camera.copy(keyframes = mergedCam))
            return nextProj to "Wrote ${newCamKeys.size} Master Camera keys (${preset.title})"
        }

        val validIds = targetBlockIds.filter { id -> project.blocks.any { it.id == id } }.toSet()
            .ifEmpty { project.blocks.firstOrNull()?.let { setOf(it.id) } ?: emptySet() }
        if (validIds.isEmpty()) return project to "Select a layer first"

        val (dirX, dirY) = dirVector(direction)

        val updatedBlocks = project.blocks.map { block ->
            if (block.id !in validIds) return@map block
            val raster = bitmapCache.getOrRender(block, project.isRtl, block.trackingEnd)
            val isExit = preset.category == MotionPresetCategory.EXIT
            val t0 = if (isExit) {
                (block.endTime - durSec).coerceAtLeast(block.startTime)
            } else {
                playheadSec.coerceAtLeast(0f)
            }
            val t1 = t0 + durSec
            val tMid = t0 + durSec * 0.56f

            // Ensure layer is visible during entrance if user applies before block.startTime
            val adjustedStart = if (preset.category == MotionPresetCategory.ENTRANCE && t0 < block.startTime) {
                t0
            } else block.startTime

            when (preset) {
                MotionPresetId.MASK_SLIDE_REVEAL -> {
                    val maskW = (raster.textWidth + 76f).coerceAtLeast(180f)
                    val maskH = (raster.textHeight + 48f).coerceAtLeast(96f)
                    val slideX = -dirX * (raster.textWidth + 90f)
                    val slideY = -dirY * (raster.textHeight + 70f)
                    val pKeys = listOf(
                        MotionPathKeyframe(uid("mp"), t0, slideX, slideY, -40f, 0f, -slideX * 0.35f, -slideY * 0.35f),
                        MotionPathKeyframe(uid("mp"), t1, 0f, 0f, slideX * 0.25f, slideY * 0.25f, 40f, 0f)
                    )
                    val mKeys = listOf(
                        MaskKeyframe(uid("mk"), t0, 0f, 0f, maskW, maskH, 0f),
                        MaskKeyframe(uid("mk"), t1, 0f, 0f, maskW, maskH, 0f)
                    )
                    block.copy(
                        startTime = adjustedStart,
                        easing = EasingType.SNAPPY_EXPO,
                        customBezier = null,
                        matteMode = MatteMode.MASK_BOX_ADD,
                        maskKeyframes = mergeMaskKeyframes(block.maskKeyframes, mKeys, t0, t1),
                        positionKeyframes = mergePositionKeyframes(block.positionKeyframes, pKeys, t0, t1)
                    )
                }

                MotionPresetId.HEAVY_SLAM -> {
                    val sKeys = listOf(
                        ScalarKeyframe(uid("sc"), t0, 215f),
                        ScalarKeyframe(uid("sc"), t1, 100f)
                    )
                    val oKeys = listOf(
                        ScalarKeyframe(uid("op"), t0, 0f),
                        ScalarKeyframe(uid("op"), t0 + durSec * 0.32f, 100f)
                    )
                    block.copy(
                        startTime = adjustedStart,
                        easing = EasingType.HEAVY_SLAM,
                        customBezier = null,
                        scaleKeyframes = mergeScalarKeyframes(block.scaleKeyframes, sKeys, t0, t1),
                        opacityKeyframes = mergeScalarKeyframes(block.opacityKeyframes, oKeys, t0, t0 + durSec * 0.32f)
                    )
                }

                MotionPresetId.WHIP_PAN_IN -> {
                    val distX = -dirX * (raster.textWidth * 0.9f + 280f)
                    val distY = -dirY * (raster.textHeight * 1.4f + 220f)
                    val pKeys = listOf(
                        MotionPathKeyframe(uid("mp"), t0, distX, distY, 0f, 0f, -distX * 0.55f, -distY * 0.55f),
                        MotionPathKeyframe(uid("mp"), t1, 0f, 0f, distX * 0.14f, distY * 0.14f, 0f, 0f)
                    )
                    val oKeys = listOf(
                        ScalarKeyframe(uid("op"), t0, 0f),
                        ScalarKeyframe(uid("op"), t0 + durSec * 0.35f, 100f)
                    )
                    block.copy(
                        startTime = adjustedStart,
                        easing = EasingType.WHIP_PEAK,
                        customBezier = null,
                        positionKeyframes = mergePositionKeyframes(block.positionKeyframes, pKeys, t0, t1),
                        opacityKeyframes = mergeScalarKeyframes(block.opacityKeyframes, oKeys, t0, t0 + durSec * 0.35f)
                    )
                }

                MotionPresetId.TRACKING_EXPAND_REVEAL -> {
                    val isArabic = containsArabic(block.text)
                    val oKeys = listOf(
                        ScalarKeyframe(uid("op"), t0, 0f),
                        ScalarKeyframe(uid("op"), t1, 100f)
                    )
                    if (isArabic) {
                        // Arabic-safe: never break Arabic cursive ligatures with tracking; use smooth scale + opacity reveal
                        val sKeys = listOf(
                            ScalarKeyframe(uid("sc"), t0, 88f),
                            ScalarKeyframe(uid("sc"), t1, 100f)
                        )
                        block.copy(
                            startTime = adjustedStart,
                            easing = EasingType.CINEMATIC_QUINT,
                            customBezier = null,
                            scaleKeyframes = mergeScalarKeyframes(block.scaleKeyframes, sKeys, t0, t1),
                            opacityKeyframes = mergeScalarKeyframes(block.opacityKeyframes, oKeys, t0, t1)
                        )
                    } else {
                        val trkKeys = listOf(
                            ScalarKeyframe(uid("trk"), t0, 0.38f),
                            ScalarKeyframe(uid("trk"), t1, 0.02f)
                        )
                        block.copy(
                            startTime = adjustedStart,
                            easing = EasingType.CINEMATIC_QUINT,
                            customBezier = null,
                            trackingKeyframes = mergeScalarKeyframes(block.trackingKeyframes, trkKeys, t0, t1),
                            opacityKeyframes = mergeScalarKeyframes(block.opacityKeyframes, oKeys, t0, t1)
                        )
                    }
                }

                MotionPresetId.ELASTIC_SNAP_POP -> {
                    val sKeys = listOf(
                        ScalarKeyframe(uid("sc"), t0, 62f),
                        ScalarKeyframe(uid("sc"), tMid, 108f),
                        ScalarKeyframe(uid("sc"), t1, 100f)
                    )
                    val oKeys = listOf(
                        ScalarKeyframe(uid("op"), t0, 0f),
                        ScalarKeyframe(uid("op"), t0 + durSec * 0.28f, 100f)
                    )
                    block.copy(
                        startTime = adjustedStart,
                        easing = EasingType.ELASTIC_SNAP,
                        customBezier = null,
                        scaleKeyframes = mergeScalarKeyframes(block.scaleKeyframes, sKeys, t0, t1),
                        opacityKeyframes = mergeScalarKeyframes(block.opacityKeyframes, oKeys, t0, t0 + durSec * 0.28f)
                    )
                }

                MotionPresetId.TILT_AND_SLIDE -> {
                    val tiltDeg = if (direction == MotionDirection.LEFT || direction == MotionDirection.UP) -14f else 14f
                    val slideX = -dirX * 140f
                    val slideY = -dirY * 110f
                    val pKeys = listOf(
                        MotionPathKeyframe(uid("mp"), t0, slideX, slideY, -35f, 0f, -slideX * 0.3f, -slideY * 0.3f),
                        MotionPathKeyframe(uid("mp"), t1, 0f, 0f, slideX * 0.2f, slideY * 0.2f, 35f, 0f)
                    )
                    val rKeys = listOf(
                        ScalarKeyframe(uid("rt"), t0, tiltDeg),
                        ScalarKeyframe(uid("rt"), t1, 0f)
                    )
                    val oKeys = listOf(
                        ScalarKeyframe(uid("op"), t0, 0f),
                        ScalarKeyframe(uid("op"), t0 + durSec * 0.4f, 100f)
                    )
                    block.copy(
                        startTime = adjustedStart,
                        easing = EasingType.CINEMATIC_QUINT,
                        customBezier = null,
                        positionKeyframes = mergePositionKeyframes(block.positionKeyframes, pKeys, t0, t1),
                        rotationKeyframes = mergeScalarKeyframes(block.rotationKeyframes, rKeys, t0, t1),
                        opacityKeyframes = mergeScalarKeyframes(block.opacityKeyframes, oKeys, t0, t0 + durSec * 0.4f)
                    )
                }

                MotionPresetId.HIGHLIGHT_BAR_WIPE -> {
                    val bKeys = listOf(
                        ScalarKeyframe(uid("bw"), t0, 0f),
                        ScalarKeyframe(uid("bw"), t1, 1f)
                    )
                    block.copy(
                        easing = EasingType.SNAPPY_EXPO,
                        customBezier = null,
                        style = block.style.copy(
                            badgeEnabled = true,
                            badgeWipeWidth = 1f,
                            badgeWipeKeyframes = mergeScalarKeyframes(block.style.badgeWipeKeyframes, bKeys, t0, t1)
                        )
                    )
                }

                MotionPresetId.FOCUS_SCALE_PULSE -> {
                    val sKeys = listOf(
                        ScalarKeyframe(uid("sc"), t0, 100f),
                        ScalarKeyframe(uid("sc"), t0 + durSec * 0.45f, 114f),
                        ScalarKeyframe(uid("sc"), t1, 100f)
                    )
                    block.copy(
                        easing = EasingType.CINEMATIC_QUINT,
                        customBezier = null,
                        scaleKeyframes = mergeScalarKeyframes(block.scaleKeyframes, sKeys, t0, t1)
                    )
                }

                MotionPresetId.MICRO_DRIFT_FLOAT -> {
                    val pKeys = listOf(
                        MotionPathKeyframe(uid("mp"), t0, 0f, 0f, -30f, 0f, dirX * 22f, dirY * 22f),
                        MotionPathKeyframe(uid("mp"), t1, dirX * 48f, dirY * 36f, -dirX * 18f, -dirY * 18f, 30f, 0f)
                    )
                    block.copy(
                        easing = EasingType.SMOOTH_DECEL,
                        customBezier = null,
                        positionKeyframes = mergePositionKeyframes(block.positionKeyframes, pKeys, t0, t1)
                    )
                }

                MotionPresetId.WHIP_PAN_OUT -> {
                    val distX = dirX * (raster.textWidth * 0.9f + 280f)
                    val distY = dirY * (raster.textHeight * 1.4f + 220f)
                    val pKeys = listOf(
                        MotionPathKeyframe(uid("mp"), t0, 0f, 0f, 0f, 0f, distX * 0.16f, distY * 0.16f),
                        MotionPathKeyframe(uid("mp"), t1, distX, distY, -distX * 0.55f, -distY * 0.55f, 0f, 0f)
                    )
                    val oKeys = listOf(
                        ScalarKeyframe(uid("op"), t0 + durSec * 0.45f, 100f),
                        ScalarKeyframe(uid("op"), t1, 0f)
                    )
                    block.copy(
                        easing = EasingType.WHIP_PEAK,
                        customBezier = null,
                        positionKeyframes = mergePositionKeyframes(block.positionKeyframes, pKeys, t0, t1),
                        opacityKeyframes = mergeScalarKeyframes(block.opacityKeyframes, oKeys, t0 + durSec * 0.45f, t1)
                    )
                }

                MotionPresetId.MASK_SLIDE_HIDE -> {
                    val maskW = (raster.textWidth + 76f).coerceAtLeast(180f)
                    val maskH = (raster.textHeight + 48f).coerceAtLeast(96f)
                    val slideX = dirX * (raster.textWidth + 96f)
                    val slideY = dirY * (raster.textHeight + 76f)
                    val pKeys = listOf(
                        MotionPathKeyframe(uid("mp"), t0, 0f, 0f, -35f, 0f, slideX * 0.25f, slideY * 0.25f),
                        MotionPathKeyframe(uid("mp"), t1, slideX, slideY, -slideX * 0.35f, -slideY * 0.35f, 35f, 0f)
                    )
                    val mKeys = listOf(
                        MaskKeyframe(uid("mk"), t0, 0f, 0f, maskW, maskH, 0f),
                        MaskKeyframe(uid("mk"), t1, 0f, 0f, maskW, maskH, 0f)
                    )
                    val oKeys = listOf(
                        ScalarKeyframe(uid("op"), t0 + durSec * 0.65f, 100f),
                        ScalarKeyframe(uid("op"), t1, 0f)
                    )
                    block.copy(
                        easing = EasingType.SNAPPY_EXPO,
                        customBezier = null,
                        matteMode = MatteMode.MASK_BOX_ADD,
                        maskKeyframes = mergeMaskKeyframes(block.maskKeyframes, mKeys, t0, t1),
                        positionKeyframes = mergePositionKeyframes(block.positionKeyframes, pKeys, t0, t1),
                        opacityKeyframes = mergeScalarKeyframes(block.opacityKeyframes, oKeys, t0 + durSec * 0.65f, t1)
                    )
                }

                MotionPresetId.CAMERA_PUNCH_ZOOM,
                MotionPresetId.CAMERA_SMOOTH_DRIFT,
                MotionPresetId.CAMERA_WHIP_ROTATE -> block
            }
        }

        val count = validIds.size
        return project.copy(blocks = updatedBlocks) to
            "Wrote ${preset.title} (${durationFrames}f ${direction.shortArrow}) to $count layer${if (count == 1) "" else "s"}"
    }

    private fun dirVector(direction: MotionDirection): Pair<Float, Float> = when (direction) {
        MotionDirection.UP -> 0f to -1f
        MotionDirection.DOWN -> 0f to 1f
        MotionDirection.LEFT -> -1f to 0f
        MotionDirection.RIGHT -> 1f to 0f
    }

    private fun mergeScalarKeyframes(
        existing: List<ScalarKeyframe>,
        incoming: List<ScalarKeyframe>,
        winStart: Float,
        winEnd: Float
    ): List<ScalarKeyframe> {
        val kept = existing.filter { it.timeSec < winStart - 0.025f || it.timeSec > winEnd + 0.025f }
        return (kept + incoming).sortedBy { it.timeSec }
    }

    private fun mergePositionKeyframes(
        existing: List<MotionPathKeyframe>,
        incoming: List<MotionPathKeyframe>,
        winStart: Float,
        winEnd: Float
    ): List<MotionPathKeyframe> {
        val kept = existing.filter { it.timeSec < winStart - 0.025f || it.timeSec > winEnd + 0.025f }
        return (kept + incoming).sortedBy { it.timeSec }
    }

    private fun mergeMaskKeyframes(
        existing: List<MaskKeyframe>,
        incoming: List<MaskKeyframe>,
        winStart: Float,
        winEnd: Float
    ): List<MaskKeyframe> {
        val kept = existing.filter { it.timeSec < winStart - 0.025f || it.timeSec > winEnd + 0.025f }
        return (kept + incoming).sortedBy { it.timeSec }
    }

    private fun mergeCameraKeyframes(
        existing: List<CameraKeyframe>,
        incoming: List<CameraKeyframe>,
        winStart: Float,
        winEnd: Float
    ): List<CameraKeyframe> {
        val kept = existing.filter { it.timeSec < winStart - 0.025f || it.timeSec > winEnd + 0.025f }
        return (kept + incoming).sortedBy { it.timeSec }
    }

    private fun uid(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(6)}"

    fun mergePastedScalar(existing: List<ScalarKeyframe>, incoming: List<ScalarKeyframe>): List<ScalarKeyframe> {
        val out = existing.toMutableList()
        for (k in incoming) {
            out.removeAll { abs(it.timeSec - k.timeSec) < 0.03f }
            out.add(k.copy(id = uid("pk")))
        }
        return out.sortedBy { it.timeSec }
    }

    fun mergePastedMotion(existing: List<MotionPathKeyframe>, incoming: List<MotionPathKeyframe>): List<MotionPathKeyframe> {
        val out = existing.toMutableList()
        for (k in incoming) {
            out.removeAll { abs(it.timeSec - k.timeSec) < 0.03f }
            out.add(k.copy(id = uid("pmp")))
        }
        return out.sortedBy { it.timeSec }
    }

    fun mergePastedMask(existing: List<MaskKeyframe>, incoming: List<MaskKeyframe>): List<MaskKeyframe> {
        val out = existing.toMutableList()
        for (k in incoming) {
            out.removeAll { abs(it.timeSec - k.timeSec) < 0.03f }
            out.add(k.copy(id = uid("pmk")))
        }
        return out.sortedBy { it.timeSec }
    }
}
