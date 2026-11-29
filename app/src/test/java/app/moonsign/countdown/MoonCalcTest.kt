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
}
