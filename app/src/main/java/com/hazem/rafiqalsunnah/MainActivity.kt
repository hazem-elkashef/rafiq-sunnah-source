@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.hazem.rafiqalsunnah

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color as AColor
import android.os.Build
import android.os.Bundle
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---------- palette ----------
val ColMemDef = 0xFF498D3A.toInt()
val ColMissDef = 0xFFD32F2F.toInt()
val ColNoneDef = 0xFF555555.toInt()
val LightGreen = Color(0xFF8BC34A)
val Teal = Color(0xFF0F7B6C)

// الخلفيات: نهاري ٤ (أبيض · كريمي افتراضي · رمادي فاتح · أخضر فاتح)، ليلي ٢ (غامق · أغمق)
val DayBgs = listOf(0xFFFFFFFF.toInt(), 0xFFF8F2E4.toInt(), 0xFFF2F2F0.toInt(), 0xFFEDF3ED.toInt())
val NightBgs = listOf(0xFF0E1A14.toInt(), 0xFF08110C.toInt())
val DayBgNames = listOf("أبيض", "كريمي", "رمادي فاتح", "أخضر فاتح")
val NightBgNames = listOf("غامق", "أغمق")

fun mixc(a: Color, b: Color, t: Float): Color =
    Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t, 1f)
fun lightenC(c: Color, t: Float): Color = mixc(c, Color.White, t)
fun darkenC(c: Color, t: Float): Color = mixc(c, Color.Black, t)
fun luma(c: Color): Float = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue

/** لوحة الشاشة: كل الألوان البنيوية تُشتق من الخلفية المختارة، ولا لون أبيض أو أسود ثابت في أي مكان. */
data class Pal(
    val mem: Color, val miss: Color, val none: Color,
    val bg: Color, val card: Color, val row: Color,
    val text: Color, val sub: Color, val line: Color, val night: Boolean
)

val LocalPal = compositionLocalOf {
    Pal(Color(ColMemDef), Color(ColMissDef), Color(ColNoneDef),
        Color(0xFFF8F2E4), Color.White, Color(0xFFFCF9F2), Color(0xFF212121), Color(0xFF424242), Color(0xFFE0DCD0), false)
}

/** نظام ألوان ماتيريال مشتق من اللوحة: يضبط خلفية الحوارات ونصوصها وأزرارها في الوضعين. */
fun rafiqScheme(pal: Pal) = if (pal.night) darkColorScheme(
    primary = pal.mem, onPrimary = pal.bg, secondary = pal.mem,
    background = pal.bg, onBackground = pal.text, surface = pal.card, onSurface = pal.text,
    surfaceVariant = pal.row, onSurfaceVariant = pal.sub, outline = pal.line, error = pal.miss
) else lightColorScheme(
    primary = pal.mem, onPrimary = Color.White, secondary = pal.mem,
    background = pal.bg, onBackground = pal.text, surface = pal.card, onSurface = pal.text,
    surfaceVariant = pal.row, onSurfaceVariant = pal.sub, outline = pal.line, error = pal.miss
)

/** خط التطبيق (نفس خط عنوان التطبيق) — تُمرَّر به شاشة الإعدادات. */
val LocalKufi = staticCompositionLocalOf<FontFamily?> { null }

/** خط العناوين: Cairo (SIL OFL) — للعناوين وحدها، والمتن يبقى على Amiri. */
@Composable
fun rememberDisplayFont(): FontFamily? {
    val ctx = LocalContext.current
    return remember {
        runCatching {
            FontFamily(
                Font("fonts/Cairo-Variable.ttf", ctx.assets, weight = FontWeight.Bold),
                Font("fonts/Cairo-Variable.ttf", ctx.assets, weight = FontWeight.Normal)
            )
        }.getOrNull()
    }
}

@Composable
fun rememberKufiFont(): FontFamily? {
    val am = LocalContext.current.assets
    return remember(am) { runCatching { FontFamily(Font("fonts/NotoKufiArabic-Regular.ttf", am)) }.getOrNull() }
}

val TextDark: Color @Composable get() = LocalPal.current.text
val SubText: Color @Composable get() = LocalPal.current.sub
/** رمادي ثانوي أوضح للإعدادات: أغمق في النهاري وأفتح في الليلي. */
val SubStrong: Color @Composable get() = LocalPal.current.let { if (it.night) lightenC(it.sub, 0.45f) else darkenC(it.sub, 0.45f) }
val ScreenBg: Color @Composable get() = LocalPal.current.bg
val CardBg: Color @Composable get() = LocalPal.current.card
val RowBg: Color @Composable get() = LocalPal.current.row
val LineCol: Color @Composable get() = LocalPal.current.line

/** ألوان الهوية الثابتة (أزرق، تركوازي، أحمر داكن…) تفتح درجة واحدة في الليلي فقط. */
@Composable
fun tint(c: Color): Color = if (LocalPal.current.night) lightenC(c, 0.40f) else c

/** لون خط التطبيق المختار من الإعدادات. */
fun appInkColor(ink: Int, night: Boolean): Color = when (ink) {
    1 -> if (night) Color(0xFFE8D3B0) else Color(0xFF3B2A1A)
    2 -> if (night) Color(0xFFBFD4E8) else Color(0xFF12305A)
    3 -> if (night) Color(0xFFC6DFC6) else Color(0xFF14401F)
    else -> if (night) Color(0xFFF1F6F2) else Color(0xFF212121)
}

// ---------- model ----------
data class PageRec(val memAt: Long, val lastRev: Long, val interval: Int) {
    /** ٠ = المراجعة منتهية: لا موعد قادم ولا تنبيه، والصفحة تبقى محفوظة. */
    val finished: Boolean get() = interval <= 0
    fun nextRev(): Long = if (finished) Long.MAX_VALUE else lastRev + interval * 86400000L
    // Compare by day, not by time: a page due today is due from the start of today.
    fun overdue(today: Long): Boolean = !finished && dayStart(nextRev()) <= today
}

fun pkey(vol: Int, page: Int): Long = vol * 100000L + page
fun dayStart(ts: Long): Long {
    val c = Calendar.getInstance(); c.timeInMillis = ts
    c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}
fun fmtDate(ts: Long): String {
    val raw = SimpleDateFormat("d MMMM yyyy", Locale("ar")).format(Date(ts))
    return raw.map { if (it in '0'..'9') AR[it - '0'] else it }.joinToString("")
}
/** يوم الأسبوع والتاريخ بلا سنة: «السبت ١٢ ديسمبر». */
fun fmtDayDate(ts: Long): String {
    val raw = SimpleDateFormat("EEEE d MMMM", Locale("ar")).format(Date(ts))
    return raw.map { if (it in '0'..'9') AR[it - '0'] else it }.joinToString("")
}

private val AR = charArrayOf('٠','١','٢','٣','٤','٥','٦','٧','٨','٩')
/** عدّ عربي سليم: واحد، مثنّى، جمع قلة (٣-١٠)، تمييز مفرد (١١+). */
fun arCount(n: Int, one: String, two: String, few: String, many: String): String = when {
    n == 1 -> one
    n == 2 -> two
    n in 3..10 -> num(n) + " " + few
    else -> num(n) + " " + many
}

/** العدد مع وحدة الحفظ (صفحة/حديث) بصيغة الجمع الصحيحة. */
fun arUnit(n: Int, unit: String): String = if (unit == "page")
    arCount(n, "صفحة واحدة", "صفحتان", "صفحات", "صفحة")
else arCount(n, "حديث واحد", "حديثان", "أحاديث", "حديثًا")

fun num(n: Int): String = n.toString().map { if (it in '0'..'9') AR[it - '0'] else it }.joinToString("")
fun hhmm(h: Int): String = "${num(h)}:٠٠"
/** ١٢ ساعة بصيغة ص/م. */
fun hhmm12(h: Int): String {
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "${num(h12)}:٠٠ " + if (h < 12) "ص" else "م"
}

val intervals = listOf(2 to "يومان", 3 to "٣ أيام", 5 to "٥ أيام", 7 to "أسبوع", 14 to "أسبوعان", 30 to "شهر", 60 to "شهران")
fun ivLabel(d: Int): String = when {
    d <= 0 -> "المراجعة منتهية"
    d == 1 -> "يوم واحد"
    d == 2 -> "يومان"
    d in 3..10 -> num(d) + " أيام"
    else -> num(d) + " يوم"
}

class Store(ctx: Context) {
    private val appCtx = ctx.applicationContext
    private val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
    fun systemNight(): Boolean {
        val m = appCtx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        return m == android.content.res.Configuration.UI_MODE_NIGHT_YES
    }
    fun get(vol: Int, page: Int): PageRec? {
        val v = sp.getString("p:$vol:$page", null) ?: return null
        val f = v.split(",")
        if (f.size != 3) return null
        return PageRec(f[0].toLongOrNull() ?: 0L, f[1].toLongOrNull() ?: 0L, f[2].toIntOrNull() ?: 7)
    }
    fun put(vol: Int, page: Int, r: PageRec?) {
        val e = sp.edit()
        if (r == null) e.remove("p:$vol:$page") else e.putString("p:$vol:$page", "${r.memAt},${r.lastRev},${r.interval}")
        e.apply()
    }
    fun snapshot(): Map<Long, PageRec> {
        val m = HashMap<Long, PageRec>()
        for ((k, v) in sp.all) {
            if (k.startsWith("p:") && v is String) {
                val parts = k.split(":")
                if (parts.size != 3) continue
                val vol = parts[1].toIntOrNull() ?: continue
                val page = parts[2].toIntOrNull() ?: continue
                val f = v.split(",")
                if (f.size == 3) {
                    val mem = f[0].toLongOrNull() ?: continue
                    if (mem > 0L) m[pkey(vol, page)] = PageRec(mem, f[1].toLongOrNull() ?: mem, f[2].toIntOrNull() ?: 7)
                }
            }
        }
        return m
    }
    fun wipe() {
        // keep reading position and bookmarks: they are not part of the memorization record
        val keep = sp.all.filter { it.key.startsWith("lp:") || it.key.startsWith("bm:") || it.key == "lastvol" }
        val e = sp.edit().clear()
        keep.forEach { (k, v) -> when (v) { is Int -> e.putInt(k, v); is String -> e.putString(k, v) } }
        e.apply()
    }
    // سجلات الكتب الثلاثة: لكل حديث (كتاب، رقم حديث) في نطاق مستقل عن المجلدات
    fun getBook(book: Int, n: Int): PageRec? {
        val v = sp.getString("b:$book:$n", null) ?: return null
        val f = v.split(",")
        if (f.size != 3) return null
        return PageRec(f[0].toLongOrNull() ?: 0L, f[1].toLongOrNull() ?: 0L, f[2].toIntOrNull() ?: 7)
    }
    fun putBook(book: Int, n: Int, r: PageRec?) {
        val e = sp.edit()
        if (r == null) e.remove("b:$book:$n") else e.putString("b:$book:$n", "${r.memAt},${r.lastRev},${r.interval}")
        e.apply()
    }
    fun bookSnapshot(): Map<Long, PageRec> {
        val out = HashMap<Long, PageRec>()
        for ((k, v) in sp.all) {
            if (!k.startsWith("b:") || v !is String) continue
            val parts = k.split(":")
            if (parts.size != 3) continue
            val book = parts[1].toIntOrNull() ?: continue
            val n = parts[2].toIntOrNull() ?: continue
            val f = v.split(",")
            if (f.size == 3) {
                val mem = f[0].toLongOrNull() ?: continue
                if (mem > 0L) out[bpkey(book, n)] = PageRec(mem, f[1].toLongOrNull() ?: mem, f[2].toIntOrNull() ?: 7)
            }
        }
        return out
    }

