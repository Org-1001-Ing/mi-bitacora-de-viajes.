package com.example.multistoreapp1001.presentation.component

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.multistoreapp1001.data.photoFile
import com.example.multistoreapp1001.data.toCalendar
import com.example.multistoreapp1001.ui.theme.LocalTravelDark
import java.io.IOException
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Page(
    title: String,
    onBack: (() -> Unit)? = null,
    action: @Composable () -> Unit = {},
    topActions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    BookMark(Modifier.size(28.dp))
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent), navigationIcon = {
                if (onBack != null) IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Volver")
                }
            }, actions = topActions)
        },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = bottomBar,
        floatingActionButton = action,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(
                MaterialTheme.colorScheme.surfaceContainerLow,
                MaterialTheme.colorScheme.background))).padding(padding).imePadding(),
            contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 18.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
fun BookMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val colors = listOf(Color(0xFF37C9F4), Color(0xFF9478FF))
        val brush = Brush.linearGradient(colors)
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx(),
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
            join = androidx.compose.ui.graphics.StrokeJoin.Round)
        val path = Path().apply {
            moveTo(size.width * .5f, size.height * .22f)
            cubicTo(size.width * .39f, size.height * .06f, size.width * .12f, size.height * .08f,
                size.width * .08f, size.height * .16f)
            lineTo(size.width * .08f, size.height * .83f)
            quadraticTo(size.width * .33f, size.height * .78f, size.width * .5f, size.height * .93f)
            quadraticTo(size.width * .68f, size.height * .78f, size.width * .92f, size.height * .83f)
            lineTo(size.width * .92f, size.height * .16f)
            cubicTo(size.width * .86f, size.height * .08f, size.width * .61f, size.height * .06f,
                size.width * .5f, size.height * .22f)
            lineTo(size.width * .5f, size.height * .93f)
        }
        drawPath(path, brush, style = stroke)
    }
}

@Composable
fun Banner(label: String, title: String, subtitle: String, cover: String = "") {
    val hasPhoto = cover.isNotEmpty()
    val ink = if (hasPhoto) Color.White else MaterialTheme.colorScheme.onSurface
    val quiet = if (hasPhoto) Color(0xFFE4EBFF) else MaterialTheme.colorScheme.onSurfaceVariant
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(26.dp))
        .clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(
            listOf(colors.tertiaryContainer, colors.secondaryContainer)))) {
        if (hasPhoto) {
            LocalPhoto(cover, Modifier.matchParentSize(), null)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                listOf(Color(0x44111C42), Color(0xE6172148)))))
        } else {
            Canvas(Modifier.matchParentSize()) {
                drawCircle(Color(0x229781FF), size.height * .65f,
                    Offset(size.width * .91f, size.height * .18f))
                drawCircle(Color(0x4452DBFF), size.height * .35f,
                    Offset(size.width * .9f, size.height * .18f))
            }
        }
        Column(Modifier.padding(22.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall,
                color = if (hasPhoto) Color(0xFFB1F0FF) else colors.primary,
                fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold, color = ink)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = quiet)
        }
    }
}

