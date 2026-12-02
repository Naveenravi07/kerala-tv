package com.keralatv.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
    onWatchYouTubeHere: () -> Unit,
    onBack: () -> Unit,
) {
    val quality = channel.streams.firstOrNull()?.quality
    val iptvSpec = if (quality.isNullOrBlank()) "Live IPTV" else "IPTV • $quality"
    val youtubeSpec = "Hold for ${youtubeAppLabel ?: "YouTube"}"

    val liveFocus = remember { FocusRequester() }
    val youtubeFocus = remember { FocusRequester() }
    // Once the user focuses anything, the delayed default focus must not steal it back.
    var focusClaimed by remember { mutableStateOf(false) }
    LaunchedEffect(channel.id) {
        focusClaimed = false
        delay(150)
        if (!focusClaimed) {
            (if (hasLiveStream) liveFocus else youtubeFocus).requestFocus()
        }
    }

    Dialog(
        onDismissRequest = onBack,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .widthIn(max = 520.dp)
                    .shadow(16.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color(0xFF121A24))
                    .border(2.dp, Color(0x44FFFFFF), RoundedCornerShape(20.dp))
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .background(AppColors.Accent, RoundedCornerShape(14.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "KERALA TV",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AppColors.Background,
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    text = channel.name,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.Text,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "Choose how to watch",
                    fontSize = 13.sp,
                    color = AppColors.Muted,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(10.dp))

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

                Spacer(Modifier.height(12.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                            focusRequester = liveFocus,
                            onFocused = { focusClaimed = true },
                        )
                    }
                    ChoiceCard(
                        icon = R.drawable.ic_set_top_box,
                        title = "YouTube",
                        subtitle = "Tap to play here",
                        detail = "Youtube .1080p",
                        tint = AppColors.Accent,
                        onClick = onWatchYouTubeHere,
                        onLongClick = onWatchYouTube,
                        modifier = Modifier.weight(1f),
                        focusRequester = youtubeFocus,
                        onFocused = { focusClaimed = true },
                    )
                }

                if (youtubeUnavailable) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "No video app found. Please install SmartTube or YouTube.",
                        fontSize = 13.sp,
                        color = AppColors.Danger,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(Modifier.height(12.dp))

                Spacer(Modifier.height(8.dp))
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
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    val background = if (focused) {
        Brush.linearGradient(listOf(Color(0xFFF7FAFD), Color(0xFFDCE6F0)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF1B2635), Color(0xFF111A25)))
    }
    val foreground = if (focused) AppColors.Background else AppColors.Text
    val secondary = if (focused) Color(0xFF3C4A5A) else AppColors.Muted

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = 126.dp)
            .clip(shape)
            .background(background)
            .border(
                width = if (focused) 3.dp else 2.dp,
                color = if (focused) AppColors.Accent else Color(0x44FFFFFF),
                shape = shape,
            )
            .focusRequester(focusRequester)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
            // combinedClickable handles touch long-press and D-pad "hold OK" for us.
            .combinedClickable(
                interactionSource = null,
                indication = null,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (focused) tint else tint.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = foreground,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(3.dp))

        Text(
            text = subtitle,
            fontSize = 12.sp,
            color = secondary,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = detail,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = if (focused) AppColors.Background else AppColors.Accent,
            textAlign = TextAlign.Center,
        )
    }
}
