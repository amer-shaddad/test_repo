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
    var editing by remember { mutableStateOf(false) }

    val current = birth
    if (editing) {
        SetupScreen(
            initial = current,
            canCancel = true,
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
    var countUpDate by remember { mutableStateOf(initial?.countUpFrom?.toLocalDate()) }
    var countUpTime by remember { mutableStateOf(initial?.countUpFrom?.toLocalTime() ?: LocalTime.MIDNIGHT) }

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

        HorizontalDivider(color = NightCard)
        SectionLabel("Count up from (optional)")
        Text("A date of your choice. The app counts the days and hours since then.", color = Muted, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val d = countUpDate ?: LocalDate.now().withDayOfYear(1)
                    DatePickerDialog(context, { _, y, m, day ->
                        countUpDate = LocalDate.of(y, m + 1, day)
                    }, d.year, d.monthValue - 1, d.dayOfMonth).show()
                },
                modifier = Modifier.weight(1.4f),
            ) {
                Text(countUpDate?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) ?: "Choose start date")
            }
            OutlinedButton(
                onClick = {
                    TimePickerDialog(context, { _, h, min ->
                        countUpTime = LocalTime.of(h, min)
                    }, countUpTime.hour, countUpTime.minute, DateFormat.is24HourFormat(context)).show()
                },
                enabled = countUpDate != null,
                modifier = Modifier.weight(1f),
            ) {
                Text(countUpTime.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)))
            }
        }
        if (countUpDate != null) {
            TextButton(onClick = { countUpDate = null }) { Text("Remove count-up") }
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
                        countUpFrom = countUpDate?.atTime(countUpTime),
                    )
                )
            },
            enabled = ready,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        ) {
            Text("Save", fontSize = 17.sp)
        }
        if (!ready) {
            Text("Choose a date, a time and a place to continue.", color = Muted, fontSize = 13.sp)
        }
        if (canCancel) {
            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        }

        HorizontalDivider(color = NightCard)
        SectionLabel("Wallpaper & screen saver")
        Text(
            "Show the counters on your home screen as a live wallpaper, as a screen saver " +
                "while charging, or both. They update by themselves. Save your details first.",
            color = Muted, fontSize = 13.sp,
        )
        OutlinedButton(onClick = { openLiveWallpaperPicker(context) }, modifier = Modifier.fillMaxWidth()) {
            Text("Set as live wallpaper")
        }
        OutlinedButton(onClick = { openScreenSaverSettings(context) }, modifier = Modifier.fillMaxWidth()) {
            Text("Set as screen saver")
        }
        Text(
            "For screen saver: choose \"Moon Countdown\" in the list that opens. Some phones hide this setting.",
            color = Muted, fontSize = 12.sp,
        )
        Spacer(Modifier.height(24.dp))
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

private fun openLiveWallpaperPicker(context: android.content.Context) {
    val direct = android.content.Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)
        .putExtra(
            android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
            android.content.ComponentName(context, CounterWallpaperService::class.java),
        )
    val chooser = android.content.Intent(android.app.WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)
    for (intent in listOf(direct, chooser)) {
        try {
            context.startActivity(intent)
            return
        } catch (_: Exception) {
        }
    }
    android.widget.Toast.makeText(context, "This phone has no live wallpaper picker", android.widget.Toast.LENGTH_LONG).show()
}

private fun openScreenSaverSettings(context: android.content.Context) {
    try {
        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_DREAM_SETTINGS))
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "This phone doesn't offer screen savers", android.widget.Toast.LENGTH_LONG).show()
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

// ------------------------------------------------------------- Counter screen
//
// Deliberately bare: only numbers for days and hours, no sign names or
// explanations. Only the owner knows what the counters mean.

@Composable
private fun CountdownScreen(birth: BirthData, onEdit: () -> Unit) {
    val sign = remember(birth) {
        MoonCalc.sunSignAtBirth(LocalDateTime.of(birth.date, birth.time), birth.zone).sign
    }
    var now by remember { mutableStateOf(Instant.now()) }
    var status by remember { mutableStateOf<MoonCalc.Status?>(null) }

    // Tick every second so the hours roll over on time.
    LaunchedEffect(Unit) {
        while (true) {
            now = Instant.now()
            delay(1000L - (System.currentTimeMillis() % 1000L))
        }
    }
    // Recalculate the Moon timing when we start and whenever a countdown hits zero.
    val target = status?.countdownTo
    val needsRefresh = target == null || status?.target != sign || !now.isBefore(target)
    LaunchedEffect(needsRefresh) {
        if (needsRefresh) {
            status = withContext(Dispatchers.Default) { MoonCalc.status(sign, Instant.now()) }
        }
    }
    // Completed cycles since the count-up date; recounted whenever the countdown switches.
    val countUpStart = birth.countUpFrom?.atZone(ZoneId.systemDefault())?.toInstant()
    var cycles by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(status, countUpStart) {
        cycles = if (status == null || countUpStart == null) null else withContext(Dispatchers.Default) {
            MoonCalc.countExits(sign, countUpStart, Instant.now())
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        if (target == null) {
            CircularProgressIndicator()
        } else {
            // A filled dot when the countdown runs to an exit, a ring when it runs to an entry.
            val marker = if (status is MoonCalc.Status.InSign) "●" else "○"
            Counter(marker = marker, seconds = Duration.between(now, target).seconds)
        }
        birth.countUpFrom?.let { from ->
            Spacer(Modifier.height(56.dp))
            val start = from.atZone(ZoneId.systemDefault()).toInstant()
            Counter(marker = "↑", seconds = Duration.between(start, now).seconds)
        }
        cycles?.let { n ->
            Spacer(Modifier.height(56.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("↻", color = Muted, fontSize = 16.sp)
                Text(n.toString(), color = MoonGold, fontSize = 72.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = onEdit) { Text("Settings", color = Muted.copy(alpha = 0.6f), fontSize = 13.sp) }
    }
}

@Composable
private fun Counter(marker: String, seconds: Long) {
    val total = seconds.coerceAtLeast(0)
    val days = total / 86400
    val hours = (total % 86400) / 3600
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(marker, color = Muted, fontSize = 16.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            BigNumber(days, "d")
            BigNumber(hours, "h")
        }
    }
}

@Composable
private fun BigNumber(value: Long, unit: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value.toString(), color = MoonGold, fontSize = 72.sp, fontWeight = FontWeight.Bold)
        Text(unit, color = Muted, fontSize = 22.sp, modifier = Modifier.padding(start = 4.dp, bottom = 14.dp))
    }
}
