package edu.iu.luddy.hallrivals.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val HomeColors = darkColorScheme(
    primary = IuCrimson,
    onPrimary = Color.White,
    secondary = AccentRed,
    tertiary = Mint,
    background = WarmBackground,
    onBackground = Cream,
    surface = RaisedSurface,
    onSurface = Cream,
    onSurfaceVariant = MutedCream,
    outline = Border,
    error = AccentRed
)

private val EnemyColors = HomeColors.copy(
    primary = RivalRed,
    onPrimary = DarkLabel,
    secondary = RivalRed,
    background = RivalBackground
)

@Composable
fun HallRivalsTheme(
    enemyTerritory: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (enemyTerritory) EnemyColors else HomeColors,
        typography = HallTypography,
        shapes = Shapes(medium = RoundedCornerShape(10.dp)),
        content = content
    )
}