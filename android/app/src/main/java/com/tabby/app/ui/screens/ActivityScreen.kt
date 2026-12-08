package com.tabby.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.data.ActivityItem
import com.tabby.app.data.SyncStatus
import com.tabby.app.sync.EventBody
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.Ico
import com.tabby.app.ui.Routes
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
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Activity", Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge, color = c.ink)
                    SyncPill(sync)
                }
            }
            if (groups != null && items.isEmpty()) item { EmptyState("All quiet", "Expenses and payments from all your groups show up here.") }
            byDay.forEach { (day, list) ->
                item(key = "d$day") { Text(day, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = c.ink2) }
                items(list, key = { it.groupId + it.id }) { a -> ActivityRow(a, me) { nav.navigate(Routes.group(a.groupId)) } }
            }
        }
    }
}

@Composable
fun SyncPill(s: SyncStatus) {
    val c = Tabby.c
    val (bg, fg, text) = when (s) {
        SyncStatus.Syncing -> Triple(c.brandSoft, c.brandText, "Syncing…")
        SyncStatus.Synced -> Triple(c.owedSoft, c.owed, "Synced just now")
        SyncStatus.Offline -> Triple(c.card, c.ink2, "Offline, saved here")
        SyncStatus.Idle -> Triple(c.card, c.ink2, "On this phone")
    }
    Row(Modifier.clip(CircleShape).background(bg).padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(fg))
        Spacer(Modifier.width(6.dp))
        Text(text, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
    }
}

@Composable
private fun ActivityRow(a: ActivityItem, me: String, onClick: () -> Unit) {
    val c = Tabby.c
    fun n(id: String) = if (id == me) "You" else a.state.memberName(id).substringBefore(' ')
    val b = a.event.body
    val time = timeLabel(a.event.at).lowercase()
    val bold = SpanStyle(fontWeight = FontWeight.SemiBold, color = c.ink)
    val text = buildAnnotatedString {
        when (b) {
            is EventBody.ExpenseAdded -> {
                withStyle(bold) { append(n(a.event.author)) }; append(" added "); withStyle(bold) { append(b.title) }; append(" in ${a.groupName}\n")
                val share = b.shares[me] ?: 0L
                when {
                    b.paidBy == me && b.amount - share > 0 -> withStyle(SpanStyle(color = c.owed, fontWeight = FontWeight.SemiBold)) { append("You get back ${Money.format(b.amount - share, true)}") }
                    b.paidBy != me && share > 0 -> withStyle(SpanStyle(color = c.owe, fontWeight = FontWeight.SemiBold)) { append("You owe ${Money.format(share, true)}") }
                    else -> withStyle(SpanStyle(color = c.ink2)) { append("${Money.format(b.amount, true)} · ${if (me in b.shares) "just you" else "not involved"}") }
                }
            }
            is EventBody.PaymentRecorded -> {
                val confirmed = a.state.payments.firstOrNull { it.id == b.paymentId }?.confirmed == true
                withStyle(bold) { append(n(b.from)) }; append(" paid ${if (b.to == me) "you" else n(b.to)} ${Money.format(b.amount, true)}\n")
                if (confirmed) withStyle(SpanStyle(color = c.owed, fontWeight = FontWeight.SemiBold)) { append("Settled in ${a.groupName}") }
                else withStyle(SpanStyle(color = c.ink2)) { append("Waiting to confirm · ${a.groupName}") }
            }
            else -> return
        }
        withStyle(SpanStyle(color = c.ink2)) { append(" · $time") }
    }
    Row(Modifier.fillMaxWidth().pressable(onClick = onClick)) {
        if (b is EventBody.PaymentRecorded) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(c.owedSoft), contentAlignment = Alignment.Center) {
                Icon(Ico.Check, null, tint = c.owed, modifier = Modifier.size(20.dp))
            }
        } else Avatar(a.authorName, a.event.author, size = 42.dp, radius = 14.dp)
        Spacer(Modifier.width(12.dp))
        Text(text, fontSize = 15.sp, lineHeight = 21.sp, color = c.ink, fontFamily = MaterialTheme.typography.bodyLarge.fontFamily)
    }
}
