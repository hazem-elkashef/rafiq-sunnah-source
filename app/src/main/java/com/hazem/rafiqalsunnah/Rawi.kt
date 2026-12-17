@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.hazem.rafiqalsunnah

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.random.Random

// =====================  بيانات الاختبار  =====================

/** حديث واحد في بنك أسئلة «من الراوي». */
/** حديث واحد في بنك أسئلة «من الراوي»: نصّ دار الإسلام المشكول كما هو، بلا تغيير. */
data class QHadith(
    val v: Int, val c: String, val p: Int, val n: Int,
    val k: String, val b: String,
    val s: String,     // اسم الصحابي بالصيغة المعيارية — الإجابة الصحيحة
    val sf: String,    // اسمه كما ورد في المصدر، يُعرض في بطاقة الحديث
    val h: String,     // طرف الحديث: نصّ السؤال
    val m: String,     // المتن كاملًا مشكولًا كما في المصدر، يُعرض كما هو
    val x: Boolean,    // مستبعد: لا يُعرض سؤال أبدًا
    val d: List<String> // ثلاثة اختيارات خاطئة، كلها من الكتاب نفسه
) {
    /** مفتاح فريد: (رقم الكتاب، الصفحة، رقم الحديث). p دائمًا ٠ في هذا البنك. */
    val key: String get() = "$v:$p:$n"
    /** اسم الكتاب كما يُعرض للمستخدم. */
    val bookName: String get() = RawiCatalog.nameOf(v)
}

/** كتاب من كتب «من الراوي» الثلاثة. */
data class RawiBook(val v: Int, val c: String, val name: String)

object RawiCatalog {
    val books = listOf(
        RawiBook(1, "nawawi40", "الأربعون النووية"),
        RawiBook(2, "riyad", "رياض الصالحين"),
        RawiBook(3, "umdat", "عمدة الأحكام")
    )
    fun nameOf(v: Int): String = books.firstOrNull { it.v == v }?.name ?: ""
}

object QuizData {
    private var cache: List<QHadith>? = null

    fun all(ctx: Context): List<QHadith> {
        cache?.let { return it }
        val txt = runCatching { ctx.assets.open("quiz_bank.json").bufferedReader().use { it.readText() } }.getOrDefault("[]")
        val arr = runCatching { org.json.JSONArray(txt) }.getOrNull()
        val out = ArrayList<QHadith>()
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val wrong = ArrayList<String>()
            val da = o.optJSONArray("d")
            if (da != null) for (j in 0 until da.length()) {
                val t = da.optString(j)
                if (t.isNotBlank()) wrong.add(t)
            }
            out.add(
                QHadith(
                    o.optInt("v"), o.optString("c"), o.optInt("p"), o.optInt("n"),
                    o.optString("k"), o.optString("b"),
                    o.optString("s"), o.optString("sf"),
                    o.optString("h"), o.optString("m"), o.optBoolean("x"), wrong
                )
            )
        }
        cache = out
        return out
    }

    /** الأسئلة الصالحة فقط: المستبعد (x) لا يُعرض أبدًا. */
    fun quizPool(ctx: Context): List<QHadith> =
        all(ctx).filter { !it.x && it.s.isNotBlank() && it.h.isNotBlank() }

    fun forBook(ctx: Context, v: Int): List<QHadith> = quizPool(ctx).filter { it.v == v }

    /** كل أحاديث الكتاب كما هي في الملف، بما فيها المستبعدة من الاختبار — للقراءة والتسجيل. */
    fun readingForBook(ctx: Context, v: Int): List<QHadith> = all(ctx).filter { it.v == v }

    /** عدد الأحاديث المستبعدة من الاختبار في كتاب (راويها غير واضح). */
    fun excludedCount(ctx: Context, v: Int): Int = all(ctx).count { it.v == v && it.x }

    fun byKey(ctx: Context, v: Int, p: Int, n: Int): QHadith? =
        all(ctx).firstOrNull { it.v == v && it.p == p && it.n == n }
}

/** فروق الصفحة بين رقم الصفحة المطبوع وفهرس ملف المجلد.
 *  قيست من تذييل الصفحات نفسه: ثلاث صفحات لكل مجلد، والمجلدات ١-٦ قُرئت من صور بدقة ٤٠٠dpi
 *  وتطابقت مع آخر صفحة مطبوعة في كل مجلد.
 *  المجلدات ٧-١٢ قيمها مبدئية: ترقيم الطبع فيها غير متتابع (صفحات في الطبع غير موجودة في المسح)،
 *  فتحتاج خريطة صفحة-بصفحة قبل إدخالها الإصدار. */
val PageOff = mapOf(1 to 18, 2 to 0, 3 to 0, 4 to -2, 5 to 0, 6 to 0, 7 to 12, 8 to 0, 9 to 0, 10 to 2)

/** المجلدان ١١ و١٢ ترقيمهما المطبوع غير متتابع (صفحات في الطبع غير موجودة في المسح،
 *  وصفحات عناوين بلا رقم مطبوع)، فلكل قسم إزاحته: (أول صفحة مطبوعة في القسم، الإزاحة). */
