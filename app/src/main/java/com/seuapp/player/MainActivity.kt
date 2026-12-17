package com.seuapp.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seuapp.player.ui.PlayerViewModel
import com.seuapp.player.ui.screens.LibraryScreen
import com.seuapp.player.ui.screens.PermissionScreen
import com.seuapp.player.ui.theme.PlayerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            PlayerTheme {
                val viewModel: PlayerViewModel = viewModel()
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                var hasPermission by rememberSaveable { mutableStateOf(hasAudioPermission()) }
                var requestedOnce by rememberSaveable { mutableStateOf(false) }
                var permanentlyDenied by rememberSaveable { mutableStateOf(false) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions(),
                ) {
                    val granted = hasAudioPermission()
                    hasPermission = granted
                    requestedOnce = true
                    permanentlyDenied = !granted && !ActivityCompat.shouldShowRequestPermissionRationale(
                        this@MainActivity,
                        audioPermission(),
                    )
                }

                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    val granted = hasAudioPermission()
                    hasPermission = granted
                    if (granted) {
                        permanentlyDenied = false
                    } else if (requestedOnce) {
                        permanentlyDenied = !ActivityCompat.shouldShowRequestPermissionRationale(
                            this@MainActivity,
                            audioPermission(),
                        )
                    }
                }

                LaunchedEffect(hasPermission) {
                    if (hasPermission) {
                        viewModel.onPermissionGranted()
                    }
                }

                if (hasPermission) {
                    LibraryScreen(
                        uiState = uiState,
                        getCachedArtwork = viewModel::getCachedArtwork,
                        loadArtwork = viewModel::loadArtwork,
                        onSelectTab = viewModel::selectTab,
                        onOpenFolder = viewModel::openFolder,
                        onCloseFolder = viewModel::closeFolder,
                        onOpenPlaylist = viewModel::openPlaylist,
                        onOpenSmartPlaylist = viewModel::openSmartPlaylist,
                        onClosePlaylist = viewModel::closePlaylist,
                        onCreatePlaylist = viewModel::createPlaylist,
                        onCreatePlaylistAndAddTrack = viewModel::createPlaylistAndAddTrack,
                        onDeletePlaylist = viewModel::deletePlaylist,
                        onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                        onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                        onToggleFavorite = viewModel::toggleFavorite,
                        onSearchActiveChange = viewModel::setSearchActive,
                        onSearchQueryChange = viewModel::onSearchQueryChange,
                        onTrackClick = viewModel::onTrackClick,
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onPrevious = viewModel::skipToPrevious,
                        onNext = viewModel::skipToNext,
                        onSeek = viewModel::seekTo,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeatMode = viewModel::cycleRepeatMode,
                        onSetSleepTimer = viewModel::setSleepTimer,
                        onSetEqualizerEnabled = viewModel::setEqualizerEnabled,
                        onSelectEqualizerPreset = viewModel::selectEqualizerPreset,
                        onSetEqualizerBandLevel = viewModel::setEqualizerBandLevel,
                        onRefresh = viewModel::refreshLibrary,
                    )
                } else {
                    PermissionScreen(
                        permanentlyDenied = permanentlyDenied,
                        onRequestPermission = {
                            permissionLauncher.launch(permissionsToRequest())
                        },
                        onOpenSettings = {
                            openAppSettings()
                        },
                    )
                }
            }
        }
    }

    private fun audioPermission(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    private fun permissionsToRequest(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.POST_NOTIFICATIONS,
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            audioPermission(),
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        )
        startActivity(intent)
    }
}
