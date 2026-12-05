package dev.btn.rustlauncher.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BtnColorScheme = darkColorScheme(
    primary = Color(0xFFE8612C),
    onPrimary = Color.White,
    background = Color(0xFF16181F),
    surface = Color(0xFF1D2029),
    surfaceVariant = Color(0xFF262A35),
    onBackground = Color(0xFFECEDF3),
    onSurface = Color(0xFFECEDF3),
    secondary = Color(0xFFFFA36E)
)

private val BtnShapes = Shapes(
    extraSmall = RoundedCornerShape(0.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

@Composable
fun BtnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BtnColorScheme,
        shapes = BtnShapes,
        content = content
    )
}