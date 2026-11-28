package com.example.multistoreapp1001.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalTravelDark = staticCompositionLocalOf { false }

private val Light = lightColorScheme(
    primary = Color(0xFF244D98), onPrimary = Color.White,
    primaryContainer = Color(0xFFB5EEFF), onPrimaryContainer = Color(0xFF101B43),
    secondary = Color(0xFF6056AC), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6E2FF), onSecondaryContainer = Color(0xFF26204F),
    tertiary = Color(0xFF076785), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD0F4FF), onTertiaryContainer = Color(0xFF092C40),
    background = Color(0xFFF5F6FF), surface = Color(0xFFF8F9FF),
    surfaceVariant = Color(0xFFE9ECFF),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9FAFF),
    surfaceContainer = Color(0xFFF0F2FF),
    surfaceContainerHigh = Color(0xFFE7EAFF),
    surfaceContainerHighest = Color(0xFFDDE4FA),
    onSurface = Color(0xFF111639), onSurfaceVariant = Color(0xFF505776),
    outline = Color(0xFF7D88AB), outlineVariant = Color(0xFFDCE2F6),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFA9D5FF), onPrimary = Color(0xFF102B50),
    primaryContainer = Color(0xFF203D65), onPrimaryContainer = Color(0xFFD9F2FF),
    secondary = Color(0xFFC7BAFF), onSecondary = Color(0xFF2C2351),
    secondaryContainer = Color(0xFF39315B), onSecondaryContainer = Color(0xFFEAE3FF),
    tertiary = Color(0xFF8CDCF4), onTertiary = Color(0xFF062C39),
    tertiaryContainer = Color(0xFF173F50), onTertiaryContainer = Color(0xFFD0F4FF),
    background = Color(0xFF101426), surface = Color(0xFF14192E),
    surfaceVariant = Color(0xFF262D48),
    surfaceContainerLowest = Color(0xFF0D1120),
    surfaceContainerLow = Color(0xFF191F36),
    surfaceContainer = Color(0xFF202741),
    surfaceContainerHigh = Color(0xFF29314D),
    surfaceContainerHighest = Color(0xFF343D5B),
    onSurface = Color(0xFFEAF0FF), onSurfaceVariant = Color(0xFFBBC5E3),
    outline = Color(0xFF8F9CBE), outlineVariant = Color(0xFF394362),
)

@Composable
fun MultiStoreApp1001Theme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalTravelDark provides dark) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            shapes = Shapes(
                extraSmall = RoundedCornerShape(10.dp),
                small = RoundedCornerShape(16.dp),
                medium = RoundedCornerShape(22.dp),
                large = RoundedCornerShape(28.dp),
                extraLarge = RoundedCornerShape(32.dp),
            ),
            content = content,
        )
    }
}
