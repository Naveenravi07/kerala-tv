package com.keralatv.app.util

import com.keralatv.app.data.StreamInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabInfo
import org.schabi.newpipe.extractor.channel.tabs.ChannelTabs
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request as ExtractorRequest
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.ItagItem
import org.schabi.newpipe.extractor.services.youtube.dashmanifestcreators.YoutubeProgressiveDashManifestCreator
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamInfo as ExtractorStreamInfo
import org.schabi.newpipe.extractor.stream.StreamType
import java.net.URL
import java.util.concurrent.TimeUnit

/** A YouTube video plus ready-to-play sources, ordered best first. */
data class YouTubeVideo(
    val url: String,
    val title: String,
    val streams: List<StreamInfo>,
)

/**
 * Thin Coroutine wrapper around NewPipeExtractor. Extraction only resolves URLs; actual playback
 * stays in ExoPlayer, exactly like the IPTV streams.
 */
object YouTubeExtractor {

    const val USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64; rv:153.0) Gecko/20100101 Firefox/153.0"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val downloader = object : Downloader() {
        override fun execute(request: ExtractorRequest): Response {
            val builder = okhttp3.Request.Builder().url(request.url())
            var hasUserAgent = false
            request.headers().forEach { (name, values) ->
                if (name.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
                values.forEach { builder.addHeader(name, it) }
            }
            if (!hasUserAgent) builder.header("User-Agent", USER_AGENT)

            val body = request.dataToSend()
            builder.method(
                request.httpMethod(),
                if (body != null) body.toRequestBody() else null,
            )

            httpClient.newCall(builder.build()).execute().use { response ->
                return Response(
                    response.code,
                    response.message,
                    response.headers.toMultimap(),
                    response.body?.bytes()?.toString(Charsets.UTF_8) ?: "",
                    response.request.url.toString(),
                )
            }
        }
    }

    @Synchronized
    private fun ensureInitialized() {
        if (NewPipe.getDownloader() == null) {
            NewPipe.init(downloader, Localization("US", "en"))
        }
    }

    /** Accepts full URLs as well as links pasted without the scheme. */
    fun normalize(input: String): String? {
        val value = input.trim().takeIf { it.isNotBlank() } ?: return null
        val candidate = if (
            value.startsWith("https://", ignoreCase = true) ||
            value.startsWith("http://", ignoreCase = true)
        ) {
            value
        } else {
            "https://$value"
        }
        return runCatching {
            val host = URL(candidate).host.lowercase()
                .removePrefix("www.").removePrefix("m.")
            if (host == "youtube.com" || host == "youtu.be") candidate else null
        }.getOrNull()
    }

    fun isYouTubeUrl(input: String): Boolean = normalize(input) != null

    suspend fun extract(input: String): YouTubeVideo = withContext(Dispatchers.IO) {
        val url = normalize(input)
            ?: throw IllegalArgumentException("That doesn't look like a YouTube link.")
        ensureInitialized()

        // Catalog channels use /channel/.../live links, which are channel pages rather than
        // watch pages. Resolve the current live video from those before extracting streams.
        val streamUrl = resolveLiveChannel(url)
        val info = ExtractorStreamInfo.getInfo(ServiceList.YouTube, streamUrl)

        val hls = info.hlsUrl.takeIf { it.isNotBlank() }?.let { url ->
            StreamInfo(url, "HLS", USER_AGENT, null)
        }
        val progressive = info.videoStreams
            .filter { !it.isVideoOnly() && it.isUrl && it.content.isNotBlank() }
            .sortedByDescending { it.getResolution().height() }
            .map { video -> StreamInfo(video.content, video.getResolution(), USER_AGENT, null) }

        // Manifest generation needs a known duration, so adaptive streams are VOD-only.
        val adaptive = if (info.duration > 0 && info.streamType != StreamType.LIVE_STREAM) {
            val audio = info.audioStreams
                .filter { it.isUrl && it.content.isNotBlank() }
                .maxByOrNull { it.bitrate }
            val audioManifest = audio?.let {
                createDashManifest(it.content, it.itagItem, info.duration)
            }
            info.videoOnlyStreams
                .filter { it.isUrl && it.content.isNotBlank() }
                .sortedByDescending { it.getResolution().height() }
                .mapNotNull { video ->
                    val videoManifest = createDashManifest(
                        video.content,
                        video.itagItem,
                        info.duration,
                    )
                    if (videoManifest != null && audioManifest != null) {
                        StreamInfo(
                            url = video.content,
                            quality = "${video.getResolution()}+audio",
                            userAgent = USER_AGENT,
                            referrer = null,
                            dashManifest = videoManifest,
                            audioDashManifest = audioManifest,
                        )
                    } else {
                        null
                    }
                }
        } else {
            emptyList()
        }

        // Live streams need a low-latency source first; VOD prefers the adaptive HD pairs.
        val streams = if (info.streamType == StreamType.LIVE_STREAM) {
            listOfNotNull(hls) + progressive
        } else {
            adaptive + progressive + listOfNotNull(hls)
        }

        if (streams.isEmpty()) {
            throw IllegalStateException("YouTube returned no playable streams for this video.")
        }
        YouTubeVideo(
            url = url,
            title = info.name.ifBlank { "YouTube video" },
            streams = streams,
        )
    }

    private fun resolveLiveChannel(url: String): String {
        val lower = url.lowercase()
        val isChannel = listOf("/channel/", "/c/", "/user/", "/@")
            .any { lower.contains(it) }
        if (!isChannel) return url

        return runCatching {
            val service = ServiceList.YouTube
            val channelId = service.channelLHFactory.getId(url)
            val tabHandler = service.channelTabLHFactory.fromQuery(
                channelId,
                listOf(ChannelTabs.LIVESTREAMS),
                "",
            )
            val tab = ChannelTabInfo.getInfo(service, tabHandler)
            tab.relatedItems.firstNotNullOfOrNull { item ->
                (item as? StreamInfoItem)
                    ?.takeIf { it.streamType == StreamType.LIVE_STREAM }
                    ?.url
                    ?.takeIf { it.isNotBlank() }
            } ?: url
        }.getOrDefault(url)
    }

    private fun createDashManifest(url: String, itag: ItagItem?, duration: Long): String? {
        if (itag == null || duration <= 0) return null
        return runCatching {
            YoutubeProgressiveDashManifestCreator.fromProgressiveStreamingUrl(url, itag, duration)
        }.getOrNull()
    }

    private fun String.height(): Int = takeWhile { it.isDigit() }.toIntOrNull() ?: 0
}
