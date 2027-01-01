package com.tabby.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.core.Money
import com.tabby.app.sync.Member
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.Avatar
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.ChoiceChip
import com.tabby.app.ui.EmptyState
import com.tabby.app.ui.ExpenseForm
import com.tabby.app.ui.ExpenseForm.Mode
import com.tabby.app.ui.Ico
import com.tabby.app.ui.IconTile
import com.tabby.app.ui.Keypad
import com.tabby.app.ui.Routes
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val hints = mapOf(Mode.Equal to "Everyone ticked pays the same.", Mode.Exact to "Type each person's amount.",
    Mode.Percent to "Split by percentage.", Mode.Shares to "Two plates? Two shares.")

@Composable
fun AddExpenseScreen(vm: AppViewModel, nav: NavController, group: String, expense: String) {
    val c = Tabby.c
    val h = rememberHaptics()
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val groups by vm.groups.collectAsStateWithLifecycle()
    val me = vm.profile.collectAsStateWithLifecycle().value.id
    val gs = groups.orEmpty()
    fun latest() = gs.maxByOrNull { g -> g.state.expenses.maxOfOrNull { it.at } ?: g.createdAt }?.id.orEmpty()
    var gid by rememberSaveable { mutableStateOf(group.ifBlank { latest() }) }
    LaunchedEffect(gs.isNotEmpty()) { if (gid.isBlank()) gid = latest() }
    val g = gs.firstOrNull { it.id == gid }

    if (groups != null && gs.isEmpty()) {
        var creating by remember { mutableStateOf(false) }
        if (creating) CreateGroupDialog(onDismiss = { creating = false }) { name ->
            creating = false
            vm.launch { val id = vm.repo.createGroup(name); nav.popBackStack(); nav.navigate(Routes.group(id)) }
        }
        Column(Modifier.fillMaxSize()) {
            TopBar("Add expense", onBack = { nav.popBackStack() }, close = true)
            EmptyState("Make a group first", "Expenses live in a group, so everyone in it sees the same numbers.")
            Box(Modifier.padding(20.dp)) { BigButton("Start a group") { creating = true } }
        }
        return
    }
    if (g == null) return
    val members = g.state.members
    val editing = g.state.expenses.firstOrNull { it.id == expense }

    var amount by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("food") }
    var paidBy by rememberSaveable(gid) { mutableStateOf(me) }
    var mode by rememberSaveable(gid) { mutableStateOf(Mode.Equal) }
    var splitOpen by rememberSaveable { mutableStateOf(false) }
    val people = remember(gid) { mutableStateListOf<String>().apply { addAll(members.map { it.id }) } }
    val inputs = remember(gid) { mutableStateMapOf<String, String>() }
    var error by remember { mutableStateOf<String?>(null) }
    val shake = remember { Animatable(0f) }
    var loaded by rememberSaveable { mutableStateOf(false) }
    var date by rememberSaveable { mutableStateOf<Long?>(null) }
    var monthly by rememberSaveable { mutableStateOf(false) }
    GroupCurrency(g.state.currency)
    var typingName by remember { mutableStateOf(false) }
    var pickGroup by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(editing?.id) {
        if (editing != null && !loaded) {
            val p = ExpenseForm.prefill(editing)
            amount = p.amount; title = editing.title; category = editing.category; paidBy = editing.paidBy; mode = p.mode; date = editing.at
            people.clear(); people.addAll(p.people); inputs.clear(); inputs.putAll(p.inputs); loaded = true
        }
    }
    val out = ExpenseForm.build(amount, mode, people.toList(), inputs.toMap())
    fun name(id: String) = if (id == me) "You" else members.firstOrNull { it.id == id }?.name?.substringBefore(' ') ?: "Someone"

    fun save() {
        when (out) {
            is ExpenseForm.Out.Err -> {
                error = out.msg; h.reject()
                if (out.msg != "Enter an amount" && splitOpen.not()) splitOpen = true
                scope.launch { for (x in listOf(14f, -12f, 8f, -5f, 0f)) shake.animateTo(x) }
            }
            is ExpenseForm.Out.Ok -> {
                h.confirm()
                val at = date ?: System.currentTimeMillis()
                if (monthly && editing == null) vm.launch {
                    vm.repo.setRecurring(gid, title, out.amount, paidBy, out.shares, category, java.util.Calendar.getInstance().apply { timeInMillis = at }.get(java.util.Calendar.DAY_OF_MONTH), at)
                    vm.repo.fillRecurring()
                } else vm.launch { vm.repo.saveExpense(gid, editing?.id, title, out.amount, paidBy, out.shares, category, date) }
                nav.popBackStack()
            }
        }
    }
    BackHandler(splitOpen) { splitOpen = false }

    AnimatedContent(splitOpen, Modifier.fillMaxSize(), transitionSpec = {
        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
    }, label = "split") { open ->
        if (open) SplitPanel(
            total = Money.parse(amount) ?: 0L, title = title, me = me, members = members, paidBy = paidBy, onPaidBy = { paidBy = it; h.tick() },
            mode = mode, onMode = { error = null; h.tick(); if (it != Mode.Equal) { people.clear(); people.addAll(members.map { m -> m.id }) }
                if (it != mode) { inputs.clear(); if (it == Mode.Shares) members.forEach { m -> inputs[m.id] = "1" } }; mode = it }, people = people, inputs = inputs, out = out,
            onBack = { splitOpen = false }, onDone = { if (out is ExpenseForm.Out.Ok || amount.isBlank()) { splitOpen = false; error = null } else h.reject() },
        ) else Column(Modifier.fillMaxSize().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (short()) 8.dp else 14.dp)) {
            // Everything above the pad scrolls, so nothing is cut off on a small phone.
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(if (short()) 8.dp else 14.dp)) {
            // Close · title · group chip
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Ico.Close, "Close", { nav.popBackStack() })
                    Spacer(Modifier.weight(1f))
                    if (editing != null) IconTile(Ico.Trash, "Delete expense", { confirmDelete = true }) else {
                    val canSwitch = group.isBlank() && editing == null && gs.size > 1
                    Box(Modifier.widthIn(max = 124.dp).height(34.dp).clip(CircleShape).background(c.brandSoft)
                        .pressable(enabled = canSwitch) { focus.clearFocus(); pickGroup = true; h.tick() }
                        .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                        Text(if (canSwitch) "▾ ${g.name}" else g.name, color = c.brandText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    }
                    }
                }
                Text(if (editing != null) "Edit expense" else "Add expense", style = MaterialTheme.typography.titleMedium, fontSize = 17.sp, color = c.ink)
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("What was it for?", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = c.ink2)
                    if (editing == null) Row(Modifier.clip(CircleShape).background(c.brandSoft).pressable { h.tick(); nav.navigate(Routes.scan(gid)) }
                        .padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Ico.Qr, null, tint = c.brandText, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Scan a bill", color = c.brandText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    }
                }
                Field(title, { title = it.take(60) }, placeholder = "Dinner, cab, groceries…", onNext = { focus.clearFocus() }, onFocus = { typingName = it })
            }
            // The amount, big and centred, typed on the pad below.
            Column(Modifier.fillMaxWidth().offset { IntOffset(shake.value.roundToInt(), 0) }, horizontalAlignment = Alignment.CenterHorizontally) {
                // Typing the name covers the pad with the phone's keyboard; tapping the amount brings the pad back.
                Row(Modifier.fillMaxWidth().clickable(interactionSource = null, indication = null, onClickLabel = "Enter the amount") { focus.clearFocus(); h.tick() }
                    .padding(vertical = 6.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(Money.currency.symbol.trim(), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = c.ink2, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    Spacer(Modifier.width(6.dp))
                    Text(Keypad.show(amount), style = MaterialTheme.typography.displayLarge, fontSize = if (short()) 42.sp else if (amount.length > 6) 48.sp else 60.sp, lineHeight = if (short()) 46.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                        color = if (amount.isEmpty()) c.mute else c.ink, maxLines = 1)
                    val blink by rememberInfiniteTransition(label = "caret").animateFloat(1f, 0f, infiniteRepeatable(tween(530), RepeatMode.Reverse), label = "b")
                    if (!typingName) Box(Modifier.padding(start = 4.dp).width(3.dp).height(50.dp).alpha(if (blink > 0.5f) 1f else 0f).clip(RoundedCornerShape(2.dp)).background(c.brand))
                }
                AnimatedVisibility(error != null) { Text(error.orEmpty(), color = c.owe, style = MaterialTheme.typography.bodyMedium) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tile("Paid by", name(paidBy), Modifier.weight(1f)) { focus.clearFocus(); splitOpen = true }
                Tile("Split", when (mode) {
                    Mode.Equal -> if (people.size == members.size) "Equally, ${people.size} ${if (people.size == 1) "person" else "people"}" else "Equally, ${people.size} of ${members.size}"
                    Mode.Exact -> "Exact amounts"; Mode.Percent -> "By percent"; Mode.Shares -> "By shares"
                }, Modifier.weight(1f)) { focus.clearFocus(); splitOpen = true }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.clip(CircleShape).background(c.brandSoft).pressable { pickDate = true; h.tick() }.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Ico.Calendar, null, tint = c.brandText, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(dayLabel(date ?: System.currentTimeMillis()), color = c.brandText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                }
                if (editing == null) SmallChip(if (monthly) "Repeats monthly ✓" else "Repeat monthly", monthly) { monthly = !monthly; h.tick() }
                categories.forEach { (k, label) -> SmallChip(label, category == k) { category = k; h.tick() } }
            }
            }
            Pad { k -> focus.clearFocus(); val n = Keypad.press(amount, k); if (n == amount) h.reject() else h.tick(); amount = n; error = null }
            BigButton(if (out is ExpenseForm.Out.Ok) ExpenseForm.saveLabel(me, paidBy, out.amount, out.shares) else "Save") { save() }
        }
    }
    if (pickGroup) androidx.compose.material3.AlertDialog({ pickGroup = false }, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
        title = { Text("Which group?", color = c.ink) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                gs.forEach { o ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (o.id == gid) c.card else c.bg)
                        .pressable { gid = o.id; pickGroup = false; h.tick() }.padding(horizontal = 12.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(o.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = c.ink, maxLines = 1)
                        if (o.id == gid) Icon(Ico.Check, "Selected", tint = c.ink, modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton({ pickGroup = false }) { Text("Close", color = c.ink2) } })
    if (pickDate) {
        val state = androidx.compose.material3.rememberDatePickerState(
            initialSelectedDateMillis = (date ?: System.currentTimeMillis()).let { it + java.util.TimeZone.getDefault().getOffset(it) },
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= System.currentTimeMillis() + 86_400_000L
            })
        androidx.compose.material3.DatePickerDialog({ pickDate = false },
            confirmButton = { androidx.compose.material3.TextButton({ state.selectedDateMillis?.let { date = pickedDay(it) }; pickDate = false; h.tick() }) { Text("Done", color = c.brandText) } },
            dismissButton = { androidx.compose.material3.TextButton({ pickDate = false }) { Text("Cancel", color = c.ink2) } },
            colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = c.bg)) {
            androidx.compose.material3.DatePicker(state, colors = androidx.compose.material3.DatePickerDefaults.colors(
                containerColor = c.bg, selectedDayContainerColor = c.brand, todayDateBorderColor = c.brand, todayContentColor = c.brandText))
        }
    }
    if (confirmDelete && editing != null) androidx.compose.material3.AlertDialog({ confirmDelete = false }, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
        title = { Text("Delete ${editing.title}?", color = c.ink) },
        text = { Text("It's removed for everyone in ${g.name}, and balances update.", color = c.ink2) },
        confirmButton = { androidx.compose.material3.TextButton({ confirmDelete = false; h.heavy(); vm.launch { vm.repo.deleteExpense(gid, editing.id) }; nav.popBackStack() }) { Text("Delete", color = c.owe) } },
        dismissButton = { androidx.compose.material3.TextButton({ confirmDelete = false }) { Text("Keep", color = c.ink2) } })
}

