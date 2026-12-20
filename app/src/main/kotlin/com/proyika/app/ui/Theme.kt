package com.proyika.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object P {
    val Orange = Color(0xFFF26B1D)
    val OrangeSoft = Color(0xFFFFEFE5)
    val Dark = Color(0xFF2B2D31)
    val Bg = Color(0xFFF5F5F7)
    val Card = Color.White
    val Line = Color(0xFFE6E6EA)
    val Muted = Color(0xFF6E717A)
    val Text = Color(0xFF1D1E22)
    val Green = Color(0xFF2E9E5B)
    val GreenSoft = Color(0xFFE5F6EC)
    val Blue = Color(0xFF2F6FED)
    val BlueSoft = Color(0xFFEAF1FF)
    val Purple = Color(0xFF7B5CD6)
    val PurpleSoft = Color(0xFFF0EBFF)
    val Amber = Color(0xFFB7791F)
    val AmberSoft = Color(0xFFFFF4E0)
    val Red = Color(0xFFD93B3B)
    val RedSoft = Color(0xFFFDECEC)
    val Grey = Color(0xFF8A8D96)
    val GreySoft = Color(0xFFEFEFF2)
}

private val colors = lightColorScheme(
    primary = P.Orange,
    onPrimary = Color.White,
    primaryContainer = P.OrangeSoft,
    onPrimaryContainer = P.Text,
    secondary = P.Dark,
    onSecondary = Color.White,
    background = P.Bg,
    onBackground = P.Text,
    surface = P.Card,
    onSurface = P.Text,
    surfaceVariant = P.GreySoft,
    onSurfaceVariant = P.Muted,
    outline = P.Line,
    error = P.Red,
)

private val type = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun ProyikaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = type, content = content)
}
