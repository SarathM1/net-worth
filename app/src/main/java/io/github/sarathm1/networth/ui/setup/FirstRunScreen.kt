package io.github.sarathm1.networth.ui.setup

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.sarathm1.networth.ledger.HouseholdLedger
import io.github.sarathm1.networth.ledger.RuleBroken
import io.github.sarathm1.networth.sheet.NotNetWorthSheet
import io.github.sarathm1.networth.sheet.SheetMirror
import io.github.sarathm1.networth.sheet.SheetSummary
import io.github.sarathm1.networth.ui.components.InkButton
import io.github.sarathm1.networth.ui.components.LedgerField
import io.github.sarathm1.networth.ui.components.Note
import io.github.sarathm1.networth.ui.components.PageMargin
import io.github.sarathm1.networth.ui.components.Rule
import io.github.sarathm1.networth.ui.components.TextAction
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** What first-run setup needs from Google's own screens and the phone's lock. */
interface GoogleSteps {
    /** Account choice and consent; the account's email, or null if the owner backed out. */
    suspend fun signIn(): String?

    /** Google's file picker; the picked Sheet, or null. */
    suspend fun pick(): String?

    /** The fingerprint or screen-lock prompt; whether the owner passed it. */
    suspend fun turnOnLock(): Boolean
}

private enum class Page { Doors, Searching, WelcomeBack, NotFound, Lock, Google, Sheet, Phone, Household }

private const val STEPS = 5
private val SAVED = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

/**
 * First launch (decided in #16): two doors. A returning owner signs in and restores in a few taps;
 * a new owner goes through five short steps. Everything here can be changed later in Settings.
 */
