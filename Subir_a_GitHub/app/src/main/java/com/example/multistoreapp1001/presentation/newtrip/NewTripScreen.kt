package com.example.multistoreapp1001.presentation.newtrip

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.example.multistoreapp1001.data.Trip
import com.example.multistoreapp1001.presentation.component.*

@Composable
fun NewTripScreen(trip: Trip?, onBack: () -> Unit, onSave: (Trip) -> Boolean, initialDestination: String = "") {
    var name by rememberSaveable { mutableStateOf(trip?.name.orEmpty()) }
    var destination by rememberSaveable { mutableStateOf(trip?.destination ?: initialDestination) }
    var start by rememberSaveable { mutableStateOf(trip?.start.orEmpty()) }
    var end by rememberSaveable { mutableStateOf(trip?.end.orEmpty()) }
    var budget by rememberSaveable { mutableStateOf(trip?.budget.orEmpty()) }
    var cover by rememberSaveable { mutableStateOf(trip?.cover.orEmpty()) }
    var importing by remember { mutableStateOf(false) }
    var saveError by rememberSaveable { mutableStateOf(false) }
    val amount = budget.trim().replace(',', '.')
    val invalidBudget = amount.isNotEmpty() && parseCents(amount) == null
    val invalidDates = start.isNotEmpty() && end.isNotEmpty() && end < start
    val valid = name.isNotBlank() && destination.isNotBlank() &&
        start.isNotEmpty() && end.isNotEmpty() && !invalidDates && !invalidBudget && !importing

    Page(if (trip == null) "Nuevo viaje" else "Editar viaje", onBack) {
        item { SectionTitle("¿Adónde vas?", "Las fechas definen la cuenta regresiva y los días de tu itinerario.") }
        item { PhotoPicker("Elegir portada", cover, { cover = it }, { importing = it }) }
        item {
            OutlinedTextField(name, { if (it.length <= 100) name = it }, Modifier.fillMaxWidth(),
                label = { Text("Nombre del viaje") }, singleLine = true)
        }
        item {
            OutlinedTextField(destination, { if (it.length <= 100) destination = it }, Modifier.fillMaxWidth(),
                label = { Text("Destino") }, singleLine = true)
        }
        item { DateField("Salida", start) { start = it } }
        item { DateField("Regreso", end, minimum = start) { end = it } }
        if (invalidDates) item { Text("El regreso debe ser igual o posterior a la salida.", color = MaterialTheme.colorScheme.error) }
        item {
            OutlinedTextField(budget, { if (it.length <= 12) budget = it }, Modifier.fillMaxWidth(),
                label = { Text("Presupuesto estimado (MXN, opcional)") },
                singleLine = true, isError = invalidBudget,
                supportingText = { if (invalidBudget) Text("Ingresa un monto de hasta dos decimales.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
        item {
            Button(
                onClick = {
                    val updated = trip?.copy(name = name.trim(), destination = destination.trim(),
                        start = start, end = end, budget = amount, cover = cover,
                        completed = trip.completed && start == trip.start && end == trip.end)
                        ?: Trip(name = name.trim(), destination = destination.trim(),
                            start = start, end = end, budget = amount, cover = cover)
                    saveError = !onSave(updated)
                },
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Guardar viaje") }
        }
        if (saveError) item { Text("No se pudo guardar. Inténtalo de nuevo.", color = MaterialTheme.colorScheme.error) }
    }
}

