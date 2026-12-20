// PROTOTYPE — throwaway (branch prototype/first-run). Host + floating switcher (variant · Drive contents · restart · theme).
package io.github.sarathm1.networth.prototype.firstrun

import android.app.Activity
import android.content.pm.ApplicationInfo
import android.graphics.Color as AColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val names = listOf("A" to "Steps", "B" to "One page", "C" to "Straight in")

@Composable
fun FirstRunPrototypeHost(initial: String?) {
    var v by rememberSaveable { mutableIntStateOf(names.indexOfFirst { it.first == initial?.uppercase() }.coerceAtLeast(0)) }
    var forced by rememberSaveable { mutableStateOf<Boolean?>(null) }
    val dark = forced ?: isSystemInDarkTheme()
    var drive by rememberSaveable { mutableStateOf(Drive.Own) }
    var run by rememberSaveable { mutableIntStateOf(0) }
    val activity = LocalContext.current as Activity
    LaunchedEffect(dark) {
        val bar = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
        (activity as ComponentActivity).enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
    }
    io.github.sarathm1.networth.prototype.update.LedgerMaterial(dark) {
        Box(Modifier.fillMaxSize()) {
            key(v, drive, run) {
                val s = remember { Setup(drive) }
                when (v) { 0 -> FirstRunA(s); 1 -> FirstRunB(s); else -> FirstRunC(s) }
            }
            if ((activity.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                val pill = RoundedCornerShape(50)
                Row(
                    Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 8.dp)
                        .shadow(12.dp, pill).clip(pill).background(Color(0xF0101010)).height(48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    @Composable fun seg(t: String, bold: Boolean = false, min: Dp = 40.dp, on: () -> Unit) =
                        Box(Modifier.clickable(onClick = on).height(48.dp).widthIn(min = min).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                            Text(t, color = if (bold) Color(0xFFFFEB3B) else Color.White, fontSize = 13.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium)
                        }
                    seg("‹") { v = (v + 2) % 3 }
                    seg("${names[v].first} · ${names[v].second}", bold = true) { v = (v + 1) % 3 }
                    seg("›") { v = (v + 1) % 3 }
                    Box(Modifier.width(1.dp).height(24.dp).background(Color(0x33FFFFFF)))
                    seg(drive.label) { drive = Drive.entries[(drive.ordinal + 1) % Drive.entries.size] }
                    Box(Modifier.width(1.dp).height(24.dp).background(Color(0x33FFFFFF)))
                    seg("↺") { run++ }
                    Box(Modifier.width(1.dp).height(24.dp).background(Color(0x33FFFFFF)))
                    seg(when (forced) { null -> "Auto"; false -> "Light"; true -> "Dark" }) {
                        forced = when (forced) { null -> false; false -> true; true -> null }
                    }
                }
            }
        }
    }
}
