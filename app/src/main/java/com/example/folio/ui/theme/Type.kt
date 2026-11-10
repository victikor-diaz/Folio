package com.example.folio.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.example.folio.R

@OptIn(ExperimentalTextApi::class)
private fun variableFamily(res: Int) = FontFamily(
    listOf(400, 500, 600, 700, 800).map { w ->
        Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
    },
)

private val PlusJakarta = variableFamily(R.font.plus_jakarta_sans)
private val Nunito = variableFamily(R.font.nunito)
private val Manrope = variableFamily(R.font.manrope)

fun typographyFor(design: AppDesign): Typography {
    val family = when (design) {
        AppDesign.PAPEL -> PlusJakarta
        AppDesign.AMBAR -> Nunito
        AppDesign.NOCHE -> Manrope
    }
    // Nunito es más delgada a igual peso; se compensa un punto.
    val bump = if (design == AppDesign.AMBAR) 100 else 0
    fun TextStyle.w(weight: Int) = copy(fontFamily = family, fontWeight = FontWeight(weight + bump))
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.w(800),
        displayMedium = base.displayMedium.w(800),
        displaySmall = base.displaySmall.w(800),
        headlineLarge = base.headlineLarge.w(800),
        headlineMedium = base.headlineMedium.w(800),
        headlineSmall = base.headlineSmall.w(700),
        titleLarge = base.titleLarge.w(700),
        titleMedium = base.titleMedium.w(700),
        titleSmall = base.titleSmall.w(600),
        bodyLarge = base.bodyLarge.w(400),
        bodyMedium = base.bodyMedium.w(400),
        bodySmall = base.bodySmall.w(400),
        labelLarge = base.labelLarge.w(600),
        labelMedium = base.labelMedium.w(600),
        labelSmall = base.labelSmall.w(500),
    )
}
