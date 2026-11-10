package com.example.folio.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.folio.util.rememberPhoto
import com.example.folio.ui.theme.Folio

@Composable
fun FolioCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val palette = Folio.colors
    val shape = RoundedCornerShape(palette.radius)
    val border = if (palette.isDark) BorderStroke(1.dp, palette.border) else null
    val inner: @Composable () -> Unit = { Column(Modifier.padding(16.dp), content = content) }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = palette.card, border = border, content = inner)
    } else {
        Surface(modifier = modifier, shape = shape, color = palette.card, border = border, content = inner)
    }
}

/** Cuadro con iniciales en el color del proyecto. */
@Composable
fun ProjectBadge(name: String, color: Color, size: Dp = 36.dp, photo: String? = null) {
    // En tamaño mini solo cabe una letra.
    val small = size < 24.dp
    val initials = name.split(" ", "/").filter { it.isNotBlank() }.take(if (small) 1 else 2)
        .joinToString("") { it.take(1).uppercase() }
    val image = rememberPhoto(photo)
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.3f)).background(color),
        contentAlignment = Alignment.Center,
    ) {
        if (image != null) {
            Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize())
            return@Box
        }
        Text(
            initials,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * if (small) 0.6f else 0.36f).sp,
            lineHeight = (size.value * if (small) 0.6f else 0.36f).sp,
        )
    }
}

/** Casilla de 28 dp con área táctil de 44 dp. */
@Composable
fun CheckToggle(checked: Boolean, color: Color, label: String, onClick: () -> Unit) {
    val palette = Folio.colors
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics {
                contentDescription = label
                stateDescription = if (checked) "Hecho" else "Pendiente"
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(palette.radius / 2))
                .background(if (checked) color else Color.Transparent)
                .border(2.dp, if (checked) color else palette.muted.copy(alpha = 0.55f), RoundedCornerShape(palette.radius / 2)),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun IconDot(icon: ImageVector, color: Color, size: Dp = 36.dp) {
    Box(
        Modifier.size(size).clip(CircleShape).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(size * 0.55f))
    }
}

/** Fila genérica de agenda: casilla o icono, título, detalle y etiqueta. */
@Composable
fun AgendaRow(
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    done: Boolean = false,
    tag: String? = null,
    tagColor: Color? = null,
    leading: @Composable () -> Unit,
    onClick: (() -> Unit)? = null,
    /** Foto del proyecto, como miniatura al final de la fila. */
    photo: String? = null,
) {
    val palette = Folio.colors
    FolioCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.padding(start = 0.dp)) { leading() }
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                    color = if (done) palette.muted else palette.ink,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = palette.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (tag != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    tag,
                    style = MaterialTheme.typography.labelMedium,
                    color = tagColor ?: palette.onSoft,
                    modifier = Modifier
                        .clip(RoundedCornerShape(palette.radius / 2))
                        .background((tagColor ?: palette.onSoft).copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            rememberPhoto(photo)?.let {
                Spacer(Modifier.width(10.dp))
                Image(
                    it, contentDescription = null, contentScale = ContentScale.Crop,
                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(palette.radius / 2)),
                )
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    val palette = Folio.colors
    Row(modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(text, style = MaterialTheme.typography.titleMedium, color = palette.ink, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.bodySmall, color = palette.muted)
    }
}

@Composable
fun ScreenHeader(title: String, subtitle: String? = null, trailing: @Composable (() -> Unit)? = null) {
    val palette = Folio.colors
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = palette.muted)
            Text(title, style = MaterialTheme.typography.headlineMedium, color = palette.ink)
        }
        trailing?.invoke()
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, text: String, modifier: Modifier = Modifier) {
    val palette = Folio.colors
    Column(
        modifier.fillMaxWidth().padding(vertical = 24.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        IconDot(icon, palette.onSoft, 56.dp)
        Text(title, style = MaterialTheme.typography.titleMedium, color = palette.ink)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = palette.muted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
