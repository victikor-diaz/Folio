package com.example.folio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.folio.ui.theme.AppDesign
import com.example.folio.ui.theme.paletteFor

// Medidas del símbolo en píxeles del logo original (2340×1169), igual que res/drawable/folio_logo.xml.
private const val SymbolW = 2340f
private const val SymbolH = 1169f
private val SquareTopLeft = Offset(-304.1f, 590f)
private val SquareSize = Size(1874.2f, 1874.2f)
private val SquareCorner = CornerRadius(180f)

/** El símbolo de Folio en un recuadro redondeado, con los colores del diseño elegido. */
@Composable
fun FolioLogo(design: AppDesign, size: Dp = 40.dp, modifier: Modifier = Modifier) {
    val p = paletteFor(design)
    Box(
        modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.24f))
            .background(p.logoTile)
            .semantics { contentDescription = "Logo de Folio" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth(0.78f).aspectRatio(SymbolW / SymbolH)) {
            val s = this.size.width / SymbolW
            scale(s, s, pivot = Offset.Zero) {
                clipRect(0f, 0f, SymbolW, SymbolH) {
                    // La pieza trasera es la delantera reflejada sobre el eje central.
                    scale(-1f, 1f, pivot = Offset(SymbolW / 2, 0f)) { drawSquare(p.logoBack) }
                    drawSquare(p.logoFront)
                }
            }
        }
    }
}

private fun DrawScope.drawSquare(color: Color) =
    rotate(-22.5f, pivot = Offset.Zero) { drawRoundRect(color, SquareTopLeft, SquareSize, SquareCorner) }
