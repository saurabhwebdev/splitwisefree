package com.tabby.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.ChoiceChip
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.ExpenseForm
import com.tabby.app.ui.ExpenseForm.Mode
import com.tabby.app.ui.Routes
import com.tabby.app.ui.SectionLabel
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun AddExpenseScreen(vm: AppViewModel, nav: NavController, group: String, expense: String) {
    val c = Tabby.c
    val h = rememberHaptics()
    val scope = rememberCoroutineScope()
    val groups by vm.groups.collectAsStateWithLifecycle()
    val me = vm.profile.collectAsStateWithLifecycle().value.id
    val gs = groups.orEmpty()
    var gid by rememberSaveable { mutableStateOf(group.ifBlank { gs.maxByOrNull { g -> g.state.expenses.maxOfOrNull { it.at } ?: g.createdAt }?.id.orEmpty() }) }
    LaunchedEffect(gs.isNotEmpty()) { if (gid.isBlank()) gid = gs.maxByOrNull { g -> g.state.expenses.maxOfOrNull { it.at } ?: g.createdAt }?.id.orEmpty() }
    val g = gs.firstOrNull { it.id == gid }

    if (groups != null && gs.isEmpty()) {
        Column(Modifier.fillMaxSize()) {
            TopBar("Add expense", onBack = { nav.popBackStack() })
            EmptyState("Make a group first", "Expenses live in a group, so everyone in it sees the same numbers.")
            Box(Modifier.padding(20.dp)) { BigButton("Go to groups") { nav.popBackStack(); nav.navigate(Routes.GROUPS) } }
        }
        return
    }
    if (g == null) return
    val members = g.state.members
    val editing = g.state.expenses.firstOrNull { it.id == expense }

    var amount by rememberSaveable(gid) { mutableStateOf("") }
    var title by rememberSaveable(gid) { mutableStateOf("") }
    var category by rememberSaveable(gid) { mutableStateOf("food") }
    var paidBy by rememberSaveable(gid) { mutableStateOf(me) }
    var mode by rememberSaveable(gid) { mutableStateOf(Mode.Equal) }
    val people = remember(gid) { mutableStateListOf<String>().apply { addAll(members.map { it.id }) } }
    val inputs = remember(gid) { mutableStateMapOf<String, String>() }
    var error by remember { mutableStateOf<String?>(null) }
    val shake = remember { Animatable(0f) }
    var loaded by rememberSaveable(gid) { mutableStateOf(false) }
    LaunchedEffect(editing?.id) {
        if (editing != null && !loaded) {
            val p = ExpenseForm.prefill(editing)
            amount = p.amount; title = editing.title; category = editing.category; paidBy = editing.paidBy; mode = p.mode
            people.clear(); people.addAll(p.people); inputs.clear(); inputs.putAll(p.inputs); loaded = true
        }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (editing == null) runCatching { focus.requestFocus() } }

    fun save() {
        when (val out = ExpenseForm.build(amount, mode, people.toList(), inputs.toMap())) {
            is ExpenseForm.Out.Err -> {
                error = out.msg; h.reject()
                scope.launch { for (x in listOf(14f, -12f, 8f, -5f, 0f)) shake.animateTo(x) }
            }
            is ExpenseForm.Out.Ok -> {
                h.confirm()
                vm.launch { vm.repo.saveExpense(gid, editing?.id, title, out.amount, paidBy, out.shares, category) }
                nav.popBackStack()
            }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(if (editing != null) "Edit expense" else "Add expense", g.name, onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (group.isBlank() && editing == null && gs.size > 1) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    gs.forEach { x -> ChoiceChip(x.name, x.id == gid) { gid = x.id } }
                }
            }
            // The amount, big and centred, like the design.
            Column(Modifier.fillMaxWidth().offset { IntOffset(shake.value.roundToInt(), 0) }.padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("₹", style = MaterialTheme.typography.displaySmall, color = c.ink2)
                    Spacer(Modifier.width(4.dp))
                    BasicTextField(amount, { v -> if (v.isEmpty() || Money.parse(v) != null) { amount = v; error = null } },
                        Modifier.width(220.dp).focusRequester(focus),
                        textStyle = MaterialTheme.typography.displayLarge.copy(color = c.ink, textAlign = TextAlign.Start),
                        singleLine = true, cursorBrush = SolidColor(c.brand), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        decorationBox = { inner -> Box { if (amount.isEmpty()) Text("0", style = MaterialTheme.typography.displayLarge, color = c.field); inner() } })
                }
                AnimatedVisibility(error != null) { Text(error.orEmpty(), color = c.owe, style = MaterialTheme.typography.bodyMedium) }
            }
            Field(title, { title = it.take(60) }, placeholder = "What was it for?")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                categories.forEach { (k, label) -> ChoiceChip(label, category == k) { category = k } }
            }
            SectionLabel("Paid by")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                members.forEach { m -> ChoiceChip(if (m.id == me) "You" else m.name, paidBy == m.id) { paidBy = m.id } }
            }
            SectionLabel("Split")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Mode.entries.forEach { m -> ChoiceChip(m.label, mode == m) { mode = m; error = null } }
            }
            val total = Money.parse(amount) ?: 0L
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                members.forEach { m ->
                    val on = m.id in people
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).pressable {
                        if (on) people.remove(m.id) else people.add(m.id); error = null
                    }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(24.dp).clip(RoundedCornerShape(8.dp)).background(if (on) c.brand else c.card), contentAlignment = Alignment.Center) {
                            if (on) Icon(Icons.Rounded.Check, null, tint = c.onBrand, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Avatar(m.name, m.id, size = 36.dp, radius = 13.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(if (m.id == me) "You" else m.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c.ink)
                        if (on) when (mode) {
                            Mode.Equal -> Text(if (total > 0 && people.isNotEmpty()) Money.format(total / people.size, true) else "—",
                                style = MaterialTheme.typography.titleSmall, color = c.ink2)
                            else -> MiniField(inputs[m.id].orEmpty(), { inputs[m.id] = it; error = null },
                                suffix = when (mode) { Mode.Percent -> "%"; Mode.Shares -> "×"; else -> "₹" })
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Box(Modifier.navigationBarsPadding().padding(20.dp, 8.dp, 20.dp, 16.dp)) { BigButton(if (editing != null) "Save changes" else "Add expense") { save() } }
    }
}

@Composable
private fun MiniField(value: String, onChange: (String) -> Unit, suffix: String) {
    val c = Tabby.c
    Row(Modifier.width(96.dp).clip(RoundedCornerShape(12.dp)).background(c.card).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(value, { v -> if (v.isEmpty() || Regex("""^\d{0,9}(\.\d{0,2})?$""").matches(v)) onChange(v) }, Modifier.weight(1f),
            textStyle = MaterialTheme.typography.titleSmall.copy(color = c.ink, textAlign = TextAlign.End), singleLine = true,
            cursorBrush = SolidColor(c.brand), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        Spacer(Modifier.width(4.dp))
        Text(suffix, style = MaterialTheme.typography.labelMedium, color = c.ink2)
    }
}
