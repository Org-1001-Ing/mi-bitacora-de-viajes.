package com.example.multistoreapp1001.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.multistoreapp1001.auth.AccountStore
import com.example.multistoreapp1001.data.Trip
import com.example.multistoreapp1001.data.TripStore
import com.example.multistoreapp1001.presentation.component.Page
import com.example.multistoreapp1001.presentation.diary.DiaryScreen
import com.example.multistoreapp1001.presentation.diary.EntryEditor
import com.example.multistoreapp1001.presentation.explore.ExploreScreen
import com.example.multistoreapp1001.presentation.home.HomeScreen
import com.example.multistoreapp1001.presentation.newtrip.NewTripScreen
import com.example.multistoreapp1001.presentation.planner.ExpenseEditor
import com.example.multistoreapp1001.presentation.planner.ExpensesScreen
import com.example.multistoreapp1001.presentation.planner.PackingScreen
import com.example.multistoreapp1001.presentation.settings.SettingsScreen
import com.example.multistoreapp1001.presentation.tripdetail.ActivityEditor
import com.example.multistoreapp1001.presentation.tripdetail.TripDetailScreen
import com.example.multistoreapp1001.social.Community
import com.example.multistoreapp1001.social.CommunityScreen
import com.example.multistoreapp1001.social.PublicProfileEditor
import com.example.multistoreapp1001.social.PublishScreen

@Composable
fun AppNavHost(nav: NavHostController, store: TripStore, account: AccountStore, openAccount: Boolean = false) {
    val community = remember(account) { Community(account) }
    LaunchedEffect(openAccount, account.recovering) {
        if ((openAccount || account.recovering) && nav.currentDestination?.route == "home") {
            nav.navigate("settings") { launchSingleTop = true }
        }
    }
    val back: () -> Unit = { nav.popBackStack() }
    fun tripFor(route: NavBackStackEntry): Trip? =
        store.trips.firstOrNull { it.id == route.arguments?.getString("tripId") }
    fun savedAndBack(trip: Trip): Boolean {
        if (!store.save(trip)) return false
        back()
        return true
    }

    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(store.trips, { nav.navigate("new") }, { id -> nav.navigate("trip/$id") },
                { id -> nav.navigate("entry/$id/new") }, { RootNav(nav, "home") },
                community = community, onAuthor = { nav.navigate("public-profile/${Uri.encode(it)}") },
                onProfile = { nav.navigate("community") })
        }
        composable("explore") {
            ExploreScreen(store, { destination -> nav.navigate("new?destination=${Uri.encode(destination)}") },
                { RootNav(nav, "explore") })
        }
        composable("saved") {
            ExploreScreen(store, { destination -> nav.navigate("new?destination=${Uri.encode(destination)}") },
                { RootNav(nav, "saved") }, initialFilter = "Favoritos")
        }
        composable("settings") {
            SettingsScreen(store, account, { RootNav(nav, "settings") },
                onEditProfile = { nav.navigate("edit-profile") },
                onPublicProfile = { nav.navigate("public-profile/${Uri.encode(it)}") })
        }
        composable("community") {
            val identity = account.profile
            if (identity == null) {
                Page("Mi perfil", bottomBar = { RootNav(nav, "community") }) {
                    item {
                        com.example.multistoreapp1001.presentation.component.Banner("TU PASAPORTE VIAJERO",
                            "Cada viaje cuenta una historia", "Crea tu perfil para compartir recuerdos y conectar con otros viajeros.")
                        Button(onClick = { nav.navigate("settings") }, modifier = Modifier.fillMaxWidth()) {
                            Text("Iniciar sesión o crear cuenta")
                        }
                    }
                }
            } else {
                CommunityScreen(community, identity.id, author = identity.id,
                    bottomBar = { RootNav(nav, "community") },
                    onAccount = { nav.navigate("settings") },
                    onAuthor = { nav.navigate("public-profile/${Uri.encode(it)}") },
                    onEditProfile = { nav.navigate("edit-profile") }, identity = identity)
            }
        }
        composable("public-profile/{author}") { route ->
            val author = route.arguments?.getString("author")
            if (author == null) MissingItem(back) else CommunityScreen(
                community, account.profile?.id, author, back, onAccount = { nav.navigate("settings") },
                onAuthor = { nav.navigate("public-profile/${Uri.encode(it)}") },
                onEditProfile = { nav.navigate("edit-profile") }, identity = account.profile)
        }
        composable("edit-profile") {
            val identity = account.profile
            if (identity == null || account.recovering) MissingItem(back)
            else PublicProfileEditor(identity, community, back)
        }
        composable("publish/{tripId}") { route ->
            val trip = tripFor(route)
            if (trip == null || account.recovering) MissingItem(back)
            else PublishScreen(trip, account.profile, community, back,
                onAccount = { nav.navigate("settings") }, onEditProfile = { nav.navigate("edit-profile") })
        }
        composable("new?destination={destination}", arguments = listOf(navArgument("destination") {
            type = NavType.StringType
            defaultValue = ""
        })) { route ->
            NewTripScreen(null, back, { trip ->
                if (!store.save(trip)) false else {
                    nav.popBackStack()
                    nav.navigate("trip/${trip.id}")
                    true
                }
            }, initialDestination = route.arguments?.getString("destination").orEmpty())
        }
        composable("trip/{tripId}") { route ->
            val trip = tripFor(route)
            if (trip == null) MissingItem(back) else TripDetailScreen(
                trip = trip,
                onBack = back,
                onDiary = { nav.navigate("diary/${trip.id}") },
                onExpenses = { nav.navigate("expenses/${trip.id}") },
                onPacking = { nav.navigate("packing/${trip.id}") },
                onActivity = { nav.navigate("activity/${trip.id}/$it") },
                onEdit = { nav.navigate("edit/${trip.id}") },
                onPublish = { nav.navigate("publish/${trip.id}") },
                onFinish = { store.finish(trip.id, com.example.multistoreapp1001.social.publicationDay()) },
                onSave = store::save,
                onDelete = {
                    if (!store.delete(trip.id)) false else {
                        back()
                        true
                    }
                },
            )
        }
        composable("edit/{tripId}") { route ->
            val trip = tripFor(route)
            if (trip == null) MissingItem(back) else NewTripScreen(trip, back, ::savedAndBack)
        }
        composable("diary/{tripId}") { route ->
            val trip = tripFor(route)
            if (trip == null) MissingItem(back) else DiaryScreen(
                trip, back, { nav.navigate("entry/${trip.id}/new") },
                { nav.navigate("entry/${trip.id}/$it") }, store::save,
            )
        }
        composable("entry/{tripId}/{entryId}") { route ->
            val trip = tripFor(route)
            val id = route.arguments?.getString("entryId")
            val entry = trip?.entries?.firstOrNull { it.id == id }
            if (trip == null || (entry == null && id != "new")) MissingItem(back)
            else EntryEditor(trip, entry, back) { updated ->
                val entries = if (entry == null) listOf(updated) + trip.entries
                else trip.entries.map { if (it.id == updated.id) updated else it }
                savedAndBack(trip.copy(entries = entries))
            }
        }
        composable("activity/{tripId}/{activityId}") { route ->
            val trip = tripFor(route)
            val id = route.arguments?.getString("activityId")
            val activity = trip?.activities?.firstOrNull { it.id == id }
            if (trip == null || (activity == null && id != "new")) MissingItem(back)
            else ActivityEditor(trip, activity, back) { updated ->
                val activities = if (activity == null) trip.activities + updated
                else trip.activities.map { if (it.id == updated.id) updated else it }
                savedAndBack(trip.copy(activities = activities))
            }
        }
        composable("expenses/{tripId}") { route ->
            val trip = tripFor(route)
            if (trip == null) MissingItem(back)
            else ExpensesScreen(trip, back, { nav.navigate("expense/${trip.id}/$it") }, store::save)
        }
        composable("expense/{tripId}/{expenseId}") { route ->
            val trip = tripFor(route)
            val id = route.arguments?.getString("expenseId")
            val expense = trip?.expenses?.firstOrNull { it.id == id }
            if (trip == null || (expense == null && id != "new")) MissingItem(back)
            else ExpenseEditor(expense, back) { updated ->
                val expenses = if (expense == null) listOf(updated) + trip.expenses
                else trip.expenses.map { if (it.id == updated.id) updated else it }
                savedAndBack(trip.copy(expenses = expenses))
            }
        }
        composable("packing/{tripId}") { route ->
            val trip = tripFor(route)
            if (trip == null) MissingItem(back)
            else PackingScreen(trip, store.trips.filter { it.id != trip.id && it.packing.isNotEmpty() }, back, store::save)
        }
    }
}

