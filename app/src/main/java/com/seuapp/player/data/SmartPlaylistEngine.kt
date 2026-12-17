package com.seuapp.player.data

import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import kotlin.random.Random

enum class SmartPlaylistIcon {
    FAVORITES,
    NEW,
    DAILY_MIX,
    MOST_PLAYED,
    RECENT,
    FORGOTTEN,
    LONG_SETS,
    GENRE,
}

data class SmartPlaylist(
    val id: String,
    val name: String,
    val subtitle: String,
    val icon: SmartPlaylistIcon,
    val tracks: List<Track>,
)

object SmartPlaylistEngine {

    const val ID_FAVORITES = "smart:favorites"
    const val ID_NEW = "smart:new"
    const val ID_DAILY_MIX = "smart:daily_mix"
    const val ID_MOST_PLAYED = "smart:most_played"
    const val ID_RECENT = "smart:recent"
    const val ID_FORGOTTEN = "smart:forgotten"
    const val ID_LONG_SETS = "smart:long_sets"
    const val GENRE_PREFIX = "smart:genre:"

    private const val NEW_WINDOW_DAYS = 14L
    private const val FORGOTTEN_WINDOW_DAYS = 30L
    private const val LONG_TRACK_MIN_MS = 6L * 60_000L
    private const val DAILY_MIX_LIMIT = 25
    private const val MIN_GENRE_TRACKS = 3

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val NON_ALNUM_REGEX = Regex("[^a-z0-9]+")
    private val NUMERIC_GENRE_REGEX = Regex("^\\(?\\d+\\)?$")

    private data class StyleRule(
        val slug: String,
        val displayName: String,
        val patterns: List<Regex>,
    )

    private val styleRules = listOf(
        StyleRule(
            slug = "rock",
            displayName = "Rock",
            patterns = wordPatterns(
                "rock", "metal", "punk", "grunge", "hardcore", "alt rock", "indie rock",
                "classic rock", "hard rock", "post punk", "shoegaze",
            ),
        ),
        StyleRule(
            slug = "pop",
            displayName = "Pop",
            patterns = wordPatterns(
                "pop", "synthpop", "k-pop", "kpop", "j-pop", "jpop", "electropop", "dream pop",
            ),
        ),
        StyleRule(
            slug = "eletronica",
            displayName = "Eletrônica",
            patterns = wordPatterns(
                "electronic", "eletronica", "edm", "house", "techno", "trance", "dubstep",
                "drum and bass", "dnb", "synthwave", "deep house", "tech house", "electro",
            ),
        ),
        StyleRule(
            slug = "hip-hop",
            displayName = "Hip-Hop & Rap",
            patterns = wordPatterns(
                "hip hop", "hip-hop", "hiphop", "rap", "trap", "boom bap", "drill",
            ),
        ),
        StyleRule(
            slug = "lofi",
            displayName = "Lo-fi & Chill",
            patterns = wordPatterns(
                "lo-fi", "lofi", "lo fi", "chillhop", "chillout", "ambient", "study beats",
            ),
        ),
        StyleRule(
            slug = "phonk",
            displayName = "Phonk",
            patterns = wordPatterns("phonk", "drift phonk"),
        ),
        StyleRule(
            slug = "mpb",
            displayName = "MPB & Brasileira",
            patterns = wordPatterns(
                "mpb", "bossa", "bossa nova", "samba", "pagode", "forro", "axe", "piseiro",
            ),
        ),
        StyleRule(
            slug = "sertanejo",
            displayName = "Sertanejo",
            patterns = wordPatterns("sertanejo", "modao"),
        ),
        StyleRule(
            slug = "funk",
            displayName = "Funk",
            patterns = wordPatterns("funk", "baile funk", "mandela"),
        ),
        StyleRule(
            slug = "rnb",
            displayName = "R&B & Soul",
            patterns = wordPatterns("r&b", "rnb", "soul", "neo soul"),
        ),
        StyleRule(
            slug = "jazz",
            displayName = "Jazz & Blues",
            patterns = wordPatterns("jazz", "blues", "swing"),
        ),
        StyleRule(
            slug = "classica",
            displayName = "Clássica & Instrumental",
            patterns = wordPatterns(
                "classical", "classica", "orchestra", "piano", "instrumental", "soundtrack", "ost",
            ),
        ),
        StyleRule(
            slug = "acustico",
            displayName = "Acústico",
            patterns = wordPatterns("acustico", "acoustic", "unplugged", "voz e violao"),
        ),
        StyleRule(
            slug = "ao-vivo",
            displayName = "Ao Vivo",
            patterns = wordPatterns("ao vivo", "live", "concert"),
        ),
        StyleRule(
            slug = "remix",
            displayName = "Remix & Edits",
            patterns = wordPatterns("remix", "bootleg", "mashup", "sped up", "slowed", "reverb"),
        ),
        StyleRule(
            slug = "reggae",
            displayName = "Reggae",
            patterns = wordPatterns("reggae", "dub", "ska"),
        ),
    )