    fun lastPage(vol: Int): Int = sp.getInt("lp:$vol", 0)    fun setLast(vol: Int, page: Int) { sp.edit().putInt("lp:$vol", page).putInt("lastvol", vol).apply() }
    var lastVol: Int
        get() = sp.getInt("lastvol", 0)
        set(v) { sp.edit().putInt("lastvol", v).apply() }
    fun bookmarks(vol: Int): List<Int> =
        (sp.getString("bm:$vol", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }.sorted()
    fun setBookmarks(vol: Int, pages: List<Int>) { sp.edit().putString("bm:$vol", pages.distinct().sorted().joinToString(",")).apply() }
    var lastBackupDay: String
        get() = sp.getString("lastBackupDay", "") ?: ""
        set(v) { sp.edit().putString("lastBackupDay", v).apply() }

    /** وحدة الحفظ: hadith أو page. الصفحة تتفعّل لما توصل خريطة الصفحات. */
    private var ownBooksAt = 0L
    private var ownBooksHas = false
    /** هل عند المستخدم كتب مضافة بنفسه (صفحات ممسوحة)؟ مخزّنة ثانية واحدة لأنها تُقرأ في كل تركيب. */
    fun hasOwnBooks(): Boolean {
        val now = System.currentTimeMillis()
        if (now - ownBooksAt > 1000L) {
            ownBooksHas = runCatching { Books.list(appCtx).isNotEmpty() }.getOrDefault(false)
            ownBooksAt = now
        }
        return ownBooksHas
    }
    /** وحدة الحفظ: hadith أو page. كتب المستخدم المضافة تفرض نظام الصفحات تلقائيًا في التطبيق كله. */
    var unit: String
        get() = if (hasOwnBooks()) "page" else (sp.getString("unit", "hadith") ?: "hadith")
        set(v) { sp.edit().putString("unit", v).apply() }
    // مجلد النسخ الاحتياطي المختار من منتقي النظام (SAF) — فارغ = المسار الافتراضي
    var backupTree: String
        get() = sp.getString("backupTree", "") ?: ""
        set(v) { sp.edit().putString("backupTree", v).apply() }
    var backupTreeName: String
        get() = sp.getString("backupTreeName", "") ?: ""
        set(v) { sp.edit().putString("backupTreeName", v).apply() }
    fun toggleBookmark(vol: Int, page: Int) {
        val l = bookmarks(vol).toMutableList()
        if (page in l) l.remove(page) else l.add(page)
        sp.edit().putString("bm:$vol", l.sorted().joinToString(",")).apply()
    }
    var defaultInterval: Int
        get() = sp.getInt("interval", 7)
        set(v) { sp.edit().putInt("interval", v).apply() }
    var reminderOn: Boolean
        get() = sp.getBoolean("reminder", false)
        set(v) { sp.edit().putBoolean("reminder", v).apply() }
    var reminderHour: Int
        get() = sp.getInt("hour", 8)
        set(v) { sp.edit().putInt("hour", v).apply() }
    var remBefore: Boolean
        get() = sp.getBoolean("remBefore", false)
        set(v) { sp.edit().putBoolean("remBefore", v).apply() }
    var userName: String
        get() = sp.getString("user", "") ?: ""
        set(v) { sp.edit().putString("user", v).apply() }
    var mode: String
        get() = sp.getString("mode", "المجلد") ?: "المجلد"
        set(v) { sp.edit().putString("mode", v).apply() }
    var cMem: Int
        get() = sp.getInt("cMem", ColMemDef)
        set(v) { sp.edit().putInt("cMem", v).apply() }
    var cMiss: Int
        get() = sp.getInt("cMiss", ColMissDef)
        set(v) { sp.edit().putInt("cMiss", v).apply() }
    var cNone: Int
        get() = sp.getInt("cNone", ColNoneDef)
        set(v) { sp.edit().putInt("cNone", v).apply() }
    // 0 نهاري · 1 ليلي · 2 حسب النظام
    var themeMode: Int
        get() = sp.getInt("themeMode", 0)
        set(v) { sp.edit().putInt("themeMode", v).apply() }
    // فهرس الخلفية داخل DayBgs / NightBgs
    /** حجم خط التطبيق كنسبة (١٠٠ = افتراضي). القارئ عنده حجمه المستقل. */
    var appFontScale: Int
        get() = sp.getInt("appFs", 100)
        set(v) { sp.edit().putInt("appFs", v.coerceIn(85, 140)).apply() }

    /** لون خط التطبيق: ٠ أسود · ١ بني · ٢ أزرق · ٣ أخضر. */
    var appInk: Int
        get() = sp.getInt("appInk", 0)
        set(v) { sp.edit().putInt("appInk", v.coerceIn(0, 3)).apply() }

    var bgDay: Int
        get() = sp.getInt("bgDay", 1)
        set(v) { sp.edit().putInt("bgDay", v).apply() }
    var bgNight: Int
        get() = sp.getInt("bgNight", 0)
        set(v) { sp.edit().putInt("bgNight", v).apply() }
}

// وضع الليل: 0 نهاري · 1 ليلي · 2 حسب النظام
fun isNight(store: Store): Boolean = store.themeMode == 1 || (store.themeMode == 2 && store.systemNight())

// أيقونات شريط الحالة وشريط التنقل: فاتحة على الخلفية الداكنة، داكنة على الفاتحة
fun applyBars(activity: android.app.Activity, dark: Boolean) {
    val w = activity.window
    w.statusBarColor = AColor.TRANSPARENT
    w.navigationBarColor = AColor.TRANSPARENT
    val c = WindowCompat.getInsetsController(w, w.decorView)
    c.isAppearanceLightStatusBars = !dark
    c.isAppearanceLightNavigationBars = !dark
}

class AppState(val store: Store) {
    var tick by mutableStateOf(0)
    var scr by mutableStateOf(Scr.Track)
    var vol by mutableStateOf(1)
    var searchOpen by mutableStateOf(false)
    var addBook by mutableStateOf(false)  // افتح «إضافة مجلد» فور الوصول لشاشة مجلداتي
    var listMode by mutableStateOf(0)   // 0 محفوظ · 1 يحتاج مراجعة · 2 غير محفوظ
    var jumpPage by mutableStateOf(-1)  // صفحة مطلوبة في القارئ (0-based)، -1 = آخر موضع
    var preSel by mutableStateOf<Set<Int>>(emptySet())  // صفحات مستحقة تُسلَّم لشاشة المجلد محدَّدة
    // «من الراوي»
    var rawiBook by mutableStateOf(1)
    var quiz by mutableStateOf<QuizSession?>(null)
    // قارئ الكتب الثلاثة
    var readerBook by mutableStateOf(1)
    var readerHadith by mutableStateOf(0)   // ٠ = كمّل من آخر موضع
    var qHadith by mutableStateOf<QHadith?>(null)
    // 1.4.29: real back stack. Every screen remembers where it was opened from,
    // so back returns to the actual previous screen instead of a fixed guess.
    private val stack = mutableStateListOf<Scr>()
    fun bump() { tick++ }
    /** يفتح شاشة ويحفظ الشاشة الحالية في سجل الرجوع. */
    fun go(s: Scr) {
        if (s == scr) return
        stack.add(scr)
        scr = s
    }
    /** يفتح شاشة جذرية (من القائمة الجانبية) ويُفرغ سجل الرجوع. */
    fun goRoot(s: Scr) {
        stack.clear()
        scr = s
    }
    /** زر الرجوع والإيماءة: يرجع للشاشة السابقة فعلًا. false = لا شيء للرجوع، يخرج من التطبيق. */
    fun back(): Boolean {
        if (stack.isNotEmpty()) { scr = stack.removeAt(stack.size - 1); return true }
        if (scr != Scr.Track) { scr = Scr.Track; return true }
        return false
    }
    fun canBack(): Boolean = stack.isNotEmpty() || scr != Scr.Track
    fun pal(): Pal {
        val night = isNight(store)
        val memBase = Color(store.cMem); val missBase = Color(store.cMiss); val noneBase = Color(store.cNone)
        if (!night) {
            val bg = Color(DayBgs[store.bgDay.coerceIn(0, DayBgs.size - 1)])
            val whiteish = luma(bg) > 0.985f
            val card = if (whiteish) Color.White else lightenC(bg, 0.85f)
            val row = if (whiteish) darkenC(bg, 0.05f) else lightenC(bg, 0.50f)
            return Pal(memBase, missBase, noneBase, bg, card, row,
                appInkColor(store.appInk, false), Color(0xFF424242), darkenC(bg, 0.10f), false)
        }
        val bg = Color(NightBgs[store.bgNight.coerceIn(0, NightBgs.size - 1)])
        val memN = if (store.cMem == ColMemDef) Color(0xFFA8DDB0) else lightenC(memBase, 0.45f)
        return Pal(memN, lightenC(missBase, 0.30f), lightenC(noneBase, 0.55f), bg,
            lightenC(bg, 0.09f), lightenC(bg, 0.15f),
            appInkColor(store.appInk, true), Color(0xFFC9D4CB), lightenC(bg, 0.20f), true)
    }
}

enum class Scr { Home, Track, Mid, Library, Reader, Grid, Volume, Schedule, Estimator, Settings, List, Rawi, RawiQuiz, RawiHadith, Files, Books, BookPages, BookViewer, BookRead, BookRecord, RawiBabs, ReadPick, Privacy, HowTo }

// ---------- actions ----------
fun memorize(st: AppState, vol: Int, pages: List<Int>, iv: Int? = null) {
    val now = System.currentTimeMillis(); val days = iv ?: st.store.defaultInterval
    pages.forEach { st.store.put(vol, it, PageRec(now, now, days)) }
    st.bump()
}
fun reviewPages(st: AppState, vol: Int, pages: List<Int>, iv: Int? = null) {
    val now = System.currentTimeMillis(); val days = iv ?: st.store.defaultInterval
    pages.forEach { p ->
        val r = st.store.get(vol, p)
        st.store.put(vol, p, PageRec(r?.memAt ?: now, now, days))
    }
    st.bump()
}
fun clearPages(st: AppState, vol: Int, pages: List<Int>) {
    pages.forEach { st.store.put(vol, it, null) }
    st.bump()
}
fun volStats(v: VolumeDef, data: Map<Long, PageRec>, today: Long): Triple<Int, Int, Int> {
    var green = 0; var orange = 0
    for (p in 1..v.pages) {
        val r = data[pkey(v.num, p)] ?: continue
        if (r.overdue(today)) orange++ else green++
    }
    return Triple(green, orange, v.pages - green - orange)
}

// ---------- shared UI ----------
@Composable
fun RafiqTheme(content: @Composable () -> Unit) {
    val ctxT = LocalContext.current
    val st = remember { Store(ctxT) }
    val d = LocalDensity.current
    val scale = st.appFontScale / 100f
    CompositionLocalProvider(LocalDensity provides Density(d.density, d.fontScale * scale)) {
        MaterialTheme(colorScheme = lightColorScheme(primary = Color(ColMemDef), background = ScreenBg, surface = CardBg), content = content)
    }
}

@Composable
fun AppBar(title: String, onBack: (() -> Unit)? = null, onMenu: (() -> Unit)? = null, onSearch: (() -> Unit)? = null, greenTitle: Boolean = false, kufiTitle: Boolean = false,
            icon: androidx.compose.ui.graphics.vector.ImageVector? = null, iconTint: Color? = null) {
    val titleFont: FontFamily? = rememberDisplayFont()
    Surface(color = CardBg, shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onSearch != null) IconButton(onClick = onSearch) { Icon(Icons.Default.Search, contentDescription = "بحث", tint = TextDark) }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = iconTint ?: (if (greenTitle) Color(ColMemDef) else TextDark),
                        modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                }
                Text(title, color = if (greenTitle) Color(ColMemDef) else TextDark, fontSize = 23.sp, fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center, maxLines = 1, softWrap = false, fontFamily = titleFont,
                    modifier = Modifier.padding(horizontal = 4.dp))
            }
            if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = TextDark) }
            else if (onMenu != null) IconButton(onClick = onMenu) { Icon(Icons.Default.Menu, contentDescription = "القائمة", tint = Color(ColMemDef)) }
            else if (onSearch == null) Spacer(Modifier.width(44.dp))
        }
    }
}

@Composable
fun DrawerItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, fontSize = 17.sp, color = TextDark)
    }
}

@Composable
fun SectionHeader(text: String) {
    Text(text, color = tint(Teal), fontSize = 19.sp, fontFamily = LocalKufi.current, fontWeight = FontWeight.Bold,
        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 8.dp), textAlign = TextAlign.Start)
}

@Composable
fun SettingRow(label: String, value: String? = null, onClick: (() -> Unit)? = null,
               icon: androidx.compose.ui.graphics.vector.ImageVector? = null, iconTint: Color = Color(ColMemDef),
               trailing: @Composable (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().background(CardBg).then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
        .padding(horizontal = 11.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        val kf = LocalKufi.current
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, fontSize = 13.sp, fontFamily = kf, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
        if (value != null) Text(value, fontSize = 13.sp, fontFamily = kf, color = SubStrong, modifier = Modifier.padding(start = 8.dp))
        trailing?.invoke()
    }
    HorizontalDivider(color = LineCol, thickness = 1.dp)
}

// ---------- main ----------
var pendingOpenSchedule = false

class MainActivity : ComponentActivity() {    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SplitMig.run(this)   // ترحيل أرقام الأحاديث مرة واحدة بعد فصل السجلات المدموجة
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = AColor.TRANSPARENT
        window.navigationBarColor = AColor.TRANSPARENT
        applyBars(this, isNight(Store(this)))
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel("reminders", "تذكير المراجعة", NotificationManager.IMPORTANCE_HIGH)
            ch.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            ch.setShowBadge(true)
            nm.createNotificationChannel(ch)
        }
        pendingOpenSchedule = intent?.getBooleanExtra("open_schedule", false) == true
        // 1.3.1: the links are read-only now, so drop once any list an older version saved on this device.
        val linksPrefs = getSharedPreferences("rafiq_links", Context.MODE_PRIVATE)
        if (!linksPrefs.getBoolean("locked_v1", false)) linksPrefs.edit().clear().putBoolean("locked_v1", true).apply()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme { Root() }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyBars(this, isNight(Store(this)))
    }
}

