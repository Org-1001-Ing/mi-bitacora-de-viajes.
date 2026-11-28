package com.example.multistoreapp1001.presentation.explore

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.multistoreapp1001.data.Favorite
import com.example.multistoreapp1001.data.TripStore
import com.example.multistoreapp1001.presentation.component.*

private enum class Scene { CANYON, MOUNTAIN, PYRAMID, HILLSIDE, CITY }

private data class Place(val id: String, val name: String, val region: String, val type: String,
    val description: String, val source: String, val scene: Scene, val sky: Long, val land: Long)

private val places = listOf(
    Place("sumidero", "Cañón del Sumidero", "Chiapas", "Naturaleza",
        "El río Grijalva serpentea entre paredes de roca. Elige entre contemplar el cañón desde los miradores y conocer el paisaje desde el agua.",
        "https://descubreanp.conanp.gob.mx/es/conanp/ANP?suri=24", Scene.CANYON, 0xFFA4DBD0, 0xFF285D51),
    Place("monte-alban", "Monte Albán", "Oaxaca", "Arqueología",
        "Una antigua ciudad zapoteca sobre una montaña. Su gran plaza y la vista del valle son el punto de partida para conocer el sitio.",
        "https://whc.unesco.org/en/list/415/", Scene.MOUNTAIN, 0xFFF8C597, 0xFF746A54),
    Place("guanajuato", "Centro histórico de Guanajuato", "Guanajuato", "Ciudades",
        "Camina entre callejones, plazas y edificios históricos en una ciudad construida entre cerros.",
        "https://whc.unesco.org/en/list/482/", Scene.HILLSIDE, 0xFFFFCCAE, 0xFF925775),
    Place("teotihuacan", "Teotihuacán", "Estado de México", "Arqueología",
        "Recorre la Calzada de los Muertos y contempla las pirámides del Sol y de la Luna desde la antigua ciudad.",
        "https://whc.unesco.org/en/list/414/", Scene.PYRAMID, 0xFFBFD9EA, 0xFF726487),
    Place("puebla", "Centro histórico de Puebla", "Puebla", "Ciudades",
        "Explora plazas, fachadas de azulejos y arquitectura histórica en el centro de la ciudad.",
        "https://whc.unesco.org/en/list/416/", Scene.CITY, 0xFFF3BCBB, 0xFF674673),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(store: TripStore, onPlan: (String) -> Unit, bottomBar: @Composable () -> Unit, initialFilter: String = "Todos") {
    var filter by rememberSaveable { mutableStateOf(initialFilter) }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var editingName by rememberSaveable { mutableStateOf("") }
    var editingLocation by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val matches: (String, String) -> Boolean = { name, region ->
        query.isBlank() || "$name $region".contains(query.trim(), ignoreCase = true)
    }
    val visible = places.filter { (filter == "Todos" || it.type == filter) && matches(it.name, it.region) }
    val saved = store.favorites.filter { matches(it.name, it.location) }

    Page("Explorar", bottomBar = bottomBar) {
        item { Banner("GUÍA ILUSTRADA", "México por descubrir", "Elige un lugar, guárdalo o conviértelo en tu próximo viaje.") }
        item {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text("Buscar lugar o estado") }, singleLine = true)
        }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Todos", "Naturaleza", "Arqueología", "Ciudades", "Favoritos").forEach { label ->
                    FilterChip(selected = filter == label, onClick = { filter = label }, label = { Text(label) })
                }
            }
        }
        if (error) item { Text("No se pudo guardar el cambio.", color = MaterialTheme.colorScheme.error) }
        if (filter == "Favoritos") {
            item {
                Button(onClick = { editingName = ""; editingLocation = ""; editing = "" },
                    modifier = Modifier.fillMaxWidth()) { Text("Añadir un lugar propio") }
            }
            if (saved.isEmpty()) item { Text("Aquí aparecerán tus lugares guardados.") }
            items(saved, key = { it.id }) { favorite ->
                ElevatedCard(Modifier.fillMaxWidth()) {
                    places.find { it.id == favorite.id }?.let { PlaceArt(it) }
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        SectionTitle(favorite.name, favorite.location)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(onClick = { openMap(context, "${favorite.name}, ${favorite.location}") }) { Text("Mapa") }
                            TextButton(onClick = { onPlan(listOf(favorite.name, favorite.location).filter { it.isNotBlank() }.joinToString(", ").take(100)) }) { Text("Planear") }
                            if (places.none { it.id == favorite.id }) TextButton(onClick = {
                                editing = favorite.id
                                editingName = favorite.name
                                editingLocation = favorite.location
                            }) { Text("Editar") }
                            TextButton(onClick = { error = !store.deleteFavorite(favorite.id) }) { Text("Quitar") }
                        }
                    }
                }
            }
        } else {
            if (visible.isEmpty()) item { Text("No encontramos lugares con esa búsqueda.") }
            items(visible, key = { it.id }) { place ->
                val favorite = store.favorites.any { it.id == place.id }
                ElevatedCard(Modifier.fillMaxWidth()) {
                    PlaceArt(place)
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("${place.type.uppercase()}  ·  ${place.region}", style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary)
                        Text(place.name, style = MaterialTheme.typography.titleLarge)
                        Text(place.description)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = { onPlan("${place.name}, ${place.region}") }) { Text("Planear viaje") }
                            OutlinedButton(onClick = {
                                error = if (favorite) !store.deleteFavorite(place.id)
                                else !store.saveFavorite(Favorite(place.id, place.name, place.region))
                            }) { Text(if (favorite) "✓ Guardado" else "Guardar") }
                            TextButton(onClick = { openMap(context, "${place.name}, ${place.region}") }) { Text("Mapa") }
                            TextButton(onClick = { openExternal(context, Uri.parse(place.source)) }) { Text("Ficha oficial") }
                        }
                    }
                }
            }
        }
    }
    editing?.let { id ->
        AlertDialog(onDismissRequest = { editing = null }, title = { Text("Lugar favorito") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(editingName, { if (it.length <= 100) editingName = it }, singleLine = true,
                        label = { Text("Nombre") })
                    OutlinedTextField(editingLocation, { if (it.length <= 100) editingLocation = it }, singleLine = true,
                        label = { Text("Ciudad o dirección (opcional)") })
                }
            },
            confirmButton = { TextButton(enabled = editingName.isNotBlank(), onClick = {
                val updated = if (id.isBlank()) Favorite(name = editingName.trim(), location = editingLocation.trim())
                else Favorite(id, editingName.trim(), editingLocation.trim())
                error = !store.saveFavorite(updated)
                if (!error) editing = null
            }) { Text("Guardar") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun PlaceArt(place: Place) {
    Canvas(Modifier.fillMaxWidth().height(175.dp).semantics { contentDescription = "Ilustración de ${place.name}" }) {
        val foreground = Color(place.land)
        drawRect(Brush.verticalGradient(listOf(Color(place.sky), Color(0xFFFFE7BA))))
        drawCircle(Color(0xFFFFE7A7), size.height * .18f, point(.79f, .26f))
        when (place.scene) {
            Scene.CANYON -> {
                polygon(Color(0xFF72AD94), 0f, .24f, .23f, .19f, .52f, .53f, .81f, .2f, 1f, .31f, 1f, 1f, 0f, 1f)
                polygon(foreground, 0f, .09f, .26f, .23f, .36f, .66f, .52f, .83f, .09f, 1f, 0f, 1f)
                polygon(Color(0xFF387969), 1f, .04f, .78f, .19f, .70f, .56f, .61f, .69f, .92f, 1f, 1f, 1f)
                polygon(Color(0xFF3DBAAE), .51f, .63f, .59f, .63f, .49f, .76f, .74f, 1f, .20f, 1f, .41f, .81f)
            }
            Scene.MOUNTAIN, Scene.PYRAMID -> {
                polygon(foreground.copy(alpha = .43f), 0f, .58f, .22f, .34f, .41f, .53f, .62f, .37f, 1f, .62f, 1f, 1f, 0f, 1f)
                polygon(foreground, 0f, .79f, .24f, .67f, .73f, .71f, 1f, .62f, 1f, 1f, 0f, 1f)
                val x = if (place.scene == Scene.PYRAMID) .29f else .39f
                val count = if (place.scene == Scene.PYRAMID) 5 else 3
                repeat(count) { i ->
                    val margin = i * .034f
                    val y = .76f - i * .077f
                    rect(Color(0xFFCEA47F), x + margin, y - .077f, .44f - margin * 2, .078f)
                    rect(Color(0xFF916755), x + margin, y - .013f, .44f - margin * 2, .014f)
                }
                rect(Color(0xFFC5AA88), x + .205f, .76f - count * .077f, .052f, count * .077f)
            }
            Scene.HILLSIDE, Scene.CITY -> {
                polygon(foreground.copy(alpha = .50f), 0f, .64f, .24f, .33f, .52f, .62f, .72f, .47f, 1f, .66f, 1f, 1f, 0f, 1f)
                polygon(foreground, 0f, .80f, .40f, .69f, .67f, .78f, 1f, .64f, 1f, 1f, 0f, 1f)
                val colors = listOf(Color(0xFFEB906B), Color(0xFFEAC176), Color(0xFFCF777B), Color(0xFF8CB7A2))
                repeat(7) { i ->
                    val x = .08f + i * .122f
                    val y = if (place.scene == Scene.CITY) .55f + (i % 2) * .07f
                        else .46f + (i % 3) * .09f
                    rect(colors[i % colors.size], x, y, .095f, .88f - y)
                    rect(Color(0xFF563952), x + .019f, y + .055f, .019f, .042f)
                    rect(Color(0xFF563952), x + .057f, y + .055f, .019f, .042f)
                    rect(Color(0xFF563952), x + .038f, .77f, .024f, .11f)
                }
                if (place.scene == Scene.CITY) {
                    rect(Color(0xFFCFA986), .45f, .31f, .055f, .49f)
                    polygon(Color(0xFF70496D), .442f, .31f, .477f, .22f, .513f, .31f)
                }
            }
        }
        for (index in 0..3) {
            drawLine(Color(0x38FFFFFF), point(.54f + index * .057f, .93f), point(.57f + index * .057f, .93f), 2.dp.toPx())
        }
    }
}

private fun DrawScope.point(x: Float, y: Float) = Offset(x * size.width, y * size.height)

private fun DrawScope.polygon(color: Color, vararg points: Float) {
    val path = Path().apply {
        moveTo(points[0] * size.width, points[1] * size.height)
        for (index in 2 until points.size step 2) lineTo(points[index] * size.width, points[index + 1] * size.height)
        close()
    }
    drawPath(path, color)
}

private fun DrawScope.rect(color: Color, x: Float, y: Float, width: Float, height: Float) =
    drawRect(color, point(x, y), Size(width * size.width, height * size.height))

