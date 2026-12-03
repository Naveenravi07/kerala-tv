package com.keralatv.app.data

import android.content.Context

/** Small, plain preferences: no accounts, no sign-in, no sync. */
class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences("kerala_tv_settings", Context.MODE_PRIVATE)

    var textSize: TextSize
        get() {
            val saved = prefs.getString(KEY_TEXT_SIZE, null)
            if (saved != null) {
                return runCatching { TextSize.valueOf(saved) }.getOrDefault(TextSize.NORMAL)
            }
            // Migrate the old on/off "big text" preference.
            return if (prefs.getBoolean(KEY_BIG_TEXT, false)) TextSize.BIGGER else TextSize.NORMAL
        }
        set(value) = prefs.edit().putString(KEY_TEXT_SIZE, value.name).apply()

    /** Null means "pick the first installed video app". */
    var youtubePackage: String?
        get() = prefs.getString(KEY_YOUTUBE_PACKAGE, null)
        set(value) = prefs.edit().putString(KEY_YOUTUBE_PACKAGE, value).apply()

    private companion object {
        const val KEY_TEXT_SIZE = "text_size"
        const val KEY_BIG_TEXT = "big_text"
        const val KEY_YOUTUBE_PACKAGE = "youtube_package"
    }
}
