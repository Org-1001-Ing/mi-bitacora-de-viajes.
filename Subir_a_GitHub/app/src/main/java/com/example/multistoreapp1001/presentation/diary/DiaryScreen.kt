package com.example.multistoreapp1001.presentation.diary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.multistoreapp1001.data.Entry
import com.example.multistoreapp1001.data.Trip
import com.example.multistoreapp1001.data.dayOf
import com.example.multistoreapp1001.data.today
import com.example.multistoreapp1001.presentation.component.*

@Composable
fun DiaryScreen(trip: Trip, onBack: () -> Unit, onNewEntry: () -> Unit,
    onEditEntry: (String) -> Unit, onSave: (Trip) -> Boolean) {
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf(false) }
    val groups = trip.entries.sortedWith(compareByDescending<Entry> { it.day.ifBlank { dayOf(it.createdAt) } }
        .thenByDescending { it.createdAt }).groupBy { it.day.ifBlank { dayOf(it.createdAt) } }

    Page("Bitácora", onBack, action = {
        ExtendedFloatingActionButton(onClick = onNewEntry,
            icon = { Icon(Icons.Default.Add, null) }, text = { Text("Nuevo recuerdo") })
    }) {
        item { Banner("DIARIO DEL VIAJE", trip.name, "${trip.entries.size} recuerdos · ${trip.destination}", trip.cover) }
        item { SectionTitle("Línea del tiempo", "Momentos y fotos ordenados por día.") }
        if (error) item { Text("No se pudo eliminar el recuerdo.", color = MaterialTheme.colorScheme.error) }
        if (groups.isEmpty()) item { Text("Escribe tu primer recuerdo. Puedes añadir una foto de ese día.") }
        groups.forEach { (date, entries) ->
            item(key = "date-$date") {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                    Text(displayDate(date), style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            items(entries, key = { it.id }) { entry ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    if (entry.photo.isNotBlank()) LocalPhoto(entry.photo,
                        Modifier.fillMaxWidth().height(196.dp), "Foto de ${entry.title}")
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(entry.title, style = MaterialTheme.typography.titleLarge)
                        Text(entry.text)
                        Row {
                            TextButton(onClick = { onEditEntry(entry.id) }) { Text("Editar") }
                            TextButton(onClick = { deleting = entry.id }) { Text("Eliminar") }
                        }
                    }
                }
            }
        }
    }

    deleting?.let { id ->
        ConfirmDelete("¿Eliminar este recuerdo?", "Se quitará de la línea del tiempo.",
            onDismiss = { deleting = null }, onDelete = {
                deleting = null
                error = !onSave(trip.copy(entries = trip.entries.filterNot { it.id == id }))
            })
    }
}

@Composable
fun EntryEditor(trip: Trip, entry: Entry?, onBack: () -> Unit, onSave: (Entry) -> Boolean) {
    var title by rememberSaveable { mutableStateOf(entry?.title.orEmpty()) }
    var body by rememberSaveable { mutableStateOf(entry?.text.orEmpty()) }
    var day by rememberSaveable {
        mutableStateOf(if (entry == null) today().coerceIn(trip.start, trip.end)
            else entry.day.ifBlank { dayOf(entry.createdAt) })
    }
    var photo by rememberSaveable { mutableStateOf(entry?.photo.orEmpty()) }
    var importing by remember { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf(false) }
    Page(if (entry == null) "Nuevo recuerdo" else "Editar recuerdo", onBack) {
        item { SectionTitle("¿Qué quieres recordar?", trip.name) }
        item { DateField("Fecha del recuerdo", day) { day = it } }
        item {
            OutlinedTextField(title, { if (it.length <= 120) title = it }, Modifier.fillMaxWidth(),
                label = { Text("Título") }, singleLine = true)
        }
        item {
            OutlinedTextField(body, { if (it.length <= 5000) body = it }, Modifier.fillMaxWidth(),
                label = { Text("Tu recuerdo") }, minLines = 5, maxLines = 12)
        }
        item { PhotoPicker("Adjuntar foto", photo, { photo = it }, { importing = it }) }
        item {
            Button(enabled = title.isNotBlank() && body.isNotBlank() && !importing,
                modifier = Modifier.fillMaxWidth(), onClick = {
                    val updated = entry?.copy(title = title.trim(), text = body.trim(), day = day, photo = photo)
                        ?: Entry(title = title.trim(), text = body.trim(), day = day, photo = photo)
                    error = !onSave(updated)
                }) { Text("Guardar recuerdo") }
        }
        if (error) item { Text("No se pudo guardar el recuerdo.", color = MaterialTheme.colorScheme.error) }
    }
}
