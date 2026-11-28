package com.example.multistoreapp1001.social

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.multistoreapp1001.auth.Profile
import com.example.multistoreapp1001.data.Trip
import com.example.multistoreapp1001.data.isFinished
import com.example.multistoreapp1001.data.photoFile
import com.example.multistoreapp1001.presentation.component.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CommunityScreen(
    community: Community,
    viewer: String?,
    author: String? = null,
    onBack: (() -> Unit)? = null,
    bottomBar: @Composable () -> Unit = {},
    onAccount: () -> Unit,
    onAuthor: (String) -> Unit,
    onEditProfile: (() -> Unit)? = null,
    identity: Profile? = null,
) {
    val scope = rememberCoroutineScope()
    var posts by remember(author) { mutableStateOf(emptyList<PublicTrip>()) }
    var profile by remember(author) { mutableStateOf<PublicProfile?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var hasMore by remember(author) { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf<String?>(null) }
    var stats by remember(author) { mutableStateOf<ProfileStats?>(null) }
    var socialError by remember(author) { mutableStateOf("") }
    var followBusy by remember { mutableStateOf(false) }
    var connectionKind by rememberSaveable(author) { mutableStateOf<String?>(null) }
    var grid by rememberSaveable(author) { mutableStateOf(author != null) }
    var selectedId by rememberSaveable(author) { mutableStateOf<String?>(null) }

    suspend fun load(reset: Boolean) {
        if (!community.configured || loading) return
        loading = true
        error = ""
        try {
            if (author != null && reset) profile = community.profile(author)
            val page = community.posts(author, if (reset) 0 else posts.size)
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

    suspend fun loadStats() {
        if (author == null || !community.configured) return
        try {
            stats = community.stats(author)
            socialError = ""
        } catch (cancel: CancellationException) { throw cancel }
        catch (failure: Exception) { socialError = communityError(failure) }
    }
    LaunchedEffect(author) { load(true); loadStats() }
    val mine = author != null && viewer == author
    val selected = posts.firstOrNull { "${it.authorId}:${it.tripId}" == selectedId }

    Page(if (author == null) "Comunidad" else profile?.let { "@${it.username}" } ?: "Perfil",
        onBack, bottomBar = bottomBar, topActions = {

            if (community.configured) TextButton(onClick = { scope.launch { load(true); loadStats() } },
                enabled = !loading) { Text("Actualizar") }
        }) {
        item {
            val person = profile ?: if (mine && identity != null && !loading && error.isEmpty())
                PublicProfile("", identity.name, identity.bio, "") else null
            if (author == null) {
                Banner("EL MUNDO, CONTADO POR TI", "Historias que viajan",
                    "Encuentra tu próxima inspiración entre los recuerdos de otros viajeros.")
            } else if (person != null) {
                ProfileHeader(person, stats, mine, onEditProfile,
                    onFollowers = { connectionKind = "followers" }, onFollowing = { connectionKind = "following" },
                    following = stats?.isFollowing == true, followEnabled = !followBusy && stats != null,
                    onFollow = {
                        if (viewer == null) onAccount() else scope.launch {
                            followBusy = true
                            try { community.follow(author, stats?.isFollowing != true); loadStats() }
                            catch (cancel: CancellationException) { throw cancel }
                            catch (failure: Exception) { socialError = communityError(failure) }
                            finally { followBusy = false }
                        }
                    })
                if (socialError.isNotBlank()) {
                    Text(socialError, color = MaterialTheme.colorScheme.error)
                    TextButton(onClick = { scope.launch { loadStats() } }) { Text("Reintentar conexión") }
                }
            } else if (!loading && error.isEmpty()) {
                SectionTitle("Tu perfil está por estrenarse", "Elige un usuario y una foto para empezar a compartir.")
                if (mine && onEditProfile != null) Button(onClick = onEditProfile) { Text("Crear mi perfil") }
            }
        }
        if (author == null && viewer != null) item {
            OutlinedButton(onClick = { onAuthor(viewer) }, modifier = Modifier.fillMaxWidth()) { Text("Mi perfil viajero") }
        }
        if (author == null && viewer == null) item {
            OutlinedButton(onClick = onAccount, modifier = Modifier.fillMaxWidth()) { Text("Crear perfil o iniciar sesión") }
        }
        if (author != null && posts.isNotEmpty()) item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = grid, onClick = { grid = true }, label = { Text("Galería") })
                FilterChip(selected = !grid, onClick = { grid = false }, label = { Text("Historias") })
            }
        }
        if (!community.configured) item { Text("La comunidad estará disponible al configurar la conexión.") }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (error.isNotBlank()) item { Text(error, color = MaterialTheme.colorScheme.error) }
        if (community.configured && !loading && error.isEmpty() && posts.isEmpty()) item {
            Text(if (mine) "Tus viajes publicados aparecerán aquí. Abre uno terminado y elige Publicar viaje en mi perfil."
                else "Este perfil todavía no tiene historias publicadas.")
        }
        if (grid && author != null) {
            items(posts.chunked(3), key = { it.first().tripId }) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    row.forEach { post ->
                        Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable { selectedId = "${post.authorId}:${post.tripId}" }) {
                            if (post.cover.isNotBlank()) RemotePhoto(post.cover, Modifier.matchParentSize(), post.title)
                            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                                listOf(Color.Transparent, Color(0xD51C254C)))))
                            Column(Modifier.align(Alignment.BottomStart).padding(9.dp)) {
                                Text(post.destination, color = Color.White, maxLines = 2,
                                    overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                                Text(post.endDate.take(4), color = Color(0xFFE3F2EC),
                                    style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        } else {
            items(posts, key = { "${it.authorId}:${it.tripId}" }) { post ->
                PublicPostCard(post, onAuthor = { if (author != post.authorId) onAuthor(post.authorId) },
                    onRemove = if (viewer == post.authorId) ({ removing = post.tripId }) else null)
            }
        }
        if (hasMore) item {
            OutlinedButton(enabled = !loading, onClick = { scope.launch { load(false) } },
                modifier = Modifier.fillMaxWidth()) { Text("Cargar más viajes") }
        }
    }

    if (author != null && connectionKind != null) ConnectionsDialog(community, author,
        followers = connectionKind == "followers", onDismiss = { connectionKind = null },
        onPerson = { connectionKind = null; onAuthor(it) })

    if (selected != null) androidx.compose.ui.window.Dialog(onDismissRequest = { selectedId = null }) {
        Surface(shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState()).padding(8.dp)) {
                PublicPostCard(selected, onAuthor = {},
                    onRemove = if (mine) ({ removing = selected.tripId }) else null)
                TextButton(onClick = { selectedId = null }, modifier = Modifier.align(Alignment.End)) { Text("Cerrar") }
            }
        }
    }
    removing?.let { tripId ->
        ConfirmDelete("¿Retirar publicación?", "Se quitará el resumen del inicio y de tu perfil.",
            onDismiss = { removing = null }, onDelete = {
                removing = null
                scope.launch {
                    try {
                        community.remove(tripId)
                        posts = posts.filterNot { it.authorId == viewer && it.tripId == tripId }
                        selectedId = null
                        loadStats()
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (failure: Exception) {
                        error = communityError(failure)
                    }
                }
            })
    }
}

