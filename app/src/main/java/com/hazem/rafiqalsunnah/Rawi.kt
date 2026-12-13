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
data class QHadith(
    val v: Int, val p: Int, val n: Int,
    val k: String, val b: String,
    val s: String,    // الاسم المختصر بلا إعراب (يُستخدم في اختيارات الاختبار)
    val sf: String,   // الاسم كما في الطبع (يُعرض في بطاقة الحديث)
    val h: String,    // طرف الحديث
    val m: String,    // المتن الكامل
    val x: Boolean    // مستبعد من الاختبار (راويان أو إسناد «عن»)
) {
    /** مفتاح فريد داخل المكتبة: (المجلد، الصفحة المطبوعة، رقم الحديث المطبوع).
     *  لا يُستعمل `n` وحده: ترقيم الأحاديث يعود إلى ١ في كل قسم داخل المجلد ١٠ و١٢، فيتكرر الرقم. */
    val key: String get() = "$v:$p:$n"
}

object QuizData {
    private var cache: List<QHadith>? = null

    fun all(ctx: Context): List<QHadith> {
        cache?.let { return it }
        val txt = runCatching { ctx.assets.open("quiz.json").bufferedReader().use { it.readText() } }.getOrDefault("[]")
        val arr = runCatching { org.json.JSONArray(txt) }.getOrNull()
        val out = ArrayList<QHadith>()
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(
                QHadith(
                    o.optInt("v"), o.optInt("p"), o.optInt("n"),
                    o.optString("k"), o.optString("b"),
                    o.optString("s"), o.optString("sf"),
                    o.optString("h"), o.optString("m"), o.optBoolean("x")
                )
            )
        }
        cache = out
        return out
    }

    fun quizPool(ctx: Context): List<QHadith> = all(ctx).filter { !it.x && it.s.isNotBlank() && it.h.isNotBlank() }
    fun forVolume(ctx: Context, v: Int): List<QHadith> = quizPool(ctx).filter { it.v == v }
    fun volumes(ctx: Context): List<Int> = quizPool(ctx).map { it.v }.distinct().sorted()
    fun books(ctx: Context, v: Int): List<String> = forVolume(ctx, v).map { it.k }.distinct()
    fun babs(ctx: Context, v: Int, book: String): List<String> =
        forVolume(ctx, v).filter { it.k == book }.map { it.b }.distinct()

    fun byKey(ctx: Context, v: Int, p: Int, n: Int): QHadith? =
        all(ctx).firstOrNull { it.v == v && it.p == p && it.n == n }

    /** أسماء الرواة كلها (للاختيارات الخاطئة). */
    fun narrators(ctx: Context): List<String> = quizPool(ctx).map { it.s }.distinct()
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
        if (sp.getInt("schema", 1) < 2) { rebuild(); sp.edit().putInt("schema", 2).apply() }
        if (sp.getInt("schema", 1) < 3) { migrate3(ctx); sp.edit().putInt("schema", 3).apply() }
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

    /** أربعة اختيارات ثابتة لكل سؤال (لا تتغيّر مع إعادة الرسم). */
    fun options(ctx: Context): List<String> {
        val h = cur()
        val rnd = Random(h.v * 100003 + h.p * 1009 + h.n)
        val others = QuizData.narrators(ctx).filter { it != h.s }.shuffled(rnd).take(3)
        return (others + h.s).shuffled(rnd)
    }
}

fun startQuiz(st: AppState, ctx: Context, vol: Int, label: String, pool: List<QHadith>, backTo: Scr) {
    if (pool.isEmpty()) return
    val qs = QuizStore(ctx)
    qs.startSession()
    qs.saveSession(vol, label, pool.map { "${it.p}:${it.n}" }, 0, 0, 0)
    st.quiz = QuizSession(vol, label, pool, backTo)
    st.go(Scr.RawiQuiz)
}

/** يكمّل آخر جلسة من حيث توقفت بنفس ترتيب الأسئلة. */
fun resumeQuiz(st: AppState, ctx: Context, saved: SavedSession) {
    val pool = saved.keys.mapNotNull { k ->
        val s = k.split(":")
        if (s.size != 2) null else QuizData.byKey(ctx, saved.vol, s[0].toIntOrNull() ?: -1, s[1].toIntOrNull() ?: -1)
    }
    if (pool.isEmpty()) return
    st.quiz = QuizSession(saved.vol, saved.label, pool, Scr.Rawi, saved.i, saved.cor, saved.ans, shuffle = false)
    st.go(Scr.RawiQuiz)
}

// =====================  شاشة المجلدات (شبكة كشبكة الحفظ)  =====================