@Composable
private fun Tile(label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    val c = Tabby.c
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(c.card).pressable(onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(label, fontSize = 12.sp, color = c.ink2, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.ink, maxLines = 1, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
    }
}

@Composable
private fun SmallChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val c = Tabby.c
    Text(text, Modifier.clip(CircleShape).then(if (selected) Modifier.background(c.ink) else Modifier.border(1.dp, c.field, CircleShape))
        .pressable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        color = if (selected) c.bg else c.ink, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
}

/** Small phones: a tighter screen, so "Paid by" and "Split" stay in view above the number pad. */
@Composable
private fun short() = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 700

@Composable
private fun Pad(onKey: (String) -> Unit) {
    val c = Tabby.c
    val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "0", Keypad.DEL)
    Column(verticalArrangement = Arrangement.spacedBy(if (short()) 6.dp else 8.dp)) {
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { k ->
                    Box(Modifier.weight(1f).height(if (short()) 44.dp else 50.dp).clip(RoundedCornerShape(16.dp)).background(c.card).pressable { onKey(k) }, contentAlignment = Alignment.Center) {
                        if (k == Keypad.DEL) Icon(Ico.Backspace, "Delete", tint = c.ink, modifier = Modifier.size(22.dp))
                        else Text(k, fontSize = 22.sp, fontWeight = FontWeight.Medium, color = c.ink, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitPanel(
    total: Long, title: String, me: String, members: List<Member>, paidBy: String, onPaidBy: (String) -> Unit,
    mode: Mode, onMode: (Mode) -> Unit, people: MutableList<String>, inputs: MutableMap<String, String>, out: ExpenseForm.Out,
    onBack: () -> Unit, onDone: () -> Unit,
) {
    val c = Tabby.c
    val h = rememberHaptics()
    val shares = (out as? ExpenseForm.Out.Ok)?.shares.orEmpty()
    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        TopBar("Split ${Money.format(total, true)}", title.ifBlank { null }, onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Who paid?", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    members.sortedBy { it.id != me }.forEach { m -> ChoiceChip(if (m.id == me) "You" else m.name.substringBefore(' '), paidBy == m.id) { onPaidBy(m.id) } }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("How to split?", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Mode.entries.forEach { m ->
                        val on = m == mode
                        Box(Modifier.weight(1f).height(40.dp).then(if (on) Modifier.shadow(2.dp, RoundedCornerShape(14.dp)) else Modifier)
                            .clip(RoundedCornerShape(14.dp)).background(if (on) c.bg else c.card).pressable { onMode(m) }, contentAlignment = Alignment.Center) {
                            Text(m.label, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, color = if (on) c.ink else c.ink2,
                                fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                        }
                    }
                }
                Text(hints.getValue(mode), style = MaterialTheme.typography.bodyMedium, color = c.ink2)
            }
            Column {
                members.sortedBy { it.id != me }.forEach { m ->
                    val on = m.id in people
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(m.name, m.id, size = 42.dp, radius = 14.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(if (m.id == me) "You" else m.name, Modifier.weight(1f), fontSize = 16.sp, fontWeight = FontWeight.Medium, color = c.ink,
                            maxLines = 1, fontFamily = MaterialTheme.typography.bodyLarge.fontFamily)
                        if (mode == Mode.Equal) {
                            Box(Modifier.width(64.dp).height(38.dp).clip(RoundedCornerShape(12.dp)).background(if (on) c.ink else c.card)
                                .pressable { if (on) people.remove(m.id) else people.add(m.id); h.tick() }, contentAlignment = Alignment.Center) {
                                if (on) Icon(Ico.Check, "Included", tint = c.bg, modifier = Modifier.size(18.dp))
                            }
                        } else {
                            MiniField(inputs[m.id].orEmpty(), { inputs[m.id] = it }, when (mode) { Mode.Percent -> "%"; Mode.Shares -> "×"; else -> "" })
                        }
                        Text(shares[m.id]?.let { Money.format(it, true) } ?: "—", Modifier.width(76.dp), textAlign = TextAlign.End,
                            fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (on) c.ink else c.ink2, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
                }
            }
        }
        Column(Modifier.padding(20.dp, 10.dp, 20.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val (msg, col) = when (out) {
                is ExpenseForm.Out.Ok -> "Adds up to ${Money.format(out.amount, true)}. All good." to c.owed
                is ExpenseForm.Out.Err -> out.msg to (if (total == 0L) c.ink2 else c.owe)
            }
            Text(msg, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = col,
                fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            BigButton("Done") { onDone() }
        }
    }
}

@Composable
private fun MiniField(value: String, onChange: (String) -> Unit, suffix: String) {
    val c = Tabby.c
    Row(Modifier.width(80.dp).clip(RoundedCornerShape(12.dp)).background(c.card).padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicTextField(value, { v -> if (v.isEmpty() || Regex("""^\d{0,9}(\.\d{0,2})?$""").matches(v)) onChange(v) }, Modifier.weight(1f),
            textStyle = MaterialTheme.typography.titleSmall.copy(color = c.ink, textAlign = TextAlign.End, fontWeight = FontWeight.Medium), singleLine = true,
            cursorBrush = SolidColor(c.brand), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        if (suffix.isNotEmpty()) { Spacer(Modifier.width(2.dp)); Text(suffix, style = MaterialTheme.typography.labelMedium, color = c.ink2) }
    }
}