@Composable
private fun ProfileHeader(person: PublicProfile, stats: ProfileStats?, mine: Boolean,
    onEditProfile: (() -> Unit)?, onFollowers: () -> Unit, onFollowing: () -> Unit,
    following: Boolean, followEnabled: Boolean, onFollow: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(88.dp).then(if (mine && onEditProfile != null)
                    Modifier.clickable(onClickLabel = "Cambiar foto de perfil", onClick = onEditProfile) else Modifier)) {
                    Avatar(person, Modifier.fillMaxSize())
                    if (mine) Surface(Modifier.align(Alignment.BottomEnd).size(25.dp), shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary) {
                        Box(contentAlignment = Alignment.Center) { Text("+", color = MaterialTheme.colorScheme.onPrimary) }
                    }
                }
                if (mine && onEditProfile != null) TextButton(onClick = onEditProfile,
                    contentPadding = PaddingValues(0.dp)) { Text("Cambiar foto", style = MaterialTheme.typography.labelSmall) }
            }
            ProfileNumber(stats?.posts, "Viajes", Modifier.weight(1f))
            ProfileNumber(stats?.followers, "Seguidores", Modifier.weight(1f).clickable(onClick = onFollowers))
            ProfileNumber(stats?.following, "Seguidos", Modifier.weight(1f).clickable(onClick = onFollowing))
        }
        Text(person.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        if (person.username.isNotBlank()) Text("@${person.username}", style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary)
        if (person.bio.isNotBlank()) Text(person.bio, style = MaterialTheme.typography.bodyMedium)
        if (mine && onEditProfile != null) FilledTonalButton(onClick = onEditProfile,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            modifier = Modifier.fillMaxWidth()) { Text("Editar perfil") }
        else if (!mine) Button(onClick = onFollow, enabled = followEnabled, modifier = Modifier.fillMaxWidth()) {
            Text(if (following) "Siguiendo · Dejar de seguir" else "Seguir viajero")
        }
        Text("RECUERDOS COMPARTIDOS", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider()
    }
}

