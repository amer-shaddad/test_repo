package app.moonsign.countdown

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class MoonCalcTest {
    @Test
    fun may9IsTaurus() {
        val p = MoonCalc.sunSignAtBirth(LocalDateTime.of(1990, 5, 9, 12, 0), ZoneId.of("Asia/Damascus"))
        assertEquals(Sign.TAURUS, p.sign)
    }

    @Test
    fun equinoxCuspDependsOnTime() {
        // The March 2000 equinox was at about 07:35 UTC.
        assertEquals(Sign.PISCES, MoonCalc.sunPosition(Instant.parse("2000-03-20T07:30:00Z")).sign)
        assertEquals(Sign.ARIES, MoonCalc.sunPosition(Instant.parse("2000-03-20T07:40:00Z")).sign)
    }

    @Test
    fun moonIngressMatchesReference() {
        // Cross-checked with PyEphem: Moon enters Taurus 2026-12-19 ~20:29:55 UTC.
        val at = MoonCalc.nextEntry(Sign.TAURUS, Instant.parse("2026-11-29T16:00:00Z"))
        val ref = Instant.parse("2026-12-19T20:29:50Z")
        assertTrue("got $at", Duration.between(ref, at).abs().seconds < 120)
    }

    @Test
    fun inSignStatusHasEntryBeforeNowAndExitAfter() {
        val now = Instant.parse("2026-12-20T12:00:00Z")
        val s = MoonCalc.status(Sign.TAURUS, now)
        assertTrue(s is MoonCalc.Status.InSign)
        s as MoonCalc.Status.InSign
        assertTrue(s.enteredAt.isBefore(now) && s.leavesAt.isAfter(now))
        assertEquals(Sign.GEMINI, MoonCalc.moonSign(s.leavesAt.plusSeconds(5)))
    }

    @Test
    fun defaultBirthIsTaurus() {
        val d = BirthStore.DEFAULT
        assertEquals(Sign.TAURUS, MoonCalc.sunSignAtBirth(LocalDateTime.of(d.date, d.time), d.zone).sign)
    }

    @Test
    fun cyclesCountExitsSinceStart() {
        // Moon left Taurus 2026-11-24 ~11:10 UTC and 2026-12-21 ~22:28 UTC.
        val start = Instant.parse("2026-11-25T22:00:00Z")
        assertEquals(0, MoonCalc.countExits(Sign.TAURUS, start, Instant.parse("2026-12-21T22:00:00Z")))
        assertEquals(1, MoonCalc.countExits(Sign.TAURUS, start, Instant.parse("2026-12-22T17:00:00Z")))
        assertEquals(2, MoonCalc.countExits(Sign.TAURUS, Instant.parse("2026-11-20T00:00:00Z"), Instant.parse("2026-12-22T17:00:00Z")))
    }

    @Test
    fun screenshotCountdownIsNextEntry() {
        // Dev's screenshot: 2026-12-22 18:59 Asia/Jerusalem showed 24d 11h.
        val now = Instant.parse("2026-12-22T16:59:00Z")
        val s = MoonCalc.status(Sign.TAURUS, now)
        assertTrue(s is MoonCalc.Status.Waiting)
        val left = Duration.between(now, s.countdownTo).seconds
        assertEquals(24L, left / 86400)
        assertEquals(11L, (left % 86400) / 3600)
    }
}
