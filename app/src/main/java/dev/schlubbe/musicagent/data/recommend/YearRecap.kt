package dev.schlubbe.musicagent.data.recommend

import dev.schlubbe.musicagent.data.local.entity.PlayEventEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One ranked entry of the year in review: a track or an artist, how often it was heard. */
data class RecapEntry(
    /** Track id ("source:sourceId") for a track, the display name for an artist. */
    val key: String,
    val plays: Int,
    val listenedMs: Long,
)

/** When in the day most of the listening happened. */
enum class DayPart { MORNING, DAY, EVENING, NIGHT }

/**
 * The listener's year in Dawn Music, computed from the [PlayEventEntity] rows of one
 * calendar year: minutes heard, top artists and tracks, the busiest month and time of
 * day. Pure, so it can be tested without a database. Plays skipped within
 * [PlaybackSignals.EARLY_SKIP_MS] count for the minutes but not for the rankings.
 */
class YearRecap(events: List<PlayEventEntity>, val year: Int, zone: ZoneId = ZoneId.systemDefault()) {
    private val inYear = events.filter { Instant.ofEpochMilli(it.startedAt).atZone(zone).year == year }
    private val counted = inYear.filter { it.endReason != EndReason.SKIP_EARLY.name }

    val totalMinutes: Long = inYear.sumOf { it.listenedMs.coerceAtLeast(0) } / 60_000
    val trackCount: Int = counted.map { it.trackId }.distinct().size
    val artistCount: Int = counted.mapNotNull { it.artist?.takeIf(String::isNotBlank)?.let(PlaybackSignals::normalizeArtist) }.distinct().size

    /** Enough history for a review worth showing. */
    val hasEnough: Boolean = counted.size >= MIN_PLAYS && totalMinutes >= MIN_MINUTES

    /** The [PLAYLIST_COUNT] most heard tracks; the first [TOP_COUNT] are the top list. */
    val mostPlayed: List<RecapEntry> = rank(counted.groupBy { it.trackId }, PLAYLIST_COUNT)
    val topTracks: List<RecapEntry> = mostPlayed.take(TOP_COUNT)

    /** Artists by their most used spelling, ranked like [topTracks]. */
    val topArtists: List<RecapEntry> = counted.filter { !it.artist.isNullOrBlank() }
        .groupBy { PlaybackSignals.normalizeArtist(it.artist!!) }
        .let { groups -> rank(groups).map { e -> e.copy(key = groups.getValue(e.key).groupingBy { it.artist!!.trim() }.eachCount().maxBy { it.value }.key) } }

    /** Month (1-12) with the most minutes, or null without plays. */
    val topMonth: Int? = inYear.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).monthValue }
        .maxByOrNull { (_, plays) -> plays.sumOf { it.listenedMs } }?.key

    val topDayPart: DayPart? = inYear.groupBy { dayPart(Instant.ofEpochMilli(it.startedAt).atZone(zone).hour) }
        .maxByOrNull { (_, plays) -> plays.sumOf { it.listenedMs } }?.key

    /** Most plays on a single day, and which day that was. */
    val busiestDay: Pair<LocalDate, Int>? = counted.groupBy { Instant.ofEpochMilli(it.startedAt).atZone(zone).toLocalDate() }
        .maxByOrNull { it.value.size }?.let { it.key to it.value.size }

    private fun rank(groups: Map<String, List<PlayEventEntity>>, limit: Int = TOP_COUNT): List<RecapEntry> = groups
        .map { (key, plays) -> RecapEntry(key, plays.size, plays.sumOf { it.listenedMs }) }
        .sortedWith(compareByDescending<RecapEntry> { it.plays }.thenByDescending { it.listenedMs })
        .take(limit)

    companion object {
        const val TOP_COUNT = 5
        const val PLAYLIST_COUNT = 30
        const val MIN_PLAYS = 10
        const val MIN_MINUTES = 20L

        fun dayPart(hour: Int): DayPart = when (hour) {
            in 5..10 -> DayPart.MORNING
            in 11..17 -> DayPart.DAY
            in 18..22 -> DayPart.EVENING
            else -> DayPart.NIGHT
        }

        /** The year a review shown on [today] looks back on: the current one in December,
         * the one just ended in January. */
        fun yearFor(today: LocalDate): Int = if (today.monthValue == 1) today.year - 1 else today.year

        /** The review is on offer from 1 December to 15 January. */
        fun inSeason(today: LocalDate): Boolean = today.monthValue == 12 || (today.monthValue == 1 && today.dayOfMonth <= 15)
    }
}
