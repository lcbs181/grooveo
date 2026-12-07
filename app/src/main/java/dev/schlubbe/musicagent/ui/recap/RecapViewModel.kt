package dev.schlubbe.musicagent.ui.recap

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.schlubbe.musicagent.data.local.dao.PlayEventDao
import dev.schlubbe.musicagent.data.local.dao.TrackDao
import dev.schlubbe.musicagent.data.local.entity.TrackEntity
import dev.schlubbe.musicagent.data.recommend.DayPart
import dev.schlubbe.musicagent.data.recommend.PlaybackSignals
import dev.schlubbe.musicagent.data.recommend.YearRecap
import dev.schlubbe.musicagent.data.remote.dto.TrackResultDto
import dev.schlubbe.musicagent.data.repository.PlaylistRepository
import dev.schlubbe.musicagent.playback.PlayerController
import dev.schlubbe.musicagent.ui.theme.HolidayClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class RecapArtist(val name: String, val plays: Int, val imageUrl: String?)

data class RecapUiState(
    val loading: Boolean = true,
    val year: Int = YearRecap.yearFor(HolidayClock.today()),
    val hasEnough: Boolean = false,
    val totalMinutes: Long = 0,
    val trackCount: Int = 0,
    val artistCount: Int = 0,
    val topArtists: List<RecapArtist> = emptyList(),
    val topTracks: List<TrackResultDto> = emptyList(),
    val topTrackPlays: List<Int> = emptyList(),
    /** Up to [YearRecap.PLAYLIST_COUNT] most heard tracks, for "Als Playlist speichern". */
    val playlistTracks: List<TrackResultDto> = emptyList(),
    val topMonth: Int? = null,
    val topDayPart: DayPart? = null,
    val busiestDay: Pair<LocalDate, Int>? = null,
    /** Id of the playlist saved from the top tracks, once it exists. */
    val savedPlaylistId: String? = null,
)

/** Loads the listener's year from the local play history (nothing leaves the phone). */
@HiltViewModel
class RecapViewModel @Inject constructor(
    private val playEventDao: PlayEventDao,
    private val trackDao: TrackDao,
    private val playerController: PlayerController,
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(RecapUiState())
    val state: StateFlow<RecapUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { load() }
    }

    private suspend fun load() {
        val zone = ZoneId.systemDefault()
        val year = YearRecap.yearFor(HolidayClock.today())
        val from = LocalDate.of(year, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val events = runCatching { playEventDao.since(from) }.getOrDefault(emptyList())
        val recap = YearRecap(events, year, zone)
        val most = recap.mostPlayed.mapNotNull { e -> trackDao.getById(e.key)?.let { it.toDto() to e.plays } }
        val tracks = most.take(YearRecap.TOP_COUNT)
        // An artist's picture is the cover of their track heard most this year.
        val artists = recap.topArtists.map { a ->
            val norm = PlaybackSignals.normalizeArtist(a.key)
            val best = events.filter { it.artist != null && PlaybackSignals.normalizeArtist(it.artist) == norm }
                .groupingBy { it.trackId }.eachCount().entries.sortedByDescending { it.value }
                .firstNotNullOfOrNull { trackDao.getById(it.key)?.thumbnailUrl }
            RecapArtist(a.key, a.plays, best)
        }
        _state.value = RecapUiState(
            loading = false,
            year = year,
            hasEnough = recap.hasEnough && tracks.isNotEmpty(),
            totalMinutes = recap.totalMinutes,
            trackCount = recap.trackCount,
            artistCount = recap.artistCount,
            topArtists = artists,
            topTracks = tracks.map { it.first },
            topTrackPlays = tracks.map { it.second },
            playlistTracks = most.map { it.first },
            topMonth = recap.topMonth,
            topDayPart = recap.topDayPart,
            busiestDay = recap.busiestDay,
        )
    }

    fun play(index: Int) {
        val queue = _state.value.topTracks
        if (index !in queue.indices) return
        viewModelScope.launch { playerController.playQueue(queue, index) }
    }

    /** Saves the most heard tracks as a playlist "Mein Jahr <year>" (once). */
    fun savePlaylist() {
        val s = _state.value
        if (s.savedPlaylistId != null || s.playlistTracks.isEmpty()) return
        viewModelScope.launch {
            runCatching {
                val playlist = playlistRepository.create("Mein Jahr ${s.year}")
                s.playlistTracks.forEach { playlistRepository.addTrack(playlist.id, it) }
                _state.update { it.copy(savedPlaylistId = playlist.id) }
            }
        }
    }
}

private fun TrackEntity.toDto() = TrackResultDto(
    source = source, sourceId = sourceId, title = title, artist = artist, album = album,
    durationSec = durationSec, thumbnailUrl = thumbnailUrl, webpageUrl = webpageUrl, genre = genre,
)
