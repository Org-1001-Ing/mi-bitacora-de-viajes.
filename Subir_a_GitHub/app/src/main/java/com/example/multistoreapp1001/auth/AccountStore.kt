package com.example.multistoreapp1001.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Properties
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val CALLBACK = "com.example.multistoreapp1001://auth/callback"
private const val EXPIRATION_GRACE = 60L
private const val OAUTH_WINDOW = 10 * 60 * 1000L

enum class Provider(val label: String) { GOOGLE("Google"), FACEBOOK("Facebook"), GITHUB("GitHub") }
data class Profile(val id: String, val email: String, val name: String, val bio: String)

class AccountStore(context: Context) {
    private val vault = SessionVault(context)
    private val config = AuthConfig.load(context)
    private val stored = vault.read()?.takeIf { it.optString("project") == config?.url }
    private var session: JSONObject? = stored?.optJSONObject("session")
    private var pending: JSONObject? = stored?.optJSONObject("pending")
    val configured = config != null
    fun enabled(provider: Provider) = config?.providers?.contains(provider.name.lowercase()) == true
    val emailEnabled = config?.providers?.contains("email") == true

    var profile by mutableStateOf(session?.optJSONObject("user")?.toProfile())
        private set
    val workspaceKey: String? get() = profile?.let { "${config?.url}:${it.id}" }
    var recovering by mutableStateOf(stored?.optBoolean("recovering") == true && profile != null)
        private set
    var busy by mutableStateOf(false)
        private set
    var message by mutableStateOf("")
        private set

    fun beginOAuth(context: Context, provider: Provider) {
        val settings = config ?: return
        if (busy || !enabled(provider)) return
        val verifier = urlBase64(ByteArray(32).also { SecureRandom().nextBytes(it) })
        val challenge = urlBase64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val uri = Uri.parse("${settings.url}/auth/v1/authorize").buildUpon()
            .appendQueryParameter("provider", provider.name.lowercase())
            .appendQueryParameter("redirect_to", CALLBACK)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "s256")
            .build()
        pending = JSONObject().put("verifier", verifier).put("started", System.currentTimeMillis())
        try {
            persist()
            context.startActivity(Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE))
            message = "Completa el acceso en el navegador para volver a la app."
        } catch (_: Exception) {
            pending = null
            runCatching { persist() }
            message = "No se pudo abrir el acceso. Revisa que haya un navegador disponible."
        }
    }

    suspend fun handleCallback(uri: Uri?) {
        if (uri?.scheme != "com.example.multistoreapp1001" || uri.host != "auth" || uri.path != "/callback") return
        val request = pending ?: return
        val age = System.currentTimeMillis() - request.optLong("started")
        val code = uri.getQueryParameter("code")
        perform {
            if (age !in 0..OAUTH_WINDOW || code.isNullOrBlank()) {
                pending = null
                persist()
                message = "El acceso se canceló o expiró. Vuelve a intentarlo."
                return@perform
            }
            val result = call("token?grant_type=pkce",
                body = JSONObject().put("auth_code", code).put("code_verifier", request.getString("verifier")))
            pending = null
            recovering = request.optBoolean("recovery")
            setSession(result)
        }
    }

    suspend fun email(email: String, password: String, register: Boolean) = perform {
        if (!emailEnabled) return@perform
        val payload = JSONObject().put("email", email.trim()).put("password", password)
        val result = call(if (register) "signup" else "token?grant_type=password", body = payload)
        if (result.optString("access_token").isNotEmpty()) {
            pending = null
            recovering = false
            setSession(result)
        }
        else message = "Si la cuenta es nueva, revisa tu correo para confirmarla y luego inicia sesión."
    }

    suspend fun resetPassword(email: String) = perform {
        if (!emailEnabled) return@perform
        val verifier = urlBase64(ByteArray(32).also { SecureRandom().nextBytes(it) })
        val challenge = urlBase64(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val previous = pending
        pending = JSONObject().put("verifier", verifier).put("started", System.currentTimeMillis())
            .put("recovery", true)
        try {
            persist()
            call("recover?redirect_to=${Uri.encode(CALLBACK)}", body = JSONObject()
                .put("email", email.trim()).put("code_challenge", challenge).put("code_challenge_method", "s256"))
            message = "Si existe la cuenta, recibirás un correo. Abre el enlace desde este dispositivo."
        } catch (error: Exception) {
            pending = previous
            runCatching { persist() }
            throw error
        }
    }

    suspend fun changePassword(password: String) = perform {
        if (!recovering) return@perform
        val current = activeSession() ?: return@perform
        val user = call("user", method = "PUT", bearer = current.getString("access_token"),
            body = JSONObject().put("password", password))
        recovering = false
        setSession(JSONObject(current.toString()).put("user", user))
        message = "Contraseña actualizada."
    }

    internal suspend fun community(path: String, method: String = "GET", body: JSONObject? = null,
        signedIn: Boolean = false, prefer: String? = null): String {
        check(configured)
        if (!signedIn) return request("rest/v1/$path", method, body, null, prefer)
        if (busy || recovering) throw AuthError(409, "session_busy")
        busy = true
        try {
            val active = activeSession() ?: throw AuthError(401, "login_required")
            return request("rest/v1/$path", method, body, active.getString("access_token"), prefer)
        } finally {
            busy = false
        }
    }

    suspend fun logout() = perform {
        val token = session?.optString("access_token")
        try {
            if (!token.isNullOrBlank()) call("logout?scope=local", bearer = token)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            message = "Sesión cerrada en este dispositivo."
        } finally {
            vault.clear()
            session = null
            pending = null
            recovering = false
            profile = null
        }
    }

    private suspend fun activeSession(): JSONObject? {
        val current = session ?: return null
        if (current.optLong("expires_at") > System.currentTimeMillis() / 1000 + EXPIRATION_GRACE) return current
        return try {
            call("token?grant_type=refresh_token",
                body = JSONObject().put("refresh_token", current.getString("refresh_token"))).also { setSession(it) }
        } catch (error: AuthError) {
            if (error.status == 400 || error.status == 401) {
                session = null
                profile = null
                recovering = false
                persist()
                message = "Tu sesión expiró. Vuelve a iniciar sesión."
                null
            } else throw error
        }
    }

    private fun setSession(response: JSONObject) {
        val user = response.getJSONObject("user")
        response.remove("provider_token")
        response.remove("provider_refresh_token")
        require(response.getString("access_token").isNotEmpty() && response.getString("refresh_token").isNotEmpty())
        if (response.optLong("expires_at") <= 0L) {
            response.put("expires_at", System.currentTimeMillis() / 1000 + response.optLong("expires_in", 3600))
        }
        val previous = session
        session = response
        try {
            persist()
        } catch (error: Exception) {
            session = previous
            throw error
        }
        profile = user.toProfile()
    }

    private fun persist() {
        vault.write(JSONObject().put("project", config?.url).put("session", session).put("pending", pending)
            .put("recovering", recovering))
    }

    private suspend fun perform(action: suspend () -> Unit) {
        if (busy) return
        busy = true
        message = ""
        try {
            action()
        } catch (error: CancellationException) {
            throw error
        } catch (error: AuthError) {
            message = when (error.code) {
                "invalid_credentials" -> "El correo o la contraseña no coinciden."
                "email_not_confirmed" -> "Confirma tu correo antes de iniciar sesión."
                "weak_password" -> "Elige una contraseña más segura."
                "over_email_send_rate_limit", "over_request_rate_limit" -> "Espera un momento antes de volver a intentarlo."
                else -> "El servicio rechazó la solicitud. Verifica los datos o vuelve a intentarlo."
            }
        } catch (_: IOException) {
            message = "No se pudo conectar con el servicio. Revisa tu conexión."
        } catch (_: Exception) {
            message = "No se pudo completar el acceso. Inténtalo nuevamente."
        } finally {
            busy = false
        }
    }

    private suspend fun call(path: String, method: String = "POST", body: JSONObject? = null,
        bearer: String? = null): JSONObject = request("auth/v1/$path", method, body, bearer)
            .let { if (it.isBlank()) JSONObject() else JSONObject(it) }

    private suspend fun request(path: String, method: String, body: JSONObject?,
        bearer: String?, prefer: String? = null): String = withContext(Dispatchers.IO) {
        val settings = requireNotNull(config)
        val connection = URL("${settings.url}/$path").openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 12000
            connection.readTimeout = 12000
            connection.requestMethod = method
            connection.setRequestProperty("apikey", settings.key)
            connection.setRequestProperty("Accept", "application/json")
            if (prefer != null) connection.setRequestProperty("Prefer", prefer)
            if (bearer != null) connection.setRequestProperty("Authorization", "Bearer $bearer")
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            if (status !in 200..299) {
                val errorBody = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val code = runCatching { JSONObject(errorBody).let { it.optString("error_code", it.optString("code")) } }.getOrDefault("")
                throw AuthError(status, code)
            }
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            response
        } finally {
            connection.disconnect()
        }
    }
}