@Composable
fun RawiVolumesScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val qs = remember { QuizStore(ctx) }
    val ready = remember { QuizData.volumes(ctx) }
    val last = remember(st.tick) { qs.lastSession() }
    val wrongPool = remember(st.tick) {
        qs.wrongKeys().mapNotNull { k ->
            val s = k.split(":")
            if (s.size != 3) null else QuizData.byKey(ctx, s[0].toIntOrNull() ?: -1, s[1].toIntOrNull() ?: -1, s[2].toIntOrNull() ?: -1)
        }
    }
    val answeredAny = remember(st.tick) { qs.answeredNumsCount() }
    AppBar("من الراوي", onBack = onBack)
    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 10.dp)) {
        RawiBigAction(
            title = "أكمل الاختبار السابق",
            sub = if (last != null)
                "توقفت عند سؤال " + num(last.i + 1) + " من " + num(last.keys.size) + " · " + last.label
            else "لسه ما بدأتش اختبار — اختار مجلد وابدأ",
            color = pal.mem, icon = Icons.Default.PlayArrow, enabled = last != null
        ) { if (last != null) resumeQuiz(st, ctx, last) }
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val gridW = minOf(maxWidth * 0.86f, 380.dp)
            val cell = (gridW - 12.dp) / 3
            val gridH = minOf(cell * 4 + 18.dp, maxHeight)
            LazyVerticalGrid(
                columns = GridCells.Fixed(3), contentPadding = PaddingValues(0.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.width(gridW).height(gridH)
            ) {
                items(Seed.volumes) { v ->
                    val items = remember(v) { QuizData.forVolume(ctx, v.num) }
                    val (g, r, n) = remember(v, st.tick) { qs.stats(items) }
                    RawiTile(v.num, g, r, n, pal, ready.contains(v.num)) {
                        if (ready.contains(v.num)) { st.qVol = v.num; st.go(Scr.RawiBooks) }
                    }
                }
            }
        }
        RawiBigAction(
            title = "الإجابات الخاطئة",
            sub = if (wrongPool.isEmpty()) {
                if (answeredAny > 0) "مفيش أخطاء محفوظة · مسجّل " + num(answeredAny) + " حديثًا في الجهاز"
                else "مفيش أخطاء محفوظة — لو أخطأت في حديث هيظهر هنا"
            } else num(wrongPool.size) + " حديثًا أخطأت في راويها · أعد الاختبار عليها",
            color = pal.miss, icon = Icons.Default.Refresh, enabled = wrongPool.isNotEmpty()
        ) {
            if (wrongPool.isNotEmpty()) {
                startQuiz(st, ctx, wrongPool.first().v, "الإجابات الخاطئة", wrongPool, Scr.Rawi)
            }
        }
    }
}

/** زرار كبير في شاشة «من الراوي»: «أكمل الاختبار السابق» فوق و«الإجابات الخاطئة» تحت. */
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
                Text(sub, fontSize = 12.sp, color = SubText, modifier = Modifier.padding(top = 2.dp))
            }
        }
    }
}

/** خانة مجلد في شبكة «من الراوي»: نفس شكل خانة الحفظ (مربّع، ١٤ شريطًا، الرقم أبيض Bold)،
 *  والفرق معناها: أخضر = أحاديث أُجيب عنها صحيحًا، أحمر = أُجيب عنها خطأً، رمادي = لم تُختبر. */
@Composable
fun RawiTile(volNum: Int, g: Int, r: Int, n: Int, pal: Pal, ready: Boolean, onClick: () -> Unit) {
    val rows = 14
    val total = (g + r + n).coerceAtLeast(1)
    var redB = Math.round(r.toFloat() / total * rows)
    var greenB = Math.round(g.toFloat() / total * rows)
    if (r > 0 && redB == 0) redB = 1
    if (g > 0 && greenB == 0) greenB = 1
    if (redB > rows) redB = rows
    if (redB + greenB > rows) greenB = rows - redB
    BoxWithConstraints(
        Modifier.fillMaxWidth().aspectRatio(1f).background(if (ready) pal.none else pal.none.copy(alpha = 0.35f))
            .clickable { onClick() }
    ) {
        val side = maxWidth.value
        Column(Modifier.fillMaxSize()) {
            for (i in 1..rows) {
                val c = when {
                    i <= redB -> pal.miss
                    i <= redB + greenB -> pal.mem
                    else -> pal.none
                }
                Box(Modifier.fillMaxWidth().weight(1f).background(if (ready) c else c.copy(alpha = 0.45f)))
            }
        }
        Text(
            num(volNum), fontSize = (side * 0.34f).sp, lineHeight = (side * 0.36f).sp, fontWeight = FontWeight.Bold,
            color = Color.White, maxLines = 1, softWrap = false, modifier = Modifier.align(Alignment.Center)
        )
        if (!ready) Text(
            "قيد الإعداد", fontSize = (side * 0.11f).sp, color = Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp)
        )
    }
}

