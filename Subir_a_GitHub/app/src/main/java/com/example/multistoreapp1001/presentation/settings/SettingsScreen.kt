package com.example.multistoreapp1001.presentation.settings

import android.util.Patterns
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import com.example.multistoreapp1001.social.Community
import com.example.multistoreapp1001.social.PublicProfile
import com.example.multistoreapp1001.social.Avatar
import com.example.multistoreapp1001.data.isFinished
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.multistoreapp1001.auth.AccountStore
import com.example.multistoreapp1001.auth.Provider
import com.example.multistoreapp1001.data.TripStore
import com.example.multistoreapp1001.presentation.component.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(store: TripStore, account: AccountStore, bottomBar: @Composable () -> Unit,
    onEditProfile: () -> Unit, onPublicProfile: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val profile = account.profile
    var mode by rememberSaveable { mutableStateOf("Acceder") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmImport by rememberSaveable { mutableStateOf(false) }
    var importMessage by rememberSaveable { mutableStateOf("") }
    var section by rememberSaveable { mutableStateOf("") }
    var publicProfile by remember { mutableStateOf<PublicProfile?>(null) }
    LaunchedEffect(profile?.id) {
        publicProfile = null
        if (profile != null && account.configured) {
            try {
                publicProfile = Community(account).profile(profile.id)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                publicProfile = null
            }
        }
    }
    val validEmail = Patterns.EMAIL_ADDRESS.matcher(email.trim()).matches()

    Page("Ajustes", bottomBar = bottomBar) {
        item {
            val person = publicProfile ?: PublicProfile("", profile?.name?.ifBlank { "Mi cuenta" } ?: "Viajero invitado", "", "")
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp)) {
                Row(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(
                    MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.secondaryContainer)))
                    .padding(18.dp), horizontalArrangement = Arrangement.spacedBy(13.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Avatar(person, Modifier.size(68.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(person.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(if (person.username.isNotBlank()) "@${person.username}" else profile?.email ?: "Tus viajes empiezan aquí",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item {
            Surface(shape = RoundedCornerShape(26.dp), color = MaterialTheme.colorScheme.surfaceContainerLow,
                shadowElevation = 2.dp) {
                Column(Modifier.padding(horizontal = 15.dp, vertical = 5.dp)) {
                    SettingsRow(Icons.Default.Person, "Cuenta", if (profile == null) "Iniciar sesión o registrarte" else "Editar perfil",
                        onClick = { if (profile != null && !account.recovering) onEditProfile() else section = "Cuenta" })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(Icons.Default.Lock, "Privacidad", "Tus planes y tus publicaciones", lavender = true,
                        onClick = { section = "Privacidad" })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(Icons.Default.Settings, "Apariencia", "${store.theme} · Azul hielo",
                        onClick = { section = "Apariencia" })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(Icons.Default.Lock, "Seguridad", "Cuenta y acceso", lavender = true,
                        onClick = { section = "Seguridad" })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(Icons.Default.DateRange, "Mi resumen", "Viajes, recuerdos y planes",
                        onClick = { section = "Mi resumen" })
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SettingsRow(Icons.Default.Info, "Acerca de Bitácora", "Versión 5.1", lavender = true,
                        onClick = { section = "Acerca de Bitácora" })
                }
            }
        }
        if (account.busy) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (account.message.isNotBlank()) item { Text(account.message, color = MaterialTheme.colorScheme.primary) }
        if (profile != null && account.recovering) {
            item { SectionTitle("Elige una nueva contraseña") }
            item { PasswordField(password, { password = it }, !account.busy) }
            item {
                Button(enabled = password.length >= 8 && !account.busy, onClick = {
                    scope.launch {
                        account.changePassword(password)
                        password = ""
                    }
                }) { Text("Guardar contraseña") }
            }
        } else if (profile != null) {
            if (store.guestTripCount > 0) item {
                Text("Hay ${store.guestTripCount} viajes en el espacio de invitado de este dispositivo.")
                TextButton(onClick = { confirmImport = true }, enabled = !account.busy) {
                    Text("Mover viajes a mi cuenta")
                }
            }
            if (importMessage.isNotEmpty()) item { Text(importMessage) }
        } else {
            if (!account.configured) item {
                Text("Puedes usar la bitácora como invitado. La guía del proyecto explica cómo activar las cuentas y el muro.")
            }
            val providers = Provider.entries.filter(account::enabled)
            if (providers.isNotEmpty()) item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    providers.forEach { provider ->
                        OutlinedButton(onClick = { account.beginOAuth(context, provider) },
                            enabled = !account.busy, modifier = Modifier.fillMaxWidth()) {
                            Text("Continuar con ${provider.label}")
                        }
                    }
                }
            }
            if (account.emailEnabled) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Acceder", "Registrarme", "Recuperar contraseña").forEach { value ->
                            FilterChip(selected = value == mode, onClick = { mode = value; password = "" },
                                enabled = !account.busy, label = { Text(value) })
                        }
                    }
                }
                item { OutlinedTextField(email, { if (it.length <= 254) email = it }, Modifier.fillMaxWidth(),
                    label = { Text("Correo electrónico") }, singleLine = true, enabled = !account.busy,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)) }
                if (mode != "Recuperar contraseña") item { PasswordField(password, { password = it }, !account.busy) }
                item {
                    val resetting = mode == "Recuperar contraseña"
                    val registering = mode == "Registrarme"
                    Button(enabled = validEmail && !account.busy &&
                        (resetting || if (registering) password.length >= 8 else password.isNotEmpty()),
                        modifier = Modifier.fillMaxWidth(), onClick = {
                            scope.launch {
                                if (resetting) account.resetPassword(email) else account.email(email, password, registering)
                                password = ""
                            }
                        }) { Text(if (resetting) "Enviar correo" else if (registering) "Crear cuenta" else "Iniciar sesión") }
                }
            }
        }
        if (profile != null) item {
            FilledTonalButton(enabled = !account.busy, modifier = Modifier.fillMaxWidth(),
                onClick = { scope.launch { account.logout() } }) { Text("Cerrar sesión") }
        }
    }
    if (section.isNotBlank()) AlertDialog(
        onDismissRequest = { section = "" },
        title = { Text(section) },
        text = {
            if (section == "Apariencia") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Elige la apariencia de tu bitácora.")
                    listOf("Sistema", "Claro", "Oscuro").forEach { theme ->
                        Row(Modifier.fillMaxWidth().clickable { store.changeTheme(theme) }
                            .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(store.theme == theme, onClick = { store.changeTheme(theme) })
                            Box(Modifier.size(31.dp).background(
                                if (theme == "Oscuro") Color(0xFF202741) else Color(0xFFE5EEFF),
                                RoundedCornerShape(8.dp)))
                            Text(theme, modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
            } else {
                Text(when (section) {
                    "Privacidad" -> "Tus viajes, itinerarios, gastos y fotos se guardan en el espacio privado de esta cuenta en el teléfono. Solo el resumen que confirmes al publicar aparece junto a tu perfil público. Puedes retirar una publicación desde tu perfil. Tus seguidores y seguidos son públicos; solo tú puedes decidir a quién sigues."
                    "Seguridad" -> if (profile == null) "Puedes acceder con los métodos disponibles más abajo. La sesión de tu cuenta se almacena cifrada en el dispositivo."
                        else "Has iniciado sesión como ${profile.email.ifBlank { profile.name }}. Tu sesión se almacena cifrada. Al cerrar sesión se ocultan los viajes de tu cuenta en este dispositivo."
                    "Mi resumen" -> "${store.trips.size} viajes guardados · ${store.trips.count { it.isFinished() }} terminados · ${store.trips.sumOf { it.entries.size }} recuerdos · ${store.trips.sumOf { it.activities.count { plan -> plan.done } }} actividades realizadas."
                    "Cuenta" -> "Encuentra los métodos disponibles para iniciar sesión o registrarte debajo de esta tarjeta."
                    else -> "Bitácora 5.1\nTu espacio para planear viajes, guardar recuerdos y compartir historias.\nApariencia azul hielo y lavanda."
                })
            }
        },
        confirmButton = { TextButton(onClick = { section = "" }) { Text("Listo") } },
    )
    if (confirmImport) AlertDialog(onDismissRequest = { confirmImport = false },
        title = { Text("¿Mover viajes de invitado?") },
        text = { Text("Confirma que son tuyos. Se guardarán en el espacio privado de tu cuenta en este dispositivo.") },
        confirmButton = { TextButton(onClick = {
            confirmImport = false
            importMessage = if (store.claimGuestTrips()) "Viajes movidos a tu espacio privado."
                else "No se pudieron mover los viajes. Inténtalo nuevamente."
        }) { Text("Mover viajes") } },
        dismissButton = { TextButton(onClick = { confirmImport = false }) { Text("Cancelar") } })
}

@Composable
private fun PasswordField(value: String, onChange: (String) -> Unit, enabled: Boolean) {
    OutlinedTextField(value, { if (it.length <= 128) onChange(it) }, Modifier.fillMaxWidth(),
        label = { Text("Contraseña") }, singleLine = true, enabled = enabled,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
}


@Composable
private fun SettingsRow(icon: ImageVector, title: String, subtitle: String,
    lavender: Boolean = false, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(41.dp).background(
            if (lavender) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
            RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(23.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
