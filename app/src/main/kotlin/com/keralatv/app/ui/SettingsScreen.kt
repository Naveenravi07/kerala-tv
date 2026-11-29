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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.keralatv.app.data.Grouping
import com.keralatv.app.util.VideoApp

@Composable
fun SettingsScreen(
    grouping: Grouping,
    bigText: Boolean,
    youtubePackage: String?,
    videoApps: List<VideoApp>,
    onGroupingChange: (Grouping) -> Unit,
    onBigTextChange: (Boolean) -> Unit,
    onYoutubePackageChange: (String?) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppGradients.Screen)
            .padding(36.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Settings", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
            Spacer(Modifier.weight(1f))
            TvButton(text = "Back", onClick = onBack)
        }

        Spacer(Modifier.height(28.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(32.dp),
        ) {
            item {
                SettingBlock(title = "Channel groups") {
                    TvButton(
                        text = Grouping.GENRE.label,
                        subtitle = "News, Entertainment, Movies…",
                        selected = grouping == Grouping.GENRE,
                        onClick = { onGroupingChange(Grouping.GENRE) },
                    )
                    TvButton(
                        text = Grouping.ALPHABETICAL.label,
                        subtitle = "A–E, F–J, K–O…",
                        selected = grouping == Grouping.ALPHABETICAL,
                        onClick = { onGroupingChange(Grouping.ALPHABETICAL) },
                    )
                }
            }

            item {
                SettingBlock(title = "Text size") {
                    TvButton(
                        text = "Normal",
                        selected = !bigText,
                        onClick = { onBigTextChange(false) },
                    )
                    TvButton(
                        text = "Bigger",
                        selected = bigText,
                        onClick = { onBigTextChange(true) },
                    )
                }
            }

            item {
                SettingBlock(title = "App for YouTube channels") {
                    TvButton(
                        text = "Automatic",
                        subtitle = "SmartTube first, then YouTube",
                        selected = youtubePackage == null,
                        onClick = { onYoutubePackageChange(null) },
                    )
                    videoApps.forEach { app ->
                        TvButton(
                            text = app.label,
                            subtitle = "Installed",
                            selected = youtubePackage == app.packageName,
                            onClick = { onYoutubePackageChange(app.packageName) },
                        )
                    }
                    if (videoApps.isEmpty()) {
                        Text(
                            "No video app found. Install SmartTube or YouTube to watch YouTube-only channels.",
                            fontSize = 20.sp,
                            color = AppColors.Muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingBlock(title: String, content: @Composable () -> Unit) {
    Column {
        Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = AppColors.Accent)
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { content() }
    }
}
