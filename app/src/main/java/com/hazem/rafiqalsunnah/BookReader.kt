package com.hazem.rafiqalsunnah

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.launch
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** إعدادات القارئ: حجم الخط، ولون الورق ولون المتن، وآخر موضع ومحفوظات الكتب الثلاثة. */
class ReaderPrefs(ctx: Context) {
    private val sp = ctx.applicationContext.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)

    var fontSize: Int
        get() = sp.getInt("fs", 21)
        set(v) { sp.edit().putInt("fs", v.coerceIn(15, 40)).apply() }

    /** ٠ ورق فاتح · ١ أبيض · ٢ داكن. */
    var paper: Int
        get() = sp.getInt("paper", 0)
        set(v) { sp.edit().putInt("paper", v.coerceIn(0, 2)).apply() }

    /** ٠ أسود · ١ بني داكن · ٢ أزرق داكن · ٣ أخضر داكن. */
    var ink: Int
        get() = sp.getInt("ink", 0)
        set(v) { sp.edit().putInt("ink", v.coerceIn(0, 3)).apply() }

    /** عدد الأحاديث في «صفحة التطبيق» — ثابت لا يتغيّر بحجم الخط ولا بالجهاز. */
    var perPage: Int
        get() = sp.getInt("per", 10)
        set(v) { sp.edit().putInt("per", v.coerceIn(3, 50)).apply() }

    fun lastHadith(book: Int): Int = sp.getInt("last:$book", 0)
    fun setLastHadith(book: Int, n: Int) { sp.edit().putInt("last:$book", n).apply() }

    /** موضع واحد محفوظ لكل كتاب. العلامة الجديدة تحلّ محل القديمة. */
    fun mark(book: Int): Int = sp.getInt("mk:$book", 0)
    fun setMark(book: Int, n: Int) { sp.edit().putInt("mk:$book", n).apply() }

    /** فلتر القراءة النصّي: يفضل مطبّقًا على الكتب الثلاثة حتى يُمسح. نصّ فارغ = بلا فلتر. */
    var filter: String
        get() = sp.getString("flt", "") ?: ""
        set(v) { sp.edit().putString("flt", v).apply() }
}

/** تطبيع عربي للبحث: بلا تشكيل ولا تطويل، والهمزات والألف والياء والتاء المربوطة موحّدة. */
fun normAr(s: String): String {
    val sb = StringBuilder(s.length)
    for (ch in s) {
        when (ch) {
            in '\u064B'..'\u0652', '\u0670', '\u0640', '\u0653', '\u0654', '\u0655', '\u06DF' -> {}
            'أ', 'إ', 'آ', 'ٱ' -> sb.append('ا')
            'ى', 'ئ' -> sb.append('ي')
            'ؤ' -> sb.append('و')
            'ة' -> sb.append('ه')
            'ء' -> {}
            else -> sb.append(ch)
        }
    }
    return sb.toString().trim()
}

/** فهرس بحث واحد للكتاب: نص كل حديث مطبَّعًا مرة واحدة، ويُعاد استخدامه في القارئ وفي شاشة القراءة. */
object SearchIndex {
    private val cache = HashMap<Int, List<Pair<QHadith, String>>>()

    fun of(ctx: Context, v: Int): List<Pair<QHadith, String>> = cache.getOrPut(v) {
        QuizData.readingForBook(ctx, v).map { h ->
            h to normAr(listOf(h.m, h.h, h.k, h.b, h.s, h.sf).joinToString("\u0001"))
        }
    }

    /** الأحاديث المطابقة لكلمة، بترتيب الكتاب. */
    fun search(ctx: Context, v: Int, q: String): List<QHadith> {
        val n = normAr(q)
        if (n.isEmpty()) return emptyList()
        return of(ctx, v).filter { it.second.contains(n) }.map { it.first }
    }

    /** عدد الأحاديث المطابقة (نفس الدالة، بلا بناء قائمة). */
    fun count(ctx: Context, v: Int, q: String): Int {
        val n = normAr(q)
        if (n.isEmpty()) return 0
        return of(ctx, v).count { it.second.contains(n) }
    }
}

/** لون الورق. */
fun paperBg(paper: Int, pal: Pal): Color = when (paper) {
    1 -> Color.White
    2 -> Color(0xFF14100C)
    else -> mixc(pal.card, Color(0xFFF3E7CF), 0.55f)
}

/** لون المتن: أسود افتراضيًا، وثلاثة بدائل داكنة. في الورق الداكن يُرفع اللون ليُقرأ. */
fun inkColor(ink: Int, paper: Int): Color {
    val dark = paper == 2
    return when (ink) {
        1 -> if (dark) Color(0xFFE8D3B0) else Color(0xFF3B2A1A)
        2 -> if (dark) Color(0xFFBFD4E8) else Color(0xFF12305A)
        3 -> if (dark) Color(0xFFC6DFC6) else Color(0xFF14401F)
        else -> if (dark) Color(0xFFEDE6DA) else Color(0xFF111111)
    }
}

fun paperLabel(paper: Int) = when (paper) { 1 -> "أبيض"; 2 -> "داكن"; else -> "ورقي" }
fun inkLabel(ink: Int) = when (ink) { 1 -> "بني"; 2 -> "أزرق"; 3 -> "أخضر"; else -> "أسود" }

/**
 * المتن بالميداليتين: ﷺ و«رضي الله عنه» بصورتهما كما في نسخة المجلدات.
 * أي صيغة أخرى («عنهما»، «عنها»، «عنهم») تُرسم نصًّا كما هي، فلا يُستبدل مفرد بمثنى ولا مثنى بمفرد.
 */
