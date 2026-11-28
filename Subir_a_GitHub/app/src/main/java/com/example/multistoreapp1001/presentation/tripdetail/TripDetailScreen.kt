package com.example.multistoreapp1001.presentation.tripdetail

import android.app.TimePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.multistoreapp1001.data.Activity
import com.example.multistoreapp1001.data.Trip
import com.example.multistoreapp1001.data.today
import com.example.multistoreapp1001.data.isFinished
import com.example.multistoreapp1001.presentation.component.*
import com.example.multistoreapp1001.social.publicationDay
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TripDetailScreen(
    trip: Trip,
    onBack: () -> Unit,
    onDiary: () -> Unit,
    onExpenses: () -> Unit,
    onPacking: () -> Unit,
    onActivity: (String) -> Unit,
    onEdit: () -> Unit,
    onPublish: () -> Unit,
    onFinish: () -> Boolean,
    onSave: (Trip) -> Boolean,
    onDelete: () -> Boolean,
) {
    var deletingTrip by rememberSaveable { mutableStateOf(false) }
    var deletingActivity by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf(false) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    var finishDialog by rememberSaveable { mutableStateOf(false) }
    var currentDay by remember { mutableStateOf(publicationDay()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentDay = publicationDay()
            kotlinx.coroutines.delay(30_000)
        }
    }
    val finished = trip.isFinished(currentDay)
    val completed = trip.activities.count { it.done }
    val grouped = trip.activities.sortedWith(compareBy<Activity> { it.day.ifBlank { "9999" } }
        .thenBy { it.time.ifBlank { "99:99" } }).groupBy { it.day }

    Page("Detalle del viaje", onBack, topActions = {
        if (finished) TextButton(onClick = { sharing = true }) { Text("Compartir") }
    }) {
        item {
            Banner(trip.destination, trip.name,
                "${displayDate(trip.start)} — ${displayDate(trip.end)} · ${budgetLabel(trip.budget)}", trip.cover)
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDiary) { Text("Bitácora · ${trip.entries.size}") }
                FilledTonalButton(onClick = onExpenses) { Text("Gastos") }
                FilledTonalButton(onClick = onPacking) { Text("Equipaje") }
            }
        }
        item {
            if (finished) {
                OutlinedButton(onClick = onPublish, modifier = Modifier.fillMaxWidth()) { Text("Publicar viaje en mi perfil") }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PLAN PRIVADO", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary)
                    if (trip.start <= currentDay) {
                        Button(onClick = { finishDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Marcar como terminado")
                        }
                        Text("Cuando regreses, cierra el viaje y decide si quieres publicarlo.",
                            style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Podrás terminar este viaje a partir de su fecha de salida.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            SectionTitle("Itinerario", "$completed de ${trip.activities.size} actividades realizadas")
            if (trip.activities.isNotEmpty()) LinearProgressIndicator(
                progress = { completed.toFloat() / trip.activities.size },
                modifier = Modifier.fillMaxWidth().padding(top = 9.dp),
            )
        }
        if (error) item { Text("No se pudo guardar el cambio.", color = MaterialTheme.colorScheme.error) }
        if (trip.activities.isEmpty()) item { Text("Agrega un plan y ordénalo por día y hora.") }
        grouped.forEach { (day, activities) ->
            item(key = "day-$day") {
                Text(when (day) {
                    "" -> "Por programar"
                    today() -> "Hoy · ${displayDate(day)}"
                    else -> displayDate(day)
                }, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            }
            items(activities, key = { it.id }) { activity ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = activity.done, onCheckedChange = { done ->
                                error = !onSave(trip.copy(activities = trip.activities.map {
                                    if (it.id == activity.id) it.copy(done = done) else it
                                }))
                            })
                            Column(Modifier.weight(1f)) {
                                if (activity.time.isNotBlank()) Text(activity.time, style = MaterialTheme.typography.labelMedium)
                                Text(activity.title, style = MaterialTheme.typography.titleMedium,
                                    textDecoration = if (activity.done) TextDecoration.LineThrough else null)
                            }
                        }
                        Row {
                            TextButton(onClick = { onActivity(activity.id) }) { Text("Editar") }
                            TextButton(onClick = { deletingActivity = activity.id }) { Text("Eliminar") }
                        }
                    }
                }
            }
        }
        item {
            OutlinedButton(onClick = { onActivity("new") }, modifier = Modifier.fillMaxWidth()) {
                Text("Agregar actividad")
            }
        }
        item { HorizontalDivider() }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onEdit) { Text("Editar viaje") }
                TextButton(onClick = { deletingTrip = true }) { Text("Eliminar viaje", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
    if (finishDialog) AlertDialog(
        onDismissRequest = { finishDialog = false },
        title = { Text("¿Ya regresaste de tu viaje?") },
        text = { Text("El viaje quedará terminado. Si el regreso estaba planeado para después de hoy, se guardará la fecha de hoy. Luego podrás revisar y publicar un resumen.") },
        confirmButton = { TextButton(onClick = {
            finishDialog = false
            error = !onFinish()
        }) { Text("Sí, terminar viaje") } },
        dismissButton = { TextButton(onClick = { finishDialog = false }) { Text("Seguir planeando") } },
    )
    if (sharing && finished) ShareTripDialog(trip, onDismiss = { sharing = false })
    if (deletingTrip) ConfirmDelete("¿Eliminar este viaje?", "Se eliminarán también sus planes, gastos, equipaje y recuerdos.",
        onDismiss = { deletingTrip = false }, onDelete = { deletingTrip = false; error = !onDelete() })
    deletingActivity?.let { id ->
        ConfirmDelete("¿Eliminar esta actividad?", "Se quitará del itinerario.",
            onDismiss = { deletingActivity = null }, onDelete = {
                deletingActivity = null
                error = !onSave(trip.copy(activities = trip.activities.filterNot { it.id == id }))
            })
    }
}

@Composable
fun ActivityEditor(trip: Trip, activity: Activity?, onBack: () -> Unit, onSave: (Activity) -> Boolean) {
    var title by rememberSaveable { mutableStateOf(activity?.title.orEmpty()) }
    var day by rememberSaveable { mutableStateOf(activity?.day ?: today().coerceIn(trip.start, trip.end)) }
    var time by rememberSaveable { mutableStateOf(activity?.time.orEmpty()) }
    var error by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val dialogTheme = platformDialogTheme()
    Page(if (activity == null) "Nueva actividad" else "Editar actividad", onBack) {
        item { SectionTitle("Añade un plan", trip.name) }
        item { OutlinedTextField(title, { if (it.length <= 120) title = it }, Modifier.fillMaxWidth(),
            label = { Text("¿Qué quieres hacer?") }, singleLine = true) }
        item { DateField("Día", day, trip.start, trip.end) { day = it } }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    TimePickerDialog(context, dialogTheme, { _, hour, minute ->
                        time = String.format(Locale.ROOT, "%02d:%02d", hour, minute)
                    }, time.substringBefore(':').toIntOrNull() ?: 9,
                        time.substringAfter(':').toIntOrNull() ?: 0, true).show()
                }) { Text(if (time.isEmpty()) "Hora opcional" else time) }
                if (time.isNotBlank()) TextButton(onClick = { time = "" }) { Text("Quitar hora") }
            }
        }
        item {
            Button(enabled = title.isNotBlank() && day in trip.start..trip.end, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val updated = activity?.copy(title = title.trim(), day = day, time = time)
                        ?: Activity(title = title.trim(), day = day, time = time)
                    error = !onSave(updated)
                }) { Text("Guardar actividad") }
        }
        if (error) item { Text("No se pudo guardar la actividad.", color = MaterialTheme.colorScheme.error) }
    }
}



