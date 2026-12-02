package com.example.studio.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.studio.model.BackgroundMode
import com.example.studio.model.ExportBackgroundOverride
import com.example.studio.model.ExportFormat
import com.example.studio.model.ExportState
import com.example.studio.model.KineticProject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.min

/**
 * Offline studio-grade exporter supporting:
 * 1) Memory-safe numbered RGBA PNG Sequence (.zip: frame_00001.png ...) at 720p / 1080p / 4K UHD @ 30/60fps
 *    with strip-tiled 4K Multi-Sample Motion Blur (Off / 4x / 8x over 180-degree shutter), Work Area range, and live ETA.
 * 2) Fast Preview MP4 (H.264) with uploaded audio track mixed/muxed directly into the video stream.
 */
class VideoExporter(
    private val context: Context,
    private val bitmapCache: WordBitmapCache,
    private val stageRenderer: StageBackgroundRenderer
) {
    suspend fun export(
        project: KineticProject,
        onProgress: (ExportState.Exporting) -> Unit
    ): ExportState = withContext(Dispatchers.Default) {
        val (width, height) = project.aspectRatio.dimensionsFor(project.exportSettings.resolution)
        val fps = project.exportSettings.fps.coerceIn(24, 60)
        val (rangeStartSec, rangeEndSec) = project.resolvedExportRange()
        val exportDurationSec = (rangeEndSec - rangeStartSec).coerceAtLeast(0.25f)
        val totalFrames = ceil(exportDurationSec * fps).toInt().coerceAtLeast(1)
        val samples = project.exportSettings.motionBlur.sampleCount

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }

        try {
            if (project.exportSettings.format == ExportFormat.PNG_ALPHA_ZIP) {
                exportAlphaPngSequenceZip(
                    project = project,
                    width = width,
                    height = height,
                    fps = fps,
                    rangeStartSec = rangeStartSec,
                    samples = samples,
                    totalFrames = totalFrames,
                    outFile = File(exportsDir, "MotionFrame_Sequence.zip"),
                    onProgress = onProgress
                )
            } else {
                exportFastPreviewWithAudio(
                    project = project,
                    width = width,
                    height = height,
                    fps = fps,
                    rangeStartSec = rangeStartSec,
                    rangeEndSec = rangeEndSec,
                    samples = samples,
                    totalFrames = totalFrames,
                    outFile = File(exportsDir, "MotionFrame_Preview.mp4"),
                    onProgress = onProgress
                )
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: OutOfMemoryError) {
            ExportState.Failed("Device memory limit reached at ${width}x${height}. Try 1080p or 4x shutter blur.")
        } catch (e: Exception) {
            ExportState.Failed(e.message ?: "Export failed on this device.")
        }
    }

    /**
     * Memory-safe strip-tiled Multi-Sample Motion Blur accumulator (180-degree shutter).
     * Automatically tiles 4K frames into horizontal strips so offscreen buffers stay tiny
     * (~16 MB even at 3840x2160 8x Motion Blur) while producing exact premultiplied-alpha averages.
     */
    private class TiledMotionBlurAccumulator(
        val width: Int,
        val height: Int,
        val sampleCount: Int
    ) {
        private val stripCount = if (sampleCount > 1 && width.toLong() * height.toLong() > 2_500_000L) 4 else 1
        private val maxStripH = ceil(height.toFloat() / stripCount).toInt()

        val outputBitmap: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        private val outputCanvas = if (sampleCount <= 1) Canvas(outputBitmap) else null

        private val stripBitmap: Bitmap? = if (sampleCount > 1) {
            Bitmap.createBitmap(width, maxStripH, Bitmap.Config.ARGB_8888)
        } else null
        private val stripCanvas: Canvas? = stripBitmap?.let { Canvas(it) }

        private val stripPixelCount = width * maxStripH
        private val rowPixels = if (sampleCount > 1) IntArray(width) else null
        private val sumA = if (sampleCount > 1) ShortArray(stripPixelCount) else null
        private val sumR = if (sampleCount > 1) ShortArray(stripPixelCount) else null
        private val sumG = if (sampleCount > 1) ShortArray(stripPixelCount) else null
        private val sumB = if (sampleCount > 1) ShortArray(stripPixelCount) else null

        fun renderFrame(
            renderer: KineticCanvasRenderer,
            project: KineticProject,
            frameTimeSec: Float,
            fps: Int
        ): Bitmap {
            if (sampleCount <= 1) {
                val c = outputCanvas!!
                c.drawColor(0, PorterDuff.Mode.CLEAR)
                renderer.renderFrame(
                    canvas = c,
                    width = width.toFloat(),
                    height = height.toFloat(),
                    project = project,
                    timeSec = frameTimeSec,
                    isPreview = false
                )
                return outputBitmap
            }

            val sBmp = stripBitmap!!
            val sCanvas = stripCanvas!!
            val sA = sumA!!
            val sR = sumR!!
            val sG = sumG!!
            val sB = sumB!!
            val row = rowPixels!!

            val shutterSpan = 0.5f / fps.toFloat()

            for (stripIdx in 0 until stripCount) {
                val stripTop = stripIdx * maxStripH
                val stripH = min(maxStripH, height - stripTop)
                if (stripH <= 0) break

                val activePixels = width * stripH
                sA.fill(0, 0, activePixels)
                sR.fill(0, 0, activePixels)
                sG.fill(0, 0, activePixels)
                sB.fill(0, 0, activePixels)

                for (s in 0 until sampleCount) {
                    val frac = (s + 0.5f) / sampleCount.toFloat() - 0.5f
                    val subTime = (frameTimeSec + frac * shutterSpan).coerceAtLeast(0f)

                    sCanvas.drawColor(0, PorterDuff.Mode.CLEAR)
                    sCanvas.save()
                    sCanvas.translate(0f, -stripTop.toFloat())
                    renderer.renderFrame(
                        canvas = sCanvas,
                        width = width.toFloat(),
                        height = height.toFloat(),
                        project = project,
                        timeSec = subTime,
                        isPreview = false
                    )
                    sCanvas.restore()

                    var baseIdx = 0
                    for (y in 0 until stripH) {
                        sBmp.getPixels(row, 0, width, 0, y, width, 1)
                        for (x in 0 until width) {
                            val px = row[x]
                            val a = (px ushr 24) and 0xFF
                            if (a != 0) {
                                val idx = baseIdx + x
                                sA[idx] = (sA[idx].toInt() + a).toShort()
                                val r = (px ushr 16) and 0xFF
                                val g = (px ushr 8) and 0xFF
                                val b = px and 0xFF
                                if (a == 255) {
                                    sR[idx] = (sR[idx].toInt() + r).toShort()
                                    sG[idx] = (sG[idx].toInt() + g).toShort()
                                    sB[idx] = (sB[idx].toInt() + b).toShort()
                                } else {
                                    sR[idx] = (sR[idx].toInt() + (r * a + 127) / 255).toShort()
                                    sG[idx] = (sG[idx].toInt() + (g * a + 127) / 255).toShort()
                                    sB[idx] = (sB[idx].toInt() + (b * a + 127) / 255).toShort()
                                }
                            }
                        }
                        baseIdx += width
                    }
                }

                // Write averaged strip directly into outputBitmap
                var baseIdx = 0
                for (y in 0 until stripH) {
                    for (x in 0 until width) {
                        val idx = baseIdx + x
                        val totalA = sA[idx].toInt()
                        if (totalA == 0) {
                            row[x] = 0
                        } else {
                            val outA = (totalA / sampleCount).coerceIn(0, 255)
                            val outR = ((sR[idx].toInt() * 255) / totalA).coerceIn(0, 255)
                            val outG = ((sG[idx].toInt() * 255) / totalA).coerceIn(0, 255)
                            val outB = ((sB[idx].toInt() * 255) / totalA).coerceIn(0, 255)
                            row[x] = (outA shl 24) or (outR shl 16) or (outG shl 8) or outB
                        }
                    }
                    outputBitmap.setPixels(row, 0, width, 0, stripTop + y, width, 1)
                    baseIdx += width
                }
            }

            return outputBitmap
        }

        fun recycle() {
            if (stripBitmap != null && !stripBitmap.isRecycled) {
                stripBitmap.recycle()
            }
            if (!outputBitmap.isRecycled) {
                outputBitmap.recycle()
            }
        }
    }

    private suspend fun exportAlphaPngSequenceZip(
        project: KineticProject,
        width: Int,
        height: Int,
        fps: Int,
        rangeStartSec: Float,
        samples: Int,
        totalFrames: Int,
        outFile: File,
        onProgress: (ExportState.Exporting) -> Unit
    ): ExportState {
        val renderer = KineticCanvasRenderer(bitmapCache, stageRenderer)
        val accumulator = TiledMotionBlurAccumulator(width, height, samples)
        val blurText = if (samples > 1) "${samples}x Shutter Blur" else "Sharp Shutter"
        val startMs = SystemClock.elapsedRealtime()

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                for (frame in 0 until totalFrames) {
                    currentCoroutineContext().ensureActive()
                    val timeSec = rangeStartSec + frame.toFloat() / fps.toFloat()

                    val finalFrame = accumulator.renderFrame(
                        renderer = renderer,
                        project = project,
                        frameTimeSec = timeSec,
                        fps = fps
                    )

                    val entryName = String.format(Locale.US, "frame_%05d.png", frame + 1)
                    zos.putNextEntry(ZipEntry(entryName))
                    finalFrame.compress(Bitmap.CompressFormat.PNG, 100, zos)
                    zos.closeEntry()

                    val elapsedSec = (SystemClock.elapsedRealtime() - startMs) / 1000f
                    val done = frame + 1
                    val eta = if (done >= 2) (elapsedSec / done) * (totalFrames - done) else null

                    onProgress(
                        ExportState.Exporting(
                            currentFrame = done,
                            totalFrames = totalFrames,
                            statusLabel = "PNG Seq ${width}x${height} · $blurText",
                            etaSeconds = eta
                        )
                    )
                }
            }
        } finally {
            accumulator.recycle()
            renderer.releasePools()
        }

        val savedDownloads = saveFileToDownloads(outFile, "application/zip")
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val sizeKb = (outFile.length() / 1024L).coerceAtLeast(1L)

        return ExportState.Completed(
            fileName = outFile.name,
            displayLocation = if (savedDownloads) "Saved to Downloads/MotionFrame" else "PNG Sequence ZIP ready",
            shareUri = shareUri,
            mimeType = "application/zip",
            fileSizeKb = sizeKb,
            badge = if (project.exportSettings.backgroundOverride == ExportBackgroundOverride.TRANSPARENT_ALPHA ||
                (project.exportSettings.backgroundOverride == ExportBackgroundOverride.USE_STAGE && project.backgroundMode == BackgroundMode.TRANSPARENT_ALPHA)
            ) "ALPHA PNG SEQ" else "PNG SEQ ZIP"
        )
    }

    private suspend fun exportFastPreviewWithAudio(
        project: KineticProject,
        width: Int,
        height: Int,
        fps: Int,
        rangeStartSec: Float,
        rangeEndSec: Float,
        samples: Int,
        totalFrames: Int,
        outFile: File,
        onProgress: (ExportState.Exporting) -> Unit
    ): ExportState {
        val encW = (width / 16) * 16
        val encH = (height / 16) * 16
        val bitrate = when {
            encW >= 2160 || encH >= 2160 -> 26_000_000
            encW >= 1080 && encH >= 1080 -> 14_000_000
            else -> 8_500_000
        }

        val audioTrackData = project.audioTrack
        val shouldTryAudioMux = project.exportSettings.includeAudioInPreview &&
            audioTrackData != null && !audioTrackData.isMuted

        // First render video cleanly to temp file (or directly to outFile if no audio)
        val videoOnlyFile = if (shouldTryAudioMux) {
            File(outFile.parentFile, "tmp_vid_${outFile.name}")
        } else {
            outFile
        }

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, encW, encH).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
            setInteger(MediaFormat.KEY_FRAME_RATE, fps)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        val muxer = MediaMuxer(videoOnlyFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        var muxerStarted = false
        var trackIndex = -1
        val bufferInfo = MediaCodec.BufferInfo()
        val renderer = KineticCanvasRenderer(bitmapCache, stageRenderer)
        val copyPaint = Paint(Paint.FILTER_BITMAP_FLAG)

        val renderProject = when {
            project.exportSettings.backgroundOverride == ExportBackgroundOverride.TRANSPARENT_ALPHA -> {
                project.copy(
                    exportSettings = project.exportSettings.copy(
                        backgroundOverride = ExportBackgroundOverride.CHROMA_GREEN
                    )
                )
            }
            project.exportSettings.backgroundOverride == ExportBackgroundOverride.USE_STAGE &&
                project.backgroundMode == BackgroundMode.TRANSPARENT_ALPHA -> {
                project.copy(backgroundMode = BackgroundMode.CHROMA_GREEN)
            }
            else -> project
        }

        val accumulator = if (samples > 1) TiledMotionBlurAccumulator(encW, encH, samples) else null
        val blurText = if (samples > 1) "${samples}x Blur" else "Sharp"
        val startMs = SystemClock.elapsedRealtime()

        var createdSurface: android.view.Surface? = null
        try {
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val inputSurface = encoder.createInputSurface().also { createdSurface = it }
            encoder.start()

            var writtenFrameIndex = 0L

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) {
                    encoder.signalEndOfInputStream()
                }
                while (true) {
                    val outputIndex = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outputIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break
                        }
                        outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = muxer.addTrack(encoder.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outputIndex >= 0 -> {
                            val encodedData = encoder.getOutputBuffer(outputIndex)
                            if (encodedData != null) {
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                    bufferInfo.size = 0
                                }
                                if (bufferInfo.size > 0 && muxerStarted) {
                                    encodedData.position(bufferInfo.offset)
                                    encodedData.limit(bufferInfo.offset + bufferInfo.size)
                                    bufferInfo.presentationTimeUs = (writtenFrameIndex * 1_000_000L) / fps.toLong()
                                    writtenFrameIndex++
                                    muxer.writeSampleData(trackIndex, encodedData, bufferInfo)
                                }
                                encoder.releaseOutputBuffer(outputIndex, false)
                                if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                    break
                                }
                            }
                        }
                    }
                }
            }

            for (frame in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()
                val timeSec = rangeStartSec + frame.toFloat() / fps.toFloat()

                val blurredBitmap = accumulator?.renderFrame(
                    renderer = renderer,
                    project = renderProject,
                    frameTimeSec = timeSec,
                    fps = fps
                )

                val canvas: Canvas = try {
                    inputSurface.lockHardwareCanvas()
                } catch (_: Throwable) {
                    inputSurface.lockCanvas(null)
                }

                try {
                    if (blurredBitmap != null) {
                        canvas.drawBitmap(blurredBitmap, 0f, 0f, copyPaint)
                    } else {
                        renderer.renderFrame(
                            canvas = canvas,
                            width = encW.toFloat(),
                            height = encH.toFloat(),
                            project = renderProject,
                            timeSec = timeSec,
                            isPreview = false
                        )
                    }
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(endOfStream = false)

                val done = frame + 1
                if (frame % 2 == 0 || frame == totalFrames - 1) {
                    val elapsedSec = (SystemClock.elapsedRealtime() - startMs) / 1000f
                    val eta = if (done >= 3) (elapsedSec / done) * (totalFrames - done) else null
                    onProgress(
                        ExportState.Exporting(
                            currentFrame = done,
                            totalFrames = totalFrames,
                            statusLabel = "Preview ${encW}x${encH} @ ${fps}fps · $blurText",
                            etaSeconds = eta
                        )
                    )
                }
            }

            drainEncoder(endOfStream = true)
        } finally {
            accumulator?.recycle()
            renderer.releasePools()
            runCatching { createdSurface?.release() }
            runCatching { encoder.stop() }
            runCatching { encoder.release() }
            if (muxerStarted) {
                runCatching { muxer.stop() }
            }
            runCatching { muxer.release() }
        }

        // Mix uploaded audio track into final MP4 if requested
        var audioMixed = false
        if (shouldTryAudioMux && audioTrackData != null) {
            onProgress(
                ExportState.Exporting(
                    currentFrame = totalFrames,
                    totalFrames = totalFrames,
                    statusLabel = "Mixing uploaded audio track...",
                    etaSeconds = 1f
                )
            )
            audioMixed = muxAudioIntoMp4(
                videoFile = videoOnlyFile,
                audioUri = Uri.parse(audioTrackData.uriString),
                rangeStartUs = (rangeStartSec * 1_000_000f).toLong(),
                rangeEndUs = (rangeEndSec * 1_000_000f).toLong(),
                destFile = outFile
            )
            if (!audioMixed) {
                videoOnlyFile.copyTo(outFile, overwrite = true)
            }
            runCatching { videoOnlyFile.delete() }
        }

        val gallerySaved = saveVideoToMediaStore(outFile)
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val sizeKb = (outFile.length() / 1024L).coerceAtLeast(1L)

        return ExportState.Completed(
            fileName = outFile.name,
            displayLocation = if (gallerySaved) "Saved to Movies/MotionFrame" else "Preview video ready",
            shareUri = shareUri,
            mimeType = "video/mp4",
            fileSizeKb = sizeKb,
            badge = if (audioMixed) "PREVIEW + AUDIO" else "FAST PREVIEW MP4"
        )
    }

    /**
     * Mixes an uploaded audio track (direct passthrough if AAC/M4A, or decoded PCM -> AAC transcode for MP3/WAV)
     * with the rendered H.264 video stream into a synchronized MP4 file.
     */
    private fun muxAudioIntoMp4(
        videoFile: File,
        audioUri: Uri,
        rangeStartUs: Long,
        rangeEndUs: Long,
        destFile: File
    ): Boolean {
        val vidExtractor = MediaExtractor()
        val audExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var decoder: MediaCodec? = null
        var aacEncoder: MediaCodec? = null

        return try {
            vidExtractor.setDataSource(videoFile.absolutePath)
            var vTrackIdx = -1
            var vFormat: MediaFormat? = null
            for (i in 0 until vidExtractor.trackCount) {
                val f = vidExtractor.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("video/")) {
                    vTrackIdx = i
                    vFormat = f
                    break
                }
            }
            if (vTrackIdx < 0 || vFormat == null) return false
            vidExtractor.selectTrack(vTrackIdx)

            audExtractor.setDataSource(context, audioUri, null)
            var aTrackIdx = -1
            var aFormat: MediaFormat? = null
            for (i in 0 until audExtractor.trackCount) {
                val f = audExtractor.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) {
                    aTrackIdx = i
                    aFormat = f
                    break
                }
            }
            if (aTrackIdx < 0 || aFormat == null) return false
            audExtractor.selectTrack(aTrackIdx)

            val audioMime = aFormat.getString(MediaFormat.KEY_MIME) ?: return false
            val isDirectAac = audioMime == MediaFormat.MIMETYPE_AUDIO_AAC
            val durationUs = (rangeEndUs - rangeStartUs).coerceAtLeast(250_000L)

            muxer = MediaMuxer(destFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxVideoTrack = muxer.addTrack(vFormat)

            if (isDirectAac) {
                val muxAudioTrack = muxer.addTrack(aFormat)
                muxer.start()

                val buf = ByteBuffer.allocate(512 * 1024)
                val info = MediaCodec.BufferInfo()
                while (true) {
                    val sz = vidExtractor.readSampleData(buf, 0)
                    if (sz < 0) break
                    info.offset = 0
                    info.size = sz
                    info.presentationTimeUs = vidExtractor.sampleTime
                    info.flags = vidExtractor.sampleFlags
                    muxer.writeSampleData(muxVideoTrack, buf, info)
                    vidExtractor.advance()
                }

                audExtractor.seekTo(rangeStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                while (true) {
                    val sz = audExtractor.readSampleData(buf, 0)
                    if (sz < 0) break
                    val pts = audExtractor.sampleTime
                    if (pts > rangeEndUs) break
                    if (pts >= rangeStartUs) {
                        info.offset = 0
                        info.size = sz
                        info.presentationTimeUs = (pts - rangeStartUs).coerceAtLeast(0L)
                        info.flags = audExtractor.sampleFlags
                        muxer.writeSampleData(muxAudioTrack, buf, info)
                    }
                    audExtractor.advance()
                }
                true
            } else {
                // Transcode MP3/WAV/OGG PCM -> AAC and mux with video
                val sampleRate = if (aFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                    aFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else 44100
                val channelCount = if (aFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                    aFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
                } else 2

                decoder = MediaCodec.createDecoderByType(audioMime)
                decoder.configure(aFormat, null, null, 0)
                decoder.start()

                val encFormat = MediaFormat.createAudioFormat(
                    MediaFormat.MIMETYPE_AUDIO_AAC,
                    sampleRate,
                    channelCount
                ).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
                    setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
                }
                aacEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
                aacEncoder.configure(encFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                aacEncoder.start()

                audExtractor.seekTo(rangeStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
                val decInfo = MediaCodec.BufferInfo()
                val encInfo = MediaCodec.BufferInfo()
                var muxAudioTrack = -1
                var muxStarted = false
                var decInDone = false
                var decOutDone = false
                var encOutDone = false

                // Copy video samples once muxer starts
                fun writeAllVideoSamples() {
                    val vBuf = ByteBuffer.allocate(512 * 1024)
                    val vInfo = MediaCodec.BufferInfo()
                    while (true) {
                        val sz = vidExtractor.readSampleData(vBuf, 0)
                        if (sz < 0) break
                        vInfo.offset = 0
                        vInfo.size = sz
                        vInfo.presentationTimeUs = vidExtractor.sampleTime
                        vInfo.flags = vidExtractor.sampleFlags
                        muxer.writeSampleData(muxVideoTrack, vBuf, vInfo)
                        vidExtractor.advance()
                    }
                }

                var safetySteps = 0
                while (!encOutDone && safetySteps < 20_000) {
                    safetySteps++
                    if (!decInDone) {
                        val inIdx = decoder.dequeueInputBuffer(2_000L)
                        if (inIdx >= 0) {
                            val inBuf = decoder.getInputBuffer(inIdx)!!
                            val sz = audExtractor.readSampleData(inBuf, 0)
                            val pts = audExtractor.sampleTime
                            if (sz < 0 || pts > rangeEndUs) {
                                decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                decInDone = true
                            } else {
                                decoder.queueInputBuffer(inIdx, 0, sz, pts, 0)
                                audExtractor.advance()
                            }
                        }
                    }

                    if (!decOutDone) {
                        val outIdx = decoder.dequeueOutputBuffer(decInfo, 2_000L)
                        if (outIdx >= 0) {
                            val pcmBuf = decoder.getOutputBuffer(outIdx)!!
                            val isEos = (decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                            val relPts = (decInfo.presentationTimeUs - rangeStartUs).coerceAtLeast(0L)
                            if (decInfo.size > 0 && decInfo.presentationTimeUs >= rangeStartUs && relPts <= durationUs) {
                                val encInIdx = aacEncoder.dequeueInputBuffer(5_000L)
                                if (encInIdx >= 0) {
                                    val encInBuf = aacEncoder.getInputBuffer(encInIdx)!!
                                    encInBuf.clear()
                                    pcmBuf.position(decInfo.offset)
                                    val copyLen = min(decInfo.size, encInBuf.remaining())
                                    pcmBuf.limit(decInfo.offset + copyLen)
                                    encInBuf.put(pcmBuf)
                                    aacEncoder.queueInputBuffer(encInIdx, 0, copyLen, relPts, 0)
                                }
                            }
                            decoder.releaseOutputBuffer(outIdx, false)
                            if (isEos) {
                                decOutDone = true
                                val eosIdx = aacEncoder.dequeueInputBuffer(5_000L)
                                if (eosIdx >= 0) {
                                    aacEncoder.queueInputBuffer(eosIdx, 0, 0, durationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                }
                            }
                        }
                    }

                    val encOutIdx = aacEncoder.dequeueOutputBuffer(encInfo, 2_000L)
                    when {
                        encOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxStarted) {
                                muxAudioTrack = muxer.addTrack(aacEncoder.outputFormat)
                                muxer.start()
                                muxStarted = true
                                writeAllVideoSamples()
                            }
                        }
                        encOutIdx >= 0 -> {
                            val aacBuf = aacEncoder.getOutputBuffer(encOutIdx)!!
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                                encInfo.size = 0
                            }
                            if (encInfo.size > 0 && muxStarted && encInfo.presentationTimeUs <= durationUs) {
                                aacBuf.position(encInfo.offset)
                                aacBuf.limit(encInfo.offset + encInfo.size)
                                muxer.writeSampleData(muxAudioTrack, aacBuf, encInfo)
                            }
                            aacEncoder.releaseOutputBuffer(encOutIdx, false)
                            if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                encOutDone = true
                            }
                        }
                    }
                }
                muxStarted
            }
        } catch (_: Exception) {
            false
        } finally {
            runCatching { decoder?.stop(); decoder?.release() }
            runCatching { aacEncoder?.stop(); aacEncoder?.release() }
            runCatching { vidExtractor.release() }
            runCatching { audExtractor.release() }
            runCatching { muxer?.stop(); muxer?.release() }
        }
    }

    private fun saveVideoToMediaStore(file: File): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MotionFrame")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri: Uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }

    private fun saveFileToDownloads(file: File, mimeType: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, file.name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MotionFrame")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri: Uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input -> input.copyTo(out) }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }
}
