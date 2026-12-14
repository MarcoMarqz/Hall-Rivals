package edu.iu.luddy.hallrivals

data class GamesHubState(
    val selectedGame: String = "sprint",
    val mode: String = "ranked",
    val practiceLength: Int = 15,
    val zone: String = "home"
) {
    fun roundLengthSeconds(): Int = when {
        selectedGame == "trivia" -> 30
        mode == "ranked" -> 10
        else -> practiceLength
    }

    fun nextZone(): String = when (zone) {
        "home" -> "rival"
        "rival" -> "off_campus"
        else -> "home"
    }
}

internal fun roundPoints(score: Int, mode: String, multiplier: Int): Int {
    return if (mode == "ranked") score * multiplier else 0
}