package com.somnia.ui.theme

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
 * Deux ambiances : claire et ensoleillée la journée, crépusculaire à l'approche du coucher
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
    val Night get() = pick(0xFFCFE3FF, 0xFF1A1D45)
    val Surface get() = pick(0xFFFFFBF3, 0xFF282C60)
    val SurfaceHigh get() = pick(0xFFEFECFB, 0xFF353A75)
    val Panel get() = pick(0xFFFFFBF3, 0xFF262A5C)
    val PanelTop get() = pick(0xFFFFFFFF, 0xFF2F346C)
    val Dawn get() = pick(0xFFFFDDC2, 0xFF4B3A72)
    /** Creux (rails, jauges) et éléments inactifs. */
    val Well get() = pick(0x1F4A4380, 0x40000000)
    val Disabled get() = pick(0xFFC9C5DD, 0xFF4A5088)

    // Textes et accents (assez contrastés pour être lus sur les panneaux)
    val Moon get() = pick(0xFF3A3463, 0xFFF1F1FC)
    val Muted get() = pick(0xFF6C668E, 0xFFBCC1E4)
    val Lavender get() = pick(0xFF5A5FD0, 0xFFB6BEFF)
    val Teal get() = pick(0xFF0B8372, 0xFF86DDCE)
    val Gold get() = pick(0xFFA96400, 0xFFFFD98A)
    val Awake get() = pick(0xFFBF5227, 0xFFF7AC88)
    val Light get() = pick(0xFF6F83F2, 0xFF93A7FF)
    val Deep get() = pick(0xFF3D4BB8, 0xFF5C6BDD)

    /** Texte posé sur un aplat d'accent. */
    val OnAccent get() = pick(0xFFFFFFFF, 0xFF17193D)
    /** Encre fixe, pour les surfaces toujours claires (bulles, médailles). */
    val Ink = Color(0xFF241F4A)
    val GoldBright = Color(0xFFFFD98A)
    val LavenderBright = Color(0xFFC3C9FF)

    /** Voile discret : clair sur la nuit, encre sur le jour. */
    fun tint(alpha: Float): Color = if (light) Color(0xFF4A4380).copy(alpha = alpha * 0.8f) else Color.White.copy(alpha = alpha)

    /** Couleur vive des gros boutons : l'accent « texte » du mode clair serait trop sombre en aplat. */
    fun fill(accent: Color): Color = if (!light) accent else when (accent) {
        Gold -> Color(0xFFFFCF5C)
        Teal -> Color(0xFF6BD6C3)
        Lavender -> Color(0xFF7279EE)
        Awake -> Color(0xFFFF9F78)
        else -> accent
    }

    // Aplats de graphiques : mêmes teintes, plus vives que les textes en mode clair.
    val TealFill get() = fill(Teal)
    val GoldFill get() = fill(Gold)
    val AwakeFill get() = fill(Awake)

    // Barres de durée : bonne zone / à côté / trop court. Contrastées et distinctes pour les daltoniens.
    val BarGood get() = pick(0xFF1FA592, 0xFF2FAE9A)
    val BarMid get() = pick(0xFF6F83F2, 0xFF7D8FF5)
    val BarLow get() = pick(0xFFE5703F, 0xFFE07F52)

    /** Rend lisible, sur panneau clair, une couleur pastel venue du catalogue (événements, régions…). */
    fun readable(c: Color): Color = if (light && c.luminance() > 0.22f) lerp(c, Color(0xFF2B2450), 0.55f) else c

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
        surfaceContainerHighest = c.SurfaceHigh, outline = c.Muted.copy(alpha = 0.6f), outlineVariant = c.tint(0.2f),
    )
}

/** Police ronde et chaleureuse (Fredoka, SIL OFL 1.1 — licences/Fredoka-OFL.txt) pour les titres et chiffres. */
val GameFont = FontFamily(
    Font(R.font.fredoka_500, FontWeight.Medium),
    Font(R.font.fredoka_600, FontWeight.SemiBold),
    Font(R.font.fredoka_700, FontWeight.Bold),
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
    labelLarge = base.labelLarge.copy(fontFamily = GameFont, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    labelMedium = base.labelMedium.copy(fontFamily = GameFont, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontFamily = GameFont, fontSize = 12.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.Medium),
)

/** [night] : impose la palette sombre (suivi de nuit, réveil). */
@Composable
fun SomniaTheme(night: Boolean = false, content: @Composable () -> Unit) {
    val c = if (night) NightColors else SomniaColors
    MaterialTheme(colorScheme = scheme(c), typography = typography) {
        // Surface racine : fixe la couleur de contenu par défaut. Sans elle, tout Text sans couleur
        // explicite était noir, donc illisible la nuit.
        Surface(modifier = Modifier.fillMaxSize(), color = c.Night, contentColor = c.Moon) {
            Box(Modifier.fillMaxSize()) {
                if (!night) DreamSky(Modifier.fillMaxSize())
                content()
            }
        }
    }
}
