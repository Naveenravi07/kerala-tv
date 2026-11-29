package com.keralatv.app.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

data class VideoApp(val label: String, val packageName: String)

/**
 * YouTube itself cannot be used as a library for live channels on a TV. We hand YouTube links
 * to the best installed video app: SmartTube first (quiet, ad-free, TV-friendly), then YouTube.
 */
object VideoAppLauncher {

    private data class Candidate(val packageName: String, val label: String)

    // SmartTube changed its package name in 2025; keep both so existing installs keep working.
    private val candidates = listOf(
        Candidate("org.smarttube.stable", "SmartTube"),
        Candidate("com.teamsmart.videomanager.tv", "SmartTube"),
        Candidate("com.teamsmart.videomanager.tv.beta", "SmartTube Beta"),
        Candidate("org.smarttube.beta", "SmartTube Beta"),
        Candidate("com.google.android.youtube.tv", "YouTube TV"),
        Candidate("com.google.android.youtube", "YouTube"),
    )

    fun installedApps(context: Context): List<VideoApp> {
        val pm = context.packageManager
        return candidates.mapNotNull { candidate ->
            try {
                val info = pm.getApplicationInfo(candidate.packageName, 0)
                VideoApp(info.loadLabel(pm).toString(), candidate.packageName)
            } catch (_: PackageManager.NameNotFoundException) {
                null
            }
        }.distinctBy { it.packageName }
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
