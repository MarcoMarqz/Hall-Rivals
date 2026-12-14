package edu.iu.luddy.hallrivals

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import edu.iu.luddy.hallrivals.ui.theme.HallRivalsTheme

internal const val HALL_ID = "hall_id"
internal const val DISPLAY_NAME = "display_name"

class MainActivity : ComponentActivity() {
    private var locationReading by mutableStateOf(HallReading())
    private var hallLocation: HallLocation? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        val preferences = getSharedPreferences("hall_rivals", MODE_PRIVATE)
        val savedHall = preferences.getString(HALL_ID, "").orEmpty()
        val savedName = preferences.getString(DISPLAY_NAME, "").orEmpty()

        if (savedHall.isNotBlank() && savedName.isNotBlank()) {
            openGamesHub(savedHall, savedName)
            return
        }

        val tracker = HallLocation(this) { locationReading = it }
        hallLocation = tracker

        setContent {
            HallRivalsTheme {
                JoinScreen(
                    locationReading = locationReading,
                    onUseLocation = tracker::useLocation
                ) { hallId, displayName ->
                    preferences.edit()
                        .putString(HALL_ID, hallId)
                        .putString(DISPLAY_NAME, displayName)
                        .apply()

                    openGamesHub(hallId, displayName)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hallLocation?.resume()
    }

    override fun onPause() {
        hallLocation?.pause()
        super.onPause()
    }

    private fun openGamesHub(hallId: String, displayName: String) {
        val intent = Intent(this, GamesHubActivity::class.java)
        intent.putExtra(HALL_ID, hallId)
        intent.putExtra(DISPLAY_NAME, displayName)
        startActivity(intent)
        finish()
    }
}
