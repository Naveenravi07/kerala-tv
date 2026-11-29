package com.keralatv.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keralatv.app.data.Channel
import com.keralatv.app.data.ChannelGroup
import com.keralatv.app.data.Grouping

@Composable
fun HomeScreen(
    grouping: Grouping,
    groups: List<ChannelGroup>,
    onGroupingChange: (Grouping) -> Unit,
    onOpenChannel: (Channel) -> Unit,
    onOpenSettings: () -> Unit,
) {
    // Focus the first channel so a remote press does something immediately on launch.
    val firstCardFocus = remember { FocusRequester() }
    LaunchedEffect(groups) { firstCardFocus.requestFocus() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppGradients.Screen),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 28.dp, end = 28.dp, top = 20.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text("Kerala TV", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
                Text("Pick a channel to watch", fontSize = 16.sp, color = AppColors.Muted)
            }

            Spacer(Modifier.weight(1f))

            TvButton(
                text = Grouping.GENRE.label,
                selected = grouping == Grouping.GENRE,
                onClick = { onGroupingChange(Grouping.GENRE) },
            )
            Spacer(Modifier.width(12.dp))
            TvButton(
                text = Grouping.ALPHABETICAL.label,
                selected = grouping == Grouping.ALPHABETICAL,
                onClick = { onGroupingChange(Grouping.ALPHABETICAL) },
            )
            Spacer(Modifier.width(12.dp))
            TvButton(text = "Settings", onClick = onOpenSettings)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 4.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            items(groups, key = { it.title }) { group ->
                ChannelRow(
                    group = group,
                    focusFirstCard = group == groups.firstOrNull(),
                    firstCardFocus = firstCardFocus,
                    onOpenChannel = onOpenChannel,
                )
            }
        }
    }
}

@Composable
private fun ChannelRow(
    group: ChannelGroup,
    focusFirstCard: Boolean,
    firstCardFocus: FocusRequester,
    onOpenChannel: (Channel) -> Unit,
) {
    Column {
        Text(
            text = group.title,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = AppColors.Accent,
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            modifier = Modifier.height(190.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(end = 28.dp),
        ) {
            items(group.channels, key = { it.id }) { channel ->
                ChannelCard(
                    channel = channel,
                    modifier = if (focusFirstCard && channel == group.channels.firstOrNull()) {
                        Modifier.focusRequester(firstCardFocus)
                    } else {
                        Modifier
                    },
                    onClick = { onOpenChannel(channel) },
                )
            }
        }
    }
}

@Composable
private fun ChannelCard(channel: Channel, modifier: Modifier = Modifier, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .width(224.dp)
            .height(180.dp)
            .clip(shape)
            .background(if (focused) AppColors.SurfaceFocused else AppColors.Surface)
            .border(if (focused) 8.dp else 2.dp, if (focused) AppColors.Accent else AppColors.Outline, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null, onClick = onClick)
            .padding(10.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            val context = LocalContext.current
            val logoId = remember(channel.logoRes) {
                channel.logoRes?.let { context.resources.getIdentifier(it, "drawable", context.packageName) }
                    ?.takeIf { it != 0 }
            }
            if (logoId != null) {
                Image(
                    painter = painterResource(id = logoId),
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(5.dp),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text(
                    text = channel.name,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = AppColors.Background,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(6.dp),
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = channel.name,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = AppColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = when {
                channel.streams.isNotEmpty() && channel.yt != null -> "Live TV + YouTube"
                channel.streams.isNotEmpty() -> "Live TV"
                channel.yt != null -> "YouTube"
                else -> "No stream today"
            },
            fontSize = 14.sp,
            color = AppColors.Muted,
        )
    }
}
