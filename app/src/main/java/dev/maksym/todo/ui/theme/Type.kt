package dev.maksym.todo.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal val AppFontFamily: FontFamily = FontFamily.Default

private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double) = TextStyle(
    fontFamily = AppFontFamily,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight,
    letterSpacing = spacing.sp
)

internal val TodoTypography = Typography(
    displayLarge = style(56, 64, FontWeight.ExtraBold, -1.0),
    displayMedium = style(44, 52, FontWeight.ExtraBold, -0.6),
    displaySmall = style(36, 44, FontWeight.Bold, -0.4),
    headlineLarge = style(32, 40, FontWeight.ExtraBold, -0.4),
    headlineMedium = style(28, 36, FontWeight.ExtraBold, -0.3),
    headlineSmall = style(24, 32, FontWeight.Bold, -0.2),
    titleLarge = style(22, 28, FontWeight.Bold, -0.1),
    titleMedium = style(16, 24, FontWeight.SemiBold, 0.0),
    titleSmall = style(14, 20, FontWeight.Bold, 0.0),
    bodyLarge = style(16, 24, FontWeight.Medium, 0.0),
    bodyMedium = style(14, 20, FontWeight.Medium, 0.0),
    bodySmall = style(12, 16, FontWeight.Medium, 0.1),
    labelLarge = style(14, 20, FontWeight.Bold, 0.1),
    labelMedium = style(12, 16, FontWeight.Bold, 0.2),
    labelSmall = style(11, 16, FontWeight.Bold, 0.3)
)

internal val RowMetaStyle = TextStyle(
    fontFamily = AppFontFamily,
    fontSize = 13.sp,
    lineHeight = 18.sp,
    fontWeight = FontWeight.Medium
)

