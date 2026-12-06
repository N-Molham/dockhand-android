package pro.dockhand.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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

private val DockhandOrange = Color(0xFFD95500)
private val DockhandOrangeLight = Color(0xFFFF8A3D)
private val DockhandSlate = Color(0xFF5A5C5E)
private val DockhandSlateLight = Color(0xFFC4C8CD)
private val DockhandCyan = Color(0xFF0E7490)
private val DockhandCyanLight = Color(0xFF94E6F7)
private val DockhandSurface = Color(0xFFF7F7F7)
private val DockhandSurfaceDark = Color(0xFF151618)
private val DockhandSurfaceVariantDark = Color(0xFF232528)

private val LightColors = lightColorScheme(
    primary = DockhandOrange,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE3D1),
    onPrimaryContainer = Color(0xFF3A1400),
    secondary = DockhandSlate,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7E8E9),
    onSecondaryContainer = Color(0xFF1E2021),
    tertiary = DockhandCyan,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCFF4FB),
    onTertiaryContainer = Color(0xFF002733),
    background = DockhandSurface,
    onBackground = Color(0xFF1A1C1D),
    surface = Color(0xFFFCFCFC),
    onSurface = Color(0xFF1A1C1D),
    surfaceVariant = Color(0xFFECEBE9),
    onSurfaceVariant = Color(0xFF5F6163),
    outline = DockhandSlateLight,
    outlineVariant = Color(0xFFDDDEDF)
)

private val DarkColors = darkColorScheme(
    primary = DockhandOrangeLight,
    onPrimary = Color(0xFF3A1400),
    primaryContainer = Color(0xFF7A3700),
    onPrimaryContainer = Color(0xFFFFDBC6),
    secondary = DockhandSlateLight,
    onSecondary = Color(0xFF1E2021),
    secondaryContainer = Color(0xFF3A3C3E),
    onSecondaryContainer = Color(0xFFE7E8E9),
    tertiary = DockhandCyanLight,
    onTertiary = Color(0xFF002733),
    tertiaryContainer = Color(0xFF0B4D5E),
    onTertiaryContainer = Color(0xFFCFF4FB),
    background = DockhandSurfaceDark,
    onBackground = Color(0xFFE7E8E9),
    surface = Color(0xFF1B1D1F),
    onSurface = Color(0xFFE7E8E9),
    surfaceVariant = DockhandSurfaceVariantDark,
    onSurfaceVariant = Color(0xFFB4B7B9),
    outline = Color(0xFF5F6163),
    outlineVariant = Color(0xFF3A3C3E)
)

private val DockhandShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(10.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp)
)

private fun types(base: Typography) = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Medium),
    bodyLarge = base.bodyLarge.copy(lineHeight = 22.sp),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.Medium)
)

private val DockhandTypography = types(Typography())

@Composable
fun DockhandTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = DockhandShapes,
        typography = DockhandTypography,
        content = content
    )
}