@Composable
fun Root() {
    val ctx = LocalContext.current
    val st = remember { AppState(Store(ctx)) }
    LaunchedEffect(Unit) {
        BackupScheduler.ensure(ctx)
        val todayKey = Backup.day(System.currentTimeMillis())
        if (st.store.lastBackupDay != todayKey) {
            val made = withContext(Dispatchers.IO) { Backup.save(ctx, st.store) }
            if (made != null) st.store.lastBackupDay = Backup.day(System.currentTimeMillis())
        }
    }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    // تحديث من القائمة الجانبية: فحص يدوي في نسخة direct، وصفحة المتجر في نسخة play
    var updDlg by remember { mutableStateOf(false) }
    var updMsg by remember { mutableStateOf<String?>(null) }
    var showUpd by remember { mutableStateOf(false) }
    val data = remember(st.tick) { st.store.snapshot() }
    val today = remember(st.tick) { dayStart(System.currentTimeMillis()) }
    val pal = remember(st.tick) { st.pal() }
    val nightNow = remember(st.tick) { isNight(st.store) }
    LaunchedEffect(nightNow) { (ctx as? android.app.Activity)?.let { applyBars(it, nightNow) } }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    if (pendingOpenSchedule) { pendingOpenSchedule = false; st.goRoot(Scr.Schedule) }

    BackHandler(enabled = st.searchOpen || st.canBack()) {
        if (st.searchOpen) st.searchOpen = false else st.back()
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) perm.launch("android.permission.POST_NOTIFICATIONS")
        st.bump()
    }
    if (BuildConfig.SELF_UPDATE) UpdateChecker()

    CompositionLocalProvider(LocalPal provides pal) {
        MaterialTheme(colorScheme = rafiqScheme(pal)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            // القائمة الجانبية تفتح من زرها أو من سحبة على الشاشات اللي فيها الزر بس.
            // على أي شاشة تانية (زي قارئ الملفات) مفيش سحب يفتحها، فسحب الصفحة مايتخطفش.
            val drawerGestures = st.scr == Scr.Home || st.scr == Scr.Mid || st.scr == Scr.Track
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = drawerGestures,
                drawerContent = {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        ModalDrawerSheet(modifier = Modifier.width(300.dp), drawerContainerColor = CardBg) {
                            Column(Modifier.fillMaxHeight().padding(top = 30.dp)) {
                                Text("رفيق حفظ السُّنَّة", color = Color(ColMemDef), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
                                DrawerItem(Icons.Default.Home, "الرئيسية", tint(Color(0xFF455A64))) { st.goRoot(Scr.Track); scope.launch { drawerState.close() } }
                                DrawerItem(Icons.Default.MenuBook, "القراءة والحفظ", tint(Color(0xFF5D4037))) { st.goRoot(Scr.ReadPick); scope.launch { drawerState.close() } }
                                DrawerItem(Icons.Default.Check, "تسجيل حفظ أو مراجعة", Color(ColMemDef)) { st.goRoot(Scr.Grid); scope.launch { drawerState.close() } }
                                DrawerItem(Icons.Default.Person, "من الراوي", tint(Color(0xFF6A1B9A))) { st.goRoot(Scr.Rawi); scope.launch { drawerState.close() } }
                                DrawerItem(Icons.Default.Folder, "كتبي", Color(ColMemDef)) { st.goRoot(Scr.Books); scope.launch { drawerState.close() } }
                                DrawerItem(Icons.Default.DateRange, "جدول المراجعة", SubText) { st.goRoot(Scr.Schedule); scope.launch { drawerState.close() } }
                                DrawerItem(Icons.Default.CalendarMonth, "تقدير تاريخ الختم", tint(Color(0xFFC62828))) { st.goRoot(Scr.Estimator); scope.launch { drawerState.close() } }
                                DrawerItem(Icons.Default.Settings, "الإعدادات", tint(Color(0xFF6D4C41))) { st.goRoot(Scr.Settings); scope.launch { drawerState.close() } }
                                DrawerItem(Icons.Default.HelpOutline, HowTo.TITLE, tint(Teal)) { st.goRoot(Scr.HowTo); scope.launch { drawerState.close() } }
                                DrawerItem(Icons.Default.Update, "التحقق من التحديثات", tint(Color(0xFF2E7D32))) {
                                    scope.launch { drawerState.close() }
                                    if (BuildConfig.SELF_UPDATE) {
                                        updMsg = null
                                        updDlg = true
                                        scope.launch {
                                            val latest = Updater.latestCode(ctx)
                                            updMsg = when {
                                                latest == null -> "تعذّر الاتصال بخادم التحديثات — تحقّق من الاتصال وأعد المحاولة."
                                                latest > Updater.currentCode(ctx) -> "يوجد إصدار جديد — ستُفتح نافذة التحديث"
                                                else -> "أنت على أحدث إصدار"
                                            }
                                            if (latest != null && latest > Updater.currentCode(ctx)) showUpd = true
                                        }
                                    } else {
                                        // نسخة المتجر: التحديث بييجي من جوجل بلاي، مفيش تنزيل APK من جوه التطبيق
                                        val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=com.hazem.rafiqalsunnah"))
                                        runCatching { ctx.startActivity(i) }.onFailure {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW,
                                                android.net.Uri.parse("https://play.google.com/store/apps/details?id=com.hazem.rafiqalsunnah")))
                                        }
                                    }
                                }
                                DrawerItem(Icons.Default.Share, "مشاركة التطبيق", tint(Color(0xFFC62828))) {
                                    val i = Intent(Intent.ACTION_SEND).setType("text/plain")
                                    i.putExtra(Intent.EXTRA_TEXT,
                                        "رفيق حفظ السُّنَّة — تطبيق لمتابعة حفظك ومراجعتك للحديث، ومعه ثلاثة كتب مشكولة: الأربعون النووية، ورياض الصالحين، وعمدة الأحكام.\n" +
                                        "للتحميل: " + APP_DOWNLOAD_URL)
                                    ctx.startActivity(Intent.createChooser(i, "مشاركة التطبيق"))
                                    scope.launch { drawerState.close() }
                                }
                            }
                        }
                    }
                }
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(Modifier.fillMaxSize().background(ScreenBg).statusBarsPadding()) {
                        if (!Features.routeAllowed(st.scr)) {
                            // لا سقوط صامت على الرئيسية: الشاشة المغلقة تُعلن نفسها
                            Column(Modifier.fillMaxSize()) {
                                AppBar("غير متاح", onBack = { st.back() })
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("هذه الشاشة غير متاحة في هذه النسخة.", fontSize = 14.sp, color = SubText)
                                }
                            }
                        } else when (st.scr) {
                            Scr.Home, Scr.Mid -> HomeScreen(st, data, today, { scope.launch { drawerState.open() } })
                            Scr.Track -> HomeScreen(st, data, today, { scope.launch { drawerState.open() } })
                            Scr.Books -> BooksScreen(st, { st.back() })
                            Scr.BookPages -> BookPagesScreen(st, data, today, st.vol, { st.back() })
                            Scr.BookViewer -> BookViewerScreen(st, st.vol, { st.back() })
                            Scr.BookRead -> BookReaderScreen(st, { st.back() })
                            Scr.BookRecord -> BookRecordScreen(st, data + st.store.bookSnapshot(), today, { st.back() })
                            Scr.ReadPick -> ReadPickScreen(st, { st.back() })
                            Scr.Library -> LibraryScreen(st, { st.back() }, { n -> st.vol = n; st.go(Scr.Reader) })
                            Scr.Reader -> ReaderScreen(st, st.vol, { st.back() })
                            Scr.Rawi -> RawiVolumesScreen(st, { st.back() })
                            Scr.RawiBabs -> RawiBabsScreen(st, { st.back() })
                            Scr.RawiQuiz -> RawiQuizScreen(st, { st.quiz = null; st.back() }, { h -> st.qHadith = h; st.go(Scr.RawiHadith) })
                            Scr.RawiHadith -> RawiHadithScreen(st, { st.back() })
                            Scr.Grid -> PickerScreen(st, data, today, { st.back() }, { n -> st.vol = n; st.go(Scr.Volume) }, { st.searchOpen = true })
                            Scr.Volume -> VolumeScreen(st, data, today, st.vol, { st.back() })
                            Scr.Schedule -> ScheduleScreen(st, data, today, { st.back() })
                            Scr.Files -> FilesScreen(st, { st.back() })
                            Scr.List -> StateListScreen(st, data, today, st.listMode, { st.back() })
                            Scr.Estimator -> EstimatorScreen(st, data, today, { st.back() })
                            Scr.Settings -> SettingsScreen(st, { st.back() })
                            Scr.HowTo -> HowToScreen(st, { st.back() })
                            Scr.Privacy -> PrivacyScreen({ st.back() })
                        }
                    }
                    if (st.searchOpen) SearchDialog(st, data, onOpen = { n -> st.vol = n; st.go(Scr.Volume) }, onClose = { st.searchOpen = false })
                    if (updDlg) {
                        AlertDialog(
                            onDismissRequest = { updDlg = false },
                            title = { Text("التحقق من التحديثات") },
                            text = { Text(updMsg ?: "جارٍ التحقق…", fontSize = 15.sp, color = TextDark) },
                            confirmButton = { TextButton(onClick = { updDlg = false }) { Text("إغلاق") } }
                        )
                    }
                    if (showUpd) UpdateChecker()
                    WelcomeDialog()
                }
            }
        }
    }
    }
}

@Composable
fun BigChoiceCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, color: Color, onClick: () -> Unit) {    Surface(color = CardBg, modifier = Modifier.fillMaxWidth().clickable { onClick() }, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(color.copy(alpha = 0.12f), RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                Text(sub, fontSize = 13.sp, color = SubText, modifier = Modifier.padding(top = 2.dp))
            }
            Icon(Icons.Default.ArrowBack, contentDescription = null, tint = SubText, modifier = Modifier.size(18.dp))
        }
    }
}

// ---------- home ----------
@Composable
fun HomeScreen(st: AppState, data: Map<Long, PageRec>, today: Long, onMenu: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val books = remember(st.tick) { Books.list(ctx) }
    val rp = remember { ReaderPrefs(ctx) }
    val unit = st.store.unit
    val bdata = remember(st.tick) { st.store.bookSnapshot() }
    val unitWord = if (unit == "page") "صفحة" else "حديث"
    // الكتب الثلاثة بنفس وحدة الحفظ المختارة: هي أساس اللوحة، لا مجلداته وحدها
    val three = remember(unit, st.tick, today) {
        RawiCatalog.books.map { bk ->
            Triple(bk, bookRows(QuizData.readingForBook(ctx, bk.v), bk.v, unit, rp.perPage, bdata, today), 0)
        }
    }
    val ownBooks = remember(st.tick) { Books.list(ctx) }
    // سجلات مجلداته هو فقط: مفاتيح صفحات مجلداته (1000..8999)، ولا تُقبل مفاتيح الكتب 900000000+
    val ownRecs = data.entries.filter { e ->
        val v = (e.key / 100000L).toInt()
        v >= Books.BASE && v < 9000 && ownBooks.any { it.id == v }
    }

    var green = 0; var red = 0; var grey = 0
    three.forEach { (_, rows, _) -> rows.forEach { row ->
        val r = row.rec
        when {
            r == null -> grey++
            r.overdue(today) -> red++
            else -> green++
        }
    } }
    // صفحات مجلداته: صف لكل صفحة معلنة، والحالة من سجل الصفحة نفسه — لا من حجم المخزن
    ownBooks.forEach { b ->
        for (pg in 1..b.pages) {
            val r = data[b.id * 100000L + pg]
            when {
                r == null -> grey++
                r.overdue(today) -> red++
                else -> green++
            }
        }
    }
    val total = green + red + grey

    // آخر نشاط ومواعيد المراجعة: من نفس السجلات، للمجلدات وللكتب الثلاثة معًا
    var lastMem = 0L; var lastRev = 0L
    ownRecs.forEach { e -> if (e.value.memAt > lastMem) lastMem = e.value.memAt; if (e.value.lastRev > lastRev) lastRev = e.value.lastRev }
    var nextDue = Long.MAX_VALUE
    ownRecs.forEach { e -> if (!e.value.finished && e.value.nextRev() >= today && e.value.nextRev() < nextDue) nextDue = e.value.nextRev() }
    data class Due(val name: String, val sub: String, val at: Long, val open: () -> Unit)
    val dues = ArrayList<Due>()
    ownRecs.forEach { e ->
        if (e.value.overdue(today)) {
            val v = (e.key / 100000L).toInt(); val pg = (e.key % 100000L).toInt()
            dues.add(Due(Books.nameOf(ctx, v), "صفحة " + num(pg), e.value.nextRev()) {
                st.preSel = setOf(pg); st.vol = v; st.go(Scr.BookPages)
            })
        }
    }
    three.forEach { (bk, rows, _) -> rows.forEach { row ->
        val r = row.rec ?: return@forEach
        if (r.memAt > lastMem) lastMem = r.memAt
        if (r.lastRev > lastRev) lastRev = r.lastRev
        if (!r.finished && r.nextRev() >= today && r.nextRev() < nextDue) nextDue = r.nextRev()
        if (r.overdue(today)) dues.add(Due(bk.name, row.label, r.nextRev()) {
            st.readerBook = bk.v; st.go(Scr.BookRecord)
        })
    } }
    val lastAct = maxOf(lastMem, lastRev)
    // وجهة «آخر حفظ»: نفس العنصر الذي صنع التاريخ، لا أول عنصر في القائمة
    var lastTarget: () -> Unit = {}
    var lastTargetT = 0L
    ownRecs.forEach { e ->
        val t = maxOf(e.value.memAt, e.value.lastRev)
        if (t > lastTargetT) {
            lastTargetT = t
            val v = (e.key / 100000L).toInt(); val pg = (e.key % 100000L).toInt()
            lastTarget = { st.preSel = setOf(pg); st.vol = v; st.go(Scr.BookPages) }
        }
    }
    three.forEach { (bk, rows, _) -> rows.forEach { row ->
        val rec = row.rec
        if (rec != null) {
            val t = maxOf(rec.memAt, rec.lastRev)
            if (t > lastTargetT) {
                lastTargetT = t
                val n = row.hadiths.firstOrNull() ?: 0
                lastTarget = { st.readerBook = bk.v; st.readerHadith = n; st.go(Scr.BookRead) }
            }
        }
    } }
    val revIsLast = lastRev > lastMem
    val late = dues.count { dayStart(it.at) < today }
    val sortedDues = dues.sortedBy { it.at }

    AppBar("رفيق حفظ السُّنَّة", onMenu = onMenu, greenTitle = true, kufiTitle = true, icon = Icons.Default.Home)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // ---------- سطر ترحيب بالاسم، نصّ لا زر ----------
        val myName = st.store.userName.trim()
        if (myName.isNotBlank()) {
            Text("السلام عليكم، " + myName, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = tint(Color(0xFF1B5E20)),
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp), textAlign = TextAlign.Start)
        }
        // ---------- اللوحة: الدونات والنشاط والمراجعات، على الكتب الثلاثة ومجلداته ----------
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), shape = RoundedCornerShape(8.dp), shadowElevation = 1.dp) {
            Column(Modifier.padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 6.dp), horizontalAlignment = Alignment.Start) {
                        LegendRow(pal.mem, "محفوظ", green, pal.mem, countColor = pal.mem, unitWord = unitWord) { st.listMode = 0; st.go(Scr.List) }
                        LegendRow(pal.miss, "يحتاج مراجعة", red, pal.miss, countColor = pal.miss, unitWord = unitWord) { st.listMode = 1; st.go(Scr.List) }
                        LegendRow(Color(0xFF424242), "غير محفوظ", grey, Color(0xFF424242), countColor = Color(0xFF424242), unitWord = unitWord) { st.listMode = 2; st.go(Scr.List) }
                    }
                    Box(Modifier.weight(1.45f).height(136.dp), contentAlignment = Alignment.Center) {
                        Donut(green, red, grey, pal, total, dia = 136, stroke = 22)
                    }
                }
            }
        }
        if (total == 0 || lastAct == 0L) {
            Surface(color = mixc(pal.card, pal.mem, 0.10f), modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), shape = RoundedCornerShape(8.dp)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Menu, contentDescription = null, tint = pal.mem, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("ابدأ من قائمة ☰: «تسجيل حفظ أو مراجعة» لتسجيل أول حديث، و«القراءة والحفظ» للقراءة.",
                        fontSize = 14.sp, color = TextDark, lineHeight = 19.sp)
                }
            }
        }
        if (lastAct > 0L) {
            // «آخر حفظ» ثم اليوم والتاريخ. أخضر وعلامة صح لو النشاط النهارده فعلًا، ورمادي لو أقدم.
            val actIsToday = dayStart(lastAct) == today
            val actIsYesterday = dayStart(lastAct) == dayStart(today - 86400000L)
            val actWord = if (revIsLast) "آخر مراجعة" else "آخر حفظ"
            val actDay = (if (actIsYesterday) "أمس " else "") + fmtDayDate(lastAct)
            val actTint = when {
                actIsToday -> if (revIsLast) pal.miss else pal.mem
                else -> Color(0xFF757575)
            }
            Surface(color = if (actIsToday) mixc(pal.card, if (revIsLast) pal.miss else pal.mem, 0.12f) else pal.row,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).clickable { lastTarget() }, shape = RoundedCornerShape(8.dp)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (actIsToday) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = null, tint = actTint, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(actWord, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Spacer(Modifier.width(10.dp))
                    Text(actDay, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                        color = if (actIsToday) actTint else Color(0xFF424242))
                }
            }
        }
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).clickable { st.go(Scr.Schedule) }, shape = RoundedCornerShape(8.dp), shadowElevation = 1.dp) {
            Column(Modifier.padding(12.dp)) {
                Text("مراجعات اليوم: " + (if (dues.isEmpty()) "لا يوجد" else num(dues.size)) + (if (late > 0) " (منها " + num(late) + " متأخرة)" else ""),
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (dues.isEmpty()) TextDark else pal.miss)
                sortedDues.take(3).forEach { d ->
                    val isLate = dayStart(d.at) < today
                    Text((if (isLate) "⚠ " else "") + d.name + " — " + d.sub + " — " + fmtDate(d.at),
                        fontSize = 14.sp, color = pal.miss, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).clickable { st.go(Scr.Schedule) }, shape = RoundedCornerShape(8.dp), shadowElevation = 1.dp) {
            Column(Modifier.padding(12.dp)) {
                Text("المراجعة القادمة: " + when {
                        nextDue != Long.MAX_VALUE -> fmtDate(nextDue)
                        late > 0 -> "لا توجد مراجعة قادمة — لديك " + num(late) + " متأخرة"
                        else -> "لا توجد مراجعات مجدولة"
                    },
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = if (nextDue == Long.MAX_VALUE) TextDark else pal.miss)
                sortedDues.groupBy { it.name }.entries.take(3).forEach { (_, list) ->
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(list.first().name + " : " + list.joinToString("، ") { it.sub },
                            fontSize = 13.sp, color = pal.miss, maxLines = 3, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = { list.first().open() }, colors = ButtonDefaults.buttonColors(containerColor = pal.miss),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) { Text("مراجعة", fontSize = 13.sp) }
                    }
                }
            }
        }

        // كارت من الراوي: مجموع إجاباتك في الكتب الثلاثة معًا، لا كتاب واحد
        RawiScoreCard(st)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
        Text(label, fontSize = 13.sp, color = TextDark)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(14.dp).background(color))
    }
}

