package com.tabby.app.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.ConnectivityManager
import android.os.Build
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import com.tabby.app.BuildConfig
import com.tabby.app.MainActivity
import com.tabby.app.R
import com.tabby.app.TabbyApp
import com.tabby.app.core.Updates
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Keeps Tabby up to date from its own website. Android only accepts an update signed with the same key as the
 * installed app, so a tampered file can't replace it. The checksum catches broken downloads before that.
 */
object Updater {
    enum class Step { Ready, Downloading, Installing, Failed }
    data class State(val release: Updates.Release, val step: Step, val percent: Int = 0)

    private val _state = MutableStateFlow<State?>(null)
    val state: StateFlow<State?> = _state

    /** Set by the activity, so an update never closes the app under someone. */
    @Volatile var visible = false
        set(v) { if (field && !v) leftAt = System.currentTimeMillis(); field = v }
    @Volatile private var leftAt = 0L
    private val busy = Mutex()

    private const val CHANNEL = "updates"
    private const val NOTE = 7001
    private const val JOB = 7002
    const val EXTRA_UPDATE = "update"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("updates", Context.MODE_PRIVATE)

    /** Android 12+ installs our updates silently, but only once "Install unknown apps" is on for Tabby. */
    fun automatic(ctx: Context) = Build.VERSION.SDK_INT >= 31 && ctx.packageManager.canRequestPackageInstalls()

