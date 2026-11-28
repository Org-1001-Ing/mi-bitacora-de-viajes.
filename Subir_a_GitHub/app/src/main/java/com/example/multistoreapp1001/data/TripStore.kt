package com.example.multistoreapp1001.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

fun newId(): String = UUID.randomUUID().toString()

data class Activity(val id: String = newId(), val title: String, val done: Boolean = false,
    val day: String = "", val time: String = "")
data class Entry(val id: String = newId(), val title: String, val text: String,
    val createdAt: Long = System.currentTimeMillis(), val photo: String = "", val day: String = "")
data class Expense(val id: String = newId(), val title: String, val category: String, val cents: Long)
data class PackingItem(val id: String = newId(), val title: String, val packed: Boolean = false)
data class Favorite(val id: String = newId(), val name: String, val location: String)

data class Trip(
    val id: String = newId(),
    val name: String,
    val destination: String,
    val start: String,
    val end: String,
    val budget: String,
    val activities: List<Activity> = emptyList(),
    val entries: List<Entry> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val packing: List<PackingItem> = emptyList(),
    val cover: String = "",
    val completed: Boolean = false,
) {
    val spentCents: Long get() = expenses.sumOf { it.cents }
}

class TripStore(private val context: Context, private val owner: String? = null) {
    private val prefs = context.getSharedPreferences("travel_diary", Context.MODE_PRIVATE)

    private val tripsKey = owner?.let { "trips:$it" } ?: "trips"
    private val favoritesKey = owner?.let { "favorites:$it" } ?: "favorites"
    var trips by mutableStateOf(readTrips(tripsKey))
        private set
    var favorites by mutableStateOf(readFavorites(favoritesKey))
        private set
    var guestTripCount by mutableStateOf(if (owner == null) 0 else readTrips("trips").size)
        private set
    var theme by mutableStateOf(prefs.getString("theme", "Sistema") ?: "Sistema")
        private set

    fun claimGuestTrips(): Boolean {
        if (owner == null) return false
        val guest = readTrips("trips")
        if (guest.isEmpty()) return true
        if (guest.any { local -> trips.any { it.id == local.id } }) return false
        val merged = trips + guest
        if (!prefs.edit().putString(tripsKey, JSONArray(merged.map { it.toJson() }).toString())
                .remove("trips").commit()) return false
        trips = merged
        guestTripCount = 0
        return true
    }

    private fun readTrips(key: String): List<Trip> =
        JSONArray(prefs.getString(key, "[]") ?: "[]").objects().map { it.toTrip() }

    private fun readFavorites(key: String): List<Favorite> =
        JSONArray(prefs.getString(key, "[]") ?: "[]").objects().map {
            Favorite(it.getString("id"), it.getString("name"), it.getString("location"))
        }

    fun changeTheme(value: String) {
        theme = value
        prefs.edit().putString("theme", value).apply()
    }

    fun saveFavorite(place: Favorite): Boolean = persistFavorites(
        favorites.filterNot { it.id == place.id } + place,
    )

    fun deleteFavorite(id: String): Boolean = persistFavorites(favorites.filterNot { it.id == id })

    private fun persistFavorites(updated: List<Favorite>): Boolean {
        val json = JSONArray(updated.map { JSONObject().put("id", it.id)
            .put("name", it.name).put("location", it.location) })
        if (!prefs.edit().putString(favoritesKey, json.toString()).commit()) return false
        favorites = updated
        return true
    }

    fun save(trip: Trip): Boolean {
        val updated = if (trips.any { it.id == trip.id }) {
            trips.map { if (it.id == trip.id) trip else it }
        } else {
            listOf(trip) + trips
        }
        return persist(updated)
    }

    fun finish(id: String, day: String = today()): Boolean {
        val trip = trips.find { it.id == id } ?: return false
        if (trip.start > day) return false
        return save(trip.copy(end = minOf(trip.end, day), completed = true))
    }

    fun delete(id: String): Boolean = persist(trips.filterNot { it.id == id })

    private fun persist(updated: List<Trip>): Boolean {
        val json = JSONArray(updated.map { it.toJson() })
        if (!prefs.edit().putString(tripsKey, json.toString()).commit()) return false
        val discardedPhotos = trips.photoIds() - updated.photoIds()
        trips = updated
        discardedPhotos.forEach { id -> runCatching { photoFile(context, id).delete() } }
        return true
    }
}

internal fun photoFile(context: Context, id: String): File =
    File(File(context.filesDir, "travel_photos"), "${UUID.fromString(id)}.jpg")

private fun List<Trip>.photoIds(): Set<String> = flatMap { trip ->
    listOf(trip.cover) + trip.entries.map { it.photo }
}.filter { it.isNotBlank() }.toSet()

private fun Trip.toJson() = JSONObject()
    .put("id", id).put("name", name).put("destination", destination)
    .put("start", start).put("end", end).put("budget", budget).put("cover", cover).put("completed", completed)
    .put("activities", JSONArray(activities.map {
        JSONObject().put("id", it.id).put("title", it.title).put("done", it.done)
            .put("day", it.day).put("time", it.time)
    }))
    .put("entries", JSONArray(entries.map {
        JSONObject().put("id", it.id).put("title", it.title).put("text", it.text)
            .put("createdAt", it.createdAt).put("photo", it.photo).put("day", it.day)
    }))
    .put("expenses", JSONArray(expenses.map {
        JSONObject().put("id", it.id).put("title", it.title)
            .put("category", it.category).put("cents", it.cents)
    }))
    .put("packing", JSONArray(packing.map {
        JSONObject().put("id", it.id).put("title", it.title).put("packed", it.packed)
    }))

private fun JSONObject.toTrip() = Trip(
    id = getString("id"),
    name = getString("name"),
    destination = getString("destination"),
    start = getString("start"),
    end = getString("end"),
    budget = getString("budget"),
    activities = optJSONArray("activities").objects().map {
        Activity(it.getString("id"), it.getString("title"), it.optBoolean("done"),
            it.optString("day"), it.optString("time"))
    },
    entries = optJSONArray("entries").objects().map {
        Entry(it.getString("id"), it.getString("title"), it.getString("text"),
            it.getLong("createdAt"), it.optString("photo"), it.optString("day"))
    },
    expenses = optJSONArray("expenses").objects().map {
        Expense(it.getString("id"), it.getString("title"), it.getString("category"), it.getLong("cents"))
    },
    packing = optJSONArray("packing").objects().map {
        PackingItem(it.getString("id"), it.getString("title"), it.optBoolean("packed"))
    },
    cover = optString("cover"),
    completed = optBoolean("completed", false),
)

private fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else List(length()) { getJSONObject(it) }



fun Trip.isFinished(day: String = today()): Boolean = end < day || (completed && end <= day)
