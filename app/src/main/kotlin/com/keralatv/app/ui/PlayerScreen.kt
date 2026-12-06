package com.keralatv.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEvent as ComposeKeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.dash.manifest.DashManifestParser
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.keralatv.app.data.PlaybackSource
import com.keralatv.app.data.StreamInfo
import com.keralatv.app.util.VideoAppLauncher
import java.io.ByteArrayInputStream
import kotlinx.coroutines.delay

private const val CONTROLS_TIMEOUT_MS = 3_000L
private const val VOLUME_STEP = 0.1f

private val RevealKeys = setOf(
    KeyEvent.KEYCODE_DPAD_UP,
    KeyEvent.KEYCODE_DPAD_DOWN,
    KeyEvent.KEYCODE_DPAD_LEFT,
    KeyEvent.KEYCODE_DPAD_RIGHT,
    KeyEvent.KEYCODE_DPAD_CENTER,
    KeyEvent.KEYCODE_ENTER,
)

private val VolumeUpKeys = setOf(KeyEvent.KEYCODE_VOLUME_UP)
private val VolumeDownKeys = setOf(KeyEvent.KEYCODE_VOLUME_DOWN)

// Many TV remotes send PAGE or MEDIA keys instead of dedicated CH+/CH- keys.
private val ChannelUpKeys = setOf(
    KeyEvent.KEYCODE_CHANNEL_UP,
    KeyEvent.KEYCODE_PAGE_UP,
    KeyEvent.KEYCODE_MEDIA_NEXT,
)
private val ChannelDownKeys = setOf(
    KeyEvent.KEYCODE_CHANNEL_DOWN,
    KeyEvent.KEYCODE_PAGE_DOWN,
    KeyEvent.KEYCODE_MEDIA_PREVIOUS,
)