/** شريط مثبّت أعلى القائمة: الكتاب في سطر، والباب في سطر تحته، بلون نص الحديث. */
@Composable
private fun BabBar(kitab: String, inkC: Color, pal: Pal, paper: Int) {
    if (kitab.isBlank()) return
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().background(if (paper == 2) Color(0xFF241F1A) else Color(0xFFF3EAD9))
            .padding(horizontal = 14.dp, vertical = 7.dp)) {
            Text(kitab, fontSize = 16.sp, fontFamily = rememberDisplayFont(), fontWeight = FontWeight.Bold,
                color = inkC, maxLines = 1)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
    }
}

@Composable
fun MedalMatn(
    text: String,
    ink: Color,
    sizeSp: Int,
    lineSp: Int,
    align: TextAlign = TextAlign.Start,
    number: Int? = null,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    val amiri = remember { runCatching { FontFamily(Font("fonts/Amiri-Regular.ttf", ctx.assets)) }.getOrNull() }
    // خط الرقم: Tajawal Bold إن قَبِله الجهاز، وإلا Cairo Bold (مايتكسربش النص لو الخط مش متاح)
    val taj = remember {
        val ok = runCatching { android.graphics.Typeface.createFromAsset(ctx.assets, "fonts/Tajawal-Bold.ttf") }.isSuccess
        if (ok) runCatching { FontFamily(Font("fonts/Tajawal-Bold.ttf", ctx.assets)) }.getOrNull()
        else runCatching { FontFamily(Font("fonts/Cairo-Variable.ttf", ctx.assets)) }.getOrNull()
    }
    val bits = remember {
        HONOR.mapNotNull { h -> medalBitmap(ctx, "medals/" + h.third + ".png")?.let { h.third to it } }.toMap() +
            listOfNotNull(medalBitmap(ctx, "medals/saw.png")?.let { "saw" to it })
    }
    val built = remember(text, number, bits) {
        buildAnnotatedString {
            // رقم الحديث في أول سطر المتن: Tajawal Bold والشرطة ملزوقة فيه (شكل ملفات التصدير).
            if (number != null) {
                withStyle(
                    SpanStyle(
                        fontFamily = taj, fontWeight = FontWeight.Bold,
                        fontSize = (sizeSp * NUM_TO_MATN).sp, color = NumInk
                    )
                ) {
                    // RLE…PDF: الشرطة لازم تفضل على شمال الرقم مهما كان عدد أرقامه.
                    // بدونها «١٠٧٧-» بيتقرأ «-١٠٧٧» لأن الشرطة بتلتصق برقم متعدد الأرقام وتاخد اتجاهه.
                    append("\u202B")
                    append(num(number))
                    append("\u2009-\u2009")
                    append("\u202C")
                }
            }
            // المطابقة بلا حركات: نص البنك فيه «اللَّه» و«رَضِيَ» في بعض السجلات، فالمقارنة الحرفية بتفشل.
            val (norm, origOf) = stripHarakat(text)
            val normOf = IntArray(text.length) { -1 }
            origOf.forEachIndexed { j, o -> normOf[o] = j }
            var i = 0
            while (i < text.length) {
                val ch = text[i]
                if (ch == '\uFDFA' && bits.containsKey("saw")) {
                    appendInlineContent("saw", "ﷺ")
                    i++
                    continue
                }
                val j = normOf[i]
                if (j >= 0) {
                    val hit = HONOR.firstOrNull { bits.containsKey(it.third) && norm.startsWith(it.first, j) }
                    if (hit != null) {
                        appendInlineContent(hit.third, hit.second)
                        i = origOf[j + hit.first.length - 1] + 1
                        continue
                    }
                }
                append(ch)
                i++
            }
        }
    }
    val inline = HashMap<String, InlineTextContent>()
    HONOR.forEach { h ->
        val bmp = bits[h.third] ?: return@forEach
        inline[h.third] = InlineTextContent(
            Placeholder(h.fourth.em, 1.0.em, PlaceholderVerticalAlign.TextCenter)
        ) {
            Image(bmp.asImageBitmap(), contentDescription = h.first,
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
    bits["saw"]?.let { bmp ->
        inline["saw"] = InlineTextContent(
            Placeholder(0.967.em, 1.0.em, PlaceholderVerticalAlign.TextCenter)
        ) {
            Image(bmp.asImageBitmap(), contentDescription = "صلى الله عليه وسلم",
                modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
    Text(built, fontSize = sizeSp.sp, lineHeight = lineSp.sp, color = ink, fontFamily = amiri,
        textAlign = align, inlineContent = inline, modifier = modifier)
}


/** رابط التحميل الثابت: نفس رابط «مشاركة التطبيق» في MainActivity.kt (متغيّرش). */
/** رابط المشاركة حسب النكهة: نسخة المتجر تشارك صفحة المتجر، ونسخة APK تشارك ملف التحديث. */
val APP_DOWNLOAD_URL: String
    get() = if (BuildConfig.SELF_UPDATE) "https://rafiq-sunnah-apk.hazem-elkashef.workers.dev/rafiq.apk"
    else "https://play.google.com/store/apps/details?id=com.hazem.rafiqalsunnah"

/** نموذج مقترح: 0 = بدون أزرار، 1 = أيقونتان في سطر العنوان، 2 = زرّان تحت «الراوي». */
var ActionsProto = 2
/** صياغة سطر المصدر: 1 = «المصدر: …»، 2 = «من تطبيق … حمّله من هنا». */
var SourceProto = 1
/** رسالة التأكيد بعد النسخ (تظهر كشريط سفلي). */
var CopyToastMsg by mutableStateOf<String?>(null)

fun hadithShareText(h: QHadith, bookName: String): String {
    val sb = StringBuilder()
    sb.append(num(h.n)).append("- ").append(h.m.trim()).append("\n\n")
    if (h.sf.isNotBlank()) sb.append("الراوي: ").append(h.sf.trim()).append("\n")
    val where = listOfNotNull(
        bookName,
        h.k.takeIf { it.isNotBlank() && it != bookName },
        h.b.takeIf { it.isNotBlank() }
    ).joinToString(" · ")
    sb.append(where).append(" · الحديث ").append(num(h.n)).append("\n\n")
    if (SourceProto == 2) sb.append("من تطبيق رفيق حفظ السنة، حمّله من هنا:\n")
    else sb.append("المصدر: تطبيق رفيق حفظ السنة\n")
    sb.append(APP_DOWNLOAD_URL)
    return sb.toString()
}

@Composable
private fun HadithActions(h: QHadith, bookName: String, tint: Color, iconsOnly: Boolean,
                           isMarked: Boolean = false, onMark: (() -> Unit)? = null,
                           markColor: Color = tint) {
    val ctx = LocalContext.current
    val copy = {
        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("حديث", hadithShareText(h, bookName)))
        CopyToastMsg = "نُسخ الحديث " + num(h.n)
    }
    val share = {
        val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, hadithShareText(h, bookName))
        ctx.startActivity(Intent.createChooser(i, "مشاركة الحديث"))
    }
    if (iconsOnly) {
        IconButton(onClick = { copy() }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.ContentCopy, contentDescription = "انسخ الحديث", tint = tint, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = { share() }, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Share, contentDescription = "شارك الحديث", tint = tint, modifier = Modifier.size(20.dp))
        }
    } else {
        OutlinedButton(onClick = { copy() }, modifier = Modifier.height(36.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp)); Text("انسخ", fontSize = 13.sp)
        }
        Spacer(Modifier.width(8.dp))
        OutlinedButton(onClick = { share() }, modifier = Modifier.height(36.dp), contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp)); Text("شارك", fontSize = 13.sp)
        }
    }
    // علامة الموضع: جنب «انسخ» و«شارك» في نفس السطر، وممتلئة لما الحديث ده هو الموضع المحفوظ.
    if (onMark != null) {
        if (iconsOnly) {
            IconButton(onClick = onMark, modifier = Modifier.size(36.dp)) {
                Icon(if (isMarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                    contentDescription = "علّم موضعي على الحديث " + num(h.n),
                    tint = if (isMarked) markColor else tint, modifier = Modifier.size(20.dp))
            }
        } else {
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = onMark, modifier = Modifier.height(36.dp), contentPadding = PaddingValues(horizontal = 12.dp),
                border = if (isMarked) BorderStroke(1.dp, markColor) else ButtonDefaults.outlinedButtonBorder,
                colors = if (isMarked) ButtonDefaults.outlinedButtonColors(containerColor = markColor, contentColor = Color.White)
                         else ButtonDefaults.outlinedButtonColors()) {
                // في الحالتين نفس وزن أيقونات «انسخ» و«شارك» (ممتلئة)، والفرق في النص والمعبّى فقط
                Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp)); Text(if (isMarked) "موضعي" else "علّم", fontSize = 13.sp)
            }
        }
    }
}

