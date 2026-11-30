package com.keralatv.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Three states, always obvious from across the room:
 *   normal  = dark pill, thin border
 *   selected = yellow pill (the current mode)
 *   focused = WHITE pill with a thick YELLOW ring
 * No ripple, no fade, no extra colours.
 */
@Composable
fun TvButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    subtitle: String? = null,
    compact: Boolean = false,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    val background = when {
        focused -> AppColors.Text
        selected -> AppColors.Accent
        else -> AppColors.Surface
    }
    val borderColor = if (focused || selected) AppColors.Accent else AppColors.Outline
    val contentColor = if (focused || selected) AppColors.Background else AppColors.Text

    Box(
        modifier = modifier
            .defaultMinSize(
                minWidth = if (compact) 96.dp else 148.dp,
                minHeight = if (compact) 48.dp else 64.dp,
            )
            .clip(shape)
            .background(background)
            .border(if (focused) 4.dp else 2.dp, borderColor, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                text = text,
                fontSize = if (compact) 16.sp else 20.sp,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                textAlign = TextAlign.Center,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    fontSize = 14.sp,
                    color = contentColor.copy(alpha = 0.78f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Compact icon-only action with the same three focus states as [TvButton]. */
@Composable
fun TvIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shape)
            .background(if (focused) AppColors.Text else AppColors.Surface)
            .border(if (focused) 4.dp else 2.dp, if (focused) AppColors.Accent else AppColors.Outline, shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) AppColors.Background else AppColors.Text,
            modifier = Modifier.size(24.dp),
        )
    }
}

/** One control in the compact player dock: icon on top, short label underneath. */
@Composable
fun PlayerControlButton(
    icon: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 72.dp, minHeight = 52.dp)
            .clip(shape)
            .background(if (focused) AppColors.Text else Color.Transparent)
            .border(
                width = if (focused) 3.dp else 1.dp,
                color = if (focused) AppColors.Accent else Color(0x44FFFFFF),
                shape = shape,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(interactionSource = null, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = icon,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = if (focused) AppColors.Background else AppColors.Text,
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = if (focused) AppColors.Background else AppColors.Muted,
            )
        }
    }
}
