package edu.iu.luddy.hallrivals

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.iu.luddy.hallrivals.ui.theme.HallRivalsTheme

class ResultActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val gameId = intent.getStringExtra("game_id") ?: "sprint"
        val score = intent.getIntExtra("score", 0)
        val points = intent.getIntExtra("points_earned", 0)
        val hallId = intent.getStringExtra("hall_id").orEmpty()

        setContent {
            ResultContent(
                gameId = gameId,
                score = score,
                points = points,
                onViewStandings = {
                    startActivity(Intent(this, StandingsActivity::class.java).putExtra("hall_id", hallId))
                },
                onPlayAgain = {
                    setResult(RESULT_OK)
                    finish()
                }
            )
        }
    }
}

@Composable
private fun ResultContent(
    gameId: String,
    score: Int,
    points: Int,
    onViewStandings: () -> Unit,
    onPlayAgain: () -> Unit
) {
    val trivia = gameId == "trivia"

    HallRivalsTheme {
        val colors = MaterialTheme.colorScheme
        val narrow = LocalConfiguration.current.screenWidthDp < 360
        val shape = RoundedCornerShape(10.dp)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(top = 36.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "ROUND COMPLETE",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (trivia) "$score/10" else score.toString(),
                    color = colors.onBackground,
                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                    fontSize = if (narrow) 80.sp else 104.sp,
                    lineHeight = if (narrow) 90.sp else 116.sp,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = if (trivia) "correct answers" else if (score == 1) "hit" else "hits",
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    fontSize = 18.sp
                )
                Spacer(Modifier.height(28.dp))
                Text(
                    text = "+$points hall points",
                    color = colors.tertiary,
                    style = MaterialTheme.typography.headlineLarge,
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    textAlign = TextAlign.Center
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onViewStandings,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = shape
                ) {
                    Text("View standings", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onPlayAgain,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = shape,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Text(
                        "Play again",
                        color = colors.onBackground,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}
