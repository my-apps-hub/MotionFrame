package com.example.studio.engine

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import com.example.studio.model.AudioTrackData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Decodes uploaded MP3/WAV/M4A audio files into crisp timeline waveform peaks using Android's
 * MediaExtractor + MediaCodec and synchronizes MediaPlayer playback strictly with timeline scrubbing.
 */
class AudioTrackEngine(private val context: Context) {

    private var mediaPlayer: MediaPlayer? = null
    private var loadedUri: Uri? = null
    private var isMuted: Boolean = false
    private var durationMs: Int = 0

    suspend fun loadAudio(uri: Uri, bucketCount: Int = 140): Result<AudioTrackData> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri) ?: "Audio Track"
            val durationSec = extractDurationSec(uri)
            val peaks = extractWaveformPeaks(uri, bucketCount, durationSec)

            withContext(Dispatchers.Main) {
                prepareMediaPlayer(uri)
            }

            AudioTrackData(
                uriString = uri.toString(),
                displayName = displayName,
                durationSec = durationSec.coerceAtLeast(1f),
                waveformPeaks = peaks,
                isMuted = isMuted
            )
        }
    }

    private fun prepareMediaPlayer(uri: Uri) {
        releasePlayer()
        val player = MediaPlayer()
        try {
            player.setDataSource(context, uri)
            player.prepare()
            durationMs = player.duration.coerceAtLeast(0)
            val vol = if (isMuted) 0f else 1f
            player.setVolume(vol, vol)
            mediaPlayer = player
            loadedUri = uri
        } catch (_: Exception) {
            runCatching { player.release() }
            mediaPlayer = null
            loadedUri = null
        }
    }

    fun syncPlayback(isPlaying: Boolean, timelineSec: Float) {
        val player = mediaPlayer ?: return
        val targetMs = (timelineSec * 1000f).toInt().coerceAtLeast(0)
        try {
            if (!isPlaying) {
                if (player.isPlaying) {
                    player.pause()
                }
                return
            }

            if (durationMs > 0 && targetMs >= durationMs - 40) {
                if (player.isPlaying) player.pause()
                return
            }

            val clampedMs = if (durationMs > 0) targetMs.coerceIn(0, durationMs - 20) else targetMs
            if (!player.isPlaying) {
                player.seekTo(clampedMs)
                player.start()
            } else {
                val drift = abs(player.currentPosition - clampedMs)
                if (drift > 95) {
                    player.seekTo(clampedMs)
                }
            }
        } catch (_: IllegalStateException) {
            // Ignore transient state errors during teardown
        }
    }

    fun seekTo(timelineSec: Float) {
        val player = mediaPlayer ?: return
        val targetMs = (timelineSec * 1000f).toInt().coerceAtLeast(0)
        try {
            val clamped = if (durationMs > 0) targetMs.coerceIn(0, durationMs - 20) else targetMs
            player.seekTo(clamped)
        } catch (_: IllegalStateException) {
            // Ignore
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        val vol = if (muted) 0f else 1f
        runCatching { mediaPlayer?.setVolume(vol, vol) }
    }

    fun clear() {
        releasePlayer()
        loadedUri = null
        durationMs = 0
    }

    fun releasePlayer() {
        mediaPlayer?.let { p ->
            runCatching {
                if (p.isPlaying) p.stop()
                p.release()
            }
        }
        mediaPlayer = null
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')
    }

    private fun extractDurationSec(uri: Uri): Float {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val msStr = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ((msStr?.toLongOrNull() ?: 6000L) / 1000f).coerceAtLeast(0.5f)
        } catch (_: Exception) {
            6.0f
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun extractWaveformPeaks(
        uri: Uri,
        bucketCount: Int,
        durationSec: Float
    ): List<Float> {
        val buckets = FloatArray(bucketCount)
        val counts = IntArray(bucketCount)
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null

        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            if (audioTrackIndex < 0 || format == null) {
                return fallbackWaveform(bucketCount)
            }

            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return fallbackWaveform(bucketCount)
            val durationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(100_000L)
            } else {
                (durationSec * 1_000_000f).toLong().coerceAtLeast(100_000L)
            }

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var iterations = 0
            // Cap decode iterations so huge 10-minute files still generate fast waveforms smoothly
            val maxIterations = 6000

            while (!outputDone && iterations < maxIterations) {
                iterations++
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val pts = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIdx, 0, sampleSize, pts, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 5_000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        val bucketIdx = ((bufferInfo.presentationTimeUs.toDouble() / durationUs.toDouble()) * bucketCount)
                            .toInt()
                            .coerceIn(0, bucketCount - 1)

                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val remaining = shortBuf.remaining()
                        var sumSq = 0.0
                        var sampled = 0
                        val stride = max(1, remaining / 32)
                        var idx = 0
                        while (idx < remaining) {
                            val s = shortBuf.get(idx).toFloat() / 32768f
                            sumSq += (s * s)
                            sampled++
                            idx += stride
                        }
                        if (sampled > 0) {
                            val rms = sqrt(sumSq / sampled).toFloat()
                            buckets[bucketIdx] = max(buckets[bucketIdx], rms)
                            counts[bucketIdx]++
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                }
            }

            val maxPeak = buckets.maxOrNull()?.coerceAtLeast(0.05f) ?: 0.5f
            return buckets.map { v -> (v / maxPeak).coerceIn(0.06f, 1.0f) }
        } catch (_: Exception) {
            return fallbackWaveform(bucketCount)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun fallbackWaveform(count: Int): List<Float> {
        return List(count) { i ->
            val wave = 0.35f + 0.45f * abs(kotlin.math.sin(i * 0.28f)) * abs(kotlin.math.cos(i * 0.09f))
            wave.coerceIn(0.1f, 0.95f)
        }
    }
}