@Composable
fun Donut(green: Int, red: Int, grey: Int, pal: Pal, total: Int, dia: Int = 280, stroke: Int = 44) {
    val sum = (green + red + grey).coerceAtLeast(1)
    // نسبة المحفوظ = الأخضر + الأحمر (اللي يحتاج مراجعة محفوظ برضه)، مطابقة للكسر والقائمة
    val pctTenths = kotlin.math.round((green + red) * 1000.0 / sum).toInt()   // النسبة بعُشر واحد
    val pctTxt = if (pctTenths % 10 == 0) num(pctTenths / 10)
                 else num(pctTenths / 10) + "\u066B" + num(pctTenths % 10)
    Box(Modifier.size(dia.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = stroke.dp.toPx()
            val d = size.minDimension - sw
            val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            val sz = Size(d, d)
            var start = -90f
            listOf(green to pal.mem, red to pal.miss, grey to pal.none).forEach { (v, c) ->
                if (v > 0) {
                    val sweep = 360f * v / sum
                    drawArc(color = c, startAngle = start, sweepAngle = sweep - 0.6f, useCenter = false, topLeft = tl, size = sz, style = Stroke(width = sw))
                    start += sweep
                }
            }
        }
        // النسبة تتوسّط الدونات هندسيًا، والمجموع يُرسم تحتها بإزاحة مطلقة فلا يزحزحها.
        Text(pctTxt + "\u066A", fontSize = if (dia <= 200) 22.sp else 30.sp, fontWeight = FontWeight.Bold, color = pal.mem)
        // الكسر يُرسم كصفّ من ثلاثة نصوص باتجاه LTR صريح، فلا يقلبه محرك الاتجاه في العربية
        // الكسر بالترتيب العربي: الصغير (المحفوظ + المراجعة) على اليمين، ثم «/»، ثم الإجمالي على الشمال
        Row(modifier = Modifier.align(Alignment.Center).offset(y = if (dia <= 200) 18.dp else 25.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(num(green + red), fontSize = if (dia <= 200) 11.sp else 13.sp, color = SubText)
            Text(" / ", fontSize = if (dia <= 200) 11.sp else 13.sp, color = SubText)
            Text(num(total), fontSize = if (dia <= 200) 11.sp else 13.sp, color = SubText)
        }
    }
}

@Composable
fun LegendRow(color: Color, label: String, count: Int, textColor: Color, countColor: Color = SubText, unitWord: String = "صفحة", onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(16.dp).background(color, RoundedCornerShape(3.dp)))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            // الاسم بلونه وبحجم مقروء، في سطر واحد لا يلتفّ
            Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textColor,
                maxLines = 1, softWrap = false)
            Text(num(count) + " " + unitWord, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = countColor, maxLines = 1)
        }
    }
}

@Composable
fun PageLine(vol: Int, page: Int, info: String, late: Boolean, textColor: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text((if (late) "⚠ " else "") + "المجلد " + num(vol) + " · صفحة " + num(page),
            fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textColor)
        Spacer(Modifier.weight(1f))
        Text(info, fontSize = 13.sp, color = SubText)
    }
}

data class PgRow(val vol: Int, val page: Int, val rec: PageRec?)

@Composable
fun StateListScreen(st: AppState, data: Map<Long, PageRec>, today: Long, mode: Int, onBack: () -> Unit) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    val title = when (mode) { 0 -> "المحفوظ"; 1 -> "يحتاج مراجعة"; else -> "غير محفوظ" }
    val rows: List<PgRow> = when (mode) {
        0 -> data.entries.filter { it.value.memAt > 0 && Books.isBookId((it.key / 100000L).toInt()) }
            .map { PgRow((it.key / 100000L).toInt(), (it.key % 100000L).toInt(), it.value) }
            .sortedWith(compareByDescending<PgRow> { it.rec!!.memAt })
        1 -> data.entries.filter { it.value.overdue(today) && Books.isBookId((it.key / 100000L).toInt()) }
            .map { PgRow((it.key / 100000L).toInt(), (it.key % 100000L).toInt(), it.value) }
            .sortedBy { it.rec!!.nextRev() }
        else -> {
            val out = ArrayList<PgRow>()
            Books.list(ctx).forEach { v -> for (p in 1..v.pages) if (data[pkey(v.id, p)] == null) out.add(PgRow(v.id, p, null)) }
            out
        }
    }
    val rpL = remember { ReaderPrefs(ctx) }
    val unitL = st.store.unit
    val bdataL = remember(st.tick) { st.store.bookSnapshot() }
    val bookList = remember(mode, st.tick, today) {
        RawiCatalog.books.flatMap { bk ->
            bookRows(QuizData.readingForBook(ctx, bk.v), bk.v, unitL, rpL.perPage, bdataL, today)
                .filter { r ->
                    val rec = r.rec
                    when (mode) {
                        0 -> rec != null && !rec.overdue(today)
                        1 -> rec != null && rec.overdue(today)
                        else -> rec == null
                    }
                }.map { bk to it }
        }
    }
    val totalRows = rows.size + bookList.size
    AppBar(title + " · " + num(totalRows), onBack = onBack)
    if (totalRows == 0) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(if (st.store.unit == "page") "لا توجد صفحات" else "لا توجد أحاديث", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SubText)
        }
    } else {
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding()) {
            if (bookList.isNotEmpty()) {
                item { SectionHeader("الكتب الثلاثة") }
                items(count = bookList.size) { i ->
                    val (bk, br) = bookList[i]
                    Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), shape = RoundedCornerShape(8.dp)) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            .clickable { st.readerBook = bk.v; st.readerHadith = br.hadiths.firstOrNull() ?: 0; st.go(Scr.BookRead) },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(bk.name + " · " + br.label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                Text(br.sub, fontSize = 12.sp, color = SubText, modifier = Modifier.padding(top = 2.dp))
                            }
                            Text(
                                when {
                                    br.rec == null -> "غير محفوظ"
                                    br.rec.overdue(today) -> "مستحق: " + fmtDate(br.rec.nextRev())
                                    br.rec.finished -> "المراجعة منتهية"
                                    else -> "المراجعة: " + fmtDate(br.rec.nextRev())
                                },
                                fontSize = 11.sp, color = if (br.rec == null) SubText else pal.miss
                            )
                        }
                    }
                }
            }
            if (rows.isNotEmpty()) item { SectionHeader("مجلداتك") }
            items(count = rows.size) { i ->
                val r = rows[i]
                Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), shape = RoundedCornerShape(8.dp)) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp).clickable { st.vol = r.vol; st.go(if (Books.isBookId(r.vol)) Scr.BookPages else Scr.Volume) },
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(Books.nameOf(ctx, r.vol) + " · صفحة " + num(r.page), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        Spacer(Modifier.weight(1f))
                        Text(
                            when {
                                r.rec == null -> "غير محفوظ"
                                r.rec.overdue(today) -> "مستحق: " + fmtDate(r.rec.nextRev())
                                r.rec.finished -> "المراجعة منتهية"
                                else -> "المراجعة: " + fmtDate(r.rec.nextRev())
                            },
                            fontSize = 12.sp,
                            color = if (r.rec == null) SubText else pal.miss
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                                st.vol = r.vol
                                if (Books.isBookId(r.vol)) {
                                    st.jumpPage = r.page
                                    st.go(if (Books.fileFor(ctx, r.vol) != null) Scr.BookViewer else Scr.BookPages)
                                } else {
                                    st.jumpPage = readerIndex(r.vol, r.page)
                                    st.go(Scr.Reader)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = pal.mem),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) { Text("انتقال", fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

// ---------- picker ----------
@Composable
fun PickerScreen(st: AppState, data: Map<Long, PageRec>, today: Long, onBack: () -> Unit, onOpen: (Int) -> Unit, onSearch: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val rp = remember { ReaderPrefs(ctx) }
    val unit = st.store.unit
    val bdata = remember(st.tick) { st.store.bookSnapshot() }
    val books = remember(st.tick) { Books.list(ctx) }
    AppBar("تسجيل حفظ أو مراجعة", onBack = onBack, icon = Icons.Default.Check, iconTint = Color(ColMemDef))
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text("حالة حفظك في الكتب الثلاثة وفي مجلداتك: الأخضر محفوظ، والأحمر يحتاج مراجعة، والرمادي لم يُسجَّل.",
            fontSize = 13.sp, color = SubText, lineHeight = 19.sp, modifier = Modifier.padding(bottom = 6.dp))
        SectionHeader("الكتب الثلاثة")
        RawiCatalog.books.forEach { bk ->
            val rows = remember(bk.v, unit, st.tick) { bookRows(QuizData.readingForBook(ctx, bk.v), bk.v, unit, rp.perPage, bdata, today) }
            val g = rows.count { it.rec != null && !it.rec.overdue(today) }
            val r = rows.count { it.rec != null && it.rec.overdue(today) }
            val n = rows.count { it.rec == null }
            Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { st.readerBook = bk.v; st.go(Scr.BookRecord) }) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(bk.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
                        Text(if (unit == "page") arCount(rows.size, "صفحة واحدة", "صفحتان", "صفحات", "صفحة") else arCount(rows.size, "حديث واحد", "حديثان", "أحاديث", "حديثًا"), fontSize = 12.sp, color = SubText)
                    }
                    Spacer(Modifier.height(6.dp))
                    StateBar(g = g, r = r, n = n, height = 14)
                    Spacer(Modifier.height(5.dp))
                    Row {
                        Text("محفوظ " + num(g), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                        Text(" · ", fontSize = 12.sp, color = SubText)
                        Text("يحتاج مراجعة " + num(r), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.miss)
                        Text(" · ", fontSize = 12.sp, color = SubText)
                        Text("غير محفوظ " + num(n), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.none)
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        SectionHeader("مجلداتك")
        if (books.isEmpty()) {
            Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("لا توجد مجلدات مضافة بعد", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Text("الكتب الثلاثة متاحة دون إضافة شيء. إن كان لديك ملف، فاضغط «إضافة مجلد».",
                        fontSize = 13.sp, color = SubText, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { st.addBook = true; st.go(Scr.Books) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(ColMemDef))) { Text("إضافة مجلد", fontSize = 14.sp) }
                }
            }
        } else {
            books.forEach { bk ->
                var g = 0; var r = 0; var bl = 0
                for (pg in 1..bk.pages) {
                    val rec = data[pkey(bk.id, pg)]
                    when {
                        rec == null -> bl++
                        rec.overdue(today) -> r++
                        else -> g++
                    }
                }
                Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { st.vol = bk.id; st.jumpPage = -1; st.go(Scr.BookPages) }) {
                    Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(bk.name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
                            Text(arCount(bk.pages, "صفحة واحدة", "صفحتان", "صفحات", "صفحة"), fontSize = 12.sp, color = SubText)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row {
                            Text("محفوظ " + num(g), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                            Text(" · ", fontSize = 12.sp, color = SubText)
                            Text("يحتاج مراجعة " + num(r), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.miss)
                            Text(" · ", fontSize = 12.sp, color = SubText)
                            Text("غير محفوظ " + num(bl), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.none)
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { st.addBook = true; st.go(Scr.Books) }, modifier = Modifier.fillMaxWidth().height(44.dp)) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("إضافة مجلد", fontSize = 14.sp, color = TextDark)
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun GridLegend(pal: Pal) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        GridLegendDot(pal.mem, "محفوظ")
        GridLegendDot(pal.miss, "مستحق للمراجعة")
        GridLegendDot(pal.none.copy(alpha = 0.45f), "لم يُسجَّل")
    }
}

@Composable
fun GridLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 12.dp)) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, fontSize = 11.sp, color = TextDark)
    }
}

/** خانة مجلد في شبكة المرجع (٣ أعمدة × ٤ صفوف): كتلة واحدة بلا إطار ولا بطاقة، وداخلها خطوط أفقية
 *  متصلة تتملأ بالأخضر من فوق لتحت بنسبة ما سُجّل من صفحات المجلد، والرقم وحده في وسطها بالأرقام العربية.
 *  غير المحفوظ كله بلون واحد هو pal.none. */
@Composable
fun VolumeTile(v: VolumeDef, g: Int, o: Int, n: Int, pal: Pal, data: Map<Long, PageRec>, today: Long, onClick: () -> Unit) {
    val rows = 14
    val total = if (v.pages > 0) v.pages else 1
    // خطوط الملء بنِسَب حقيقية من صفحات المجلد: أحمر = مستحق للمراجعة، أخضر = محفوظ، رمادي = لم يُسجَّل
    var redB = Math.round(o.toFloat() / total * rows)
    var greenB = Math.round(g.toFloat() / total * rows)
    if (o > 0 && redB == 0) redB = 1
    if (g > 0 && greenB == 0) greenB = 1
    if (redB > rows) redB = rows
    if (redB + greenB > rows) greenB = rows - redB
    BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(1f).background(pal.none).clickable { onClick() }) {
        val side = maxWidth.value
        Column(Modifier.fillMaxSize()) {
            for (i in 1..rows) {
                val c = when {
                    i <= redB -> pal.miss
                    i <= redB + greenB -> pal.mem
                    else -> pal.none
                }
                Box(Modifier.fillMaxWidth().weight(1f).background(c))
            }
        }
        Text(num(v.num), fontSize = (side * 0.34f).sp, lineHeight = (side * 0.36f).sp, fontWeight = FontWeight.Bold,
            color = Color.White, maxLines = 1, softWrap = false, modifier = Modifier.align(Alignment.Center))
    }
}

@Composable
fun SearchDialog(st: AppState, data: Map<Long, PageRec>, onOpen: (Int) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val results = remember(q) {
        if (q.isBlank()) emptyList()
        else Seed.volumes.flatMap { v -> v.books.map { b -> Triple(v.num, b.name, b.start) } }
            .filter { it.second.contains(q.trim()) }.take(30)
    }
    AlertDialog(onDismissRequest = onClose,
        title = { Text("بحث عن كتاب") },
        text = {
            Column {
                OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("اسم الكتاب") },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(count = results.size) { i ->
                        val r = results[i]
                        Column(Modifier.fillMaxWidth().clickable { onOpen(r.first) }.padding(vertical = 8.dp)) {
                            Text(r.second, fontSize = 15.sp)
                            Text("المجلد ${num(r.first)} · ص ${num(r.third)}", fontSize = 13.sp, color = SubText)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("إغلاق") } })
}

// ---------- volume ----------
@Composable
fun VolumeScreen(st: AppState, data: Map<Long, PageRec>, today: Long, volNum: Int, onBack: () -> Unit) {
    val pal = LocalPal.current
    val v = Seed.volume(volNum)
    var selected by remember(volNum) { mutableStateOf(st.preSel.filter { it in 1..v.pages }.toSet()) }
    var fromDue by remember(volNum) { mutableStateOf(st.preSel.isNotEmpty()) }
    LaunchedEffect(volNum) { st.preSel = emptySet() }
    var menu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var dragAnchor by remember(volNum) { mutableStateOf<Int?>(null) }
    var lastDragEnd by remember(volNum) { mutableStateOf(0L) }
    var selIv by remember(volNum) { mutableStateOf<Int?>(null) }
    var ivDlg by remember(volNum) { mutableStateOf(false) }
    fun pageAt(y: Float): Int? {
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size } ?: return null
        val k = info.key as? String ?: return null
        return if (k.startsWith("p")) k.drop(1).toIntOrNull() else null
    }
    AppBar("المجلد ${num(volNum)}", onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(v.title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("${v.sub} · " + arCount(v.pages, "صفحة واحدة", "صفحتان", "صفحات", "صفحة") + " · " + arCount(v.books.size, "كتاب واحد", "كتابان", "كتب", "كتابًا"), fontSize = 13.sp, color = SubText)
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "خيارات", tint = TextDark) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("تحديد كل الصفحات") }, onClick = { selected = (1..v.pages).toSet(); menu = false })
                            DropdownMenuItem(text = { Text("تحديد غير المحفوظ") }, onClick = {
                                selected = (1..v.pages).filter { data[pkey(volNum, it)] == null }.toSet(); menu = false
                            })
                            DropdownMenuItem(text = { Text("إلغاء التحديد") }, onClick = { selected = emptySet(); menu = false })
                        }
                    }
                }
                if (fromDue && selected.isNotEmpty()) Text("الصفحات المستحقة محدَّدة — راجعها ثم اضغط «مراجعة» تحت",
                    fontSize = 12.sp, color = pal.miss, modifier = Modifier.padding(bottom = 3.dp))
                if (selected.isNotEmpty()) Text("محدَّد: " + arUnit(selected.size, "page"), fontSize = 13.sp, color = tint(Color(0xFF1565C0)))
                else Text("اضغط مطوّلًا على صفحة ثم اسحب لتحديد عدة صفحات", fontSize = 12.sp, color = SubText)
            }
        }
        LazyColumn(Modifier.weight(1f).pointerInput(volNum) {
            detectDragGesturesAfterLongPress(
                onDragStart = { off ->
                    val p = pageAt(off.y) ?: return@detectDragGesturesAfterLongPress
                    dragAnchor = p
                    selected = selected + p
                },
                onDrag = { change, _ ->
                    change.consume()
                    val a = dragAnchor ?: return@detectDragGesturesAfterLongPress
                    val p = pageAt(change.position.y) ?: return@detectDragGesturesAfterLongPress
                    selected = selected + (minOf(a, p)..maxOf(a, p)).toSet()
                },
                onDragEnd = { dragAnchor = null; lastDragEnd = System.currentTimeMillis() },
                onDragCancel = { dragAnchor = null; lastDragEnd = System.currentTimeMillis() }
            )
        }, state = listState) {
            v.books.forEachIndexed { i, b ->
                val end = v.endOf(i)
                item(key = "h${b.start}") {
                    Surface(color = RowBg, modifier = Modifier.fillMaxWidth()) {
                        Text("${b.name}  (${num(b.start)} - ${num(end)})", color = tint(Teal), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
                items(count = end - b.start + 1, key = { idx -> "p" + (b.start + idx) }) { idx ->
                    val p = b.start + idx
                    val r = data[pkey(volNum, p)]
                    val isSel = selected.contains(p)
                    val selColor = tint(Color(0xFF1565C0))
                    Row(Modifier.fillMaxWidth().background(if (isSel) selColor.copy(alpha = 0.08f) else CardBg)
                        .clickable {
                            if (System.currentTimeMillis() - lastDragEnd > 300) selected = if (isSel) selected - p else selected + p
                        }
                        .padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                            when {
                                isSel -> Box(Modifier.size(22.dp).clip(CircleShape).background(selColor), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Check, contentDescription = "محدَّد", tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                                r == null -> Box(Modifier.size(18.dp).clip(CircleShape).border(1.5.dp, pal.none, CircleShape))
                                r.overdue(today) -> Box(Modifier.size(18.dp).clip(CircleShape).background(pal.miss))
                                else -> Box(Modifier.size(18.dp).clip(CircleShape).background(pal.mem))
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Text((if (r != null && r.overdue(today)) "⚠ " else "") + "صفحة ${num(p)}", fontSize = 15.sp, modifier = Modifier.weight(0.7f))
                        if (r != null) {
                            Box(Modifier.weight(1.5f).padding(start = 4.dp)) {
                                Text(if (r.finished) "المراجعة منتهية" else (if (r.overdue(today)) "مستحق مراجعة: " else "المراجعة القادمة: ") + fmtDate(r.nextRev()),
                                    fontSize = 10.sp, maxLines = 2, color = pal.miss,
                                    modifier = Modifier.background(pal.miss.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 2.dp))
                            }
                            Box(Modifier.weight(1.3f).padding(start = 4.dp)) {
                                Text("تسجيل: " + fmtDate(r.memAt), fontSize = 10.sp, maxLines = 2, color = pal.mem,
                                    modifier = Modifier.background(pal.mem.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 4.dp, vertical = 2.dp))
                            }
                        }
                    }
                    HorizontalDivider(color = RowBg)
                }
            }
            item { Spacer(Modifier.height(90.dp)) }
        }
        val lastReg = (if (selected.isNotEmpty()) selected.toList() else (1..v.pages).toList())
            .mapNotNull { data[pkey(volNum, it)]?.memAt }.maxOrNull()
        Surface(shadowElevation = 8.dp, color = CardBg) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("دورية المراجعة:", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Spacer(Modifier.width(8.dp))
                    Surface(color = pal.miss.copy(alpha = 0.12f), shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable { ivDlg = true }) {
                        Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(ivLabel(selIv ?: st.store.defaultInterval), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                color = pal.miss, textDecoration = TextDecoration.Underline)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "اختيار مدة المراجعة",
                                tint = pal.miss, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (selIv == null) {
                        Spacer(Modifier.width(6.dp))
                        Text("(الافتراضي)", fontSize = 12.sp, color = SubText)
                    }
                    Spacer(Modifier.weight(1f))
                    // سطر للعنوان وسطر للتاريخ كاملًا، بلا لفّ داخل التاريخ، والاثنان Bold.
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("تاريخ التسجيل:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SubText,
                            maxLines = 1, softWrap = false)
                        Text(lastReg?.let { fmtDate(it) } ?: "—", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            color = SubText, maxLines = 1, softWrap = false)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { memorize(st, volNum, selected.toList(), selIv); selected = emptySet() }, enabled = selected.isNotEmpty(),
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.mem)) { Text("حفظ") }
                    Button(onClick = { reviewPages(st, volNum, selected.toList(), selIv); selected = emptySet() }, enabled = selected.isNotEmpty(),
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.miss)) { Text("مراجعة") }
                    OutlinedButton(onClick = { clearPages(st, volNum, selected.toList()); selected = emptySet() }, enabled = selected.isNotEmpty(),
                        modifier = Modifier.weight(1f)) { Text("إزالة") }
                }
            }
        }
        if (ivDlg) IntervalDialog(selIv, st.store.defaultInterval, onPick = { selIv = it; ivDlg = false }, onDismiss = { ivDlg = false })
    }
}