/** One player for both the bundled IPTV streams and freshly extracted YouTube streams. */
@Composable
@UnstableApi
fun PlayerScreen(
    source: PlaybackSource,
    preferredYouTubePackage: String?,
    volume: Float = 1f,
    onVolumeChange: (Float) -> Unit = {},
    onBack: () -> Unit,
    onPreviousChannel: (() -> Unit)? = null,
    onNextChannel: (() -> Unit)? = null,
    /** Re-extract a YouTube URL instead of replaying an expired signed stream URL. */
    onRefresh: (() -> Unit)? = null,
) {
    val context = LocalContext.current

    // The TV's own screen timeout must not put the display to sleep during playback.
    val activity = context.findActivity()
    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    var streamIndex by remember(source.key) { mutableIntStateOf(0) }
    var retryKey by remember(source.key) { mutableIntStateOf(0) }
    var failedIndexes by remember(source.key) { mutableStateOf(emptySet<Int>()) }
    var errorMessage by remember(source.key) { mutableStateOf<String?>(null) }
    var noVideoApp by remember(source.key) { mutableStateOf(false) }
    var isPlaying by remember(source.key) { mutableStateOf(true) }

    val onFailure by rememberUpdatedState {
        failedIndexes = failedIndexes + streamIndex
        val next = ((streamIndex + 1) until source.streams.size).firstOrNull { it !in failedIndexes }
        if (next != null) {
            errorMessage = null
            streamIndex = next
        } else {
            errorMessage = if (source.youtubeUrl != null) {
                "This video could not be played. YouTube may be blocking the request."
            } else {
                "This channel is not available right now. Please try again."
            }
        }
    }

    val player = remember(source.key, streamIndex, retryKey) {
        source.streams.getOrNull(streamIndex)?.let { buildPlayer(context, it) }
    }

    // Leaving the app (HOME, switching apps, another activity) does not remove this
    // composable, so the player would otherwise keep playing audio in the background.
    // Pause on ON_PAUSE and resume on ON_RESUME only if playback was active before.
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentPlayer by rememberUpdatedState(player)
    var appPaused by remember { mutableStateOf(false) }
    var resumeOnReturn by remember { mutableStateOf(false) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> {
                    appPaused = true
                    // playWhenReady also covers a player that is still buffering.
                    resumeOnReturn = currentPlayer?.playWhenReady == true
                    currentPlayer?.pause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    appPaused = false
                    if (resumeOnReturn) {
                        resumeOnReturn = false
                        currentPlayer?.play()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(player) {
        if (player == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) = onFailure()
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) onFailure()
                }

                override fun onIsPlayingChanged(playing: Boolean) {
                    isPlaying = playing
                }
            }
            player.addListener(listener)
            // A stream retry can replace the player while the app is in the background;
            // keep the new one paused instead of starting audio behind the home screen.
            player.playWhenReady = !appPaused
            player.prepare()
            onDispose {
                player.removeListener(listener)
                player.release()
            }
        }
    }

    // Volume is app-wide so it survives channel and IPTV/YouTube switches.
    LaunchedEffect(player, volume) {
        player?.volume = volume.coerceIn(0f, 1f)
    }

    val togglePlayback: () -> Unit = {
        player?.let { p ->
            if (p.isPlaying) {
                p.pause()
                isPlaying = false
            } else {
                p.play()
                isPlaying = true
            }
        }
    }

    val retry: () -> Unit = {
        failedIndexes = emptySet()
        errorMessage = null
        noVideoApp = false
        if (onRefresh != null) onRefresh() else retryKey += 1
    }

    val shownError = errorMessage ?: if (source.streams.isEmpty()) {
        if (source.youtubeUrl != null) {
            "No playable streams were found for this video."
        } else {
            "This channel has no live stream right now."
        }
    } else {
        null
    }

    val backFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    val rootFocus = remember { FocusRequester() }
    var controlsVisible by remember(source.key) { mutableStateOf(true) }
    var interactionTick by remember(source.key) { mutableIntStateOf(0) }
    var resizeMode by remember(source.key) { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }

    val resizeLabel = when (resizeMode) {
        AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
        AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fill"
        else -> "Fit"
    }

    fun revealControls() {
        controlsVisible = true
        interactionTick += 1
    }

    fun cycleResizeMode() {
        resizeMode = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        revealControls()
    }

    fun changeVolume(delta: Float) {
        onVolumeChange((volume + delta).coerceIn(0f, 1f))
    }

    val onPlayerKey: (ComposeKeyEvent) -> Boolean = { event ->
        val keyCode = event.nativeKeyEvent.keyCode
        val isFirstPress = event.nativeKeyEvent.repeatCount == 0
        when {
            event.type != KeyEventType.KeyDown -> false
            keyCode in VolumeDownKeys -> {
                changeVolume(-VOLUME_STEP)
                true
            }
            keyCode in VolumeUpKeys -> {
                changeVolume(VOLUME_STEP)
                true
            }
            keyCode in ChannelUpKeys -> {
                if (isFirstPress) onNextChannel?.invoke()
                onNextChannel != null
            }
            keyCode in ChannelDownKeys -> {
                if (isFirstPress) onPreviousChannel?.invoke()
                onPreviousChannel != null
            }
            keyCode in RevealKeys -> {
                if (shownError == null) revealControls()
                false
            }
            else -> false
        }
    }

    LaunchedEffect(source.key, shownError != null) {
        if (shownError != null) {
            controlsVisible = false
            retryFocus.requestFocus()
        } else {
            revealControls()
        }
    }

    LaunchedEffect(interactionTick, source.key, shownError) {
        if (shownError != null) return@LaunchedEffect
        delay(CONTROLS_TIMEOUT_MS)
        controlsVisible = false
    }

    LaunchedEffect(controlsVisible, shownError) {
        if (shownError != null) return@LaunchedEffect
        if (controlsVisible) backFocus.requestFocus() else rootFocus.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(rootFocus)
            .focusable(true)
            .onPreviewKeyEvent(onPlayerKey)
            .onKeyEvent(onPlayerKey),
    ) {
        if (player != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        this.resizeMode = resizeMode
                        setBackgroundColor(android.graphics.Color.BLACK)
                        isFocusable = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { view ->
                    view.player = player
                    view.resizeMode = resizeMode
                },
            )
        }

        if (shownError == null) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xB3000000))
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                ) {
                    Text(
                        source.title,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
            }
        }

        if (shownError == null) {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                Box(modifier = Modifier.padding(bottom = 12.dp)) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xE6141A21))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(16.dp))
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (source.canChangeChannel) {
                            onPreviousChannel?.let {
                                PlayerControlButton(icon = "◀◀", label = "Previous", onClick = it)
                            }
                        }
                        PlayerControlButton(
                            icon = if (isPlaying) "❚❚" else "▶",
                            label = if (isPlaying) "Pause" else "Play",
                            onClick = togglePlayback,
                        )
                        if (source.canChangeChannel) {
                            onNextChannel?.let {
                                PlayerControlButton(icon = "▶▶", label = "Next", onClick = it)
                            }
                        }
                        PlayerControlButton(
                            icon = "⤢",
                            label = resizeLabel,
                            onClick = { cycleResizeMode() },
                        )
                        PlayerControlButton(
                            icon = "↩",
                            label = if (source.canChangeChannel) "Channels" else "Back",
                            onClick = onBack,
                            modifier = Modifier.focusRequester(backFocus),
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xEE0B0F14)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(48.dp),
                ) {
                    Text(
                        text = source.title,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = shownError,
                        fontSize = 26.sp,
                        color = AppColors.Muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(32.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TvButton(
                            text = "Try again",
                            onClick = retry,
                            modifier = Modifier.focusRequester(retryFocus),
                        )
                        if (source.youtubeUrl != null) {
                            TvButton(
                                text = "Open in video app",
                                onClick = {
                                    if (!VideoAppLauncher.open(
                                            context,
                                            source.youtubeUrl,
                                            preferredYouTubePackage,
                                        )
                                    ) {
                                        noVideoApp = true
                                    }
                                },
                            )
                        }
                    }
                    if (noVideoApp) {
                        Spacer(Modifier.height(20.dp))
                        Text(
                            "Please install SmartTube or YouTube to watch this video.",
                            fontSize = 20.sp,
                            color = AppColors.Danger,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Spacer(Modifier.height(28.dp))
                    TvButton(text = "Back to channels", onClick = onBack)
                }
            }
        }
    }
}

