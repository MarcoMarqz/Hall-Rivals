package edu.iu.luddy.hallrivals

import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth
import android.Manifest
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Switch
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.iu.luddy.hallrivals.ui.theme.HallRivalsTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

class GamesHubActivity : ComponentActivity() {
    private var locationReading by mutableStateOf(HallReading())
    private lateinit var hallLocation: HallLocation

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        val auth = FirebaseAuth.getInstance()
        val db = FirebaseFirestore.getInstance()
        var signedInId by mutableStateOf(auth.currentUser?.uid)
        if (signedInId == null) {
            auth.signInAnonymously()
                .addOnSuccessListener { signedInId = it.user?.uid }
                .addOnFailureListener { Log.w("GamesHubActivity", "Sign-in failed", it) }
        }

        val preferences = getSharedPreferences("hall_rivals", MODE_PRIVATE)
        val hallId = preferences.getString("hall_id", null).orEmpty()
            .ifBlank { intent.getStringExtra("hall_id").orEmpty() }
            .ifBlank { "Teter" }
        val displayName = preferences.getString("display_name", null).orEmpty()
            .ifBlank { intent.getStringExtra("display_name").orEmpty() }
        val isDebug = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        hallLocation = HallLocation(this) { locationReading = it }

        setContent {
            var selectedGame by rememberSaveable { mutableStateOf("sprint") }
            var mode by rememberSaveable { mutableStateOf("ranked") }
            var practiceLength by rememberSaveable { mutableStateOf(15) }
            var debugZone by rememberSaveable { mutableStateOf<String?>(null) }
            var lastConfirmedZone by rememberSaveable { mutableStateOf("unknown") }
            var lastConfirmedHall by rememberSaveable { mutableStateOf("") }
            var replayRequested by rememberSaveable { mutableStateOf(false) }

            val resultScreen = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                if (result.resultCode == RESULT_OK) replayRequested = true
            }
            val gameResult = rememberLauncherForActivityResult(
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                val data = result.data
                if (result.resultCode == RESULT_OK && data != null) {
                    val score = data.getIntExtra("score", 0)
                    val points = data.getIntExtra("points_earned", 0)

                    if (mode == "ranked") {
                        val playerId = auth.currentUser?.uid
                        if (playerId != null) {
                            val round = hashMapOf(
                                "player_id" to playerId,
                                "hall_id" to hallId,
                                "game_id" to selectedGame,
                                "score" to score,
                                "points_earned" to points
                            )
                            Log.d("GamesHubActivity", "Saving ranked round: $selectedGame, $points points")
                            db.collection("rounds").add(round)
                                .addOnSuccessListener { document ->
                                    Log.d("GamesHubActivity", "Saved round: ${document.id}")
                                }
                                .addOnFailureListener { error ->
                                    Log.w("GamesHubActivity", "Could not save the round.", error)
                                }
                        } else {
                            Log.w("GamesHubActivity", "Round saved locally only. Player is signed out.")
                        }

                        val pointsKey = "local_points_$hallId"
                        val bestKey = "personal_best_$selectedGame"
                        preferences.edit()
                            .putInt(pointsKey, preferences.getInt(pointsKey, 0) + points)
                            .putInt(bestKey, maxOf(preferences.getInt(bestKey, 0), score))
                            .apply()
                    }
                    resultScreen.launch(
                        Intent(this, ResultActivity::class.java)
                            .putExtra("game_id", selectedGame)
                            .putExtra("score", score)
                            .putExtra("points_earned", points)
                            .putExtra("hall_id", hallId)
                    )
                }
            }

            val detectedZone = locationReading.zoneFor(hallId)
            val detectedHall = locationReading.hallName.orEmpty()
            LaunchedEffect(detectedZone, detectedHall) {
                if (detectedZone != "unknown") {
                    lastConfirmedZone = detectedZone
                    lastConfirmedHall = detectedHall
                }
            }

