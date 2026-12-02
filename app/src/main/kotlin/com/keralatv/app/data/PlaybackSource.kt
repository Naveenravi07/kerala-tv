package com.keralatv.app.data

/**
 * Everything the player needs, regardless of where the streams came from: the bundled IPTV
 * catalog or a freshly extracted YouTube video.
 */
data class PlaybackSource(
    val key: String,
    val title: String,
    val streams: List<StreamInfo>,
    /** Present for YouTube sources so the player can offer the external-app fallback. */
    val youtubeUrl: String? = null,
    /** IPTV channels can be changed with the ◀ ▶ buttons; a single extracted video cannot. */
    val canChangeChannel: Boolean = false,
)

fun Channel.toPlaybackSource(): PlaybackSource = PlaybackSource(
    key = id,
    title = name,
    streams = streams,
)
