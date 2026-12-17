package com.seuapp.player.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.seuapp.player.R
import com.seuapp.player.data.Track
import com.seuapp.player.ui.theme.OndaColors
import java.util.Locale

@Composable
fun AlbumArt(
    track: Track,
    sizePx: Int,
    getCachedArtwork: (Track, Int) -> Bitmap?,
    loadArtwork: suspend (Track, Int) -> Bitmap?,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 10.dp,
    placeholderIconSize: Dp = 22.dp,
    shadowElevation: Dp = 0.dp,
    placeholderColor: Color = OndaColors.SurfaceContainer,
    onBitmapLoaded: ((Bitmap?) -> Unit)? = null,
) {
    val bitmap by produceState(
        initialValue = getCachedArtwork(track, sizePx),
        key1 = track.id,
        key2 = sizePx,
    ) {
        if (value == null) {
            value = loadArtwork(track, sizePx)
        }
        onBitmapLoaded?.invoke(value)
    }

    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }
    val shape = RoundedCornerShape(cornerRadius)

    Surface(
        modifier = modifier,
        shape = shape,
        color = placeholderColor,
        shadowElevation = shadowElevation,
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Capa de ${track.title}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = OndaColors.OnSurfaceVariant,
                    modifier = Modifier.size(placeholderIconSize),
                )
            }
        }
    }
}

fun extractAmbientAccentColor(bitmap: Bitmap?): Color {
    if (bitmap == null || bitmap.width <= 0 || bitmap.height <= 0) {
        return OndaColors.Primary
    }

    return runCatching {
        val sample = Bitmap.createScaledBitmap(bitmap, 16, 16, true)
        val hsv = FloatArray(3)
        var weightedR = 0f
        var weightedG = 0f
        var weightedB = 0f
        var totalWeight = 0f

        for (y in 0 until sample.height) {
            for (x in 0 until sample.width) {
                val pixel = sample.getPixel(x, y)
                val r = AndroidColor.red(pixel)
                val g = AndroidColor.green(pixel)
                val b = AndroidColor.blue(pixel)
                AndroidColor.RGBToHSV(r, g, b, hsv)
                val saturation = hsv[1]
                val brightness = hsv[2]
                if (brightness < 0.14f) continue
                val weight = (saturation * saturation + 0.15f) * brightness
                weightedR += r * weight
                weightedG += g * weight
                weightedB += b * weight
                totalWeight += weight
            }
        }

        if (sample !== bitmap) {
            sample.recycle()
        }

        if (totalWeight <= 0f) {
            OndaColors.Primary
        } else {
            val avgColor = Color(
                red = (weightedR / totalWeight / 255f).coerceIn(0f, 1f),
                green = (weightedG / totalWeight / 255f).coerceIn(0f, 1f),
                blue = (weightedB / totalWeight / 255f).coerceIn(0f, 1f),
                alpha = 1f,
            )
            lerp(avgColor, OndaColors.Primary, 0.25f)
        }
    }.getOrDefault(OndaColors.Primary)
}

fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs.coerceAtLeast(0L)) / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
