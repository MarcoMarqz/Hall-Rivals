package edu.iu.luddy.hallrivals

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.iu.luddy.hallrivals.ui.theme.HallRivalsTheme
import kotlinx.coroutines.delay
import kotlin.random.Random
import kotlin.time.TimeSource

class SampleGatesSprintActivity : ComponentActivity() {
    private var roundIsActive by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val mode = intent.getStringExtra("mode") ?: "ranked"
        val seconds = if (mode == "practice") {
            intent.getIntExtra("practice_length", 15).coerceIn(5, 30)
        } else {
            10
        }
        val multiplier = intent.getIntExtra("point_multiplier", 1)
        val enemyTerritory = intent.getBooleanExtra("enemy_territory", multiplier == 2)

        setContent {
            HallRivalsTheme(enemyTerritory = enemyTerritory) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .safeDrawingPadding()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SprintRound(
                        durationMillis = seconds * 1_000L,
                        isActive = roundIsActive,
                        onDone = { hits ->
                            val result = Intent()
                                .putExtra("score", hits)
                                .putExtra("points_earned", roundPoints(hits, mode, multiplier))
                            setResult(RESULT_OK, result)
                            finish()
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        roundIsActive = true
    }

    override fun onPause() {
        roundIsActive = false
        super.onPause()
    }
}

@Composable
private fun SprintRound(
    durationMillis: Long,
    isActive: Boolean,
    onDone: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var remainingMillis by rememberSaveable { mutableStateOf(durationMillis) }
    var hits by rememberSaveable { mutableStateOf(0) }
    var targetCell by rememberSaveable { mutableStateOf(3) }
    var previousCell by rememberSaveable { mutableStateOf(-1) }

    LaunchedEffect(isActive) {
        if (isActive && remainingMillis > 0L) {
            val remainingAtResume = remainingMillis
            val resumedAt = TimeSource.Monotonic.markNow()
            while (remainingMillis > 0L) {
                delay(20L)
                val elapsed = resumedAt.elapsedNow().inWholeMilliseconds
                remainingMillis = (remainingAtResume - elapsed).coerceAtLeast(0L)
            }
        }
    }

    val secondsLeft = (remainingMillis + 999L) / 1_000L
    val finished = remainingMillis == 0L
    LaunchedEffect(finished) {
        if (finished) onDone(hits)
    }
    val colors = MaterialTheme.colorScheme
    val compact = LocalConfiguration.current.screenHeightDp < 500
    val numberStyle = MaterialTheme.typography.headlineLarge.copy(
        fontFeatureSettings = "tnum",
        letterSpacing = 0.sp
    )
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 12.dp)
    ) {
        Text(
            text = "00:${secondsLeft.toString().padStart(2, '0')}",
            color = colors.onBackground,
            style = numberStyle,
            fontSize = if (compact) 36.sp else 56.sp,
            lineHeight = if (compact) 42.sp else 64.sp
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 6.dp)
        ) {
            Text(
                text = hits.toString().padStart(2, '0'),
                color = colors.onBackground,
                style = numberStyle,
                fontSize = if (compact) 58.sp else 116.sp,
                lineHeight = if (compact) 64.sp else 132.sp
            )
            Text(
                text = "HITS",
                color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.5.sp)
            )
        }
        if (!finished) {
            SprintPlayArea(
                targetCell = targetCell,
                previousCell = previousCell,
                compact = compact,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 20.dp, bottom = 12.dp),
                onHit = {
                    if (isActive && remainingMillis > 0L) {
                        hits += 1
                        previousCell = targetCell
                        targetCell = (targetCell + Random.nextInt(1, 6)) % 6
                    }
                }
            )
        }
    }
}

@Composable
private fun SprintPlayArea(
    targetCell: Int,
    previousCell: Int,
    compact: Boolean,
    modifier: Modifier = Modifier,
    onHit: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val gateSize = Modifier
        .widthIn(max = 112.dp)
        .heightIn(max = 140.dp)
        .aspectRatio(0.8f, matchHeightConstraintsFirst = true)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) { row ->
            Row(Modifier.fillMaxWidth().weight(if (row == 0) 1.3f else 1f)) {
                repeat(2) { column ->
                    if (column == 1) {
                        Box(Modifier.width(52.dp).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
                            if (row == 2) {
                                Text(
                                    text = "JUMPS",
                                    color = colors.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                    val cell = row * 2 + column
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = if (column == 0) Alignment.BottomStart else Alignment.BottomEnd
                    ) {
                        if (cell == targetCell) {
                            Button(
                                onClick = onHit,
                                modifier = gateSize,
                                shape = RoundedCornerShape(50, 50, 6, 6),
                                contentPadding = PaddingValues(0.dp),
                                elevation = null
                            ) {
                                Text(
                                    text = "TAP",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontSize = if (compact) 12.sp else 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    maxLines = 1
                                )
                            }
                        } else if (cell == previousCell) {
                            Image(
                                painter = painterResource(R.drawable.sprint_gate_outline),
                                contentDescription = null,
                                modifier = gateSize,
                                colorFilter = ColorFilter.tint(colors.primary)
                            )
                        }
                    }
                }
            }
        }
    }
}
