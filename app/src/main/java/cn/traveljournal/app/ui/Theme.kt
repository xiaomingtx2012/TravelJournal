package cn.traveljournal.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// iOS 系统色系
val IOSBlue = Color(0xFF0A84FF)
val IOSGreen = Color(0xFF30B85C)
val IOSOrange = Color(0xFFFF9F0A)

private val LightColors = lightColorScheme(
    primary = IOSBlue,
    onPrimary = Color.White,
    secondary = IOSGreen,
    tertiary = IOSOrange,
    background = Color(0xFFF2F5FB),
    surface = Color.White,
    onSurface = Color(0xFF10151F),
    onSurfaceVariant = Color(0xFF5B6472),
    outline = Color(0xFF8A94A6)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4CA6FF),
    onPrimary = Color.White,
    secondary = Color(0xFF4BD07A),
    tertiary = Color(0xFFFFB340),
    background = Color(0xFF070B14),
    surface = Color(0xFF131A26),
    onSurface = Color(0xFFF4F7FC),
    onSurfaceVariant = Color(0xFFA7B2C4),
    outline = Color(0xFF6E7A8C)
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
