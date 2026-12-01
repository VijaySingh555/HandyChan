package net.rathour.handychan.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import net.rathour.handychan.data.Settings

/** HandyPitch design tokens: soft neutral surfaces, hairlines, pastel category pairs. */
@Immutable
class HC(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val outline: Color,
    val outline2: Color,
    val text: Color,
    val text2: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryC: Color,
    val onPrimaryC: Color,
    val blue: Color,
    val green: Color,
    val red: Color,
    val redC: Color,
    val greenC: Color,
    val greentext: Color,
    val titleFont: FontFamily?
)

private fun c(v: Long): Color = Color(v)

val LightHC = HC(
    dark = false,
    bg = c(0xFFEEF0F2), surface = c(0xFFFFFFFF), surface2 = c(0xFFF6F7F8), surface3 = c(0xFFE8EAED),
    outline = c(0xFFDADCE0), outline2 = c(0xFFC4C7CC),
    text = c(0xFF202124), text2 = c(0xFF5F6368),
    primary = c(0xFF455A64), onPrimary = c(0xFFFFFFFF), primaryC = c(0xFFDDE3E7), onPrimaryC = c(0xFF1F2A30),
    blue = c(0xFF1A62C9), green = c(0xFF17713A), red = c(0xFFB3261E), redC = c(0xFFFBE4E2), greenC = c(0xFFE1F3E7),
    greentext = c(0xFF4D7A14), titleFont = null
)

val DarkHC = HC(
    dark = true,
    bg = c(0xFF17191B), surface = c(0xFF202225), surface2 = c(0xFF2A2D31), surface3 = c(0xFF33373B),
    outline = c(0xFF3C4043), outline2 = c(0xFF5F6368),
    text = c(0xFFE8EAED), text2 = c(0xFFA3A8AD),
    primary = c(0xFFB3C3CC), onPrimary = c(0xFF1C2429), primaryC = c(0xFF36424A), onPrimaryC = c(0xFFE3EBEF),
    blue = c(0xFF8AB4F8), green = c(0xFF81C995), red = c(0xFFF2A29B), redC = c(0xFF4A2623), greenC = c(0xFF1F3A2A),
    greentext = c(0xFFA9C46C), titleFont = null
)

val MellowHC = HC(
    dark = false,
    bg = c(0xFFFFF1E5), surface = c(0xFFFFF8F1), surface2 = c(0xFFF9E8D9), surface3 = c(0xFFF2DFCE),
    outline = c(0xFFE9D6C5), outline2 = c(0xFFCCC1B7),
    text = c(0xFF33302E), text2 = c(0xFF66605C),
    primary = c(0xFF990F3D), onPrimary = c(0xFFFFFFFF), primaryC = c(0xFFF2DFCE), onPrimaryC = c(0xFF5C0A26),
    blue = c(0xFF0D7680), green = c(0xFF17713A), red = c(0xFFB3261E), redC = c(0xFFFBE4E2), greenC = c(0xFFE1F3E7),
    greentext = c(0xFF4D7A14), titleFont = FontFamily.Serif
)

val OledHC = HC(
    dark = true,
    bg = c(0xFF000000), surface = c(0xFF000000), surface2 = c(0xFF000000), surface3 = c(0xFF1C1D1F),
    outline = c(0xFF26272A), outline2 = c(0xFF45474B),
    text = c(0xFFE8EAED), text2 = c(0xFF9AA0A6),
    primary = c(0xFFB3C3CC), onPrimary = c(0xFF0B0F12), primaryC = c(0xFF1F2A30), onPrimaryC = c(0xFFE3EBEF),
    blue = c(0xFF8AB4F8), green = c(0xFF81C995), red = c(0xFFF2A29B), redC = c(0xFF33140F), greenC = c(0xFF10261A),
    greentext = c(0xFFA9C46C), titleFont = null
)

val LocalHC = staticCompositionLocalOf { LightHC }

fun resolveHC(choice: String, systemDark: Boolean): HC = when (choice) {
    "light" -> LightHC
    "dark" -> DarkHC
    "mellow" -> MellowHC
    "oled" -> OledHC
    else -> if (systemDark) DarkHC else LightHC
}

private val lightPairs = listOf(
    0xFFFBDADD to 0xFF8F1F30, 0xFFFDE3D0 to 0xFF8C4010, 0xFFFBF0C4 to 0xFF6E5700, 0xFFD7F2DF to 0xFF1B6A38,
    0xFFD0EFF0 to 0xFF0F6468, 0xFFD6E7FB to 0xFF1D4F8C, 0xFFE4DDF9 to 0xFF4F379C, 0xFFF7DDF0 to 0xFF86286F
)
private val darkPairs = listOf(
    0xFF4B2A31 to 0xFFF7B6C0, 0xFF4A3223 to 0xFFF8C8A6, 0xFF453D1C to 0xFFF1DE8A, 0xFF213B2B to 0xFFA5DFB8,
    0xFF1F3D3F to 0xFF9FDDE0, 0xFF24364F to 0xFFA9C9F4, 0xFF373052 to 0xFFC9BDF2, 0xFF47294A to 0xFFEEB5E1
)

/** Pastel background and ink colour for category index 0 to 7. */
fun HC.cat(i: Int): Pair<Color, Color> {
    val pairs = if (dark) darkPairs else lightPairs
    val p = pairs[((i % pairs.size) + pairs.size) % pairs.size]
    return Pair(Color(p.first), Color(p.second))
}

private fun scheme(hc: HC): ColorScheme {
    return if (hc.dark) {
        darkColorScheme(
            primary = hc.primary, onPrimary = hc.onPrimary,
            primaryContainer = hc.primaryC, onPrimaryContainer = hc.onPrimaryC,
            secondary = hc.primary, onSecondary = hc.onPrimary,
            secondaryContainer = hc.primaryC, onSecondaryContainer = hc.onPrimaryC,
            background = hc.bg, onBackground = hc.text,
            surface = hc.surface, onSurface = hc.text,
            surfaceVariant = hc.surface3, onSurfaceVariant = hc.text2,
            error = hc.red, outline = hc.outline2, outlineVariant = hc.outline,
            surfaceContainer = hc.surface2, surfaceContainerHigh = hc.surface3, surfaceContainerHighest = hc.surface3,
            surfaceContainerLow = hc.surface2, surfaceContainerLowest = hc.surface
        )
    } else {
        lightColorScheme(
            primary = hc.primary, onPrimary = hc.onPrimary,
            primaryContainer = hc.primaryC, onPrimaryContainer = hc.onPrimaryC,
            secondary = hc.primary, onSecondary = hc.onPrimary,
            secondaryContainer = hc.primaryC, onSecondaryContainer = hc.onPrimaryC,
            background = hc.bg, onBackground = hc.text,
            surface = hc.surface, onSurface = hc.text,
            surfaceVariant = hc.surface3, onSurfaceVariant = hc.text2,
            error = hc.red, outline = hc.outline2, outlineVariant = hc.outline,
            surfaceContainer = hc.surface2, surfaceContainerHigh = hc.surface3, surfaceContainerHighest = hc.surface3,
            surfaceContainerLow = hc.surface2, surfaceContainerLowest = hc.surface
        )
    }
}

@Composable
fun HandyTheme(content: @Composable () -> Unit) {
    val hc = resolveHC(Settings.theme, isSystemInDarkTheme())
    CompositionLocalProvider(LocalHC provides hc) {
        MaterialTheme(colorScheme = scheme(hc), content = content)
    }
}