val PageSeg = mapOf(
    11 to listOf(1 to 3, 211 to 2, 235 to 0, 253 to -2, 299 to -3, 301 to -4),
    12 to listOf(1 to 3, 9 to 2, 11 to 1, 35 to -1, 83 to -3)
)

/** الإزاحة السارية عند رقم صفحة مطبوع: pdf1 = printed + off. */
fun pageOff(vol: Int, printed: Int): Int {
    val seg = PageSeg[vol] ?: return PageOff[vol] ?: 0
    var o = seg.first().second
    for (s in seg) if (printed >= s.first) o = s.second
    return o
}

/** فهرس الصفحة داخل ملف المجلد (0-based) من رقم الصفحة المطبوع. */
fun readerIndex(vol: Int, printed: Int): Int {
    if (printed <= 0) return 0
    return (printed - 1 + pageOff(vol, printed)).coerceAtLeast(0)
}

/** صفحات فاصل داخل المسح لا تحمل رقماً مطبوعاً (فهرس PDF يبدأ من ١).
 *  في المجلد ١٢ ثلاث: pdf11 وpdf33 وpdf79 — صفحات زخرفية تفصل الأقسام، والأرقام المطبوعة تقفز بعدها. */
val PageDivider = mapOf(12 to listOf(11, 33, 79))

/** هل هذه الصفحة (بفهرسها 0-based) صفحة فاصل بلا رقم مطبوع؟ */
fun isDivider(vol: Int, index: Int): Boolean = PageDivider[vol]?.contains(index + 1) == true

/** رقم الصفحة المطبوع من فهرس ملف المجلد (0-based). صفر يعني صفحة فاصل بلا رقم. */
fun printedPage(vol: Int, index: Int): Int {
    if (isDivider(vol, index)) return 0
    val seg = PageSeg[vol] ?: return (index + 1 - (PageOff[vol] ?: 0)).coerceAtLeast(1)
    var o = seg.first().second
    for (s in seg) if (index + 1 >= s.first + s.second) o = s.second
    return (index + 1 - o).coerceAtLeast(1)
}

/** ما يُعرض للمستخدم بدل الرقم حين تكون الصفحة فاصلة. */
fun pageLabel(vol: Int, index: Int): String = printedPage(vol, index).let { if (it == 0) "فاصلة" else num(it) }

data class SavedSession(val vol: Int, val label: String, val keys: List<String>, val i: Int, val cor: Int, val ans: Int)

// =====================  حفظ نتائج الاختبار  =====================

