package app.moonsign.countdown

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private val Night = Color(0xFF0B1026)
private val NightCard = Color(0xFF161D3F)
private val MoonGold = Color(0xFFF4E3B0)
private val Lavender = Color(0xFFB9B4E8)
private val Muted = Color(0xFF8A90B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = BirthStore(this)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = MoonGold,
                    onPrimary = Night,
                    secondary = Lavender,
                    background = Night,
                    surface = NightCard,
                    onSurface = Color.White,
                    onBackground = Color.White,
                )
            ) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Night, Color(0xFF1B1745))))
                        .safeDrawingPadding()
                ) {
                    MoonApp(store)
                }
            }
        }
    }
}

@Composable
private fun MoonApp(store: BirthStore) {
    var birth by remember { mutableStateOf(store.load()) }
    var editing by remember { mutableStateOf(birth == null) }

    val current = birth
    if (editing || current == null) {
        SetupScreen(
            initial = current,
            canCancel = current != null,
            onCancel = { editing = false },
            onSave = {
                store.save(it)
                birth = it
                editing = false
            },
        )
    } else {
        CountdownScreen(current, onEdit = { editing = true })
    }
}

// ---------------------------------------------------------------- Setup screen

@Composable
private fun SetupScreen(
    initial: BirthData?,
    canCancel: Boolean,
    onCancel: () -> Unit,
    onSave: (BirthData) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var date by remember { mutableStateOf(initial?.date) }
    var time by remember { mutableStateOf(initial?.time) }
    var placeLabel by remember { mutableStateOf(initial?.placeLabel ?: "") }
    var zoneId by remember { mutableStateOf(initial?.zoneId) }

    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<City>>(emptyList()) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var showZonePicker by remember { mutableStateOf(false) }

    fun runSearch() {
        if (query.isBlank()) return
        focus.clearFocus()
        searching = true
        searchError = null
        scope.launch {
            try {
                results = CitySearch.search(query)
                if (results.isEmpty()) searchError = "No places found. Try another spelling."
            } catch (e: Exception) {
                results = emptyList()
                searchError = "Couldn't search (are you online?). You can pick the time zone by hand below."
            } finally {
                searching = false
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("☾ Moon Countdown", color = MoonGold, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "Enter your birth details, like for a birth chart. We'll find your Sun sign " +
                "and count down to the Moon's next visit to it.",
            color = Muted,
        )

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name (optional)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        SectionLabel("Birth date")
        OutlinedButton(
            onClick = {
                val d = date ?: LocalDate.of(1990, 1, 1)
                DatePickerDialog(context, { _, y, m, day ->
                    date = LocalDate.of(y, m + 1, day)
                }, d.year, d.monthValue - 1, d.dayOfMonth).show()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)) ?: "Choose date")
        }

        SectionLabel("Birth time (local clock time where you were born)")
        OutlinedButton(
            onClick = {
                val t = time ?: LocalTime.NOON
                TimePickerDialog(context, { _, h, min ->
                    time = LocalTime.of(h, min)
                }, t.hour, t.minute, DateFormat.is24HourFormat(context)).show()
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(time?.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)) ?: "Choose time")
        }
        Text("Don't know the exact time? 12:00 noon is a fine guess.", color = Muted, fontSize = 13.sp)

        SectionLabel("Birth place")
        if (placeLabel.isNotBlank() && zoneId != null) {
            Card(colors = CardDefaults.cardColors(containerColor = NightCard)) {
                Column(Modifier.padding(14.dp)) {
                    Text(placeLabel, fontWeight = FontWeight.SemiBold)
                    Text("Time zone: $zoneId", color = Muted, fontSize = 13.sp)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search city") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = { runSearch() }, enabled = !searching) { Text("Search") }
        }
        if (searching) CircularProgressIndicator(Modifier.size(28.dp))
        searchError?.let { Text(it, color = Color(0xFFFFB4A9), fontSize = 14.sp) }
        results.forEach { city ->
            Card(
                colors = CardDefaults.cardColors(containerColor = NightCard),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        placeLabel = city.label
                        zoneId = city.timezone
                        results = emptyList()
                        query = ""
                    },
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(city.label)
                    Text(city.timezone, color = Muted, fontSize = 12.sp)
                }
            }
        }
        TextButton(onClick = { showZonePicker = true }) {
            Text(if (zoneId == null) "No internet? Pick a time zone by hand" else "Change time zone by hand")
        }

        val ready = date != null && time != null && zoneId != null
        Button(
            onClick = {
                onSave(
                    BirthData(
                        name = name.trim(),
                        date = date!!,
                        time = time!!,
                        placeLabel = placeLabel.ifBlank { zoneId!! },
                        zoneId = zoneId!!,
                    )
                )
            },
            enabled = ready,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("Start countdown", fontSize = 17.sp)
        }
        if (!ready) {
            Text("Choose a date, a time and a place to continue.", color = Muted, fontSize = 13.sp)
        }
        if (canCancel) {
            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        }
    }

    if (showZonePicker) {
        ZonePickerDialog(
            onDismiss = { showZonePicker = false },
            onPick = {
                zoneId = it
                if (placeLabel.isBlank()) placeLabel = it
                showZonePicker = false
            },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Lavender, fontSize = 14.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun ZonePickerDialog(onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var filter by remember { mutableStateOf("") }
    val all = remember { ZoneId.getAvailableZoneIds().filter { it.contains('/') }.sorted() }
    val shown = remember(filter) {
        val f = filter.trim().replace(' ', '_')
        if (f.isEmpty()) all else all.filter { it.contains(f, ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Time zone") },
        text = {
            Column {
                OutlinedTextField(
                    value = filter,
                    onValueChange = { filter = it },
                    label = { Text("Type a city, e.g. London") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(shown) { z ->
                        Text(
                            z.replace('_', ' '),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(z) }
                                .padding(vertical = 10.dp),
                        )
                        HorizontalDivider(color = NightCard)
                    }
                }
            }
        },
    )
}

// ------------------------------------------------------------ Countdown screen

@Composable
private fun CountdownScreen(birth: BirthData, onEdit: () -> Unit) {
    val sun = remember(birth) {
        MoonCalc.sunSignAtBirth(LocalDateTime.of(birth.date, birth.time), birth.zone)
    }
    var now by remember { mutableStateOf(Instant.now()) }
    var status by remember { mutableStateOf<MoonCalc.Status?>(null) }

    // Tick every second.
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(1000L - (System.currentTimeMillis() % 1000L))
        }
    }
    // Recalculate the Moon timing when we start and whenever a countdown hits zero.
    val needsRefresh = status.let { s ->
        s == null || s.target != sun.sign || !now.isBefore(
            when (s) {
                is MoonCalc.Status.Waiting -> s.entersAt
                is MoonCalc.Status.InSign -> s.leavesAt
            }
        )
    }
    LaunchedEffect(needsRefresh) {
        if (needsRefresh) {
            status = withContext(Dispatchers.Default) { MoonCalc.status(sun.sign, Instant.now()) }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val who = if (birth.name.isNotBlank()) "${birth.name}'s" else "Your"
        Text("$who Sun sign", color = Muted, fontSize = 15.sp)
        Text(sun.sign.symbol, color = MoonGold, fontSize = 64.sp)
        Text(sun.sign.label, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        Text("Sun at ${sun.format()}", color = Lavender, fontSize = 14.sp)
        if (sun.distanceToCusp < 1.0) {
            Text(
                "You were born close to the edge of two signs, so the birth time and place matter. " +
                    "Double-check them if this looks wrong.",
                color = Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
            )
        }

        when (val s = status) {
            null -> CircularProgressIndicator()
            is MoonCalc.Status.Waiting -> CountdownCard(
                headline = "The Moon enters ${s.target.label} in",
                remaining = Duration.between(now, s.entersAt),
                detailLines = listOf(
                    "Arrives: ${formatLocal(s.entersAt)}",
                    "Stays until: ${formatLocal(s.leavesAt)}",
                    "The Moon is in ${s.currentMoonSign.symbol} ${s.currentMoonSign.label} right now.",
                ),
            )
            is MoonCalc.Status.InSign -> CountdownCard(
                headline = "🌙 The Moon is in ${s.target.label} now!\nIt leaves in",
                remaining = Duration.between(now, s.leavesAt),
                detailLines = listOf(
                    "Arrived: ${formatLocal(s.enteredAt)}",
                    "Leaves: ${formatLocal(s.leavesAt)}",
                ),
            )
        }

        Spacer(Modifier.height(8.dp))
        Text(
            "Born ${birth.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))}, " +
                "${birth.time.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))} · ${birth.placeLabel}",
            color = Muted, fontSize = 13.sp, textAlign = TextAlign.Center,
        )
        OutlinedButton(onClick = onEdit) { Text("Edit birth details") }
        Text(
            "Times are shown in your phone's time zone (${ZoneId.systemDefault().id}).",
            color = Muted, fontSize = 11.sp, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun CountdownCard(headline: String, remaining: Duration, detailLines: List<String>) {
    val total = remaining.seconds.coerceAtLeast(0)
    val days = total / 86400
    val hours = (total % 86400) / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = NightCard),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(headline, color = Lavender, fontSize = 17.sp, textAlign = TextAlign.Center)
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                BigNumber(days, "days")
                BigNumber(hours, "hours")
            }
            Text(
                String.format(Locale.US, "%02d min %02d sec", minutes, seconds),
                color = Muted, fontSize = 16.sp,
            )
            HorizontalDivider(color = Night)
            detailLines.forEach { Text(it, color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun BigNumber(value: Long, unit: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), color = MoonGold, fontSize = 56.sp, fontWeight = FontWeight.Bold)
        Text(unit, color = Muted, fontSize = 14.sp)
    }
}

private val localFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.getDefault())

private fun formatLocal(instant: Instant): String =
    instant.atZone(ZoneId.systemDefault()).format(localFormatter)
