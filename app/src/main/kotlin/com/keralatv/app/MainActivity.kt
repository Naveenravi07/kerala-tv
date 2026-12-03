package com.keralatv.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.keralatv.app.data.CatalogLoader
import com.keralatv.app.data.Channel
import com.keralatv.app.data.PlaybackSource
import com.keralatv.app.data.SettingsStore
import com.keralatv.app.data.TextSize
import com.keralatv.app.data.circularStep
import com.keralatv.app.data.groupChannels
import com.keralatv.app.data.toPlaybackSource
import com.keralatv.app.ui.AppGradients
import com.keralatv.app.ui.AppTheme
import com.keralatv.app.ui.ChannelChoiceScreen
import com.keralatv.app.ui.HomeScreen
import com.keralatv.app.ui.PlayerScreen
import com.keralatv.app.ui.SettingsScreen
import com.keralatv.app.ui.YouTubeErrorScreen
import com.keralatv.app.ui.YouTubeLoadingScreen
import com.keralatv.app.ui.YouTubeUiState
import com.keralatv.app.util.VideoAppLauncher
import com.keralatv.app.util.YouTubeExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    /** Set from ACTION_VIEW (share / deep link) and consumed by the Compose tree. */
    private var pendingDeepLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingDeepLink = intent.dataString?.takeIf { YouTubeExtractor.isYouTubeUrl(it) }
        val settings = SettingsStore(this)

        setContent {
            var catalog by remember { mutableStateOf(CatalogLoader.load(this)) }
            var textSize by remember { mutableStateOf(settings.textSize) }
            var youtubePackage by remember { mutableStateOf(settings.youtubePackage) }
            var showSettings by remember { mutableStateOf(false) }
            var choosingId by remember { mutableStateOf<String?>(null) }
            var playingId by remember { mutableStateOf<String?>(null) }
            var playerVolume by remember { mutableFloatStateOf(1f) }
            var youtubeChannelId by remember { mutableStateOf<String?>(null) }
            var youtubeGenre by remember { mutableStateOf<String?>(null) }
            var youtubeUnavailable by remember { mutableStateOf(false) }
            var focusedChannelId by rememberSaveable { mutableStateOf<String?>(null) }
            var showSplash by remember { mutableStateOf(true) }

            var youtubeRequest by remember { mutableStateOf<String?>(null) }
            var extractionState by remember { mutableStateOf<YouTubeUiState>(YouTubeUiState.Idle) }
            var extractKey by remember { mutableIntStateOf(0) }

            LaunchedEffect(Unit) {
                val refreshed = CatalogLoader.refresh(this@MainActivity)
                // Don't swap the catalog while something is already playing; the next
                // launch will use the cache written by this refresh.
                if (refreshed != null && playingId == null && youtubeRequest == null) {
                    catalog = refreshed
                }
            }

            val groups = remember(catalog) { groupChannels(catalog) }
            val flatChannels = remember(groups) { groups.flatMap { it.channels }.distinctBy { it.id } }
            val videoApps = remember(showSettings) { VideoAppLauncher.installedApps(this) }

            fun startYouTube(url: String, channel: Channel?) {
                choosingId = null
                showSettings = false
                playingId = null
                youtubeUnavailable = false
                extractionState = YouTubeUiState.Loading
                youtubeRequest = url
                youtubeChannelId = channel?.id
                youtubeGenre = channel?.genre
                if (channel != null) focusedChannelId = channel.id
                extractKey += 1
            }

            fun stopYouTube() {
                youtubeRequest = null
                extractionState = YouTubeUiState.Idle
                youtubeChannelId = null
                youtubeGenre = null
            }

            fun playLive(channel: Channel) {
                youtubeRequest = null
                extractionState = YouTubeUiState.Idle
                youtubeChannelId = null
                youtubeGenre = null
                youtubeUnavailable = false
                choosingId = null
                focusedChannelId = channel.id
                playingId = channel.id
            }

            /** CH+/CH- while watching IPTV: next/previous playable channel in the same genre. */
            fun stepLive(step: Int) {
                val current = flatChannels.firstOrNull { it.id == playingId } ?: return
                groups.firstOrNull { it.title == current.genre }
                    ?.channels
                    .orEmpty()
                    .filter { it.streams.isNotEmpty() }
                    .circularStep(current.id, step)
                    ?.let { playLive(it) }
            }

            /** CH+/CH- while watching YouTube: stay on YouTube, same genre, wrapping around. */
            fun stepYouTube(step: Int) {
                val fallbackGenre = groups.firstOrNull { group ->
                    group.channels.any { it.yt != null }
                }?.title
                val pool = groups
                    .firstOrNull { it.title == (youtubeGenre ?: fallbackGenre) }
                    ?.channels
                    .orEmpty()
                    .filter { it.yt != null }
                    .ifEmpty { flatChannels.filter { it.yt != null } }
                pool.circularStep(youtubeChannelId, step)?.let { next ->
                    if (next.id != youtubeChannelId) startYouTube(next.yt!!, next)
                }
            }

            LaunchedEffect(pendingDeepLink) {
                pendingDeepLink?.let { url ->
                    pendingDeepLink = null
                    showSplash = false
                    startYouTube(url, channel = null)
                }
            }

            LaunchedEffect(youtubeRequest, extractKey) {
                val url = youtubeRequest
                if (url == null) {
                    extractionState = YouTubeUiState.Idle
                    return@LaunchedEffect
                }
                extractionState = YouTubeUiState.Loading
                extractionState = withContext(Dispatchers.IO) {
                    runCatching { YouTubeExtractor.extract(url) }.fold(
                        onSuccess = { YouTubeUiState.Ready(it) },
                        onFailure = { YouTubeUiState.Failed(it.friendlyMessage()) },
                    )
                }
            }

            fun openChannel(channel: Channel) {
                youtubeUnavailable = false
                focusedChannelId = channel.id
                // Any channel with a YouTube link gets a clear choice first.
                if (channel.yt != null) {
                    playingId = null
                    choosingId = channel.id
                } else {
                    playLive(channel)
                }
            }

            AppTheme(textSize = textSize) {
                if (showSplash) {
                    SplashScreen(onFinished = { showSplash = false })
                } else {
                    BackHandler(
                        enabled = playingId != null || choosingId != null || showSettings ||
                            youtubeRequest != null,
                    ) {
                        when {
                            playingId != null -> playingId = null
                            youtubeRequest != null -> stopYouTube()
                            choosingId != null -> {
                                choosingId = null
                                youtubeUnavailable = false
                            }
                            else -> showSettings = false
                        }
                    }

                    val playingIndex = flatChannels.indexOfFirst { it.id == playingId }
                    val choosingIndex = flatChannels.indexOfFirst { it.id == choosingId }
                    val chooserVisible = choosingIndex >= 0 && !showSettings
                    val readyVideo = (extractionState as? YouTubeUiState.Ready)?.video
                    val failedState = extractionState as? YouTubeUiState.Failed

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(if (chooserVisible) 12.dp else 0.dp),
                    ) {
                        when {
                            playingIndex >= 0 -> PlayerScreen(
                                source = flatChannels[playingIndex]
                                    .toPlaybackSource()
                                    .copy(canChangeChannel = true),
                                preferredYouTubePackage = youtubePackage,
                                volume = playerVolume,
                                onVolumeChange = { playerVolume = it },
                                onBack = { playingId = null },
                                onPreviousChannel = { stepLive(-1) },
                                onNextChannel = { stepLive(1) },
                            )

                            readyVideo != null -> PlayerScreen(
                                source = PlaybackSource(
                                    key = readyVideo.url,
                                    title = readyVideo.title,
                                    streams = readyVideo.streams,
                                    youtubeUrl = readyVideo.url,
                                    canChangeChannel = true,
                                ),
                                preferredYouTubePackage = youtubePackage,
                                volume = playerVolume,
                                onVolumeChange = { playerVolume = it },
                                onBack = { stopYouTube() },
                                onPreviousChannel = { stepYouTube(-1) },
                                onNextChannel = { stepYouTube(1) },
                                onRefresh = { extractKey += 1 },
                            )

                            extractionState is YouTubeUiState.Loading -> YouTubeLoadingScreen(
                                onBack = { stopYouTube() },
                            )

                            failedState != null -> YouTubeErrorScreen(
                                message = failedState.message,
                                onRetry = { extractKey += 1 },
                                onOpenInApp = {
                                    youtubeRequest?.let { url ->
                                        if (!VideoAppLauncher.open(this@MainActivity, url, youtubePackage)) {
                                            youtubeUnavailable = true
                                        }
                                    }
                                },
                                onBack = { stopYouTube() },
                            )

                            showSettings -> SettingsScreen(
                                textSize = textSize,
                                youtubePackage = youtubePackage,
                                videoApps = videoApps,
                                onTextSizeChange = {
                                    textSize = it
                                    settings.textSize = it
                                },
                                onYoutubePackageChange = {
                                    youtubePackage = it
                                    settings.youtubePackage = it
                                },
                                onBack = { showSettings = false },
                            )

                            else -> HomeScreen(
                                groups = groups,
                                focusedChannelId = focusedChannelId,
                                onFocusedChannelChange = { focusedChannelId = it },
                                onOpenChannel = { openChannel(it) },
                                onOpenSettings = { showSettings = true },
                            )
                        }
                    }

                    if (chooserVisible) {
                        val channel = flatChannels[choosingIndex]
                        ChannelChoiceScreen(
                            channel = channel,
                            hasLiveStream = channel.streams.isNotEmpty(),
                            youtubeAppLabel = VideoAppLauncher.preferredApp(this, youtubePackage)?.label,
                            youtubeUnavailable = youtubeUnavailable,
                            onWatchLive = {
                                choosingId = null
                                playLive(channel)
                            },
                            onWatchYouTube = {
                                val url = channel.yt
                                youtubeUnavailable = url == null ||
                                    !VideoAppLauncher.open(this, url, youtubePackage)
                            },
                            onWatchYouTubeHere = {
                                channel.yt?.let { startYouTube(it, channel) }
                            },
                            onBack = {
                                choosingId = null
                                youtubeUnavailable = false
                            },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingDeepLink = intent.dataString?.takeIf { YouTubeExtractor.isYouTubeUrl(it) }
    }
}

/** Keep extraction errors useful without leaking InnerTube internals to the TV screen. */
private fun Throwable.friendlyMessage(): String = when {
    this is IllegalArgumentException -> message ?: "That doesn't look like a YouTube link."
    message?.contains("bot", ignoreCase = true) == true ->
        "YouTube blocked this request. Try again later or use the video app."
    this is java.io.IOException -> "Couldn't reach YouTube. Check the connection and try again."
    else -> "YouTube may have changed its format. Try the video app instead."
}

@Composable
private fun SplashScreen(onFinished: () -> Unit) {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(900)
        visible = false
        delay(250)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppGradients.Screen),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(visible = visible, exit = fadeOut()) {
            // The full logo carries the "Kerala TV" wordmark, so it stands alone.
            Image(
                painter = painterResource(R.drawable.logo),
                contentDescription = "Kerala TV",
                modifier = Modifier.size(260.dp),
            )
        }
    }
}