class QuizStore(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)

    init {
        // ١.٤.٤٧: بنك الأسئلة اتغير كله (ثلاثة كتب من دار الإسلام بدل أسئلة مجلدات الشيخ)،
        // فإجابات البنك القديم مالهاش أي معنى هنا ولو انتقلت هتتحسب على أحاديث تانية. تُمسح مرة واحدة.
        if (sp.getInt("schema", 1) < 4) {
            val e = sp.edit()
            sp.all.keys.filter { it.startsWith("r:") || it == "sess" || it == "tot" || it == "cor" || it == "la" || it == "lc" || it == "lat" }
                .forEach { e.remove(it) }
            e.putInt("schema", 4).apply()
        }
    }

    /** ترحيل مفاتيح الإجابات من «r:مجلد:رقم» إلى «r:مجلد:صفحة:رقم».
     *  المفتاح القديم كان يدمج أحاديث تحمل الرقم نفسه (المجلدان ١٠ و١٢)، فلا سبيل لمعرفة أيّها كان؛
     *  يُنقل المفتاح فقط إن كان الرقم فريدًا في مجلده، وإلا يُسقط. */
    private fun migrate3(ctx: Context) {
        val e = sp.edit()
        val all = QuizData.all(ctx)
        sp.all.forEach { (k, v) ->
            if (!k.startsWith("r:") || v !is String) return@forEach
            val parts = k.split(":")
            if (parts.size != 3) return@forEach
            val vol = parts[1].toIntOrNull() ?: return@forEach
            val n = parts[2].toIntOrNull() ?: return@forEach
            val same = all.filter { it.v == vol && it.n == n }
            e.remove(k)
            if (same.size == 1) e.putString("r:$vol:${same[0].p}:$n", v)
        }
        e.apply()
    }

    /** يعيد بناء الإجمالي من سجلات الأحاديث: كل حديث يُحسب مرة واحدة بآخر إجابة عليه. */
    private fun rebuild() {
        var t = 0; var c = 0
        sp.all.forEach { (k, v) ->
            if (k.startsWith("r:") && v is String) {
                val f = v.split(",")
                val a = f.getOrNull(0)?.toIntOrNull() ?: 0
                val cc = f.getOrNull(1)?.toIntOrNull() ?: 0
                if (a > 0) { t++; if (cc > 0) c++ }
            }
        }
        sp.edit().putInt("tot", t).putInt("cor", c).apply()
    }

    /** (عدد المحاولات، آخر إجابة: ١ صحيحة / ٠ خطأ) لحديث واحد */
    fun rec(v: Int, p: Int, n: Int): Pair<Int, Int>? {
        val s = sp.getString("r:$v:$p:$n", null) ?: return null
        val f = s.split(",")
        if (f.size != 2) return null
        return Pair(f[0].toIntOrNull() ?: 0, f[1].toIntOrNull() ?: 0)
    }

    fun answer(v: Int, p: Int, n: Int, ok: Boolean) {
        val (a, c) = rec(v, p, n) ?: Pair(0, 0)
        val newCorrect = if (ok) 1 else 0
        sp.edit().putString("r:$v:$p:$n", "${a + 1},$newCorrect").apply()
        // الشريط التراكمي: الحديث يُحسب مرة واحدة، بآخر إجابة عليه
        val dTot = if (a > 0) 0 else 1
        val dCor = newCorrect - (if (c > 0) 1 else 0)
        if (dTot != 0 || dCor != 0) {
            sp.edit().putInt("tot", totalAnswered + dTot).putInt("cor", totalCorrect + dCor).apply()
        }
        sp.edit().putInt("la", lastAnswered + 1).putInt("lc", lastCorrect + if (ok) 1 else 0)
            .putLong("lat", System.currentTimeMillis()).apply()
    }

    /** بداية جلسة جديدة: تُصفّر عدّاد «آخر جلسة» فقط، ويبقى الإجمالي التراكمي. */
    fun startSession() { sp.edit().putInt("la", 0).putInt("lc", 0).putLong("lat", System.currentTimeMillis()).apply() }

    val totalAnswered: Int get() = sp.getInt("tot", 0)
    val totalCorrect: Int get() = sp.getInt("cor", 0)
    val lastAnswered: Int get() = sp.getInt("la", 0)
    val lastCorrect: Int get() = sp.getInt("lc", 0)
    val hasAny: Boolean get() = totalAnswered > 0

    fun wipe() {
        val keep = sp.all.filterKeys { it.startsWith("sel") }
        val e = sp.edit().clear()
        keep.forEach { (k, v) -> if (v is String) e.putString(k, v) }
        e.apply()
    }

    // التحديد المحفوظ (كتاب/باب) داخل كل مجلد
    fun selBooks(v: Int): Set<Int> =
        (sp.getString("sel:b:$v", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }.toSet()

    fun setSelBooks(v: Int, s: Set<Int>) =
        sp.edit().putString("sel:b:$v", s.sorted().joinToString(",")).apply()

    fun selBabs(v: Int, book: String): Set<Int> =
        (sp.getString("sel:p:$v:$book", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }.toSet()

    fun setSelBabs(v: Int, book: String, s: Set<Int>) =
        sp.edit().putString("sel:p:$v:$book", s.sorted().joinToString(",")).apply()

    /** يحفظ الجلسة الجارية ليكمّلها المستخدم بعدين. */
    fun saveSession(vol: Int, label: String, keys: List<String>, i: Int, cor: Int, ans: Int) {
        sp.edit().putString("sess", "$vol|$label|${keys.joinToString(",")}|$i|$cor|$ans").apply()
    }

    fun clearSession() { sp.edit().remove("sess").apply() }

    /** آخر جلسة محفوظة، أو null. */
    fun lastSession(): SavedSession? {
        val v = sp.getString("sess", null) ?: return null
        val f = v.split("|")
        if (f.size != 6) return null
        val vol = f[0].toIntOrNull() ?: return null
        val keys = f[2].split(",").filter { k -> k.split(":").let { s -> s.size == 3 && s.all { it.toIntOrNull() != null } } }
        if (keys.isEmpty()) return null
        return SavedSession(
            vol, f[1], keys,
            f[3].toIntOrNull() ?: 0, f[4].toIntOrNull() ?: 0, f[5].toIntOrNull() ?: 0
        )
    }

    /** الأحاديث التي أُجيب عنها خطأً ولم تُجب صحيحًا بعد، بمفاتيحها «مجلد:صفحة:رقم». */
    fun wrongKeys(): List<String> {
        val out = ArrayList<String>()
        sp.all.forEach { (k, v) ->
            if (!k.startsWith("r:") || v !is String) return@forEach
            val parts = k.split(":")
            if (parts.size != 4) return@forEach
            if (parts[1].toIntOrNull() == null || parts[2].toIntOrNull() == null || parts[3].toIntOrNull() == null) return@forEach
            val f = v.split(",")
            val att = f.getOrNull(0)?.toIntOrNull() ?: 0
            val cor = f.getOrNull(1)?.toIntOrNull() ?: 0
            if (att > 0 && cor == 0) out.add("${parts[1]}:${parts[2]}:${parts[3]}")
        }
        return out.sortedWith(compareBy({ it.substringBefore(":").toIntOrNull() ?: 0 }, { it }))
    }

    /** عدد الأحاديث المسجّلة (أُجيب عنها مرة على الأقل). */
    fun answeredNumsCount(): Int = sp.all.count { (k, v) -> k.startsWith("r:") && v is String }

    /** (صح، خطأ، لم يُختبر) لأحاديث محددة */
    fun stats(items: List<QHadith>): Triple<Int, Int, Int> {
        var g = 0; var r = 0; var n = 0
        items.forEach { h ->
            val rec = rec(h.v, h.p, h.n)
            when {
                rec == null -> n++
                rec.second > 0 -> g++
                else -> r++
            }
        }
        return Triple(g, r, n)
    }
}

// =====================  جلسة الاختبار  =====================

class QuizSession(
    val vol: Int,
    val label: String,
    val pool: List<QHadith>,
    backTo: Scr,
    startIndex: Int = 0,
    startCorrect: Int = 0,
    startAnswered: Int = 0,
    shuffle: Boolean = true
) {
    val order: List<Int> = if (shuffle) pool.indices.shuffled() else pool.indices.toList()
    var i by mutableStateOf(startIndex.coerceIn(0, (pool.size - 1).coerceAtLeast(0)))
    var chosen by mutableStateOf(-1)
    var correctCount by mutableStateOf(startCorrect)
    var answeredCount by mutableStateOf(startAnswered)
    var finished by mutableStateOf(false)
    var back by mutableStateOf(backTo)

    fun cur(): QHadith = pool[order[i]]
    fun size(): Int = pool.size

    /** أربعة اختيارات ثابتة لكل سؤال: الصحيح + الثلاثة الخاطئة من الكتاب نفسه، مخلوطة بترتيب ثابت. */
    fun options(ctx: Context): List<String> {
        val h = cur()
        val rnd = Random(h.v * 100003 + h.p * 1009 + h.n)
        val list = ArrayList<String>()
        list.add(h.s)
        h.d.forEach { d -> if (d.isNotBlank() && list.none { it == d }) list.add(d) }
        return list.shuffled(rnd)
    }
}

fun startQuiz(st: AppState, ctx: Context, vol: Int, label: String, pool: List<QHadith>, backTo: Scr) {
    if (pool.isEmpty()) return
    val qs = QuizStore(ctx)
    qs.startSession()
    qs.saveSession(vol, label, pool.map { it.key }, 0, 0, 0)
    st.quiz = QuizSession(vol, label, pool, backTo)
    st.go(Scr.RawiQuiz)
}

/** يكمّل آخر جلسة من حيث توقفت بنفس ترتيب الأسئلة. */
fun resumeQuiz(st: AppState, ctx: Context, saved: SavedSession) {
    val pool = saved.keys.mapNotNull { k ->
        val s = k.split(":")
        if (s.size != 3) null else QuizData.byKey(ctx, s[0].toIntOrNull() ?: -1, s[1].toIntOrNull() ?: -1, s[2].toIntOrNull() ?: -1)
    }
    if (pool.isEmpty()) return
    st.quiz = QuizSession(saved.vol, saved.label, pool, Scr.Rawi, saved.i, saved.cor, saved.ans, shuffle = false)
    st.go(Scr.RawiQuiz)
}

// =====================  شاشة المجلدات (شبكة كشبكة الحفظ)  =====================

// =====================  شاشة «من الراوي»: اختيار الكتاب  =====================

@Composable
fun RawiVolumesScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val qs = remember { QuizStore(ctx) }
    val saved = remember(st.tick) { qs.lastSession() }
    val wrongKeys = remember(st.tick) { qs.wrongKeys() }
    val wrongPool = remember(wrongKeys) {
        wrongKeys.mapNotNull { k ->
            val s = k.split(":")
            if (s.size == 3) QuizData.byKey(ctx, s[0].toIntOrNull() ?: -1, s[1].toIntOrNull() ?: -1, s[2].toIntOrNull() ?: -1) else null
        }
    }
    val answeredAny = remember(st.tick) { qs.answeredNumsCount() }
    val allPool = remember(st.tick) { QuizData.quizPool(ctx) }
    AppBar("من الراوي", onBack = onBack, kufiTitle = true, icon = Icons.Default.Person)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        Text("اختبر حفظك لأسماء رواة الأحاديث في ثلاثة كتب: الأربعون النووية، ورياض الصالحين، وعمدة الأحكام.",
            fontSize = 13.sp, color = SubText, lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
        if (saved != null) {
            RawiBigAction(
                title = "أكمل الاختبار السابق",
                sub = saved.label + " · سؤال " + num(saved.i + 1) + " من " + num(saved.keys.size),
                color = pal.mem, icon = Icons.Default.PlayArrow
            ) { resumeQuiz(st, ctx, saved) }
        }
        RawiBigAction(
            title = "الإجابات الخاطئة",
            sub = if (wrongPool.isEmpty()) {
                if (answeredAny > 0) "لا توجد أخطاء محفوظة · المسجَّل " + arUnit(answeredAny, "hadith") + " في الجهاز"
                else "لا توجد أخطاء محفوظة — إذا أخطأت في حديث فسيظهر هنا"
            } else arUnit(wrongPool.size, "hadith") + " أخطأت في راويها · أعد الاختبار عليها",
            color = pal.miss, icon = Icons.Default.Refresh, enabled = wrongPool.isNotEmpty()
        ) {
            if (wrongPool.isNotEmpty()) startQuiz(st, ctx, wrongPool.first().v, "الإجابات الخاطئة", wrongPool, Scr.Rawi)
        }
        Spacer(Modifier.height(4.dp))
        RawiCatalog.books.forEach { b ->
            val pool = remember(b.v, st.tick) { QuizData.forBook(ctx, b.v) }
            val (g, r, n) = remember(b.v, st.tick) { qs.stats(pool) }
            val sections = remember(b.v, st.tick) { RawiSections.of(ctx, b.v) }
            val ex = remember(b.v, st.tick) { QuizData.excludedCount(ctx, b.v) }
            RawiBookCard(b.name, num(pool.size) + " حديثًا", g, r, n,
                note = if (ex == 1) "حديث واحد في هذا الكتاب راويه غير واضح، فمستبعد من الاختبار — ومتاح كامل في القراءة."
                       else if (ex > 1) arUnit(ex, "hadith") + " في هذا الكتاب راويها غير واضح، فمستبعدة من الاختبار — ومتاحة كاملة في القراءة."
                       else null) {
                if (sections.size <= 1) startQuiz(st, ctx, b.v, b.name, pool, Scr.Rawi)
                else { st.rawiBook = b.v; st.go(Scr.RawiBabs) }
            }
        }
        val (ag, ar, an) = remember(st.tick) { qs.stats(allPool) }
        RawiBookCard("الثلاثة معًا", num(allPool.size) + " حديثًا", ag, ar, an) {
            startQuiz(st, ctx, 0, "الثلاثة معًا", allPool, Scr.Rawi)
        }
    }
}

