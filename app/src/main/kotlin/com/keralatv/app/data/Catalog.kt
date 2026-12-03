package com.keralatv.app.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

data class StreamInfo(
    val url: String,
    val quality: String?,
    val userAgent: String?,
    val referrer: String?,
    /** In-memory DASH manifests for adaptive YouTube streams (video paired with audio). */
    val dashManifest: String? = null,
    val audioDashManifest: String? = null,
)

data class Channel(
    val id: String,
    val name: String,
    val genre: String,
    val yt: String?,
    val logoRes: String?,
    val streams: List<StreamInfo>,
)

/** Only channels with an IPTV stream or a YouTube link can be watched. */
val Channel.isPlayable: Boolean
    get() = streams.isNotEmpty() || !yt.isNullOrBlank()

data class Catalog(
    val genreOrder: List<String>,
    val channels: List<Channel>,
)

data class ChannelGroup(val title: String, val channels: List<Channel>)

object CatalogLoader {

    private const val TAG = "CatalogLoader"
    private const val REMOTE_CATALOG_URL =
        "https://raw.githubusercontent.com/Naveenravi07/kerala-tv/main/app/src/main/assets/catalog.json"
    private const val CACHE_FILE = "catalog-remote.json"
    private const val PREFS_NAME = "kerala_tv_catalog"
    private const val KEY_ETAG = "etag"
    private const val MAX_REMOTE_STREAMS = 8

    private data class RemoteCatalog(
        val genreOrder: List<String>,
        val channels: List<Channel>,
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    /**
     * Load the newest valid local copy: the last successfully downloaded catalog
     * first, then the copy bundled in the APK. Remote data supplies the channel
     * list, genres, YouTube links and streams; logo drawables are matched from
     * the APK by channel id.
     */
    fun load(context: Context): Catalog {
        val bundled = loadBundled(context)
        val remote = readCache(context)?.let(::parseRemoteCatalog) ?: return bundled
        return mergeCatalogs(bundled, remote)
    }

    /**
     * Fetch the GitHub-hosted catalog without blocking the caller. Returns null
     * when nothing changed or when the network/cache is unavailable.
     */
    suspend fun refresh(context: Context): Catalog? = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(REMOTE_CATALOG_URL)
            .header("Accept", "application/json")
            .apply {
                prefs(context).getString(KEY_ETAG, null)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { header("If-None-Match", it) }
            }
            .build()

        try {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 304 -> cachedCatalog(context)

                    response.isSuccessful -> {
                        val body = response.body?.string().orEmpty()
                        val remote = parseRemoteCatalog(body)
                        if (remote == null) {
                            Log.w(TAG, "Ignoring invalid remote catalog")
                            null
                        } else {
                            writeCache(context, body, response.header("ETag"))
                            mergeCatalogs(loadBundled(context), remote)
                        }
                    }

                    else -> {
                        Log.w(TAG, "Remote catalog returned HTTP ${response.code}")
                        cachedCatalog(context)
                    }
                }
            }
        } catch (error: Exception) {
            Log.w(TAG, "Remote catalog refresh failed", error)
            cachedCatalog(context)
        }
    }

    private fun loadBundled(context: Context): Catalog {
        val json = context.assets.open("catalog.json").bufferedReader().use { it.readText() }
        val root = JSONObject(json)
        val order = root.optJSONArray("genreOrder").toStringList()
        val channels = root.optJSONArray("channels").toChannels().filter { it.isPlayable }
        return Catalog(order, channels)
    }

    private fun cachedCatalog(context: Context): Catalog? {
        val remote = readCache(context)?.let(::parseRemoteCatalog) ?: return null
        return mergeCatalogs(loadBundled(context), remote)
    }

    private fun mergeCatalogs(bundled: Catalog, remote: RemoteCatalog): Catalog {
        // Drawable names are generated at build time, so never trust remote
        // logoRes values. Reuse the APK logo for known channel ids instead.
        val bundledLogos = bundled.channels.associate { it.id to it.logoRes }
        val channels = remote.channels
            .map { channel -> channel.copy(logoRes = bundledLogos[channel.id]) }
            .filter { it.isPlayable }
        if (channels.isEmpty()) return bundled

        val genreOrder = remote.genreOrder.ifEmpty { bundled.genreOrder }
        return Catalog(genreOrder, channels)
    }

    private fun parseRemoteCatalog(json: String): RemoteCatalog? {
        val root = runCatching { JSONObject(json) }.getOrNull() ?: return null
        val channelArray = root.optJSONArray("channels") ?: return null
        val genreOrder = root.optJSONArray("genreOrder")
            .toStringList()
            .filter { it.isNotBlank() && it != "null" }
        val byId = LinkedHashMap<String, Channel>()

        for (index in 0 until channelArray.length()) {
            val item = channelArray.optJSONObject(index) ?: continue
            val id = item.optText("id") ?: continue
            val genre = item.optText("genre") ?: continue
            val streamArray = item.optJSONArray("streams") ?: continue

            byId[id] = Channel(
                id = id,
                name = item.optText("name") ?: id,
                genre = genre,
                yt = item.optText("yt"),
                logoRes = null,
                streams = parseStreams(streamArray),
            )
        }

        return if (byId.isEmpty()) null else RemoteCatalog(genreOrder, byId.values.toList())
    }

    private fun parseStreams(streamArray: JSONArray): List<StreamInfo> {
        val streams = ArrayList<StreamInfo>(streamArray.length())
        val seenUrls = HashSet<String>()

        for (index in 0 until streamArray.length()) {
            val stream = streamArray.optJSONObject(index) ?: continue
            val url = stream.optText("url") ?: continue
            if (!url.startsWith("http://", ignoreCase = true) &&
                !url.startsWith("https://", ignoreCase = true)
            ) {
                continue
            }
            if (!seenUrls.add(url)) continue
            streams += StreamInfo(
                url = url,
                quality = stream.optText("quality"),
                userAgent = stream.optText("userAgent"),
                referrer = stream.optText("referrer"),
            )
            if (streams.size >= MAX_REMOTE_STREAMS) break
        }

        return streams
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun readCache(context: Context): String? = runCatching {
        val file = File(context.filesDir, CACHE_FILE)
        if (!file.isFile) return@runCatching null

        // An APK update may bundle newer streams than the old remote cache.
        val lastAppUpdate = context.packageManager
            .getPackageInfo(context.packageName, 0)
            .lastUpdateTime
        if (file.lastModified() < lastAppUpdate) {
            file.delete()
            prefs(context).edit().remove(KEY_ETAG).apply()
            return@runCatching null
        }

        file.readText()
    }.onFailure { Log.w(TAG, "Could not read remote catalog cache", it) }.getOrNull()

    private fun writeCache(context: Context, body: String, etag: String?) {
        runCatching {
            val target = File(context.filesDir, CACHE_FILE)
            val temp = File(context.filesDir, "$CACHE_FILE.tmp")
            temp.writeText(body)
            if (!temp.renameTo(target)) {
                target.writeText(body)
                temp.delete()
            }
            val editor = prefs(context).edit()
            if (etag.isNullOrBlank()) editor.remove(KEY_ETAG) else editor.putString(KEY_ETAG, etag)
            editor.apply()
        }.onFailure { Log.w(TAG, "Could not write remote catalog cache", it) }
    }
}