    fun generate(
        tracks: List<Track>,
        stats: Map<Long, TrackStats>,
        nowMs: Long = System.currentTimeMillis(),
    ): List<SmartPlaylist> {
        if (tracks.isEmpty()) return emptyList()

        val result = mutableListOf<SmartPlaylist>()
        val nowSec = nowMs / 1000L
        val dailySeed = currentDailySeed(nowMs)

        // 1. Favoritas (❤️)
        val favorites = tracks
            .filter { stats[it.id]?.isFavorite == true }
            .sortedWith(
                compareByDescending<Track> { stats[it.id]?.playCount ?: 0 }
                    .thenBy { it.title.lowercase(Locale.ROOT) },
            )
        if (favorites.isNotEmpty()) {
            result += SmartPlaylist(
                id = ID_FAVORITES,
                name = "Favoritas",
                subtitle = "Suas curtidas",
                icon = SmartPlaylistIcon.FAVORITES,
                tracks = favorites,
            )
        }

        // 2. Novas (adicionadas nos últimos 14 dias)
        val newCutoffSec = nowSec - NEW_WINDOW_DAYS * 86_400L
        val newTracks = tracks
            .filter { it.dateAddedSec >= newCutoffSec }
            .sortedByDescending { it.dateAddedSec }
        if (newTracks.isNotEmpty()) {
            result += SmartPlaylist(
                id = ID_NEW,
                name = "Novas",
                subtitle = "Últimos 14 dias",
                icon = SmartPlaylistIcon.NEW,
                tracks = newTracks,
            )
        }

        // 3. Mix do Dia (Daily Mix offline)
        if (tracks.size >= 5) {
            val dailyMix = buildDailyMix(
                tracks = tracks,
                newTracks = newTracks,
                stats = stats,
                seed = dailySeed,
            )
            if (dailyMix.isNotEmpty()) {
                result += SmartPlaylist(
                    id = ID_DAILY_MIX,
                    name = "Mix do Dia",
                    subtitle = "Atualiza todo dia",
                    icon = SmartPlaylistIcon.DAILY_MIX,
                    tracks = dailyMix,
                )
            }
        }

        // 4. Mais escutadas
        val mostPlayed = tracks
            .filter { (stats[it.id]?.playCount ?: 0) > 0 }
            .sortedWith(
                compareByDescending<Track> { stats[it.id]?.playCount ?: 0 }
                    .thenByDescending { stats[it.id]?.lastPlayedAtMs ?: 0L },
            )
            .take(50)
        if (mostPlayed.isNotEmpty()) {
            result += SmartPlaylist(
                id = ID_MOST_PLAYED,
                name = "Mais escutadas",
                subtitle = "Mais tocadas por você",
                icon = SmartPlaylistIcon.MOST_PLAYED,
                tracks = mostPlayed,
            )
        }

        // 5. Ouvidas recentemente
        val recent = tracks
            .filter { (stats[it.id]?.lastPlayedAtMs ?: 0L) > 0L }
            .sortedByDescending { stats[it.id]?.lastPlayedAtMs ?: 0L }
            .take(30)
        if (recent.isNotEmpty()) {
            result += SmartPlaylist(
                id = ID_RECENT,
                name = "Ouvidas recentemente",
                subtitle = "Histórico recente",
                icon = SmartPlaylistIcon.RECENT,
                tracks = recent,
            )
        }

        // 6. Redescoberta (nunca ouvidas ou sem ouvir há +30 dias)
        val forgottenCutoffMs = nowMs - FORGOTTEN_WINDOW_DAYS * 86_400_000L
        val forgotten = tracks
            .filter { track ->
                val st = stats[track.id]
                st == null || st.playCount == 0 || st.lastPlayedAtMs < forgottenCutoffMs
            }
            .shuffled(Random(dailySeed xor 0x5A5A5A5AL))
            .take(40)
        if (tracks.size >= 8 && forgotten.size >= 3) {
            result += SmartPlaylist(
                id = ID_FORGOTTEN,
                name = "Redescoberta",
                subtitle = "Sem ouvir há +30 dias",
                icon = SmartPlaylistIcon.FORGOTTEN,
                tracks = forgotten,
            )
        }

        // 7. Sets & Longas (> 6 min)
        val longTracks = tracks
            .filter { it.duration >= LONG_TRACK_MIN_MS }
            .sortedByDescending { it.duration }
        if (longTracks.size >= 2) {
            result += SmartPlaylist(
                id = ID_LONG_SETS,
                name = "Sets & Longas",
                subtitle = "Mais de 6 min",
                icon = SmartPlaylistIcon.LONG_SETS,
                tracks = longTracks,
            )
        }

        // 8. Gêneros & Estilos automáticos (3 camadas: tag GENRE, subpasta, título/artista/álbum)
        val genreBuckets = linkedMapOf<String, Pair<String, MutableList<Track>>>()
        for (track in tracks) {
            val matchedStyles = detectStyles(track)
            for ((slug, displayName) in matchedStyles) {
                val entry = genreBuckets.getOrPut(slug) { displayName to mutableListOf() }
                entry.second.add(track)
            }
        }

        genreBuckets.entries
            .filter { it.value.second.size >= MIN_GENRE_TRACKS }
            .sortedByDescending { it.value.second.size }
            .forEach { (slug, pair) ->
                val (displayName, genreTracks) = pair
                result += SmartPlaylist(
                    id = "$GENRE_PREFIX$slug",
                    name = displayName,
                    subtitle = "Estilo detectado",
                    icon = SmartPlaylistIcon.GENRE,
                    tracks = genreTracks,
                )
            }

        return result
    }

