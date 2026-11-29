package app.moonsign.countdown

import android.content.Context
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class BirthData(
    val name: String,
    val date: LocalDate,
    val time: LocalTime,
    val placeLabel: String,
    val zoneId: String,
    /** Start of the count-up, in the phone's local time. Null if not set. */
    val countUpFrom: LocalDateTime? = null,
) {
    val zone: ZoneId get() = ZoneId.of(zoneId)
}

/** Saves the birth details on the phone so the countdown is there next time. */
class BirthStore(context: Context) {
    companion object {
        val DEFAULT = BirthData(
            name = "",
            date = LocalDate.of(1989, 5, 9),
            time = LocalTime.of(16, 55),
            placeLabel = "Nazareth, Northern District, Israel",
            zoneId = "Asia/Jerusalem",
            countUpFrom = LocalDateTime.of(2026, 11, 26, 0, 0),
        )
    }

    private val prefs = context.getSharedPreferences("birth", Context.MODE_PRIVATE)

    /** Saved details, or the built-in defaults when nothing has been saved yet. */
    fun load(): BirthData {
        val date = prefs.getString("date", null) ?: return DEFAULT
        val time = prefs.getString("time", null) ?: return DEFAULT
        val zone = prefs.getString("zone", null) ?: return DEFAULT
        return runCatching {
            BirthData(
                name = prefs.getString("name", "") ?: "",
                date = LocalDate.parse(date),
                time = LocalTime.parse(time),
                placeLabel = prefs.getString("place", "") ?: "",
                zoneId = ZoneId.of(zone).id,
                countUpFrom = prefs.getString("countUpFrom", null)?.let { LocalDateTime.parse(it) },
            )
        }.getOrDefault(DEFAULT)
    }

    fun save(data: BirthData) {
        prefs.edit()
            .putString("name", data.name)
            .putString("date", data.date.toString())
            .putString("time", data.time.toString())
            .putString("place", data.placeLabel)
            .putString("zone", data.zoneId)
            .putString("countUpFrom", data.countUpFrom?.toString())
            .apply()
    }
}