@Composable
private fun ProfileNumber(value: Int?, label: String, modifier: Modifier) {
    Column(modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value?.toString() ?: "—", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun ConnectionsDialog(community: Community, userId: String, followers: Boolean,
    onDismiss: () -> Unit, onPerson: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var people by remember(userId, followers) { mutableStateOf(emptyList<Connection>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var more by remember { mutableStateOf(false) }
    suspend fun load() {
        if (loading) return
        loading = true; error = ""
        try {
            val page = community.connections(userId, followers, people.size)
            people = (people + page).distinctBy { it.id }
            more = page.size == CONNECTION_PAGE_SIZE
        } catch (cancel: CancellationException) { throw cancel }
        catch (failure: Exception) { error = communityError(failure) }
        finally { loading = false }
    }
    LaunchedEffect(userId, followers) { load() }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp)) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(18.dp)) {
                Text(if (followers) "Seguidores" else "Seguidos", style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold)
                androidx.compose.foundation.lazy.LazyColumn(Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(people, key = { it.id }) { person ->
                        Row(Modifier.fillMaxWidth().clickable { onPerson(person.id) }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Avatar(person.profile, Modifier.size(44.dp))
                            Column(Modifier.weight(1f)) {
                                Text(person.profile.name, fontWeight = FontWeight.Bold)
                                Text("@${person.profile.username}", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                    if (!loading && error.isEmpty() && people.isEmpty()) item {
                        Text(if (followers) "Todavía no hay seguidores." else "Todavía no sigue a otros viajeros.",
                            modifier = Modifier.padding(vertical = 20.dp))
                    }
                    if (error.isNotBlank()) item {
                        Text(error, color = MaterialTheme.colorScheme.error)
                        TextButton(onClick = { scope.launch { load() } }) { Text("Reintentar") }
                    }
                    if (more && error.isEmpty()) item {
                        TextButton(enabled = !loading, onClick = { scope.launch { load() } }) { Text("Ver más") }
                    }
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Cerrar") }
            }
        }
    }
}

@Composable
internal fun PublicPostCard(post: PublicTrip, onAuthor: () -> Unit, onRemove: (() -> Unit)? = null) {
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Avatar(post.author, Modifier.size(42.dp).clickable(onClick = onAuthor))
            Column(Modifier.weight(1f).clickable(onClick = onAuthor)) {
                Text(post.author.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text("@${post.author.username}", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (onRemove != null) TextButton(onClick = onRemove) { Text("Retirar") }
        }
        Box(Modifier.fillMaxWidth().height(245.dp).background(Brush.linearGradient(
            listOf(Color(0xFF82CFF4), Color(0xFF8D8CE8))))) {
            if (post.cover.isNotBlank()) RemotePhoto(post.cover, Modifier.matchParentSize(), "Portada de ${post.title}")
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                listOf(Color.Transparent, Color(0xD51A254A)))))
            Column(Modifier.align(Alignment.BottomStart).padding(20.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("VIAJE TERMINADO", color = Color(0xFFB5F1FF), style = MaterialTheme.typography.labelSmall)
                Text(post.destination, color = Color.White, style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold)
            }
        }
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(post.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (post.story.isNotBlank()) Text(post.story)
            Text("Regreso · ${displayDate(post.endDate)}", style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PublicProfileEditor(identity: Profile, community: Community, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var username by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf(identity.name.take(80)) }
    var bio by rememberSaveable { mutableStateOf(identity.bio.take(250)) }
    var remote by remember { mutableStateOf<PublicProfile?>(null) }
    var localPhoto by rememberSaveable { mutableStateOf("") }
    var removeAvatar by rememberSaveable { mutableStateOf(false) }
    var initialized by rememberSaveable { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var ready by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    suspend fun load() {
        loading = true
        error = ""
        try {
            remote = community.profile(identity.id)
            if (!initialized) {
                remote?.let {
                    username = it.username
                    name = it.name
                    bio = it.bio
                }
                initialized = true
            }
            ready = true
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            error = communityError(failure)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(identity.id) { load() }
    Page("Editar perfil", onBack) {
        item {
            Banner("PERFIL PÚBLICO", "Tu perfil de viajero",
                "Tu foto, usuario, nombre y biografía serán visibles para cualquiera que visite la comunidad.")
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (error.isNotBlank()) item { Text(error, color = MaterialTheme.colorScheme.error) }
        if (!ready && !loading) item {
            OutlinedButton(onClick = { scope.launch { load() } }) { Text("Reintentar") }
        }
        if (ready) {
            item {
                val existing = remote
                if (existing != null && existing.avatar.isNotBlank() && localPhoto.isBlank() && !removeAvatar) {
                    Avatar(existing, Modifier.size(82.dp))
                    TextButton(onClick = { removeAvatar = true }, enabled = !loading) { Text("Quitar foto actual") }
                }
                if (removeAvatar && localPhoto.isBlank()) TextButton(onClick = { removeAvatar = false }) {
                    Text("Conservar foto actual")
                }
                if (!loading) PhotoPicker("Elegir foto de perfil", localPhoto, { localPhoto = it }, { importing = it })
            }
            item { OutlinedTextField(username, { if (it.length <= 24) username = it.lowercase() },
                Modifier.fillMaxWidth(), label = { Text("Nombre de usuario") },
                prefix = { Text("@") }, singleLine = true, enabled = !loading,
                supportingText = { Text("De 3 a 24 caracteres: letras, números o guion bajo.") },
                isError = username.isNotBlank() && !usernamePattern.matches(username)) }
            item { OutlinedTextField(name, { if (it.length <= 80) name = it }, Modifier.fillMaxWidth(),
                label = { Text("Nombre visible") }, singleLine = true, enabled = !loading) }
            item { OutlinedTextField(bio, { if (it.length <= 250) bio = it }, Modifier.fillMaxWidth(),
                label = { Text("Biografía") }, minLines = 2, enabled = !loading) }
            item {
                Button(enabled = !loading && !importing && usernamePattern.matches(username) && name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(), onClick = {
                        loading = true
                        error = ""
                        scope.launch {
                            try {
                                val avatar = when {
                                    localPhoto.isNotBlank() -> publicImage(context, localPhoto, avatar = true)
                                    removeAvatar -> ""
                                    else -> remote?.avatar.orEmpty()
                                }
                                community.saveProfile(PublicProfile(username, name.trim(), bio.trim(), avatar))
                                if (localPhoto.isNotBlank()) runCatching { photoFile(context, localPhoto).delete() }
                                onBack()
                            } catch (cancel: CancellationException) {
                                throw cancel
                            } catch (failure: Exception) {
                                error = communityError(failure)
                            } finally {
                                loading = false
                            }
                        }
                    }) { Text("Guardar perfil público") }
            }
        }
    }
}

@Composable
fun PublishScreen(trip: Trip, identity: Profile?, community: Community, onBack: () -> Unit,
    onAccount: () -> Unit, onEditProfile: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var person by remember { mutableStateOf<PublicProfile?>(null) }
    var published by remember { mutableStateOf<PublicTrip?>(null) }
    var story by rememberSaveable { mutableStateOf("") }
    var coverMode by rememberSaveable { mutableStateOf("Conservar") }
    var initialized by rememberSaveable { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var confirming by rememberSaveable { mutableStateOf(false) }
    var finished by remember { mutableStateOf(trip.isFinished(publicationDay())) }

    LaunchedEffect(trip.end, trip.completed) {
        while (true) {
            finished = trip.isFinished(publicationDay())
            kotlinx.coroutines.delay(30_000)
        }
    }

    suspend fun load() {
        if (identity == null || !community.configured) return
        loading = true
        error = ""
        try {
            person = community.profile(identity.id)
            if (person != null) {
                published = community.post(trip.id)
                if (!initialized) {
                    story = published?.story.orEmpty()
                    initialized = true
                }
            }
            ready = true
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (failure: Exception) {
            error = communityError(failure)
        } finally {
            loading = false
        }
    }

    LaunchedEffect(trip.id, identity?.id) { load() }
    Page("Publicar viaje", onBack) {
        item {
            Banner(if (finished) "VISTA PREVIA PÚBLICA" else "VIAJE PRIVADO", trip.name,
                "${trip.destination} · Regreso ${displayDate(trip.end)}", if (coverMode == "Incluir") trip.cover else "")
        }
        if (!finished) item { Text("Vuelve al detalle y marca el viaje como terminado cuando hayas regresado.") }
        if (!community.configured) item { Text("La comunidad se activa con la configuración del servidor.") }
        if (identity == null && community.configured) item {
            OutlinedButton(onClick = onAccount) { Text("Iniciar sesión") }
        }
        if (loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (error.isNotBlank()) item {
            Text(error, color = MaterialTheme.colorScheme.error)
            if (!ready) TextButton(onClick = { scope.launch { load() } }) { Text("Reintentar") }
        }
        if (ready && person == null) item {
            Text("Crea tu nombre de usuario y guarda tu perfil para publicar.")
            OutlinedButton(onClick = onEditProfile) { Text("Crear perfil público") }
        }
        if (ready && person != null && finished) {
            item {
                SectionTitle("Tu resumen público", "Se compartirán el título, el destino y la fecha de regreso. Puedes añadir un texto y elegir si incluyes la portada.")
            }
            item { OutlinedTextField(story, { if (it.length <= 1400) story = it }, Modifier.fillMaxWidth(),
                enabled = !loading, label = { Text("Historia pública (opcional)") }, minLines = 3,
                supportingText = { Text("${story.length}/1400") }) }
            if (trip.cover.isNotBlank() || published?.cover?.isNotBlank() == true) item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (coverMode == "Conservar" && published?.cover?.isNotBlank() == true) {
                        RemotePhoto(published?.cover.orEmpty(), Modifier.fillMaxWidth().height(150.dp),
                            "Portada actualmente publicada")
                    }
                    val options = buildList {
                        if (published?.cover?.isNotBlank() == true) add("Conservar" to "Conservar portada publicada")
                        if (trip.cover.isNotBlank()) add("Incluir" to "Usar portada del viaje")
                        add("Quitar" to "Publicar sin portada")
                    }
                    options.forEach { (value, label) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val checked = coverMode == value ||
                                (value == "Quitar" && coverMode == "Conservar" && published?.cover.isNullOrBlank())
                            RadioButton(selected = checked, onClick = { coverMode = value }, enabled = !loading)
                            Text(label)
                        }
                    }
                }
            }
            item {
                Button(enabled = !loading, modifier = Modifier.fillMaxWidth(), onClick = { confirming = true }) {
                    Text(if (published == null) "Publicar resumen" else "Actualizar publicación")
                }
            }
        }
    }
    if (confirming) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text("¿Publicar en tu perfil?") },
        text = { Text("Cualquiera que visite la comunidad podrá ver este resumen y tu perfil. Puedes retirarlo desde tu perfil.") },
        confirmButton = { TextButton(onClick = {
            confirming = false
            loading = true
            scope.launch {
                try {
                    if (!trip.isFinished(publicationDay())) {
                        finished = false
                        return@launch
                    }
                    val image = when (coverMode) {
                        "Incluir" -> publicImage(context, trip.cover, avatar = false)
                        "Quitar" -> ""
                        else -> published?.cover.orEmpty()
                    }
                    community.publish(trip.id, trip.name, trip.destination, trip.end, story.trim(), image)
                    onBack()
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (failure: Exception) {
                    error = communityError(failure)
                } finally {
                    loading = false
                }
            }
        }) { Text("Publicar") } },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text("Cancelar") } },
    )
}

@Composable
internal fun Avatar(profile: PublicProfile, modifier: Modifier) {
    Box(modifier.border(1.5.dp, Brush.linearGradient(listOf(Color(0xFF3CD9F7), Color(0xFF9D80FF))), CircleShape)
        .padding(3.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center) {
        Text(profile.name.take(1).uppercase(), color = MaterialTheme.colorScheme.onPrimaryContainer)
        if (profile.avatar.isNotEmpty()) RemotePhoto(profile.avatar, Modifier.matchParentSize(),
            "Foto de @${profile.username}")
    }
}

@Composable
internal fun RemotePhoto(encoded: String, modifier: Modifier, description: String) {
    val bitmap by produceState<android.graphics.Bitmap?>(null, encoded) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                val bytes = Base64.decode(encoded, Base64.DEFAULT)
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                if (bounds.outWidth !in 1..720 || bounds.outHeight !in 1..720) null
                else BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
    }
    bitmap?.let { Image(it.asImageBitmap(), description, modifier, contentScale = ContentScale.Crop) }
}

