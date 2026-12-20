package com.example.data

import java.util.Calendar
import kotlin.math.floor
import kotlin.random.Random

fun formatClock(sec: Double): String {
    val safe = if (!sec.isFinite() || sec < 0.0) 0.0 else sec
    val s = floor(safe).toInt()
    val m = s / 60
    val h = m / 60
    val rs = s % 60
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m % 60, rs)
    } else {
        "%d:%02d".format(m, rs)
    }
}

fun filterTracks(tracks: List<Track>, minDuration: Int, hidden: List<String>): List<Track> {
    if (hidden.isEmpty() && minDuration <= 0) return tracks
    return tracks.filter { t ->
        if (hidden.contains(t.folder)) return@filter false
        if (minDuration > 0 && t.duration > 0.0 && t.duration < minDuration) return@filter false
        true
    }
}

fun sortTracks(tracks: List<Track>, sort: SortKey, dir: SortDir): List<Track> {
    val mult = if (dir == SortDir.ASC) 1 else -1
    val cmpStr = { a: String, b: String -> a.compareTo(b, ignoreCase = true) * mult }
    return tracks.sortedWith { a, b ->
        when (sort) {
            SortKey.ARTIST -> cmpStr(a.artist, b.artist).takeIf { it != 0 } ?: cmpStr(a.title, b.title)
            SortKey.ALBUM -> cmpStr(a.album, b.album).takeIf { it != 0 }
                ?: ((a.trackNo ?: 999) - (b.trackNo ?: 999)).takeIf { it != 0 }
                ?: cmpStr(a.title, b.title)
            SortKey.ADDED -> {
                val cmp = a.addedAt.compareTo(b.addedAt) * mult
                if (cmp != 0) cmp else cmpStr(a.title, b.title)
            }
            SortKey.DURATION -> a.duration.compareTo(b.duration) * mult
            SortKey.PLAYS -> {
                val cmp = (a.playCount - b.playCount) * mult
                if (cmp != 0) cmp else cmpStr(a.title, b.title)
            }
            SortKey.TITLE -> cmpStr(a.title, b.title)
        }
    }
}

fun shuffleAfter(ids: List<String>, index: Int): List<String> {
    if (ids.size <= 1) return ids
    val safeIndex = index.coerceIn(0, ids.lastIndex)
    val head = ids.subList(0, safeIndex + 1)
    val rest = ids.subList(safeIndex + 1, ids.size).toMutableList()
    for (i in rest.lastIndex downTo 1) {
        val j = Random.nextInt(i + 1)
        val tmp = rest[i]
        rest[i] = rest[j]
        rest[j] = tmp
    }
    return head + rest
}

fun <T> moveItem(items: List<T>, from: Int, to: Int): List<T> {
    if (from == to || from < 0 || to < 0 || from >= items.size || to >= items.size) return items
    val next = items.toMutableList()
    val item = next.removeAt(from)
    next.add(to, item)
    return next
}

data class AlbumGroup(val album: String, val artist: String, val tracks: List<Track>)
data class ArtistGroup(val artist: String, val tracks: List<Track>, val albums: Int)
data class FolderGroup(val folder: String, val tracks: List<Track>)

fun groupAlbums(tracks: List<Track>): List<AlbumGroup> {
    val map = LinkedHashMap<Pair<String, String>, MutableList<Track>>()
    for (t in tracks) {
        map.getOrPut(t.album to t.artist) { mutableListOf() }.add(t)
    }
    return map.entries
        .map { (key, list) -> AlbumGroup(album = key.first, artist = key.second, tracks = list) }
        .sortedWith { a, b -> a.album.compareTo(b.album, ignoreCase = true) }
}

fun groupArtists(tracks: List<Track>): List<ArtistGroup> {
    val map = LinkedHashMap<String, MutableList<Track>>()
    for (t in tracks) {
        map.getOrPut(t.artist) { mutableListOf() }.add(t)
    }
    return map.entries
        .map { (artist, list) ->
            ArtistGroup(artist = artist, tracks = list, albums = list.map { it.album }.toSet().size)
        }
        .sortedWith { a, b -> a.artist.compareTo(b.artist, ignoreCase = true) }
}

