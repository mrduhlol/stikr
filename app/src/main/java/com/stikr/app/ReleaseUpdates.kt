package com.stikr.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private const val ReleasePage = "https://github.com/mrduhlol/stikr/releases/tag/"
private const val Downloads = "https://github.com/mrduhlol/stikr/releases/download/"
private const val Latest = "https://api.github.com/repos/mrduhlol/stikr/releases/latest"
private const val Metadata = "stikr-version.json"
private const val CheckInterval = 24 * 60 * 60 * 1000L
private val stableTag = Regex("v[0-9]+(?:\\.[0-9]+){1,3}")

internal data class StikrUpdate(val code: Long, val tag: String) {
    val releaseUrl: String get() = ReleasePage + tag
}

internal fun shouldCheckUpdates(now: Long, last: Long): Boolean =
    last <= 0L || now < last || now - last >= CheckInterval

internal fun compatibleUpdate(
    tag: String,
    metadata: JSONObject,
    installed: Long,
    dismissed: Long,
    sdk: Int,
): StikrUpdate? {
    val code = metadata.optLong("versionCode", -1)
    val minSdk = metadata.optInt("minSdk", Int.MAX_VALUE)
    return StikrUpdate(code, tag).takeIf {
        stableTag.matches(tag) && metadata.optString("packageName") == "com.stikr.app" &&
            metadata.optString("tag") == tag && minSdk in 1..sdk &&
            code > installed && code > dismissed
    }
}

private fun requestJson(address: String, redirectAllowed: Boolean = false): JSONObject? {
    val connection = URL(address).openConnection() as HttpsURLConnection
    connection.connectTimeout = 3500
    connection.readTimeout = 3500
    connection.instanceFollowRedirects = false
    connection.setRequestProperty("Accept", if (redirectAllowed) "application/octet-stream" else "application/vnd.github+json")
    return try {
        val status = connection.responseCode
        if (redirectAllowed && status == 302) {
            val redirect = URL(connection.getHeaderField("Location") ?: return null)
            if (redirect.protocol == "https" && redirect.host == "release-assets.githubusercontent.com" &&
                redirect.userInfo == null && redirect.port == -1
            ) requestJson(redirect.toString()) else null
        } else if (status == 200) {
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(4096)
                val result = StringBuilder()
                while (result.length <= 65536) {
                    val count = reader.read(buffer)
                    if (count < 0) return@use JSONObject(result.toString())
                    result.append(buffer, 0, count)
                }
                null
            }
        } else null
    } finally {
        connection.disconnect()
    }
}

private fun latestUpdate(installed: Long, dismissed: Long, sdk: Int): StikrUpdate? {
    return try {
        val release = requestJson(Latest) ?: return null
        val tag = release.optString("tag_name")
        if (!stableTag.matches(tag) || release.optBoolean("draft", true) ||
            release.optBoolean("prerelease", true) || release.optString("html_url") != ReleasePage + tag
        ) return null
        val assets = release.optJSONArray("assets") ?: return null
        var hasMetadata = false
        var hasApk = false
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            if (asset.optString("state") != "uploaded") continue
            val name = asset.optString("name")
            if (asset.optString("browser_download_url") != "$Downloads$tag/$name") continue
            when (name) {
                "stikr.apk" -> hasApk = true
                Metadata -> hasMetadata = true
            }
        }
        if (!hasApk || !hasMetadata) return null
        val metadata = requestJson("$Downloads$tag/$Metadata", redirectAllowed = true)
            ?: return null
        compatibleUpdate(tag, metadata, installed, dismissed, sdk)
    } catch (_: IOException) {
        null
    } catch (_: org.json.JSONException) {
        null
    }
}

@Composable
internal fun ForegroundUpdatePrompt() {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val prefs = remember(context) { context.getSharedPreferences("release_updates", Context.MODE_PRIVATE) }
    var offer by remember { mutableStateOf<StikrUpdate?>(null) }
    LaunchedEffect(owner, prefs) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val now = System.currentTimeMillis()
            if (!shouldCheckUpdates(now, prefs.getLong("checked", 0L))) return@repeatOnLifecycle
            val result = withContext(Dispatchers.IO) {
                @Suppress("DEPRECATION")
                val info = context.packageManager.getPackageInfo(context.packageName, 0)
                latestUpdate(PackageInfoCompat.getLongVersionCode(info), prefs.getLong("dismissed", 0L), android.os.Build.VERSION.SDK_INT)
            }
            prefs.edit().putLong("checked", now).apply()
            offer = result
        }
    }
    offer?.let { update ->
        fun dismiss() {
            prefs.edit().putLong("dismissed", update.code).apply()
            offer = null
        }
        AlertDialog(
            onDismissRequest = ::dismiss,
            title = { Text("Stikr update available") },
            text = { Text("Stikr ${update.tag} is available on GitHub.") },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.releaseUrl)))
                        dismiss()
                    } catch (_: ActivityNotFoundException) {
                        dismiss()
                    }
                }) { Text("View release") }
            },
            dismissButton = { TextButton(onClick = ::dismiss) { Text("Dismiss") } },
        )
    }
}
