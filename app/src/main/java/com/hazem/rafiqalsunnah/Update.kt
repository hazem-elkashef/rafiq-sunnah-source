package com.hazem.rafiqalsunnah

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

const val UPDATE_JSON_URL = "https://github.com/hazem-elkashef/rafiq-sunnah-apk/releases/latest/download/version.json"

data class UpdateInfo(val code: Long, val apkUrl: String, val minCode: Long, val notes: String, val sha256: String)

object Updater {
    fun currentCode(ctx: Context): Long = runCatching {
        val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) pi.longVersionCode else @Suppress("DEPRECATION") pi.versionCode.toLong()
    }.getOrDefault(0L)

    private fun open(url: String): HttpURLConnection {
        var u = url
        repeat(6) {
            val c = URL(u).openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 15000; c.instanceFollowRedirects = false
            val rc = c.responseCode
            if (rc in 300..399) {
                val loc = c.getHeaderField("Location") ?: throw java.io.IOException("redirect")
                c.disconnect()
                u = URL(URL(u), loc).toString()
                if (!u.startsWith("https://")) throw java.io.IOException("insecure redirect")
            } else if (rc == 200) return c else { c.disconnect(); throw java.io.IOException("http $rc") }
        }
        throw java.io.IOException("too many redirects")
    }

    /** Plain text fetch of a published file (used for the read-only links list). Never throws. */
    suspend fun fetchText(url: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val c = open(url)
            val txt = c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            c.disconnect()
            txt
        }.getOrNull()
    }

    /** returns null when offline, missing file, bad json, or no newer version. Never throws. */
    suspend fun check(ctx: Context): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val c = open(UPDATE_JSON_URL)
            val txt = c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            c.disconnect()
            val j = JSONObject(txt)
            val latest = j.getLong("latestVersionCode")
            val apk = j.getString("apkUrl")
            if (!apk.startsWith("https://")) return@runCatching null
            if (latest <= currentCode(ctx)) return@runCatching null
            UpdateInfo(latest, apk, j.optLong("minVersionCode", 0L), j.optString("notes", ""), j.optString("sha256", "").lowercase())
        }.getOrNull()
    }

    /** رمز آخر إصدار منشور، أو null لو مفيش اتصال. بيستخدمه زر «التحقق من التحديثات» اليدوي. */
    suspend fun latestCode(ctx: Context): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val c = open(UPDATE_JSON_URL)
            val txt = c.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            c.disconnect()
            val j = JSONObject(txt)
            val apk = j.getString("apkUrl")
            if (!apk.startsWith("https://")) return@runCatching null
            j.getLong("latestVersionCode")
        }.getOrNull()
    }

    suspend fun download(ctx: Context, info: UpdateInfo, onProgress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val out = File(dir, "rafiq-update.apk")
            val c = open(info.apkUrl)
            val total = c.contentLengthLong
            val md = MessageDigest.getInstance("SHA-256")
            c.inputStream.use { i -> out.outputStream().use { o ->
                val buf = ByteArray(64 * 1024); var done = 0L; var last = 0L
                while (true) {
                    val n = i.read(buf); if (n < 0) break
                    o.write(buf, 0, n); md.update(buf, 0, n); done += n
                    val now = System.currentTimeMillis()
                    if (total > 0 && now - last > 150) { last = now; onProgress(done.toFloat() / total) }
                }
                if (total > 0 && done != total) throw java.io.IOException("short")
            } }
            c.disconnect()
            val hex = md.digest().joinToString("") { "%02x".format(it) }
            if (info.sha256.isNotEmpty() && hex != info.sha256) { out.delete(); throw java.io.IOException("hash") }
            onProgress(1f)
            out
        }.getOrNull()
    }

    /** returns true if the installer was opened, false if the user must first allow installs from this app */
    fun install(ctx: Context, apk: File): Boolean {
        if (Build.VERSION.SDK_INT >= 26 && !ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return false
        }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", apk)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    fun browser(ctx: Context, url: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

@Composable
fun UpdateChecker() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(0f) }
    var note by remember { mutableStateOf<String?>(null) }
    var file by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(Unit) { info = Updater.check(ctx) }
    val i = info ?: return
    if (dismissed) return
    val forced = i.minCode > Updater.currentCode(ctx)
    AlertDialog(
        onDismissRequest = { if (!forced && !busy) dismissed = true },
        title = { Text("تحديث جديد متاح") },
        text = {
            Column {
                if (i.notes.isNotBlank()) { Text(i.notes); Spacer(Modifier.height(8.dp)) }
                if (forced) { Text("هذا التحديث مطلوب لمتابعة استخدام التطبيق."); Spacer(Modifier.height(8.dp)) }
                if (busy) { LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth()); Spacer(Modifier.height(6.dp)); Text("جارٍ التنزيل " + num((progress * 100).toInt()) + "٪") }
                note?.let { Text(it) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val f = file
                if (f != null && f.exists()) { Updater.install(ctx, f).also { ok -> note = if (ok) null else "فعّل السماح بتثبيت التطبيقات لرفيق حفظ السُّنَّة ثم اضغط «تنزيل التحديث» مرة أخرى." }; return@TextButton }
                busy = true; note = null; progress = 0f
                scope.launch {
                    val out = Updater.download(ctx, i) { progress = it }
                    busy = false
                    if (out == null) { note = "تعذّر التنزيل داخل التطبيق، سيُفتح الرابط في المتصفح."; Updater.browser(ctx, i.apkUrl) }
                    else { file = out; val ok = Updater.install(ctx, out); if (!ok) note = "فعّل السماح بتثبيت التطبيقات لرفيق حفظ السُّنَّة ثم اضغط «تنزيل التحديث» مرة أخرى." }
                }
            }) { Text("تنزيل التحديث") }
        },
        dismissButton = { if (!forced) TextButton(enabled = !busy, onClick = { dismissed = true }) { Text("لاحقاً") } }
    )
}
