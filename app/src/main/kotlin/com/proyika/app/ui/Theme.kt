package com.proyika.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Açık ve modern Proyika paleti: beyaz yüzeyler, yumuşak gri zemin, turuncu yalnızca vurgu. */
object P {
    val Orange = Color(0xFFF26B1D)
    val OrangeDark = Color(0xFFD9560C)
    val OrangeSoft = Color(0xFFFFF1E8)
    val Dark = Color(0xFF1F2128)
    val Bg = Color(0xFFF6F7F9)
    val Card = Color.White
    val Line = Color(0xFFECEDF1)
    val Muted = Color(0xFF7A7F8C)
    val Text = Color(0xFF1F2128)
    val Green = Color(0xFF1F9D55)
    val GreenSoft = Color(0xFFE7F6EE)
    val Blue = Color(0xFF2F6FED)
    val BlueSoft = Color(0xFFEBF2FF)
    val Purple = Color(0xFF7B5CD6)
    val PurpleSoft = Color(0xFFF2EEFF)
    val Amber = Color(0xFFB7791F)
    val AmberSoft = Color(0xFFFFF6E5)
    val Red = Color(0xFFD93B3B)
    val RedSoft = Color(0xFFFDEEEE)
    val Grey = Color(0xFF9AA0AC)
    val GreySoft = Color(0xFFF1F2F5)
    val Shadow = Color(0x1A1F2128)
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
    surfaceContainer = P.Card,
    surfaceContainerHigh = P.Card,
    outline = P.Line,
    outlineVariant = P.Line,
    error = P.Red,
)

private val type = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp),
    bodyMedium = TextStyle(fontSize = 14.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun ProyikaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = type, content = content)
}
