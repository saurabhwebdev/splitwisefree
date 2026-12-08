package com.tabby.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.data.ActivityItem
import com.tabby.app.data.SyncStatus
import com.tabby.app.sync.EventBody
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.Routes
import com.tabby.app.ui.SectionLabel
import com.tabby.app.ui.pressable
import com.tabby.app.ui.theme.Tabby

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(vm: AppViewModel, nav: NavController) {
    val c = Tabby.c
    val groups by vm.groups.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val me = vm.profile.collectAsStateWithLifecycle().value.id
    val items = vm.repo.activity(groups.orEmpty())
    val byDay = items.groupBy { dayLabel(it.event.at) }

    PullToRefreshBox(sync == SyncStatus.Syncing, onRefresh = { vm.refresh() }, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Text("Activity", Modifier.padding(vertical = 14.dp), style = MaterialTheme.typography.headlineMedium, color = c.ink) }
            if (groups != null && items.isEmpty()) item { EmptyState("All quiet", "Expenses and payments from all your groups show up here.") }
            byDay.forEach { (day, list) ->
                item(key = "d$day") { SectionLabel(day, Modifier.padding(top = 10.dp, bottom = 2.dp)) }
                items(list, key = { it.groupId + it.id }) { a -> ActivityRow(a, me) { nav.navigate(Routes.group(a.groupId)) } }
            }
        }
    }
}

@Composable
private fun ActivityRow(a: ActivityItem, me: String, onClick: () -> Unit) {
    val c = Tabby.c
    fun n(id: String) = if (id == me) "You" else a.state.memberName(id)
    val (icon, line, sub) = when (val b = a.event.body) {
        is EventBody.ExpenseAdded -> {
            val share = b.shares[me] ?: 0L
            val mine = when { b.paidBy == me -> "you get back ${Money.format(b.amount - share, true)}"; share > 0 -> "you owe ${Money.format(share, true)}"; else -> "not involved" }
            Triple(categoryIcon(b.category), "${n(a.event.author)} added ${b.title}", "${a.groupName} · ${Money.format(b.amount, true)} · $mine")
        }
        is EventBody.PaymentRecorded -> Triple(Icons.Rounded.SwapHoriz, "${n(b.from)} paid ${n(b.to)} ${Money.format(b.amount, true)}", a.groupName)
        else -> return
    }
    Row(Modifier.fillMaxWidth().pressable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(c.card), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.ink, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(line, style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 2)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = c.ink2, maxLines = 1)
        }
        Text(timeLabel(a.event.at), style = MaterialTheme.typography.labelSmall, color = c.ink2)
    }
}
