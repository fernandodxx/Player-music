package com.seuapp.player.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seuapp.player.data.Track
import com.seuapp.player.ui.theme.OndaColors

@Composable
fun TrackItem(
    track: Track,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    getCachedArtwork: (Track, Int) -> Bitmap?,
    loadArtwork: suspend (Track, Int) -> Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingActionIcon: Int? = null,
    trailingActionDescription: String? = null,
    trailingActionTint: Color = OndaColors.OnSurfaceVariant,
    onTrailingActionClick: (() -> Unit)? = null,
) {
    val containerColor = if (isCurrentTrack) {
        OndaColors.SurfaceContainerHigh
    } else {
        Color.Transparent
    }
    val rowShape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(rowShape)
            .background(containerColor)
            .clickable(onClick = onClick)
            .padding(
                start = 12.dp,
                end = if (trailingActionIcon != null) 4.dp else 12.dp,
                top = 8.dp,
                bottom = 8.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp)),
        ) {
            AlbumArt(
                track = track,
                sizePx = LIST_THUMBNAIL_PX,
                getCachedArtwork = getCachedArtwork,
                loadArtwork = loadArtwork,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 10.dp,
                placeholderIconSize = 22.dp,
            )

            if (isCurrentTrack) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(OndaColors.Surface.copy(alpha = 0.62f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PlayingEqualizerBars(isPlaying = isPlaying)
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (isCurrentTrack) OndaColors.Primary else OndaColors.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(1.dp))

            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = OndaColors.OnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = formatDuration(track.duration),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = if (isCurrentTrack) OndaColors.Primary else OndaColors.OnSurfaceVariant,
        )

        if (trailingActionIcon != null && onTrailingActionClick != null) {
            IconButton(
                onClick = onTrailingActionClick,
                modifier = Modifier.size(38.dp),
            ) {
                Icon(
                    painter = painterResource(trailingActionIcon),
                    contentDescription = trailingActionDescription,
                    tint = trailingActionTint,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun PlayingEqualizerBars(isPlaying: Boolean) {
    val barHeights = if (isPlaying) {
        val transition = rememberInfiniteTransition(label = "eqBars")
        val bar1 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 380, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "bar1",
        )
        val bar2 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 310, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(160),
            ),
            label = "bar2",
        )
        val bar3 by transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 430, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(280),
            ),
            label = "bar3",
        )
        listOf(bar1, bar2, bar3)
    } else {
        listOf(0.4f, 0.65f, 0.45f)
    }

    Row(
        modifier = Modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        barHeights.forEach { fraction ->
            Box(
                modifier = Modifier
                    .width(3.5.dp)
                    .fillMaxHeight(fraction)
                    .clip(CircleShape)
                    .background(OndaColors.Primary),
            )
        }
    }
}

private const val LIST_THUMBNAIL_PX = 160