            val showingLastConfirmed = debugZone == null &&
                    detectedZone == "unknown" && lastConfirmedZone != "unknown"
            val zone = debugZone ?: if (showingLastConfirmed) lastConfirmedZone else detectedZone
            val rivalHall = when {
                debugZone != null -> if (hallId == "McNutt") "Teter" else "McNutt"
                showingLastConfirmed -> lastConfirmedHall
                else -> detectedHall
            }
            val state = GamesHubState(selectedGame, mode, practiceLength, zone)
            LaunchedEffect(replayRequested, detectedZone) {
                if (replayRequested) {
                    val locationAllowed = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
                            PackageManager.PERMISSION_GRANTED
                    if (detectedZone == "unknown" && locationAllowed) {
                        // A new GPS reading restarts this effect and can start the round sooner.
                        delay(6_000L)
                    }
                    replayRequested = false
                    gameResult.launch(createGameIntent(state, hallId))
                }
            }
            val cycleZone: (() -> Unit)? = if (isDebug) {
                { debugZone = if (debugZone == "off_campus") null else state.nextZone() }
            } else {
                null
            }
            val locationMessage = when {
                debugZone != null -> "Debug preview · long-press to cycle back to GPS."
                detectedZone == "unknown" -> locationReading.message
                else -> null
            }