// =====================  شاشة الكتب  =====================

@Composable
fun RawiBooksScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val qs = remember { QuizStore(ctx) }
    val vol = st.qVol
    val books = remember(vol) { QuizData.books(ctx, vol) }
    val pool = remember(vol) { QuizData.forVolume(ctx, vol) }
    var sel by remember(vol) { mutableStateOf(qs.selBooks(vol)) }
    val chosen = books.withIndex().filter { sel.contains(it.index) }
    val scopePool = if (chosen.isEmpty()) pool else chosen.flatMap { pool.filter { h -> h.k == it.value } }
    val scopeLabel = when {
        chosen.isEmpty() -> "المجلد " + num(vol) + " كله"
        chosen.size == 1 -> chosen[0].value
        else -> num(chosen.size) + " كتب"
    }
    AppBar("من الراوي · المجلد " + num(vol), onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp)) {
            books.forEachIndexed { bi, book ->
                val items = pool.filter { it.k == book }
                val (g, r, n) = remember(book, st.tick) { qs.stats(items) }
                Surface(
                    color = CardBg, shape = RoundedCornerShape(8.dp), shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = sel.contains(bi),
                            onCheckedChange = { on ->
                                sel = if (on) sel + bi else sel - bi
                                qs.setSelBooks(vol, sel)
                            },
                            colors = CheckboxDefaults.colors(checkedColor = pal.mem)
                        )
                        Column(Modifier.weight(1f).clickable { st.qBook = book; st.go(Scr.RawiBabs) }.padding(horizontal = 4.dp)) {
                            Text(book, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            Text(
                                num(items.size) + " حديثًا · " + num(g) + " صحيح · " + num(r) + " خطأ · " + num(n) + " لم يُختبر",
                                fontSize = 11.sp, color = SubText, modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                        Icon(Icons.Default.ArrowBack, contentDescription = null, tint = SubText, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        RawiStartBar(
            line = if (sel.isEmpty()) "محدد: المجلد كله · اضغط للاختيار" else "محدد: " + selLine(books, sel),
            onClear = { sel = emptySet(); qs.setSelBooks(vol, emptySet()) },
            canClear = sel.isNotEmpty(),
            buttonText = "ابدأ الاختبار (" + num(scopePool.size) + ")",
            enabled = scopePool.isNotEmpty()
        ) { startQuiz(st, ctx, vol, scopeLabel, scopePool, Scr.RawiBooks) }
    }
}

@Composable
fun RawiStartBar(line: String, onClear: () -> Unit, canClear: Boolean, buttonText: String, enabled: Boolean, onStart: () -> Unit) {
    val pal = LocalPal.current
    Surface(color = CardBg, shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (canClear) line + " · امسح التحديد" else line,
                    fontSize = 12.sp, color = SubText,
                    modifier = Modifier.weight(1f).then(if (canClear) Modifier.clickable { onClear() } else Modifier).padding(vertical = 4.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = onStart, enabled = enabled, modifier = Modifier.fillMaxWidth().height(46.dp),
                colors = ButtonDefaults.buttonColors(containerColor = pal.mem)
            ) { Text(buttonText, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

fun selLine(books: List<String>, sel: Set<Int>): String =
    if (sel.size == 1) "كتاب واحد" else num(sel.size) + " كتب"

// =====================  شاشة الأبواب  =====================

@Composable
fun RawiBabsScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val qs = remember { QuizStore(ctx) }
    val vol = st.qVol
    val book = st.qBook
    val babs = remember(vol, book) { QuizData.babs(ctx, vol, book) }
    val pool = remember(vol, book) { QuizData.forVolume(ctx, vol).filter { it.k == book } }
    var sel by remember(vol, book) { mutableStateOf(qs.selBabs(vol, book)) }
    val chosen = babs.withIndex().filter { sel.contains(it.index) }
    val scopePool = if (chosen.isEmpty()) pool else chosen.flatMap { b -> pool.filter { it.b == b.value } }
    val scopeLabel = when {
        chosen.isEmpty() -> book
        chosen.size == 1 -> chosen[0].value
        else -> num(chosen.size) + " أبواب"
    }
    AppBar(book, onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 6.dp)) {
            babs.forEachIndexed { bi, bab ->
                val items = pool.filter { it.b == bab }
                val (g, r, n) = remember(bab, st.tick) { qs.stats(items) }
                Surface(
                    color = CardBg, shape = RoundedCornerShape(8.dp), shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                ) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = sel.contains(bi),
                            onCheckedChange = { on ->
                                sel = if (on) sel + bi else sel - bi
                                qs.setSelBabs(vol, book, sel)
                            },
                            colors = CheckboxDefaults.colors(checkedColor = pal.mem)
                        )
                        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(bab, fontSize = 14.sp, color = TextDark)
                            Text(
                                num(items.size) + " حديثًا · " + num(g) + " صحيح · " + num(r) + " خطأ · " + num(n) + " لم يُختبر",
                                fontSize = 11.sp, color = SubText, modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        RawiStartBar(
            line = if (sel.isEmpty()) "محدد: الكتاب كله · اضغط للاختيار" else "محدد: " + (if (sel.size == 1) "باب واحد" else num(sel.size) + " أبواب"),
            onClear = { sel = emptySet(); qs.setSelBabs(vol, book, emptySet()) },
            canClear = sel.isNotEmpty(),
            buttonText = "ابدأ الاختبار (" + num(scopePool.size) + ")",
            enabled = scopePool.isNotEmpty()
        ) { startQuiz(st, ctx, vol, scopeLabel, scopePool, Scr.RawiBabs) }
    }
}

// =====================  شاشة الاختبار  =====================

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
            fontSize = 12.sp, color = SubText, modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
        )
        Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    h.k + (if (h.b.isNotBlank()) " · " + h.b else ""),
                    fontSize = 11.sp, color = SubText, maxLines = 2
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    h.h, fontSize = 19.sp, lineHeight = 40.sp, color = TextDark,
                    fontFamily = amiri, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text("مَن راوي هذا الحديث؟", fontSize = 12.sp, color = SubText, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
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
                        qs.saveSession(s.vol, s.label, s.pool.map { "${it.p}:${it.n}" }, s.i, s.correctCount, s.answeredCount)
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
            Spacer(Modifier.height(8.dp))
            val wrong = opts.getOrNull(s.chosen) != h.s
            if (wrong) {
                OutlinedButton(
                    onClick = { onOpenHadith(h) },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = pal.mem),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, pal.mem)
                ) { Text("اعرض الحديث كاملًا", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(6.dp))
            }
            Button(
                onClick = {
                    if (s.i + 1 >= s.size()) { s.finished = true; qs.clearSession() }
                    else {
                        s.i++; s.chosen = -1
                        qs.saveSession(s.vol, s.label, s.pool.map { "${it.p}:${it.n}" }, s.i, s.correctCount, s.answeredCount)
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

@Composable
fun RawiHadithScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val h = st.qHadith
    val amiri = remember {
        val am = ctx.assets
        runCatching { FontFamily(Font("fonts/Amiri-Regular.ttf", am)) }.getOrNull()
    }
    if (h == null) {
        AppBar("الحديث", onBack = onBack)
        return
    }
    AppBar("الحديث " + num(h.n), onBack = onBack)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(h.k + (if (h.b.isNotBlank()) " · " + h.b else ""), fontSize = 12.sp, color = SubText)
        Spacer(Modifier.height(6.dp))
        Text("الراوي: " + h.sf, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
        Spacer(Modifier.height(14.dp))
        if (h.m.isNotBlank()) {
            h.m.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { para ->
                Text(
                    para, fontSize = 19.sp, lineHeight = 44.sp, color = TextDark, fontFamily = amiri,
                    textAlign = TextAlign.Justify, modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(16.dp))
            }
        } else {
            Text(
                h.h, fontSize = 19.sp, lineHeight = 44.sp, color = TextDark, fontFamily = amiri,
                textAlign = TextAlign.Justify, modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            if (Features.VOLUMES) Text("النص الكامل في المجلد " + num(h.v) + " ص " + num(h.p), fontSize = 12.sp, color = SubText)
        }
        Spacer(Modifier.height(14.dp))
        if (Features.VOLUMES) Button(
            onClick = {
                st.vol = h.v
                st.jumpPage = readerIndex(h.v, h.p)
                st.go(Scr.Reader)
            },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            colors = ButtonDefaults.buttonColors(containerColor = pal.mem)
        ) { Text("افتح في المجلد", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(16.dp))
    }
}

// =====================  شريط النسبة  =====================

/** شريط أفقي: أخضر = نسبة الصحيح، أحمر = الباقي، ورمادي بالكامل قبل أول اختبار. */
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
                Text("اختبر حفظك للرواة", fontSize = 11.sp, color = SubText)
            }
            Spacer(Modifier.height(14.dp))
            RawiBar(correct = correct, answered = answered, height = 20)
            Spacer(Modifier.height(6.dp))
            if (answered == 0) {
                Text("لسه ما اختبرتش", fontSize = 12.sp, color = SubText, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            } else {
                Row(Modifier.fillMaxWidth()) {
                    Text("آخر جلسة: " + num(lastC) + " من " + num(lastA), fontSize = 12.sp, color = TextDark)
                    Spacer(Modifier.weight(1f))
                    Text("الإجمالي: " + num(correct) + " من " + num(answered), fontSize = 12.sp, color = SubText)
                }
            }
        }
    }
}
