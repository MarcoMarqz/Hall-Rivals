package edu.iu.luddy.hallrivals

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import edu.iu.luddy.hallrivals.ui.theme.HallRivalsTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class ScheduleChallengeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val hall = intent.getStringExtra("hall_id").orEmpty()
        val name = intent.getStringExtra("display_name").orEmpty()

        setContent {
            HallRivalsTheme {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        HubNavigationBar(
                            rival = false,
                            scheduleSelected = true,
                            onGames = {
                                val games = Intent(this, GamesHubActivity::class.java)
                                games.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                startActivity(games)
                            },
                            onStandings = {
                                val standings = Intent(this, StandingsActivity::class.java)
                                standings.putExtra("hall_id", hall)
                                startActivity(standings)
                            },
                            onSchedule = {}
                        )
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier.fillMaxSize()
                            .padding(padding)
                            .consumeWindowInsets(padding)
                            .imePadding()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ScheduleLabel("SCHEDULE")
                        Text(
                            "Schedule a challenge",
                            style = MaterialTheme.typography.headlineLarge,
                            fontSize = 30.sp,
                            lineHeight = 36.sp
                        )
                        val playerId = FirebaseAuth.getInstance().currentUser?.uid
                        if (playerId == null) {
                            Text("Return to Games and reopen Schedule after signing in.")
                        } else {
                            ChallengeForm(playerId, name, hall)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChallengeForm(playerId: String, name: String, hall: String) {
    val db = FirebaseFirestore.getInstance()
    val colors = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.medium

    var opponents by remember { mutableStateOf(emptyMap<String, String>()) }
    var opponentId by rememberSaveable { mutableStateOf("") }
    var opponentStatus by remember { mutableStateOf("Loading opponents…") }
    var loadingMatches by remember { mutableStateOf(true) }
    var expanded by remember { mutableStateOf(false) }
    var sprint by rememberSaveable { mutableStateOf(true) }
    var trivia by rememberSaveable { mutableStateOf(true) }
    var date by rememberSaveable { mutableStateOf<Long?>(null) }
    var hour by rememberSaveable { mutableStateOf(-1) }
    var minute by rememberSaveable { mutableStateOf(0) }
    var showDate by rememberSaveable { mutableStateOf(false) }
    var showTime by rememberSaveable { mutableStateOf(false) }
    var note by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(emptyList<String>()) }
    var loadError by remember { mutableStateOf("") }

    fun loadChallenges() {
        db.collection("challenges").whereArrayContains("player_ids", playerId).get()
            .addOnSuccessListener { result ->
                val upcoming = mutableListOf<Pair<Long, String>>()
                for (challenge in result) {
                    val time = challenge.getDate("scheduled_at") ?: continue
                    if (time.time <= System.currentTimeMillis()) continue
                    val sent = challenge.getString("player_id") == playerId
                    val who = if (sent) challenge.getString("opponent") else challenge.getString("display_name")
                    val games = challenge.getString("games") ?: continue
                    val whenText = SimpleDateFormat("EEE, MMM d, h:mm a", Locale.US).format(time)
                    val label = if (sent) "Saved" else "From"
                    val message = challenge.getString("note").orEmpty()
                    var details = "$label: $who · $games · $whenText"
                    if (!sent && message.isNotBlank()) details += "\n$message"
                    upcoming.add(time.time to details)
                }
                saved = upcoming.sortedBy { it.first }.map { it.second }
                loadError = ""
                loadingMatches = false
            }
            .addOnFailureListener {
                loadError = "Couldn’t load your upcoming challenges."
                loadingMatches = false
            }
    }

    LaunchedEffect(playerId) {
        db.collection("players").get()
            .addOnSuccessListener { result ->
                val choices = mutableMapOf<String, String>()
                for (player in result) {
                    val otherHall = player.getString("hall_id") ?: continue
                    val otherName = player.getString("display_name") ?: continue
                    if (player.id != playerId && otherHall != hall && otherName.isNotBlank()) {
                        choices[player.id] = "$otherName · $otherHall"
                    }
                }
                opponents = choices
                opponentStatus = if (choices.isEmpty()) "No other halls available" else "Choose an opponent"
            }
            .addOnFailureListener { opponentStatus = "Couldn’t load opponents" }
        loadChallenges()
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ScheduleLabel("OPPONENT")
        Box {
            val label = opponents[opponentId] ?: opponentStatus
            ScheduleField("$label  ▾", enabled = opponents.isNotEmpty() && !saving) { expanded = true }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                for ((id, opponent) in opponents) {
                    DropdownMenuItem(
                        text = { Text(opponent) },
                        onClick = {
                            opponentId = id
                            expanded = false
                            error = ""
                        }
                    )
                }
            }
        }
        if (opponentStatus == "No other halls available") {
            Text("A player from another hall can turn on Open to match in Games.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }

    Column {
        ScheduleLabel("GAMES IN THIS CHALLENGE")
        GameChoice("Sample Gates Sprint", sprint, !saving) { sprint = it }
        GameChoice("Hall Trivia Blitz", trivia, !saving) { trivia = it }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ScheduleLabel("DATE")
            val dateFormat = SimpleDateFormat("EEE, MMM d", Locale.US)
            dateFormat.timeZone = TimeZone.getTimeZone("UTC")
            ScheduleField(date?.let { dateFormat.format(Date(it)) } ?: "Choose date", !saving) {
                showDate = true
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ScheduleLabel("TIME")
            val time = if (hour < 0) "Choose time" else {
                val displayHour = if (hour % 12 == 0) 12 else hour % 12
                val period = if (hour < 12) "AM" else "PM"
                String.format(Locale.US, "%d:%02d %s", displayHour, minute, period)
            }
            ScheduleField(time, !saving) { showTime = true }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ScheduleLabel("NOTE (OPTIONAL)")
        OutlinedTextField(
            value = note, onValueChange = { note = it }, enabled = !saving,
            modifier = Modifier.fillMaxWidth(), shape = shape, maxLines = 3,
            textStyle = MaterialTheme.typography.bodyLarge,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surface,
                unfocusedContainerColor = colors.surface,
                unfocusedBorderColor = colors.outline,
                focusedBorderColor = colors.primary,
                cursorColor = colors.onSurface
            )
        )
    }

    if (error.isNotEmpty()) Text(error, color = colors.error)
    Button(
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = shape,
        enabled = !saving && !loadingMatches,
        elevation = null,
        onClick = {
            val opponent = opponents[opponentId]
            val start = localTime(date, hour, minute)
            error = when {
                !sprint && !trivia -> "Select at least one game."
                opponent == null -> "Choose an opponent from another hall."
                date == null || hour < 0 -> "Choose a date and time."
                start == null || start.time <= System.currentTimeMillis() -> "Choose a valid future time."
                else -> ""
            }
            if (error.isEmpty() && opponent != null && start != null) {
                val games = when {
                    sprint && trivia -> "Sprint + Trivia"
                    sprint -> "Sprint"
                    else -> "Trivia"
                }
                val challenge = hashMapOf(
                    "player_id" to playerId,
                    "display_name" to name,
                    "hall_id" to hall,
                    "opponent_id" to opponentId,
                    "opponent" to opponent,
                    "player_ids" to listOf(playerId, opponentId),
                    "games" to games,
                    "scheduled_at" to start,
                    "note" to note.trim()
                )
                saving = true
                // Both players and the start time identify this match, even after a retry.
                val matchId = "${playerId}_${opponentId}_${start.time}"
                // The opponent may have switched off availability while the form was open.
                db.collection("players").document(opponentId).get()
                    .addOnSuccessListener { player ->
                        if (!player.exists()) {
                            saving = false
                            opponents = opponents - opponentId
                            opponentId = ""
                            if (opponents.isEmpty()) opponentStatus = "No other halls available"
                            error = "That player is no longer available."
                        } else if (start.time <= System.currentTimeMillis()) {
                            saving = false
                            error = "Choose a future time."
                        } else {
                            db.collection("challenges").document(matchId).set(challenge)
                                .addOnSuccessListener {
                                    saving = false
                                    note = ""
                                    date = null
                                    hour = -1
                                    loadingMatches = true
                                    loadChallenges()
                                }
                                .addOnFailureListener {
                                    saving = false
                                    error = "Couldn’t save your challenge. Please try again."
                                }
                        }
                    }
                    .addOnFailureListener {
                        saving = false
                        error = "Couldn’t check availability. Please try again."
                    }
            }
        }
    ) {
        Text(if (saving) "Saving…" else "Save challenge")
    }

    if (loadError.isNotEmpty()) Text(loadError, color = colors.error)
    for (details in saved) {
        Surface(
            shape = shape, color = colors.background,
            border = BorderStroke(1.dp, colors.primary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(details, modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
    }

    if (showDate) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = date)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    date = picker.selectedDateMillis
                    showDate = false
                }) { Text("OK", color = colors.onSurface) }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text("Cancel", color = colors.onSurface) }
            }
        ) { DatePicker(state = picker) }
    }
    if (showTime) {
        val picker = rememberTimePickerState(
            initialHour = if (hour < 0) 19 else hour,
            initialMinute = if (hour < 0) 30 else minute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTime = false },
            text = {
                if (LocalConfiguration.current.screenHeightDp < 580) {
                    TimeInput(state = picker)
                } else {
                    TimePicker(state = picker)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    hour = picker.hour
                    minute = picker.minute
                    showTime = false
                }) { Text("OK", color = colors.onSurface) }
            },
            dismissButton = {
                TextButton(onClick = { showTime = false }) { Text("Cancel", color = colors.onSurface) }
            }
        )
    }
}

// Material's date picker returns midnight UTC. Use that calendar day in the phone's time zone.
private fun localTime(date: Long?, hour: Int, minute: Int): Date? {
    if (date == null || hour < 0) return null
    val day = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    day.timeInMillis = date
    val local = Calendar.getInstance()
    local.clear()
    local.set(day.get(Calendar.YEAR), day.get(Calendar.MONTH), day.get(Calendar.DAY_OF_MONTH), hour, minute)
    if (local.get(Calendar.HOUR_OF_DAY) != hour) return null
    return local.time
}

@Composable
private fun ScheduleLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ScheduleField(text: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        shape = MaterialTheme.shapes.medium,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Box(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
            Text(text, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun GameChoice(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp)
            .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Checkbox(checked, onCheckedChange = null, enabled = enabled)
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}