// ---------- schedule ----------
@Composable
fun ScheduleScreen(st: AppState, data: Map<Long, PageRec>, today: Long, onBack: () -> Unit, startTab: Int = 0) {
    val pal = LocalPal.current
    val ctx = LocalContext.current
    // ٠ اليوم · ١ بكرة · ٢ هذا الأسبوع · ٣ الكل — نفس تبويبات نسخة الويب
    var tab by remember { mutableStateOf(startTab) }
    val tomorrow = dayStart(today + 86400000L)
    // «هذا الأسبوع» = أسبوع تقويمي من الاثنين للأحد، مش شباك متحرك
    val dowOffset = run {
        val c = java.util.Calendar.getInstance()
        c.timeInMillis = today
        (c.get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7   // الاثنين = ٠ … الأحد = ٦
    }
    val weekStart = dayStart(today - dowOffset * 86400000L)
    val weekEnd = dayStart(weekStart + 6 * 86400000L)
    // كل السجلات: الكتب الثلاثة ومجلدات المستخدم معًا، زي ما الرئيسية بتحسب
    val all = data.entries.map { Triple((it.key / 100000L).toInt(), (it.key % 100000L).toInt(), it.value) }
        .filter { !it.third.finished }
    val rows = all
        .filter {
            val due = dayStart(it.third.nextRev())
            when (tab) {
                0 -> due <= today
                1 -> due == tomorrow
                2 -> due >= weekStart && due <= weekEnd
                else -> true
            }
        }
        .sortedWith(compareBy({ dayStart(it.third.nextRev()) }, { it.first }, { it.second }))
    val rpS = remember { ReaderPrefs(ctx) }
    val unitS = st.store.unit
    val bdataS = remember(st.tick) { st.store.bookSnapshot() }
    val bookDue = remember(tab, st.tick, today) {
        val out = ArrayList<Triple<Int, Long, Int>>()
        RawiCatalog.books.forEach { bk ->
            // العدّ بوحدة الحفظ المختارة: حديث في وضع الحديث، صفحة في وضع الصفحة (نظام واحد في التطبيق)
            val recs = bookRows(QuizData.readingForBook(ctx, bk.v), bk.v, unitS, rpS.perPage, bdataS, today)
                .mapNotNull { it.rec }.filter { !it.finished }
            recs.groupBy { dayStart(it.nextRev()) }.forEach { (day, l) ->
                val keep = when (tab) {
                    0 -> day <= today
                    1 -> day == tomorrow
                    2 -> day >= weekStart && day <= weekEnd
                    else -> true
                }
                if (keep) out.add(Triple(bk.v, day, l.size))
            }
        }
        out.sortedBy { it.second }
    }
    AppBar("جدول المراجعة", onBack = onBack, icon = Icons.Default.DateRange)
    Column(Modifier.fillMaxSize()) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.Center) {
        listOf("اليوم", "غدًا", "هذا الأسبوع", "الكل").forEachIndexed { i, label ->
            val sel = tab == i
            Box(Modifier.padding(horizontal = 3.dp).clip(RoundedCornerShape(14.dp))
                .background(if (sel) pal.miss else RowBg)
                .clickable { tab = i }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(label, fontSize = 13.sp, color = if (sel) Color.White else TextDark)
            }
        }
    }
    HorizontalDivider(color = LineCol)
    if (rows.isEmpty() && bookDue.isEmpty()) {
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = pal.miss, modifier = Modifier.size(56.dp))
                Spacer(Modifier.height(10.dp))
                Text("لا توجد مراجعات مستحقة", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.miss)
                Text("سجّل حفظك أولًا من «تسجيل الحفظ أو المراجعة»", fontSize = 14.sp, color = SubText)
            }
        }
    } else {
        LazyColumn(Modifier.fillMaxSize().weight(1f).navigationBarsPadding()) {
            rows.groupBy { dayStart(it.third.nextRev()) }.forEach { (day, dayRows) ->
                item(key = "d" + day) {
                    val isLate = day < today
                    Surface(color = RowBg, modifier = Modifier.fillMaxWidth()) {
                        Text((if (isLate) "⚠ " else "") + fmtDate(day),
                            color = pal.miss, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                    }
                }
                dayRows.groupBy { it.first }.forEach { (vol, list) ->
                    val pages = list.map { it.second }.sorted()
                    item(key = "d" + day + "v" + vol) {
                        Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp), shape = RoundedCornerShape(8.dp)) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(Books.nameOf(ctx, vol) + " : الصفحات " + pages.joinToString(", ") { num(it) },
                                    fontSize = 13.sp, color = pal.miss, maxLines = 3, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Button(onClick = { st.preSel = pages.toSet(); st.vol = vol; st.go(if (Books.isBookId(vol)) Scr.BookPages else Scr.Volume) },
                                    colors = ButtonDefaults.buttonColors(containerColor = pal.miss),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) { Text("مراجعة", fontSize = 13.sp) }
                            }
                        }
                    }
                }
            }
            if (bookDue.isNotEmpty()) {
                item { SectionHeader("الكتب الثلاثة") }
                items(count = bookDue.size) { i ->
                    val (bv, day, cnt) = bookDue[i]
                    val isLate = day < today
                    Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp), shape = RoundedCornerShape(8.dp)) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text((if (isLate) "⚠ " else "") + RawiCatalog.nameOf(bv) + " " +
                                    (if (unitS == "page") arCount(cnt, "صفحة واحدة", "صفحتان", "صفحات", "صفحة")
                                     else arCount(cnt, "حديث واحد", "حديثان", "أحاديث", "حديثًا")),
                                    fontSize = 13.sp, color = pal.miss, fontWeight = FontWeight.Bold)
                                Text(fmtDate(day), fontSize = 12.sp, color = SubText, modifier = Modifier.padding(top = 2.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(onClick = { st.readerBook = bv; st.go(Scr.BookRecord) },
                                colors = ButtonDefaults.buttonColors(containerColor = pal.miss),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp)) { Text("مراجعة", fontSize = 13.sp) }
                        }
                    }
                }
            }
        }
    }
    }
}

