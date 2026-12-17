package com.seuapp.player.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seuapp.player.R
import com.seuapp.player.data.SmartPlaylist
import com.seuapp.player.data.SmartPlaylistEngine
import com.seuapp.player.data.SmartPlaylistIcon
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
import com.seuapp.player.ui.theme.OndaColors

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
    onOpenSmartPlaylist: (String) -> Unit,
    onClosePlaylist: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onCreatePlaylistAndAddTrack: (String, Long) -> Unit,
    onDeletePlaylist: (String) -> Unit,
    onAddTrackToPlaylist: (String, Long) -> Unit,
    onRemoveTrackFromPlaylist: (String, Long) -> Unit,
    onToggleFavorite: (Long) -> Unit,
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
    val isInsideManualPlaylist = uiState.selectedTab == LibraryTab.PLAYLISTS && uiState.selectedPlaylistId != null
    val isInsideSmartPlaylist = uiState.selectedTab == LibraryTab.PLAYLISTS && uiState.selectedSmartPlaylistId != null
    val isShowingPlaylistList = uiState.selectedTab == LibraryTab.PLAYLISTS &&
        !isInsideManualPlaylist &&
        !isInsideSmartPlaylist
    val isDrilledDown = isInsideFolder || isInsideManualPlaylist || isInsideSmartPlaylist

    BackHandler(enabled = uiState.isSearchActive || isDrilledDown) {
        when {
            uiState.isSearchActive -> onSearchActiveChange(false)
            isInsideFolder -> onCloseFolder()
            isInsideManualPlaylist || isInsideSmartPlaylist -> onClosePlaylist()
        }
    }

    val headerTitle = when {
        isInsideFolder -> uiState.selectedFolder!!.substringAfterLast('/')
        isInsideSmartPlaylist -> uiState.selectedSmartPlaylistName ?: "Playlist"
        isInsideManualPlaylist -> uiState.selectedPlaylistName ?: "Playlist"
        else -> "Músicas"
    }

    val headerSubtitle = when {
        isInsideFolder -> uiState.selectedFolder
        isInsideSmartPlaylist -> uiState.selectedSmartPlaylistSubtitle
        else -> null
    }

    val totalPlaylistsCount = uiState.smartPlaylists.size + uiState.playlists.size
    val headerCount = when {
        isInsideFolder || isInsideManualPlaylist || isInsideSmartPlaylist -> {
            formatTrackCount(uiState.visibleTracks.size)
        }
        isShowingFolderList -> formatFolderCount(uiState.folders.size)
        isShowingPlaylistList -> formatPlaylistCount(totalPlaylistsCount)
        else -> formatTrackCount(uiState.visibleTracks.size)
    }

    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val hasMiniPlayer = uiState.currentTrack != null
    val listBottomPadding = navBarBottomPadding + when {
        hasMiniPlayer && isShowingPlaylistList -> 168.dp
        hasMiniPlayer -> 108.dp
        isShowingPlaylistList -> 96.dp
        else -> 24.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OndaColors.Surface),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            OndaLibraryHeader(
                title = headerTitle,
                countLabel = headerCount,
                subtitlePath = headerSubtitle,
                showBackButton = isDrilledDown,
                showFilterPills = !isDrilledDown,
                selectedTab = uiState.selectedTab,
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
                onSelectTab = onSelectTab,
                onSearchActiveChange = onSearchActiveChange,
                onSearchQueryChange = onSearchQueryChange,
            )

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                when {
                    uiState.isLoading && uiState.tracks.isEmpty() -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(color = OndaColors.Primary)
                        }
                    }

                    isShowingPlaylistList -> {
                        val hasAnyVisible = uiState.smartPlaylists.isNotEmpty() || uiState.playlists.isNotEmpty()
                        when {
                            !hasAnyVisible && uiState.searchQuery.isNotBlank() -> {
                                EmptyLibraryState(
                                    title = "Nenhuma playlist encontrada",
                                    description = "Nenhuma playlist corresponde a \"${uiState.searchQuery.trim()}\".",
                                )
                            }

                            !hasAnyVisible -> {
                                EmptyLibraryState(
                                    title = "Nenhuma playlist ainda",
                                    description = "Adicione músicas ao celular para liberar playlists automáticas ou toque no + para criar uma playlist manual.",
                                )
                            }

                            else -> {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(top = 4.dp, bottom = listBottomPadding),
                                ) {
                                    if (uiState.smartPlaylists.isNotEmpty()) {
                                        item(key = "section_smart") {
                                            SectionLabel(text = "Automáticas")
                                        }
                                        items(
                                            items = uiState.smartPlaylists,
                                            key = { it.id },
                                        ) { smartPlaylist ->
                                            SmartPlaylistRow(
                                                playlist = smartPlaylist,
                                                onClick = { onOpenSmartPlaylist(smartPlaylist.id) },
                                            )
                                        }
                                    }

                                    if (uiState.playlists.isNotEmpty() || uiState.searchQuery.isBlank()) {
                                        item(key = "section_manual") {
                                            SectionLabel(
                                                text = "Suas playlists",
                                                modifier = Modifier.padding(
                                                    top = if (uiState.smartPlaylists.isNotEmpty()) 14.dp else 0.dp,
                                                ),
                                            )
                                        }
                                    }

                                    if (uiState.playlists.isNotEmpty()) {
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
                                    } else if (uiState.searchQuery.isBlank()) {
                                        item(key = "manual_empty_hint") {
                                            Text(
                                                text = "Toque no botão + para criar uma playlist manual.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = OndaColors.OnSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                            )
                                        }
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
                                contentPadding = PaddingValues(top = 4.dp, bottom = listBottomPadding),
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
                        if ((isInsideManualPlaylist || isInsideSmartPlaylist) && uiState.searchQuery.isBlank()) {
                            EmptyLibraryState(
                                title = "Playlist vazia",
                                description = "Adicione faixas tocando no ícone de playlist ao lado de qualquer música na biblioteca.",
                            )
                        } else {
                            EmptyLibraryState(
                                title = "Nenhum resultado",
                                description = "Nenhuma faixa corresponde a \"${uiState.searchQuery.trim()}\".",
                            )
                        }
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = listBottomPadding),
                        ) {
                            items(
                                items = uiState.visibleTracks,
                                key = { it.id },
                            ) { track ->
                                when {
                                    isInsideManualPlaylist -> {
                                        val playlistId = uiState.selectedPlaylistId!!
                                        TrackItem(
                                            track = track,
                                            isCurrentTrack = uiState.currentTrack?.id == track.id,
                                            isPlaying = uiState.isPlaying,
                                            getCachedArtwork = getCachedArtwork,
                                            loadArtwork = loadArtwork,
                                            onClick = { onTrackClick(track) },
                                            trailingActionIcon = R.drawable.ic_close,
                                            trailingActionDescription = "Remover da playlist",
                                            onTrailingActionClick = {
                                                onRemoveTrackFromPlaylist(playlistId, track.id)
                                            },
                                        )
                                    }

                                    uiState.selectedSmartPlaylistId == SmartPlaylistEngine.ID_FAVORITES -> {
                                        TrackItem(
                                            track = track,
                                            isCurrentTrack = uiState.currentTrack?.id == track.id,
                                            isPlaying = uiState.isPlaying,
                                            getCachedArtwork = getCachedArtwork,
                                            loadArtwork = loadArtwork,
                                            onClick = { onTrackClick(track) },
                                            trailingActionIcon = R.drawable.ic_favorite,
                                            trailingActionDescription = "Remover das favoritas",
                                            trailingActionTint = OndaColors.Error,
                                            onTrailingActionClick = { onToggleFavorite(track.id) },
                                        )
                                    }

                                    else -> {
                                        TrackItem(
                                            track = track,
                                            isCurrentTrack = uiState.currentTrack?.id == track.id,
                                            isPlaying = uiState.isPlaying,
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
        }

        // Expressive Squircle FAB on Playlists tab
        if (isShowingPlaylistList) {
            FloatingActionButton(
                onClick = { showCreatePlaylistDialog = true },
                shape = RoundedCornerShape(16.dp),
                containerColor = OndaColors.Primary,
                contentColor = OndaColors.OnPrimary,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(
                        end = 16.dp,
                        bottom = if (hasMiniPlayer) 92.dp else 16.dp,
                    ),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = "Nova playlist",
                )
            }
        }

        // Floating Translucent Frosted-Glass Mini-Player
        AnimatedVisibility(
            visible = hasMiniPlayer,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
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
                isFavorite = uiState.isCurrentTrackFavorite,
                getCachedArtwork = getCachedArtwork,
                loadArtwork = loadArtwork,
                onTogglePlayPause = onTogglePlayPause,
                onPrevious = onPrevious,
                onNext = onNext,
                onSeek = onSeek,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeatMode = onCycleRepeatMode,
                onToggleFavorite = { onToggleFavorite(currentTrack.id) },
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
            shape = RoundedCornerShape(24.dp),
            containerColor = OndaColors.SurfaceContainer,
            titleContentColor = OndaColors.OnSurface,
            textContentColor = OndaColors.OnSurfaceVariant,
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
                    Text("Excluir", color = OndaColors.Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) {
                    Text("Cancelar", color = OndaColors.OnSurfaceVariant)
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

@Composable
private fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = OndaColors.OnSurfaceVariant,
        modifier = modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
}

@Composable
private fun SmartPlaylistRow(
    playlist: SmartPlaylist,
    onClick: () -> Unit,
) {
    val iconRes = when (playlist.icon) {
        SmartPlaylistIcon.FAVORITES -> R.drawable.ic_favorite
        SmartPlaylistIcon.NEW -> R.drawable.ic_new_releases
        SmartPlaylistIcon.DAILY_MIX -> R.drawable.ic_auto_awesome
        SmartPlaylistIcon.MOST_PLAYED -> R.drawable.ic_whatshot
        SmartPlaylistIcon.RECENT -> R.drawable.ic_history
        SmartPlaylistIcon.FORGOTTEN -> R.drawable.ic_explore
        SmartPlaylistIcon.LONG_SETS -> R.drawable.ic_schedule
        SmartPlaylistIcon.GENRE -> R.drawable.ic_tag
    }
    val iconTint = if (playlist.icon == SmartPlaylistIcon.FAVORITES) {
        OndaColors.Error
    } else {
        OndaColors.Primary
    }

    val rowShape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(rowShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(10.dp),
            color = iconTint.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, iconTint.copy(alpha = 0.25f)),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                color = OndaColors.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = playlist.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = OndaColors.OnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = formatTrackCount(playlist.tracks.size),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = OndaColors.OnSurfaceVariant,
        )
    }
}

@Composable
private fun OndaLibraryHeader(
    title: String,
    countLabel: String,
    subtitlePath: String?,
    showBackButton: Boolean,
    showFilterPills: Boolean,
    selectedTab: LibraryTab,
    isSearchActive: Boolean,
    searchQuery: String,
    searchPlaceholder: String,
    onBackClick: () -> Unit,
    onSelectTab: (LibraryTab) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(OndaColors.Surface.copy(alpha = 0.94f))
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(top = 12.dp, bottom = 10.dp),
    ) {
        if (isSearchActive) {
            val focusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                focusRequester.requestFocus()
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = OndaColors.SurfaceContainer,
                border = BorderStroke(1.dp, OndaColors.OnSurface.copy(alpha = 0.10f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onSearchActiveChange(false) }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "Fechar busca",
                            tint = OndaColors.OnSurface,
                        )
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = searchPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = OndaColors.OnSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = OndaColors.OnSurface,
                            ),
                            cursorBrush = SolidColor(OndaColors.Primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                    }

                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "Limpar busca",
                                tint = OndaColors.OnSurfaceVariant,
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showBackButton) {
                    IconButton(
                        onClick = onBackClick,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "Voltar",
                            tint = OndaColors.OnSurface,
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = if (showBackButton) {
                            MaterialTheme.typography.headlineMedium
                        } else {
                            MaterialTheme.typography.displaySmall
                        },
                        color = OndaColors.OnSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (subtitlePath != null) {
                        Text(
                            text = subtitlePath,
                            style = MaterialTheme.typography.labelSmall,
                            color = OndaColors.OnSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = countLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = OndaColors.OnSurfaceVariant,
                )

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = { onSearchActiveChange(true) },
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = "Buscar",
                        tint = OndaColors.OnSurfaceVariant,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
        }

        if (showFilterPills) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterPill(
                    label = "Todas",
                    selected = selectedTab == LibraryTab.ALL,
                    onClick = { onSelectTab(LibraryTab.ALL) },
                )
                FilterPill(
                    label = "Pastas",
                    selected = selectedTab == LibraryTab.FOLDERS,
                    onClick = { onSelectTab(LibraryTab.FOLDERS) },
                )
                FilterPill(
                    label = "Playlists",
                    selected = selectedTab == LibraryTab.PLAYLISTS,
                    onClick = { onSelectTab(LibraryTab.PLAYLISTS) },
                )
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (selected) {
        OndaColors.Primary.copy(alpha = 0.16f)
    } else {
        OndaColors.SurfaceContainer
    }
    val contentColor = if (selected) OndaColors.Primary else OndaColors.OnSurfaceVariant
    val borderColor = if (selected) {
        OndaColors.Primary.copy(alpha = 0.35f)
    } else {
        OndaColors.OnSurface.copy(alpha = 0.06f)
    }

    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
        )
    }
}

@Composable
private fun FolderRow(
    folder: FolderItem,
    onClick: () -> Unit,
) {
    val rowShape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(rowShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(10.dp),
            color = OndaColors.SurfaceContainer,
            border = BorderStroke(1.dp, OndaColors.OnSurface.copy(alpha = 0.07f)),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_folder),
                    contentDescription = null,
                    tint = OndaColors.Primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleMedium,
                color = OndaColors.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = folder.path,
                style = MaterialTheme.typography.bodySmall,
                color = OndaColors.OnSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = formatTrackCount(folder.trackCount),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = OndaColors.OnSurfaceVariant,
        )
    }
}

@Composable
private fun PlaylistRow(
    playlist: PlaylistItem,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val rowShape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(rowShape)
            .clickable(onClick = onClick)
            .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            modifier = Modifier.size(52.dp),
            shape = RoundedCornerShape(10.dp),
            color = OndaColors.SurfaceContainer,
            border = BorderStroke(1.dp, OndaColors.OnSurface.copy(alpha = 0.07f)),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_playlist_play),
                    contentDescription = null,
                    tint = OndaColors.Primary,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.titleMedium,
                color = OndaColors.OnSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = formatTrackCount(playlist.trackCount),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = OndaColors.OnSurfaceVariant,
            )
        }

        IconButton(onClick = onDeleteClick) {
            Icon(
                painter = painterResource(R.drawable.ic_delete),
                contentDescription = "Excluir playlist",
                tint = OndaColors.OnSurfaceVariant,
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
        Surface(
            modifier = Modifier.size(64.dp),
            shape = RoundedCornerShape(16.dp),
            color = OndaColors.SurfaceContainer,
            border = BorderStroke(1.dp, OndaColors.OnSurface.copy(alpha = 0.08f)),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_music_note),
                    contentDescription = null,
                    tint = OndaColors.OnSurfaceVariant,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = OndaColors.OnSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = OndaColors.OnSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private fun formatTrackCount(count: Int): String = when (count) {
    0 -> "0 faixas"
    1 -> "1 faixa"
    else -> "$count faixas"
}

private fun formatFolderCount(count: Int): String = when (count) {
    0 -> "0 pastas"
    1 -> "1 pasta"
    else -> "$count pastas"
}

private fun formatPlaylistCount(count: Int): String = when (count) {
    0 -> "0 playlists"
    1 -> "1 playlist"
    else -> "$count playlists"
}
