package com.seuapp.player.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimRepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seuapp.player.R
import com.seuapp.player.data.Track
import com.seuapp.player.playback.RepeatMode
import com.seuapp.player.ui.theme.OndaColors
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerSheet(
    track: Track,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    hasNext: Boolean,
    shuffleEnabled: Boolean,
    repeatMode: RepeatMode,
    sleepTimerRemainingMs: Long,
    equalizerEnabled: Boolean,
    isFavorite: Boolean,
    getCachedArtwork: (Track, Int) -> Bitmap?,
    loadArtwork: suspend (Track, Int) -> Bitmap?,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onSleepTimerClick: () -> Unit,
    onEqualizerClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isDragging by remember { mutableStateOf(false) }
    var dragPositionMs by remember { mutableLongStateOf(0L) }
    var rawAccentColor by remember(track.id) {
        mutableStateOf(extractAmbientAccentColor(getCachedArtwork(track, FULL_ARTWORK_PX)))
    }

    val ambientColor by animateColorAsState(
        targetValue = rawAccentColor,
        animationSpec = tween(durationMillis = 450),
        label = "ambientColor",
    )

    LaunchedEffect(track.id) {
        isDragging = false
    }

    val displayedPositionMs = if (isDragging) dragPositionMs else positionMs
    val safeDurationMs = durationMs.coerceAtLeast(1L)
    val fraction = (displayedPositionMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = OndaColors.Surface,
        scrimColor = Color.Black.copy(alpha = 0.65f),
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(color = OndaColors.Surface)
                    drawRect(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to ambientColor.copy(alpha = 0.28f),
                                0.40f to OndaColors.PrimaryContainer.copy(alpha = 0.14f),
                                0.80f to OndaColors.Surface,
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.24f),
                            radius = size.width * 1.15f,
                        ),
                    )
                }
                .padding(horizontal = 24.dp)
                .padding(top = 12.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Drag Pill
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(OndaColors.OnSurface.copy(alpha = 0.25f)),
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Collapse Chevron Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                        contentDescription = "Recolher reprodutor",
                        tint = OndaColors.OnSurface,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Large Centered Album Art (24dp corners) with Soft Colored Ambient Glow
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(316.dp)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    ambientColor.copy(alpha = 0.30f),
                                    Color.Transparent,
                                ),
                            ),
                            shape = CircleShape,
                        ),
                )

                AlbumArt(
                    track = track,
                    sizePx = FULL_ARTWORK_PX,
                    getCachedArtwork = getCachedArtwork,
                    loadArtwork = loadArtwork,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 304.dp)
                        .aspectRatio(1f),
                    cornerRadius = 24.dp,
                    placeholderIconSize = 72.dp,
                    shadowElevation = 18.dp,
                    onBitmapLoaded = { bmp ->
                        rawAccentColor = extractAmbientAccentColor(bmp)
                    },
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Left-Aligned Track Title & Muted Artist + Favorite Heart (Onda Spec)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.Start,
                ) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = OndaColors.OnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.titleMedium,
                        color = OndaColors.OnSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        painter = painterResource(
                            if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border,
                        ),
                        contentDescription = if (isFavorite) "Remover das favoritas" else "Favoritar faixa",
                        tint = if (isFavorite) OndaColors.Error else OndaColors.OnSurfaceVariant,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Android Native Wavy / Squiggly Progress Bar
            WavyProgressSlider(
                fraction = fraction,
                isPlaying = isPlaying && !isDragging,
                enabled = durationMs > 0L,
                onScrub = { newFraction ->
                    isDragging = true
                    dragPositionMs = (newFraction * safeDurationMs).toLong()
                },
                onScrubFinished = { finalFraction ->
                    val target = (finalFraction * safeDurationMs).toLong()
                    dragPositionMs = target
                    onSeek(target)
                    isDragging = false
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatDuration(displayedPositionMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = OndaColors.OnSurfaceVariant,
                )
                Text(
                    text = formatDuration(durationMs),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = OndaColors.OnSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Expressive Playback Controls with 72dp Squircle Play/Pause
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ModeControlButton(
                    iconRes = R.drawable.ic_shuffle,
                    contentDescription = if (shuffleEnabled) "Aleatório ativado" else "Ativar aleatório",
                    active = shuffleEnabled,
                    onClick = onToggleShuffle,
                )

                IconButton(
                    onClick = onPrevious,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_previous),
                        contentDescription = "Faixa anterior",
                        tint = OndaColors.OnSurface,
                        modifier = Modifier.size(34.dp),
                    )
                }

                // 72dp Material 3 Expressive Squircle Play/Pause Button (20dp corners)
                Surface(
                    onClick = onTogglePlayPause,
                    modifier = Modifier.size(72.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = OndaColors.Primary,
                    contentColor = OndaColors.OnPrimary,
                    shadowElevation = 8.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(
                                if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                            ),
                            contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                            tint = OndaColors.OnPrimary,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }

                IconButton(
                    onClick = onNext,
                    enabled = hasNext,
                    modifier = Modifier.size(48.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_skip_next),
                        contentDescription = "Próxima faixa",
                        tint = if (hasNext) {
                            OndaColors.OnSurface
                        } else {
                            OndaColors.OnSurfaceVariant.copy(alpha = 0.4f)
                        },
                        modifier = Modifier.size(34.dp),
                    )
                }

                ModeControlButton(
                    iconRes = if (repeatMode == RepeatMode.ONE) {
                        R.drawable.ic_repeat_one
                    } else {
                        R.drawable.ic_repeat
                    },
                    contentDescription = when (repeatMode) {
                        RepeatMode.OFF -> "Repetir desativado"
                        RepeatMode.ALL -> "Repetir tudo"
                        RepeatMode.ONE -> "Repetir faixa atual"
                    },
                    active = repeatMode != RepeatMode.OFF,
                    onClick = onCycleRepeatMode,
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Compact Utility Pills (Playlist, Sleep Timer, Equalizer)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                UtilityPillButton(
                    iconRes = R.drawable.ic_playlist_add,
                    label = "Playlist",
                    active = false,
                    onClick = onAddToPlaylistClick,
                )

                val timerActive = sleepTimerRemainingMs > 0L
                UtilityPillButton(
                    iconRes = R.drawable.ic_timer,
                    label = if (timerActive) formatDuration(sleepTimerRemainingMs) else "Timer",
                    active = timerActive,
                    onClick = onSleepTimerClick,
                )

                UtilityPillButton(
                    iconRes = R.drawable.ic_equalizer,
                    label = "EQ",
                    active = equalizerEnabled,
                    onClick = onEqualizerClick,
                )
            }
        }
    }
}

