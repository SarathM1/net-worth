// ┌──────────────────────────────────────────────────────────────────────────────┐
// │ SPIKE — throwaway. Lives only on branch `spike/drive-file`. Never merge.     │
// │ Answers the wayfinder task "Does drive.file access to the app's Sheet        │
// │ survive a reinstall, a second device, and a Personal-mode Android client?"  │
// │ (#9). Buttons exercise AuthorizationClient + drive.file against the real    │
// │ Sheets/Drive REST APIs and log every response (also to logcat tag "Spike"). │
// │   adb logcat -s Spike                                                        │
// └──────────────────────────────────────────────────────────────────────────────┘
package io.github.sarathm1.networth

import android.accounts.Account
import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
private const val TITLE = "NetWorth spike"
private const val SHEET_MIME = "application/vnd.google-apps.spreadsheet"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MaterialTheme { Spike() } }
    }
}

private class Http(val code: Int, val body: String)

private suspend fun http(method: String, url: String, token: String, json: String? = null): Http = withContext(Dispatchers.IO) {
    val c = URL(url).openConnection() as HttpURLConnection
    c.requestMethod = method
    c.setRequestProperty("Authorization", "Bearer $token")
    if (json != null) {
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.outputStream.use { it.write(json.toByteArray()) }
    }
    val code = c.responseCode
    val body = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
    Http(code, body)
}

