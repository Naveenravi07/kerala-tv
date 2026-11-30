package com.keralatv.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.keralatv.app.R
import com.keralatv.app.data.Channel
import kotlinx.coroutines.delay

/** Compact modal popup shown on top of the channel list when a channel has a YouTube link. */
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
    val quality = channel.streams.firstOrNull()?.quality
    val iptvSpec = if (quality.isNullOrBlank()) "Live IPTV" else "IPTV • $quality"
    val youtubeSpec = "HD in ${youtubeAppLabel ?: "YouTube"}"

    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .widthIn(max = 700.dp)
                    .shadow(24.dp, RoundedCornerShape(26.dp))
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF121A24))
                    .border(2.dp, Color(0x44FFFFFF), RoundedCornerShape(26.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .background(AppColors.Accent, RoundedCornerShape(20.dp))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "KERALA TV",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Background,
                    )
                }

                Spacer(Modifier.height(10.dp))

                Text(
                    text = channel.name,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.Text,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(6.dp))

                Text(
                    text = "Choose how to watch",
                    fontSize = 15.sp,
                    color = AppColors.Muted,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(14.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(AppColors.Accent, Color(0xFFE05252)),
                                start = Offset.Zero,
                                end = Offset.Infinite,
                            ),
                            RoundedCornerShape(2.dp),
                        ),
                )

                Spacer(Modifier.height(18.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (hasLiveStream) {
                        ChoiceCard(
                            icon = R.drawable.ic_set_top_box,
                            title = "Live TV",
                            subtitle = "Plays here in Kerala TV",
                            detail = iptvSpec,
                            tint = Color(0xFF5B8BD8),
                            onClick = onWatchLive,
                            modifier = Modifier.weight(1f),
                            autoFocus = true,
                        )
                    }
                    ChoiceCard(
                        icon = R.drawable.ic_youtube,
                        title = "YouTube",
                        subtitle = "Opens the video app",
                        detail = youtubeSpec,
                        tint = Color(0xFFE05252),
                        onClick = onWatchYouTube,
                        modifier = Modifier.weight(1f),
                        autoFocus = !hasLiveStream,
                    )
                }

                if (youtubeUnavailable) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "No video app found. Please install SmartTube or YouTube.",
                        fontSize = 14.sp,
                        color = AppColors.Danger,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(Modifier.height(16.dp))

                Text(
                    text = "Use ◀ ▶ to choose  •  OK to open",
                    fontSize = 13.sp,
                    color = AppColors.Muted,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(10.dp))
                TvButton(text = "Back", onClick = onBack, compact = true)
            }
        }
    }
}

@Composable
private fun ChoiceCard(
    icon: Int,
    title: String,
    subtitle: String,
    detail: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val cardFocus = remember { FocusRequester() }
    val shape = RoundedCornerShape(20.dp)

    LaunchedEffect(autoFocus) {
        if (autoFocus) {
            delay(500)
            cardFocus.requestFocus()
        }
    }

    val background = if (focused) {
        Brush.linearGradient(listOf(Color(0xFFF7FAFD), Color(0xFFDCE6F0)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF1B2635), Color(0xFF111A25)))
    }
    val foreground = if (focused) AppColors.Background else AppColors.Text
    val secondary = if (focused) Color(0xFF3C4A5A) else AppColors.Muted

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 158.dp)
            .clip(shape)
            .background(background)
            .border(
                width = if (focused) 6.dp else 2.dp,
                color = if (focused) AppColors.Accent else Color(0x44FFFFFF),
                shape = shape,
            )
            .focusRequester(cardFocus)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(if (focused) tint else tint.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(38.dp),
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = title,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = foreground,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(4.dp))

        Text(
            text = subtitle,
            fontSize = 14.sp,
            color = secondary,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = detail,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (focused) AppColors.Background else AppColors.Accent,
            textAlign = TextAlign.Center,
        )
    }
}
