package com.tabby.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import com.tabby.app.ui.pressable
import com.tabby.app.core.Money
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Hotel
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.tabby.app.ui.theme.Tabby
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** A quiet labelled text box: oat fill, marmalade ring when focused. */
@Composable
fun Field(
    value: String, onChange: (String) -> Unit, label: String? = null, placeholder: String = "",
    modifier: Modifier = Modifier, keyboard: KeyboardType = KeyboardType.Text, error: String? = null, singleLine: Boolean = true,
    filled: Boolean = false, big: Boolean = false, autoFocus: Boolean = false,
    onNext: (() -> Unit)? = null, onFocus: (Boolean) -> Unit = {},
) {
    val c = Tabby.c
    var focused by remember { mutableStateOf(false) }
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    if (autoFocus) androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    Column(modifier.fillMaxWidth()) {
        if (label != null) { Text(label, style = MaterialTheme.typography.labelMedium, color = c.ink2); Spacer(Modifier.height(6.dp)) }
        val ring = when { error != null -> c.owe; focused -> c.brand; else -> c.field }
        val style = MaterialTheme.typography.bodyLarge.copy(fontSize = if (big) 17.sp else 16.sp, fontWeight = FontWeight.Medium)
        Box(Modifier.fillMaxWidth().heightIn(min = if (big) 52.dp else 50.dp).background(if (filled) c.card else c.bg, RoundedCornerShape(16.dp))
            .border(if (focused || error != null) 1.5.dp else 1.dp, ring, RoundedCornerShape(16.dp))
            .padding(horizontal = if (big) 18.dp else 16.dp, vertical = 13.dp), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text(placeholder, style = style, color = c.ink2.copy(alpha = 0.7f))
            BasicTextField(value, onChange, Modifier.fillMaxWidth().focusRequester(focus).onFocusChanged { focused = it.isFocused; onFocus(it.isFocused) },
                textStyle = style.copy(color = c.ink), singleLine = singleLine,
                cursorBrush = SolidColor(c.brand), keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = if (onNext != null) androidx.compose.ui.text.input.ImeAction.Next else androidx.compose.ui.text.input.ImeAction.Unspecified),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onNext = onNext?.let { f -> { f() } }))
        }
        if (error != null) { Spacer(Modifier.height(4.dp)); Text(error, style = MaterialTheme.typography.bodySmall, color = c.owe) }
    }
}

/** A crisp black-on-white QR code for a link or UPI address. */
fun qr(text: String, px: Int = 640): ImageBitmap {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, px, px, mapOf(EncodeHintType.MARGIN to 1, EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.H))
    val pixels = IntArray(px * px) { i -> if (m[i % px, i / px]) 0xFF1C1B1A.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(pixels, px, px, Bitmap.Config.ARGB_8888).asImageBitmap()
}

val categories = listOf("food" to "Food", "travel" to "Travel", "stay" to "Stay", "drinks" to "Drinks",
    "shopping" to "Shopping", "bills" to "Bills", "home" to "Home", "other" to "Other")

fun categoryIcon(cat: String): ImageVector = com.tabby.app.ui.Ico.forCategory(cat)

fun dayLabel(at: Long, now: Long = System.currentTimeMillis()): String {
    val a = Calendar.getInstance().apply { timeInMillis = at }; val n = Calendar.getInstance().apply { timeInMillis = now }
    val sameYear = a.get(Calendar.YEAR) == n.get(Calendar.YEAR)
    val days = n.get(Calendar.DAY_OF_YEAR) - a.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && days == 0 -> "Today"
        sameYear && days == 1 -> "Yesterday"
        else -> SimpleDateFormat(if (sameYear) "EEE, d MMM" else "d MMM yyyy", Locale.getDefault()).format(Date(at))
    }
}

fun timeLabel(at: Long): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(at))

fun Context.toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

fun Context.copy(label: String, text: String) {
    (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(label, text))
}

fun Context.shareText(text: String, title: String) {
    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), title))
}

/** The date picker gives midnight UTC of the chosen day; this is noon of that same day where the phone is. */
fun pickedDay(utcMidnight: Long, tz: java.util.TimeZone = java.util.TimeZone.getDefault()): Long {
    val u = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply { timeInMillis = utcMidnight }
    return Calendar.getInstance(tz).apply {
        clear(); set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH), 12, 0)
    }.timeInMillis
}

/** Sends one settle-up reminder and tells the person what happened. */
fun remindFriend(vm: com.tabby.app.ui.AppViewModel, ctx: android.content.Context, groupId: String, to: String, name: String, amount: Long) = vm.launch {
    when (val r = vm.repo.remind(groupId, to, amount)) {
        com.tabby.app.data.Repo.Reminded.Emailed -> ctx.toast("Reminder emailed to $name")
        com.tabby.app.data.Repo.Reminded.TooSoon -> ctx.toast("You already reminded $name today")
        is com.tabby.app.data.Repo.Reminded.NoEmail -> ctx.shareText(r.text, "Remind $name")
    }
}

/** While this screen shows, money is written in the group's own currency. */
@Composable
fun GroupCurrency(code: String?) {
    androidx.compose.runtime.DisposableEffect(code) {
        val token = Any()
        if (code != null) Money.enter(token, com.tabby.app.core.Currency.of(code))
        onDispose { Money.leave(token) }
    }
}

/** Pick a currency. Symbols only: amounts are never converted. */
@Composable
fun CurrencyDialog(current: com.tabby.app.core.Currency, note: String, onDismiss: () -> Unit, onPick: (com.tabby.app.core.Currency) -> Unit) {
    val c = Tabby.c
    androidx.compose.material3.AlertDialog(onDismiss, containerColor = c.bg, shape = RoundedCornerShape(28.dp),
        title = { Text("Currency", style = MaterialTheme.typography.headlineSmall, color = c.ink) },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                Text(note, style = MaterialTheme.typography.bodySmall, color = c.ink2)
                Spacer(Modifier.height(8.dp))
                com.tabby.app.core.Currency.entries.forEach { cur ->
                    val on = cur == current
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (on) c.card else c.bg).pressable { onPick(cur) }
                        .padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(cur.symbol.trim(), Modifier.width(44.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.ink, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                        Text(cur.label, Modifier.weight(1f), fontSize = 15.sp, color = c.ink, fontFamily = MaterialTheme.typography.bodyMedium.fontFamily)
                        if (on) androidx.compose.material3.Icon(com.tabby.app.ui.Ico.Check, "Selected", tint = c.ink, modifier = Modifier.size(18.dp))
                    }
                }
            }
        },
        confirmButton = { androidx.compose.material3.TextButton(onDismiss) { Text("Close", color = c.ink2) } })
}
