package com.somnia.ui.theme

import com.somnia.ui.components.paperGrain
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import com.somnia.ui.game.DreamSky
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.material3.Typography
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import java.time.LocalTime
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.somnia.R
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.somnia.domain.sleep.SleepStage

/**
 * Deux ambiances : papier clair et prairie la journée, sous-bois chaud à l'approche du coucher
 * (pas d'écran éblouissant au lit). Les couleurs se lisent au moment du dessin : tout l'écran suit.
 */
object SomniaColors : Palette() {
    override var light by mutableStateOf(LocalTime.now().hour in 7..19)
}

/** Palette toujours sombre : écran de nuit et réveil, quelle que soit l'heure. */
object NightColors : Palette() {
    override val light get() = false
}

abstract class Palette {
    abstract val light: Boolean

    private fun pick(day: Long, night: Long) = Color(if (light) day else night)

    // Fonds
    val Night get() = pick(0xFFCFE3D6, 0xFF1D3836)
    val Surface get() = pick(0xFFFBF3DF, 0xFF1A302E)
    val SurfaceHigh get() = pick(0xFFF1E5C8, 0xFF27443F)
    val Panel get() = pick(0xFFFBF3DF, 0xFF172B2A)
    val PanelTop get() = pick(0xFFFFFAF0, 0xFF213B38)
    val Dawn get() = pick(0xFFF6D9B0, 0xFF5A4030)
    /** Creux (rails, jauges) et éléments inactifs. */
    val Well get() = pick(0xFFF1E5C8, 0x59000000)
    val Disabled get() = pick(0xFFC9C2AC, 0xFF46605A)

    /** Trait d'encre des cadres et des ombres nettes. */
    val Line get() = pick(0xFF2C2A24, 0xFF0B1716)

    // Textes et accents (assez contrastés pour être lus sur les panneaux)
    val Moon get() = pick(0xFF2C2A24, 0xFFF2E6C8)
    val Muted get() = pick(0xFF5F5A49, 0xFFB8C4A9)
    val Lavender get() = pick(0xFFA0481A, 0xFFF0A066) // accent principal : terre cuite
    val Teal get() = pick(0xFF2A6A49, 0xFF9CCB9A)
    val Gold get() = pick(0xFF835B00, 0xFFF0C25E)
    val Awake get() = pick(0xFFAB3B27, 0xFFF08E74)
    val Light get() = pick(0xFF4F86A8, 0xFF86B6D0)
    val Deep get() = pick(0xFF2B5470, 0xFF4F86A8)

    /** Texte posé sur un aplat d'accent. */
    val OnAccent get() = pick(0xFFFFFAF0, 0xFF1B1712)
    /** Encre fixe, pour les surfaces toujours claires (bulles, médailles, gros boutons). */
    val Ink = Color(0xFF241D14)
    val GoldBright = Color(0xFFF2C45E)
    val LavenderBright = Color(0xFFF7D3AE)

    /** Voile discret : clair sur la nuit, encre sur le jour. */
    fun tint(alpha: Float): Color = if (light) Color(0xFF2C2A24).copy(alpha = alpha * 0.9f) else Color(0xFFF2E6C8).copy(alpha = alpha)

    /** Couleur vive des gros boutons : l'accent « texte » du mode clair serait trop sombre en aplat. */
    fun fill(accent: Color): Color = when (accent) {
        Lavender -> if (light) Color(0xFFE58A45) else Color(0xFFDD8344)
        Gold -> Color(0xFFF2B945)
        Teal -> Color(0xFF86B98A)
        Awake -> Color(0xFFE8785A)
        else -> accent
    }

    // Aplats de graphiques : mêmes teintes, plus vives que les textes en mode clair.
    val TealFill get() = fill(Teal)
    val GoldFill get() = fill(Gold)
    val AwakeFill get() = fill(Awake)

    // Barres de durée : bonne zone / à côté / trop court. Contrastées et distinctes pour les daltoniens.
    val BarGood get() = pick(0xFF1F8A5B, 0xFF46A880)
    val BarMid get() = pick(0xFF3F74B8, 0xFF5B8FE0)
    val BarLow get() = pick(0xFFC8552B, 0xFFDB6A42)

    /** Rend lisible, sur panneau clair, une couleur pastel venue du catalogue (événements, régions…). */
    fun readable(c: Color): Color = if (light && c.luminance() > 0.22f) lerp(c, Color(0xFF2C2010), 0.6f) else c

    fun stage(stage: SleepStage) = when (stage) {
        SleepStage.AWAKE -> Awake
        SleepStage.LIGHT -> Light
        SleepStage.DEEP -> Deep
    }
}

@Composable
private fun scheme(c: Palette): ColorScheme {
    val base = if (c.light) lightColorScheme() else darkColorScheme()
    return base.copy(
        primary = c.Lavender, onPrimary = c.OnAccent, secondary = c.Teal, onSecondary = c.OnAccent, tertiary = c.Gold,
        secondaryContainer = c.SurfaceHigh, onSecondaryContainer = c.Moon,
        background = c.Night, onBackground = c.Moon, surface = c.Surface, onSurface = c.Moon,
        surfaceVariant = c.SurfaceHigh, onSurfaceVariant = c.Muted,
        surfaceContainerLow = c.Surface, surfaceContainer = c.Surface, surfaceContainerHigh = c.Surface,
        surfaceContainerHighest = c.SurfaceHigh, outline = if (c.light) c.Line else c.Muted.copy(alpha = 0.7f), outlineVariant = c.tint(0.2f),
    )
}

/** Police écrite à la main (Grandstander, SIL OFL 1.1 — licenses/Grandstander-OFL.txt) pour toute l'app. */
val GameFont = FontFamily(
    Font(R.font.grandstander_500, FontWeight.Medium),
    Font(R.font.grandstander_600, FontWeight.SemiBold),
    Font(R.font.grandstander_700, FontWeight.Bold),
)

private val base = Typography()
private val typography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    displayMedium = base.displayMedium.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold),
    displaySmall = base.displaySmall.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold),
    headlineLarge = base.headlineLarge.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold),
    headlineMedium = base.headlineMedium.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold),
    headlineSmall = base.headlineSmall.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    titleSmall = base.titleSmall.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    // Le texte courant partage la même écriture : une seule main tient le carnet.
    bodyLarge = base.bodyLarge.copy(fontFamily = GameFont, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    bodyMedium = base.bodyMedium.copy(fontFamily = GameFont, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
    bodySmall = base.bodySmall.copy(fontFamily = GameFont, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp, lineHeight = 17.sp),
    labelLarge = base.labelLarge.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    labelMedium = base.labelMedium.copy(fontFamily = GameFont, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = GameFont, fontSize = 12.sp, letterSpacing = 0.3.sp, fontWeight = FontWeight.Medium),
)

/** [night] : impose la palette sombre (suivi de nuit, réveil). */
@Composable
fun SomniaTheme(night: Boolean = false, content: @Composable () -> Unit) {
    val c = if (night) NightColors else SomniaColors
    MaterialTheme(colorScheme = scheme(c), typography = typography) {
        // Surface racine : fixe la couleur de contenu par défaut. Sans elle, tout Text sans couleur
        // explicite était noir, donc illisible la nuit.
        Surface(modifier = Modifier.fillMaxSize(), color = c.Night, contentColor = c.Moon) {
            // Pas de grain la nuit : l'écran de suivi reste d'un noir pur.
            Box(if (night) Modifier.fillMaxSize() else Modifier.fillMaxSize().paperGrain()) {
                if (!night) DreamSky(Modifier.fillMaxSize())
                content()
            }
        }
    }
}