    /** Opens that switch. */
    fun openSwitch(ctx: Context) {
        runCatching { ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, android.net.Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun start(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "App updates", NotificationManager.IMPORTANCE_DEFAULT))
        val js = ctx.getSystemService(JobScheduler::class.java)
        if (js.getPendingJob(JOB) == null) js.schedule(JobInfo.Builder(JOB, ComponentName(ctx, UpdateJob::class.java))
            .setPeriodic(12 * 3_600_000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build())
    }

    /** Looks for a newer version. Without [force], at most every six hours; in between it reuses the last answer. */
    suspend fun check(ctx: Context, force: Boolean = false): Updates.Release? = withContext(Dispatchers.IO) {
        val sp = prefs(ctx); val now = System.currentTimeMillis()
        if (force || Updates.due(sp.getLong("checked", 0L), now)) {
            val text = open(BuildConfig.UPDATE_URL) { c -> c.inputStream.bufferedReader().use { it.readText() } }
            if (Updates.parse(text, BuildConfig.UPDATE_URL) == null) throw IOException("bad version file")
            sp.edit().putLong("checked", now).putString("release", text).apply()
        }
        val r = Updates.parse(sp.getString("release", "")!!, BuildConfig.UPDATE_URL)?.takeIf { it.versionCode > BuildConfig.VERSION_CODE }
        if (!busy.isLocked) _state.value = r?.let { State(it, Step.Ready) }
        r
    }

    /** Downloads and hands the update to Android. It installs without asking where Android allows that. */
    suspend fun install(ctx: Context, r: Updates.Release, background: Boolean = false) = withContext(Dispatchers.IO) {
        if (!busy.tryLock()) return@withContext
        try {
            _state.value = State(r, Step.Downloading)
            val apk = download(ctx, r)
            if (background && !isIdle()) { _state.value = State(r, Step.Ready); return@withContext }
            _state.value = State(r, Step.Installing)
            commit(ctx, r, apk)
        } catch (e: Exception) {
            _state.value = State(r, Step.Failed)
            if (e is kotlinx.coroutines.CancellationException) throw e
        } finally { busy.unlock() }
    }

    fun isIdle() = Updates.idle(visible, leftAt, System.currentTimeMillis())

    private fun <T> open(url: String, use: (HttpURLConnection) -> T): T {
        val c = (URL(url).openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 20_000; instanceFollowRedirects = false }
        try { if (c.responseCode != 200) throw IOException("http ${c.responseCode}"); return use(c) } finally { c.disconnect() }
    }

    private fun hash(f: File): String = MessageDigest.getInstance("SHA-256").let { d ->
        f.inputStream().use { i -> val b = ByteArray(65536); while (true) { val n = i.read(b); if (n < 0) break; d.update(b, 0, n) } }
        d.digest().joinToString("") { "%02x".format(it) }
    }

    private fun download(ctx: Context, r: Updates.Release): File {
        val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
        val f = File(dir, "${r.versionCode}.apk")
        dir.listFiles()?.filter { it != f }?.forEach { it.delete() }
        if (!f.exists() || !hash(f).equals(r.sha256, ignoreCase = true)) open(r.apk) { c ->
            c.inputStream.use { i -> f.outputStream().use { o ->
                val b = ByteArray(65536); var got = 0L
                while (true) {
                    val n = i.read(b); if (n < 0) break
                    got += n; if (got > r.size) throw IOException("file is larger than expected")
                    o.write(b, 0, n)
                    _state.value = State(r, Step.Downloading, (got * 100 / r.size).toInt())
                }
            } }
        }
        val info = ctx.packageManager.getPackageArchiveInfo(f.path, 0)
        if (!hash(f).equals(r.sha256, ignoreCase = true) || info?.packageName != ctx.packageName ||
            PackageInfoCompat.getLongVersionCode(info) != r.versionCode.toLong()) { f.delete(); throw IOException("not the expected update") }
        return f
    }

    private fun commit(ctx: Context, r: Updates.Release, apk: File) {
        val pi = ctx.packageManager.packageInstaller
        pi.mySessions.forEach { runCatching { pi.abandonSession(it.sessionId) } }
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName); setSize(apk.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = pi.createSession(params)
        pi.openSession(id).use { s ->
            s.openWrite("tabby", 0, apk.length()).use { o -> apk.inputStream().use { it.copyTo(o) }; s.fsync(o) }
            val back = Intent(ctx, UpdateReceiver::class.java).putExtra("code", r.versionCode)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
            s.commit(PendingIntent.getBroadcast(ctx, id, back, flags).intentSender)
        }
    }

    /** What Android said about the install. */
    fun onStatus(ctx: Context, i: Intent) {
        val r = _state.value?.release ?: Updates.parse(prefs(ctx).getString("release", "")!!, BuildConfig.UPDATE_URL) ?: return
        when (val status = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> {}
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                _state.value = State(r, Step.Ready)
                val ask = IntentCompat.getParcelableExtra(i, Intent.EXTRA_INTENT, Intent::class.java)
                if (visible && ask != null) ctx.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                else {
                    // Nobody is looking: drop this try and leave a notification that starts it again in the app.
                    runCatching { ctx.packageManager.packageInstaller.abandonSession(i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)) }
                    hold(ctx, r)
                }
            }
            // Turned down or stopped in the background, such as on Play Protect's screen: don't put that in front of someone twice.
            else -> if (!visible) hold(ctx, r)
                else _state.value = State(r, if (status == PackageInstaller.STATUS_FAILURE_ABORTED) Step.Ready else Step.Failed)
        }
    }

    /** Stops background tries for this version and leaves it to a tap. */
    private fun hold(ctx: Context, r: Updates.Release) {
        _state.value = State(r, Step.Ready)
        prefs(ctx).edit().putInt("needsTap", r.versionCode).apply()
        tell(ctx, r)
    }

    /** One notification per version, not one per check. */
    private fun tell(ctx: Context, r: Updates.Release) {
        val sp = prefs(ctx)
        if (sp.getInt("told", 0) >= r.versionCode) return
        sp.edit().putInt("told", r.versionCode).apply()
        note(ctx, "Tabby ${r.version} is ready", r.notes.joinToString(" · ").ifBlank { "Tap to update." }, update = true)
    }

    fun onReplaced(ctx: Context) {
        val r = Updates.parse(prefs(ctx).getString("release", "")!!, BuildConfig.UPDATE_URL)?.takeIf { it.versionCode == BuildConfig.VERSION_CODE }
        File(ctx.cacheDir, "updates").deleteRecursively()
        note(ctx, "Tabby was updated", r?.notes?.joinToString(" · ")?.ifBlank { null } ?: "You're on ${BuildConfig.VERSION_NAME}.", update = false)
    }

    private fun note(ctx: Context, title: String, text: String, update: Boolean) {
        val open = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (update) open.putExtra(EXTRA_UPDATE, true)
        runCatching {
            ctx.getSystemService(NotificationManager::class.java).notify(NOTE, Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(R.drawable.ic_cat_mono).setContentTitle(title).setContentText(text)
                .setStyle(Notification.BigTextStyle().bigText(text)).setAutoCancel(true)
                .setContentIntent(PendingIntent.getActivity(ctx, if (update) 1 else 2, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).build())
        }
    }

    /** The twice-a-day background run. */
    suspend fun background(ctx: Context) {
        val r = check(ctx, force = true)
        val metered = ctx.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered
        when (Updates.plan(BuildConfig.VERSION_CODE, r, metered, prefs(ctx).getInt("needsTap", 0) == r?.versionCode, automatic(ctx))) {
            Updates.Plan.None -> {}
            Updates.Plan.Tell -> if (!visible) tell(ctx, r!!)
            Updates.Plan.Install -> if (isIdle()) install(ctx, r!!, background = true)
        }
    }
}

class UpdateJob : JobService() {
    private var run: Job? = null
    override fun onStartJob(p: JobParameters): Boolean {
        run = (application as TabbyApp).scope.launch {
            runCatching { Updater.background(applicationContext) }
            jobFinished(p, false)
        }
        return true
    }
    override fun onStopJob(p: JobParameters): Boolean { run?.cancel(); return true }
}

class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) =
        if (i.action == Intent.ACTION_MY_PACKAGE_REPLACED) Updater.onReplaced(ctx) else Updater.onStatus(ctx, i)
}
