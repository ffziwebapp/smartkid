package com.smartkid.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Indigo = Color(0xFF4F46E5)
val IndigoLight = Color(0xFFE0E7FF)
val Sky = Color(0xFF0EA5E9)
val Amber = Color(0xFFF59E0B)
val Success = Color(0xFF16A34A)
val SuccessContainer = Color(0xFFDCFCE7)
val Danger = Color(0xFFDC2626)
val Muted = Color(0xFF64748B)

private val Light = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = IndigoLight,
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Sky,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF0C4A6E),
    tertiary = Amber,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = Color(0xFFF6F7FB),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Muted,
    surfaceContainer = Color(0xFFF1F3F9),
    surfaceContainerLow = Color.White,
    surfaceContainerHigh = Color(0xFFEDEFF6),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F0),
    error = Danger,
)

private val Dark = darkColorScheme(
    primary = Color(0xFFA5B4FC),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF3730A3),
    onPrimaryContainer = IndigoLight,
    secondary = Color(0xFF7DD3FC),
    secondaryContainer = Color(0xFF075985),
    tertiary = Color(0xFFFCD34D),
    tertiaryContainer = Color(0xFF92400E),
    background = Color(0xFF0B1020),
    surface = Color(0xFF131A2E),
    surfaceVariant = Color(0xFF1E263D),
    surfaceContainer = Color(0xFF182036),
    surfaceContainerLow = Color(0xFF131A2E),
    surfaceContainerHigh = Color(0xFF222B45),
    onSurfaceVariant = Color(0xFF94A3B8),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold, fontSize = 26.sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

val NumberStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp)

@Composable
fun SmartKidTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) Dark else Light,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
