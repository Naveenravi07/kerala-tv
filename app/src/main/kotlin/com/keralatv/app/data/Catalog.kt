package com.keralatv.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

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

    fun load(context: Context): Catalog {
        val json = context.assets.open("catalog.json").bufferedReader().use { it.readText() }
        val root = JSONObject(json)
        val order = root.optJSONArray("genreOrder").toStringList()
        val channels = root.optJSONArray("channels").toChannels().filter { it.isPlayable }
        return Catalog(order, channels)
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