    private fun buildDailyMix(
        tracks: List<Track>,
        newTracks: List<Track>,
        stats: Map<Long, TrackStats>,
        seed: Long,
    ): List<Track> {
        val targetSize = minOf(DAILY_MIX_LIMIT, tracks.size)
        val rng = Random(seed)
        val pickedIds = LinkedHashSet<Long>(targetSize)
        val picked = ArrayList<Track>(targetSize)

        fun addFrom(candidates: List<Track>, limit: Int) {
            var added = 0
            for (track in candidates) {
                if (picked.size >= targetSize || added >= limit) break
                if (pickedIds.add(track.id)) {
                    picked += track
                    added++
                }
            }
        }

        // ~60% favoritas e mais ouvidas
        val favoriteAndTop = tracks
            .filter { (stats[it.id]?.isFavorite == true) || ((stats[it.id]?.playCount ?: 0) > 0) }
            .sortedByDescending { track ->
                val st = stats[track.id]
                (if (st?.isFavorite == true) 100 else 0) + (st?.playCount ?: 0)
            }
            .take(40)
            .shuffled(rng)
        addFrom(favoriteAndTop, (targetSize * 0.6f).toInt().coerceAtLeast(1))

        // ~20% novas
        addFrom(newTracks.shuffled(rng), (targetSize * 0.2f).toInt().coerceAtLeast(1))

        // ~20% pouco ouvidas / redescoberta
        val leastPlayed = tracks
            .sortedBy { stats[it.id]?.playCount ?: 0 }
            .take((tracks.size / 2).coerceAtLeast(10))
            .shuffled(rng)
        addFrom(leastPlayed, (targetSize * 0.2f).toInt().coerceAtLeast(1))

        // Completar até targetSize se algum bucket estava vazio (ex.: primeiro dia de uso)
        if (picked.size < targetSize) {
            addFrom(tracks.shuffled(rng), targetSize - picked.size)
        }

        return picked.shuffled(Random(seed xor 0x13579BDFL))
    }

    private fun detectStyles(track: Track): List<Pair<String, String>> {
        val matched = LinkedHashMap<String, String>()

        val normalizedGenre = normalize(track.genre)
        val subfolder = track.folder
            .substringAfter('/', missingDelimiterValue = "")
            .let { normalize(it) }
        val textBlob = normalize("${track.title} ${track.artist} ${track.album}")

        // Match against canonical curated rules across all 3 layers
        for (rule in styleRules) {
            val matchesGenre = normalizedGenre.isNotEmpty() && rule.patterns.any { it.containsMatchIn(normalizedGenre) }
            val matchesFolder = subfolder.isNotEmpty() && rule.patterns.any { it.containsMatchIn(subfolder) }
            val matchesText = rule.patterns.any { it.containsMatchIn(textBlob) }

            if (matchesGenre || matchesFolder || matchesText) {
                matched[rule.slug] = rule.displayName
            }
        }

        // Also preserve clean custom ID3 genre tags not covered by curated rules
        if (matched.isEmpty() && isValidCustomGenre(track.genre)) {
            val cleanDisplay = track.genre.trim()
            val slug = normalizedGenre.replace(NON_ALNUM_REGEX, "-").trim('-')
            if (slug.isNotEmpty()) {
                matched[slug] = cleanDisplay.replaceFirstChar {
                    if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
                }
            }
        }

        return matched.entries.map { it.key to it.value }
    }

    private fun isValidCustomGenre(rawGenre: String): Boolean {
        val trimmed = rawGenre.trim()
        if (trimmed.length < 3 || trimmed.length > 28) return false
        if (NUMERIC_GENRE_REGEX.matches(trimmed)) return false
        val lower = normalize(trimmed)
        return lower !in setOf("other", "unknown", "none", "misc", "music", "audio", "genre", "outro", "desconhecido")
    }

    private fun currentDailySeed(nowMs: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        return cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    }

    private fun wordPatterns(vararg keywords: String): List<Regex> {
        return keywords.map { kw ->
            val escaped = Regex.escape(normalize(kw))
            Regex("(?<![a-z0-9])$escaped(?![a-z0-9])")
        }
    }

    private fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        return Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(DIACRITICS_REGEX, "")
            .lowercase(Locale.ROOT)
    }
}