private fun JSONObject.toProfile(): Profile {
    val metadata = optJSONObject("user_metadata") ?: JSONObject()
    val name = sequenceOf("display_name", "full_name", "name")
        .map { metadata.optString(it) }.firstOrNull { it.isNotBlank() }.orEmpty()
    return Profile(getString("id"), optString("email"), name, metadata.optString("bio"))
}

internal class AuthError(val status: Int, val code: String) : Exception()

private data class AuthConfig(val url: String, val key: String, val providers: Set<String>) {
    companion object {
        fun load(context: Context): AuthConfig? = runCatching {
            val properties = Properties().apply { context.assets.open("auth.properties").use { load(it) } }
            val url = properties.getProperty("url", "").trim().trimEnd('/')
            val key = properties.getProperty("publishableKey", "").trim()
            require(Regex("https://[a-z0-9-]+[.]supabase[.]co").matches(url))
            require(key.startsWith("sb_publishable_") && key.length > 25)
            AuthConfig(url, key, properties.getProperty("providers", "email")
                .split(",").map { it.trim().lowercase() }.toSet())
        }.getOrNull()
    }
}

private fun urlBase64(bytes: ByteArray): String =
    Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

private class SessionVault(context: Context) {
    private val file = AtomicFile(File(context.noBackupFilesDir, "bitacora-account-v2"))
    private val alias = "bitacora-account-v2"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        return (store.getKey(alias, null) as? SecretKey) ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            }.generateKey()
    }

    fun read(): JSONObject? = runCatching {
        val bytes = file.readFully()
        require(bytes.size > 12)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        JSONObject(String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8))
    }.getOrNull()

    fun write(value: JSONObject) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val bytes = cipher.iv + cipher.doFinal(value.toString().toByteArray(Charsets.UTF_8))
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (error: Exception) {
            file.failWrite(stream)
            throw error
        }
    }

    fun clear() = file.delete()
}




