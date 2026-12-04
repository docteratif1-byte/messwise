package com.kodawick.messwise.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.booleanResource
import androidx.compose.ui.text.TextStyle
import android.content.Context
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.kodawick.messwise.R

/**
 * MessWise "Navy night" (Atif, 4 Dec 2026): the dark, glassy look of the coffee design he chose, in the colours
 * of his logo: navy, orange and amber. Always dark. Text colours pass 4.5:1 on the cards and background.
 */
object Brand {
    val Navy = Color(0xFF0F2D5C)
    val NavyTop = Color(0xFF1A417F)
    val NavyBottom = Color(0xFF0A1A38)
    val Orange = Color(0xFFF26B1D)
    val OrangeText = Color(0xFFFF9F45)
    val Amber = Color(0xFFF5B640)
    val Night = Color(0xFF0A1222)
    val NightTop = Color(0xFF13203D)
    val NightBottom = Color(0xFF060A14)
    val Glass = Color(0xFF15203A)
    val GlassTop = Color(0xFF1B2948)
    val GlassBorder = Color(0x1FFFFFFF)
    val Text = Color(0xFFEEF2F8)
    val Muted = Color(0xFFA7B3C9)
}

/** Colours that carry meaning: paid, pending, slip waiting, partly paid, on leave. Always shown with words too. */
@Immutable
data class StatusColors(
    val good: Color, val goodBg: Color,
    val owe: Color, val oweBg: Color,
    val part: Color, val partBg: Color,
    val info: Color, val infoBg: Color,
    val muted: Color, val mutedBg: Color,
)

private val NightStatus = StatusColors(
    good = Color(0xFF5FD08F), goodBg = Color(0xFF15372A),
    owe = Color(0xFFFF8A7A), oweBg = Color(0xFF45201F),
    part = Color(0xFFF5B82E), partBg = Color(0xFF3F3014),
    info = Color(0xFFA9BEE8), infoBg = Color(0xFF223252),
    muted = Brand.Muted, mutedBg = Color(0xFF1D2A46),
)

val LocalStatus = staticCompositionLocalOf { NightStatus }

private val Night = darkColorScheme(
    primary = Brand.OrangeText, onPrimary = Color(0xFF261100),
    primaryContainer = Color(0xFF3D2410), onPrimaryContainer = Color(0xFFFFD9B5),
    secondary = Brand.Amber, onSecondary = Color(0xFF1C1300),
    secondaryContainer = Color(0xFF3A2C0F), onSecondaryContainer = Color(0xFFFFE3A8),
    tertiary = Color(0xFF5FD08F), onTertiary = Color(0xFF00391D),
    tertiaryContainer = Color(0xFF16502E), onTertiaryContainer = Color(0xFFC9F2D8),
    background = Brand.Night, onBackground = Brand.Text,
    surface = Brand.Glass, onSurface = Brand.Text, surfaceTint = Color(0xFF1D2A46),
    surfaceVariant = Color(0xFF1D2A46), onSurfaceVariant = Brand.Muted,
    surfaceContainerLowest = Color(0xFF070D19), surfaceContainerLow = Color(0xFF101A2F),
    surfaceContainer = Brand.Glass, surfaceContainerHigh = Color(0xFF1B2743), surfaceContainerHighest = Color(0xFF22304E),
    outline = Color(0xFF55627F), outlineVariant = Color(0xFF26324D),
    error = Color(0xFFFF8A7A), onError = Color(0xFF4A0B05), errorContainer = Color(0xFF5C1D16), onErrorContainer = Color(0xFFFBE3E0),
)

/** English headings in Gelasio (SIL Open Font License), the serif of the design Atif chose. Text stays in the phone's font. */
private val Gelasio = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map {
        Font(R.font.gelasio, it, variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)))
    },
)