/** ألوان ميداليات الطبع زي ملفات التصدير: رضي الله … 8B1A1A، وﷺ أسود. */
private val NumInk = Color(0xFF157A3C)

/** سطر الباب: لون ميدالية ﷺ (8B1A1A) ومقاس ١٦sp — قرار الدكتور ٢٠٢٦-١٢-١٥. */
private val BabInk = Color(0xFF8B1A1A)
private const val BAB_SP = 16

/** نسبة مقاس رقم الحديث إلى مقاس المتن (Tajawal Bold ١٤ مقابل Amiri ٢١). */
private const val NUM_TO_MATN = 14f / 21f

/** صيغ التبجيل الخمس: العبارة، وما يُقرأ منها للقارئ، وملف الميدالية، ونسبة عرضها لارتفاعها.
 *  الأطول أولًا حتى لا تبتلع «عنه» أوّل «عنهما». الملفات مولّدة من خط رموز الطبع:
 *  F068 عنه · F069 عنها · F06A عنهم · F06B عنهما · F06C عنهن، وﷺ = F067. */
private val HONOR: List<Quad> = listOf(
    // «عنهما» (١٣ حرفًا) لازم تتجرب قبل «عنهم» (١٢)، وإلا «عنهما» تتحوّل لميدالية «عنهم» + «ا» سايبة
    Quad("رضي الله عنهما", "رضي الله عنهما", "rdi6b", 1.2007f),
    Quad("رضي الله عنهم", "رضي الله عنهم", "rdi6a", 1.4589f),
    Quad("رضي الله عنهن", "رضي الله عنهن", "rdi6c", 1.4211f),
    Quad("رضي الله عنها", "رضي الله عنها", "rdi69", 1.1908f),
    Quad("رضي الله عنه", "رضي الله عنه", "rdi68", 1.2056f)
)
/** يشيل الحركات والتطويل من النص، وبيرجّع النص المنظّف وموضع كل حرف منه في النص الأصلي. */
private fun stripHarakat(src: String): Pair<String, IntArray> {
    val sb = StringBuilder(src.length)
    val map = IntArray(src.length)
    var n = 0
    src.forEachIndexed { i, c ->
        val d = c.code
        val mark = d in 0x0610..0x061A || d in 0x064B..0x065F || d == 0x0670 ||
            d in 0x06D6..0x06ED || d == 0x0640
        if (!mark) { sb.append(c); map[n++] = i }
    }
    return sb.toString() to map.copyOf(n)
}