@Composable
fun FirstRunScreen(
    ledger: HouseholdLedger,
    mirror: SheetMirror,
    google: GoogleSteps,
    phoneName: String,
    onDone: () -> Unit,
    saveLock: suspend (Boolean) -> Unit = {},
) {
    var page by rememberSaveable { mutableStateOf(Page.Doors) }
    var email by rememberSaveable { mutableStateOf<String?>(null) }
    var found by remember { mutableStateOf<SheetSummary?>(null) }
    var name by rememberSaveable { mutableStateOf(phoneName) }
    var restored by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun run(work: suspend () -> Unit) {
        if (busy) return
        busy = true; problem = null
        scope.launch(NonCancellable) {
            try {
                work()
            } catch (e: NotNetWorthSheet) {
                problem = e.message
            } catch (e: RuleBroken) {
                problem = e.message
            } catch (e: IOException) {
                Log.w("NetWorth", "Setup couldn't reach Google", e)
                problem = "Couldn’t reach Google. Check the connection and try again."
            } catch (e: Exception) {
                Log.w("NetWorth", "Setup failed", e)
                problem = "Google didn’t allow it: ${e.message}"
            } finally { busy = false }
        }
    }

    /** Signs in, then looks for the newest Sheet the app made there. */
    suspend fun signInAndFind(): Boolean {
        val account = google.signIn() ?: return false
        email = account
        mirror.signedIn(account)
        found = mirror.findSheet()?.let { mirror.preview(it) }
        return true
    }

    /** The picked Sheet, summed up, or a message if it isn't a NetWorth Sheet. */
    suspend fun pickSheet(): Boolean {
        val picked = google.pick() ?: return false
        found = mirror.preview(picked)
        return true
    }

    BackHandler(page != Page.Doors) {
        page = when (page) {
            Page.Lock, Page.WelcomeBack, Page.NotFound, Page.Searching -> Page.Doors
            Page.Google -> Page.Lock
            Page.Sheet -> Page.Google
            Page.Phone -> if (restored) Page.Phone else Page.Sheet
            else -> Page.Phone
        }
    }

    when (page) {
        Page.Doors -> Doors(
            onNew = { page = Page.Lock },
            onReturning = {
                page = Page.Searching
                run { page = if (!signInAndFind()) Page.Doors else if (found != null) Page.WelcomeBack else Page.NotFound }
            },
        )
        Page.Searching -> Screen { Title("Looking for your Sheet…") }
        Page.WelcomeBack -> found?.let { sheet ->
            Screen(
                bottom = { InkButton(if (busy) "Restoring…" else "Restore") { run { mirror.renameDevice(name); mirror.restore(sheet.sheetId, email); if (sheet.members > 0) onDone() else page = Page.Household } } },
            ) {
                Title("Welcome back")
                Summary(sheet, email)
                Text("THIS PHONE WILL BE CALLED", style = LedgerType.caps(), modifier = Modifier.padding(top = 24.dp))
                LedgerField("This phone", name, { name = it })
                Note("It becomes the phone that edits.${sheet.lastSavedBy?.let { " $it will see it took over." }.orEmpty()}", Modifier.padding(top = 6.dp))
                TextAction("Use a different Sheet…", Modifier.padding(top = 8.dp)) { run { pickSheet() } }
                Problem(problem)
            }
        }
        Page.NotFound -> Screen {
            Title("No NetWorth Sheet in this Drive")
            Body("Signed in as ${email ?: "your Google account"}. If NetWorth saved somewhere else, such as a Sheet you imported, pick it.")
            Spacer(Modifier.height(24.dp))
            InkButton("Use an existing Sheet…") { run { if (pickSheet()) page = Page.WelcomeBack } }
            Spacer(Modifier.height(12.dp))
            InkButton("Start a new household instead", outlined = true) { page = Page.Lock }
            Problem(problem)
        }

        Page.Lock -> Step(1, bottom = {
            InkButton("Turn on lock") { run { if (google.turnOnLock()) { saveLock(true); page = Page.Google } } }
            Spacer(Modifier.height(12.dp))
            InkButton("Not now", outlined = true) { run { saveLock(false); page = Page.Google } }
        }) {
            Title("Lock the app")
            Body("Your fingerprint or screen lock opens NetWorth. It locks again after a minute away, and is hidden in Recents and screenshots.")
            Rule()
            Note("Change the delay or turn it off any time in Settings → Security.", Modifier.padding(top = 16.dp))
        }
        Page.Google -> Step(2, bottom = {
            InkButton(if (busy) "Connecting…" else "Connect Google account") { run { if (signInAndFind()) page = Page.Sheet } }
        }) {
            Title("Keep a copy in Google Sheets")
            Body("NetWorth saves everything to a Sheet in your Google Drive, so a new phone can restore it all and family can view it. It can only see files it creates or you pick.")
            Problem(problem)
        }
        Page.Sheet -> {
            val sheet = found
            if (sheet != null) Step(3, bottom = {
                InkButton(if (busy) "Restoring…" else "Restore from this Sheet") { run { mirror.restore(sheet.sheetId, email); restored = sheet.members > 0; page = Page.Phone } }
                Spacer(Modifier.height(12.dp))
                InkButton("Start fresh", outlined = true) { run { mirror.startNewSheet(); page = Page.Phone } }
                TextAction("Use a different Sheet…", Modifier.fillMaxWidth().padding(top = 4.dp)) { run { pickSheet() } }
            }) {
                Title("Found your NetWorth Sheet")
                Body("Restore it to carry on with your history on this phone.")
                Summary(sheet, email)
                Note("Start fresh makes a new, empty Sheet. The old one stays in your Drive.", Modifier.padding(top = 16.dp))
                Problem(problem)
            } else Step(3, bottom = {
                InkButton(if (busy) "Creating…" else "Create a new Sheet") { run { mirror.startNewSheet(); page = Page.Phone } }
                TextAction("Use an existing Sheet…", Modifier.fillMaxWidth().padding(top = 4.dp)) { run { pickSheet() } }
            }) {
                Title("Create your Sheet")
                Body("NetWorth makes a Sheet called “NetWorth” in ${email ?: "your Drive"}, and keeps it up to date after every save.")
                Problem(problem)
            }
        }
        Page.Phone -> Step(4, bottom = {
            InkButton(if (restored) "Finish" else "Next") { run { mirror.renameDevice(name); if (restored) onDone() else page = Page.Household } }
        }) {
            Title("Name this phone")
            Body("Only one phone edits NetWorth at a time. If you switch phones, the other one shows this name.")
            LedgerField("This phone", name, { name = it })
        }
        Page.Household -> Household(busy, problem) { names -> run { names.forEach { ledger.addMember(it) }; onDone() } }
    }
}

