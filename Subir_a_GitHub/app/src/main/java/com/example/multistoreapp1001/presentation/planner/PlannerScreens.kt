package com.example.multistoreapp1001.presentation.planner

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.multistoreapp1001.data.Expense
import com.example.multistoreapp1001.data.PackingItem
import com.example.multistoreapp1001.data.Trip
import com.example.multistoreapp1001.presentation.component.*
import java.math.BigDecimal

private val categories = listOf("Comida", "Transporte", "Hospedaje", "Actividades", "Compras", "Otros")

@Composable
fun ExpensesScreen(trip: Trip, onBack: () -> Unit, onEdit: (String) -> Unit, onSave: (Trip) -> Boolean) {
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var error by rememberSaveable { mutableStateOf(false) }
    val budget = parseCents(trip.budget)
    val remaining = budget?.minus(trip.spentCents)
    Page("Gastos", onBack) {
        item {
            Banner("PRESUPUESTO DEL VIAJE", money(trip.spentCents), when {
                remaining == null -> "Total registrado · ${trip.name}"
                remaining < 0 -> "${money(-remaining)} por encima del presupuesto"
                else -> "${money(remaining)} disponibles de ${money(requireNotNull(budget))}"
            })
        }
        if (budget != null && budget > 0) item {
            LinearProgressIndicator(progress = { (trip.spentCents.toDouble() / budget).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth())
        }
        item { Button(onClick = { onEdit("new") }, modifier = Modifier.fillMaxWidth()) { Text("Registrar gasto") } }
        if (error) item { Text("No se pudo eliminar el gasto.", color = MaterialTheme.colorScheme.error) }
        if (trip.expenses.isEmpty()) item { Text("Aún no hay gastos. Registra el primero para ver el total.") }
        if (trip.expenses.isNotEmpty()) item {
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SectionTitle("Por categoría")
                    trip.expenses.groupBy { it.category }.entries.sortedByDescending { (_, values) ->
                        values.sumOf { it.cents }
                    }.forEach { (category, values) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(category)
                            Text(money(values.sumOf { it.cents }))
                        }
                    }
                }
            }
        }
        items(trip.expenses, key = { it.id }) { expense ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(expense.title, style = MaterialTheme.typography.titleMedium)
                    Text("${expense.category} · ${money(expense.cents)}")
                    Row {
                        TextButton(onClick = { onEdit(expense.id) }) { Text("Editar") }
                        TextButton(onClick = { deleting = expense.id }) { Text("Eliminar") }
                    }
                }
            }
        }
    }
    deleting?.let { id ->
        ConfirmDelete("¿Eliminar gasto?", "El presupuesto disponible se recalculará.",
            onDismiss = { deleting = null }, onDelete = {
                deleting = null
                error = !onSave(trip.copy(expenses = trip.expenses.filterNot { it.id == id }))
            })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExpenseEditor(expense: Expense?, onBack: () -> Unit, onSave: (Expense) -> Boolean) {
    var title by rememberSaveable { mutableStateOf(expense?.title.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(expense?.category ?: "Otros") }
    var amount by rememberSaveable { mutableStateOf(expense?.let { BigDecimal.valueOf(it.cents, 2).toPlainString() }.orEmpty()) }
    var error by rememberSaveable { mutableStateOf(false) }
    val cents = parseCents(amount)
    Page(if (expense == null) "Nuevo gasto" else "Editar gasto", onBack) {
        item { OutlinedTextField(title, { if (it.length <= 100) title = it }, Modifier.fillMaxWidth(),
            label = { Text("Concepto") }, singleLine = true) }
        item { OutlinedTextField(amount, { if (it.length <= 12) amount = it }, Modifier.fillMaxWidth(),
            label = { Text("Importe en MXN") }, singleLine = true,
            isError = amount.isNotBlank() && (cents == null || cents <= 0),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)) }
        item {
            SectionTitle("Categoría")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { value ->
                    FilterChip(selected = category == value, onClick = { category = value }, label = { Text(value) })
                }
            }
        }
        item {
            Button(onClick = {
                cents?.let {
                    val updated = expense?.copy(title = title.trim(), category = category, cents = it)
                        ?: Expense(title = title.trim(), category = category, cents = it)
                    error = !onSave(updated)
                }
            }, enabled = title.isNotBlank() && cents != null && cents > 0,
                modifier = Modifier.fillMaxWidth()) { Text("Guardar gasto") }
        }
        if (error) item { Text("No se pudo guardar el gasto.", color = MaterialTheme.colorScheme.error) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PackingScreen(trip: Trip, otherTrips: List<Trip>, onBack: () -> Unit, onSave: (Trip) -> Boolean) {
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var copying by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    val checked = trip.packing.count { it.packed }
    Page("Equipaje", onBack) {
        item {
            Banner("LISTA DE EQUIPAJE", "$checked de ${trip.packing.size} listos",
                "Marca lo que ya llevas para ${trip.destination}.")
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { title = ""; editing = "" }) { Text("Añadir artículo") }
                if (otherTrips.isNotEmpty()) OutlinedButton(onClick = { copying = true }) { Text("Copiar lista") }
            }
        }
        if (error) item { Text("No se pudo guardar el cambio.", color = MaterialTheme.colorScheme.error) }
        if (trip.packing.isEmpty()) item { Text("Agrega lo que quieres recordar antes de salir.") }
        items(trip.packing, key = { it.id }) { item ->
            ElevatedCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(item.packed, onCheckedChange = { value ->
                        error = !onSave(trip.copy(packing = trip.packing.map {
                            if (it.id == item.id) it.copy(packed = value) else it
                        }))
                    })
                    Text(item.title, modifier = Modifier.weight(1f))
                    TextButton(onClick = { title = item.title; editing = item.id }) { Text("Editar") }
                    TextButton(onClick = { deleting = item.id }) { Text("Quitar") }
                }
            }
        }
    }
    editing?.let { id ->
        AlertDialog(onDismissRequest = { editing = null },
            title = { Text(if (id.isBlank()) "Añadir artículo" else "Editar artículo") },
            text = { OutlinedTextField(title, { if (it.length <= 100) title = it }, singleLine = true,
                label = { Text("Artículo") }) },
            confirmButton = { TextButton(onClick = {
                val updated = if (id.isBlank()) trip.packing + PackingItem(title = title.trim())
                else trip.packing.map { if (it.id == id) it.copy(title = title.trim()) else it }
                error = !onSave(trip.copy(packing = updated))
                if (!error) editing = null
            }, enabled = title.isNotBlank()) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancelar") } })
    }
    if (copying) AlertDialog(
        onDismissRequest = { copying = false },
        title = { Text("Copiar de otro viaje") },
        text = {
            Column(Modifier.heightIn(max = 280.dp).verticalScroll(rememberScrollState())) {
                otherTrips.forEach { other ->
                    TextButton(onClick = {
                        val existing = trip.packing.map { it.title.trim().lowercase() }.toSet()
                        val copied = other.packing.distinctBy { it.title.trim().lowercase() }
                            .filterNot { it.title.trim().lowercase() in existing }.map { PackingItem(title = it.title) }
                        error = !onSave(trip.copy(packing = trip.packing + copied))
                        copying = false
                    }) { Text("${other.name} · ${other.packing.size} artículos") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { copying = false }) { Text("Cerrar") } },
    )
    deleting?.let { id ->
        ConfirmDelete("¿Quitar artículo?", "Se eliminará de esta lista.", onDismiss = { deleting = null }, onDelete = {
            deleting = null
            error = !onSave(trip.copy(packing = trip.packing.filterNot { it.id == id }))
        })
    }
}

