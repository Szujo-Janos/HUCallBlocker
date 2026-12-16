package hu.szujo.hucallblocker

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

internal object ShieldColors {
    val navy = Color(0xFF091F2A)
    val darkGreen = Color(0xFF123A35)
    val heroPale = Color(0xFFF0FFF8)
    val heroMint = Color(0xFFBDEFD9)
    val heroInk = Color(0xFF00664D)
    val heroWarning = Color(0xFF845000)
    val mint = Color(0xFF27E5AB)
    val softMint = Color(0xFFDDF8EF)
    val red = Color(0xFFCB4458)
    val amber = Color(0xFFF0B44E)
    val cloud = Color(0xFFF4F8F7)
}

private val lightColors = lightColorScheme(
    primary = Color(0xFF007E67),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6F6EB),
    onPrimaryContainer = Color(0xFF004737),
    secondary = Color(0xFF38685D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEFEA),
    onSecondaryContainer = Color(0xFF24483F),
    background = ShieldColors.cloud,
    onBackground = ShieldColors.navy,
    surface = Color.White,
    onSurface = ShieldColors.navy,
    surfaceVariant = Color(0xFFEAF1EF),
    onSurfaceVariant = Color(0xFF506A67),
    outline = Color(0xFFB8CFC9),
    error = ShieldColors.red
)

private val darkColors = darkColorScheme(
    primary = Color(0xFF80F0CF),
    onPrimary = Color(0xFF12392F),
    primaryContainer = Color(0xFF286357),
    onPrimaryContainer = Color(0xFFF0FFF9),
    secondary = Color(0xFFB7E5D8),
    onSecondary = Color(0xFF183C32),
    secondaryContainer = Color(0xFF355D55),
    onSecondaryContainer = Color(0xFFF0FFF9),
    tertiary = Color(0xFFC0DFF4),
    onTertiary = Color(0xFF183748),
    tertiaryContainer = Color(0xFF365565),
    onTertiaryContainer = Color(0xFFF0FAFF),
    background = Color(0xFF203B40),
    onBackground = Color(0xFFF5FFFC),
    surface = Color(0xFF365258),
    onSurface = Color(0xFFF5FFFC),
    surfaceVariant = Color(0xFF405E62),
    onSurfaceVariant = Color(0xFFE0F0ED),
    surfaceDim = Color(0xFF203B40),
    surfaceBright = Color(0xFF47686B),
    surfaceContainerLowest = Color(0xFF253F44),
    surfaceContainerLow = Color(0xFF304B50),
    surfaceContainer = Color(0xFF365258),
    surfaceContainerHigh = Color(0xFF3D595E),
    surfaceContainerHighest = Color(0xFF405E62),
    outline = Color(0xFFA4C9C4),
    outlineVariant = Color(0xFF72938F),
    inverseSurface = Color(0xFFE5F5EF),
    inverseOnSurface = Color(0xFF233F3D),
    inversePrimary = Color(0xFF006B55),
    error = Color(0xFFFFB4BC),
    onError = Color(0xFF601523),
    errorContainer = Color(0xFF763645),
    onErrorContainer = Color(0xFFFFE9EB)
)

private val shieldTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold),
    headlineMedium = TextStyle(fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium)
)

@Composable
internal fun ShieldTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    MaterialTheme(
        colorScheme = if (dark) darkColors else lightColors,
        typography = shieldTypography,
        content = {
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                content = content
            )
        }
    )
}