@Composable
private fun Household(busy: Boolean, problem: String?, onFinish: (List<String>) -> Unit) {
    var you by rememberSaveable { mutableStateOf("") }
    val others = remember { mutableStateListOf<String>() }
    val newest = remember { FocusRequester() }
    var added by remember { mutableStateOf(false) }
    // Typing goes straight into the field just added.
    LaunchedEffect(others.size) { if (added) newest.requestFocus() }
    Step(5, bottom = { InkButton(if (busy) "Finishing…" else "Finish", enabled = you.isNotBlank()) { onFinish(listOf(you) + others.filter(String::isNotBlank)) } }) {
        Title("Who’s in the household?")
        Body("Add the people who own Accounts. Joint Accounts are split between them. You can add more later.")
        LedgerField("Your name", you, { you = it })
        others.forEachIndexed { i, other ->
            LedgerField("Their name", other, { others[i] = it }, modifier = if (i == others.lastIndex) Modifier.focusRequester(newest) else Modifier)
        }
        TextAction("+ Add someone", Modifier.padding(top = 8.dp)) { added = true; others += "" }
        Problem(problem)
    }
}

@Composable
private fun Doors(onNew: () -> Unit, onReturning: () -> Unit) {
    val p = LocalLedgerColors.current
    Screen {
        Text("NetWorth", style = LedgerType.serif(56f), modifier = Modifier.padding(top = 72.dp).semantics { heading() })
        Body("Your household’s net worth, one month at a time.")
        Spacer(Modifier.weight(1f))
        Rule(heavy = true)
        Door("Start a new household", "Begin on this phone, with a copy in Google Sheets.", onNew)
        Door("I’ve used NetWorth before", "Restore your history from your Google Sheet.", onReturning)
        Row(Modifier.padding(top = 20.dp, bottom = 24.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.padding(top = 5.dp).size(8.dp).background(p.gain))
            Note("App lock is on · fingerprint or screen lock. Change it in Settings.", Modifier.padding(start = 8.dp))
        }
    }
}

@Composable
private fun Door(title: String, body: String, onClick: () -> Unit) {
    Column(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = LedgerType.serif(26f))
                Note(body, Modifier.padding(top = 4.dp))
            }
            Text("→", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 16.dp))
        }
        Rule()
    }
}

@Composable
private fun Summary(sheet: SheetSummary, email: String?) {
    Text("GOOGLE SHEET${email?.let { " · ${it.uppercase()}" }.orEmpty()}", style = LedgerType.caps(), modifier = Modifier.padding(top = 24.dp))
    Text("“${sheet.name}”", style = LedgerType.serif(28f), modifier = Modifier.padding(top = 6.dp, bottom = 12.dp))
    Rule(heavy = true)
    Fact("Last saved", sheet.lastSavedAt?.let { SAVED.format(it.atZone(ZoneId.systemDefault())) } ?: "—")
    Fact("Saved by", sheet.lastSavedBy ?: "—")
    Fact("Members", "${sheet.members}")
    Fact("Accounts", "${sheet.accounts}")
    Fact("Months recorded", "${sheet.months}")
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = LocalLedgerColors.current.muted, maxLines = 1)
        Text(value, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.End, modifier = Modifier.weight(1f).padding(start = 16.dp))
    }
    Rule()
}

/** A setup page: scrolling content, with its actions pinned at the bottom. */
@Composable
private fun Screen(bottom: @Composable ColumnScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().imePadding().padding(horizontal = PageMargin)) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), content = content)
        Column(Modifier.padding(vertical = 16.dp), content = bottom)
    }
}

/** One of the new-household steps, with its progress bar. */
@Composable
private fun Step(n: Int, bottom: @Composable ColumnScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalLedgerColors.current
    Screen(bottom) {
        Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(STEPS) { Box(Modifier.weight(1f).height(3.dp).background(if (it < n) p.ink else p.rule)) }
        }
        Text("STEP $n OF $STEPS", style = LedgerType.caps(), modifier = Modifier.padding(top = 12.dp))
        content()
    }
}

@Composable
private fun Title(text: String) = Text(text, style = LedgerType.serif(36f), modifier = Modifier.padding(top = 24.dp).semantics { heading() })

@Composable
private fun Body(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 12.dp, bottom = 20.dp))

@Composable
private fun Problem(text: String?) {
    text?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = LocalLedgerColors.current.owe, modifier = Modifier.padding(top = 12.dp)) }
}