/** Compose's context is often a wrapper, so unwrap it to reach the hosting activity's window. */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@UnstableApi
private fun buildPlayer(context: Context, stream: StreamInfo): ExoPlayer {
    val dataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(stream.userAgent ?: "KeralaTV/1.0")
        .setAllowCrossProtocolRedirects(true)
    stream.referrer?.let { referrer ->
        dataSourceFactory.setDefaultRequestProperties(mapOf("Referer" to referrer))
    }
    val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

    // Adaptive YouTube formats are video-only: mux their generated DASH audio into the
    // generated DASH video. Everything else (HLS, remote DASH, plain IPTV URLs) keeps
    // going through the DefaultMediaSourceFactory as before.
    val mediaSource = stream.dashManifest?.takeIf { it.isNotBlank() }?.let { manifest ->
        val videoSource = dashMediaSource(dataSourceFactory, manifest, stream.url)
        val audioSource = stream.audioDashManifest?.takeIf { it.isNotBlank() }?.let { audio ->
            dashMediaSource(dataSourceFactory, audio, stream.url)
        }
        if (audioSource != null) MergingMediaSource(videoSource, audioSource) else videoSource
    } ?: mediaSourceFactory.createMediaSource(MediaItem.fromUri(stream.url))

    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(mediaSourceFactory)
        .build()
        .apply { setMediaSource(mediaSource) }
}

@UnstableApi
private fun dashMediaSource(
    dataSourceFactory: DefaultHttpDataSource.Factory,
    manifestXml: String,
    url: String,
): MediaSource {
    val uri = Uri.parse(url)
    val manifest = DashManifestParser().parse(
        uri,
        ByteArrayInputStream(manifestXml.toByteArray(Charsets.UTF_8)),
    )
    return DashMediaSource.Factory(dataSourceFactory)
        .createMediaSource(manifest, MediaItem.fromUri(uri))
}
