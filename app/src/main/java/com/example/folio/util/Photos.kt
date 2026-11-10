package com.example.folio.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Fotos de proyecto: un JPEG cuadrado y pequeño guardado como texto Base64 dentro del propio
 * proyecto, así viaja con la sincronización y cabe en el intent de un aviso.
 */
private const val PHOTO_PX = 320
private const val PHOTO_QUALITY = 82

/** Lee la imagen elegida, la recorta al centro en cuadrado y la reduce. null si no se pudo leer. */
suspend fun encodePhoto(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val source = loadScaled(context, uri) ?: return@runCatching null
        val side = min(source.width, source.height)
        val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        val small = Bitmap.createScaledBitmap(square, PHOTO_PX, PHOTO_PX, true)
        val out = ByteArrayOutputStream()
        small.compress(Bitmap.CompressFormat.JPEG, PHOTO_QUALITY, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }.getOrNull()
}

private fun loadScaled(context: Context, uri: Uri): Bitmap? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        // ImageDecoder ya aplica la rotación EXIF de las fotos de la cámara.
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val shortSide = min(info.size.width, info.size.height)
            if (shortSide > PHOTO_PX * 2) {
                val k = shortSide / (PHOTO_PX * 2f)
                decoder.setTargetSize((info.size.width / k).toInt(), (info.size.height / k).toInt())
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    }
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (min(bounds.outWidth, bounds.outHeight) / (sample * 2) >= PHOTO_PX * 2) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = max(1, sample) }
    return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}

fun decodePhoto(photo: String?): Bitmap? {
    if (photo.isNullOrEmpty()) return null
    return runCatching {
        val bytes = Base64.decode(photo, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}

/** Fotos ya decodificadas: el calendario muestra la misma foto en muchos días. */
private val photoCache = object : android.util.LruCache<String, ImageBitmap>(24) {}

@Composable
fun rememberPhoto(photo: String?): ImageBitmap? = remember(photo) {
    if (photo.isNullOrEmpty()) return@remember null
    photoCache.get(photo) ?: decodePhoto(photo)?.asImageBitmap()?.also { photoCache.put(photo, it) }
}