/** Step through [channels] in order, wrapping around at both ends. */
fun List<Channel>.circularStep(currentId: String?, step: Int): Channel? {
    if (isEmpty()) return null
    val currentIndex = indexOfFirst { it.id == currentId }
    val nextIndex = if (currentIndex < 0) {
        if (step < 0) lastIndex else 0
    } else {
        (currentIndex + step).mod(size)
    }
    return this[nextIndex]
}

/** Home screen groups channels by genre, in the order declared in the catalog. */
fun groupChannels(catalog: Catalog): List<ChannelGroup> {
    val genres = LinkedHashMap<String, MutableList<Channel>>()
    catalog.genreOrder.forEach { genres[it] = mutableListOf() }
    catalog.channels.filter { it.isPlayable }.forEach { channel ->
        genres.getOrPut(channel.genre) { mutableListOf() }.add(channel)
    }
    return genres.filterValues { it.isNotEmpty() }.map { (title, channels) ->
        ChannelGroup(title, channels)
    }
}

/** JSONObject.optString turns JSON null into the literal "null" — never let that reach the UI. */
private fun JSONObject.optText(key: String): String? {
    val value = opt(key)
    if (value == null || value == JSONObject.NULL) return null
    return value.toString().takeIf { it.isNotBlank() }
}

private fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return (0 until length()).map { optString(it) }
}

private fun JSONArray?.toChannels(): List<Channel> {
    if (this == null) return emptyList()
    return (0 until length()).map { index ->
        val item = getJSONObject(index)
        Channel(
            id = item.optString("id"),
            name = item.optString("name"),
            genre = item.optString("genre"),
            yt = item.optText("yt"),
            logoRes = item.optText("logoRes"),
            streams = item.optJSONArray("streams").toStreams(),
        )
    }
}

private fun JSONArray?.toStreams(): List<StreamInfo> {
    if (this == null) return emptyList()
    return (0 until length()).map { index ->
        val item = getJSONObject(index)
        StreamInfo(
            url = item.optString("url"),
            quality = item.optText("quality"),
            userAgent = item.optText("userAgent"),
            referrer = item.optText("referrer"),
        )
    }
}
