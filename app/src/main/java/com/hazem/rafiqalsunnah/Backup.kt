package com.hazem.rafiqalsunnah

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * نسخة احتياطية بصيغة نسخة الويب نفسها:
 * { "app":"rafiq-web", "exported": ISO, "state": { pages, reading, quiz, colors, pref, filesMeta, font, android } }
 * pages: "vol:page" -> { m: yyyy-MM-dd, r: yyyy-MM-dd, n: خطوة المراجعة, iv: الدورية بالأيام (إضافة أندرويد) }
 */
object Backup {
    const val FOLDER = "RafiqAlSunnah"
    const val PREFIX = "rafiq-backup-"
    const val KEEP = 7
    val STEPS = intArrayOf(7, 14, 30, 60, 90)

    private fun dayFmt() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private fun nameFmt() = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US)
    private fun isoFmt(): SimpleDateFormat {
        val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US)
        f.timeZone = TimeZone.getTimeZone("UTC")
        return f
    }

    fun day(ts: Long): String = dayFmt().format(Date(ts))
    fun isoNow(): String = isoFmt().format(Date(System.currentTimeMillis()))
    fun parseDay(s: String?): Long? {
        if (s == null || s.trim().isEmpty()) return null
        return runCatching { dayFmt().parse(s.trim())?.time }.getOrNull()
    }

    fun stepIndex(iv: Int): Int {
        var best = 0
        for (i in STEPS.indices) if (Math.abs(STEPS[i] - iv) < Math.abs(STEPS[best] - iv)) best = i
        return best
    }

    fun hex(c: Int): String = String.format("#%06X", 0xFFFFFF and c)

    // ---------- تصدير ----------
    fun buildJson(ctx: Context, store: Store): String {
        val state = JSONObject()

        val pages = JSONObject()
        for ((k, r) in store.snapshot()) {
            val vol = (k / 100000L).toInt()
            val page = (k % 100000L).toInt()
            val o = JSONObject()
            o.put("m", day(r.memAt))
            o.put("r", if (r.finished) day(r.lastRev) else day(r.lastRev + r.interval * 86400000L))
            o.put("n", stepIndex(r.interval))
            o.put("iv", r.interval)
            pages.put("$vol:$page", o)
        }
        state.put("pages", pages)

        // سجلات الكتب الثلاثة: لكل حديث (كتاب، رقم حديث) — نفس حقول الصفحات
        val bookRecs = JSONObject()
        for ((k, r) in store.bookSnapshot()) {
            val book = ((k - 900000000L) / 100000L).toInt()
            val n = ((k - 900000000L) % 100000L).toInt()
            val o = JSONObject()
            o.put("m", day(r.memAt))
            o.put("r", if (r.finished) day(r.lastRev) else day(r.lastRev + r.interval * 86400000L))
            o.put("n", stepIndex(r.interval))
            o.put("iv", r.interval)
            bookRecs.put("$book:$n", o)
        }
        state.put("books", bookRecs)

        val reading = JSONObject()
        for (v in Seed.volumes) {
            val p = store.lastPage(v.num)
            if (p > 0) { val pp = printedPage(v.num, p); if (pp > 0) reading.put(v.num.toString(), pp) }
        }
        for (b in Books.list(ctx)) {
            val p = store.lastPage(b.id)
            if (p > 0) reading.put(b.id.toString(), p)
        }
        state.put("reading", reading)

        state.put("quiz", JSONObject().put("answered", 0).put("last", 0))
        state.put("colors", JSONObject()
            .put("mem", hex(store.cMem)).put("rev", hex(store.cMiss)).put("unm", hex(store.cNone)))
        state.put("pref", JSONObject().put("source", "auto"))
        state.put("filesMeta", JSONObject())
        state.put("font", JSONObject().put("size", 17).put("color", "#2b2b2b"))

        val bm = JSONObject()
        for (v in Seed.volumes) {
            val l = store.bookmarks(v.num)
            if (l.isNotEmpty()) bm.put(v.num.toString(), JSONArray(l))
        }
        for (b in Books.list(ctx)) {
            val l = store.bookmarks(b.id)
            if (l.isNotEmpty()) bm.put(b.id.toString(), JSONArray(l))
        }
        val settings = JSONObject()
            .put("interval", store.defaultInterval)
            .put("reminder", store.reminderOn)
            .put("hour", store.reminderHour)
            .put("remBefore", store.remBefore)
            .put("user", store.userName)
            .put("mode", store.mode)
            .put("themeMode", store.themeMode)
            .put("bgDay", store.bgDay)
            .put("bgNight", store.bgNight)
            .put("cMem", store.cMem)
            .put("cMiss", store.cMiss)
            .put("cNone", store.cNone)
        state.put("android", JSONObject().put("bookmarks", bm).put("lastVol", store.lastVol).put("settings", settings))

        val root = JSONObject()
        root.put("app", "rafiq-web")
        root.put("exported", isoNow())
        root.put("state", state)
        return root.toString(1)
    }

    // ---------- كتابة الملف في مجلد ظاهر ----------
    fun folderPath(): String = "Download/" + FOLDER

    /** اسم المجلد المختار من منتقي النظام، أو المسار الافتراضي لو ما فيش اختيار. */
    fun treeName(ctx: Context, tree: Uri): String {
        var n = ""
        runCatching {
            val doc = android.provider.DocumentsContract.buildDocumentUriUsingTree(
                tree, android.provider.DocumentsContract.getTreeDocumentId(tree))
            ctx.contentResolver.query(doc,
                arrayOf(android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) n = c.getString(0) ?: ""
            }
        }
        return if (n.isBlank()) "المجلد المختار" else n
    }

    fun folderLabel(ctx: Context, store: Store): String {
        val t = store.backupTree
        if (t.isNullOrBlank()) return folderPath()
        val nm = if (store.backupTreeName.isNotBlank()) store.backupTreeName else treeName(ctx, Uri.parse(t))
        return nm
    }

    fun save(ctx: Context, store: Store): String? {
        val json = buildJson(ctx, store)
        val name = PREFIX + nameFmt().format(Date()) + ".json"
        val t = store.backupTree
        if (!t.isNullOrBlank()) {
            val viaTree = runCatching { writeTree(ctx, Uri.parse(t), name, json) }.getOrNull()
            if (viaTree != null) return viaTree
        }
        val viaMedia = runCatching { writeApi29(ctx, name, json) }.getOrNull()
        if (viaMedia != null) return viaMedia
        return runCatching { writeLegacy(ctx, name, json) }.getOrNull()
    }

    /** الكتابة في مجلد اختاره المستخدم من منتقي النظام (SAF) بصلاحية دائمة. */
    private fun writeTree(ctx: Context, tree: Uri, name: String, json: String): String? {
        val res = ctx.contentResolver
        val dir = android.provider.DocumentsContract.buildDocumentUriUsingTree(
            tree, android.provider.DocumentsContract.getTreeDocumentId(tree))
        val doc = android.provider.DocumentsContract.createDocument(res, dir, "application/json", name) ?: return null
        res.openOutputStream(doc)?.use { it.write(json.toByteArray(Charsets.UTF_8)) } ?: return null
        pruneTree(ctx, tree)
        return name
    }

    private fun pruneTree(ctx: Context, tree: Uri) {
        val res = ctx.contentResolver
        val kids = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(
            tree, android.provider.DocumentsContract.getTreeDocumentId(tree))
        val items = ArrayList<Pair<String, Uri>>()
        runCatching {
            res.query(kids, arrayOf(
                android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val nm = c.getString(1) ?: ""
                    if (!nm.startsWith(PREFIX)) continue
                    items.add(nm to android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id))
                }
            }
        }
        items.sortBy { it.first }
        if (items.size > KEEP) for (i in 0 until items.size - KEEP) runCatching {
            android.provider.DocumentsContract.deleteDocument(res, items[i].second)
        }
    }

    private fun writeApi29(ctx: Context, name: String, json: String): String? {
        if (Build.VERSION.SDK_INT < 29) return null
        val res = ctx.contentResolver
        val cv = ContentValues()
        cv.put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        cv.put(MediaStore.MediaColumns.MIME_TYPE, "application/json")
        cv.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER)
        cv.put(MediaStore.MediaColumns.IS_PENDING, 1)
        val uri = res.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv) ?: return null
        val out = res.openOutputStream(uri) ?: return null
        out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
        val done = ContentValues()
        done.put(MediaStore.MediaColumns.IS_PENDING, 0)
        res.update(uri, done, null, null)
        pruneApi29(ctx)
        return name
    }

    private fun pruneApi29(ctx: Context) {
        if (Build.VERSION.SDK_INT < 29) return
        val res = ctx.contentResolver
        val sel = MediaStore.MediaColumns.RELATIVE_PATH + " LIKE ? AND " + MediaStore.MediaColumns.DISPLAY_NAME + " LIKE ?"
        val args = arrayOf(Environment.DIRECTORY_DOWNLOADS + "/" + FOLDER + "%", PREFIX + "%")
        val items = ArrayList<Pair<String, android.net.Uri>>()
        res.query(MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME), sel, args, null)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val nm = c.getString(nCol) ?: ""
                items.add(nm to ContentUris.withAppendedId(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id))
            }
        }
        items.sortBy { it.first }
        if (items.size > KEEP) for (i in 0 until items.size - KEEP) runCatching { res.delete(items[i].second, null, null) }
    }

    private fun legacyDir(): File =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER)

    private fun writeLegacy(ctx: Context, name: String, json: String): String? {
        val dir = legacyDir()
        if (!dir.exists() && !dir.mkdirs()) return null
        val f = File(dir, name)
        f.writeText(json, Charsets.UTF_8)
        runCatching { MediaScannerConnection.scanFile(ctx, arrayOf(f.absolutePath), arrayOf("application/json"), null) }
        val files = dir.listFiles { x -> x.isFile && x.name.startsWith(PREFIX) }?.sortedBy { it.name } ?: return name
        if (files.size > KEEP) for (i in 0 until files.size - KEEP) runCatching { files[i].delete() }
        return name
    }

    // ---------- استيراد ----------
    /** يرجّع عدد الصفحات المستوردة، أو -1 لو الملف مش نسخة صحيحة. */
    fun importJson(store: Store, text: String): Int {
        val root = runCatching { JSONObject(text) }.getOrNull() ?: return -1
        val state = root.optJSONObject("state") ?: root
        val pages = state.optJSONObject("pages")
        val bookRecs = state.optJSONObject("books")
        if (pages == null && bookRecs == null) return -1
        var count = 0
        val it = pages?.keys() ?: emptyList<String>().iterator()
        while (it.hasNext()) {
            val k = it.next()
            val parts = k.split(":")
            if (parts.size != 2) continue
            val vol = parts[0].toIntOrNull() ?: continue
            val page = parts[1].toIntOrNull() ?: continue
            val o = pages.optJSONObject(k) ?: continue
            val m = parseDay(o.optString("m")) ?: continue
            val r = parseDay(o.optString("r"))
            val n = o.optInt("n", 0)
            val iv = if (o.has("iv")) o.optInt("iv", STEPS[0]) else STEPS[n.coerceIn(0, STEPS.size - 1)]
            val lastRev = if (r != null) r - iv * 86400000L else m
            store.put(vol, page, PageRec(m, lastRev, iv))
            count++
        }
        if (bookRecs != null) {
            val bk = bookRecs.keys()
            while (bk.hasNext()) {
                val k = bk.next()
                val parts = k.split(":")
                if (parts.size != 2) continue
                val book = parts[0].toIntOrNull() ?: continue
                val n = parts[1].toIntOrNull() ?: continue
                val o = bookRecs.optJSONObject(k) ?: continue
                val m = parseDay(o.optString("m")) ?: continue
                val r = parseDay(o.optString("r"))
                val idx = o.optInt("n", 0)
                val iv = if (o.has("iv")) o.optInt("iv", STEPS[0]) else STEPS[idx.coerceIn(0, STEPS.size - 1)]
                val lastRev = if (r != null) r - iv * 86400000L else m
                store.putBook(book, n, PageRec(m, lastRev, iv))
                count++
            }
        }
        val and = state.optJSONObject("android")
        if (and != null) {
            and.optJSONObject("bookmarks")?.let { bm ->
                val bk = bm.keys()
                while (bk.hasNext()) {
                    val vk = bk.next()
                    val vn = vk.toIntOrNull() ?: continue
                    val arr = bm.optJSONArray(vk) ?: continue
                    val list = ArrayList<Int>()
                    for (i in 0 until arr.length()) list.add(arr.optInt(i))
                    store.setBookmarks(vn, list)
                }
            }
            if (and.has("lastVol")) store.lastVol = and.optInt("lastVol", 0)
            and.optJSONObject("settings")?.let { s ->
                if (s.has("interval")) store.defaultInterval = s.optInt("interval", 7)
                if (s.has("reminder")) store.reminderOn = s.optBoolean("reminder", false)
                if (s.has("hour")) store.reminderHour = s.optInt("hour", 8)
                if (s.has("remBefore")) store.remBefore = s.optBoolean("remBefore", false)
                if (s.has("user")) store.userName = s.optString("user", "")
                if (s.has("mode")) store.mode = s.optString("mode", "المجلد")
                if (s.has("themeMode")) store.themeMode = s.optInt("themeMode", 0)
                if (s.has("bgDay")) store.bgDay = s.optInt("bgDay", 1)
                if (s.has("bgNight")) store.bgNight = s.optInt("bgNight", 0)
                if (s.has("cMem")) store.cMem = s.optInt("cMem", ColMemDef)
                if (s.has("cMiss")) store.cMiss = s.optInt("cMiss", ColMissDef)
                if (s.has("cNone")) store.cNone = s.optInt("cNone", ColNoneDef)
            }
        }
        state.optJSONObject("reading")?.let { rd ->
            val ks = rd.keys()
            while (ks.hasNext()) {
                val vk = ks.next()
                val vn = vk.toIntOrNull() ?: continue
                store.setLast(vn, if (Books.isBookId(vn)) rd.optInt(vk, 1) else readerIndex(vn, rd.optInt(vk, 1)))
            }
        }
        return count
    }
}

/** جدولة النسخة اليومية بلا مكتبات إضافية: إنذار غير دقيق كل ٢٤ ساعة + إعادة التسليح عند الإقلاع. */
object BackupScheduler {
    const val HOUR = 3
    const val MINUTE = 10

    fun ensure(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pi = PendingIntent.getBroadcast(ctx, 7, Intent(ctx, BackupReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, HOUR)
        c.set(Calendar.MINUTE, MINUTE)
        c.set(Calendar.SECOND, 0)
        c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1)
        runCatching { am.setInexactRepeating(AlarmManager.RTC_WAKEUP, c.timeInMillis, AlarmManager.INTERVAL_DAY, pi) }
    }
}

class BackupReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = Store(context)
        val name = Backup.save(context, store)
        if (name != null) store.lastBackupDay = Backup.day(System.currentTimeMillis())
        BackupScheduler.ensure(context)
    }
}
