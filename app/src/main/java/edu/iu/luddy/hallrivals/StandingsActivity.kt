package edu.iu.luddy.hallrivals

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.google.firebase.firestore.FirebaseFirestore
import java.text.DecimalFormat
import edu.iu.luddy.hallrivals.ui.theme.Gold
import edu.iu.luddy.hallrivals.ui.theme.HallRivalsTheme

class StandingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val preferences = getSharedPreferences("hall_rivals", MODE_PRIVATE)
        val homeHall = intent.getStringExtra("hall_id") ?: preferences.getString("hall_id", "").orEmpty()
        var halls by mutableStateOf(emptyList<Pair<String, Double>>())
        var message by mutableStateOf("Loading standings…")

        setContent {
            StandingsContent(halls, homeHall, message, onGames = {
                val games = Intent(this, GamesHubActivity::class.java)
                games.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                startActivity(games)
            }) {
                val schedule = Intent(this, ScheduleChallengeActivity::class.java)
                schedule.putExtra("hall_id", homeHall)
                schedule.putExtra("display_name", preferences.getString("display_name", ""))
                schedule.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                startActivity(schedule)
            }
        }

        val db = FirebaseFirestore.getInstance()
        db.collection("rounds").get()
            .addOnSuccessListener { result ->
                val totals = mutableMapOf<String, Long>()
                val players = mutableMapOf<String, MutableSet<String>>()

                for (round in result) {
                    val hall = round.getString("hall_id") ?: continue
                    val player = round.getString("player_id") ?: continue
                    val points = round.getLong("points_earned") ?: continue

                    totals[hall] = (totals[hall] ?: 0L) + points
                    players.getOrPut(hall) { mutableSetOf() }.add(player)
                }

                halls = residenceHallNames.map { hall ->
                    val playerCount = players[hall]?.size ?: 0
                    val average = if (playerCount == 0) 0.0
                    else (totals[hall] ?: 0L).toDouble() / playerCount
                    hall to average
                }.sortedByDescending { it.second }

                message = if (result.metadata.isFromCache) {
                    "Points per active player · cached standings"
                } else {
                    "Points per active player"
                }
            }
            .addOnFailureListener {
                message = "Couldn’t load standings. Go back and open Standings to try again."
            }
    }
}

@Composable
private fun StandingsContent(
    halls: List<Pair<String, Double>>,
    homeHall: String,
    message: String,
    onGames: () -> Unit,
    onSchedule: () -> Unit
) {
    HallRivalsTheme {
        val colors = MaterialTheme.colorScheme
        Scaffold(
            containerColor = colors.background,
            bottomBar = {
                HubNavigationBar(
                    rival = false,
                    standingsSelected = true,
                    onGames = onGames,
                    onStandings = {},
                    onSchedule = onSchedule
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(colors.background)
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Hall standings",
                    color = colors.onBackground,
                    style = MaterialTheme.typography.headlineLarge
                )
                Text(
                    message,
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(halls, key = { it.first }) { (hall, points) ->
                        val rank = halls.indexOfFirst { it.second == points } + 1
                        val isHomeHall = hall.equals(homeHall, ignoreCase = true)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = colors.surface)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    rank.toString(),
                                    modifier = Modifier.width(32.dp),
                                    color = if (rank == 1 && points > 0) Gold else colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(hall, color = colors.onSurface, style = MaterialTheme.typography.titleLarge)
                                    if (isHomeHall) {
                                        Text(
                                            "Your hall",
                                            color = colors.secondary,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                Text(
                                    DecimalFormat("0.##").format(points),
                                    color = colors.onSurface,
                                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