// ---------- estimator ----------
@Composable
fun EstimatorScreen(st: AppState, data: Map<Long, PageRec>, today: Long, onBack: () -> Unit) {
    val pal = LocalPal.current
    val lineCol = LineCol
    var perDay by remember { mutableStateOf(1) }
    var unitIdx by remember { mutableStateOf(0) }   // 0 يوم · 1 أسبوع · 2 شهر
    var includeMem by remember { mutableStateOf(false) }
    var scope by remember { mutableStateOf(ScopeSel()) }
    var scopeDlg by remember { mutableStateOf(false) }
    val unit = listOf("يوم", "أسبوع", "شهر")[unitIdx]
    val ctxE = LocalContext.current
    val rpE = remember { ReaderPrefs(ctxE) }
    val bookUnit = st.store.unit
    val bdata = remember(st.tick) { st.store.bookSnapshot() }
    var bookUnitsTotal = 0
    var bookUnitsDone = 0
    RawiCatalog.books.forEach { b ->
        val pool = remember(b.v) { QuizData.readingForBook(ctxE, b.v) }
        val rows = remember(b.v, bookUnit, st.tick, scope) {
            bookRows(pool, b.v, bookUnit, rpE.perPage, bdata, today)
                .filter { row -> row.hadiths.any { n -> pool.firstOrNull { it.n == n }?.let { h -> scope.allows(b.v, h.k, h.b) } ?: true } }
        }
        bookUnitsTotal += rows.size
        bookUnitsDone += rows.count { it.rec != null }
    }
    val total = Books.totalPages(ctxE).coerceAtLeast(0) + bookUnitsTotal
    if (total == 0) {
        AppBar("تقدير تاريخ الختم", onBack = onBack, icon = Icons.Default.CalendarMonth)
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("أضف مجلدًا أولًا", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextDark)
                Spacer(Modifier.height(6.dp))
                Text("يحتاج تقدير تاريخ الختم إلى تسجيل صفحات أو أحاديث أولًا.", fontSize = 14.sp, color = SubText, textAlign = TextAlign.Center)
            }
        }
        return
    }
    // المحفوظ من صفوف الصفحات وحدها (لا من حجم المخزن، ولا يُضاف مرتين)
    val memorized = bookUnitsDone
    val remaining = if (includeMem) total else (total - memorized).coerceAtLeast(0)
    // المعدّل يُحوَّل إلى وحدة في اليوم مرة واحدة، ثم الأيام = الباقي ÷ معدّل اليوم.
    // (قبل كده كان بيضرب في ٧ في كل الحالات، فمعدّل صفحة في اليوم كان بيتحسب ١٥٣٣ يومًا لـ٢١٩ صفحة.)
    val perDayExact = when (unitIdx) { 1 -> perDay / 7.0; 2 -> perDay / 30.0; else -> perDay.toDouble() }
    val days = if (perDayExact <= 0.0) 0 else kotlin.math.ceil(remaining / perDayExact).toInt()
    val endDate = today + days * 86400000L
    val unitWord = if (bookUnit == "page") "صفحة" else "حديث"
    val pct = if (total == 0) 0 else memorized * 100 / total
    val pctTenthsEst = if (total == 0) 0 else kotlin.math.round(memorized * 1000.0 / total).toInt()
    val pctTxtEst = if (pctTenthsEst % 10 == 0) num(pctTenthsEst / 10)
                    else num(pctTenthsEst / 10) + "\u066B" + num(pctTenthsEst % 10)
    AppBar("تقدير تاريخ الختم", onBack = onBack)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    // عجلة مصغّرة: ٣ صفوف ظاهرة فقط، والرقم المختار كبير جوه إطار الاختيار
                    WheelPicker(1, 30, perDay, itemH = 38.dp, width = 80.dp, rows = 3,
                        selSp = 29, otherSp = 17, fade = true) { perDay = it }
                    // الكلمة ملازقة للرقم المختار: «١٠ حديث في يوم» في سطر واحد
                    Column(Modifier.padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(unitWord, fontSize = 14.sp, color = SubText)
                        Text("في " + unit, fontSize = 14.sp, color = SubText)
                    }
                }
                // اختيار الوحدة شرائح مستقلة: مفيش صفوف مجاورة تتقارن بالأرقام
                Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.Center) {
                    listOf("يوم", "أسبوع", "شهر").forEachIndexed { i, label ->
                        val sel = unitIdx == i
                        Box(Modifier.padding(horizontal = 3.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (sel) pal.mem else RowBg)
                            .clickable { unitIdx = i }.padding(horizontal = 14.dp, vertical = 6.dp)) {
                            Text(label, fontSize = 13.sp, color = if (sel) Color.White else TextDark)
                        }
                    }
                }
                HorizontalDivider(color = lineCol)
                // النطاق: اختيار صريح بنفس مكوّن شاشة التسجيل
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(pal.line.copy(alpha = 0.35f))
                    .clickable { scopeDlg = true }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.List, contentDescription = null, tint = pal.mem, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("نطاق التقدير", fontSize = 11.sp, color = SubText)
                        Text(scope.summary(RawiCatalog.books.map { it.v to it.name }) { v -> RawiSections.of(ctxE, v) },
                            fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark, maxLines = 2)
                    }
                    Text("تغيير", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("العمل المتبقي", fontSize = 13.sp, color = SubText, modifier = Modifier.weight(1f))
                    listOf(false to "الباقي من النطاق", true to "النطاق كاملًا").forEach { (v, label) ->
                        val sel = includeMem == v
                        Box(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(14.dp))
                            .background(if (sel) pal.mem else RowBg)
                            .clickable { includeMem = v }.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(label, fontSize = 12.sp, color = if (sel) Color.White else TextDark)
                        }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(169.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val sw = 19.dp.toPx()
                        val d = size.minDimension - sw
                        val tl = Offset((size.width - d) / 2f, (size.height - d) / 2f)
                        val sz = Size(d, d)
                        drawArc(color = lineCol, startAngle = -90f, sweepAngle = 360f, useCenter = false, topLeft = tl, size = sz,
                            style = Stroke(width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                        if (pct > 0) drawArc(color = pal.mem, startAngle = -90f, sweepAngle = 360f * pct / 100f, useCenter = false,
                            topLeft = tl, size = sz, style = Stroke(width = sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(pctTxtEst + "\u066A", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                        Text("محفوظ", fontSize = 12.sp, color = SubText)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("تاريخ الختم المتوقع", fontSize = 13.sp, color = SubText)
                Text(fmtDate(endDate), fontSize = 23.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                Text(arCount(days, "يوم واحد", "يومان", "أيام", "يومًا") + " · " + arUnit(remaining, unit) + " متبقية", fontSize = 13.sp, color = TextDark)
                Text("بمعدل " + arUnit(perDay, unit) + " في " + unit, fontSize = 13.sp, color = SubText)
                if (Books.totalPages(ctxE) > 0) {
                    Text("منها " + arUnit(Books.totalPages(ctxE), "page") + " في مجلداتك", fontSize = 13.sp, color = SubText)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    if (scopeDlg) {
        ScopeDialog(
            title = "نطاق التقدير",
            books = RawiCatalog.books.map { it.v to it.name },
            sectionsOf = { v -> RawiSections.of(ctxE, v) },
            sel = scope,
            onApply = { scope = it; scopeDlg = false },
            onDismiss = { scopeDlg = false }
        )
    }
}

// ---------- settings ----------
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun WheelPicker(min: Int, max: Int, initial: Int,
                itemH: Dp = 40.dp, width: Dp = 150.dp, rows: Int = 5,
                selSp: Int = 26, otherSp: Int = 18, fade: Boolean = false,
                onChange: (Int) -> Unit) {
    val list = remember(min, max) { (min..max).toList() }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (initial - min).coerceIn(0, (max - min).coerceAtLeast(0)))
    val centered by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - mid) }?.index ?: 0
        }
    }
    LaunchedEffect(centered) { if (list.isNotEmpty()) onChange(list[centered.coerceIn(0, list.size - 1)]) }
    val pad = itemH * ((rows - 1) / 2)
    Box(Modifier.height(itemH * rows).width(width), contentAlignment = Alignment.Center) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = pad),
            flingBehavior = rememberSnapFlingBehavior(state)) {
            items(count = list.size) { i ->
                val sel = i == centered
                Box(Modifier.height(itemH).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(num(list[i]), fontSize = (if (sel) selSp else otherSp).sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                        color = if (sel) TextDark else Color(0xFF6B655C))
                }
            }
        }
        // تلاشٍ أعلى وأسفل حتى تبدو عجلة تُلفّ لا قائمة مقصوصة
        if (fade) {
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(itemH * 0.55f)
                .background(Brush.verticalGradient(listOf(CardBg, CardBg.copy(alpha = 0f)))))
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(itemH * 0.55f)
                .background(Brush.verticalGradient(listOf(CardBg.copy(alpha = 0f), CardBg))))
        }
        Box(Modifier.fillMaxWidth().height(itemH).border(1.dp, Color(0xFF6E6A62), RoundedCornerShape(8.dp)))
    }
}