/** أبواب الكتاب كما هي في البنك: (كتاب، باب) بترتيب ورودها، وعدد أسئلتها الصالحة. */
data class RawiSection(val k: String, val b: String, val count: Int, val firstN: Int)

object RawiSections {
    fun of(ctx: Context, v: Int): List<RawiSection> {
        val out = ArrayList<RawiSection>()
        var lastK = ""
        var lastB = ""
        var n = 0
        var first = 0
        QuizData.forBook(ctx, v).forEach { h ->
            if (h.k != lastK || h.b != lastB) {
                if (n > 0) out.add(RawiSection(lastK, lastB, n, first))
                lastK = h.k; lastB = h.b; n = 0; first = h.n
            }
            n++
        }
        if (n > 0) out.add(RawiSection(lastK, lastB, n, first))
        return out
    }
}

/** المستوى الثاني في «من الراوي»: أبواب الكتاب، وفوقها «الكتاب كله».
 *  الاختيار متعدد: باب واحد، أو بابان، أو ثلاثة، أو الكتاب كله. */
@Composable
fun RawiBabsScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val qs = remember { QuizStore(ctx) }
    val book = st.rawiBook
    val name = RawiCatalog.nameOf(book)
    val pool = remember(book, st.tick) { QuizData.forBook(ctx, book) }
    val sections = remember(book, st.tick) { RawiSections.of(ctx, book) }
    val stats = remember(book, st.tick) { qs.stats(pool) }
    var sel by remember(book) { mutableStateOf(setOf<Int>()) }
    val picked = remember(sel, pool, sections) {
        if (sel.isEmpty()) pool else pool.filter { h ->
            sections.indices.any { i -> sel.contains(i) && h.k == sections[i].k && h.b == sections[i].b }
        }
    }
    val wholeBook = sel.isEmpty() || sel.size == sections.size
    AppBar(name, onBack = onBack, kufiTitle = true)
    Column(Modifier.fillMaxSize()) {
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth(), shadowElevation = 1.dp) {
            Column(Modifier.padding(12.dp)) {
                StateBar(g = stats.first, r = stats.second, n = stats.third, height = 16)
                Spacer(Modifier.height(6.dp))
                RawiStatLine(stats.first, stats.second, stats.third, sizeSp = 13)
                Spacer(Modifier.height(4.dp))
                Text("اختر بابًا أو أكثر، أو اختبر الكتاب كله", fontSize = 12.sp, color = SubText)
            }
        }
        LazyColumn(Modifier.weight(1f)) {
            item(key = "all") {
                Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)
                    .clickable { sel = emptySet() }, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = pal.mem, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("الكتاب كله", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
                        Text(num(pool.size) + " حديثًا", fontSize = 13.sp, color = SubText)
                        if (wholeBook) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = pal.mem, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
            items(count = sections.size) { i ->
                val sec = sections[i]
                val label = when {
                    sec.b.isNotBlank() && sec.k.isNotBlank() -> sec.k + " · " + sec.b
                    sec.b.isNotBlank() -> sec.b
                    else -> sec.k
                }
                val on = sel.contains(i)
                val secPool = remember(sec.firstN, pool) { pool.filter { it.k == sec.k && it.b == sec.b } }
                val st2 = remember(sec.firstN, st.tick) { qs.stats(secPool) }
                Surface(color = if (on) pal.mem.copy(alpha = 0.08f) else CardBg,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp)
                        .clickable { sel = if (on) sel - i else sel + i }, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = on, onCheckedChange = { v -> sel = if (v) sel + i else sel - i })
                        Spacer(Modifier.width(4.dp))
                        Column(Modifier.weight(1f)) {
                            Text(label, fontSize = 14.sp, color = TextDark, maxLines = 2)
                            RawiStatLine(st2.first, st2.second, st2.third, sizeSp = 12)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(num(sec.count), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                    }
                }
            }
            item { Spacer(Modifier.height(10.dp)) }
        }
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth(), shadowElevation = 8.dp) {
            Row(Modifier.padding(12.dp).navigationBarsPadding(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (wholeBook) "الكتاب كله · " + num(pool.size) + " حديثًا"
                        else num(sel.size) + (if (sel.size == 1) " باب · " else " أبواب · ") + num(picked.size) + " حديثًا",
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark
                    )
                    if (!wholeBook) {
                        TextButton(onClick = { sel = emptySet() }, contentPadding = PaddingValues(0.dp), modifier = Modifier.height(26.dp)) {
                            Text("إلغاء الاختيار", fontSize = 11.sp)
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val lbl = if (wholeBook) name
                        else if (sel.size == 1) {
                            val sec = sections[sel.first()]
                            name + " · " + (sec.b.ifBlank { sec.k })
                        } else name + " · " + num(sel.size) + " أبواب"
                        startQuiz(st, ctx, book, lbl, picked, Scr.RawiBabs)
                    },
                    enabled = picked.isNotEmpty()
                ) { Text("ابدأ الاختبار", fontSize = 14.sp) }
            }
        }
    }
}