@Composable
private fun Spike() {
    val ctx = LocalContext.current
    val activity = ctx as Activity
    val scope = rememberCoroutineScope()
    val log = remember { mutableStateListOf<String>() }
    val prefs = remember { ctx.getSharedPreferences("spike", Context.MODE_PRIVATE) }
    val client = remember { Identity.getAuthorizationClient(activity) }
    val state = remember { object { var token: String? = null; var account: Account? = null; var pending: CompletableDeferred<AuthorizationResult>? = null } }
    val device = "${Build.MANUFACTURER} ${Build.MODEL}"

    fun say(s: String) {
        val line = SimpleDateFormat("HH:mm:ss", Locale.ROOT).format(Date()) + "  " + s
        Log.i("Spike", line); log.add(0, line)
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        val d = state.pending ?: return@rememberLauncherForActivityResult
        try { d.complete(client.getAuthorizationResultFromIntent(r.data)) } catch (e: Exception) { d.completeExceptionally(e) }
    }

    suspend fun authorize(build: AuthorizationRequest.Builder.() -> Unit = {}): AuthorizationResult {
        val req = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(DRIVE_FILE))).apply(build).build()
        var res = client.authorize(req).await()
        if (res.hasResolution()) {
            say("authorize → needs UI (consent/account picker)")
            val d = CompletableDeferred<AuthorizationResult>().also { state.pending = it }
            launcher.launch(IntentSenderRequest.Builder(res.pendingIntent!!.intentSender).build())
            res = d.await()
        } else say("authorize → silent (no UI)")
        state.token = res.accessToken
        res.toGoogleSignInAccount()?.account?.let { state.account = it }
        say("token=${res.accessToken?.take(12)}…  scopes=${res.grantedScopes}  account=${state.account?.name}")
        val params = res.tokenResponseParams
        if (params != null && !params.isEmpty) say("tokenResponseParams=" + params.keySet().joinToString { "$it=${params.get(it)}" })
        return res
    }

    fun run(label: String, block: suspend () -> Unit) = scope.launch {
        say("▶ $label")
        try { block() } catch (e: Exception) { say("✗ $label: ${e::class.simpleName}: ${e.message}") }
    }

    suspend fun token() = state.token ?: authorize().accessToken!!

    Scaffold { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(12.dp)) {
            Text("drive.file spike · $device · stored id=${prefs.getString("id", "none")}", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Button(onClick = { run("Authorize drive.file") { authorize() } }) { Text("1 Authorize") }
                Button(onClick = {
                    run("Create Sheet") {
                        val r = http("POST", "https://sheets.googleapis.com/v4/spreadsheets", token(), """{"properties":{"title":"$TITLE"}}""")
                        say("create ${r.code}: ${r.body.take(300)}")
                        Regex("\"spreadsheetId\":\\s*\"([^\"]+)\"").find(r.body)?.groupValues?.get(1)?.let { prefs.edit().putString("id", it).apply(); say("stored id=$it") }
                    }
                }) { Text("2 Create") }
                Button(onClick = {
                    run("Find via Drive files.list") {
                        val q = URLEncoder.encode("name='$TITLE' and mimeType='$SHEET_MIME' and trashed=false", "UTF-8")
                        val r = http("GET", "https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id,name,createdTime,owners(emailAddress))", token())
                        say("list ${r.code}: ${r.body.replace("\n", " ").take(600)}")
                        Regex("\"id\":\\s*\"([^\"]+)\"").find(r.body)?.groupValues?.get(1)?.let { prefs.edit().putString("id", it).apply(); say("stored id=$it") }
                    }
                }) { Text("3 Find") }
                OutlinedButton(onClick = {
                    run("List ALL visible files (no query)") {
                        val r = http("GET", "https://www.googleapis.com/drive/v3/files?fields=files(id,name,trashed,mimeType,createdTime)&includeItemsFromAllDrives=false", token())
                        say("all ${r.code}: ${r.body.replace("\n", " ").replace(Regex("\\s+"), " ").take(900)}")
                    }
                }) { Text("All") }
                Button(onClick = {
                    run("Append row") {
                        val id = prefs.getString("id", null) ?: error("no id — Create or Find first")
                        val now = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date())
                        val r = http("POST", "https://sheets.googleapis.com/v4/spreadsheets/$id/values/A:B:append?valueInputOption=RAW", token(), """{"values":[["$device","$now"]]}""")
                        say("append ${r.code}: ${r.body.replace("\n", " ").take(300)}")
                    }
                }) { Text("4 Write") }
                Button(onClick = {
                    run("Read A1:B20") {
                        val id = prefs.getString("id", null) ?: error("no id — Create or Find first")
                        val r = http("GET", "https://sheets.googleapis.com/v4/spreadsheets/$id/values/A1:B20", token())
                        say("read ${r.code}: ${r.body.replace("\n", " ").take(600)}")
                    }
                }) { Text("5 Read") }
                OutlinedButton(onClick = {
                    run("Picker (PICKER_OAUTH_TRIGGER)") {
                        val res = authorize {
                            addResourceParameter(AuthorizationRequest.ResourceParameter.PICKER_OAUTH_TRIGGER, "true")
                            addResourceParameter(AuthorizationRequest.ResourceParameter.PICKER_MIMETYPES, SHEET_MIME)
                            setOptOutIncludingGrantedScopes(true)
                            setPrompt(AuthorizationRequest.Prompt.CONSENT)
                        }
                        val ids = res.tokenResponseParams?.get("picked_file_ids")
                        say("picked_file_ids=$ids")
                        ids?.toString()?.trim('[', ']')?.split(',')?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }
                            ?.let { prefs.edit().putString("id", it).apply(); say("stored id=$it") }
                    }
                }) { Text("Pick") }
                OutlinedButton(onClick = {
                    run("Clear cached token") {
                        state.token?.let { client.clearToken(ClearTokenRequest.builder().setToken(it).build()).await() }
                        state.token = null; say("token cleared")
                    }
                }) { Text("Clear token") }
                OutlinedButton(onClick = {
                    run("Forget stored id") { prefs.edit().remove("id").apply(); say("id forgotten") }
                }) { Text("Forget id") }
                OutlinedButton(onClick = {
                    run("Revoke access") {
                        // drive.file alone returns no account; Drive about.user gives the email.
                        val acct = state.account ?: run {
                            val r = http("GET", "https://www.googleapis.com/drive/v3/about?fields=user(emailAddress)", token())
                            val email = Regex("\"emailAddress\":\\s*\"([^\"]+)\"").find(r.body)?.groupValues?.get(1) ?: error("about ${r.code}")
                            Account(email, "com.google")
                        }
                        client.revokeAccess(RevokeAccessRequest.builder().setAccount(acct).setScopes(listOf(Scope(DRIVE_FILE))).build()).await()
                        state.token = null; say("revoked for ${acct.name}")
                    }
                }) { Text("Revoke") }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(Modifier.fillMaxWidth()) {
                items(log) { Text(it, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(vertical = 2.dp)) }
            }
        }
    }
}
