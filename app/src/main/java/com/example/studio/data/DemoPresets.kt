package com.example.studio.data

import com.example.studio.model.AspectRatioPreset
import com.example.studio.model.BackgroundMode
import com.example.studio.model.BreakExitAnimation
import com.example.studio.model.CameraSettings
import com.example.studio.model.EasingType
import com.example.studio.model.EnterAnimation
import com.example.studio.model.ExportFormat
import com.example.studio.model.ExportResolution
import com.example.studio.model.ExportSettings
import com.example.studio.model.KineticBlock
import com.example.studio.model.KineticFont
import com.example.studio.model.KineticProject
import com.example.studio.model.LinkRelation
import com.example.studio.model.MaskKeyframe
import com.example.studio.model.MatteMode
import com.example.studio.model.MotionBlurSamples
import com.example.studio.model.MotionPathKeyframe
import com.example.studio.model.ShapeLayer
import com.example.studio.model.ShapeLayerType
import com.example.studio.model.TimelineMarker
import com.example.studio.model.containsArabic
import java.util.UUID

object DemoPresets {

    fun arabicShowcase(): KineticProject {
        val defaultShapeMatte = ShapeLayer(
            id = "shape_matte_1",
            name = "Angled Reveal Matte",
            type = ShapeLayerType.ANGLED_BAR,
            visibleAsLayer = false,
            colorHex = 0xFF00E5FF.toInt(),
            keyframes = listOf(
                MaskKeyframe(id = "sm_1", timeSec = 0f, x = 0f, y = 0f, width = 520f, height = 220f, rotationDeg = -8f)
            )
        )

        val blocks = listOf(
            KineticBlock(
                id = "ar_1",
                text = "اصنع",
                colorHex = 0xFFFFFFFF.toInt(),
                font = KineticFont.CAIRO,
                fontSize = 114f,
                fontWeight = 900,
                enterAnimation = EnterAnimation.HEAVY_SLAM,
                breakExitAnimation = BreakExitAnimation.NONE,
                linkRelation = LinkRelation.ORIGIN,
                startTime = 0.0f,
                duration = 2.65f,
                easing = EasingType.HEAVY_SLAM,
                gapSpacing = 32f,
                hasGlow = false
            ),
            KineticBlock(
                id = "ar_2",
                text = "الفرق",
                colorHex = 0xFF00E5FF.toInt(),
                font = KineticFont.CAIRO,
                fontSize = 118f,
                fontWeight = 900,
                enterAnimation = EnterAnimation.KINETIC_PUSH,
                breakExitAnimation = BreakExitAnimation.SLICE_DIAGONAL,
                linkRelation = LinkRelation.NEXT_TO,
                startTime = 0.72f,
                duration = 1.65f,
                easing = EasingType.SNAPPY_EXPO,
                gapSpacing = 34f,
                hasGlow = true,
                // Curved spatial motion path with draggable Bezier handles!
                positionKeyframes = listOf(
                    MotionPathKeyframe(
                        id = "mp_ar2_0",
                        timeSec = 0.72f,
                        offsetX = -150f,
                        offsetY = -95f,
                        handleInX = -50f,
                        handleInY = 0f,
                        handleOutX = 65f,
                        handleOutY = -65f
                    ),
                    MotionPathKeyframe(
                        id = "mp_ar2_1",
                        timeSec = 1.24f,
                        offsetX = 0f,
                        offsetY = 0f,
                        handleInX = -80f,
                        handleInY = -30f,
                        handleOutX = 60f,
                        handleOutY = 0f
                    )
                )
            ),
            KineticBlock(
                id = "ar_3",
                text = "حرّك",
                colorHex = 0xFFFFB300.toInt(),
                font = KineticFont.ALEXANDRIA,
                fontSize = 104f,
                fontWeight = 800,
                enterAnimation = EnterAnimation.MASK_REVEAL_UP,
                breakExitAnimation = BreakExitAnimation.NONE,
                linkRelation = LinkRelation.BELOW,
                startTime = 1.60f,
                duration = 2.40f,
                easing = EasingType.CINEMATIC_QUINT,
                gapSpacing = 28f,
                hasGlow = false,
                // Interactive angled Clip / Reveal Mask Box with keyframes!
                matteMode = MatteMode.MASK_BOX_ADD,
                maskKeyframes = listOf(
                    MaskKeyframe(id = "mk_ar3_0", timeSec = 1.60f, x = 0f, y = 110f, width = 360f, height = 160f, rotationDeg = -6f),
                    MaskKeyframe(id = "mk_ar3_1", timeSec = 2.10f, x = 0f, y = 0f, width = 420f, height = 180f, rotationDeg = 0f)
                )
            ),
            KineticBlock(
                id = "ar_4",
                text = "أفكارك",
                colorHex = 0xFFFF5252.toInt(),
                font = KineticFont.TAJAWAL,
                fontSize = 116f,
                fontWeight = 900,
                enterAnimation = EnterAnimation.MASK_REVEAL_LEFT,
                breakExitAnimation = BreakExitAnimation.SHATTER_BREAK,
                linkRelation = LinkRelation.ROTATED_90_SIDE,
                startTime = 2.50f,
                duration = 1.55f,
                easing = EasingType.SNAPPY_EXPO,
                gapSpacing = 36f,
                hasGlow = true
            ),
            KineticBlock(
                id = "ar_5",
                text = "بقوة",
                colorHex = 0xFFF2F5FA.toInt(),
                font = KineticFont.ALEXANDRIA,
                fontSize = 108f,
                fontWeight = 800,
                enterAnimation = EnterAnimation.MASK_REVEAL_DOWN,
                breakExitAnimation = BreakExitAnimation.PUSH_OUT,
                linkRelation = LinkRelation.BELOW,
                startTime = 3.65f,
                duration = 1.20f,
                easing = EasingType.SMOOTH_DECEL,
                gapSpacing = 30f,
                hasGlow = false
            ),
            KineticBlock(
                id = "ar_6",
                text = "الإبداع",
                colorHex = 0xFF00E676.toInt(),
                font = KineticFont.CAIRO,
                fontSize = 128f,
                fontWeight = 900,
                enterAnimation = EnterAnimation.HEAVY_SLAM,
                breakExitAnimation = BreakExitAnimation.SLICE_HORIZONTAL,
                linkRelation = LinkRelation.REPLACE_PUSH,
                startTime = 4.60f,
                duration = 1.45f,
                easing = EasingType.HEAVY_SLAM,
                gapSpacing = 28f,
                hasGlow = true
            )
        )
        return KineticProject(
            id = "preset_arabic",
            name = "Arabic_Kinetic_Reel",
            isRtl = true,
            scriptText = "اصنع الفرق حرّك أفكارك بقوة الإبداع",
            blocks = blocks,
            shapeLayers = listOf(defaultShapeMatte),
            markers = listOf(
                TimelineMarker(id = "m_1", timeSec = 0.72f, label = "Beat 1"),
                TimelineMarker(id = "m_2", timeSec = 1.60f, label = "Mask Reveal"),
                TimelineMarker(id = "m_3", timeSec = 2.50f, label = "90° Swing"),
                TimelineMarker(id = "m_4", timeSec = 4.60f, label = "Drop")
            ),
            aspectRatio = AspectRatioPreset.LANDSCAPE_16_9,
            backgroundMode = BackgroundMode.DARK_STUDIO,
            camera = CameraSettings(
                smoothness = 0.72f,
                zoomIntensity = 1.08f,
                impactShake = 0.56f,
                autoRotateOn90Link = true,
                showSafeGuides = true
            ),
            exportSettings = ExportSettings(
                resolution = ExportResolution.FULL_HD_1080P,
                fps = 60,
                format = ExportFormat.PNG_ALPHA_ZIP,
                motionBlur = MotionBlurSamples.SAMPLES_4X
            )
        )
    }