/** سطر الحالة بثلاث كلمات ملوّنة ومتباعدة: صحيح أخضر، خطأ أحمر، لم يُختبر بعد رمادي داكن. */
@Composable
fun RawiStatLine(g: Int, r: Int, n: Int, sizeSp: Int = 13) {
    val pal = LocalPal.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(num(g) + " صحيح", fontSize = sizeSp.sp, fontWeight = FontWeight.Bold, color = pal.mem)
        Spacer(Modifier.width(12.dp))
        Text(num(r) + " خطأ", fontSize = sizeSp.sp, fontWeight = FontWeight.Bold, color = pal.miss)
        Spacer(Modifier.width(12.dp))
        Text(num(n) + " لم يُختبر بعد", fontSize = sizeSp.sp, fontWeight = FontWeight.Bold, color = Color(0xFF424242))
    }
}

/** بطاقة كتاب في «من الراوي»: الاسم وعدد أحاديثه، وشريط نسبة إجاباتك الصحيحة. */
@Composable
fun RawiBookCard(name: String, sub: String, g: Int, r: Int, n: Int, note: String? = null, onClick: () -> Unit) {
    Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp).clickable { onClick() }) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f))
                Text(sub, fontSize = 12.sp, color = SubText)
            }
            if (note != null) {
                Spacer(Modifier.height(6.dp))
                Text(note, fontSize = 12.sp, color = SubStrong, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(9.dp))
            StateBar(g = g, r = r, n = n, height = 14)
            Spacer(Modifier.height(5.dp))
            RawiStatLine(g, r, n, sizeSp = 13)
        }
    }
}

