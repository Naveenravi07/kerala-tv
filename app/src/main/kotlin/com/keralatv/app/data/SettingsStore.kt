package com.keralatv.app.data

import android.content.Context

/** Small, plain preferences: no accounts, no sign-in, no sync. */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("kerala_tv_settings", Context.MODE_PRIVATE)

    var bigText: Boolean
        get() = prefs.getBoolean(KEY_BIG_TEXT, false)
        set(value) = prefs.edit().putBoolean(KEY_BIG_TEXT, value).apply()

    /** Null means "pick the first installed video app". */
    var youtubePackage: String?
        get() = prefs.getString(KEY_YOUTUBE_PACKAGE, null)
        set(value) = prefs.edit().putString(KEY_YOUTUBE_PACKAGE, value).apply()

    private companion object {
        const val KEY_BIG_TEXT = "big_text"
        const val KEY_YOUTUBE_PACKAGE = "youtube_package"
    }
}
