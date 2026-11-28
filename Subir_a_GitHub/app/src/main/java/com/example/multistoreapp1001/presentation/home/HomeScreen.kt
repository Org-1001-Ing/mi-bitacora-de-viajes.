package com.example.multistoreapp1001.presentation.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.multistoreapp1001.data.Trip
import com.example.multistoreapp1001.data.isFinished
import com.example.multistoreapp1001.data.daysBetween
import com.example.multistoreapp1001.presentation.component.*
import com.example.multistoreapp1001.social.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    trips: List<Trip>,
    onNewTrip: () -> Unit,
    onOpenTrip: (String) -> Unit,
    onQuickEntry: (String) -> Unit,
    bottomBar: @Composable () -> Unit,
    community: Community,
    onAuthor: (String) -> Unit,
    onProfile: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var day by remember { mutableStateOf(publicationDay()) }
    var tab by rememberSaveable { mutableStateOf("Descubrir") }
    var filter by rememberSaveable { mutableStateOf("Todos") }
    var posts by remember { mutableStateOf(emptyList<PublicTrip>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var hasMore by remember { mutableStateOf(false) }

    suspend fun load(reset: Boolean) {
        if (loading || !community.configured) return
        loading = true
        error = ""
        try {
            val page = community.posts(null, if (reset) 0 else posts.size)
            posts = if (reset) page else (posts + page).distinctBy { "${it.authorId}:${it.tripId}" }
            hasMore = page.size == FEED_PAGE_SIZE
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            error = communityError(failure)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        load(true)
        while (true) {
            day = publicationDay()
            delay(30_000)
        }
    }

    val active = trips.filter { !it.isFinished(day) && day in it.start..it.end }.sortedBy { it.start }
    val upcoming = trips.filter { !it.isFinished(day) && day < it.start }.sortedBy { it.start }
    val finished = trips.filter { it.isFinished(day) }.sortedByDescending { it.end }
    val featured = active.firstOrNull() ?: upcoming.firstOrNull() ?: finished.firstOrNull()
    val filtered = when (filter) {
        "En ruta" -> active
        "Próximos" -> upcoming
        "Terminados" -> finished
        else -> active + upcoming + finished
    }

    Page("Bitácora", bottomBar = bottomBar, topActions = {
        IconButton(onClick = onNewTrip) { Icon(Icons.Default.Add, "Crear viaje") }
        IconButton(onClick = onProfile) { Icon(Icons.Default.Person, "Mi perfil") }
    }) {
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("✦", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                Text("Tu colección", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                Text("${trips.sumOf { it.entries.size }} recuerdos", fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(vertical = 8.dp)) {
                item {
                    StoryCircle("Tu próximo\nviaje", "+", "", onNewTrip)
                }
                items(trips.take(10), key = { it.id }) { trip ->
                    StoryCircle(trip.destination, trip.destination.take(1).uppercase(), trip.cover) { onOpenTrip(trip.id) }
                }
                items(posts.distinctBy { it.authorId }.take(6), key = { "author-${it.authorId}" }) { post ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(78.dp)) {
                        Box(Modifier.size(72.dp).border(2.dp, MaterialTheme.colorScheme.tertiary, CircleShape)
                            .padding(5.dp).clickable { onAuthor(post.authorId) }) {
                            Avatar(post.author, Modifier.fillMaxSize())
                        }
                        Text("@${post.author.username}", maxLines = 1, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 7.dp))
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Descubrir", "Mis viajes").forEach { label ->
                    FilterChip(selected = tab == label, onClick = { tab = label }, label = { Text(label) })
                }
                Spacer(Modifier.weight(1f))
                if (tab == "Descubrir") TextButton(enabled = !loading, onClick = { scope.launch { load(true) } }) {
                    Text("Actualizar")
                }
            }
        }
        if (tab == "Descubrir") {
            if (featured != null) item {
                FeaturedJourney(featured, day, { onOpenTrip(featured.id) }, { onQuickEntry(featured.id) })
            }
            item { SectionTitle("Postales del mundo", "Viajes terminados compartidos por la comunidad.") }
            if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            if (error.isNotEmpty()) item { Text(error, color = MaterialTheme.colorScheme.error) }
            if (!loading && error.isEmpty() && posts.isEmpty()) item {
                Banner("EL PRIMER CAPÍTULO", "Cada gran historia empieza con un viaje",
                    "Cuando publiques un viaje terminado, aparecerá aquí junto a los de la comunidad.")
            }
            items(posts, key = { "post-${it.authorId}:${it.tripId}" }) { post ->
                PublicPostCard(post, onAuthor = { onAuthor(post.authorId) })
            }
            if (hasMore) item {
                OutlinedButton(onClick = { scope.launch { load(false) } }, enabled = !loading,
                    modifier = Modifier.fillMaxWidth()) { Text("Más historias") }
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TravelStat(trips.size.toString(), "Viajes", Modifier.weight(1f))
                    TravelStat(finished.size.toString(), "Terminados", Modifier.weight(1f))
                    TravelStat(trips.sumOf { it.entries.size }.toString(), "Recuerdos", Modifier.weight(1f))
                }
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Todos", "En ruta", "Próximos", "Terminados").forEach { label ->
                        FilterChip(selected = filter == label, onClick = { filter = label }, label = { Text(label) })
                    }
                }
            }
            if (filtered.isEmpty()) item { Text("Tu próxima historia empieza aquí. Crea un viaje para organizarla.") }
            items(filtered, key = { it.id }) { trip ->
                Card(onClick = { onOpenTrip(trip.id) }, shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth()) {
                    TripArtwork(trip, Modifier.fillMaxWidth().height(172.dp))
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(if (trip.isFinished(day)) "TERMINADO · LISTO PARA COMPARTIR" else "PRIVADO · SOLO TÚ",
                            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(trip.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("${displayDate(trip.start)} — ${displayDate(trip.end)}",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Button(onClick = onNewTrip, modifier = Modifier.fillMaxWidth()) { Text("+ Planear una nueva historia") }
        }
    }
}

@Composable
private fun StoryCircle(label: String, letter: String, photo: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(78.dp)) {
        Box(Modifier.size(72.dp).border(2.dp, Brush.linearGradient(
            listOf(Color(0xFF35D5F7), Color(0xFF9C7CFF))), CircleShape).padding(5.dp)
            .clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer).clickable(onClick = onClick),
            contentAlignment = Alignment.Center) {
            Text(letter, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (photo.isNotBlank()) LocalPhoto(photo, Modifier.fillMaxSize(), null)
        }
        Text(label, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(top = 7.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun FeaturedJourney(trip: Trip, day: String, onOpen: () -> Unit, onEntry: () -> Unit) {
    val done = trip.isFinished(day)
    val waiting = trip.start > day
    val label = when {
        done -> "ÚLTIMA ESCAPADA"
        waiting -> "A ${daysBetween(day, trip.start)} DÍAS DE SALIR"
        else -> "ESTÁS EN RUTA"
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Banner(label, trip.destination, trip.name, trip.cover)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onOpen) { Text(if (done) "Revivir viaje" else "Abrir mi viaje") }
            if (!done && !waiting) OutlinedButton(onClick = onEntry) { Text("Nuevo recuerdo") }
        }
    }
}

@Composable
internal fun TravelStat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TripArtwork(trip: Trip, modifier: Modifier) {
    Box(modifier.background(Brush.linearGradient(listOf(Color(0xFF3B72C8), Color(0xFF9083E7))))) {
        if (trip.cover.isNotBlank()) LocalPhoto(trip.cover, Modifier.matchParentSize(), null)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xC0141C45)))))
        Text(trip.destination, modifier = Modifier.align(Alignment.BottomStart).padding(18.dp),
            color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}
