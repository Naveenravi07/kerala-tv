package com.keralatv.app.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keralatv.app.data.Channel
import com.keralatv.app.data.ChannelGroup
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@Composable
fun HomeScreen(
    groups: List<ChannelGroup>,
    focusedChannelId: String?,
    onFocusedChannelChange: (String) -> Unit,
    onOpenChannel: (Channel) -> Unit,
    onOpenSettings: () -> Unit,
) {
    // Captured once per visit so D-pad focus changes don't yank the rows back to the focused card.
    val restoreId = remember(groups) {
        val known = groups.any { group -> group.channels.any { it.id == focusedChannelId } }
        if (known) focusedChannelId else groups.firstOrNull()?.channels?.firstOrNull()?.id
    }
    val listState = rememberLazyListState()
    LaunchedEffect(groups) {
        val groupIndex = groups.indexOfFirst { group ->
            group.channels.any { it.id == restoreId }
        }
        if (groupIndex >= 0) listState.scrollToItem(groupIndex)
    }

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
            HeaderLogo()
            Spacer(Modifier.width(8.dp))
            Text("Kerala TV", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)

            Spacer(Modifier.weight(1f))

            TvIconButton(
                icon = Icons.Filled.Settings,
                contentDescription = "Settings",
                onClick = onOpenSettings,
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 28.dp, end = 28.dp, top = 4.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            items(groups, key = { it.title }) { group ->
                ChannelRow(
                    group = group,
                    restoreId = restoreId,
                    onFocusedChannelChange = onFocusedChannelChange,
                    onOpenChannel = onOpenChannel,
                )
            }
        }
    }
}

@Composable
private fun HeaderLogo() {
    val context = LocalContext.current
    val logo = remember {
        runCatching {
            val options = BitmapFactory.Options().apply { inSampleSize = 4 }
            context.assets.open("logo.png").use {
                BitmapFactory.decodeStream(it, null, options)
            }?.asImageBitmap()
        }.getOrNull()
    }
    if (logo != null) {
        Image(
            bitmap = logo,
            contentDescription = null,
            modifier = Modifier.size(32.dp),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun ChannelRow(
    group: ChannelGroup,
    restoreId: String?,
    onFocusedChannelChange: (String) -> Unit,
    onOpenChannel: (Channel) -> Unit,
) {
    val rowState = rememberLazyListState()
    val density = LocalDensity.current
    val targetIndex = group.channels.indexOfFirst { it.id == restoreId }
    LaunchedEffect(targetIndex) {
        if (targetIndex > 0) {
            // Restore the last watched card near the middle so the card before it stays visible.
            val viewportWidth = snapshotFlow { rowState.layoutInfo.viewportSize.width }
                .first { it > 0 }
            val cardWidth = with(density) { 224.dp.toPx() }
            val centeredOffset = -((viewportWidth - cardWidth) / 2f).toInt()
            rowState.animateScrollToItem(targetIndex, centeredOffset)
        }
    }

    Column {
        Text(
            text = group.title,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = AppColors.Accent,
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            state = rowState,
            modifier = Modifier.height(190.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(end = 28.dp),
        ) {
            items(group.channels, key = { it.id }) { channel ->
                ChannelCard(
                    channel = channel,
                    restoreFocus = channel.id == restoreId,
                    onFocused = { onFocusedChannelChange(channel.id) },
                    onClick = { onOpenChannel(channel) },
                )
            }
        }
    }
}

@Composable
private fun ChannelCard(
    channel: Channel,
    restoreFocus: Boolean,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val cardFocus = remember { FocusRequester() }
    val shape = RoundedCornerShape(16.dp)

    // A short slide-in as each card is composed while the row scrolls.
    val density = LocalDensity.current
    val enterOffsetPx = with(density) { 32.dp.toPx() }
    var entered by remember { mutableStateOf(false) }
    val slideX by animateFloatAsState(
        targetValue = if (entered) 0f else enterOffsetPx,
        animationSpec = tween(durationMillis = 220),
        label = "channelCardSlide",
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "channelCardAlpha",
    )
    LaunchedEffect(Unit) { entered = true }

    LaunchedEffect(restoreFocus) {
        if (restoreFocus) {
            delay(150)
            cardFocus.requestFocus()
        }
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                translationX = slideX
                alpha = cardAlpha
            }
            .focusRequester(cardFocus)
            .width(224.dp)
            .height(180.dp)
            .clip(shape)
            .background(if (focused) AppColors.SurfaceFocused else AppColors.Surface)
            .border(if (focused) 4.dp else 2.dp, if (focused) AppColors.Accent else AppColors.Outline, shape)
            .onFocusChanged {
                focused = it.isFocused
                if (it.isFocused) onFocused()
            }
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
