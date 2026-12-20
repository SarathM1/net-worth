// PROTOTYPE — throwaway (branch prototype/visual-style). Variant A: "Material You".
// Wallpaper-driven dynamic colour, stock Material 3 components, Roboto, tonal cards.
package io.github.sarathm1.networth.prototype

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

private val tnum = TextStyle(fontFeatureSettings = "tnum")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VariantA(dark: Boolean) {
    val ctx = LocalContext.current
    MaterialTheme(colorScheme = if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)) {
        val cs = MaterialTheme.colorScheme
        val ty = MaterialTheme.typography
        Scaffold(
            topBar = {
                TopAppBar(title = {
                    Column {
                        Text("NetWorth", style = ty.titleLarge)
                        Text(Sample.MONTH, style = ty.bodyMedium, color = cs.onSurfaceVariant)
                    }
                })
            },
            floatingActionButton = {
                ExtendedFloatingActionButton(onClick = {}, modifier = Modifier.padding(bottom = SwitcherReserve)) {
                    Text("Update December")
                }
            },
        ) { pad ->
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp,
                    top = pad.calculateTopPadding() + 8.dp,
                    bottom = pad.calculateBottomPadding() + SwitcherReserve + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = cs.primaryContainer)) {
                        Column(Modifier.padding(20.dp)) {
                            Text("Household net worth", style = ty.labelLarge, color = cs.onPrimaryContainer)
                            Text(rupees(Sample.net), style = ty.displaySmall.merge(tnum), color = cs.onPrimaryContainer)
                            Spacer(Modifier.height(8.dp))
                            Box(
                                Modifier.clip(CircleShape).background(cs.tertiaryContainer).padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    "+${rupees(Sample.delta)} (${"%.1f".format(Sample.deltaPct)}%) since November",
                                    style = ty.labelLarge.merge(tnum), color = cs.onTertiaryContainer,
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            LineChart(
                                Sample.history, cs.primary, Modifier.fillMaxWidth().height(96.dp),
                                fill = Brush.verticalGradient(listOf(cs.primary.copy(alpha = .25f), cs.primary.copy(alpha = 0f))),
                                stroke = 2.5.dp, lastDot = cs.primary,
                            )
                        }
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard("Assets", rupees(Sample.totalAssets), cs.onSurface, Modifier.weight(1f))
                        StatCard("Liabilities", "−" + rupees(Sample.totalLiabilities), cs.error, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Sample.members.forEach { m ->
                            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh)) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(40.dp).clip(CircleShape).background(cs.secondaryContainer), contentAlignment = Alignment.Center) {
                                        Text(m.take(1), style = ty.titleMedium, color = cs.onSecondaryContainer)
                                    }
                                    Spacer(Modifier.size(12.dp))
                                    Column {
                                        Text(m, style = ty.labelLarge, color = cs.onSurfaceVariant)
                                        Text(rupees(Sample.memberNet(m)), style = ty.titleMedium.merge(tnum))
                                    }
                                }
                            }
                        }
                    }
                }
                item { Section("Assets", rupees(Sample.totalAssets)) }
                item { AccountGroup(Sample.assets) }
                item { Section("Liabilities", "−" + rupees(Sample.totalLiabilities)) }
                item { AccountGroup(Sample.liabilities) }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    val cs = MaterialTheme.colorScheme
    Card(modifier, colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge.merge(tnum), color = valueColor)
        }
    }
}

@Composable
private fun Section(title: String, total: String) {
    Row(Modifier.fillMaxWidth().padding(top = 12.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.Bottom) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
        Text(total, style = MaterialTheme.typography.labelLarge.merge(tnum), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AccountGroup(items: List<Acct>) {
    val cs = MaterialTheme.colorScheme
    Card(colors = CardDefaults.cardColors(containerColor = cs.surfaceContainer)) {
        items.forEachIndexed { i, a ->
            if (i > 0) HorizontalDivider(Modifier.padding(start = 72.dp), color = cs.outlineVariant)
            ListItem(
                colors = ListItemDefaults.colors(containerColor = cs.surfaceContainer),
                leadingContent = {
                    Box(
                        Modifier.size(40.dp).clip(CircleShape)
                            .background(if (a.side == Side.Asset) cs.primaryContainer else cs.errorContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            a.type.take(1), style = MaterialTheme.typography.titleMedium,
                            color = if (a.side == Side.Asset) cs.onPrimaryContainer else cs.onErrorContainer,
                        )
                    }
                },
                headlineContent = { Text(a.name) },
                supportingContent = { Text("${a.type} · ${a.owner}") },
                trailingContent = {
                    Text(
                        (if (a.side == Side.Liability) "−" else "") + rupees(a.value),
                        style = MaterialTheme.typography.titleSmall.merge(tnum),
                        color = if (a.side == Side.Liability) cs.error else cs.onSurface,
                    )
                },
            )
        }
    }
}
