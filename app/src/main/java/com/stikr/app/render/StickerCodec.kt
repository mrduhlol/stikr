package com.stikr.app.render

import android.graphics.Bitmap
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream

/**
 * Encodes stickers the way WhatsApp wants them: small WebP files.
 * Stickers must stay under 100 KB and pack icons under 50 KB,
 * so the quality walks down until the payload fits.
 */
object StickerCodec {

    const val MAX_STICKER_BYTES = 100 * 1024
    const val MAX_ANIMATED_STICKER_BYTES = 500 * 1024
    const val MAX_ICON_BYTES = 50 * 1024
    const val STICKER_DIMENSION = 512
    const val MIN_FRAME_DURATION_MS = 8
    const val MAX_ANIMATION_DURATION_MS = 10_000

    data class AnimatedWebpInfo(
        val width: Int,
        val height: Int,
        val frameCount: Int,
        val minFrameDurationMs: Int,
        val totalDurationMs: Int,
    )

    fun encodeWebp(bitmap: Bitmap, maxBytes: Int = MAX_STICKER_BYTES): ByteArray {
        require(maxBytes > 0)
        for (quality in 90 downTo 0 step 15) {
            val bytes = compress(bitmap, quality)
            if (bytes.size <= maxBytes) return bytes
        }
        error("Could not encode WebP within $maxBytes bytes")
    }

    fun encodePng(bitmap: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) && out.size() > 0) { "Could not encode PNG" }
        return out.toByteArray()
    }

    /**
     * Returns true when [bytes] starts with a RIFF/WEBP VP8X header whose
     * animation flag (RFC 9649 §2.7, bit 1 / 0x02 at offset 20) is set.
     */
    fun isAnimatedWebp(bytes: ByteArray): Boolean {
        if (bytes.size < 21) return false
        val isRiff = bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte()
        val isWebp = bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        val isVp8x = bytes[12] == 'V'.code.toByte() && bytes[13] == 'P'.code.toByte() &&
            bytes[14] == '8'.code.toByte() && bytes[15] == 'X'.code.toByte()
        return isRiff && isWebp && isVp8x && (bytes[20].toInt() and 0x02) != 0
    }

    fun isAnimatedWebp(file: File): Boolean {
        if (!file.isFile || file.length() < 21L) return false
        val header = ByteArray(21)
        val read = FileInputStream(file).use { input ->
            var offset = 0
            while (offset < header.size) {
                val n = input.read(header, offset, header.size - offset)
                if (n < 0) break
                offset += n
            }
            offset
        }
        return read == header.size && isAnimatedWebp(header)
    }

    /**
     * Parses a RIFF/WEBP animated container (RFC 9649) and returns its canvas
     * dimensions and ANMF frame timing summary, or null if not a valid animated WebP.
     */
    fun inspectAnimatedWebp(bytes: ByteArray): AnimatedWebpInfo? {
        if (bytes.size < 30 || !isAnimatedWebp(bytes)) return null
        val width = u24le(bytes, 24) + 1
        val height = u24le(bytes, 27) + 1
        var offset = 12
        var hasAnim = false
        var frameCount = 0
        var minFrameDuration = Int.MAX_VALUE
        var totalDuration = 0L
        while (offset + 8 <= bytes.size) {
            val chunkSize = u32le(bytes, offset + 4)
            if (chunkSize < 0 || offset + 8L + chunkSize > bytes.size) return null
            val payloadStart = offset + 8
            if (isFourCc(bytes, offset, 'A', 'N', 'I', 'M')) {
                if (chunkSize < 6) return null
                hasAnim = true
            } else if (isFourCc(bytes, offset, 'A', 'N', 'M', 'F')) {
                if (chunkSize < 16) return null
                val duration = u24le(bytes, payloadStart + 12)
                frameCount++
                if (duration < minFrameDuration) minFrameDuration = duration
                totalDuration += duration
            }
            val paddedSize = chunkSize + (chunkSize and 1L)
            offset = (offset + 8L + paddedSize).toInt()
        }
        if (!hasAnim || frameCount == 0) return null
        return AnimatedWebpInfo(
            width = width,
            height = height,
            frameCount = frameCount,
            minFrameDurationMs = minFrameDuration,
            totalDurationMs = totalDuration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        )
    }

    /** Validates an animated WebP against official WhatsApp animated sticker limits. */
    fun validateAnimatedSticker(bytes: ByteArray): AnimatedWebpInfo {
        require(bytes.size <= MAX_ANIMATED_STICKER_BYTES) { "Animated sticker exceeds WhatsApp 500 KB limit" }
        val info = inspectAnimatedWebp(bytes)
            ?: throw IllegalArgumentException("Animated packs require valid animated WebP stickers")
        require(info.width == STICKER_DIMENSION && info.height == STICKER_DIMENSION) {
            "Animated sticker must be ${STICKER_DIMENSION}x$STICKER_DIMENSION pixels"
        }
        require(info.minFrameDurationMs >= MIN_FRAME_DURATION_MS) {
            "Animated sticker frame duration must be at least $MIN_FRAME_DURATION_MS ms"
        }
        require(info.totalDurationMs <= MAX_ANIMATION_DURATION_MS) {
            "Animated sticker total duration must be at most ${MAX_ANIMATION_DURATION_MS / 1000} seconds"
        }
        return info
    }

    fun validateAnimatedSticker(file: File): AnimatedWebpInfo {
        require(file.isFile && file.length() <= MAX_ANIMATED_STICKER_BYTES) {
            "Animated sticker exceeds WhatsApp 500 KB limit"
        }
        return validateAnimatedSticker(file.readBytes())
    }

    private fun isFourCc(bytes: ByteArray, offset: Int, a: Char, b: Char, c: Char, d: Char): Boolean =
        bytes[offset] == a.code.toByte() && bytes[offset + 1] == b.code.toByte() &&
            bytes[offset + 2] == c.code.toByte() && bytes[offset + 3] == d.code.toByte()

    private fun u24le(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16)

    private fun u32le(bytes: ByteArray, offset: Int): Long =
        (bytes[offset].toLong() and 0xFF) or
            ((bytes[offset + 1].toLong() and 0xFF) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFF) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFF) shl 24)

    private fun compress(bitmap: Bitmap, quality: Int): ByteArray {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        val out = ByteArrayOutputStream()
        check(bitmap.compress(format, quality, out) && out.size() > 0) { "Could not encode WebP" }
        return out.toByteArray()
    }
}
