package com.example.folio.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf

val LocalFolio = staticCompositionLocalOf { paletteFor(AppDesign.PAPEL) }

object Folio {
    val colors: FolioPalette
        @Composable get() = LocalFolio.current
}

@Composable
fun FolioTheme(
    design: AppDesign = AppDesign.PAPEL,
    content: @Composable () -> Unit,
) {
    val palette = remember(design) { paletteFor(design) }
    val shapes = remember(design) {
        val r = palette.radius
        Shapes(
            extraSmall = RoundedCornerShape(r / 3),
            small = RoundedCornerShape(r / 2),
            medium = RoundedCornerShape(r * 3 / 4),
            large = RoundedCornerShape(r),
            extraLarge = RoundedCornerShape(r * 3 / 2),
        )
    }
    CompositionLocalProvider(LocalFolio provides palette) {
        MaterialTheme(
            colorScheme = remember(design) { colorSchemeFor(design) },
            typography = remember(design) { typographyFor(design) },
            shapes = shapes,
            content = content,
        )
    }
}
