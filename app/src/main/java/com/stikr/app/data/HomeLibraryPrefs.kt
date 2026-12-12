package com.stikr.app.data

import android.content.Context

/** Keeps the home library's pin and most recently opened pack across launches. */
internal class HomeLibraryPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("home-library", Context.MODE_PRIVATE)

    // SharedPreferences removes the key when putString receives null.
    var pinnedPackId: String?
        get() = prefs.getString("pinned_pack_id", null)
        set(value) = prefs.edit().putString("pinned_pack_id", value).apply()

    var lastOpenedPackId: String?
        get() = prefs.getString("last_opened_pack_id", null)
        set(value) = prefs.edit().putString("last_opened_pack_id", value).apply()
}
