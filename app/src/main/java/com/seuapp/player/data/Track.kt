package com.seuapp.player.data

import android.net.Uri

data class Track(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String,
    val duration: Long,
    val albumArtUri: Uri,
    val folder: String,
    val album: String = "",
    val genre: String = "",
    val dateAddedSec: Long = 0L,
)
