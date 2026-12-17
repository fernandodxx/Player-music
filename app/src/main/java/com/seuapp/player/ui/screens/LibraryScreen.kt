package com.seuapp.player.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seuapp.player.R
import com.seuapp.player.data.Track
import com.seuapp.player.ui.FolderItem
import com.seuapp.player.ui.LibraryTab
import com.seuapp.player.ui.PlayerUiState
import com.seuapp.player.ui.PlaylistItem
import com.seuapp.player.ui.components.AddToPlaylistDialog
import com.seuapp.player.ui.components.CreatePlaylistDialog
import com.seuapp.player.ui.components.EqualizerDialog
import com.seuapp.player.ui.components.FullPlayerSheet
import com.seuapp.player.ui.components.MiniPlayer
import com.seuapp.player.ui.components.SleepTimerDialog
import com.seuapp.player.ui.components.TrackItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    uiState: PlayerUiState,
    getCachedArtwork: (Track, Int) -> Bitmap?,
    loadArtwork: suspend (Track, Int) -> Bitmap?,
    onSelectTab: (LibraryTab) -> Unit,
    onOpenFolder: (String) -> Unit,
    onCloseFolder: () -> Unit,
    onOpenPlaylist: (String) -> Unit,
    onClosePlaylist: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onCreatePlaylistAndAddTrack: (String, Long) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, Long) -> Unit,
    onRemoveTrackFromPlaylist: (String, Long) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTrackClick: (Track) -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeatMode: () -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onSetEqualizerEnabled: (Boolean) -> Unit,
    onSelectEqualizerPreset: (Int) -> Unit,
    onSetEqualizerBandLevel: (Int, Int) -> Unit,
    onRefresh: () -> Unit,
) {
    var showFullPlayer by rememberSaveable { mutableStateOf(false) }
    var showCreatePlaylistDialog by rememberSaveable { mutableStateOf(false) }
    var showSleepTimerDialog by rememberSaveable { mutableStateOf(false) }
    var showEqualizerDialog by rememberSaveable { mutableStateOf(false) }
    var trackForPlaylistDialog by remember { mutableStateOf<Track?>(null) }
    var playlistToDelete by remember { mutableStateOf<PlaylistItem?>(null) }

    val isInsideFolder = uiState.selectedTab == LibraryTab.FOLDERS && uiState.selectedFolder != null
    val isShowingFolderList = uiState.selectedTab == LibraryTab.FOLDERS && uiState.selectedFolder == null
    val isInsidePlaylist = uiState.selectedTab == LibraryTab.PLAYLISTS && uiState.selectedPlaylistId != null
    val isShowingPlaylistList = uiState.selectedTab == LibraryTab.PLAYLISTS && uiState.selectedPlaylistId == null
    val isDrilledDown = isInsideFolder || isInsidePlaylist

    BackHandler(enabled = uiState.isSearchActive || isDrilledDown) {
        when {
            uiState.isSearchActive -> onSearchActiveChange(false)
            isInsideFolder -> onCloseFolder()
            isInsidePlaylist -> onClosePlaylist()
        }
    }

    val headerTitle = when {
        isInsideFolder -> uiState.selectedFolder!!.substringAfterLast('/')
        isInsidePlaylist -> uiState.selectedPlaylistName ?: "Playlist"
        else -> "Player"
    }

    val headerSubtitle = when {
        isInsideFolder -> "${formatTrackCount(uiState.visibleTracks.size)} · ${uiState.selectedFolder}"
        isInsidePlaylist -> formatTrackCount(uiState.visibleTracks.size)
        isShowingFolderList -> formatFolderCount(uiState.folders.size)
        isShowingPlaylistList -> formatPlaylistCount(uiState.playlists.size)
        else -> formatTrackCount(uiState.visibleTracks.size)
    }

    Scaffold(
        topBar = {
            Column {
                LibraryTopBar(
                    title = headerTitle,
                    subtitle = headerSubtitle,
                    showBackButton = isDrilledDown,
                    isSearchActive = uiState.isSearchActive,
                    searchQuery = uiState.searchQuery,
                    searchPlaceholder = when {
                        isShowingFolderList -> "Buscar pasta..."
                        isShowingPlaylistList -> "Buscar playlist..."
                        else -> "Buscar música ou artista..."
                    },
                    onBackClick = {
                        if (isInsideFolder) onCloseFolder() else onClosePlaylist()
                    },
                    onSearchActiveChange = onSearchActiveChange,
                    onSearchQueryChange = onSearchQueryChange,
                )

                if (!isDrilledDown) {
                    PrimaryTabRow(
                        selectedTabIndex = uiState.selectedTab.ordinal,
                    ) {
                        Tab(
                            selected = uiState.selectedTab == LibraryTab.ALL,
                            onClick = { onSelectTab(LibraryTab.ALL) },
                            text = { Text("Todas") },
                        )
                        Tab(
                            selected = uiState.selectedTab == LibraryTab.FOLDERS,
                            onClick = { onSelectTab(LibraryTab.FOLDERS) },
                            text = { Text("Pastas") },
                        )
                        Tab(
                            selected = uiState.selectedTab == LibraryTab.PLAYLISTS,
                            onClick = { onSelectTab(LibraryTab.PLAYLISTS) },
                            text = { Text("Playlists") },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (isShowingPlaylistList) {
                FloatingActionButton(
                    onClick = { showCreatePlaylistDialog = true },
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = "Nova playlist",
                    )
                }
            }
        },
        bottomBar = {
            AnimatedVisibility(
                visible = uiState.currentTrack != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
            ) {
                uiState.currentTrack?.let { currentTrack ->
                    MiniPlayer(
                        track = currentTrack,
                        isPlaying = uiState.isPlaying,
                        progress = uiState.progress,
                        getCachedArtwork = getCachedArtwork,
                        loadArtwork = loadArtwork,
                        onTogglePlayPause = onTogglePlayPause,
                        onExpand = { showFullPlayer = true },
                    )
                }
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when {
                uiState.isLoading && uiState.tracks.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }

                isShowingPlaylistList -> {
                    when {
                        uiState.allPlaylists.isEmpty() -> {
                            EmptyLibraryState(
                                title = "Nenhuma playlist ainda",
                                description = "Toque no botão + para criar sua primeira playlist local ou adicione músicas direto pela biblioteca.",
                            )
                        }

                        uiState.playlists.isEmpty() -> {
                            EmptyLibraryState(
                                title = "Nenhuma playlist encontrada",
                                description = "Nenhuma playlist corresponde a \"${uiState.searchQuery.trim()}\".",
                            )
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(top = 4.dp, bottom = 84.dp),
                            ) {
                                items(
                                    items = uiState.playlists,
                                    key = { it.id },
                                ) { playlist ->
                                    PlaylistRow(
                                        playlist = playlist,
                                        onClick = { onOpenPlaylist(playlist.id) },
                                        onDeleteClick = { playlistToDelete = playlist },
                                    )
                                }
                            }
                        }
                    }
                }

                uiState.tracks.isEmpty() -> {
                    EmptyLibraryState(
                        title = "Nenhuma música encontrada",
                        description = "Adicione arquivos de áudio nas pastas Music ou Download e arraste para baixo para atualizar.",
                    )
                }

                isShowingFolderList -> {
                    if (uiState.folders.isEmpty()) {
                        EmptyLibraryState(
                            title = "Nenhuma pasta encontrada",
                            description = "Nenhuma pasta corresponde a \"${uiState.searchQuery.trim()}\".",
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            items(
                                items = uiState.folders,
                                key = { it.path },
                            ) { folder ->
                                FolderRow(
                                    folder = folder,
                                    onClick = { onOpenFolder(folder.path) },
                                )
                            }
                        }
                    }
                }

                uiState.visibleTracks.isEmpty() -> {
                    if (isInsidePlaylist && uiState.searchQuery.isBlank()) {
                        EmptyLibraryState(
                            title = "Playlist vazia",
                            description = "Adicione músicas a esta playlist tocando no ícone de playlist ao lado de qualquer faixa na aba Todas ou Pastas.",
                        )
                    } else {
                        EmptyLibraryState(
                            title = "Nenhum resultado",
                            description = "Nenhuma música corresponde a \"${uiState.searchQuery.trim()}\".",
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(
                            items = uiState.visibleTracks,
                            key = { it.id },
                        ) { track ->
                            if (isInsidePlaylist) {
                                val playlistId = uiState.selectedPlaylistId!!
                                TrackItem(
                                    track = track,
                                    isCurrentTrack = uiState.currentTrack?.id == track.id,
                                    getCachedArtwork = getCachedArtwork,
                                    loadArtwork = loadArtwork,
                                    onClick = { onTrackClick(track) },
                                    trailingActionIcon = R.drawable.ic_close,
                                    trailingActionDescription = "Remover da playlist",
                                    onTrailingActionClick = {
                                        onRemoveTrackFromPlaylist(playlistId, track.id)
                                    },
                                )
                            } else {
                                TrackItem(
                                    track = track,
                                    isCurrentTrack = uiState.currentTrack?.id == track.id,
                                    getCachedArtwork = getCachedArtwork,
                                    loadArtwork = loadArtwork,
                                    onClick = { onTrackClick(track) },
                                    trailingActionIcon = R.drawable.ic_playlist_add,
                                    trailingActionDescription = "Adicionar à playlist",
                                    onTrailingActionClick = { trackForPlaylistDialog = track },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFullPlayer) {
        val currentTrack = uiState.currentTrack
        if (currentTrack != null) {
            FullPlayerSheet(
                track = currentTrack,
                isPlaying = uiState.isPlaying,
                positionMs = uiState.positionMs,
                durationMs = uiState.durationMs,
                hasNext = uiState.hasNext,
                shuffleEnabled = uiState.shuffleEnabled,
                repeatMode = uiState.repeatMode,
                sleepTimerRemainingMs = uiState.sleepTimerRemainingMs,
                equalizerEnabled = uiState.equalizer.enabled,
                getCachedArtwork = getCachedArtwork,
                loadArtwork = loadArtwork,
                onTogglePlayPause = onTogglePlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onSeek = onSeek,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeatMode = onCycleRepeatMode,
                onAddToPlaylistClick = { trackForPlaylistDialog = currentTrack },
                onSleepTimerClick = { showSleepTimerDialog = true },
                onEqualizerClick = { showEqualizerDialog = true },
                onDismiss = { showFullPlayer = false },
            )
        } else {
            showFullPlayer = false
        }
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onConfirm = { name ->
                onCreatePlaylist(name)
                showCreatePlaylistDialog = false
            },
            onDismiss = { showCreatePlaylistDialog = false },
        )
    }

    trackForPlaylistDialog?.let { track ->
        AddToPlaylistDialog(
            track = track,
            playlists = uiState.allPlaylists,
            onSelectPlaylist = { playlistId -> onAddTrackToPlaylist(playlistId, track.id) },
            onCreateAndAdd = { name -> onCreatePlaylistAndAddTrack(name, track.id) },
            onDismiss = { trackForPlaylistDialog = null },
        )
    }

    playlistToDelete?.let { playlist ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = { Text("Excluir playlist?") },
            text = {
                Text("A playlist \"${playlist.name}\" será removida. Seus arquivos de música não serão apagados.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeletePlaylist(playlist.id)
                        playlistToDelete = null
                    },
                ) {
                    Text("Excluir")
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) {
                    Text("Cancelar")
                }
            },
        )
    }

    if (showSleepTimerDialog) {
        SleepTimerDialog(
            remainingMs = uiState.sleepTimerRemainingMs,
            onSelectMinutes = onSetSleepTimer,
            onDismiss = { showSleepTimerDialog = false },
        )
    }

    if (showEqualizerDialog) {
        EqualizerDialog(
            equalizer = uiState.equalizer,
            onEnabledChange = onSetEqualizerEnabled,
            onSelectPreset = onSelectEqualizerPreset,
            onBandLevelChange = onSetEqualizerBandLevel,
            onDismiss = { showEqualizerDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryTopBar(
    title: String,
    subtitle: String,
    showBackButton: Boolean,
    isSearchActive: Boolean,
    searchQuery: String,
    searchPlaceholder: String,
    onBackClick: () -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
) {
    if (isSearchActive) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }

        TopAppBar(
            navigationIcon = {
                IconButton(onClick = { onSearchActiveChange(false) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_back),
                        contentDescription = "Fechar busca",
                    )
                }
            },
            title = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = searchPlaceholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                    )
                }
            },
            actions = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = "Limpar busca",
                        )
                    }
                }
            },
        )
    } else {
        TopAppBar(
            navigationIcon = {
                if (showBackButton) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "Voltar",
                        )
                    }
                }
            },
            title = {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            },
            actions = {
                IconButton(onClick = { onSearchActiveChange(true) }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = "Buscar",
                    )
                }
            },
        )
    }
}

@Composable
private fun FolderRow(
    folder: FolderItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = folder.path,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Text(
            text = formatTrackCount(folder.trackCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PlaylistRow(
    playlist: PlaylistItem,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(48.dp),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_playlist_play),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = formatTrackCount(playlist.trackCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(onClick = onDeleteClick) {
            Icon(
                painter = painterResource(R.drawable.ic_delete),
                contentDescription = "Excluir playlist",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun EmptyLibraryState(
    title: String,
    description: String,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_music_note),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(48.dp),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun formatTrackCount(count: Int): String = when (count) {
    0 -> "Nenhuma música"
    1 -> "1 música"
    else -> "$count músicas"
}

private fun formatFolderCount(count: Int): String = when (count) {
    0 -> "Nenhuma pasta"
    1 -> "1 pasta"
    else -> "$count pastas"
}

private fun formatPlaylistCount(count: Int): String = when (count) {
    0 -> "Nenhuma playlist"
    1 -> "1 playlist"
    else -> "$count playlists"
}
