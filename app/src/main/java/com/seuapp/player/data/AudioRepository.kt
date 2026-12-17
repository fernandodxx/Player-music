package com.seuapp.player.data

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

class AudioRepository(context: Context) {

    private val contentResolver = context.applicationContext.contentResolver

    private val maxCacheKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 16L)
        .toInt()
        .coerceIn(4 * 1024, 24 * 1024)

    private val thumbnailCache = object : LruCache<String, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val missingArtworkKeys = ConcurrentHashMap.newKeySet<String>()

    suspend fun loadTracks(): List<Track> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<Track>()

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.RELATIVE_PATH)
            add(MediaStore.Audio.Media.DATE_ADDED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.GENRE)
            }
        }.toTypedArray()

        val selection = buildString {
            append("${MediaStore.Audio.Media.IS_MUSIC} != 0")
            append(" AND ${MediaStore.Audio.Media.DURATION} > 0")
            append(" AND (")
            append("${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?")
            append(" OR ${MediaStore.Audio.Media.RELATIVE_PATH} = ?")
            append(" OR ${MediaStore.Audio.Media.RELATIVE_PATH} LIKE ?")
            append(" OR ${MediaStore.Audio.Media.RELATIVE_PATH} = ?")
            append(")")
        }

        val selectionArgs = arrayOf(
            "Music/%",
            "Music",
            "Download/%",
            "Download",
        )

        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        try {
            contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                sortOrder,
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val relativePathCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
                val dateAddedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val rawTitle = cursor.getString(titleCol)
                    val rawArtist = cursor.getString(artistCol)
                    val duration = cursor.getLong(durationCol)
                    val albumId = cursor.getLong(albumIdCol)
                    val rawAlbum = if (albumCol >= 0) cursor.getString(albumCol) else null
                    val rawPath = cursor.getString(relativePathCol)
                    val dateAddedSec = if (dateAddedCol >= 0) cursor.getLong(dateAddedCol) else 0L
                    val rawGenre = if (genreCol >= 0) cursor.getString(genreCol) else null

                    val uri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        id,
                    )
                    val albumArtUri = ContentUris.withAppendedId(ALBUM_ART_CONTENT_URI, albumId)

                    val title = rawTitle
                        ?.takeIf { it.isNotBlank() }
                        ?: DEFAULT_TITLE
                    val artist = rawArtist
                        ?.takeIf { it.isNotBlank() && it != MediaStore.UNKNOWN_STRING }
                        ?: DEFAULT_ARTIST
                    val album = rawAlbum
                        ?.takeIf { it.isNotBlank() && it != MediaStore.UNKNOWN_STRING }
                        ?: ""
                    val genre = rawGenre
                        ?.takeIf { it.isNotBlank() && it != MediaStore.UNKNOWN_STRING }
                        ?.trim()
                        ?: ""
                    val folder = rawPath
                        ?.trim('/')
                        ?.ifBlank { DEFAULT_FOLDER }
                        ?: DEFAULT_FOLDER

                    tracks += Track(
                        id = id,
                        uri = uri,
                        title = title,
                        artist = artist,
                        duration = duration,
                        albumArtUri = albumArtUri,
                        folder = folder,
                        album = album,
                        genre = genre,
                        dateAddedSec = dateAddedSec,
                    )
                }
            }
        } catch (_: SecurityException) {
            return@withContext emptyList()
        }

        tracks
    }

    fun observeAudioChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }

        contentResolver.registerContentObserver(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            true,
            observer,
        )

        awaitClose {
            contentResolver.unregisterContentObserver(observer)
        }
    }

    fun getCachedThumbnail(track: Track, sizePx: Int): Bitmap? {
        return thumbnailCache.get(cacheKey(track.id, sizePx))
    }

    suspend fun loadThumbnail(track: Track, sizePx: Int): Bitmap? {
        val key = cacheKey(track.id, sizePx)
        thumbnailCache.get(key)?.let { return it }
        if (missingArtworkKeys.contains(key)) return null

        return withContext(Dispatchers.IO) {
            val size = Size(sizePx, sizePx)
            val bitmap = tryLoadThumbnail(track.uri, size)
                ?: tryLoadThumbnail(track.albumArtUri, size)

            if (bitmap != null) {
                thumbnailCache.put(key, bitmap)
            } else {
                missingArtworkKeys.add(key)
            }
            bitmap
        }
    }

    fun clearMissingArtworkCache() {
        missingArtworkKeys.clear()
    }

    private fun tryLoadThumbnail(uri: Uri, size: Size): Bitmap? {
        return try {
            contentResolver.loadThumbnail(uri, size, null)
        } catch (_: Exception) {
            null
        }
    }

    private fun cacheKey(trackId: Long, sizePx: Int): String = "${trackId}_$sizePx"

    private companion object {
        val ALBUM_ART_CONTENT_URI: Uri = Uri.parse("content://media/external/audio/albumart")
        const val DEFAULT_TITLE = "Faixa sem título"
        const val DEFAULT_ARTIST = "Artista desconhecido"
        const val DEFAULT_FOLDER = "Music"
    }
}
