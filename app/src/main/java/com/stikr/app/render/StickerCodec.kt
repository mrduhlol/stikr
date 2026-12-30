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
    const val MAX_ICON_BYTES = 50 * 1024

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