@Composable
fun ConfirmDelete(title: String, description: String, onDismiss: () -> Unit, onDelete: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(description) },
        confirmButton = { TextButton(onClick = onDelete) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

@Composable
fun SectionTitle(label: String, detail: String = "") {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(label, style = MaterialTheme.typography.titleLarge)
        if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun DateField(label: String, value: String, minimum: String = "", maximum: String = "",
    onChange: (String) -> Unit) {
    val context = LocalContext.current
    val dialogTheme = platformDialogTheme()
    OutlinedButton(
        onClick = {
            val candidate = when {
                value.isNotEmpty() -> value
                minimum.isNotEmpty() -> minimum
                maximum.isNotEmpty() -> maximum
                else -> ""
            }
            val initial = (if (minimum.isNotEmpty() && candidate < minimum) minimum
                else if (maximum.isNotEmpty() && candidate > maximum) maximum else candidate).toCalendar()
            DatePickerDialog(context, dialogTheme, { _, year, month, day ->
                onChange(String.format(Locale.ROOT, "%04d-%02d-%02d", year, month + 1, day))
            }, initial.get(Calendar.YEAR), initial.get(Calendar.MONTH), initial.get(Calendar.DAY_OF_MONTH))
                .apply {
                    if (minimum.isNotEmpty()) datePicker.minDate = minimum.toCalendar().timeInMillis
                    if (maximum.isNotEmpty()) datePicker.maxDate = maximum.toCalendar().timeInMillis
                }.show()
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (value.isEmpty()) "Elegir fecha · $label" else "$label · ${displayDate(value)}")
    }
}

@Composable
fun platformDialogTheme(): Int = if (LocalTravelDark.current) android.R.style.Theme_Material_Dialog_Alert
    else android.R.style.Theme_Material_Light_Dialog_Alert

fun displayDate(iso: String): String = iso.split("-").reversed().joinToString("/")
fun money(cents: Long): String = NumberFormat.getCurrencyInstance(Locale.forLanguageTag("es-MX"))
    .format(BigDecimal.valueOf(cents, 2)) + " MXN"
fun parseCents(value: String): Long? {
    val normalized = value.trim().replace(',', '.')
    if (!Regex("[0-9]{1,9}([.][0-9]{1,2})?").matches(normalized)) return null
    return normalized.toBigDecimal().movePointRight(2).longValueExact()
}
fun budgetLabel(value: String) = parseCents(value)?.let(::money) ?: "Sin presupuesto"

fun openExternal(context: Context, uri: Uri) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
    } catch (_: android.content.ActivityNotFoundException) {
        Toast.makeText(context, "No hay una aplicación para abrir el enlace.", Toast.LENGTH_LONG).show()
    }
}

fun openMap(context: Context, query: String) {
    val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(query)}"))
    try {
        context.startActivity(geo)
    } catch (_: android.content.ActivityNotFoundException) {
        openExternal(context, Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(query)}"))
    }
}

fun photoBitmap(context: Context, id: String): Bitmap? = runCatching {
    if (id.isBlank()) null else BitmapFactory.decodeFile(photoFile(context, id).absolutePath)
}.getOrNull()

@Composable
fun LocalPhoto(id: String, modifier: Modifier = Modifier, description: String? = "Foto del viaje") {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, id) {
        value = withContext(Dispatchers.IO) { photoBitmap(context, id) }
    }
    bitmap?.let { Image(it.asImageBitmap(), description, modifier, contentScale = ContentScale.Crop) }
}

@Composable
fun PhotoPicker(label: String, photo: String, onPhoto: (String) -> Unit, onBusy: (Boolean) -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            busy = true
            onBusy(true)
            error = false
            try {
                val id = withContext(Dispatchers.IO) { importPhoto(context, uri) }
                onPhoto(id)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                error = true
            } finally {
                busy = false
                onBusy(false)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (photo.isNotBlank()) LocalPhoto(photo,
            Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(16.dp)), label)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { launcher.launch(arrayOf("image/*")) }, enabled = !busy) {
                Text(if (busy) "Importando…" else if (photo.isBlank()) label else "Cambiar foto")
            }
            if (photo.isNotBlank()) TextButton(onClick = { onPhoto("") }, enabled = !busy) { Text("Quitar") }
        }
        if (error) Text("No se pudo importar esa imagen.", color = MaterialTheme.colorScheme.error)
    }
}

private fun importPhoto(context: Context, uri: Uri): String {
    val resolver = context.contentResolver
    val bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
            val largest = maxOf(info.size.width, info.size.height)
            val sample = maxOf(1, (largest + 1599) / 1600)
            decoder.setTargetSampleSize(sample)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val largest = maxOf(bounds.outWidth, bounds.outHeight)
        var sample = 1
        while (largest / sample > 1600) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    } ?: throw IOException("Image unavailable")
    val id = UUID.randomUUID().toString()
    val output = photoFile(context, id)
    try {
        output.parentFile?.mkdirs()
        output.outputStream().use {
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 86, it)) throw IOException("Image write failed")
        }
    } catch (error: Exception) {
        output.delete()
        throw error
    } finally {
        bitmap.recycle()
    }
    return id
}


