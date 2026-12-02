package com.example.studio.engine

import android.graphics.Bitmap
import android.graphics.Color
import java.util.ArrayDeque

/**
 * Memory-bounded offscreen Bitmap & pixel-array pool for MotionFrame's 2D Canvas render loop.
 * Eliminates per-frame ARGB_8888 Bitmap and IntArray allocations across Voronoi Shatter, Cracks,
 * Glitch, Liquid Melt, 3D Extrusion, Range Animator, Text-on-Arc, Light Sweep, and Optical Lens Blur —
 * critical for smooth 60fps scrubbing and 4K 8x 180-degree Motion Blur exports.
 */
class OffscreenBitmapPool(
    private val maxPoolBytes: Long = 48L * 1024L * 1024L,
    private val maxEntries: Int = 28
) {
    private data class PoolEntry(
        val bitmap: Bitmap,
        val byteCount: Long
    )

    private val lock = Any()
    private val entries = ArrayList<PoolEntry>(maxEntries)
    private var currentBytes: Long = 0L

    private val intArrayPool = ArrayDeque<IntArray>(4)

    fun acquire(width: Int, height: Int): Bitmap {
        val safeW = width.coerceAtLeast(1)
        val safeH = height.coerceAtLeast(1)
        synchronized(lock) {
            for (i in entries.indices.reversed()) {
                val entry = entries[i]
                val bmp = entry.bitmap
                if (!bmp.isRecycled && bmp.width == safeW && bmp.height == safeH) {
                    entries.removeAt(i)
                    currentBytes = (currentBytes - entry.byteCount).coerceAtLeast(0L)
                    bmp.eraseColor(Color.TRANSPARENT)
                    return bmp
                }
            }
        }
        return Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
    }

    fun release(bitmap: Bitmap?) {
        if (bitmap == null || bitmap.isRecycled || !bitmap.isMutable) return
        val bytes = bitmap.allocationByteCount.toLong().coerceAtLeast(bitmap.width.toLong() * bitmap.height.toLong() * 4L)
        if (bytes > maxPoolBytes / 2L) {
            bitmap.recycle()
            return
        }
        synchronized(lock) {
            // Avoid double-pooling the exact same instance
            for (i in entries.indices) {
                if (entries[i].bitmap === bitmap) return
            }
            while ((currentBytes + bytes > maxPoolBytes || entries.size >= maxEntries) && entries.isNotEmpty()) {
                val oldest = entries.removeAt(0)
                currentBytes = (currentBytes - oldest.byteCount).coerceAtLeast(0L)
                if (!oldest.bitmap.isRecycled) {
                    oldest.bitmap.recycle()
                }
            }
            entries.add(PoolEntry(bitmap, bytes))
            currentBytes += bytes
        }
    }

    fun acquireIntArray(minSize: Int): IntArray {
        val safeSize = minSize.coerceAtLeast(1)
        synchronized(lock) {
            var best: IntArray? = null
            val iter = intArrayPool.iterator()
            while (iter.hasNext()) {
                val arr = iter.next()
                if (arr.size >= safeSize && arr.size <= safeSize * 2) {
                    best = arr
                    iter.remove()
                    break
                }
            }
            if (best != null) return best
        }
        return IntArray(safeSize)
    }

    fun releaseIntArray(array: IntArray?) {
        if (array == null || array.size > 4_000_000) return
        synchronized(lock) {
            if (intArrayPool.size >= 4) {
                intArrayPool.pollFirst()
            }
            intArrayPool.addLast(array)
        }
    }

    fun clear() {
        synchronized(lock) {
            for (entry in entries) {
                if (!entry.bitmap.isRecycled) {
                    entry.bitmap.recycle()
                }
            }
            entries.clear()
            currentBytes = 0L
            intArrayPool.clear()
        }
    }
}
