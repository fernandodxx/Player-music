package com.seuapp.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

data class TrackStats(
    val playCount: Int = 0,
    val lastPlayedAtMs: Long = 0L,
    val isFavorite: Boolean = false,
)

class PlayStatsRepository(context: Context) {

    private val file = File(context.applicationContext.filesDir, FILE_NAME)

    suspend fun loadAll(): Map<Long, TrackStats> = sharedMutex.withLock {
        withContext(Dispatchers.IO) { readFromDisk() }
    }

    suspend fun recordPlay(
        trackId: Long,
        playedAtMs: Long = System.currentTimeMillis(),
    ): Map<Long, TrackStats> = mutate { current ->
        val existing = current[trackId] ?: TrackStats()
        current + (
            trackId to existing.copy(
                playCount = existing.playCount + 1,
                lastPlayedAtMs = playedAtMs,
            )
            )
    }

    suspend fun toggleFavorite(trackId: Long): Map<Long, TrackStats> = mutate { current ->
        val existing = current[trackId] ?: TrackStats()
        val updated = existing.copy(isFavorite = !existing.isFavorite)
        if (!updated.isFavorite && updated.playCount == 0 && updated.lastPlayedAtMs == 0L) {
            current - trackId
        } else {
            current + (trackId to updated)
        }
    }

    private suspend fun mutate(
        transform: (Map<Long, TrackStats>) -> Map<Long, TrackStats>,
    ): Map<Long, TrackStats> = sharedMutex.withLock {
        withContext(Dispatchers.IO) {
            val updated = transform(readFromDisk())
            writeToDisk(updated)
            updated
        }
    }

    private fun readFromDisk(): Map<Long, TrackStats> {
        if (!file.exists()) return emptyMap()
        return runCatching {
            val root = JSONObject(file.readText())
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val trackId = key.toLongOrNull() ?: continue
                    val obj = root.optJSONObject(key) ?: continue
                    put(
                        trackId,
                        TrackStats(
                            playCount = obj.optInt("playCount", 0).coerceAtLeast(0),
                            lastPlayedAtMs = obj.optLong("lastPlayedAtMs", 0L).coerceAtLeast(0L),
                            isFavorite = obj.optBoolean("isFavorite", false),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun writeToDisk(stats: Map<Long, TrackStats>) {
        val root = JSONObject()
        for ((trackId, item) in stats) {
            val obj = JSONObject()
                .put("playCount", item.playCount)
                .put("lastPlayedAtMs", item.lastPlayedAtMs)
                .put("isFavorite", item.isFavorite)
            root.put(trackId.toString(), obj)
        }
        val tmpFile = File(file.parentFile, "$FILE_NAME.tmp")
        tmpFile.writeText(root.toString())
        if (!tmpFile.renameTo(file)) {
            file.writeText(root.toString())
            tmpFile.delete()
        }
    }

    private companion object {
        const val FILE_NAME = "play_stats.json"
        val sharedMutex = Mutex()
    }
}
