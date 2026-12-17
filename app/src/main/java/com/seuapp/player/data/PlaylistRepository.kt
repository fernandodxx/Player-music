package com.seuapp.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<Long>,
)

class PlaylistRepository(context: Context) {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)
    private val mutex = Mutex()

    suspend fun loadPlaylists(): List<Playlist> = mutex.withLock {
        withContext(Dispatchers.IO) { readFromDisk() }
    }

    suspend fun createPlaylist(name: String): List<Playlist> {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return loadPlaylists()
        return mutate { list ->
            list + Playlist(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                trackIds = emptyList(),
            )
        }
    }

    suspend fun deletePlaylist(playlistId: String): List<Playlist> {
        return mutate { list -> list.filterNot { it.id == playlistId } }
    }

    suspend fun addTrackToPlaylist(playlistId: String, trackId: Long): List<Playlist> {
        return mutate { list ->
            list.map { playlist ->
                if (playlist.id == playlistId && trackId !in playlist.trackIds) {
                    playlist.copy(trackIds = playlist.trackIds + trackId)
                } else {
                    playlist
                }
            }
        }
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, trackId: Long): List<Playlist> {
        return mutate { list ->
            list.map { playlist ->
                if (playlist.id == playlistId) {
                    playlist.copy(trackIds = playlist.trackIds.filterNot { it == trackId })
                } else {
                    playlist
                }
            }
        }
    }

    private suspend fun mutate(transform: (List<Playlist>) -> List<Playlist>): List<Playlist> {
        return mutex.withLock {
            withContext(Dispatchers.IO) {
                val updated = transform(readFromDisk())
                writeToDisk(updated)
                updated
            }
        }
    }

    private fun readFromDisk(): List<Playlist> {
        if (!file.exists()) return emptyList()
        return runCatching {
            val root = JSONArray(file.readText())
            buildList(root.length()) {
                for (i in 0 until root.length()) {
                    val obj = root.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                    val idsJson = obj.optJSONArray("trackIds") ?: JSONArray()
                    val trackIds = buildList(idsJson.length()) {
                        for (j in 0 until idsJson.length()) {
                            add(idsJson.getLong(j))
                        }
                    }
                    add(Playlist(id = id, name = name, trackIds = trackIds))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeToDisk(playlists: List<Playlist>) {
        val root = JSONArray()
        for (playlist in playlists) {
            val ids = JSONArray()
            for (id in playlist.trackIds) {
                ids.put(id)
            }
            val obj = JSONObject()
                .put("id", playlist.id)
                .put("name", playlist.name)
                .put("trackIds", ids)
            root.put(obj)
        }
        val tmpFile = File(file.parentFile, "$FILE_NAME.tmp")
        tmpFile.writeText(root.toString())
        if (!tmpFile.renameTo(file)) {
            file.writeText(root.toString())
            tmpFile.delete()
        }
    }

    private companion object {
        const val FILE_NAME = "playlists.json"
    }
}
