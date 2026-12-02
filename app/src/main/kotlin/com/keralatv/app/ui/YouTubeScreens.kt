package com.keralatv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keralatv.app.util.YouTubeVideo

sealed interface YouTubeUiState {
    data object Idle : YouTubeUiState
    data object Loading : YouTubeUiState
    data class Ready(val video: YouTubeVideo) : YouTubeUiState
    data class Failed(val message: String) : YouTubeUiState
}

@Composable
fun YouTubeUrlScreen(
    initialUrl: String,
    onPlay: (String) -> Unit,
    onBack: () -> Unit,
) {
    var text by rememberSaveable(initialUrl) { mutableStateOf(initialUrl) }
    val fieldFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) { fieldFocus.requestFocus() }

    val play = {
        val url = text.trim()
        if (url.isNotBlank()) onPlay(url)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppGradients.Screen),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .widthIn(max = 720.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Play a YouTube link",
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.Text,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "youtube.com or youtu.be — the video plays here in Kerala TV.",
                fontSize = 18.sp,
                color = AppColors.Muted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(28.dp))
            TextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("YouTube URL") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(fieldFocus),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { play() }),
            )
            Spacer(Modifier.height(28.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvButton(text = "Play here", onClick = play)
                TvButton(text = "Back", onClick = onBack)
            }
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Tip: share a YouTube link to Kerala TV from another app and it opens here.",
                fontSize = 15.sp,
                color = AppColors.Muted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun YouTubeLoadingScreen(onBack: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppGradients.Screen),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = AppColors.Accent)
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Getting the stream from YouTube…",
                fontSize = 24.sp,
                color = AppColors.Text,
            )
            Spacer(Modifier.height(36.dp))
            TvButton(text = "Cancel", onClick = onBack, compact = true)
        }
    }
}

@Composable
fun YouTubeErrorScreen(
    message: String,
    onRetry: () -> Unit,
    onOpenInApp: (() -> Unit)?,
    onBack: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppGradients.Screen),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Couldn't play this YouTube video",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = AppColors.Text,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = message,
                fontSize = 20.sp,
                color = AppColors.Muted,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(36.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvButton(text = "Try again", onClick = onRetry)
                if (onOpenInApp != null) {
                    TvButton(text = "Open in video app", onClick = onOpenInApp)
                }
                TvButton(text = "Back", onClick = onBack)
            }
        }
    }
}
