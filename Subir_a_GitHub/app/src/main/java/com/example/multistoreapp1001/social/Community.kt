package com.example.multistoreapp1001.social

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import com.example.multistoreapp1001.auth.AccountStore
import com.example.multistoreapp1001.auth.AuthError
import com.example.multistoreapp1001.presentation.component.photoBitmap
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class PublicProfile(val username: String, val name: String, val bio: String, val avatar: String)
data class PublicTrip(
    val authorId: String,
    val tripId: String,
    val title: String,
    val destination: String,
    val endDate: String,
    val story: String,
    val cover: String,
    val author: PublicProfile,
)

data class ProfileStats(val posts: Int, val followers: Int, val following: Int, val isFollowing: Boolean)
data class Connection(val id: String, val profile: PublicProfile)
internal const val CONNECTION_PAGE_SIZE = 20

internal const val FEED_PAGE_SIZE = 12
internal val usernamePattern = Regex("[a-z0-9_]{3,24}")

fun publicationDay(): String = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).apply {
    timeZone = TimeZone.getTimeZone("America/Mexico_City")
}.format(Date())

class Community(private val account: AccountStore) {
    val configured get() = account.configured

    suspend fun profile(userId: String): PublicProfile? {
        val result = rows("community_profiles?user_id=eq.${android.net.Uri.encode(userId)}" +
            "&select=username,display_name,bio,avatar&limit=1")
        return result.optJSONObject(0)?.toPublicProfile()
    }

    suspend fun saveProfile(profile: PublicProfile) {
        require(usernamePattern.matches(profile.username))
        account.community("community_profiles?on_conflict=user_id", "POST",
            JSONObject().put("user_id", owner()).put("username", profile.username)
                .put("display_name", profile.name).put("bio", profile.bio).put("avatar", profile.avatar),
            signedIn = true, prefer = "resolution=merge-duplicates,return=minimal")
    }

    suspend fun stats(userId: String): ProfileStats {
        val data = JSONObject(account.community("rpc/community_profile_stats", "POST",
            JSONObject().put("p_user", userId), signedIn = account.profile != null))
        return ProfileStats(data.getInt("posts"), data.getInt("followers"), data.getInt("following"),
            data.getBoolean("is_following"))
    }

    suspend fun connections(userId: String, followers: Boolean, offset: Int): List<Connection> {
        val id = if (followers) "follower_id" else "following_id"
        val filter = if (followers) "following_id" else "follower_id"
        val result = rows("community_follows?$filter=eq.${android.net.Uri.encode(userId)}" +
            "&select=$id,profile:community_profiles!community_follows_${id}_fkey!inner(username,display_name,bio,avatar)" +
            "&order=created_at.desc,$id.asc&limit=$CONNECTION_PAGE_SIZE&offset=$offset")
        return List(result.length()) {
            val row = result.getJSONObject(it)
            Connection(row.getString(id), row.getJSONObject("profile").toPublicProfile())
        }
    }

    suspend fun follow(userId: String, follow: Boolean) {
        val me = owner()
        require(me != userId)
        if (follow) account.community("community_follows?on_conflict=follower_id,following_id", "POST",
            JSONObject().put("follower_id", me).put("following_id", userId), signedIn = true,
            prefer = "resolution=ignore-duplicates,return=minimal")
        else account.community("community_follows?follower_id=eq.${android.net.Uri.encode(me)}" +
            "&following_id=eq.${android.net.Uri.encode(userId)}", "DELETE", signedIn = true, prefer = "return=minimal")
    }

    suspend fun posts(author: String?, offset: Int): List<PublicTrip> {
        val filter = author?.let { "&author_id=eq.${android.net.Uri.encode(it)}" }.orEmpty()
        val result = rows("community_trips?select=$postColumns&order=published_at.desc,author_id.asc,trip_id.asc" +
            "&limit=$FEED_PAGE_SIZE&offset=$offset$filter")
        return List(result.length()) { result.getJSONObject(it).toPublicTrip() }
    }

    suspend fun post(tripId: String): PublicTrip? {
        val result = rows("community_trips?${postFilter(tripId)}&select=$postColumns&limit=1")
        return result.optJSONObject(0)?.toPublicTrip()
    }

    suspend fun publish(tripId: String, title: String, destination: String,
        endDate: String, story: String, cover: String) {
        require(endDate <= publicationDay())
        account.community("community_trips?on_conflict=author_id,trip_id", "POST",
            JSONObject().put("author_id", owner()).put("trip_id", tripId)
                .put("title", title).put("destination", destination)
                .put("end_date", endDate).put("story", story).put("cover", cover).put("completed", true),
            signedIn = true, prefer = "resolution=merge-duplicates,return=minimal")
    }

    suspend fun remove(tripId: String) {
        account.community("community_trips?${postFilter(tripId)}", "DELETE",
            signedIn = true, prefer = "return=minimal")
    }

    private fun owner(): String = account.profile?.id ?: throw AuthError(401, "login_required")

    private fun postFilter(tripId: String) =
        "author_id=eq.${android.net.Uri.encode(owner())}&trip_id=eq.${android.net.Uri.encode(tripId)}"

    private suspend fun rows(path: String) = JSONArray(account.community(path))
}

private const val postColumns =
    "author_id,trip_id,title,destination,end_date,story,cover,community_profiles!inner(username,display_name,bio,avatar)"

private fun JSONObject.toPublicProfile() =
    PublicProfile(getString("username"), getString("display_name"), getString("bio"), getString("avatar"))

private fun JSONObject.toPublicTrip() = PublicTrip(
    getString("author_id"), getString("trip_id"), getString("title"), getString("destination"),
    getString("end_date"), getString("story"), getString("cover"),
    getJSONObject("community_profiles").toPublicProfile(),
)

internal fun communityError(error: Exception): String = when (error) {
    is AuthError -> when {
        error.code == "23505" -> "Ese nombre de usuario ya está ocupado."
        error.code == "PGRST205" || error.code == "42P01" -> "La comunidad todavía no está configurada en el servidor."
        error.status == 401 -> "Inicia sesión de nuevo para continuar."
        error.code == "23503" -> "Guarda tu perfil público antes de publicar o seguir a alguien."
        error.status == 403 -> "El servidor rechazó este cambio. Verifica tu cuenta y la fecha del viaje."
        else -> "No se pudo completar el cambio. Inténtalo de nuevo."
    }
    is IOException -> "No se pudo conectar. Revisa tu conexión y vuelve a intentarlo."
    else -> "No se pudo completar la operación."
}

internal suspend fun publicImage(context: Context, id: String, avatar: Boolean): String =
    withContext(Dispatchers.IO) {
        val original = photoBitmap(context, id) ?: throw IOException("Imagen no disponible")
        val side = if (avatar) 320 else 720
        val limit = if (avatar) 75_000 else 150_000
        val scale = minOf(1.0, side.toDouble() / maxOf(original.width, original.height))
        val small = Bitmap.createScaledBitmap(original, (original.width * scale).toInt().coerceAtLeast(1),
            (original.height * scale).toInt().coerceAtLeast(1), true)
        try {
            val output = ByteArrayOutputStream()
            for (quality in listOf(84, 72, 58, 42, 27)) {
                output.reset()
                if (small.compress(Bitmap.CompressFormat.JPEG, quality, output) && output.size() <= limit) {
                    return@withContext Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                }
            }
            throw IOException("Imagen demasiado grande")
        } finally {
            if (small !== original) small.recycle()
            original.recycle()
        }
    }
