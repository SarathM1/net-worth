package io.github.sarathm1.networth.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import io.github.sarathm1.networth.ui.theme.LedgerType
import io.github.sarathm1.networth.ui.theme.LocalLedgerColors

/** Left and right page margin. */
val PageMargin = 24.dp

/** Hairline between rows; [heavy] under a section heading. */
@Composable
fun Rule(heavy: Boolean = false) {
    val p = LocalLedgerColors.current
    Box(Modifier.fillMaxWidth().height(if (heavy) 2.dp else 1.dp).background(if (heavy) p.ink else p.rule))
}

@Composable
fun LedgerTopBar(title: String, onBack: (() -> Unit)?, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) GlyphButton("←", "Back", onClick = onBack) else Spacer(Modifier.width(16.dp))
        Text(title, style = LedgerType.serif(24f), modifier = Modifier.weight(1f).semantics { heading() })
        if (action != null) TextAction(action, Modifier.padding(horizontal = 16.dp), onClick = onAction)
    }
}

/** A single-character button with a 48dp target and a spoken [label]. */
@Composable
fun GlyphButton(glyph: String, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    Box(
        Modifier.size(48.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Text(glyph, style = MaterialTheme.typography.titleLarge.copy(fontFamily = MaterialTheme.typography.bodyLarge.fontFamily), color = if (enabled) p.ink else p.rule) }
}

@Composable
fun TextAction(text: String, modifier: Modifier = Modifier, owe: Boolean = false, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    Box(modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.CenterStart) {
        Text(text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold), color = if (owe) p.owe else p.ink)
    }
}

/** Square-cornered primary button. */
@Composable
fun InkButton(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, outlined: Boolean = false, onClick: () -> Unit) {
    val p = LocalLedgerColors.current
    val fill = when { outlined -> Modifier.border(1.dp, p.ink); enabled -> Modifier.background(p.ink); else -> Modifier.background(p.rule) }
    Box(
        modifier.fillMaxWidth().heightIn(min = 56.dp).then(fill).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = when { outlined -> p.ink; enabled -> p.paper; else -> p.muted },
        )
    }
}

/** The page's one main action, pinned below its scrolling content. */
@Composable
fun PinnedAction(text: String, enabled: Boolean = true, onClick: () -> Unit) =
    InkButton(text, Modifier.padding(horizontal = PageMargin, vertical = 16.dp), enabled, onClick = onClick)

@Composable
fun SectionHeading(title: String, aside: String = "") {
    Column(Modifier.padding(top = 28.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(title, style = LedgerType.serif(24f), modifier = Modifier.weight(1f).semantics { heading() })
            Text(aside, style = MaterialTheme.typography.bodyMedium, color = LocalLedgerColors.current.muted)
        }
        Spacer(Modifier.height(10.dp))
        Rule(heavy = true)
    }
}

/** A ruled list row: text on the left, [trailing] on the right. Tappable when [onClick] is set. */
@Composable
fun LedgerRow(onClick: (() -> Unit)? = null, trailing: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier) {
        Row(Modifier.fillMaxWidth().defaultMinSize(minHeight = 64.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), content = content)
            trailing()
        }
        Rule()
    }
}

@Composable
fun Chevron() = Text("›", style = MaterialTheme.typography.titleLarge, color = LocalLedgerColors.current.muted, modifier = Modifier.padding(start = 12.dp))

/** ↑ ↓ buttons shown on a row in reorder mode. */
@Composable
fun MoveButtons(name: String, first: Boolean, last: Boolean, onUp: () -> Unit, onDown: () -> Unit) {
    GlyphButton("↑", "Move $name up", enabled = !first, onClick = onUp)
    GlyphButton("↓", "Move $name down", enabled = !last, onClick = onDown)
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) =
    Text(text, style = MaterialTheme.typography.bodyMedium, color = LocalLedgerColors.current.muted, modifier = modifier)

/** Underlined text field with a small-caps label. */
@Composable
fun LedgerField(label: String, value: String, onChange: (String) -> Unit, hint: String = "", modifier: Modifier = Modifier) {
    val p = LocalLedgerColors.current
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        BasicTextField(
            value, onChange, singleLine = true,
            textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal, color = p.ink),
            cursorBrush = SolidColor(p.ink),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
            decorationBox = { field ->
                Column {
                    Text(label.uppercase(), style = LedgerType.caps())
                    Box(Modifier.fillMaxWidth().heightIn(min = 40.dp), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal), color = p.muted.copy(alpha = 0.6f))
                        field()
                    }
                }
            },
        )
        Rule()
    }
}