    fun englishShowcase(): KineticProject {
        val defaultShapeMatte = ShapeLayer(
            id = "shape_matte_en_1",
            name = "Slash Reveal Bar",
            type = ShapeLayerType.ANGLED_BAR,
            visibleAsLayer = false,
            colorHex = 0xFF00E5FF.toInt(),
            keyframes = listOf(
                MaskKeyframe(id = "sme_1", timeSec = 0f, x = 0f, y = 0f, width = 540f, height = 220f, rotationDeg = -10f)
            )
        )

        val blocks = listOf(
            KineticBlock(
                id = "en_1",
                text = "CRAFT",
                colorHex = 0xFFFFFFFF.toInt(),
                font = KineticFont.MONTSERRAT,
                fontSize = 110f,
                fontWeight = 900,
                enterAnimation = EnterAnimation.MASK_REVEAL_UP,
                breakExitAnimation = BreakExitAnimation.NONE,
                linkRelation = LinkRelation.ORIGIN,
                startTime = 0.0f,
                duration = 2.65f,
                easing = EasingType.CINEMATIC_QUINT,
                gapSpacing = 30f,
                hasGlow = false,
                trackingStart = 0.34f,
                trackingEnd = 0.02f
            ),
            KineticBlock(
                id = "en_2",
                text = "MOTION",
                colorHex = 0xFF00E5FF.toInt(),
                font = KineticFont.MONTSERRAT,
                fontSize = 114f,
                fontWeight = 900,
                enterAnimation = EnterAnimation.KINETIC_PUSH,
                breakExitAnimation = BreakExitAnimation.SLICE_DIAGONAL,
                linkRelation = LinkRelation.NEXT_TO,
                startTime = 0.70f,
                duration = 1.58f,
                easing = EasingType.SNAPPY_EXPO,
                gapSpacing = 32f,
                hasGlow = true,
                trackingStart = 0.24f,
                trackingEnd = 0.0f,
                positionKeyframes = listOf(
                    MotionPathKeyframe(
                        id = "mp_en2_0",
                        timeSec = 0.70f,
                        offsetX = 160f,
                        offsetY = -105f,
                        handleInX = -55f,
                        handleInY = 0f,
                        handleOutX = -65f,
                        handleOutY = -65f
                    ),
                    MotionPathKeyframe(
                        id = "mp_en2_1",
                        timeSec = 1.24f,
                        offsetX = 0f,
                        offsetY = 0f,
                        handleInX = 85f,
                        handleInY = -30f,
                        handleOutX = 60f,
                        handleOutY = 0f
                    )
                )
            ),
            KineticBlock(
                id = "en_3",
                text = "BREAK",
                colorHex = 0xFFFF5252.toInt(),
                font = KineticFont.MONTSERRAT,
                fontSize = 122f,
                fontWeight = 900,
                enterAnimation = EnterAnimation.HEAVY_SLAM,
                breakExitAnimation = BreakExitAnimation.SHATTER_BREAK,
                linkRelation = LinkRelation.BELOW,
                startTime = 1.55f,
                duration = 1.48f,
                easing = EasingType.HEAVY_SLAM,
                gapSpacing = 28f,
                hasGlow = true,
                trackingStart = 0.18f,
                trackingEnd = 0.0f
            ),
            KineticBlock(
                id = "en_4",
                text = "LIMITS",
                colorHex = 0xFFFFB300.toInt(),
                font = KineticFont.MONTSERRAT,
                fontSize = 112f,
                fontWeight = 800,
                enterAnimation = EnterAnimation.MASK_REVEAL_RIGHT,
                breakExitAnimation = BreakExitAnimation.NONE,
                linkRelation = LinkRelation.ROTATED_90_SIDE,
                startTime = 2.72f,
                duration = 2.15f,
                easing = EasingType.SNAPPY_EXPO,
                gapSpacing = 36f,
                hasGlow = false,
                trackingStart = 0.30f,
                trackingEnd = 0.04f,
                matteMode = MatteMode.MASK_BOX_ADD,
                maskKeyframes = listOf(
                    MaskKeyframe(id = "mk_en4_0", timeSec = 2.72f, x = -140f, y = 0f, width = 340f, height = 170f, rotationDeg = -10f),
                    MaskKeyframe(id = "mk_en4_1", timeSec = 3.22f, x = 0f, y = 0f, width = 460f, height = 190f, rotationDeg = 0f)
                )
            ),
            KineticBlock(
                id = "en_5",
                text = "DESIGN",
                colorHex = 0xFFF2F5FA.toInt(),
                font = KineticFont.MONTSERRAT,
                fontSize = 104f,
                fontWeight = 800,
                enterAnimation = EnterAnimation.MASK_REVEAL_DOWN,
                breakExitAnimation = BreakExitAnimation.PUSH_OUT,
                linkRelation = LinkRelation.BELOW,
                startTime = 3.68f,
                duration = 1.15f,
                easing = EasingType.SMOOTH_DECEL,
                gapSpacing = 28f,
                hasGlow = false,
                trackingStart = 0.26f,
                trackingEnd = 0.02f
            ),
            KineticBlock(
                id = "en_6",
                text = "BOLD.",
                colorHex = 0xFFB388FF.toInt(),
                font = KineticFont.MONTSERRAT,
                fontSize = 132f,
                fontWeight = 900,
                enterAnimation = EnterAnimation.HEAVY_SLAM,
                breakExitAnimation = BreakExitAnimation.SLICE_HORIZONTAL,
                linkRelation = LinkRelation.REPLACE_PUSH,
                startTime = 4.60f,
                duration = 1.45f,
                easing = EasingType.HEAVY_SLAM,
                gapSpacing = 28f,
                hasGlow = true,
                trackingStart = 0.36f,
                trackingEnd = 0.0f
            )
        )
        return KineticProject(
            id = "preset_english",
            name = "English_Kinetic_Opener",
            isRtl = false,
            scriptText = "CRAFT MOTION BREAK LIMITS DESIGN BOLD.",
            blocks = blocks,
            shapeLayers = listOf(defaultShapeMatte),
            markers = listOf(
                TimelineMarker(id = "me_1", timeSec = 0.70f, label = "Arc In"),
                TimelineMarker(id = "me_2", timeSec = 1.55f, label = "Slam"),
                TimelineMarker(id = "me_3", timeSec = 2.72f, label = "90° Matte"),
                TimelineMarker(id = "me_4", timeSec = 4.60f, label = "Hit")
            ),
            aspectRatio = AspectRatioPreset.LANDSCAPE_16_9,
            backgroundMode = BackgroundMode.DARK_STUDIO,
            camera = CameraSettings(
                smoothness = 0.72f,
                zoomIntensity = 1.06f,
                impactShake = 0.52f,
                autoRotateOn90Link = true,
                showSafeGuides = true
            ),
            exportSettings = ExportSettings(
                resolution = ExportResolution.FULL_HD_1080P,
                fps = 60,
                format = ExportFormat.PNG_ALPHA_ZIP,
                motionBlur = MotionBlurSamples.SAMPLES_4X
            )
        )
    }