@Composable
fun RawiBigAction(
    title: String,
    sub: String,
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp)
            .then(if (enabled) Modifier.clickable { onClick() } else Modifier)
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).background(color.copy(alpha = if (enabled) 0.14f else 0.07f), RoundedCornerShape(18.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon, contentDescription = null,
                    tint = if (enabled) color else color.copy(alpha = 0.4f),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (enabled) TextDark else SubText)
                Text(sub, fontSize = 13.sp, color = SubText, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** خانة مجلد في شبكة «من الراوي»: نفس شكل خانة الحفظ (مربّع، ١٤ شريطًا، الرقم أبيض Bold)،
 *  والفرق معناها: أخضر = أحاديث أُجيب عنها صحيحًا، أحمر = أُجيب عنها خطأً، رمادي = لم تُختبر. */
@Composable
fun RawiQuizScreen(st: AppState, onBack: () -> Unit, onOpenHadith: (QHadith) -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val qs = remember { QuizStore(ctx) }
    val s = st.quiz
    if (s == null) {
        AppBar("من الراوي", onBack = onBack)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("لا يوجد اختبار مفتوح", color = SubText) }
        return
    }
    if (s.finished) {
        AppBar("نتيجة الاختبار", onBack = onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
                Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Spacer(Modifier.height(10.dp))
                    RawiBar(correct = s.correctCount, answered = s.answeredCount, height = 22)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "أجبت " + num(s.correctCount) + " من " + num(s.answeredCount) + " صحيحًا",
                        fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { startQuiz(st, ctx, s.vol, s.label, s.pool, s.back) },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = pal.mem)
            ) { Text("أعد الاختبار", fontSize = 16.sp) }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { st.quiz = null; st.back() },
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) { Text("رجوع", fontSize = 16.sp, color = TextDark) }
        }
        return
    }
    val h = s.cur()
    val opts = remember(h.v, h.p, h.n, s.i) { s.options(ctx) }
    val amiri = remember {
        val am = ctx.assets
        runCatching { FontFamily(Font("fonts/Amiri-Regular.ttf", am)) }.getOrNull()
    }
    AppBar("من الراوي · " + s.label, onBack = onBack)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(
            "سؤال " + num(s.i + 1) + " من " + num(s.size()),
            fontSize = 13.sp, color = SubText, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    h.bookName + (if (h.k.isNotBlank() && h.k != h.bookName) " · " + h.k else "") + (if (h.b.isNotBlank()) " · " + h.b else ""),
                    fontSize = 12.sp, color = SubText, maxLines = 2
                )
                Spacer(Modifier.height(8.dp))
                // نصّ السؤال قد يبدأ بـ«في باب …:» لتمييز راوٍ عن آخر؛ يُعرض في سطر أصغر مستقل،
                // والمتن يبقى بحجمه الكامل، فلا يُقطع السؤال ولا تخرج الخيارات من الشاشة.
                val stemRaw = h.h
                val stemSep = stemRaw.indexOf(": ")
                val hasBabPrefix = stemSep in 1 until 90 &&
                    (stemRaw.startsWith("في باب") || stemRaw.startsWith("في كتاب"))
                if (hasBabPrefix) {
                    Text(
                        stemRaw.substring(0, stemSep), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.mem,
                        textAlign = TextAlign.Center, lineHeight = 20.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp)
                    )
                }
                MedalMatn(
                    text = if (hasBabPrefix) stemRaw.substring(stemSep + 2) else stemRaw,
                    ink = TextDark, sizeSp = 19, lineSp = 40, align = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text("مَن راوي هذا الحديث؟", fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    color = Color(0xFF1565C0), modifier = Modifier.fillMaxWidth().padding(top = 2.dp), textAlign = TextAlign.Center)
            }
        }
        Spacer(Modifier.height(10.dp))
        opts.forEachIndexed { idx, name ->
            val isCorrect = name == h.s
            val answered = s.chosen >= 0
            val mine = answered && s.chosen == idx
            val bg = when {
                !answered -> CardBg
                isCorrect -> mixc(pal.card, pal.mem, 0.16f)
                mine -> mixc(pal.card, pal.miss, 0.16f)
                else -> CardBg
            }
            val border = when {
                !answered -> pal.line
                isCorrect -> pal.mem
                mine -> pal.miss
                else -> pal.line
            }
            Surface(
                color = bg, shape = RoundedCornerShape(9.dp), shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).border(1.5.dp, border, RoundedCornerShape(9.dp))
                    .clickable(enabled = !answered) {
                        s.chosen = idx
                        s.answeredCount++
                        val ok = isCorrect
                        if (ok) s.correctCount++
                        qs.answer(h.v, h.p, h.n, ok)
                        qs.saveSession(s.vol, s.label, s.pool.map { it.key }, s.i, s.correctCount, s.answeredCount)
                        st.bump()
                    }
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name, fontSize = 16.sp, color = TextDark, fontWeight = if (answered && isCorrect) FontWeight.Bold else FontWeight.Normal)
                        if (answered && (isCorrect || mine)) {
                            Text(
                                if (isCorrect) "الإجابة الصحيحة" else "إجابتك",
                                fontSize = 11.sp, color = if (isCorrect) pal.mem else pal.miss,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                    if (answered && isCorrect) Icon(Icons.Default.Check, contentDescription = null, tint = pal.mem, modifier = Modifier.size(18.dp))
                    if (answered && mine && !isCorrect) Icon(Icons.Default.Close, contentDescription = null, tint = pal.miss, modifier = Modifier.size(18.dp))
                }
            }
        }
        if (s.chosen >= 0) {
            Spacer(Modifier.height(10.dp))
            // الحديث الذي جاء منه السؤال: المتن المشكول كما هو في البنك، بلا تعديل ولا إعادة تنسيق.
            Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(h.bookName + " · الحديث " + num(h.n), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                    Spacer(Modifier.height(4.dp))
                    Text("الراوي: " + h.sf, fontSize = 13.sp, color = SubText)
                    Spacer(Modifier.height(10.dp))
                    MedalMatn(text = h.m, ink = TextDark, sizeSp = 19, lineSp = 42,
                        align = TextAlign.Justify, modifier = Modifier.fillMaxWidth())
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { st.readerBook = h.v; st.readerHadith = h.n; st.go(Scr.BookRead) },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = pal.mem),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, pal.mem)
            ) { Text("افتح في الكتاب · الحديث " + num(h.n), fontSize = 15.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = {
                    if (s.i + 1 >= s.size()) { s.finished = true; qs.clearSession() }
                    else {
                        s.i++; s.chosen = -1
                        qs.saveSession(s.vol, s.label, s.pool.map { it.key }, s.i, s.correctCount, s.answeredCount)
                    }
                    st.bump()
                },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = pal.mem)
            ) { Text(if (s.i + 1 >= s.size()) "أظهر النتيجة" else "التالي", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(12.dp))
    }
}

