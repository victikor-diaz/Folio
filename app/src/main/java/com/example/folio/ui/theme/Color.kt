package com.example.folio.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Los tres diseños de marca, elegibles en Ajustes. */
enum class AppDesign(val title: String, val tagline: String) {
    PAPEL("Papel y hoja", "Fondo papel, tinta y verde hoja"),
    AMBAR("Ámbar", "Cálida, redondeada y motivadora"),
    NOCHE("Noche", "Oscura, con turquesa brillante"),
}

/** Tokens propios de Folio que Material 3 no cubre. */
@Immutable
data class FolioPalette(
    val design: AppDesign,
    /** Escala del grid de actividad, de vacío (0) a máximo (4). */
    val heat: List<Color>,
    val ink: Color,
    val muted: Color,
    val card: Color,
    val border: Color,
    /** Fondo suave de chips y estados seleccionados. */
    val soft: Color,
    val onSoft: Color,
    /** Color fuerte para el día de hoy y el botón principal. */
    val strong: Color,
    val onStrong: Color,
    val isDark: Boolean,
    val radius: Dp,
    /** Logo: fondo del recuadro y las dos piezas del símbolo (trasera y delantera). */
    val logoTile: Color,
    val logoBack: Color,
    val logoFront: Color,
)

// Tonos fijos y bien separados (morado, azul, rojo, verde) para que no se confundan
// en el calendario, sea cual sea el diseño elegido.
val BirthdayColor = Color(0xFF9333EA)
val EventColor = Color(0xFF2563EB)
val ExamColor = Color(0xFFDC2626)
val TaskColor = Color(0xFF16A34A)

/** Aviso de clases que se cruzan en el horario. */
val ClashColor = Color(0xFFD97706)

fun paletteFor(design: AppDesign): FolioPalette = when (design) {
    AppDesign.PAPEL -> FolioPalette(
        design = design,
        heat = listOf(Color(0xFFEBEAE4), Color(0xFFB7DFC4), Color(0xFF6CC08D), Color(0xFF2E9A5E), Color(0xFF17663D)),
        ink = Color(0xFF1B1B1F),
        muted = Color(0xFF5C5F66),
        card = Color(0xFFFFFFFF),
        border = Color(0xFFE6E4DD),
        soft = Color(0xFFE3F1E7),
        onSoft = Color(0xFF17663D),
        strong = Color(0xFF1B1B1F),
        onStrong = Color(0xFFFFFFFF),
        isDark = false,
        radius = 16.dp,
        logoTile = Color(0xFFF7F6F1),
        logoBack = Color(0xFF076633),
        logoFront = Color(0xFF0B8E36),
    )

    AppDesign.AMBAR -> FolioPalette(
        design = design,
        heat = listOf(Color(0xFFF3E9D8), Color(0xFFFCD9A0), Color(0xFFF7B04A), Color(0xFFE07B12), Color(0xFF9A4A06)),
        ink = Color(0xFF2A1E10),
        muted = Color(0xFF6B5A45),
        card = Color(0xFFFFFFFF),
        border = Color(0xFFF0DFC4),
        soft = Color(0xFFFDEBD0),
        onSoft = Color(0xFF9A4A06),
        strong = Color(0xFFB45309),
        onStrong = Color(0xFFFFFFFF),
        isDark = false,
        radius = 22.dp,
        logoTile = Color(0xFFFDEBD0),
        logoBack = Color(0xFF9A4A06),
        logoFront = Color(0xFFE07B12),
    )

    AppDesign.NOCHE -> FolioPalette(
        design = design,
        heat = listOf(Color(0xFF20242C), Color(0xFF134E48), Color(0xFF0F7C70), Color(0xFF14B8A6), Color(0xFF5EEAD4)),
        ink = Color(0xFFECEEF2),
        muted = Color(0xFF9AA1AD),
        card = Color(0xFF171A21),
        border = Color(0xFF23262E),
        soft = Color(0xFF0F2E2B),
        onSoft = Color(0xFF5EEAD4),
        strong = Color(0xFF5EEAD4),
        onStrong = Color(0xFF062B26),
        isDark = true,
        radius = 16.dp,
        logoTile = Color(0xFF062B26),
        logoBack = Color(0xFF0F7C70),
        logoFront = Color(0xFF5EEAD4),
    )
}

fun colorSchemeFor(design: AppDesign): ColorScheme = when (design) {
    AppDesign.PAPEL -> lightColorScheme(
        primary = Color(0xFF1F7A4D),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE3F1E7),
        onPrimaryContainer = Color(0xFF0F4D2E),
        secondary = Color(0xFF1B1B1F),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE3F1E7),
        onSecondaryContainer = Color(0xFF17663D),
        background = Color(0xFFF7F6F2),
        onBackground = Color(0xFF1B1B1F),
        surface = Color(0xFFF7F6F2),
        onSurface = Color(0xFF1B1B1F),
        surfaceVariant = Color(0xFFEDEBE4),
        onSurfaceVariant = Color(0xFF5C5F66),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color(0xFFFBFAF7),
        surfaceContainerHighest = Color(0xFFF1EFE9),
        outline = Color(0xFFA8A69E),
        outlineVariant = Color(0xFFE6E4DD),
    )

    AppDesign.AMBAR -> lightColorScheme(
        primary = Color(0xFFB45309),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFFDEBD0),
        onPrimaryContainer = Color(0xFF7A3A04),
        secondary = Color(0xFFB45309),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFDEBD0),
        onSecondaryContainer = Color(0xFF9A4A06),
        background = Color(0xFFFFF8EC),
        onBackground = Color(0xFF2A1E10),
        surface = Color(0xFFFFF8EC),
        onSurface = Color(0xFF2A1E10),
        surfaceVariant = Color(0xFFF6EBD9),
        onSurfaceVariant = Color(0xFF6B5A45),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        surfaceContainer = Color.White,
        surfaceContainerHigh = Color(0xFFFFFCF6),
        surfaceContainerHighest = Color(0xFFF8EEDD),
        outline = Color(0xFFB8A588),
        outlineVariant = Color(0xFFF0DFC4),
    )

    AppDesign.NOCHE -> darkColorScheme(
        primary = Color(0xFF5EEAD4),
        onPrimary = Color(0xFF062B26),
        primaryContainer = Color(0xFF0F2E2B),
        onPrimaryContainer = Color(0xFF5EEAD4),
        secondary = Color(0xFF5EEAD4),
        onSecondary = Color(0xFF062B26),
        secondaryContainer = Color(0xFF0F2E2B),
        onSecondaryContainer = Color(0xFF5EEAD4),
        background = Color(0xFF0E1014),
        onBackground = Color(0xFFECEEF2),
        surface = Color(0xFF0E1014),
        onSurface = Color(0xFFECEEF2),
        surfaceVariant = Color(0xFF20242C),
        onSurfaceVariant = Color(0xFF9AA1AD),
        surfaceContainerLowest = Color(0xFF0B0D10),
        surfaceContainerLow = Color(0xFF171A21),
        surfaceContainer = Color(0xFF171A21),
        surfaceContainerHigh = Color(0xFF1C2028),
        surfaceContainerHighest = Color(0xFF232731),
        outline = Color(0xFF5A606C),
        outlineVariant = Color(0xFF23262E),
    )
}
