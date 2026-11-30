package com.keralatv.app.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

data class VideoApp(val label: String, val packageName: String)

/**
 * YouTube itself cannot be used as a library for live channels on a TV. We hand YouTube links
 * to the best installed video app: dedicated alternatives first, YouTube last.
 */
object VideoAppLauncher {

    private data class Candidate(val packageName: String, val label: String)

    private val alternatives = listOf(
        Candidate("org.smarttube.stable", "SmartTube"),
        Candidate("com.teamsmart.videomanager.tv", "SmartTube"),
        Candidate("com.teamsmart.videomanager.tv.beta", "SmartTube Beta"),
        Candidate("org.smarttube.beta", "SmartTube Beta"),
        Candidate("org.schabi.newpipe", "NewPipe"),
        Candidate("org.schabi.newpipelegacy", "NewPipe Legacy"),
        Candidate("free.rm.skytube", "SkyTube"),
        Candidate("free.rm.skytube.oss", "SkyTube"),
        Candidate("free.rm.skytube.extra", "SkyTube"),
        Candidate("com.futo.platformplayer", "Grayjay"),
    )

    private val youtube = listOf(
        Candidate("com.google.android.youtube.tv", "YouTube TV"),
        Candidate("com.google.android.youtube", "YouTube"),
    )

    fun installedApps(context: Context): List<VideoApp> {
        val pm = context.packageManager
        val apps = LinkedHashMap<String, VideoApp>()

        fun add(packageName: String, label: String) {
            if (packageName != context.packageName) {
                apps.putIfAbsent(packageName, VideoApp(label, packageName))
            }
        }

        for (candidate in alternatives + youtube) {
            try {
                val info = pm.getApplicationInfo(candidate.packageName, 0)
                add(candidate.packageName, info.loadLabel(pm).toString().ifBlank { candidate.label })
            } catch (_: PackageManager.NameNotFoundException) {
                Unit
            }
        }

        val youtubeLink = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=keralatv"))
        for (handler in pm.queryIntentActivities(youtubeLink, 0)) {
            add(handler.activityInfo.packageName, handler.loadLabel(pm).toString())
        }

        return apps.values.toList()
    }

    fun preferredApp(context: Context, preferredPackage: String?): VideoApp? {
        val installed = installedApps(context)
        return installed.firstOrNull { it.packageName == preferredPackage }
            ?: installed.firstOrNull()
    }

    fun open(context: Context, url: String, preferredPackage: String?): Boolean {
        val ordered = preferredApp(context, preferredPackage)?.let { preferred ->
            listOf(preferred) + installedApps(context).filterNot { it.packageName == preferred.packageName }
        } ?: emptyList()

        for (app in ordered) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .setPackage(app.packageName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                return true
            }
        }

        // Last resort: whatever else on the device can open a YouTube link (browser, etc.).
        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (fallback.resolveActivity(context.packageManager) != null) {
            context.startActivity(fallback)
            return true
        }
        return false
    }
}
