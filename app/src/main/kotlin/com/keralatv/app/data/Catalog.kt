package com.keralatv.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class StreamInfo(
    val url: String,
    val quality: String?,
    val userAgent: String?,
    val referrer: String?,
)

data class Channel(
    val id: String,
    val name: String,
    val genre: String,
    val yt: String?,
    val logoRes: String?,
    val streams: List<StreamInfo>,
)

data class Catalog(
    val genreOrder: List<String>,
    val channels: List<Channel>,
)

enum class Grouping(val label: String) {
    GENRE("By Genre"),
    ALPHABETICAL("A–E");
}

data class ChannelGroup(val title: String, val channels: List<Channel>)

object CatalogLoader {

    fun load(context: Context): Catalog {
        val json = context.assets.open("catalog.json").bufferedReader().use { it.readText() }
        val root = JSONObject(json)
        val order = root.optJSONArray("genreOrder").toStringList()
        val channels = root.optJSONArray("channels").toChannels()
        return Catalog(order, channels)
    }
}

/** Groups used by the home screen. Both modes are deliberately simple and predictable. */
fun groupChannels(catalog: Catalog, grouping: Grouping): List<ChannelGroup> {
    val sorted = catalog.channels.sortedBy { it.name.trim().lowercase() }
    return when (grouping) {
        Grouping.GENRE -> {
            val genres = LinkedHashMap<String, MutableList<Channel>>()
            catalog.genreOrder.forEach { genres[it] = mutableListOf() }
            sorted.forEach { channel ->
                genres.getOrPut(channel.genre) { mutableListOf() }.add(channel)
            }
            genres.filterValues { it.isNotEmpty() }.map { (title, channels) ->
                ChannelGroup(title, channels)
            }
        }

        Grouping.ALPHABETICAL -> {
            val buckets = listOf("A–E", "F–J", "K–O", "P–T", "U–Z", "0–9 & others")
            val grouped = LinkedHashMap<String, MutableList<Channel>>()
            buckets.forEach { grouped[it] = mutableListOf() }
            sorted.forEach { channel ->
                grouped.getOrPut(bucketOf(channel.name)) { mutableListOf() }.add(channel)
            }
            grouped.filterValues { it.isNotEmpty() }.map { (title, channels) ->
                ChannelGroup(title, channels)
            }
        }
    }
}

private fun bucketOf(name: String): String = when (name.trim().firstOrNull()?.uppercaseChar()) {
    in 'A'..'E' -> "A–E"
    in 'F'..'J' -> "F–J"
    in 'K'..'O' -> "K–O"
    in 'P'..'T' -> "P–T"
    in 'U'..'Z' -> "U–Z"
    else -> "0–9 & others"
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