private data class Quad(val first: String, val second: String, val third: String, val fourth: Float)

private fun medalBitmap(ctx: Context, path: String): android.graphics.Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (bounds.outWidth / sample > 512) sample *= 2
    ctx.assets.open(path).use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    }
}.getOrNull()

/** صف في فهرس الكتاب: عنوان يُقرأ، وسطر يوضّح مداه، ورقم الحديث الذي ينتقل إليه. */
data class IndexRow(val label: String, val sub: String, val n: Int)

/** فهرس الكتاب: قسم لكل باب بترتيب القراءة، وأبواب «بلا حديث» ليها صف برقمها السالب. */
fun buildIndexRows(pool: List<QHadith>, bookName: String): List<IndexRow> {
    val sections = ArrayList<Triple<String, String, Int>>()
    var lastKey = ""
    pool.forEach { h ->
        if (h.n == 0) return@forEach
        val key = h.k + "|" + h.b
        if (key != lastKey) {
            sections.add(Triple(h.k, h.b, h.n))
            lastKey = key
        }
    }
    return if (sections.size > 1) {
        sections.map { sec ->
            IndexRow(
                label = sec.second.ifBlank { sec.first.ifBlank { bookName } },
                sub = if (sec.third < 0) "باب بلا حديث"
                      else (if (sec.first.isNotBlank() && sec.first != sec.second) sec.first + " · " else "") + "الحديث " + num(sec.third),
                n = sec.third
            )
        }
    } else {
        pool.filter { it.n > 0 }.chunked(10).map { g ->
            IndexRow(
                label = g.first().h.take(70).trim() + (if (g.first().h.length > 70) "…" else ""),
                sub = "الحديث " + num(g.first().n) + " – " + num(g.last().n),
                n = g.first().n
            )
        }
    }
}

/** جسم فهرس الكتاب — يستخدمه الحوار والاختبار نفسه. */
@Composable
fun BookIndexList(rows: List<IndexRow>, onPick: (IndexRow) -> Unit, modifier: Modifier = Modifier) {
    val pal = LocalPal.current
    val state = rememberLazyListState()
    Box(modifier.fillMaxWidth().heightIn(min = 220.dp, max = 420.dp)) {
        LazyColumn(state = state, modifier = Modifier.fillMaxSize().padding(end = 9.dp)) {
            items(count = rows.size) { i ->
                val row = rows[i]
                Column(Modifier.fillMaxWidth().clickable { onPick(row) }.padding(vertical = 10.dp)) {
                    Text(row.label, fontSize = 14.sp, color = TextDark, maxLines = 2)
                    Text(row.sub, fontSize = 12.sp, color = SubText, modifier = Modifier.padding(top = 2.dp))
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
            }
        }
        // مسطرة تمرير: المسار كامل، والمقبض بحجم ما هو ظاهر ومكانه من أول صف ظاهر
        val info = state.layoutInfo
        val total = info.totalItemsCount
        if (total > 0) {
            val visible = info.visibleItemsInfo.size.coerceAtLeast(1)
            val first = info.visibleItemsInfo.firstOrNull()?.index ?: 0
            Canvas(Modifier.align(Alignment.CenterEnd).width(5.dp).fillMaxHeight()) {
                val frac = (visible.toFloat() / total).coerceIn(0.08f, 1f)
                val thumbH = size.height * frac
                val maxFirst = (total - visible).coerceAtLeast(1)
                val y = (size.height - thumbH) * (first.toFloat() / maxFirst).coerceIn(0f, 1f)
                drawRoundRect(color = pal.line, topLeft = Offset(0f, 0f), size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(size.width / 2f))
                drawRoundRect(color = pal.mem, topLeft = Offset(0f, y), size = Size(size.width, thumbH),
                    cornerRadius = CornerRadius(size.width / 2f))
            }
        }
    }
}

/** قارئ الكتاب: العنوان بلون، والمتن بلون مختار، والميداليتان داخل النص.
 *  الموضع الابتدائي مِلك هذه الشاشة: يُقرأ مرة عند الفتح، والقفز يعيد بناء الجسم على الموضع الجديد
 *  بدل أن يطلب من قائمة قائمة أن تمرّر نفسها. */
@Composable
fun BookReaderScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val rp = remember { ReaderPrefs(ctx) }
    val bookV = st.readerBook
    var startHadith by remember(bookV) {
        mutableStateOf(
            st.readerHadith.takeIf { it != 0 }   // السالب = بلوك «باب بلا حديث»
                ?: rp.mark(bookV).takeIf { it > 0 }
                ?: rp.lastHadith(bookV)
        )
    }
    var epoch by remember(bookV) { mutableStateOf(0) }
    // الطلب الخارجي (من الراوي أو من «آخر حفظ») يُستهلك مرة واحدة، فلا يبقى معلّقًا للفتحة القادمة.
    LaunchedEffect(Unit) { st.readerHadith = 0 }
    key(epoch) {
        ReaderBody(st, bookV, startHadith, onJump = { n -> startHadith = n; epoch = epoch + 1 }, onBack = onBack)
    }
}

