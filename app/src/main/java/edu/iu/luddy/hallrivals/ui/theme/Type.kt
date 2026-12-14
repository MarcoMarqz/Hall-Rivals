package edu.iu.luddy.hallrivals.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import edu.iu.luddy.hallrivals.R

internal val Lexend = FontFamily(
    Font(R.font.lexend_regular, FontWeight.Normal),
    Font(R.font.lexend_semibold, FontWeight.SemiBold),
    Font(R.font.lexend_bold, FontWeight.Bold)
)

private val DefaultType = Typography()

internal val HallTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = Lexend,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 41.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = DefaultType.titleLarge.copy(
        fontFamily = Lexend,
        fontWeight = FontWeight.Bold
    ),
    bodyLarge = DefaultType.bodyLarge.copy(
        fontFamily = Lexend,
        letterSpacing = 0.sp
    ),
    bodyMedium = DefaultType.bodyMedium.copy(fontFamily = Lexend),
    bodySmall = DefaultType.bodySmall.copy(fontFamily = Lexend),
    labelLarge = DefaultType.labelLarge.copy(
        fontFamily = Lexend,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = Lexend,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 1.15.sp
    )
)