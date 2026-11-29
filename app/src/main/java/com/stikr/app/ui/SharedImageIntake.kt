package com.stikr.app.ui

import android.content.Intent
import android.net.Uri
import androidx.core.content.IntentCompat

/**
 * Distinguishes a photo shared into Stikr from a shared sticker-pack backup.
 * Pack shares carry a zip mime type and are imported; image shares go straight
 * to the sticker editor.
 */
object SharedImageIntake {
    private val packTypes = setOf("application/zip", "application/octet-stream", "application/x-stikr-pack")

    /** Pack backups arrive as zips; photos must never be handed to the importer. */
    fun isPackShare(intent: Intent?): Boolean {
        val action = intent?.action ?: return false
        val type = intent.type
        // Android can resolve a VIEW intent's MIME type from its content URI.
        if (type == null) return action == Intent.ACTION_VIEW && intent.data != null
        return (action == Intent.ACTION_VIEW || action == Intent.ACTION_SEND) && type in packTypes
    }

    fun packUri(intent: Intent?): Uri? {
        if (intent == null || !isPackShare(intent)) return null
        return intent.data ?: streamUri(intent)
    }

    fun imageUri(intent: Intent?): Uri? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val type = intent.type ?: return null
        if (!type.startsWith("image/")) return null
        return streamUri(intent)
    }

    private fun streamUri(intent: Intent): Uri? =
        IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
}
