package com.keralatv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keralatv.app.data.Channel

/** Simple, plain-language chooser shown whenever a channel also has a YouTube link. */
@Composable
fun ChannelChoiceScreen(
    channel: Channel,
    hasLiveStream: Boolean,
    youtubeAppLabel: String?,
    youtubeUnavailable: Boolean,
    onWatchLive: () -> Unit,
    onWatchYouTube: () -> Unit,
    onBack: () -> Unit,
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(channel.id) { firstFocus.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppGradients.Screen)
            .padding(40.dp),
    ) {
        Text(
            text = "Kerala TV",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = AppColors.Accent,
        )

        Spacer(Modifier.height(36.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0x990B0F14), RoundedCornerShape(24.dp))
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = channel.name,
                fontSize = 38.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.Text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = if (hasLiveStream) {
                    "This channel has a YouTube link too. Choose how to watch."
                } else {
                    "This channel is on YouTube. Choose how to open it."
                },
                fontSize = 20.sp,
                color = AppColors.Muted,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(36.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hasLiveStream) {
                    TvButton(
                        text = "Watch live TV",
                        subtitle = "Plays here in Kerala TV",
                        onClick = onWatchLive,
                        modifier = Modifier.focusRequester(firstFocus),
                    )
                }
                TvButton(
                    text = "Watch on ${youtubeAppLabel ?: "YouTube"}",
                    subtitle = "Opens the video app",
                    onClick = onWatchYouTube,
                    modifier = if (hasLiveStream) Modifier else Modifier.focusRequester(firstFocus),
                )
            }

            if (youtubeUnavailable) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = "No video app found. Please install SmartTube or YouTube.",
                    fontSize = 18.sp,
                    color = AppColors.Danger,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(Modifier.height(36.dp))
            TvButton(text = "Back to channels", onClick = onBack)
        }
    }
}