/** عجلة نصوص (يوم · أسبوع · شهر) بنفس شكل عجلة الأرقام. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun WheelText(items: List<String>, initial: Int, onChange: (Int) -> Unit) {
    val itemH = 40.dp
    val state = rememberLazyListState(initialFirstVisibleItemIndex = initial.coerceIn(0, items.size - 1))
    val centered by remember {
        derivedStateOf {
            val info = state.layoutInfo
            val mid = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { kotlin.math.abs((it.offset + it.size / 2) - mid) }?.index ?: 0
        }
    }
    LaunchedEffect(centered) { onChange(centered.coerceIn(0, items.size - 1)) }
    Box(Modifier.height(itemH * 5).width(120.dp), contentAlignment = Alignment.Center) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = itemH * 2),
            flingBehavior = rememberSnapFlingBehavior(state)) {
            items(count = items.size) { i ->
                val sel = i == centered
                Box(Modifier.height(itemH).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(items[i], fontSize = if (sel) 22.sp else 16.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                        color = if (sel) TextDark else SubText)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(itemH).border(1.dp, SubText, RoundedCornerShape(6.dp)))
    }
}

@Composable
fun IntervalDialog(current: Int?, dflt: Int, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    val pal = LocalPal.current
    val start = (current ?: dflt).coerceIn(0, 90)
    var v by remember { mutableStateOf(start) }
    AlertDialog(onDismissRequest = onDismiss, title = { Text("مدة المراجعة") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("دورية المراجعة بالأيام", fontSize = 14.sp, color = SubText)
                Spacer(Modifier.height(6.dp))
                WheelPicker(0, 90, start) { v = it }
                Spacer(Modifier.height(6.dp))
                Text(ivLabel(v), fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.miss)
                if (v == 0) {
                    Spacer(Modifier.height(4.dp))
                    Text("لا مراجعة قادمة لهذا العنصر، فيبقى محفوظًا ولا يدخل الجدول", fontSize = 12.sp, color = SubText, textAlign = TextAlign.Center)
                }
                if (current != null) {
                    Spacer(Modifier.height(8.dp))
                    Text("استخدام الافتراضي (" + ivLabel(dflt) + ")", fontSize = 13.sp, color = pal.miss,
                        modifier = Modifier.clickable { onPick(null) }.padding(6.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onPick(v) }) { Text("موافق", fontSize = 16.sp, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء") } })
}

// ---------- files & backup ----------
@Composable
fun FilesScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val kufi = LocalKufi.current
    val scope = rememberCoroutineScope()
    var impDlg by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var treeLabel by remember { mutableStateOf(Backup.folderLabel(ctx, st.store)) }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (text == null) msg = "تعذّر قراءة الملف"
            else {
                val n = runCatching { Backup.importJson(st.store, text) }.getOrDefault(-1)
                msg = if (n < 0) "الملف ليس نسخة احتياطية صالحة" else "تم استيراد " + arCount(n, "سجل واحد", "سجلين", "سجلات", "سجلًا")
                if (n >= 0) st.bump()
            }
        }
    }
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val ok = runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }.isSuccess
            st.store.backupTree = uri.toString()
            st.store.backupTreeName = Backup.treeName(ctx, uri)
            treeLabel = Backup.folderLabel(ctx, st.store)
            msg = if (ok) "مكان النسخ الآن: " + treeLabel else "تغيّر المكان، لكن النظام لم يمنح صلاحية دائمة للمجلد"
            st.bump()
        }
    }
    AppBar("الملفات", onBack = onBack, icon = Icons.Default.FolderOpen)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 22.dp)) {

        if (Features.VOLUME_IMPORT) {
        SectionHeader("ملفات المجلدات")
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            shape = RoundedCornerShape(12.dp), shadowElevation = 1.dp) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = { impDlg = true }, shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                    Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تحميل الملفات", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Text("وورد و PDF لكل مجلد", fontSize = 14.sp, fontFamily = kufi, color = SubText, modifier = Modifier.weight(1f))
            }
        }

        }
        SectionHeader("النسخة الاحتياطية")
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            shape = RoundedCornerShape(12.dp), shadowElevation = 1.dp) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Folder, contentDescription = null, tint = tint(Color(0xFF00695C)), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("مكان المجلد الحالي:", fontSize = 14.sp, fontFamily = kufi, color = SubText)
                    Spacer(Modifier.width(6.dp))
                    Text(treeLabel, fontSize = 13.sp, fontFamily = kufi, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { runCatching { treePicker.launch(null) } },
                    modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(10.dp)) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("تغيير مكان المجلد", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    Button(onClick = {
                        if (!busy) {
                            busy = true; msg = null
                            scope.launch {
                                val n = withContext(Dispatchers.IO) { Backup.save(ctx, st.store) }
                                if (n != null) st.store.lastBackupDay = Backup.day(System.currentTimeMillis())
                                busy = false
                                msg = if (n != null) "تم إنشاء نسخة: " + n else "تعذّر إنشاء النسخة"
                                st.bump()
                            }
                        }
                    }, enabled = !busy, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(10.dp)) {
                        Text(if (busy) "جارٍ الإنشاء…" else "نسخ احتياطي", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.width(10.dp))
                    OutlinedButton(onClick = {
                        runCatching { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
                    }, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(10.dp)) {
                        Text("استعادة", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(if (st.store.lastBackupDay.isBlank()) "آخر نسخة: لا توجد بعد" else "آخر نسخة: " + st.store.lastBackupDay,
                    fontSize = 13.sp, color = SubText)
                Text("نسخة تلقائية كل يوم الساعة " + hhmm12(BackupScheduler.HOUR) + "، ويُحتفظ بآخر " + num(Backup.KEEP) + " نسخ.",
                    fontSize = 13.sp, color = SubText, modifier = Modifier.padding(top = 2.dp))
            }
        }
        msg?.let { Text(it, fontSize = 13.sp, color = pal.mem, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) }

        Text("خطر", color = tint(Color(0xFFC62828)), fontSize = 19.sp, fontFamily = kufi, fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 22.dp, bottom = 8.dp), textAlign = TextAlign.Start)
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
            shape = RoundedCornerShape(12.dp), shadowElevation = 1.dp) {
            Column(Modifier.padding(12.dp)) {
                Button(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC62828), contentColor = Color.White)) {
                    Text("تصفير كل بيانات المتابعة", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Text("يمسح كل ما سجّلته من حفظ ومراجعة، ولا يمسّ موضع القراءة ولا العلامات.",
                    fontSize = 13.sp, color = SubText, modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
    if (impDlg) ImportDialog(st) { impDlg = false }
    if (confirm) {
        AlertDialog(onDismissRequest = { confirm = false }, title = { Text("تأكيد") },
            text = { Text("سيتم حذف كل ما سجّلته من حفظ ومراجعة.") },
            confirmButton = { TextButton(onClick = { st.store.wipe(); st.bump(); confirm = false }) { Text("حذف", color = Color(0xFFC62828)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("إلغاء") } })
    }
}

@Composable
fun SettingsScreen(st: AppState, onBack: () -> Unit) {
    val kufi = rememberKufiFont()
    CompositionLocalProvider(LocalKufi provides kufi) { SettingsScreenBody(st, onBack) }
}

@Composable
fun SettingsScreenBody(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    var nameDlg by remember { mutableStateOf(false) }
    var ivDlg by remember { mutableStateOf(false) }
    var timeDlg by remember { mutableStateOf(false) }
    var modeDlg by remember { mutableStateOf(false) }
    var colorTarget by remember { mutableStateOf(0) }
    var themeDlg by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    var impDlg by remember { mutableStateOf(false) }
    var contactDlg by remember { mutableStateOf(false) }
    var sourcesDlg by remember { mutableStateOf(false) }
    var unitDlg by remember { mutableStateOf(false) }
    AppBar("إعدادات", onBack = onBack, kufiTitle = true, icon = Icons.Default.Settings)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionHeader("الملف الشخصي")
        SettingRow("اسم المستخدم", if (st.store.userName.isBlank()) "لم يُحدَّد" else st.store.userName, onClick = { nameDlg = true }, icon = Icons.Default.Person, iconTint = tint(Color(0xFF455A64)))

        SectionHeader("إعدادات")
        SettingRow("نمط التسجيل", st.store.mode, onClick = { modeDlg = true }, icon = Icons.Default.Edit, iconTint = tint(Color(0xFF00695C)))
        SettingRow("مدة المراجعة", ivLabel(st.store.defaultInterval), onClick = { ivDlg = true }, icon = Icons.Default.DateRange, iconTint = tint(Color(0xFF1565C0)))
        val ownBooksNow = remember(st.tick) { st.store.hasOwnBooks() }
        SettingRow("وحدة الحفظ",
            if (ownBooksNow) "الصفحة · تلقائي (لديك كتب مضافة)" else (if (st.store.unit == "page") "الصفحة" else "الحديث"),
            onClick = { if (!ownBooksNow) unitDlg = true }, icon = Icons.Default.MenuBook, iconTint = tint(Color(0xFF00695C)))
        if (ownBooksNow) Text("لديك كتب مضافة بنفسك، فيحسب التطبيق بالصفحة تلقائيًا في كل الشاشات (الرئيسية، الجدول، التقدير، التسجيل).",
            fontSize = 13.sp, color = SubText, modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp))
        SettingRow("سطور صفحة الوورد", num(Books.linesPerPage(ctx)) + " سطر", onClick = {
            val presets = listOf(15, 20, 25, 30, 35, 40, 50)
            val i = presets.indexOf(Books.linesPerPage(ctx))
            Books.setLinesPerPage(ctx, presets[(i + 1) % presets.size])
            st.bump()
        }, icon = Icons.Default.Notes, iconTint = tint(Color(0xFF5D4037)))
        SettingRow("قبل الموعد بيوم", icon = Icons.Default.Update, iconTint = tint(Color(0xFF6D4C41)), trailing = {
            Checkbox(checked = st.store.remBefore, onCheckedChange = { st.store.remBefore = it; st.bump() })
        })

        SectionHeader("تنبيهات")
        val notifOk = notifGranted(ctx)
        val exactOk = exactAlarmsOk(ctx)
        val battOk = batteryIgnored(ctx)
        val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { st.bump() }
        SettingRow("تفعيل التنبيهات", icon = Icons.Default.Notifications, iconTint = tint(Color(0xFFF9A825)), trailing = {
            Checkbox(checked = st.store.reminderOn, onCheckedChange = {
                st.store.reminderOn = it
                if (it) {
                    if (Build.VERSION.SDK_INT >= 33 && !notifOk) notifPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    if (!exactOk) openExactAlarmSettings(ctx)
                    Reminders.schedule(ctx, st.store.reminderHour)
                } else Reminders.cancel(ctx)
                st.bump()
            })
        })
        if (st.store.reminderOn && !notifOk) WarningRow("إشعارات التطبيق ممنوعة على الجهاز؛ التنبيه لن يظهر.", "السماح") { openNotifSettings(ctx) }
        if (st.store.reminderOn && !exactOk) WarningRow("التنبيهات الدقيقة غير مسموحة؛ قد يتأخر التنبيه ساعات.", "السماح") { openExactAlarmSettings(ctx) }
        SettingRow("وقت التنبيه", onClick = { timeDlg = true }, icon = Icons.Default.AccessTime, iconTint = tint(Color(0xFF1565C0)), trailing = {
            Text(hhmm12(st.store.reminderHour), fontSize = 22.sp, fontFamily = LocalKufi.current,
                fontWeight = FontWeight.Bold, color = tint(Color(ColMemDef)))
        })
        SettingRow("استثناء من تحسين البطارية", if (battOk) "مُستثنى" else "غير مُستثنى", onClick = { openBatterySettings(ctx) }, icon = Icons.Default.BatteryChargingFull, iconTint = tint(Color(0xFF2E7D32)))
        Text("بعض الأجهزة تؤخّر التنبيهات لتوفير البطارية؛ الاستثناء يجعلها تصل في وقتها. اختياري.",
            fontSize = 15.sp, fontFamily = LocalKufi.current, color = SubStrong, modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))

        SectionHeader("المظهر")
        SettingRow("الوضع", when (st.store.themeMode) { 1 -> "ليلي"; 2 -> "حسب النظام"; else -> "نهاري" }, onClick = { themeDlg = true }, icon = Icons.Default.DarkMode, iconTint = tint(Color(0xFF6A1B9A)))
        SettingRow("خلفية النهاري", DayBgNames[st.store.bgDay.coerceIn(0, DayBgNames.size - 1)], icon = Icons.Default.LightMode, iconTint = tint(Color(0xFFF39C12)),
            trailing = { BgDots(DayBgs, st.store.bgDay) { st.store.bgDay = it; st.bump() } })
        SettingRow("خلفية الليلي", NightBgNames[st.store.bgNight.coerceIn(0, NightBgNames.size - 1)], icon = Icons.Default.NightsStay, iconTint = tint(Color(0xFF283593)),
            trailing = { BgDots(NightBgs, st.store.bgNight) { st.store.bgNight = it; st.bump() } })

        SettingRow("حجم خط التطبيق", num(st.store.appFontScale) + "٪", onClick = {
            val steps = listOf(85, 100, 110, 120, 130, 140)
            val i = steps.indexOf(st.store.appFontScale)
            st.store.appFontScale = steps[if (i < 0) 1 else (i + 1) % steps.size]
            st.bump()
        }, icon = Icons.Default.FormatSize, iconTint = tint(Color(0xFF00695C)))
        SettingRow("لون خط التطبيق", when (st.store.appInk) { 1 -> "بني"; 2 -> "أزرق"; 3 -> "أخضر"; else -> "أسود" }, onClick = {
            st.store.appInk = (st.store.appInk + 1) % 4; st.bump()
        }, icon = Icons.Default.Palette, iconTint = tint(Color(0xFF5D4037)))
        SectionHeader("تعديل الألوان")
        SettingRow("لون المحفوظ", icon = Icons.Default.Palette, iconTint = tint(Color(ColMemDef)), trailing = { ColorDot(pal.mem) { colorTarget = 1 } })
        SettingRow("لون يحتاج مراجعة", icon = Icons.Default.Palette, iconTint = tint(Color(ColMissDef)), trailing = { ColorDot(pal.miss) { colorTarget = 2 } })
        SettingRow("لون غير المحفوظ", icon = Icons.Default.Palette, iconTint = tint(Color(ColNoneDef)), trailing = { ColorDot(pal.none) { colorTarget = 3 } })

        SectionHeader("عرض ملف الوورد")
        WordStyleSettingRow()

        SectionHeader("المزيد")
        SettingRow("الملفات والنسخ الاحتياطي", "استيراد، نسخة احتياطية، استرجاع", onClick = { st.go(Scr.Files) },
            icon = Icons.Default.Folder, iconTint = tint(Color(0xFF00695C)))
        SettingRow("تقييم البرنامج", "افتح صفحة المتجر", onClick = {
            val i = Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=com.hazem.rafiqalsunnah"))
            runCatching { ctx.startActivity(i) }.onFailure {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://play.google.com/store/apps/details?id=com.hazem.rafiqalsunnah")))
            }
        }, icon = Icons.Default.Star, iconTint = tint(Color(0xFFF9A825)))
        SectionHeader("حول التطبيق")
        SettingRow("إصدار التطبيق", "${BuildConfig.VERSION_NAME} (${num(BuildConfig.VERSION_CODE)})", icon = Icons.Default.Info, iconTint = tint(Color(0xFF5D4037)))
        SettingRow("التواصل مع المطور", "واتساب · البريد", onClick = { contactDlg = true },
            icon = Icons.Default.Email, iconTint = tint(Color(0xFF1565C0)))
        SettingRow("المصادر والرخص", onClick = { sourcesDlg = true },
            icon = Icons.Default.MenuBook, iconTint = tint(Color(0xFF6D4C41)))
        SettingRow("سياسة الخصوصية", onClick = { st.go(Scr.Privacy) },
            icon = Icons.Default.PrivacyTip, iconTint = tint(Color(0xFF37474F)))
        if (BuildConfig.SELF_UPDATE) {
            var checkMsg by remember { mutableStateOf<String?>(null) }
            var checking by remember { mutableStateOf(false) }
            var showUpd by remember { mutableStateOf(false) }
            val uscope = rememberCoroutineScope()
            SettingRow("التحقق من التحديثات", if (checking) "جارٍ التحقق…" else "اضغط للتحقق", onClick = {
                if (!checking) {
                    checking = true; checkMsg = null
                    uscope.launch {
                        val latest = Updater.latestCode(ctx)
                        checking = false
                        checkMsg = when {
                            latest == null -> "تعذّر الاتصال بخادم التحديثات — تحقّق من الاتصال وأعد المحاولة."
                            latest > Updater.currentCode(ctx) -> "يوجد إصدار جديد — ستُفتح نافذة التحديث"
                            else -> "أنت على أحدث إصدار"
                        }
                        if (latest != null && latest > Updater.currentCode(ctx)) showUpd = true
                    }
                }
            }, icon = Icons.Default.Update, iconTint = tint(Color(0xFF2E7D32)))
            val cm = checkMsg
            if (cm != null) Text(cm, fontSize = 13.sp, color = SubText, modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp))
            if (showUpd) UpdateChecker()
        }
        Spacer(Modifier.height(20.dp))
    }
    if (themeDlg) {
        AlertDialog(onDismissRequest = { themeDlg = false }, title = { Text("الوضع", fontFamily = LocalKufi.current) },
            containerColor = pal.card, titleContentColor = pal.text, textContentColor = pal.text,
            text = {
                Column {
                    listOf(0 to "نهاري", 1 to "ليلي", 2 to "حسب النظام").forEach { (v, label) ->
                        Row(Modifier.fillMaxWidth().clickable { st.store.themeMode = v; st.bump(); themeDlg = false }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = st.store.themeMode == v, onClick = { st.store.themeMode = v; st.bump(); themeDlg = false })
                            Text(label, fontSize = 19.sp, fontFamily = LocalKufi.current, fontWeight = FontWeight.Bold, color = TextDark)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { themeDlg = false }) { Text("إغلاق") } })
    }
    if (unitDlg) {
        AlertDialog(onDismissRequest = { unitDlg = false }, title = { Text("وحدة الحفظ", fontFamily = LocalKufi.current) },
            containerColor = pal.card, titleContentColor = pal.text, textContentColor = pal.text,
            text = {
                Column {
                    if (st.store.hasOwnBooks()) {
                        Text("لديك كتب مضافة بنفسك (صفحات ممسوحة)، فتحوّل نظام الوحدات تلقائيًا إلى الصفحة في التطبيق كله. ويعود الاختيار اليدوي عند إزالة كتبك المضافة.",
                            fontSize = 14.sp, color = TextDark)
                        return@Column
                    }
                    listOf("hadith" to "الحديث", "page" to "صفحة التطبيق (١٠ أحاديث)").forEach { (key, label) ->
                        Row(Modifier.fillMaxWidth().clickable {
                            st.store.unit = key; st.bump(); unitDlg = false
                        }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = st.store.unit == key, onClick = {
                                st.store.unit = key; st.bump(); unitDlg = false
                            })
                            Text(label, fontSize = 15.sp, color = TextDark)
                        }
                    }
                    Text("صفحة التطبيق = ١٠ أحاديث ثابتة، وليست رقم صفحة مطبوعة. ويتبع التسجيل هذا الاختيار.", fontSize = 13.sp, color = SubText)
                }
            },
            confirmButton = { TextButton(onClick = { unitDlg = false }) { Text("إغلاق") } })
    }
    if (contactDlg) {
        AlertDialog(onDismissRequest = { contactDlg = false }, title = { Text("التواصل مع المطور", fontFamily = LocalKufi.current) },
            containerColor = pal.card, titleContentColor = pal.text, textContentColor = pal.text,
            text = {
                Column {
                    Text("واتساب", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SubText)
                    Spacer(Modifier.height(4.dp))
                    Text(About.WHATSAPP_URL, fontSize = 14.sp, color = tint(Color(0xFF1565C0)),
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.fillMaxWidth().clickable { About.openWhatsApp(ctx) }.padding(vertical = 4.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("البريد الإلكتروني", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SubText)
                    Spacer(Modifier.height(4.dp))
                    Text(About.DEV_EMAIL, fontSize = 14.sp, color = tint(Color(0xFF1565C0)),
                        textDecoration = TextDecoration.Underline,
                        modifier = Modifier.fillMaxWidth().clickable { About.openMail(ctx) }.padding(vertical = 4.dp))
                }
            },
            confirmButton = { TextButton(onClick = { contactDlg = false }) { Text("إغلاق") } })
    }
    if (sourcesDlg) {
        AlertDialog(onDismissRequest = { sourcesDlg = false }, title = { Text("المصادر والرخص", fontFamily = LocalKufi.current) },
            containerColor = pal.card, titleContentColor = pal.text, textContentColor = pal.text,
            text = {
                Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                    Text(About.SOURCES_TITLE, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Spacer(Modifier.height(8.dp))
                    About.SOURCES.forEach { (name, shown, url) ->
                        Text("• " + name + " — دار الإسلام:", fontSize = 13.sp, color = TextDark, lineHeight = 21.sp)
                        Text(shown, fontSize = 13.sp, color = tint(Color(0xFF1565C0)), textDecoration = TextDecoration.Underline,
                            modifier = Modifier.fillMaxWidth().clickable { openUrl(ctx, url) }.padding(start = 12.dp, top = 1.dp, bottom = 8.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(About.SOURCES_NOTE_AR, fontSize = 13.sp, color = TextDark, lineHeight = 22.sp)
                    Spacer(Modifier.height(10.dp))
                    Text(About.SOURCES_NOTE_EN, fontSize = 13.sp, color = SubText, lineHeight = 20.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(About.FONT_LICENSE, fontSize = 12.sp, color = SubText, lineHeight = 18.sp)
                }
            },
            confirmButton = { TextButton(onClick = { sourcesDlg = false }) { Text("إغلاق") } })
    }
    if (nameDlg) {
        var txt by remember { mutableStateOf(st.store.userName) }
        AlertDialog(onDismissRequest = { nameDlg = false }, title = { Text("اسم المستخدم", fontFamily = LocalKufi.current) },
            containerColor = pal.card, titleContentColor = pal.text, textContentColor = pal.text,
            text = { OutlinedTextField(value = txt, onValueChange = { txt = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { st.store.userName = txt; st.bump(); nameDlg = false }) { Text("حفظ") } },
            dismissButton = { TextButton(onClick = { nameDlg = false }) { Text("إلغاء") } })
    }
    if (timeDlg) {
        AlertDialog(onDismissRequest = { timeDlg = false }, title = { Text("وقت التنبيه", fontFamily = LocalKufi.current) },
            containerColor = pal.card, titleContentColor = pal.text, textContentColor = pal.text,
            text = {
                Column {
                    listOf(6, 9, 12, 15, 18, 20, 21, 22).forEach { h ->
                        Text(hhmm12(h), modifier = Modifier.fillMaxWidth().clickable {
                            st.store.reminderHour = h
                            if (st.store.reminderOn) Reminders.schedule(ctx, h)
                            st.bump(); timeDlg = false
                        }.padding(vertical = 14.dp), fontSize = 19.sp, fontFamily = LocalKufi.current, color = TextDark)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { timeDlg = false }) { Text("إغلاق") } })
    }
    if (modeDlg) {
        AlertDialog(onDismissRequest = { modeDlg = false }, title = { Text("نمط التسجيل", fontFamily = LocalKufi.current) },
            containerColor = pal.card, titleContentColor = pal.text, textContentColor = pal.text,
            text = {
                Column {
                    listOf("المجلد", "الصفحة").forEach { m ->
                        Text(m, modifier = Modifier.fillMaxWidth().clickable { st.store.mode = m; st.bump(); modeDlg = false }.padding(vertical = 14.dp), fontSize = 19.sp, fontFamily = LocalKufi.current, color = TextDark)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { modeDlg = false }) { Text("إغلاق") } })
    }
    if (ivDlg) IntervalDialog(st.store.defaultInterval, st.store.defaultInterval, onPick = { if (it != null) { st.store.defaultInterval = it; st.bump() }; ivDlg = false }, onDismiss = { ivDlg = false })
    if (colorTarget != 0) {
        val colors = listOf(0xFF2E7D32.toInt(), 0xFF388E3C.toInt(), 0xFF1565C0.toInt(), 0xFF6A1B9A.toInt(), 0xFFD32F2F.toInt(), 0xFFF39C12.toInt(), 0xFF424242.toInt(), 0xFF00838F.toInt())
        val cur = when (colorTarget) { 1 -> st.store.cMem; 2 -> st.store.cMiss; else -> st.store.cNone }
        var hue by remember(colorTarget) { mutableStateOf(hsvOf(cur)[0]) }
        var light by remember(colorTarget) { mutableStateOf(0.5f) }
        val live = shadeOf(hue, light)
        AlertDialog(onDismissRequest = { colorTarget = 0 }, title = { Text("اختر اللون") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(36.dp).clip(RoundedCornerShape(7.dp)).background(live).border(1.dp, LineCol, RoundedCornerShape(7.dp)))
                        Spacer(Modifier.width(10.dp))
                        Text("اللون المختار", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = {
                            val c = live.toArgb()
                            when (colorTarget) { 1 -> st.store.cMem = c; 2 -> st.store.cMiss = c; else -> st.store.cNone = c }
                            st.bump(); colorTarget = 0
                        }) { Text("استخدام", fontSize = 14.sp, fontWeight = FontWeight.Bold) }
                    }
                    Text("ألوان جاهزة", fontSize = 13.sp, color = SubText, modifier = Modifier.padding(top = 6.dp))
                    colors.chunked(4).forEach { rowc ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            rowc.forEach { c ->
                                Box(Modifier.padding(5.dp).size(38.dp).clip(CircleShape).background(Color(c))
                                    .border(if (c == cur) 3.dp else 0.dp, LocalPal.current.mem, CircleShape)
                                    .clickable {
                                        when (colorTarget) { 1 -> st.store.cMem = c; 2 -> st.store.cMiss = c; else -> st.store.cNone = c }
                                        st.bump(); colorTarget = 0
                                    })
                            }
                        }
                    }
                    Text("الدرجة", fontSize = 13.sp, color = SubText, modifier = Modifier.padding(top = 8.dp))
                    ColorBar(hue / 360f, hueStops()) { hue = it * 360f }
                    Text("الفتحة", fontSize = 13.sp, color = SubText, modifier = Modifier.padding(top = 8.dp))
                    ColorBar(light, shadeStops(hue)) { light = it }
                    Text("اسحب الشريط يمينًا أو شمالًا، ثم اضغط «استخدام».", fontSize = 12.sp, color = SubText,
                        modifier = Modifier.padding(top = 6.dp))
                }
            },
            confirmButton = { TextButton(onClick = { colorTarget = 0 }) { Text("إغلاق") } })
    }
}

@Composable
fun ColorDot(color: Color, onClick: () -> Unit) {
    Box(Modifier.size(30.dp).clip(CircleShape).background(color).clickable { onClick() })
}

/** HSV المخزَّن للون. */
fun hsvOf(c: Int): FloatArray { val a = FloatArray(3); AColor.colorToHSV(c, a); return a }

