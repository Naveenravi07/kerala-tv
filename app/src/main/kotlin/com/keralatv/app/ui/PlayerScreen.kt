package com.keralatv.app.ui

import android.content.Context
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.keralatv.app.data.Channel
import com.keralatv.app.data.StreamInfo
import com.keralatv.app.util.VideoAppLauncher

@Composable
@UnstableApi
fun PlayerScreen(
    channel: Channel,
    preferredYouTubePackage: String?,
    onBack: () -> Unit,
    onPreviousChannel: () -> Unit,
    onNextChannel: () -> Unit,
) {
    val context = LocalContext.current
    var streamIndex by remember(channel.id) { mutableIntStateOf(0) }
    var retryKey by remember(channel.id) { mutableIntStateOf(0) }
    var failedIndexes by remember(channel.id) { mutableStateOf(emptySet<Int>()) }
    var errorMessage by remember(channel.id) { mutableStateOf<String?>(null) }
    var noVideoApp by remember(channel.id) { mutableStateOf(false) }
    var isPlaying by remember(channel.id) { mutableStateOf(true) }

    val onFailure by rememberUpdatedState {
        failedIndexes = failedIndexes + streamIndex
        val next = ((streamIndex + 1) until channel.streams.size).firstOrNull { it !in failedIndexes }
        if (next != null) {
            errorMessage = null
            streamIndex = next
        } else {
            errorMessage = "This channel is not available right now. Please try again."
        }
    }

    val player = remember(channel.id, streamIndex, retryKey) {
        channel.streams.getOrNull(streamIndex)?.let { buildPlayer(context, it) }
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
            player.playWhenReady = true
            player.prepare()
            onDispose {
                player.removeListener(listener)
                player.release()
            }
        }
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

    val shownError = errorMessage ?: if (channel.streams.isEmpty()) {
        "This channel has no live stream right now."
    } else {
        null
    }

    // Start focus on the exit button, or on "Try again" when something went wrong.
    val backFocus = remember { FocusRequester() }
    val retryFocus = remember { FocusRequester() }
    LaunchedEffect(channel.id, shownError != null) {
        if (shownError == null) backFocus.requestFocus() else retryFocus.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        if (player != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setBackgroundColor(android.graphics.Color.BLACK)
                        isFocusable = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                        layoutParams = FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.MATCH_PARENT,
                            FrameLayout.LayoutParams.MATCH_PARENT,
                        )
                    }
                },
                update = { it.player = player },
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color(0xB3000000))
                .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            Text(channel.name, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }

        if (shownError == null) {
            // A small floating dock: four clear controls, nothing else covering the picture.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp),
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xE6141A21))
                        .border(2.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlayerControlButton(icon = "◀", label = "Previous", onClick = onPreviousChannel)
                    PlayerControlButton(
                        icon = if (isPlaying) "❚❚" else "▶",
                        label = if (isPlaying) "Pause" else "Play",
                        onClick = togglePlayback,
                    )
                    PlayerControlButton(icon = "▶", label = "Next", onClick = onNextChannel)
                    PlayerControlButton(
                        icon = "↩",
                        label = "Channels",
                        onClick = onBack,
                        modifier = Modifier.focusRequester(backFocus),
                    )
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
                        text = channel.name,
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
                            onClick = {
                                failedIndexes = emptySet()
                                errorMessage = null
                                noVideoApp = false
                                retryKey += 1
                            },
                            modifier = Modifier.focusRequester(retryFocus),
                        )
                        if (channel.yt != null) {
                            TvButton(
                                text = "Watch on YouTube",
                                onClick = {
                                    if (!VideoAppLauncher.open(
                                            context,
                                            channel.yt,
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
                            "Please install SmartTube or YouTube to watch this channel.",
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

@UnstableApi
private fun buildPlayer(context: Context, stream: StreamInfo): ExoPlayer {
    val dataSourceFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(stream.userAgent ?: "KeralaTV/1.0")
        .setAllowCrossProtocolRedirects(true)
    stream.referrer?.let { referrer ->
        dataSourceFactory.setDefaultRequestProperties(mapOf("Referer" to referrer))
    }

    return ExoPlayer.Builder(context)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
        .build()
        .apply { setMediaItem(MediaItem.fromUri(stream.url)) }
}