@Composable
fun ReaderBody(st: AppState, bookV: Int, startHadith: Int, onJump: (Int) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val rp = remember { ReaderPrefs(ctx) }
    val bookName = RawiCatalog.nameOf(bookV)
    val allPool = remember(bookV) { QuizData.readingForBook(ctx, bookV) }
    // فلتر القراءة: نص واحد يطبّق على الكتب الثلاثة، ويبقى حتى يُمسح (شاشة «القراءة والحفظ»)
    var filterQ by remember { mutableStateOf(rp.filter) }
    val pool = remember(bookV, filterQ) {
        if (filterQ.isBlank()) allPool else SearchIndex.search(ctx, bookV, filterQ)
    }
    var fs by remember { mutableStateOf(rp.fontSize) }
    var paper by remember { mutableStateOf(rp.paper) }
    var ink by remember { mutableStateOf(rp.ink) }
    var jumpDlg by remember { mutableStateOf(false) }
    var idxDlg by remember { mutableStateOf(false) }
    var colorDlg by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val idxOf = remember(pool) { pool.mapIndexedNotNull { i, h -> if (h.n != 0) h.n to i else null }.toMap() }
    // الموضع الابتدائي: أول فهرسة للجسم تُبنى على هذا الحديث مباشرة
    val startIdx = remember(startHadith, pool) { idxOf[startHadith] ?: 0 }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startIdx)
    val indexRows = remember(pool, bookName) { buildIndexRows(pool, bookName) }
    val pageMode = st.store.unit == "page"
    val per = rp.perPage
    val pages = remember(pool, per) { pool.filter { it.n > 0 }.chunked(per) }
    var pageIdx by remember { mutableStateOf(startIdx / per.coerceAtLeast(1)) }
    var marked by remember { mutableStateOf(rp.mark(bookV)) }
    // الحديث الذي فُتح القارئ عليه يُعلَّم «هنا» في الصفحة أو في القائمة
    val focusHadith = startHadith
    DisposableEffect(Unit) {
        onDispose {
            val info = listState.layoutInfo.visibleItemsInfo
            val top = info.firstOrNull { it.offset >= 0 } ?: info.firstOrNull()
            pool.getOrNull(top?.index ?: 0)?.let { rp.setLastHadith(bookV, it.n) }
        }
    }
    if (pool.isEmpty()) {
        AppBar(bookName.ifBlank { "الكتاب" }, onBack = onBack)
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (filterQ.isNotBlank()) "لا يوجد حديث في هذا الكتاب فيه «" + filterQ + "»" else "الكتاب غير موجود",
                    fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark, textAlign = TextAlign.Center
                )
                if (filterQ.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { rp.filter = ""; filterQ = "" }) { Text("إزالة الفلتر") }
                }
            }
        }
        return
    }
    val bg = paperBg(paper, pal)
    val inkC = inkColor(ink, paper)
    val softC = if (paper == 2) Color(0xFFB9AF9E) else SubText
    AppBar(bookName, onBack = onBack, kufiTitle = true, icon = Icons.Default.MenuBook)
    Column(Modifier.fillMaxSize()) {
        // الفلتر ظاهر دايمًا ما دام شغّال، ومعه «مسح» — عشان ما يفتكرش إن الكتاب ناقص
        if (filterQ.isNotBlank()) {
            Row(Modifier.fillMaxWidth().background(pal.mem.copy(alpha = 0.14f))
                .padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Search, contentDescription = null, tint = pal.mem, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("فلتر: " + filterQ + " · " + num(pool.size) + " حديثًا", fontSize = 12.sp,
                    fontWeight = FontWeight.Bold, color = pal.mem, maxLines = 1, modifier = Modifier.weight(1f))
                TextButton(onClick = { rp.filter = ""; filterQ = "" }) { Text("مسح", fontSize = 12.sp) }
            }
        }
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth(), shadowElevation = 1.dp) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
                // شريط التحكم: كل حاجة زرار واضح، وحجم «أ» نفسه بيتغيّر مع الحجم المختار
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { fs = (fs + 1).coerceAtMost(40); rp.fontSize = fs },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(44.dp)) { Text("+", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.width(56.dp).clip(RoundedCornerShape(10.dp)).background(bg)
                        .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                        .padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        // «أ» بلون الخط المختار على لون الورق المختار: معاينة حقيقية لما سيقرأه
                        Text("أ", fontSize = fs.sp, lineHeight = (fs + 2).sp, fontWeight = FontWeight.Bold, color = inkC)
                        Text(num(fs), fontSize = 9.sp, color = softC)
                    }
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(onClick = { fs = (fs - 1).coerceAtLeast(15); rp.fontSize = fs },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(44.dp)) { Text("−", fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(onClick = { colorDlg = true }, modifier = Modifier.height(44.dp)) {
                        Icon(Icons.Default.Palette, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("الألوان", fontSize = 13.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { idxDlg = true }, modifier = Modifier.height(42.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)) {
                        Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("الفهرس", fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(onClick = { jumpDlg = true }, modifier = Modifier.height(42.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("بحث في الكتاب", fontSize = 13.sp)
                    }
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(onClick = { st.go(Scr.BookRecord) }, modifier = Modifier.height(42.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("تسجيل", fontSize = 13.sp)
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    // العلامة تتبع الوحدة: صفحة في وضع الصفحة، وحديث في وضع الحديث.
                    val markedIdx = idxOf[marked]
                    Spacer(Modifier.width(6.dp))
                    OutlinedButton(onClick = {
                        // إعادة بناء القارئ على موضع العلامة، في الوضعين، بدل تمرير قائمة قائمة.
                        if (markedIdx != null) onJump(marked)
                    }, enabled = markedIdx != null, modifier = Modifier.height(44.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp)) {
                        Icon(Icons.Default.SubdirectoryArrowLeft, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(3.dp))
                        Text("الرجوع لموضع الحفظ", fontSize = 13.sp)
                    }
                }
            }
        }
        if (pageMode) {
            val pageRows = pages.getOrNull(pageIdx).orEmpty()
            Column(Modifier.weight(1f).background(bg)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { if (pageIdx < pages.size - 1) pageIdx++ }, enabled = pageIdx < pages.size - 1,
                        modifier = Modifier.height(44.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
                        Icon(Icons.Default.KeyboardArrowRight, contentDescription = "التالي", modifier = Modifier.size(22.dp))
                        Text("التالي", fontSize = 13.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("صفحة التطبيق " + num(pageIdx + 1) + " من " + num(pages.size), fontSize = 14.sp,
                            fontWeight = FontWeight.Bold, color = pal.mem)
                        val mkIdx = idxOf[marked]
                        if (mkIdx != null && mkIdx / per == pageIdx) {
                            Text("موضعي", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    OutlinedButton(onClick = { if (pageIdx > 0) pageIdx-- }, enabled = pageIdx > 0,
                        modifier = Modifier.height(44.dp), contentPadding = PaddingValues(horizontal = 10.dp)) {
                        Text("السابق", fontSize = 13.sp)
                        Icon(Icons.Default.KeyboardArrowLeft, contentDescription = "السابق", modifier = Modifier.size(22.dp))
                    }
                }
                // صفحة التطبيق كقائمة تملك حالتها: تبدأ على الحديث المطلوب داخل الصفحة،
                // فالقفز والرجوع للموضع يظهران في الصفحة نفسها لا في صفحة أخرى فقط.
                key(pageIdx) {
                    val pageState = rememberLazyListState(
                        initialFirstVisibleItemIndex =
                            if (pageIdx == startIdx / per.coerceAtLeast(1)) pageRows.indexOfFirst { it.n == startHadith }.coerceAtLeast(0)
                            else 0
                    )
                    LazyColumn(Modifier.weight(1f).background(bg).padding(horizontal = 14.dp), state = pageState) {
                        items(count = pageRows.size) { pi ->
                            val h = pageRows[pi]
                                    if (h.n == focusHadith) {
                                Text("هنا", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White,
                                    modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(pal.mem)
                                        .padding(horizontal = 6.dp, vertical = 2.dp))
                                Spacer(Modifier.height(4.dp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("الحديث " + num(h.n), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                                Spacer(Modifier.weight(1f))
                                if (ActionsProto == 1) HadithActions(h, bookName, softC, true, h.n == marked,
                                    onMark = { rp.setMark(bookV, h.n); marked = h.n }, markColor = pal.mem)
                                if (h.n == marked) {
                                    Row(Modifier.background(pal.mem, RoundedCornerShape(20.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Bookmark, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(3.dp))
                                        Text("موضعي", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            // اسم الكتاب بقى في الشريط الكبير، فالسطر الصغير للباب فقط
                            val sub = h.b
                            if (sub.isNotBlank()) Text(sub, fontSize = 13.sp, color = softC, modifier = Modifier.padding(top = 4.dp))
                            Spacer(Modifier.height(10.dp))
                            // الرقم بيظهر في سطر العنوان فوق؛ رقم المتن هنا كان بيكرّره (العرض فقط، النص في البنك ما اتغيرش)
                            MedalMatn(text = h.m, ink = inkC, sizeSp = fs, lineSp = (fs * 2.1f).toInt(), number = null, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(16.dp))
                            // سطر «الراوي:» اتشال من القراءة (اسم الراوي مذكور في أول المتن)،
                            // والبيانات زي ما هي — «من الراوي» بيعتمد على sf.
                            if (ActionsProto == 2) {
                                Row(verticalAlignment = Alignment.CenterVertically) { HadithActions(h, bookName, softC, false, h.n == marked,
                                    onMark = { rp.setMark(bookV, h.n); marked = h.n }, markColor = pal.mem) }
                                Spacer(Modifier.height(12.dp))
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(if (paper == 2) Color(0xFF2E2822) else pal.line))
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
            LaunchedEffect(pageIdx) {
                pages.getOrNull(pageIdx)?.firstOrNull()?.let { rp.setLastHadith(bookV, it.n) }
            }
        } else {
            val curRec by remember {
                derivedStateOf {
                    val info = listState.layoutInfo.visibleItemsInfo
                    val top = info.firstOrNull { it.offset >= 0 } ?: info.firstOrNull()
                    pool.getOrNull(top?.index ?: 0)
                }
            }
            BabBar(curRec?.k ?: "", inkC, pal, paper)
            LazyColumn(Modifier.weight(1f).background(bg), state = listState) {
                items(count = pool.size) { i ->
                    val h = pool[i]
                    if (h.n <= 0) {
                        // باب بلا حديث: عنوان الباب ونصه فقط، بلا رقم حديث وبلا أزرار مشاركة أو نسخ.
                        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                            if (h.b.isNotBlank()) Text(h.b, fontSize = BAB_SP.sp, fontWeight = FontWeight.Medium,
                                color = BabInk, modifier = Modifier.padding(top = 2.dp))
                            Spacer(Modifier.height(8.dp))
                            MedalMatn(text = h.m, ink = inkC, sizeSp = fs, lineSp = (fs * 2.1f).toInt(),
                                number = null, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(12.dp))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(if (paper == 2) Color(0xFF2E2822) else pal.line))
                        }
                        return@items
                    }
                    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
                        if (h.n == focusHadith) {
                            Text("هنا", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White,
                                modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(pal.mem)
                                    .padding(horizontal = 6.dp, vertical = 2.dp))
                            Spacer(Modifier.height(4.dp))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("الحديث " + num(h.n), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                            Spacer(Modifier.weight(1f))
                            if (ActionsProto == 1) HadithActions(h, bookName, softC, true, h.n == marked,
                                onMark = { rp.setMark(bookV, h.n); marked = h.n }, markColor = pal.mem)
                            if (h.n == marked) {
                                Row(Modifier.background(pal.mem, RoundedCornerShape(20.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Bookmark, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(3.dp))
                                    Text("موضعي", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        // سطر الباب: بلون ميدالية ﷺ (BabInk = 0xFF8B1A1A) ومقاس ١٦sp
                        if (h.b.isNotBlank()) {
                            Text(h.b, fontSize = BAB_SP.sp, fontWeight = FontWeight.Medium, color = BabInk,
                                maxLines = 1, modifier = Modifier.padding(top = 5.dp))
                        }
                        Spacer(Modifier.height(10.dp))
                        // الرقم في سطر العنوان فوق؛ من غير تكرار قبل المتن (العرض فقط)
                        MedalMatn(text = h.m, ink = inkC, sizeSp = fs, lineSp = (fs * 2.1f).toInt(), number = null, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(16.dp))
                        // سطر «الراوي:» اتشال من القراءة؛ البيانات و«من الراوي» ما اتلمسوش.
                        if (ActionsProto == 2) {
                            Row(verticalAlignment = Alignment.CenterVertically) { HadithActions(h, bookName, softC, false, h.n == marked,
                                    onMark = { rp.setMark(bookV, h.n); marked = h.n }, markColor = pal.mem) }
                            Spacer(Modifier.height(12.dp))
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(if (paper == 2) Color(0xFF2E2822) else pal.line))
                    }
                }
                item { Spacer(Modifier.height(40.dp)) }
            }
        }
    }

    if (idxDlg) {
        AlertDialog(
            onDismissRequest = { idxDlg = false },
            title = { Text("فهرس الكتاب · " + num(indexRows.size)) },
            text = {
                if (indexRows.isEmpty()) {
                    Text("لا يوجد فهرس لهذا الكتاب", fontSize = 14.sp, color = SubText)
                } else {
                    BookIndexList(indexRows, onPick = { row ->
                        idxDlg = false
                        onJump(row.n)
                    })
                }
            },
            confirmButton = { TextButton(onClick = { idxDlg = false }) { Text("إغلاق") } }
        )
    }
    if (colorDlg) {
        AlertDialog(
            onDismissRequest = { colorDlg = false },
            title = { Text("لون المتن والورق") },
            text = {
                Column {
                    Text("لون المتن", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SubText)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (k in 0..3) {
                            val c = inkColor(k, paper)
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(c)
                                    .border(if (k == ink) 3.dp else 1.dp, if (k == ink) pal.mem else pal.line, CircleShape)
                                    .clickable { ink = k; rp.ink = k }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("المختار: " + inkLabel(ink), fontSize = 12.sp, color = SubText)
                    Spacer(Modifier.height(14.dp))
                    Text("لون الورق", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = SubText)
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (k in 0..2) {
                            val c = paperBg(k, pal)
                            Box(
                                Modifier.size(34.dp).clip(CircleShape).background(c)
                                    .border(if (k == paper) 3.dp else 1.dp, if (k == paper) pal.mem else pal.line, CircleShape)
                                    .clickable { paper = k; rp.paper = k }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("المختار: " + paperLabel(paper), fontSize = 12.sp, color = SubText)
                }
            },
            confirmButton = { TextButton(onClick = { colorDlg = false }) { Text("تم") } }
        )
    }
    if (jumpDlg) {
        var txt by remember { mutableStateOf("") }
        val q = txt.trim()
        val results = remember(q, pool) {
            when {
                q.isEmpty() -> emptyList()
                q.all { it.isDigit() } -> pool.filter { it.n > 0 && it.n.toString().startsWith(q) }.take(60)
                else -> pool.filter {
                    it.n > 0 && normAr(it.m + "\u0001" + it.h + "\u0001" + it.k + "\u0001" + it.b + "\u0001" + it.s + "\u0001" + it.sf)
                        .contains(normAr(q))
                }.take(60)
            }
        }
        AlertDialog(
            onDismissRequest = { jumpDlg = false },
            title = { Text("بحث في الكتاب") },
            text = {
                Column {
                    OutlinedTextField(value = txt, onValueChange = { txt = it }, singleLine = true,
                        label = { Text("رقم الحديث أو كلمة في الحديث") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    if (q.isNotEmpty()) {
                        Text(if (results.isEmpty()) "لا توجد نتائج" else num(results.size) + " نتيجة",
                            fontSize = 12.sp, color = if (results.isEmpty()) pal.miss else SubText)
                    }
                    LazyColumn(Modifier.heightIn(max = 330.dp)) {
                        items(count = results.size) { i ->
                            val h = results[i]
                            Column(Modifier.fillMaxWidth().clickable { jumpDlg = false; onJump(h.n) }.padding(vertical = 8.dp)) {
                                Text("الحديث " + num(h.n) + (if (h.b.isNotBlank()) " · " + h.b else ""),
                                    fontSize = 13.sp, fontWeight = FontWeight.Bold, color = pal.mem, maxLines = 1)
                                Text(h.m.trim().take(90) + (if (h.m.length > 90) "…" else ""),
                                    fontSize = 12.sp, color = softC, maxLines = 2)
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { jumpDlg = false }) { Text("إغلاق") } }
        )
    }
}

@Composable
fun ReadPickScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val rp = remember { ReaderPrefs(ctx) }
    AppBar("القراءة والحفظ", onBack = onBack, kufiTitle = true, icon = Icons.Default.MenuBook)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp, vertical = 8.dp)) {
        // فلتر واحد على الكتب الثلاثة: اسم راوٍ أو كلمة، ويبقى مطبّقًا حتى يُمسح
        var q by remember { mutableStateOf(rp.filter) }
        OutlinedTextField(
            value = q,
            onValueChange = { q = it; rp.filter = it },
            singleLine = true,
            label = { Text("فلتر الكتب الثلاثة: اسم راوٍ أو كلمة") },
            trailingIcon = {
                if (q.isNotEmpty()) TextButton(onClick = { q = ""; rp.filter = "" }) { Text("مسح", fontSize = 12.sp) }
            },
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
        )
        Text(
            if (q.isBlank()) "اختَر كتابًا لتقرأه. آخر موضع وصلت إليه محفوظ لكل كتاب على حدة."
            else "الفلتر مُفعَّل: سيُفتح كل كتاب على الأحاديث التي فيها «" + q + "» فقط. أزله للعودة إلى الكتاب كاملًا.",
            fontSize = 13.sp, color = if (q.isBlank()) SubText else pal.mem, lineHeight = 19.sp,
            modifier = Modifier.padding(bottom = 6.dp))
        val unit = st.store.unit
        val bdata = remember(st.tick) { st.store.bookSnapshot() }
        val today = remember { dayStart(System.currentTimeMillis()) }
        RawiCatalog.books.forEach { bk ->
            val count = remember(bk.v) { QuizData.readingForBook(ctx, bk.v).count { it.n > 0 } }
            val match = remember(bk.v, q) { if (q.isBlank()) count else SearchIndex.count(ctx, bk.v, q) }
            val last = remember(bk.v) { rp.lastHadith(bk.v) }
            // نفس شريط شاشة التسجيل والثلاثة أعداد، حتى يقرأ حالته من المكانين بالشكل نفسه
            val rows = remember(bk.v, unit, st.tick) { bookRows(QuizData.readingForBook(ctx, bk.v), bk.v, unit, rp.perPage, bdata, today) }
            val g = rows.count { it.rec != null && !it.rec.overdue(today) }
            val r = rows.count { it.rec != null && it.rec.overdue(today) }
            val n = rows.count { it.rec == null }
            Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable { st.readerBook = bk.v; st.readerHadith = 0; st.go(Scr.BookRead) }) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 13.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(bk.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                            Text(
                                if (q.isBlank()) num(count) + " حديثًا" + (if (last > 0) " · آخر موضع: الحديث " + num(last) else "")
                                else if (match == 0) "لا توجد نتائج للفلتر في هذا الكتاب"
                                else num(match) + " نتيجة للفلتر من " + num(count) + " حديثًا",
                                fontSize = 12.sp, color = if (q.isNotBlank() && match == 0) pal.miss else SubText,
                                modifier = Modifier.padding(top = 2.dp))
                        }
                        Icon(Icons.Default.MenuBook, contentDescription = null, tint = pal.mem, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.height(8.dp))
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
        // ملفات المستورد ومجلداته جزء من مكتبة القراءة والحفظ، مش في «مجلداتي» بس
        val myBooks = remember(st.tick) { Books.list(ctx) }
        if (myBooks.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            SectionHeader("مجلداتك وملفاتك")
            myBooks.forEach { b ->
                Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable {
                        st.vol = b.id
                        if (b.hasFile) { st.jumpPage = 1; st.go(Scr.BookViewer) } else st.go(Scr.BookPages)
                    }) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(b.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                            Text(num(b.pages) + " صفحة · " + Books.kindLabel(b.kind), fontSize = 12.sp, color = SubText,
                                modifier = Modifier.padding(top = 2.dp))
                        }
                        if (b.hasFile) {
                            TextButton(onClick = { st.vol = b.id; st.jumpPage = 1; st.go(Scr.BookViewer) }) {
                                Text("اقرأ", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        TextButton(onClick = { st.vol = b.id; st.go(Scr.BookPages) }) {
                            Text("تسجيل", fontSize = 14.sp, color = SubText)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
fun BookOpenCard(bookV: Int, name: String, onClick: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val rp = remember { ReaderPrefs(ctx) }
    val count = remember(bookV) { QuizData.readingForBook(ctx, bookV).count { it.n > 0 } }
    val last = remember(bookV) { rp.lastHadith(bookV) }
    Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                Text(
                    num(count) + " حديثًا" + (if (last > 0) " · آخر موضع: الحديث " + num(last) else ""),
                    fontSize = 12.sp, color = SubText, modifier = Modifier.padding(top = 2.dp)
                )
            }
            Icon(Icons.Default.MenuBook, contentDescription = null, tint = pal.mem, modifier = Modifier.size(22.dp))
        }
    }
}