@Composable
private fun WavyProgressSlider(
    fraction: Float,
    isPlaying: Boolean,
    enabled: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var lastDraggedFraction by remember { mutableFloatStateOf(fraction) }

    val amplitudeFactor by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "waveAmplitude",
    )

    val phaseTransition = rememberInfiniteTransition(label = "wavePhase")
    val wavePhase by phaseTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = LinearEasing),
            repeatMode = AnimRepeatMode.Restart,
        ),
        label = "phase",
    )

    Canvas(
        modifier = modifier
            .height(28.dp)
            .onSizeChanged { size ->
                if (size.width > 0) widthPx = size.width.toFloat()
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val target = (offset.x / widthPx).coerceIn(0f, 1f)
                    onScrubFinished(target)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val target = (offset.x / widthPx).coerceIn(0f, 1f)
                        lastDraggedFraction = target
                        onScrub(target)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val target = (change.position.x / widthPx).coerceIn(0f, 1f)
                        lastDraggedFraction = target
                        onScrub(target)
                    },
                    onDragEnd = {
                        onScrubFinished(lastDraggedFraction)
                    },
                    onDragCancel = {
                        onScrubFinished(lastDraggedFraction)
                    },
                )
            },
    ) {
        val centerY = size.height / 2f
        val thumbX = (fraction.coerceIn(0f, 1f) * size.width)
        val remainingTrackStroke = 2.dp.toPx()
        val waveStroke = 3.dp.toPx()
        val maxAmplitude = 4.2.dp.toPx() * amplitudeFactor
        val wavelengthPx = 24.dp.toPx()
        val thumbWidth = 4.dp.toPx()
        val thumbHeight = 16.dp.toPx()

        // Remaining Straight Track
        if (thumbX < size.width) {
            drawLine(
                color = OndaColors.OnSurface.copy(alpha = 0.20f),
                start = Offset(thumbX, centerY),
                end = Offset(size.width, centerY),
                strokeWidth = remainingTrackStroke,
                cap = StrokeCap.Round,
            )
        }

        // Played Wavy Track
        if (thumbX > 1f) {
            val path = Path()
            val stepPx = 3f
            var x = 0f
            while (x <= thumbX) {
                val angle = (x / wavelengthPx) * (2.0 * PI).toFloat() + wavePhase
                val edgeTaper = ((thumbX - x) / (wavelengthPx * 0.45f)).coerceIn(0f, 1f)
                val y = centerY + sin(angle) * maxAmplitude * edgeTaper
                if (x == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                x += stepPx
            }
            path.lineTo(thumbX, centerY)

            drawPath(
                path = path,
                color = OndaColors.Primary,
                style = Stroke(
                    width = waveStroke,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                ),
            )
        }

        // Playhead Vertical Pill Thumb
        drawRoundRect(
            color = OndaColors.Primary,
            topLeft = Offset(
                x = (thumbX - thumbWidth / 2f).coerceIn(0f, size.width - thumbWidth),
                y = centerY - thumbHeight / 2f,
            ),
            size = Size(thumbWidth, thumbHeight),
            cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f),
        )
    }
}

@Composable
private fun UtilityPillButton(
    iconRes: Int,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val contentColor = if (active) OndaColors.Primary else OndaColors.OnSurfaceVariant
    val containerColor = if (active) {
        OndaColors.Primary.copy(alpha = 0.14f)
    } else {
        OndaColors.SurfaceContainer.copy(alpha = 0.85f)
    }
    val borderColor = if (active) {
        OndaColors.Primary.copy(alpha = 0.35f)
    } else {
        OndaColors.OnSurface.copy(alpha = 0.08f)
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(PaddingValues(horizontal = 14.dp, vertical = 8.dp)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = contentColor,
            )
        }
    }
}

@Composable
private fun ModeControlButton(
    iconRes: Int,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (active) OndaColors.Primary else OndaColors.OnSurfaceVariant

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.size(44.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(22.dp),
            )
        }
        Box(
            modifier = Modifier
                .size(4.dp)
                .clip(CircleShape)
                .background(if (active) OndaColors.Primary else Color.Transparent),
        )
    }
}

private const val FULL_ARTWORK_PX = 640
