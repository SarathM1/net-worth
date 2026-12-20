package io.github.sarathm1.networth.sheet

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import android.accounts.Account
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The only scope the app asks for: files it created or the owner picked (ADR 0003). */
private const val DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"

/** A refused request that retrying won't fix by itself. */
class GoogleRefused(val code: Int, message: String) : IOException("Google answered $code: $message")

/**
 * Access tokens from Google Play services, which also keeps them (ADR 0001): the app stores none.
 * Background work only ever asks silently; showing consent needs [connect] from the screen.
 */
class GoogleAccess(private val context: Context) {
    private val client get() = Identity.getAuthorizationClient(context)
    private fun request() = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(DRIVE_FILE))).build()

    /** A token without showing anything, or [SignInNeeded]. */
    suspend fun token(): String {
        val result = client.authorize(request()).await()
        if (result.hasResolution()) throw SignInNeeded()
        return result.accessToken ?: throw SignInNeeded()
    }

    /** Asks for the account and consent if needed. [show] displays Google's screen and returns its result. */
    suspend fun connect(show: suspend (IntentSender) -> Intent?): Boolean {
        var result: AuthorizationResult = client.authorize(request()).await()
        if (result.hasResolution()) {
            val data = show(result.pendingIntent!!.intentSender) ?: return false
            result = client.getAuthorizationResultFromIntent(data)
        }
        return result.accessToken != null
    }

    /**
     * Shows Google's file picker, limited to Sheets, and returns the picked Sheet's ID, or null if
     * the owner backed out. Picking grants `drive.file` access to that one file.
     */
    suspend fun pick(show: suspend (IntentSender) -> Intent?): String? {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_FILE)))
            .setOptOutIncludingGrantedScopes(true)
            .setPrompt(AuthorizationRequest.Prompt.CONSENT)
            .addResourceParameter(AuthorizationRequest.ResourceParameter.PICKER_OAUTH_TRIGGER, "true")
            .addResourceParameter(AuthorizationRequest.ResourceParameter.PICKER_MIMETYPES, "application/vnd.google-apps.spreadsheet")
            .build()
        var result = client.authorize(request).await()
        if (result.hasResolution()) {
            val data = show(result.pendingIntent!!.intentSender) ?: return null
            result = client.getAuthorizationResultFromIntent(data)
        }
        return result.tokenResponseParams?.getString("picked_file_ids")?.split(',')?.map(String::trim)?.firstOrNull(String::isNotEmpty)
    }

    /** Withdraws the app's access to [email]'s Drive. */
    suspend fun revoke(email: String?) {
        val request = RevokeAccessRequest.builder().setScopes(listOf(Scope(DRIVE_FILE)))
        email?.let { request.setAccount(Account(it, "com.google")) }
        client.revokeAccess(request.build()).await()
    }

    /** The signed-in account's address; `drive.file` alone doesn't give it, Drive's `about` does. */
    suspend fun email(): String = JSONObject(call("GET", "https://www.googleapis.com/drive/v3/about?fields=user(emailAddress)")).getJSONObject("user").getString("emailAddress")

    /** One authorised JSON call. A stale token is dropped so the next try gets a fresh one. */
    suspend fun call(method: String, url: String, body: JSONObject? = null): String {
        val token = token()
        return withContext(Dispatchers.IO) {
            val c = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = if (method == "PATCH") "POST" else method
                if (method == "PATCH") setRequestProperty("X-HTTP-Method-Override", "PATCH")
                setRequestProperty("Authorization", "Bearer $token")
                connectTimeout = 20_000; readTimeout = 60_000
            }
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val code = c.responseCode
            val text = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            when {
                code == 401 -> { client.clearToken(ClearTokenRequest.builder().setToken(token).build()).await(); throw IOException("token expired") }
                code >= 500 || code == 429 -> throw IOException("Google answered $code")
                code >= 400 -> throw GoogleRefused(code, text.take(300))
                else -> text
            }
        }
    }
}