/**
 * Urdu fonts, the same as Dr Jason Partner and MohallaCircle: Jameel Noori Nastaleeq for text and
 * Jameel Noori Nastaleeq Kasheeda for headings ("free of charge for Urdu lovers"). Built by
 * tools/urdu-fonts/build.py: enlarged 1.35x inside the font, with Latin letters, digits and spaces left
 * out so Android draws those with the phone's normal font.
 *
 * Nastaleeq has one weight. Each requested weight gets its own Typeface from the same file that declares
 * that weight: the Urdu shapes are never fake-bolded (which smears Nastaleeq), while the English words and
 * digits, which come from the phone's font, still show in bold where the design asks for bold.
 */
private class Nastaleeq(val path: String, override val weight: FontWeight) :
    AndroidFont(FontLoadingStrategy.Blocking, Loader, FontVariation.Settings()) {
    override val style: FontStyle = FontStyle.Normal

    private object Loader : AndroidFont.TypefaceLoader {
        override fun loadBlocking(context: Context, font: AndroidFont): android.graphics.Typeface? {
            val f = font as Nastaleeq
            return android.graphics.Typeface.Builder(context.assets, f.path).setWeight(f.weight.weight).setItalic(false).build()
        }
        override suspend fun awaitLoad(context: Context, font: AndroidFont): android.graphics.Typeface? = loadBlocking(context, font)
    }

    override fun toString() = "Nastaleeq($path, ${weight.weight})"
}

private fun nastaleeq(path: String) = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { Nastaleeq(path, it) },
)
private val JameelNoori = nastaleeq("fonts/mw_jameel_noori.ttf")
private val JameelKasheeda = nastaleeq("fonts/mw_jameel_kasheeda.ttf")

/** Nastaleeq needs taller lines than Latin text; the line box is centred so nothing is cut off. */
private fun TextStyle.urdu(family: FontFamily) = copy(
    fontFamily = family,
    lineHeight = 2.0.em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

private val Base = Typography()

private fun TextStyle.serif() = copy(fontFamily = Gelasio, fontWeight = FontWeight.SemiBold)

private val EnglishTypography = Typography(
    displayLarge = Base.displayLarge.serif(), displayMedium = Base.displayMedium.serif(), displaySmall = Base.displaySmall.serif(),
    headlineLarge = Base.headlineLarge.serif(), headlineMedium = Base.headlineMedium.serif(), headlineSmall = Base.headlineSmall.serif(),
    titleLarge = Base.titleLarge.serif(),
)

private val UrduTypography = Typography(
    // Headings: Kasheeda.
    displayLarge = Base.displayLarge.urdu(JameelKasheeda), displayMedium = Base.displayMedium.urdu(JameelKasheeda),
    displaySmall = Base.displaySmall.urdu(JameelKasheeda),
    headlineLarge = Base.headlineLarge.urdu(JameelKasheeda), headlineMedium = Base.headlineMedium.urdu(JameelKasheeda),
    headlineSmall = Base.headlineSmall.urdu(JameelKasheeda),
    titleLarge = Base.titleLarge.urdu(JameelKasheeda), titleMedium = Base.titleMedium.urdu(JameelKasheeda),
    // Text: Noori.
    titleSmall = Base.titleSmall.urdu(JameelNoori),
    bodyLarge = Base.bodyLarge.urdu(JameelNoori), bodyMedium = Base.bodyMedium.urdu(JameelNoori), bodySmall = Base.bodySmall.urdu(JameelNoori),
    labelLarge = Base.labelLarge.urdu(JameelNoori), labelMedium = Base.labelMedium.urdu(JameelNoori), labelSmall = Base.labelSmall.urdu(JameelNoori),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

/** Always dark (Atif, 4 Dec 2026). [themePref] is kept only so older saved settings still load. */
@Suppress("UNUSED_PARAMETER")
@Composable
fun MesswiseTheme(themePref: String = "dark", content: @Composable () -> Unit) {
    // True exactly when the Urdu texts are on screen (values-ur), whether Urdu was chosen in the app or on the phone.
    val urdu = booleanResource(R.bool.urdu_ui)
    // Light text by default everywhere, so text without its own colour never falls back to black on navy.
    CompositionLocalProvider(LocalStatus provides NightStatus, LocalContentColor provides Brand.Text) {
        MaterialTheme(
            colorScheme = Night,
            typography = if (urdu) UrduTypography else EnglishTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