    fun splitScriptIntoBlocks(
        script: String,
        byPhrases: Boolean,
        preferredFont: KineticFont? = null
    ): Pair<Boolean, List<KineticBlock>> {
        val trimmed = script.trim()
        val isRtl = containsArabic(trimmed)
        val rawTokens = if (byPhrases) {
            trimmed
                .split(Regex("[\\n•|،,.!?]+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty {
                    trimmed.split(Regex("\\s+")).chunked(2).map { it.joinToString(" ") }
                }
        } else {
            trimmed.split(Regex("\\s+")).filter { it.isNotEmpty() }
        }

        val tokens = if (rawTokens.isEmpty()) listOf(if (isRtl) "إبداع" else "KINETIC") else rawTokens
        val palette = listOf(
            0xFFFFFFFF.toInt(),
            0xFF00E5FF.toInt(),
            0xFFFFB300.toInt(),
            0xFFFF5252.toInt(),
            0xFF00E676.toInt(),
            0xFFB388FF.toInt()
        )
        val links = listOf(
            LinkRelation.NEXT_TO,
            LinkRelation.BELOW,
            LinkRelation.ROTATED_90_SIDE,
            LinkRelation.NEXT_TO,
            LinkRelation.REPLACE_PUSH
        )
        val enters = listOf(
            EnterAnimation.MASK_REVEAL_UP,
            EnterAnimation.KINETIC_PUSH,
            EnterAnimation.HEAVY_SLAM,
            EnterAnimation.MASK_REVEAL_RIGHT,
            EnterAnimation.MASK_REVEAL_DOWN
        )
        val breaks = listOf(
            BreakExitAnimation.NONE,
            BreakExitAnimation.SLICE_DIAGONAL,
            BreakExitAnimation.SHATTER_BREAK,
            BreakExitAnimation.NONE,
            BreakExitAnimation.SLICE_HORIZONTAL
        )
        val easings = listOf(
            EasingType.SNAPPY_EXPO,
            EasingType.CINEMATIC_QUINT,
            EasingType.HEAVY_SLAM,
            EasingType.SMOOTH_DECEL
        )

        val defaultFont = preferredFont ?: if (isRtl) KineticFont.CAIRO else KineticFont.MONTSERRAT
        val blocks = tokens.mapIndexed { index, token ->
            val link = if (index == 0) LinkRelation.ORIGIN else links[(index - 1) % links.size]
            val enter = enters[index % enters.size]
            val exit = if (index == tokens.lastIndex) {
                BreakExitAnimation.SHATTER_BREAK
            } else {
                breaks[index % breaks.size]
            }
            val tokenHasArabic = containsArabic(token)
            KineticBlock(
                id = "blk_${UUID.randomUUID().toString().take(8)}",
                text = token,
                colorHex = palette[index % palette.size],
                font = defaultFont,
                fontSize = if (token.length > 9) 88f else 108f,
                fontWeight = if (index % 2 == 0) 900 else 800,
                enterAnimation = enter,
                breakExitAnimation = exit,
                linkRelation = link,
                startTime = index * 0.85f,
                duration = 1.65f,
                easing = easings[index % easings.size],
                gapSpacing = 30f,
                hasGlow = index % 2 == 1,
                trackingStart = if (tokenHasArabic) 0f else 0.24f,
                trackingEnd = if (tokenHasArabic) 0f else 0.02f
            )
        }
        return isRtl to blocks
    }
}
