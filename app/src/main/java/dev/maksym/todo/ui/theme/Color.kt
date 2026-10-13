package dev.maksym.todo.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

internal val LightColors: ColorScheme = lightColorScheme(
    primary = Color(0xFF2B45E6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDDE1FF),
    onPrimaryContainer = Color(0xFF0A1A7A),
    inversePrimary = Color(0xFFB9C3FF),
    secondary = Color(0xFF5A5E7A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E1F9),
    onSecondaryContainer = Color(0xFF171B33),
    tertiary = Color(0xFF8A4E00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDBF),
    onTertiaryContainer = Color(0xFF2D1600),
    error = Color(0xFFC4191F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD5),
    onErrorContainer = Color(0xFF410002),
    background = Color(0xFFFAF9F7),
    onBackground = Color(0xFF1C1B19),
    surface = Color(0xFFFAF9F7),
    onSurface = Color(0xFF1C1B19),
    surfaceVariant = Color(0xFFE5E2DC),
    onSurfaceVariant = Color(0xFF55524C),
    surfaceDim = Color(0xFFDBD8D2),
    surfaceBright = Color(0xFFFAF9F7),
    surfaceTint = Color(0xFF2B45E6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F2EF),
    surfaceContainer = Color(0xFFEFEDE9),
    surfaceContainerHigh = Color(0xFFE9E7E2),
    surfaceContainerHighest = Color(0xFFE3E0DA),
    outline = Color(0xFF85817A),
    outlineVariant = Color(0xFFD6D2CA),
    inverseSurface = Color(0xFF31302D),
    inverseOnSurface = Color(0xFFF5F3EF),
    scrim = Color(0xFF000000)
)

internal val DarkColors: ColorScheme = darkColorScheme(
    primary = Color(0xFF9CAAFF),
    onPrimary = Color(0xFF0B1463),
    primaryContainer = Color(0xFF2A3AB8),
    onPrimaryContainer = Color(0xFFDDE1FF),
    inversePrimary = Color(0xFF2B45E6),
    secondary = Color(0xFFC3C5E4),
    onSecondary = Color(0xFF2C2F48),
    secondaryContainer = Color(0xFF42465F),
    onSecondaryContainer = Color(0xFFE0E1F9),
    tertiary = Color(0xFFFFB26B),
    onTertiary = Color(0xFF4A2800),
    tertiaryContainer = Color(0xFF6A3C00),
    onTertiaryContainer = Color(0xFFFFDDBF),
    error = Color(0xFFFF8F85),
    onError = Color(0xFF410002),
    errorContainer = Color(0xFF8C1016),
    onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF11131F),
    onBackground = Color(0xFFE6E6F2),
    surface = Color(0xFF11131F),
    onSurface = Color(0xFFE6E6F2),
    surfaceVariant = Color(0xFF444759),
    onSurfaceVariant = Color(0xFFC3C5D9),
    surfaceDim = Color(0xFF11131F),
    surfaceBright = Color(0xFF373A4A),
    surfaceTint = Color(0xFF9CAAFF),
    surfaceContainerLowest = Color(0xFF0C0E19),
    surfaceContainerLow = Color(0xFF181B28),
    surfaceContainer = Color(0xFF1C1F2D),
    surfaceContainerHigh = Color(0xFF262A38),
    surfaceContainerHighest = Color(0xFF313543),
    outline = Color(0xFF8D90A6),
    outlineVariant = Color(0xFF444759),
    inverseSurface = Color(0xFFE6E6F2),
    inverseOnSurface = Color(0xFF2E3040),
    scrim = Color(0xFF000000)
)

@Immutable
data class SemanticColors(
    val priority: Color,
    val priorityContainer: Color,
    val overdue: Color,
    val overdueContainer: Color,
    val done: Color,
    val doneMuted: Color
)

internal val LightSemanticColors = SemanticColors(
    priority = Color(0xFFC96400),
    priorityContainer = Color(0xFFFFDDBF),
    overdue = Color(0xFFC4191F),
    overdueContainer = Color(0xFFFDECE9),
    done = Color(0xFF2B45E6),
    doneMuted = Color(0xFF77736C)
)

internal val DarkSemanticColors = SemanticColors(
    priority = Color(0xFFFFB26B),
    priorityContainer = Color(0xFF6A3C00),
    overdue = Color(0xFFFF8F85),
    overdueContainer = Color(0xFF2A1519),
    done = Color(0xFF9CAAFF),
    doneMuted = Color(0xFF8D90A6)
)