private data class RootItem(val route: String, val title: String, val icon: ImageVector)
private val rootItems = listOf(
    RootItem("home", "Inicio", Icons.Default.Home),
    RootItem("explore", "Explorar", Icons.Default.Place),
    RootItem("new", "Crear", Icons.Default.Add),
    RootItem("community", "Perfil", Icons.Default.Person),
    RootItem("settings", "Ajustes", Icons.Default.Settings),
)

@Composable
private fun RootNav(nav: NavHostController, selected: String) {
    Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = .97f),
        shadowElevation = 6.dp, shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)) {
        Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 7.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically) {
            rootItems.forEach { item ->
                val active = item.route == selected
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (item.route == "new") {
                        Box(Modifier.size(52.dp).shadow(5.dp, CircleShape).clip(CircleShape)
                            .background(Brush.verticalGradient(listOf(Color(0xFF7DDFFF), Color(0xFF6378FF))))
                            .clickable { nav.navigate("new") { launchSingleTop = true } },
                            contentAlignment = Alignment.Center) {
                            Icon(item.icon, item.title, tint = Color.White, modifier = Modifier.size(29.dp))
                        }
                    } else {
                        Column(Modifier.clip(RoundedCornerShape(19.dp))
                            .background(if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .clickable {
                                if (!active) nav.navigate(item.route) {
                                    popUpTo("home") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }.padding(horizontal = 9.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(item.icon, null, modifier = Modifier.size(23.dp),
                                tint = MaterialTheme.colorScheme.onSurface)
                            Text(item.title, style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingItem(onBack: () -> Unit) {
    Page("Contenido no disponible", onBack) {
        item { Text("Este registro ya no está disponible.") }
    }
}


