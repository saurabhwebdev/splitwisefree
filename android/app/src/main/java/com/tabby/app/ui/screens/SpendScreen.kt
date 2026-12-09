package com.tabby.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Insights
import com.tabby.app.core.Money
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.theme.Tabby
import java.text.SimpleDateFormat
import java.util.Locale

/** What you spent each month, your share only, split by category. */
@Composable
fun SpendScreen(vm: AppViewModel, nav: NavController) {
    val c = Tabby.c
    val groups by vm.groups.collectAsStateWithLifecycle()
    val me = vm.profile.collectAsStateWithLifecycle().value.id
    val months = Insights.months(groups.orEmpty().flatMap { g -> g.state.expenses.map { Insights.Row(g.name, it) } }, me)
    val names = categories.toMap()
    fun label(m: String) = runCatching { SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(SimpleDateFormat("yyyy-MM", Locale.US).parse(m)!!) }.getOrDefault(m)

    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        TopBar("Your spending", "Your share of every expense", onBack = { nav.popBackStack() })
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (months.isEmpty()) item { EmptyState("Nothing yet", "Once you share an expense, your monthly spending shows up here.") }
            items(months, key = { it.month }) { m ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.card).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(label(m.month), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = c.ink)
                        Text(Money.format(m.total, true), style = MaterialTheme.typography.titleLarge, color = c.ink)
                    }
                    m.byCategory.entries.sortedByDescending { it.value }.forEach { (cat, v) ->
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(categoryIcon(cat), null, Modifier.size(16.dp), tint = c.ink2)
                                Spacer(Modifier.width(8.dp))
                                Text(names[cat] ?: cat.replaceFirstChar { it.uppercase() }, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = c.ink)
                                Text(Money.format(v, true), style = MaterialTheme.typography.bodyMedium, color = c.ink2)
                            }
                            Spacer(Modifier.height(5.dp))
                            Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(c.bg)) {
                                Box(Modifier.fillMaxWidth((v.toFloat() / m.total).coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(c.brand))
                            }
                        }
                    }
                }
            }
        }
    }
}
