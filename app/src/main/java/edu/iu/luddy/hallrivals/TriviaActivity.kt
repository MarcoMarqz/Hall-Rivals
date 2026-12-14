package edu.iu.luddy.hallrivals

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import edu.iu.luddy.hallrivals.ui.theme.HallRivalsTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URL
import java.net.URLDecoder
import java.util.Locale
import kotlin.time.TimeSource

class TriviaActivity : ComponentActivity() {
    private var roundIsActive by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        val mode = intent.getStringExtra("mode") ?: "ranked"
        val multiplier = intent.getIntExtra("point_multiplier", 1)
        setContent {
            HallRivalsTheme(enemyTerritory = intent.getBooleanExtra("enemy_territory", multiplier == 2)) {
                TriviaRound(roundIsActive) { score ->
                    val result = Intent()
                        .putExtra("score", score)
                        .putExtra("points_earned", roundPoints(score, mode, multiplier))
                    setResult(RESULT_OK, result)
                    finish()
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

@Serializable
private data class TriviaQuestion(
    val category: String,
    val prompt: String,
    val answers: List<String>,
    val correctIndex: Int
)

@Serializable
private data class TriviaResponse(
    val response_code: Int,
    val results: List<ApiQuestion>
)

@Serializable
private data class ApiQuestion(
    val category: String,
    val question: String,
    val correct_answer: String,
    val incorrect_answers: List<String>
)

private const val TRIVIA_URL = "https://opentdb.com/api.php?amount=10&type=multiple&encode=url3986"
private val triviaJson = Json { ignoreUnknownKeys = true }

internal fun decodeTriviaText(encoded: String): String = URLDecoder.decode(encoded, "UTF-8")

private fun triviaQuestion(
    category: String, prompt: String, correct: String, wrong: List<String>
): TriviaQuestion {
    val answers = (wrong + correct).shuffled()
    return TriviaQuestion(category, prompt, answers, answers.indexOf(correct))
}

private suspend fun loadOnlineQuestions(): List<TriviaQuestion> {
    return try {
        val rawJson = withContext(Dispatchers.IO) {
            val connection = URL(TRIVIA_URL).openConnection()
            connection.connectTimeout = 5_000
            connection.readTimeout = 5_000
            connection.getInputStream().bufferedReader().use { it.readText() }
        }
        val response = triviaJson.decodeFromString<TriviaResponse>(rawJson)
        if (response.response_code != 0) return emptyList()
        response.results.map { item ->
            triviaQuestion(
                decodeTriviaText(item.category),
                decodeTriviaText(item.question),
                decodeTriviaText(item.correct_answer),
                item.incorrect_answers.map(::decodeTriviaText)
            )
        }.filter { it.answers.distinct().size == 4 }.distinctBy { it.prompt }.take(10)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        emptyList()
    }
}

private fun offlineQuestions(): List<TriviaQuestion> = listOf(
    // IU Athletics quick facts: https://iuhoosiers.com/sports/2017/9/19/general-information
    triviaQuestion("IU campus", "Which city is home to IU Bloomington?", "Bloomington",
        listOf("Indianapolis", "West Lafayette", "South Bend")),
    triviaQuestion("IU athletics", "What are IU's school colors?", "Cream and crimson",
        listOf("Gold and black", "Blue and white", "Orange and navy")),
    triviaQuestion("IU history", "In what year was Indiana University founded?", "1820",
        listOf("1776", "1865", "1910")),
    triviaQuestion("IU athletics", "What is IU's athletic nickname?", "Hoosiers",
        listOf("Boilermakers", "Wildcats", "Spartans")),
    triviaQuestion("IU campus", "Which campus landmark inspired the Hall Rivals logo?", "Sample Gates",
        listOf("The IMU bowling alley", "Memorial Stadium", "Simon Skjodt Assembly Hall")),
    triviaQuestion("IU campus", "What does IMU stand for on the Bloomington campus?", "Indiana Memorial Union",
        listOf("Indiana Museum of Usage", "International Media Unit", "Interstate Music University")),
    triviaQuestion("IU campus", "What does the I in IU stand for?", "Indiana",
        listOf("Illinois", "Iowa", "Idaho")),
    triviaQuestion("Hall Rivals", "Which of these is a Hall Rivals residence hall?", "Teter",
        listOf("Sample Gates", "The IMU", "Assembly Hall")),
    triviaQuestion("Hall Rivals", "How long is a ranked Sample Gates Sprint round?", "10 seconds",
        listOf("15 seconds", "30 seconds", "60 seconds")),
    triviaQuestion("Hall Rivals", "What is the ranked bonus in a rival hall?", "Double points",
        listOf("Triple points", "Half points", "Five extra seconds"))
).shuffled()

@Composable
private fun TriviaRound(isActive: Boolean, onDone: (Int) -> Unit) {
    // Save the loaded questions and their shuffled answer order as a string through rotation.
    var questionsJson by rememberSaveable { mutableStateOf("") }
    var offline by rememberSaveable { mutableStateOf(false) }
    var questionIndex by rememberSaveable { mutableStateOf(0) }
    var selected by rememberSaveable { mutableStateOf(-1) }
    var score by rememberSaveable { mutableStateOf(0) }
    var remainingMillis by rememberSaveable { mutableStateOf(30_000L) }
    val questions = remember(questionsJson) {
        if (questionsJson.isEmpty()) emptyList()
        else triviaJson.decodeFromString<List<TriviaQuestion>>(questionsJson)
    }

    LaunchedEffect(Unit) {
        if (questionsJson.isEmpty()) {
            val online = loadOnlineQuestions()
            offline = online.size < 10
            questionsJson = triviaJson.encodeToString(if (offline) offlineQuestions() else online)
        }
    }

    val ready = questions.isNotEmpty()
    val finished = ready && (remainingMillis == 0L || questionIndex >= questions.size)
    LaunchedEffect(finished) {
        if (finished) onDone(score)
    }
    LaunchedEffect(isActive, ready, finished) {
        if (isActive && ready && !finished) {
            val start = TimeSource.Monotonic.markNow()
            val remainingAtStart = remainingMillis
            while (remainingMillis > 0L) {
                delay(20L)
                remainingMillis = (remainingAtStart - start.elapsedNow().inWholeMilliseconds)
                    .coerceAtLeast(0L)
            }
        }
    }
    LaunchedEffect(selected, isActive, finished) {
        if (selected >= 0 && isActive && !finished) {
            delay(400L)
            if (remainingMillis > 0L) questionIndex++
            selected = -1
        }
    }

    val colors = MaterialTheme.colorScheme
    val secondsLeft = (remainingMillis + 999L) / 1_000L
    Column(
        modifier = Modifier.fillMaxSize().background(colors.background).safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("HALL TRIVIA BLITZ", color = colors.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall)
            Text("00:${secondsLeft.toString().padStart(2, '0')}", color = colors.onBackground,
                style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                fontSize = 32.sp)
        }

        Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Spacer(Modifier.height(14.dp))
            if (!ready) {
                Text("Loading questions…", color = colors.onSurfaceVariant)
            } else if (!finished) {
                TriviaQuestionCard(
                    questions[questionIndex], questionIndex, questions.size, score, offline, selected
                ) { answer ->
                    if (isActive && selected == -1 && remainingMillis > 0L) {
                        selected = answer
                        if (answer == questions[questionIndex].correctIndex) score++
                    }
                }
            }
        }
        Text(
            text = if (offline) "Offline round · IU and Hall Rivals questions"
            else "Powered by Open Trivia DB\nIU questions available offline.",
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@Composable
private fun TriviaQuestionCard(
    question: TriviaQuestion,
    index: Int,
    total: Int,
    score: Int,
    offline: Boolean,
    selected: Int,
    onAnswer: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Question ${index + 1} of $total", color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
        Text("Score $score", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
    Spacer(Modifier.height(14.dp))
    LinearProgressIndicator(
        progress = { (index + 1).toFloat() / total },
        modifier = Modifier.fillMaxWidth().height(4.dp),
        color = colors.primary,
        trackColor = colors.outline
    )
    Spacer(Modifier.height(26.dp))
    val source = if (offline) "OFFLINE BACKUP" else "FROM OPEN TRIVIA DB"
    Text("${question.category.uppercase(Locale.ROOT)} · $source", color = colors.onSurfaceVariant,
        style = MaterialTheme.typography.labelSmall)
    Spacer(Modifier.height(12.dp))
    Text(question.prompt, color = colors.onBackground,
        style = MaterialTheme.typography.headlineLarge, fontSize = 26.sp, lineHeight = 32.sp)
    Spacer(Modifier.height(22.dp))
    question.answers.forEachIndexed { answerIndex, answer ->
        Card(
            onClick = { onAnswer(answerIndex) },
            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            shape = RoundedCornerShape(10.dp),
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            border = BorderStroke(
                if (answerIndex == selected) 2.dp else 1.dp,
                if (answerIndex == selected) colors.primary else colors.outline
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(('A' + answerIndex).toString(), color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                Text(answer, color = colors.onSurface, style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
