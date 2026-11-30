package com.keralatv.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import com.keralatv.app.data.CatalogLoader
import com.keralatv.app.data.Channel
import com.keralatv.app.data.Grouping
import com.keralatv.app.data.SettingsStore
import com.keralatv.app.data.groupChannels
import com.keralatv.app.ui.AppTheme
import com.keralatv.app.ui.ChannelChoiceScreen
import com.keralatv.app.ui.HomeScreen
import com.keralatv.app.ui.PlayerScreen
import com.keralatv.app.ui.SettingsScreen
import com.keralatv.app.util.VideoAppLauncher

class MainActivity : ComponentActivity() {

    @UnstableApi
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = SettingsStore(this)

        setContent {
            val catalog = remember { CatalogLoader.load(this) }
            var grouping by remember { mutableStateOf(settings.grouping) }
            var bigText by remember { mutableStateOf(settings.bigText) }
            var youtubePackage by remember { mutableStateOf(settings.youtubePackage) }
            var showSettings by remember { mutableStateOf(false) }
            var choosingId by remember { mutableStateOf<String?>(null) }
            var playingId by remember { mutableStateOf<String?>(null) }
            var youtubeUnavailable by remember { mutableStateOf(false) }

            val groups = remember(catalog, grouping) { groupChannels(catalog, grouping) }
            val flatChannels = remember(groups) { groups.flatMap { it.channels }.distinctBy { it.id } }
            val videoApps = remember(showSettings) { VideoAppLauncher.installedApps(this) }

            fun openChannel(channel: Channel) {
                youtubeUnavailable = false
                // Any channel with a YouTube link gets a clear choice first.
                if (channel.yt != null) {
                    playingId = null
                    choosingId = channel.id
                } else {
                    choosingId = null
                    playingId = channel.id
                }
            }

            AppTheme(bigText = bigText) {
                BackHandler(enabled = playingId != null || choosingId != null || showSettings) {
                    when {
                        playingId != null -> playingId = null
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

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(if (chooserVisible) 12.dp else 0.dp),
                ) {
                    when {
                        playingIndex >= 0 -> PlayerScreen(
                            channel = flatChannels[playingIndex],
                            preferredYouTubePackage = youtubePackage,
                            onBack = { playingId = null },
                            onPreviousChannel = {
                                if (playingIndex > 0) openChannel(flatChannels[playingIndex - 1])
                            },
                            onNextChannel = {
                                if (playingIndex < flatChannels.lastIndex) {
                                    openChannel(flatChannels[playingIndex + 1])
                                }
                            },
                        )

                        showSettings -> SettingsScreen(
                            grouping = grouping,
                            bigText = bigText,
                            youtubePackage = youtubePackage,
                            videoApps = videoApps,
                            onGroupingChange = {
                                grouping = it
                                settings.grouping = it
                            },
                            onBigTextChange = {
                                bigText = it
                                settings.bigText = it
                            },
                            onYoutubePackageChange = {
                                youtubePackage = it
                                settings.youtubePackage = it
                            },
                            onBack = { showSettings = false },
                        )

                        else -> HomeScreen(
                            grouping = grouping,
                            groups = groups,
                            onGroupingChange = {
                                grouping = it
                                settings.grouping = it
                            },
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
                            playingId = channel.id
                        },
                        onWatchYouTube = {
                            val url = channel.yt
                            youtubeUnavailable = url == null ||
                                !VideoAppLauncher.open(this, url, youtubePackage)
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
