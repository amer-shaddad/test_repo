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
    private val prefs = context.getSharedPreferences("birth", Context.MODE_PRIVATE)

    fun load(): BirthData? {
        val date = prefs.getString("date", null) ?: return null
        val time = prefs.getString("time", null) ?: return null
        val zone = prefs.getString("zone", null) ?: return null
        return runCatching {
            BirthData(
                name = prefs.getString("name", "") ?: "",
                date = LocalDate.parse(date),
                time = LocalTime.parse(time),
                placeLabel = prefs.getString("place", "") ?: "",
                zoneId = ZoneId.of(zone).id,
                countUpFrom = prefs.getString("countUpFrom", null)?.let { LocalDateTime.parse(it) },
            )
        }.getOrNull()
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
