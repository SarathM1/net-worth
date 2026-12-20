package io.github.sarathm1.networth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.sarathm1.networth.ui.shell.AppShell
import io.github.sarathm1.networth.ui.theme.LedgerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge() // mandatory when targeting API 35+; system bars follow the system light/dark setting
        setContent { LedgerTheme { AppShell() } }
    }
}
