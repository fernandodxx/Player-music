package com.seuapp.player.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seuapp.player.R
import com.seuapp.player.data.Track
import com.seuapp.player.playback.EqualizerBand
import com.seuapp.player.playback.EqualizerState
import com.seuapp.player.ui.PlaylistItem
import com.seuapp.player.ui.theme.OndaColors
import kotlin.math.roundToInt

private val DialogShape = RoundedCornerShape(24.dp)

@Composable
fun CreatePlaylistDialog(
    title: String = "Nova playlist",
    confirmLabel: String = "Criar",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = OndaColors.SurfaceContainer,
        titleContentColor = OndaColors.OnSurface,
        textContentColor = OndaColors.OnSurfaceVariant,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome da playlist") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val clean = name.trim()
                    if (clean.isNotEmpty()) {
                        onConfirm(clean)
                    }
                },
                enabled = name.trim().isNotEmpty(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar", color = OndaColors.OnSurfaceVariant)
            }
        },
    )
}

@Composable
fun AddToPlaylistDialog(
    track: Track,
    playlists: List<PlaylistItem>,
    onSelectPlaylist: (String) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var showCreateInline by remember { mutableStateOf(false) }

    if (showCreateInline) {
        CreatePlaylistDialog(
            title = "Nova playlist",
            confirmLabel = "Criar e adicionar",
            onConfirm = { name ->
                onCreateAndAdd(name)
                onDismiss()
            },
            onDismiss = { showCreateInline = false },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = OndaColors.SurfaceContainer,
        titleContentColor = OndaColors.OnSurface,
        textContentColor = OndaColors.OnSurfaceVariant,
        title = {
            Column {
                Text("Adicionar à playlist", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = OndaColors.OnSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showCreateInline = true }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        tint = OndaColors.Primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Nova playlist",
                        style = MaterialTheme.typography.titleMedium,
                        color = OndaColors.Primary,
                    )
                }

                if (playlists.isNotEmpty()) {
                    HorizontalDivider(color = OndaColors.OutlineVariant)
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                    ) {
                        items(items = playlists, key = { it.id }) { playlist ->
                            val alreadyAdded = track.id in playlist.trackIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !alreadyAdded) {
                                        onSelectPlaylist(playlist.id)
                                        onDismiss()
                                    }
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_playlist_play),
                                    contentDescription = null,
                                    tint = OndaColors.OnSurfaceVariant,
                                    modifier = Modifier.size(22.dp),
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = playlist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = OndaColors.OnSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = if (playlist.trackCount == 1) "1 faixa" else "${playlist.trackCount} faixas",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = OndaColors.OnSurfaceVariant,
                                    )
                                }
                                if (alreadyAdded) {
                                    Text(
                                        text = "Já está",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OndaColors.Primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        },
    )
}

@Composable
fun SleepTimerDialog(
    remainingMs: Long,
    onSelectMinutes: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = listOf(5, 15, 30, 45, 60, 90)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = OndaColors.SurfaceContainer,
        titleContentColor = OndaColors.OnSurface,
        textContentColor = OndaColors.OnSurfaceVariant,
        title = { Text("Timer de sono", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (remainingMs > 0L) {
                    Text(
                        text = "Pausará em ${formatDuration(remainingMs)}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = OndaColors.Primary,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                } else {
                    Text(
                        text = "Escolha em quantos minutos pausar a reprodução automaticamente:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OndaColors.OnSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                presets.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { minutes ->
                            FilledTonalButton(
                                onClick = {
                                    onSelectMinutes(minutes)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = OndaColors.SurfaceContainerHigh,
                                    contentColor = OndaColors.OnSurface,
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("$minutes min")
                            }
                        }
                    }
                }

                if (remainingMs > 0L) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            onSelectMinutes(0)
                            onDismiss()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Cancelar timer", color = OndaColors.Error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        },
    )
}

@Composable
fun EqualizerDialog(
    equalizer: EqualizerState,
    onEnabledChange: (Boolean) -> Unit,
    onSelectPreset: (Int) -> Unit,
    onBandLevelChange: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = DialogShape,
        containerColor = OndaColors.SurfaceContainer,
        titleContentColor = OndaColors.OnSurface,
        textContentColor = OndaColors.OnSurfaceVariant,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Equalizador", style = MaterialTheme.typography.titleLarge)
                if (equalizer.isAvailable) {
                    Switch(
                        checked = equalizer.enabled,
                        onCheckedChange = onEnabledChange,
                    )
                }
            }
        },
        text = {
            if (!equalizer.isAvailable) {
                Text(
                    text = "Toque uma música para inicializar a sessão de áudio e liberar o equalizador do aparelho.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = OndaColors.OnSurfaceVariant,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (equalizer.presets.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            equalizer.presets.forEachIndexed { index, name ->
                                FilterChip(
                                    selected = equalizer.currentPresetIndex == index,
                                    onClick = { onSelectPreset(index) },
                                    enabled = equalizer.enabled,
                                    label = { Text(name) },
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    equalizer.bands.forEach { band ->
                        EqualizerBandSlider(
                            band = band,
                            minLevelMb = equalizer.minLevelMb,
                            maxLevelMb = equalizer.maxLevelMb,
                            enabled = equalizer.enabled,
                            onLevelChange = { levelMb -> onBandLevelChange(band.index, levelMb) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        },
    )
}

@Composable
private fun EqualizerBandSlider(
    band: EqualizerBand,
    minLevelMb: Int,
    maxLevelMb: Int,
    enabled: Boolean,
    onLevelChange: (Int) -> Unit,
) {
    var dragging by remember(band.index) { mutableStateOf(false) }
    var localLevelMb by remember(band.index, band.levelMb) { mutableIntStateOf(band.levelMb) }

    val displayedMb = if (dragging) localLevelMb else band.levelMb
    val dbValue = (displayedMb / 100f).roundToInt()
    val dbLabel = if (dbValue > 0) "+$dbValue dB" else "$dbValue dB"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = band.frequencyLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Medium,
                color = OndaColors.OnSurface,
            )
            Text(
                text = dbLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = OndaColors.OnSurfaceVariant,
            )
        }

        Slider(
            value = displayedMb.coerceIn(minLevelMb, maxLevelMb).toFloat(),
            onValueChange = { newValue ->
                dragging = true
                localLevelMb = newValue.roundToInt()
            },
            onValueChangeFinished = {
                onLevelChange(localLevelMb)
                dragging = false
            },
            valueRange = minLevelMb.toFloat()..maxLevelMb.toFloat(),
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
