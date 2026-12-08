package com.tabby.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.tabby.app.sync.Invite
import com.tabby.app.ui.AppViewModel
import com.tabby.app.ui.BigButton
import com.tabby.app.ui.Ico
import com.tabby.app.ui.Routes
import com.tabby.app.ui.TopBar
import com.tabby.app.ui.pressable
import com.tabby.app.ui.rememberHaptics
import com.tabby.app.ui.theme.Tabby

@Composable
fun JoinScreen(vm: AppViewModel, nav: NavController, link: String) {
    val c = Tabby.c
    val h = rememberHaptics()
    val ctx = LocalContext.current
    val profile by vm.profile.collectAsStateWithLifecycle()
    val groups by vm.groups.collectAsStateWithLifecycle()
    var text by rememberSaveable { mutableStateOf(link) }
    var name by rememberSaveable { mutableStateOf(profile.name) }
    val invite = Invite.find(text)
    val already = invite != null && groups.orEmpty().any { it.id == invite.groupId }

    Column(Modifier.fillMaxSize().imePadding().navigationBarsPadding()) {
        TopBar("Join a group", onBack = { if (!nav.popBackStack()) nav.navigate(Routes.HOME) })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            if (invite == null) Scanner { found -> h.confirm(); text = found }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (invite == null) "Or paste an invite link" else "Invite link", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                Field(text, { text = it }, placeholder = "Paste the invite message or link",
                    error = if (text.isNotBlank() && invite == null) "That doesn't look like a Tabby invite" else null)
                if (invite == null) Text("Paste from clipboard", Modifier.clip(CircleShape).background(c.card).pressable {
                    val clip = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip
                    text = clip?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                    if (Invite.find(text) == null) h.reject() else h.confirm()
                }.padding(horizontal = 14.dp, vertical = 9.dp), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = c.ink,
                    fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
            }
            if (invite != null) {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.brandSoft).padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(c.brand), contentAlignment = Alignment.Center) {
                        Icon(Ico.Trip, null, tint = c.onBrand, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(invite.name, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.ink, fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
                        Text(if (already) "You're already in this group" else "You're invited · end-to-end encrypted", style = MaterialTheme.typography.bodySmall, color = c.ink2)
                    }
                }
                if (!already && profile.name.isBlank()) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("What should the group call you?", style = MaterialTheme.typography.labelMedium, color = c.ink2)
                    Field(name, { name = it.take(40) }, placeholder = "Your name", filled = true, big = true)
                }
            }
        }
        if (invite != null) Box(Modifier.padding(20.dp, 8.dp, 20.dp, 16.dp)) {
            BigButton(if (already) "Open ${invite.name}" else "Join ${invite.name}", enabled = already || name.isNotBlank()) {
                h.confirm()
                vm.launch {
                    if (!already) {
                        if (profile.name.isBlank() || !profile.onboarded) vm.repo.prefs.update { it.copy(name = name, onboarded = true) }
                        vm.repo.join(invite)
                    }
                    nav.navigate(Routes.HOME) { popUpTo(0) { inclusive = true } }
                    nav.navigate(Routes.group(invite.groupId))
                    vm.refresh()
                }
            }
        }
    }
}

/** Live camera scanner. Stops at the first Tabby invite it sees. */
@Composable
private fun Scanner(onInvite: (String) -> Unit) {
    val c = Tabby.c
    val ctx = LocalContext.current
    var allowed by remember { mutableStateOf(cameraAllowed(ctx)) }
    var askedOnce by rememberSaveable { mutableStateOf(false) }
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {
        allowed = it; askedOnce = true
    }
    Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(32.dp)).background(Color(0xFF2A2826)), contentAlignment = Alignment.Center) {
        if (allowed) CameraPreview(Modifier.fillMaxSize(), onInvite)
        ScanFrame(Tabby.c.brand)
        if (allowed) Text("Point at a Tabby QR code", Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp, start = 20.dp, end = 20.dp),
            color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center, fontFamily = MaterialTheme.typography.bodyMedium.fontFamily)
        else Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp, start = 20.dp, end = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Tabby needs the camera to scan invites", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center,
                fontFamily = MaterialTheme.typography.bodyMedium.fontFamily)
            Spacer(Modifier.height(10.dp))
            val act = ctx as? android.app.Activity
            val blocked = askedOnce && act != null && !act.shouldShowRequestPermissionRationale(android.Manifest.permission.CAMERA)
            Text(if (blocked) "Open settings" else "Allow camera", Modifier.clip(CircleShape).background(c.brand).pressable {
                if (blocked) ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    android.net.Uri.fromParts("package", ctx.packageName, null)))
                else ask.launch(android.Manifest.permission.CAMERA)
            }.padding(horizontal = 18.dp, vertical = 10.dp), color = c.onBrand, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                fontFamily = MaterialTheme.typography.labelLarge.fontFamily)
        }
    }
    // Coming back from settings with the camera now allowed.
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) allowed = cameraAllowed(ctx) }
        owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
    }
}

fun cameraAllowed(ctx: Context) =
    androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED

@Composable
private fun CameraPreview(modifier: Modifier, onInvite: (String) -> Unit) {
    val ctx = LocalContext.current
    val owner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val latest by rememberUpdatedState(onInvite)
    val view = remember { androidx.camera.view.PreviewView(ctx).apply { scaleType = androidx.camera.view.PreviewView.ScaleType.FILL_CENTER } }
    DisposableEffect(owner) {
        val worker = java.util.concurrent.Executors.newSingleThreadExecutor()
        val future = androidx.camera.lifecycle.ProcessCameraProvider.getInstance(ctx)
        var done = false
        future.addListener({
            val provider = future.get()
            val preview = androidx.camera.core.Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
            val analysis = androidx.camera.core.ImageAnalysis.Builder()
                .setBackpressureStrategy(androidx.camera.core.ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(worker) { img ->
                img.use {
                    if (done) return@use
                    val plane = it.planes[0]; val w = it.width; val h = it.height
                    val buf = plane.buffer; val stride = plane.rowStride
                    val luma = ByteArray(w * h)
                    for (row in 0 until h) { buf.position(row * stride); buf.get(luma, row * w, w) }
                    val text = com.tabby.app.core.QrReader.read(luma, w, h)
                    if (text != null && Invite.find(text) != null) {
                        done = true
                        androidx.core.content.ContextCompat.getMainExecutor(ctx).execute { latest(text) }
                    }
                }
            }
            runCatching {
                provider.unbindAll()
                provider.bindToLifecycle(owner, androidx.camera.core.CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }
        }, androidx.core.content.ContextCompat.getMainExecutor(ctx))
        onDispose {
            done = true
            runCatching { future.get().unbindAll() }
            worker.shutdown()
        }
    }
    androidx.compose.ui.viewinterop.AndroidView({ view }, modifier)
}

@Composable
private fun ScanFrame(brand: Color) {
    Canvas(Modifier.size(180.dp).offset(y = (-14).dp)) {
        val s = size.width; val w = 4.dp.toPx(); val arm = 34.dp.toPx(); val r = 14.dp.toPx()
        val st = Stroke(w, cap = StrokeCap.Round)
        listOf(Offset(0f, 0f), Offset(s - arm, 0f), Offset(0f, s - arm), Offset(s - arm, s - arm)).forEach { o ->
            clipRect(o.x, o.y, o.x + arm, o.y + arm) {
                drawRoundRect(brand, Offset(w / 2, w / 2), Size(s - w, s - w), CornerRadius(r), style = st)
            }
        }
    }
}
