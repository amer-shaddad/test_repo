package app.moonsign.countdown

import io.github.cosinekitty.astronomy.Time
import io.github.cosinekitty.astronomy.eclipticGeoMoon
import io.github.cosinekitty.astronomy.sunPosition
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.floor

/** The 12 tropical zodiac signs, each 30 degrees of ecliptic longitude. */
enum class Sign(val label: String, val symbol: String) {
    ARIES("Aries", "♈"),
    TAURUS("Taurus", "♉"),
    GEMINI("Gemini", "♊"),
    CANCER("Cancer", "♋"),
    LEO("Leo", "♌"),
    VIRGO("Virgo", "♍"),
    LIBRA("Libra", "♎"),
    SCORPIO("Scorpio", "♏"),
    SAGITTARIUS("Sagittarius", "♐"),
    CAPRICORN("Capricorn", "♑"),
    AQUARIUS("Aquarius", "♒"),
    PISCES("Pisces", "♓");

    companion object {
        fun ofLongitude(longitudeDeg: Double): Sign {
            val norm = ((longitudeDeg % 360.0) + 360.0) % 360.0
            return entries[floor(norm / 30.0).toInt() % 12]
        }
    }
}

/** A position on the zodiac: sign plus degrees/minutes inside that sign. */
data class ZodiacPosition(val longitude: Double) {
    val sign: Sign get() = Sign.ofLongitude(longitude)
    private val inSign: Double get() = (((longitude % 360.0) + 360.0) % 360.0) % 30.0
    val degree: Int get() = floor(inSign).toInt()
    val minute: Int get() = floor((inSign - degree) * 60.0).toInt()
    /** Distance in degrees to the nearest sign boundary. */
    val distanceToCusp: Double get() = minOf(inSign, 30.0 - inSign)
    fun format(): String = "${sign.label} $degree°${minute.toString().padStart(2, '0')}′"
}

object MoonCalc {

    private fun astroTime(instant: Instant): Time =
        Time.fromMillisecondsSince1970(instant.toEpochMilli())

    /** Apparent tropical longitude of the Sun (true equinox of date). */
    fun sunPosition(instant: Instant): ZodiacPosition =
        ZodiacPosition(sunPosition(astroTime(instant)).elon)

    /** Geocentric tropical longitude of the Moon (true equinox of date). */
    fun moonPosition(instant: Instant): ZodiacPosition =
        ZodiacPosition(eclipticGeoMoon(astroTime(instant)).lon)

    fun moonSign(instant: Instant): Sign = moonPosition(instant).sign

    /** Converts a local birth date/time at a place (time zone) to an exact instant. */
    fun birthInstant(local: LocalDateTime, zone: ZoneId): Instant =
        local.atZone(zone).toInstant()

    fun sunSignAtBirth(local: LocalDateTime, zone: ZoneId): ZodiacPosition =
        sunPosition(birthInstant(local, zone))

    /**
     * Finds the next moment after [from] at which the Moon changes sign.
     * The Moon moves about 12–15° a day, so a 6-hour step can never skip
     * a whole 30° sign. The exact crossing is then refined to within a second.
     */
    fun nextSignChange(from: Instant): Pair<Instant, Sign> {
        val startSign = moonSign(from)
        val stepSeconds = 6L * 3600L
        var lo = from
        var hi = from.plusSeconds(stepSeconds)
        var guard = 0
        while (moonSign(hi) == startSign) {
            lo = hi
            hi = hi.plusSeconds(stepSeconds)
            if (++guard > 40) error("Moon sign change not found")
        }
        // Binary search: lo is still in startSign, hi is already past it.
        while (hi.epochSecond - lo.epochSecond > 1) {
            val mid = Instant.ofEpochSecond((lo.epochSecond + hi.epochSecond) / 2)
            if (moonSign(mid) == startSign) lo = mid else hi = mid
        }
        return hi to moonSign(hi)
    }

    /** Next time the Moon enters [target] after [from]. */
    fun nextEntry(target: Sign, from: Instant): Instant {
        var t = from
        repeat(14) {
            val (at, sign) = nextSignChange(t)
            if (sign == target) return at
            t = at
        }
        error("Moon entry into $target not found")
    }

    /** Most recent time the Moon entered its current sign, at or before [from]. */
    fun lastEntry(from: Instant): Instant {
        // Search forward from 3 days earlier (a sign lasts at most ~2.75 days).
        val current = moonSign(from)
        var t = from.minusSeconds(3L * 86400L)
        repeat(6) {
            val (at, sign) = nextSignChange(t)
            if (sign == current && !at.isAfter(from)) {
                // Make sure there isn't a later entry before `from`.
                val (next, _) = nextSignChange(at)
                if (next.isAfter(from)) return at
            }
            t = at
        }
        error("Previous entry not found")
    }

    sealed interface Status {
        val target: Sign
        /** The moment the current countdown runs to. */
        val countdownTo: Instant
            get() = when (this) {
                is Waiting -> entersAt
                is InSign -> leavesAt
            }
        /** Moon is outside the target sign; it will enter at [entersAt]. */
        data class Waiting(
            override val target: Sign,
            val currentMoonSign: Sign,
            val entersAt: Instant,
            val leavesAt: Instant,
        ) : Status
        /** Moon is in the target sign now; it entered at [enteredAt] and leaves at [leavesAt]. */
        data class InSign(
            override val target: Sign,
            val enteredAt: Instant,
            val leavesAt: Instant,
        ) : Status
    }

    /**
     * Counts completed passes of the Moon through [target] between [from] and [to]:
     * the number of times it left the sign in that span.
     */
    fun countExits(target: Sign, from: Instant, to: Instant): Int {
        if (!from.isBefore(to)) return 0
        var count = 0
        var t = from
        var current = moonSign(t)
        while (true) {
            val (at, next) = nextSignChange(t)
            if (at.isAfter(to)) return count
            if (current == target) count++
            current = next
            t = at
        }
    }

    fun status(target: Sign, now: Instant): Status {
        val current = moonSign(now)
        return if (current == target) {
            Status.InSign(target, lastEntry(now), nextSignChange(now).first)
        } else {
            val enters = nextEntry(target, now)
            Status.Waiting(target, current, enters, nextSignChange(enters).first)
        }
    }
}