fun groupFolders(tracks: List<Track>): List<FolderGroup> {
    val map = LinkedHashMap<String, MutableList<Track>>()
    for (t in tracks) {
        map.getOrPut(t.folder) { mutableListOf() }.add(t)
    }
    return map.entries
        .map { (folder, list) -> FolderGroup(folder = folder, tracks = list) }
        .sortedWith { a, b -> a.folder.compareTo(b.folder, ignoreCase = true) }
}

fun inProgress(t: Track): Boolean =
    t.lastPosition > 5.0 && t.duration > 0.0 && t.duration - t.lastPosition > 8.0

fun continueTracks(tracks: List<Track>): List<Track> =
    tracks.filter(::inProgress).sortedByDescending { it.lastPlayed }

fun recentTracks(tracks: List<Track>): List<Track> =
    tracks.filter { it.lastPlayed > 0L }.sortedByDescending { it.lastPlayed }

fun addedTracks(tracks: List<Track>): List<Track> =
    tracks.sortedByDescending { it.addedAt }

fun mostTracks(tracks: List<Track>): List<Track> =
    tracks.sortedWith(compareByDescending<Track> { it.playCount }.thenByDescending { it.lastPlayed })

data class SearchResults(
    val tracks: List<Track> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<String> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val folders: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = tracks.isEmpty() && albums.isEmpty() && artists.isEmpty() &&
            playlists.isEmpty() && folders.isEmpty()
}

fun searchLibrary(query: String, tracks: List<Track>, playlists: List<Playlist>): SearchResults {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return SearchResults()
    fun hit(s: String) = s.lowercase().contains(q)
    return SearchResults(
        tracks = tracks.filter { hit(it.title) || hit(it.artist) || hit(it.album) }.take(8),
        albums = groupAlbums(tracks.filter { hit(it.album) || hit(it.artist) }).take(6),
        artists = tracks.filter { hit(it.artist) }.map { it.artist }.distinct().take(6),
        playlists = playlists.filter { hit(it.name) }.take(6),
        folders = tracks.filter { hit(it.folder) }.map { it.folder }.distinct().take(6),
    )
}

fun greeting(): String {
    val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        h < 5 -> "Still listening"
        h < 12 -> "Good morning"
        h < 17 -> "Good afternoon"
        else -> "Good evening"
    }
}

fun speedLabel(speed: Float): String {
    val s = speed.toString().removeSuffix(".0")
    return "${s}×"
}

fun titleFromFileName(name: String): Pair<String, String> {
    val base = name.replace(Regex("\\.[^.]+$"), "").replace('_', ' ').trim()
    val parts = base.split(Regex("\\s+-\\s+"))
    return if (parts.size >= 2) {
        parts[0].trim() to parts.drop(1).joinToString(" - ").trim()
    } else {
        "" to (base.ifBlank { "Unknown title" })
    }
}

/**
 * Resolves the initial navigation destination safely:
 * - Honors rememberLastTab if enabled, otherwise startupTab.
 * - Ensures the destination is present in the visible navigation bar.
 * - Falls back to HOME (if visible) or the first visible destination.
 */
fun resolveStartupNavId(
    startupTab: NavId,
    rememberLastTab: Boolean,
    lastOpenedTab: NavId?,
    navItems: List<NavId>,
): NavId {
    val preferred = if (rememberLastTab && lastOpenedTab != null) lastOpenedTab else startupTab
    if (navItems.isEmpty()) return NavId.HOME
    if (preferred in navItems) return preferred
    if (NavId.HOME in navItems) return NavId.HOME
    return navItems.first()
}

/**
 * Calculates the updated current playback index when a queue item moves from [from] to [to].
 * Preserves identity of the currently playing track even when duplicate track IDs exist.
 */
