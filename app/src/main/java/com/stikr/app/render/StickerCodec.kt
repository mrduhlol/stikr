package com.stikr.app.render

import android.graphics.Bitmap
import android.os.Build
import java.io.ByteArrayOutputStream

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