/** لون من درجة اللون (0-360) وفتحة (0 أسود، 0.5 صافٍ، 1 أبيض). */
fun shadeOf(hue: Float, t: Float): Color {
    val pure = AColor.HSVToColor(floatArrayOf(hue.coerceIn(0f, 360f), 0.92f, 1f))
    val pr = AColor.red(pure); val pg = AColor.green(pure); val pb = AColor.blue(pure)
    val tt = t.coerceIn(0f, 1f)
    return if (tt <= 0.5f) {
        val k = tt * 2f
        Color((pr * k).toInt(), (pg * k).toInt(), (pb * k).toInt())
    } else {
        val k = (tt - 0.5f) * 2f
        Color((pr + (255 - pr) * k).toInt(), (pg + (255 - pg) * k).toInt(), (pb + (255 - pb) * k).toInt())
    }
}

fun hueStops(): List<Color> = (0..6).map { shadeOf(it * 60f, 0.5f) }
fun shadeStops(hue: Float): List<Color> = listOf(shadeOf(hue, 0f), shadeOf(hue, 0.5f), shadeOf(hue, 1f))

/** بار لون أفقي يُسحب يمينًا/شمالًا، مع مؤشر دائري عند الموضع الحالي. */
@Composable
fun ColorBar(fraction: Float, colors: List<Color>, onChange: (Float) -> Unit) {
    val f = fraction.coerceIn(0f, 1f)
    Canvas(Modifier.fillMaxWidth().height(34.dp).padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp))
        .border(1.dp, LineCol, RoundedCornerShape(12.dp))
        .pointerInput(Unit) { detectTapGestures { o -> onChange((o.x / size.width).coerceIn(0f, 1f)) } }
        .pointerInput(Unit) { detectHorizontalDragGestures { ch, _ -> onChange((ch.position.x / size.width).coerceIn(0f, 1f)) } }
    ) {
        drawRect(brush = Brush.horizontalGradient(colors))
        val x = f * size.width
        val cy = size.height / 2f
        drawCircle(color = Color.White, radius = size.height / 2f - 2f, center = Offset(x, cy), style = Stroke(3f))
        drawCircle(color = Color.Black.copy(alpha = 0.6f), radius = size.height / 2f - 2f, center = Offset(x, cy), style = Stroke(1f))
    }
}

/** نقاط اختيار لون الخلفية: كل لون دائرة صغيرة، والمختار عليه إطار. */
@Composable
fun BgDots(colors: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        colors.forEachIndexed { i, c ->
            Box(Modifier.padding(start = 6.dp).size(22.dp).clip(CircleShape)
                .background(Color(c))
                .border(if (i == selected) 2.dp else 1.dp, if (i == selected) LocalPal.current.mem else LineCol, CircleShape)
                .clickable { onPick(i) })
        }
    }
}

// ---------- merits ----------

// ---------- landing ----------
@Composable
fun BigTile(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, color: Color, onClick: () -> Unit) {
    Surface(color = color, shape = RoundedCornerShape(14.dp), shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp).clickable { onClick() }) {
        Row(Modifier.padding(horizontal = 18.dp, vertical = 26.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(44.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(title, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text(sub, color = LocalPal.current.let { mixc(it.card, it.mem, 0.12f) }, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun LandingScreen(st: AppState, onMenu: () -> Unit) {
    val ctx = LocalContext.current
    AppBar("رفيق حفظ السُّنَّة", onMenu = onMenu, greenTitle = true)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(6.dp))
        BigTile(Icons.Default.CheckCircle, "تسجيل ومتابعة الحفظ", "تسجيل الحفظ والمراجعة، الجدول، تقدير الختم", Color(ColMemDef)) { st.go(Scr.Track) }
        if (Features.VOLUMES) BigTile(Icons.Default.MenuBook, "تصفح وقراءة المجلدات", "اقرأ المجلدات الـ١٢ داخل التطبيق مع العلامات وحفظ آخر موضع", tint(Color(0xFF00695C))) { st.go(Scr.Library) }
        val last = st.store.lastVol
        if (last > 0 && Library.isAvailable(ctx, last)) {
            Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).clickable { st.vol = last; st.go(Scr.Reader) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PlayArrow, null, tint = Color(ColMemDef))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("أكمل القراءة", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextDark)
                        Text("${Seed.volume(last).title} — صفحة ${pageLabel(last, st.store.lastPage(last))}", fontSize = 14.sp, color = SubText)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

// ---------- reminders ----------
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val store = Store(context)
        if (!store.reminderOn) return
        Reminders.schedule(context, store.reminderHour)
        val today = dayStart(System.currentTimeMillis())
        val all = store.snapshot().entries.map { e ->
            Triple((e.key / 100000L).toInt(), (e.key % 100000L).toInt(), e.value)
        }
        val rows = all.filter { it.third.overdue(today) }.sortedBy { it.third.nextRev() }
        if (rows.isEmpty()) return
        val late = rows.count { dayStart(it.third.nextRev()) < today }
        val tomorrow = today + 86400000L
        val tmr = all.count { dayStart(it.third.nextRev()) == tomorrow }
        var body = rows.joinToString("\n") { (vol, pg, r) ->
            val isLate = dayStart(r.nextRev()) < today
            (if (isLate) "⚠ " else "") + Books.nameOf(context, vol) + " · صفحة " + num(pg) + " · " + fmtDate(r.nextRev())
        }
        if (store.remBefore && tmr > 0) body = body + "\nوغدًا: " + num(tmr) + " صفحة"
        val title = "مراجعات اليوم: " + num(rows.size) + (if (late > 0) " (منها " + num(late) + " متأخرة)" else "")
        val i = Intent(context, MainActivity::class.java).putExtra("open_schedule", true)
        val pi = PendingIntent.getActivity(context, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, "reminders")
            .setContentTitle(title)
            .setContentText(body.replace("\n", " · "))
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setSmallIcon(R.drawable.ic_stat_rafiq)
            .setContentIntent(pi)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setNumber(rows.size)
            .setAutoCancel(true)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(11, n)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val store = Store(context)
        if (store.reminderOn) Reminders.schedule(context, store.reminderHour)
        BackupScheduler.ensure(context)
    }
}

fun notifGranted(ctx: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 33)
        ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
    else true

fun exactAlarmsOk(ctx: Context): Boolean =
    if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms() else true

fun batteryIgnored(ctx: Context): Boolean =
    ctx.getSystemService(android.os.PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)

fun openAppDetails(ctx: Context) {
    runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

fun openNotifSettings(ctx: Context) {
    runCatching {
        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { openAppDetails(ctx) }
}

fun openExactAlarmSettings(ctx: Context) {
    if (Build.VERSION.SDK_INT < 31) return
    runCatching {
        ctx.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { openAppDetails(ctx) }
}

fun openBatterySettings(ctx: Context) {
    runCatching {
        ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { openAppDetails(ctx) }
}

@Composable
fun WarningRow(text: String, action: String, onClick: () -> Unit) {
    val pal = LocalPal.current
    Surface(color = pal.miss.copy(alpha = 0.10f), modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), shape = RoundedCornerShape(8.dp)) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = null, tint = pal.miss, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(text, fontSize = 12.sp, color = TextDark, modifier = Modifier.weight(1f))
            TextButton(onClick = onClick) { Text(action, fontSize = 12.sp, color = pal.miss, fontWeight = FontWeight.Bold) }
        }
    }
}

object Reminders {
    fun schedule(ctx: Context, hour: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val i = Intent(ctx, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, hour); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1)
        if (exactAlarmsOk(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.timeInMillis, pi)
    }
    fun cancel(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val i = Intent(ctx, ReminderReceiver::class.java)
        val pi = PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        am.cancel(pi)
    }
}