fun adjustIndexAfterMove(currentIndex: Int, from: Int, to: Int, size: Int): Int {
    if (size <= 0) return 0
    if (from == to || from !in 0 until size || to !in 0 until size) {
        return currentIndex.coerceIn(0, size - 1)
    }
    return when {
        currentIndex == from -> to
        from < currentIndex && to >= currentIndex -> currentIndex - 1
        from > currentIndex && to <= currentIndex -> currentIndex + 1
        else -> currentIndex
    }.coerceIn(0, size - 1)
}

/**
 * Maps a normalized vertical volume delta in [-1, 1] onto an integer AudioManager step.
 */
fun computeTargetVolumeStep(
    startVolume: Int,
    cumulativeDeltaFraction: Float,
    minVolume: Int,
    maxVolume: Int,
): Int {
    if (maxVolume <= minVolume) return minVolume
    val span = (maxVolume - minVolume).toFloat()
    val raw = startVolume + cumulativeDeltaFraction * span
    return kotlin.math.round(raw).toInt().coerceIn(minVolume, maxVolume)
}

/**
 * Evaluates the two strict full-screen player dismissal conditions:
 * 1. Downward drag reaches at least [dismissFraction] (default 70%) of measured player height.
 * 2. Deliberate fast downward fling exceeding [flingVelocityThresholdPx] after moving at least [minFlingDisplacementPx].
 */
fun shouldDismissPlayer(
    dragDistancePx: Float,
    containerHeightPx: Float,
    velocityYPxPerSec: Float,
    minFlingDisplacementPx: Float,
    dismissFraction: Float = 0.70f,
    flingVelocityThresholdPx: Float = 1350f,
): Boolean {
    if (dragDistancePx <= 0f) return false
    val distanceMet = containerHeightPx > 0f && dragDistancePx >= containerHeightPx * dismissFraction
    val flingMet = dragDistancePx >= minFlingDisplacementPx && velocityYPxPerSec >= flingVelocityThresholdPx
    return distanceMet || flingMet
}

/**
 * Evaluates whether an upward drag/fling from the bottom navigation or mini-player should expand the full player.
 * [upwardDistancePx] and [upwardVelocityPxPerSec] are positive magnitudes moving upward.
 */
fun shouldExpandPlayer(
    upwardDistancePx: Float,
    expandTravelPx: Float,
    upwardVelocityPxPerSec: Float,
    minFlingDisplacementPx: Float,
    expandFraction: Float = 0.28f,
    flingVelocityThresholdPx: Float = 880f,
): Boolean {
    if (upwardDistancePx <= 0f) return false
    val distanceMet = expandTravelPx > 0f && upwardDistancePx >= expandTravelPx * expandFraction
    val flingMet = upwardDistancePx >= minFlingDisplacementPx && upwardVelocityPxPerSec >= flingVelocityThresholdPx
    return distanceMet || flingMet
}

const val THUMBNAIL_EXPAND_FRACTION: Float = 0.33f

/**
 * Evaluates whether an upward drag/fling originating specifically on the mini-player artwork thumbnail
 * should expand the full-screen player. Uses an exact 33% fraction of measured [expandTravelPx]
 * without altering [shouldExpandPlayer]'s global 28% default used by other entry points.
 */
fun shouldExpandPlayerFromThumbnail(
    upwardDistancePx: Float,
    expandTravelPx: Float,
    upwardVelocityPxPerSec: Float,
    minFlingDisplacementPx: Float,
    flingVelocityThresholdPx: Float = 880f,
): Boolean = shouldExpandPlayer(
    upwardDistancePx = upwardDistancePx,
    expandTravelPx = expandTravelPx,
    upwardVelocityPxPerSec = upwardVelocityPxPerSec,
    minFlingDisplacementPx = minFlingDisplacementPx,
    expandFraction = THUMBNAIL_EXPAND_FRACTION,
    flingVelocityThresholdPx = flingVelocityThresholdPx,
)