// =====================  بطاقة الحديث كاملًا  =====================

// =====================  بطاقة الحديث كاملًا  =====================

@Composable
fun RawiHadithScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val h = st.qHadith
    val amiri = remember {
        val am = ctx.assets
        runCatching { FontFamily(Font("fonts/Amiri-Regular.ttf", am)) }.getOrNull()
    }
    if (h == null) {
        AppBar("الحديث", onBack = onBack)
        return
    }
    AppBar(h.bookName + " · الحديث " + num(h.n), onBack = onBack)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(h.bookName + (if (h.k.isNotBlank() && h.k != h.bookName) " · " + h.k else "") + (if (h.b.isNotBlank()) " · " + h.b else ""),
            fontSize = 13.sp, color = SubText)
        Spacer(Modifier.height(6.dp))
        Text("الراوي: " + h.sf, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
        Spacer(Modifier.height(14.dp))
        Text(
            h.m, fontSize = 19.sp, lineHeight = 44.sp, color = TextDark,
            fontFamily = amiri, textAlign = TextAlign.Justify, modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
    }
}

/** شريط الحالة بنسب حقيقية من إجمالي الكتاب: أخضر = محفوظ، أحمر = يحتاج مراجعة، رمادي = لم يُسجَّل.
 *  المقام مجموع الثلاثة، لا عدد المُجاب عنه، فحديث واحد من ٤١ يظهر شريحة صغيرة لا شريطًا كاملًا. */
