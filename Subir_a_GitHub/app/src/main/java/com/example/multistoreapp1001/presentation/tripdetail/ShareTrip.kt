package com.example.multistoreapp1001.presentation.tripdetail

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.multistoreapp1001.data.Entry
import com.example.multistoreapp1001.data.Trip
import com.example.multistoreapp1001.presentation.component.displayDate
import com.example.multistoreapp1001.presentation.component.photoBitmap
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ShareTripDialog(trip: Trip, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ids by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }

    AlertDialog(onDismissRequest = { if (!busy) onDismiss() }, title = { Text("Compartir resumen") },
        text = {
            Column(Modifier.heightIn(max = 340.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("La tarjeta incluye el destino, las fechas y el avance. Elige hasta tres recuerdos para mostrar sus títulos.")
                trip.entries.forEach { entry ->
                    val selected = entry.id in ids
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(selected, onCheckedChange = {
                            ids = if (it) ArrayList(ids + entry.id) else ArrayList(ids - entry.id)
                        }, enabled = !busy && (selected || ids.size < 3))
                        Text(entry.title, modifier = Modifier.weight(1f))
                    }
                }
                if (error) Text("No se pudo preparar la tarjeta.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                busy = true
                error = false
                scope.launch {
                    try {
                        val uri = withContext(Dispatchers.IO) {
                            makeCard(context, trip, ids.mapNotNull { id -> trip.entries.find { it.id == id } })
                        }
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "image/png"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            clipData = ClipData.newUri(context.contentResolver, "Resumen del viaje", uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(share, "Compartir viaje"))
                        onDismiss()
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        error = true
                    } finally {
                        busy = false
                    }
                }
            }) { Text(if (busy) "Preparando…" else "Compartir imagen") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancelar") } },
    )
}

private fun makeCard(context: Context, trip: Trip, entries: List<Entry>): Uri {
    val width = 1080
    val height = 1140
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    try {
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(),
            intArrayOf(0xFF103D3D.toInt(), 0xFF197C68.toInt()), null, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        paint.shader = null
        val photoId = trip.cover.ifBlank { entries.firstOrNull { it.photo.isNotBlank() }?.photo.orEmpty() }
        val cover = photoBitmap(context, photoId)
        if (cover != null) {
            val cropWidth = minOf(cover.width, cover.height * 2)
            val cropHeight = minOf(cover.height, cover.width / 2).coerceAtLeast(1)
            val left = (cover.width - cropWidth) / 2
            val top = (cover.height - cropHeight) / 2
            canvas.drawBitmap(cover, Rect(left, top, left + cropWidth, top + cropHeight),
                RectF(0f, 0f, 1080f, 530f), paint)
            cover.recycle()
            paint.shader = LinearGradient(0f, 0f, 0f, 540f,
                intArrayOf(0xA2214A42.toInt(), 0xFF12483F.toInt()), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, 1080f, 540f, paint)
            paint.shader = null
        } else {
            paint.color = 0xFFFFD487.toInt()
            canvas.drawCircle(860f, 178f, 103f, paint)
            paint.color = 0x4DC1F6D4
            canvas.drawOval(RectF(525f, 285f, 1220f, 490f), paint)
        }

        val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
        fun line(value: String, baseline: Float, size: Float, color: Int, bold: Boolean = false) {
            text.textSize = size
            text.color = color
            text.typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            canvas.drawText(TextUtils.ellipsize(value.replace('\n', ' '), text, 940f, TextUtils.TruncateAt.END)
                .toString(), 70f, baseline, text)
        }
        line("MI BITÁCORA  /  POSTAL DEL VIAJE", 104f, 34f, 0xFFFFE1A1.toInt(), true)
        line(trip.destination, 413f, 76f, Color.WHITE, true)
        line(trip.name, 494f, 47f, 0xFFE3F5ED.toInt(), true)
        line("${displayDate(trip.start)}  —  ${displayDate(trip.end)}", 594f, 42f, Color.WHITE)
        line("${trip.activities.count { it.done }}/${trip.activities.size} actividades  ·  ${trip.entries.size} recuerdos",
            671f, 37f, 0xFFE3F5ED.toInt())
        if (entries.isNotEmpty()) {
            line("MOMENTOS ELEGIDOS", 780f, 31f, 0xFFFFE1A1.toInt(), true)
            entries.forEachIndexed { index, entry -> line("•  ${entry.title}", 856f + 69f * index, 39f, Color.WHITE) }
        }
        val directory = File(context.cacheDir, "trip_cards").apply { mkdirs() }
        directory.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000L }
            ?.forEach { it.delete() }
        val output = File(directory, "${UUID.randomUUID()}.png")
        output.outputStream().use {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) throw IOException("Card write failed")
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.shared", output)
    } finally {
        bitmap.recycle()
    }
}

