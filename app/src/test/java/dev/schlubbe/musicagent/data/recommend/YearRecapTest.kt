package dev.schlubbe.musicagent.data.recommend

import dev.schlubbe.musicagent.data.local.entity.PlayEventEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset

class YearRecapTest {
    private val zone = ZoneOffset.UTC

    private fun play(track: String, artist: String?, at: LocalDateTime, reason: EndReason = EndReason.COMPLETE, minutes: Long = 3) =
        PlayEventEntity(
            trackId = track, artist = artist, startedAt = at.toInstant(zone).toEpochMilli(),
            listenedMs = minutes * 60_000, durationMs = 180_000, endReason = reason.name,
        )

    @Test fun `ranks tracks and artists of the year, early skips count for minutes only`() {
        val evening = LocalDateTime.of(2026, 10, 3, 20, 0)
        val events = List(5) { play("t1", "Ocean Band", evening.plusDays(it.toLong())) } +
            List(3) { play("t2", "ocean band ", evening.plusDays(it.toLong())) } +
            List(4) { play("t3", "Other", LocalDateTime.of(2026, 3, 1, 8, 0)) } +
            List(9) { play("t4", "Skipped", evening, EndReason.SKIP_EARLY, minutes = 0) } +
            play("old", "Old", LocalDateTime.of(2025, 12, 31, 23, 0))
        val r = YearRecap(events, 2026, zone)

        assertEquals(listOf("t1", "t3", "t2"), r.topTracks.map { it.key })
        assertEquals(listOf("Ocean Band", "Other"), r.topArtists.map { it.key })
        assertEquals(8, r.topArtists.first().plays)
        assertEquals(36L, r.totalMinutes)
        assertEquals(3, r.trackCount)
        assertEquals(2, r.artistCount)
        assertEquals(10, r.topMonth)
        assertEquals(DayPart.EVENING, r.topDayPart)
        assertTrue(r.hasEnough)
    }

    @Test fun `too little history is no review`() {
        val r = YearRecap(listOf(play("t1", "A", LocalDateTime.of(2026, 5, 1, 12, 0))), 2026, zone)
        assertFalse(r.hasEnough)
    }

    @Test fun `season runs from December to mid January and looks back on the right year`() {
        assertTrue(YearRecap.inSeason(LocalDate.of(2026, 12, 1)))
        assertTrue(YearRecap.inSeason(LocalDate.of(2027, 1, 15)))
        assertFalse(YearRecap.inSeason(LocalDate.of(2027, 1, 16)))
        assertFalse(YearRecap.inSeason(LocalDate.of(2026, 11, 30)))
        assertEquals(2026, YearRecap.yearFor(LocalDate.of(2026, 12, 6)))
        assertEquals(2026, YearRecap.yearFor(LocalDate.of(2027, 1, 10)))
    }
}