@Composable
fun StateBar(g: Int, r: Int, n: Int, height: Int = 14) {
    val pal = LocalPal.current
    val h = height.dp
    val total = (g + r + n).coerceAtLeast(1)
    BoxWithConstraints(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(h / 2)).background(pal.none)) {
        val w = maxWidth
        Row(Modifier.fillMaxSize()) {
            if (g > 0) Box(Modifier.fillMaxHeight().width(w * (g.toFloat() / total)).background(pal.mem))
            if (r > 0) Box(Modifier.fillMaxHeight().width(w * (r.toFloat() / total)).background(pal.miss))
            if (n > 0) Box(Modifier.fillMaxHeight().weight(1f).background(pal.none))
        }
    }
}

@Composable
fun RawiBar(correct: Int, answered: Int, height: Int = 20) {
    val pal = LocalPal.current
    val h = height.dp
    if (answered <= 0) {
        Box(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(h / 2)).background(pal.none))
        return
    }
    val gp = correct.toFloat() / answered
    BoxWithConstraints(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(h / 2)).background(pal.miss)) {
        val w = maxWidth
        Box(Modifier.fillMaxHeight().width(w * gp).clip(RoundedCornerShape(h / 2)).background(pal.mem))
        Text(
            num((gp * 100).toInt()) + "٪", fontSize = (height * 0.55f).sp, color = Color.White,
            fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center)
        )
    }
}

// =====================  كارت السكور في الرئيسية  =====================

@Composable
fun RawiScoreCard(st: AppState) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val qs = remember { QuizStore(ctx) }
    val answered = remember(st.tick) { qs.totalAnswered }
    val correct = remember(st.tick) { qs.totalCorrect }
    val lastA = remember(st.tick) { qs.lastAnswered }
    val lastC = remember(st.tick) { qs.lastCorrect }
    Surface(
        color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp).clickable { st.go(Scr.Rawi) }
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("من الراوي", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                Spacer(Modifier.weight(1f))
                Text("الإجمالي في الكتب الثلاثة", fontSize = 12.sp, color = SubText)
            }
            Spacer(Modifier.height(14.dp))
            // النسبة ما تظهرش قبل ١٠ إجابات في الجلسة: إجابة واحدة = ١٠٠٪ بتوهم بإتقان مش موجود
            if (lastA >= 10) RawiBar(correct = lastC, answered = lastA, height = 20)
            Spacer(Modifier.height(6.dp))
            if (answered == 0) {
                Text("لم تُختبر بعد — اختبر نفسك في الرواة", fontSize = 13.sp, color = SubText, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            } else {
                if (lastA in 1..9) {
                    Text("أجبت " + num(lastA) + " — أكمل ١٠ لترى نسبتك", fontSize = 13.sp,
                        fontWeight = FontWeight.Bold, color = TextDark)
                    Text("الإجمالي من الأول: " + num(correct) + " من " + num(answered), fontSize = 12.sp, color = SubText,
                        modifier = Modifier.padding(top = 2.dp))
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        Text("آخر جلسة: " + num(lastC) + " من " + num(lastA), fontSize = 12.sp, color = TextDark)
                        Spacer(Modifier.weight(1f))
                        Text("الإجمالي: " + num(correct) + " من " + num(answered), fontSize = 13.sp, color = SubText)
                    }
                }
            }
        }
    }
}