            if (replayRequested) {
                HallRivalsTheme {
                    val colors = MaterialTheme.colorScheme
                    Box(
                        modifier = Modifier.fillMaxSize().background(colors.background),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Checking your location…", color = colors.onBackground)
                    }
                }
            } else {
                GamesHubScreen(
                    state = state,
                    hallId = hallId,
                    rivalHall = rivalHall,
                    onGameSelected = { selectedGame = it },
                    onModeSelected = { mode = it },
                    onPracticeLengthChanged = { practiceLength = it },
                    onCycleZone = cycleZone,
                    playerId = signedInId,
                    displayName = displayName,
                    onPlay = { gameResult.launch(createGameIntent(state, hallId)) },
                    onStandings = {
                        startActivity(Intent(this, StandingsActivity::class.java).putExtra("hall_id", hallId))
                    },
                    onSchedule = {
                        startActivity(
                            Intent(this, ScheduleChallengeActivity::class.java)
                                .putExtra("hall_id", hallId)
                                .putExtra("display_name", displayName)
                        )
                    },
                    locationMessage = locationMessage,
                    showingLastConfirmed = showingLastConfirmed,
                    onUseLocation = if (detectedZone == "unknown" && debugZone == null) {
                        hallLocation::useLocation
                    } else {
                        null
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hallLocation.resume()
    }

    override fun onPause() {
        hallLocation.pause()
        locationReading = HallReading(message = "Checking your location…")
        super.onPause()
    }

    private fun createGameIntent(state: GamesHubState, hallId: String): Intent {
        val detectedZone = locationReading.zoneFor(hallId)
        val pointMultiplier = if (state.mode == "ranked" && detectedZone == "rival") 2 else 1
        val gameActivity = if (state.selectedGame == "trivia") {
            TriviaActivity::class.java
        } else {
            SampleGatesSprintActivity::class.java
        }
        return Intent(this, gameActivity)
            .putExtra("game_id", state.selectedGame)
            .putExtra("mode", state.mode)
            .putExtra("practice_length", state.roundLengthSeconds())
            .putExtra("hall_id", hallId)
            .putExtra("point_multiplier", pointMultiplier)
            .putExtra("enemy_territory", detectedZone == "rival")
    }

}

@Composable
fun GamesHubScreen(
    state: GamesHubState,
    hallId: String,
    rivalHall: String,
    onGameSelected: (String) -> Unit,
    onModeSelected: (String) -> Unit,
    onPracticeLengthChanged: (Int) -> Unit,
    onPlay: () -> Unit,
    onStandings: () -> Unit,
    onSchedule: () -> Unit,
    onCycleZone: (() -> Unit)? = null,
    locationMessage: String? = null,
    showingLastConfirmed: Boolean = false,
    playerId: String? = null,
    displayName: String = "",
    onUseLocation: (() -> Unit)? = null
) {
    val rival = state.zone == "rival"

    HallRivalsTheme(enemyTerritory = rival) {
        val colors = MaterialTheme.colorScheme
        Scaffold(
            containerColor = colors.background,
            contentColor = colors.onBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = { HubNavigationBar(rival, onStandings, onSchedule) }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                HubLogo(rival)
                Column {
                    ZoneCard(state.zone, hallId, rivalHall, onCycleZone, showingLastConfirmed)
                    if (locationMessage != null) {
                        Spacer(Modifier.height(8.dp))
                        HubText(
                            locationMessage, rival,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    if (onUseLocation != null) {
                        TextButton(onClick = onUseLocation) {
                            HubText("Use my location", rival, color = colors.secondary)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HubGameCard(
                        game = "sprint",
                        selected = state.selectedGame == "sprint",
                        rival = rival,
                        onClick = { onGameSelected("sprint") },
                        modifier = Modifier.weight(1f)
                    )
                    HubGameCard(
                        game = "trivia",
                        selected = state.selectedGame == "trivia",
                        rival = rival,
                        onClick = { onGameSelected("trivia") },
                        modifier = Modifier.weight(1f)
                    )
                }

                SelectedGamePreview(state.selectedGame, rival)
                ModePicker(state.mode, rival, onModeSelected)

                if (state.mode == "practice" && state.selectedGame == "sprint") {
                    PracticeLengthPicker(state.practiceLength, rival, onPracticeLengthChanged)
                }

                Button(
                    onClick = onPlay,
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                    shape = MaterialTheme.shapes.medium,
                    elevation = null
                ) {
                    HubText(
                        "Play round",
                        rival,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp)
                    )
                }

                if (playerId != null) {
                    MatchSwitch(playerId, displayName, hallId, rival)
                }
            }
        }
    }
}

@Composable
private fun MatchSwitch(playerId: String, name: String, hall: String, rival: Boolean) {
    val player = FirebaseFirestore.getInstance().collection("players").document(playerId)
    var available by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }

    // A player appears in the dropdown only while their document exists.
    LaunchedEffect(playerId) {
        player.get()
            .addOnSuccessListener {
                available = it.exists()
                busy = false
            }
            .addOnFailureListener {
                error = "Couldn’t load availability."
                busy = false
            }
    }

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            HubText("Open to match", rival)
            Switch(
                checked = available,
                enabled = !busy,
                onCheckedChange = { checked ->
                    busy = true
                    error = ""
                    val change = if (checked) {
                        player.set(hashMapOf("display_name" to name, "hall_id" to hall))
                    } else {
                        player.delete()
                    }
                    change.addOnSuccessListener {
                        available = checked
                        busy = false
                    }.addOnFailureListener {
                        error = "Couldn’t change availability. Try again."
                        busy = false
                    }
                }
            )
        }
        if (error.isNotEmpty()) {
            Text(error, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun HubLogo(rival: Boolean) {
    val wordmark = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.hall_rivals_logo),
            contentDescription = null,
            modifier = Modifier.size(36.dp)
        )
        Spacer(Modifier.width(10.dp))
        HubText("Hall", rival, style = wordmark)
        Spacer(Modifier.width(5.dp))
        HubText("Rivals", rival, style = wordmark, color = MaterialTheme.colorScheme.secondary)
    }
}

@Composable
private fun ZoneCard(
    zone: String,
    hallId: String,
    rivalHall: String,
    onCycleZone: (() -> Unit)?,
    showingLastConfirmed: Boolean
) {
    val rival = zone == "rival"
    val colors = MaterialTheme.colorScheme
    val cardModifier = Modifier.fillMaxWidth()
    val gestureModifier = if (onCycleZone != null) {
        cardModifier.combinedClickable(
            onClick = {},
            onLongClickLabel = "Change test zone",
            onLongClick = onCycleZone
        )
    } else {
        cardModifier
    }

    Card(
        modifier = gestureModifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (rival) colors.primary else colors.surface,
            contentColor = if (rival) colors.onPrimary else colors.onSurface
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (rival) {
                Column(modifier = Modifier.weight(1f)) {
                    HubText(
                        if (showingLastConfirmed) "Last detected territory" else "Enemy territory",
                        true,
                        style = MaterialTheme.typography.labelSmall
                    )
                    HubText(
                        rivalHall,
                        true,
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 26.sp)
                    )
                }
                HubText(
                    if (showingLastConfirmed) "1× points" else "2× points",
                    true,
                    style = MaterialTheme.typography.labelLarge
                )
            } else {
                val zoneTitle = when (zone) {
                    "home" -> if (showingLastConfirmed) "Last seen · $hallId" else "Home turf · $hallId"
                    "off_campus" -> if (showingLastConfirmed) "Last seen outside hall zones" else "Outside hall zones"
                    else -> "Location not checked"
                }
                Text(
                    text = zoneTitle,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                HubText(
                    "1× points",
                    false,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HubGameCard(
    game: String,
    selected: Boolean,
    rival: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val sprint = game == "sprint"
    val iconTint = if (rival) colors.primary else colors.onSurface
    val border = if (selected) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outline)

    Card(
        onClick = onClick,
        modifier = modifier.height(160.dp),
        shape = MaterialTheme.shapes.medium,
        border = border,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 0.dp,
            pressedElevation = 0.dp,
            focusedElevation = 0.dp,
            hoveredElevation = 0.dp,
            draggedElevation = 0.dp,
            disabledElevation = 0.dp
        )
    ) {
        Column(Modifier.fillMaxSize().padding(12.dp)) {
            Box(modifier = Modifier.height(34.dp), contentAlignment = Alignment.CenterStart) {
                if (sprint) {
                    Icon(
                        painter = painterResource(R.drawable.ic_gates_small),
                        contentDescription = null,
                        modifier = Modifier.size(width = 64.dp, height = 28.dp),
                        tint = iconTint
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(32.dp),
                        tint = iconTint
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            HubText(
                if (sprint) "Sample Gates Sprint" else "Hall Trivia Blitz",
                rival,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(Modifier.height(4.dp))
            HubText(
                if (sprint) "10 sec · reaction" else "30 sec · quiz",
                rival,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            HubText(
                if (selected) "SELECTED" else "TAP TO SELECT",
                rival,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (selected) colors.secondary else colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SelectedGamePreview(game: String, rival: Boolean) {
    val colors = MaterialTheme.colorScheme
    val iconTint = if (rival) colors.primary else colors.onBackground
    val sprint = game == "sprint"

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (sprint) {
            Icon(
                painter = painterResource(R.drawable.ic_gates_large),
                contentDescription = null,
                modifier = Modifier.size(width = 300.dp, height = 116.dp),
                tint = iconTint
            )
        } else {
            Surface(
                modifier = Modifier.size(110.dp),
                shape = MaterialTheme.shapes.medium,
                color = Color.Transparent,
                border = BorderStroke(1.dp, iconTint)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.HelpOutline,
                        contentDescription = null,
                        modifier = Modifier.size(54.dp),
                        tint = iconTint
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        HubText(
            if (sprint) "Tap the gate every time it jumps."
            else "Answer as many questions as you can in 30 seconds.",
            rival,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ModePicker(mode: String, rival: Boolean, onModeSelected: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ModeOption("Ranked · for my hall", mode == "ranked", rival) {
            onModeSelected("ranked")
        }
        ModeOption("Practice", mode == "practice", rival) {
            onModeSelected("practice")
        }
    }
}

@Composable
private fun ModeOption(label: String, selected: Boolean, rival: Boolean, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier.heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            colors = RadioButtonDefaults.colors(selectedColor = accent, unselectedColor = accent)
        )
        Spacer(Modifier.width(8.dp))
        HubText(label, rival, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PracticeLengthPicker(seconds: Int, rival: Boolean, onSecondsChanged: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            HubText("Practice length", rival, style = MaterialTheme.typography.bodyMedium)
            HubText("$seconds s", rival, style = MaterialTheme.typography.bodyMedium)
        }
        Slider(
            value = seconds.toFloat(),
            onValueChange = { onSecondsChanged(it.roundToInt()) },
            valueRange = 5f..30f,
            steps = 24,
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.outline,
                activeTickColor = colors.onPrimary,
                inactiveTickColor = colors.onSurfaceVariant
            )
        )
    }
}

@Composable
internal fun HubNavigationBar(
    rival: Boolean,
    onStandings: () -> Unit,
    onSchedule: () -> Unit,
    scheduleSelected: Boolean = false,
    onGames: () -> Unit = {},
    standingsSelected: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val navigatorColors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent)
    Surface(color = colors.surface, tonalElevation = 0.dp) {
        Box(
            modifier = Modifier.windowInsetsPadding(
                WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            )
        ) {
            NavigationBar(
                modifier = Modifier.height(64.dp),
                containerColor = colors.surface,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0)
            ) {
                val activeTab = when {
                    standingsSelected -> "Standings"
                    scheduleSelected -> "Schedule"
                    else -> "Games"
                }
                for (tab in listOf("Games", "Standings", "Schedule")) {
                    val selected = tab == activeTab
                    NavigationBarItem(
                        selected = selected,
                        onClick = when (tab) {
                            "Games" -> onGames
                            "Standings" -> onStandings
                            else -> onSchedule
                        },
                        icon = {
                            val style = MaterialTheme.typography.bodySmall
                            HubText(
                                tab, rival,
                                style = if (selected) style.copy(fontWeight = FontWeight.Bold) else style,
                                color = if (selected) colors.onSurface else colors.onSurfaceVariant
                            )
                        },
                        colors = navigatorColors
                    )
                }
            }
            HorizontalDivider(
                modifier = Modifier.align(when {
                    standingsSelected -> Alignment.TopCenter
                    scheduleSelected -> Alignment.TopEnd
                    else -> Alignment.TopStart
                }).fillMaxWidth(1f / 3f),
                thickness = 3.dp,
                color = colors.primary
            )
        }
    }
}

@Composable
private fun HubText(
    text: String,
    rival: Boolean,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null
) {
    Text(
        text = if (rival) text.uppercase(Locale.ROOT) else text,
        style = if (rival) style.copy(fontWeight = FontWeight.Bold) else style,
        color = color,
        textAlign = textAlign
    )
}

@Preview(name = "Home · Sprint · Ranked", widthDp = 393, heightDp = 852)
@Composable
private fun HomeSprintRankedPreview() {
    PreviewHub(GamesHubState())
}

@Preview(name = "Rival · Sprint · Ranked", widthDp = 393, heightDp = 852)
@Composable
private fun RivalSprintRankedPreview() {
    PreviewHub(GamesHubState(zone = "rival"))
}

@Preview(name = "Home · Trivia · Ranked", widthDp = 393, heightDp = 852)
@Composable
private fun HomeTriviaPreview() {
    PreviewHub(GamesHubState(selectedGame = "trivia"))
}

@Preview(name = "Home · Sprint · Practice", widthDp = 393, heightDp = 852)
@Composable
private fun HomeSprintPracticePreview() {
    PreviewHub(GamesHubState(mode = "practice"))
}

@Composable
private fun PreviewHub(state: GamesHubState) {
    GamesHubScreen(
        state = state,
        hallId = "Teter",
        rivalHall = "McNutt",
        onGameSelected = {},
        onModeSelected = {},
        onPracticeLengthChanged = {},
        onPlay = {},
        onStandings = {},
        onSchedule = {}
    )
}
