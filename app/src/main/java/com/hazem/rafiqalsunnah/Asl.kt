package com.hazem.rafiqalsunnah

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import java.io.File

/** كلمة في سطر من صفحة الطبع: نصّها، صندوقها بالبكسل على صفحة الطبع، لونها، وهل هي ميدالية. */
data class AslWord(
    val t: String,
    val x0: Int,
    val x1: Int,
    val c: String,
    val med: String?,
    val dash: Boolean,
    val mb: IntArray? = null
)

data class AslLine(
    val base: Int,
    val x0: Int,
    val x1: Int,
    val size: Int,
    val gap: Int,
    val vs: Float,
    val words: List<AslWord>
)

data class AslPage(
    val vol: Int,
    val page: Int,
    val w: Int,
    val h: Int,
    val lines: List<AslLine>,
    val orn: List<IntArray>,
    val numCx: Int,
    val numBase: Int,
    val numSize: Int
)

/** وضع القراءة الأصلي: يرسم صفحة الطبع من ملف التخطيط (sidecar) بدل صورة الـPDF. */
object Asl {

    private val cache = HashMap<String, AslPage?>()

    private fun path(vol: Int, page: Int) = "asl/v%02d/p%03d.json".format(vol, page)

    fun load(ctx: Context, vol: Int, page: Int): AslPage? {
        val key = "$vol/$page"
        if (cache.containsKey(key)) return cache[key]
        val parsed = runCatching {
            val txt = ctx.assets.open(path(vol, page)).bufferedReader().use { it.readText() }
            val o = JSONObject(txt)
            val g = o.getJSONObject("geom")
            val lines = ArrayList<AslLine>()
            val la = o.getJSONArray("lines")
            for (i in 0 until la.length()) {
                val lo = la.getJSONObject(i)
                val ws = ArrayList<AslWord>()
                val wa = lo.getJSONArray("words")
                for (j in 0 until wa.length()) {
                    val wo = wa.getJSONObject(j)
                    ws.add(
                        AslWord(
                            t = wo.getString("t"),
                            x0 = wo.getInt("x0"),
                            x1 = wo.getInt("x1"),
                            c = wo.optString("c", "k"),
                            med = if (wo.isNull("med")) null else wo.getString("med"),
                            dash = wo.optBoolean("dash", false),
                            mb = if (wo.has("mb")) {
                                val a = wo.getJSONArray("mb")
                                intArrayOf(a.getInt(0), a.getInt(1), a.getInt(2), a.getInt(3))
                            } else null
                        )
                    )
                }
                lines.add(
                    AslLine(
                        base = lo.getInt("base"),
                        x0 = lo.getInt("x0"),
                        x1 = lo.getInt("x1"),
                        size = lo.getInt("size"),
                        gap = lo.optInt("gap", 10),
                        vs = lo.optDouble("vs", 1.0).toFloat(),
                        words = ws
                    )
                )
            }
            val orn = ArrayList<IntArray>()
            val oa = o.optJSONArray("orn")
            if (oa != null) for (i in 0 until oa.length()) {
                val b = oa.getJSONArray(i)
                orn.add(intArrayOf(b.getInt(0), b.getInt(1), b.getInt(2), b.getInt(3)))
            }
            val nu = o.optJSONObject("num")
            AslPage(
                vol = o.getInt("vol"),
                page = o.getInt("page"),
                w = g.getInt("w"),
                h = g.getInt("h"),
                lines = lines,
                orn = orn,
                numCx = nu?.optInt("cx", g.getInt("w") / 2) ?: (g.getInt("w") / 2),
                numBase = nu?.optInt("base", g.getInt("h") - 30) ?: (g.getInt("h") - 30),
                numSize = nu?.optInt("size", 37) ?: 37
            )
        }.getOrNull()
        cache[key] = parsed
        return parsed
    }

    fun has(ctx: Context, vol: Int, page: Int): Boolean = load(ctx, vol, page) != null

    /** أسماء الصفحات المتوفرة للمجلد، لتقرير إن كان الوضع الأصلي جاهزًا */
    fun pages(ctx: Context, vol: Int): List<Int> = runCatching {
        ctx.assets.list("asl/v%02d".format(vol))?.mapNotNull { n ->
            n.removeSuffix(".json").removePrefix("p").toIntOrNull()
        }?.sorted() ?: emptyList()
    }.getOrDefault(emptyList())

    fun fontFamily(ctx: Context): FontFamily? = runCatching {
        FontFamily(Font("fonts/NotoNaskhArabic-Regular.ttf", ctx.assets))
    }.getOrNull()

    /** خط رموز الطبع (KFGQPC Arabic Symbols 01): أجهزة التبجيل رسمًا لا حرفًا عاديًّا. */
    fun symbolFamily(ctx: Context): FontFamily? = runCatching {
        FontFamily(Font("fonts/Symbols1.otf", ctx.assets))
    }.getOrNull()

    fun medallion(ctx: Context, kind: String): ImageBitmap? = runCatching {
        val f = "asl/asl_${if (kind == "saw") "saw" else "rdi"}.png"
        android.graphics.BitmapFactory.decodeStream(ctx.assets.open(f)).asImageBitmap()
    }.getOrNull()
}

/** رمز صيغة التبجيل من نص الكلمة نفسها: F068 عنه · F069 عنها · F06A عنهم · F06B عنهما · F06C عنهن.
 *  قبل كده كانت كل الميداليات F068، فمكان «عنهما» في المطبوع كان يظهر «عنه». */
private fun rdiGlyph(t: String): String {
    val n = t.replace(Regex("[\u0610-\u061a\u064b-\u065f\u0670\u06d6-\u06ed\u0640]"), "")
    return when {
        n.contains("عنهن") -> "\uF06C"
        n.contains("عنهما") -> "\uF06B"
        n.contains("عنهم") -> "\uF06A"
        n.contains("عنها") -> "\uF069"
        else -> "\uF068"
    }
}

private val InkBlack = Color(0xFF121212)
private val InkRed = Color(0xFFAD2121)
private val InkGreen = Color(0xFF317631)
private val Paper = Color(0xFFFCFAF6)

private fun inkOf(c: String): Color = when (c) {
    "r" -> InkRed
    "g" -> InkGreen
    else -> InkBlack
}

/**
 * صفحة الطبع كما هي: كل كلمة في صندوقها، بحجم السطر المطبوع، والميداليات من أصول الطبع.
 * العرض يُقاس بعرض الصفحة المطبوعة (geom.w) ويتحجّم مع عرض الشاشة.
 */
@Composable
fun AslPageView(pg: AslPage, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val ff = remember(ctx) { Asl.fontFamily(ctx) }
    val sym = remember(ctx) { Asl.symbolFamily(ctx) }
    val saw = remember(ctx) { Asl.medallion(ctx, "saw") }
    val rdi = remember(ctx) { Asl.medallion(ctx, "rdi") }
    val measurer = rememberTextMeasurer(cacheSize = 512)
    Canvas(modifier.fillMaxWidth().aspectRatio(pg.w.toFloat() / pg.h.toFloat())) {
        val s = size.width / pg.w.toFloat()
        drawRect(Paper)
        for (line in pg.lines) {
            val base = line.base * s
            for (w in line.words) {
                val bx0 = w.x0 * s
                val bx1 = w.x1 * s
                if (w.med == "saw" || (w.med == "rdi" && sym != null)) {
                    // ﷺ = U+FDFA: حرف في الخط لا صورة. يُرسم نصًّا داخل صندوق حبر الطبع نفسه،
                    // بتكبير واحد موحّد (لا تشويه للنسبة).
                    val m = w.mb
                    val left = (m?.get(0)?.toFloat() ?: w.x0.toFloat()) * s
                    val top = (m?.get(1)?.toFloat() ?: (line.base - (w.x1 - w.x0) * 1.06f)) * s
                    val right = (m?.get(2)?.toFloat() ?: w.x1.toFloat()) * s
                    val bottom = (m?.get(3)?.toFloat() ?: (line.base + 4f)) * s
                    val boxW = (right - left).coerceAtLeast(1f)
                    val boxH = (bottom - top).coerceAtLeast(1f)
                    // U+F067 لـﷺ وU+F068 لـ«رضي الله عنه» من خط رموز الطبع؛
                    // وإن لم يُحمَّل الخط رجع ﷺ إلى U+FDFA من Noto، و«رضي الله عنه» إلى قصاصة الطبع
                    val lig = when {
                        sym == null -> "\uFDFA"
                        w.med == "rdi" -> rdiGlyph(w.t)
                        else -> "\uF067"
                    }
                    val ligFont = if (sym != null) sym else ff
                    val st = TextStyle(fontFamily = ligFont, fontSize = 100.sp, color = inkOf(w.c))
                    val r = measurer.measure(AnnotatedString(lig), st, maxLines = 1, softWrap = false)
                    val gw = r.size.width.toFloat(); val gh = r.size.height.toFloat()
                    if (gw > 0f && gh > 0f) {
                        val k = minOf(boxW / gw, boxH / gh)
                        // توسيط داخل صندوق الطبع: الحرف أضيق من الصندوق حين يكون فيه إطار
                        val dx = left + (boxW - gw * k) / 2f
                        val dy = top + (boxH - gh * k) / 2f
                        withTransform({
                            translate(left = dx, top = dy)
                            scale(k, k, pivot = Offset.Zero)
                        }) {
                            drawText(r, topLeft = Offset(0f, 0f))
                        }
                    }
                    continue
                }
                if (w.med != null) {
                    val img = rdi
                    if (img != null) {
                        // الميدالية في صندوق حبرها المطبوع نفسه، فلا تتحرك كلمة على السطر
                        val m = w.mb
                        val left = (m?.get(0)?.toFloat() ?: w.x0.toFloat()) * s
                        val top = (m?.get(1)?.toFloat() ?: (line.base - (w.x1 - w.x0) * 1.06f)) * s
                        val right = (m?.get(2)?.toFloat() ?: w.x1.toFloat()) * s
                        val bottom = (m?.get(3)?.toFloat() ?: (line.base + 4f)) * s
                        drawImage(
                            image = img,
                            dstOffset = IntOffset(left.toInt(), top.toInt()),
                            dstSize = IntSize(
                                (right - left).toInt().coerceAtLeast(1),
                                (bottom - top).toInt().coerceAtLeast(1)
                            )
                        )
                    }
                    continue
                }
                if (w.t.isBlank()) continue
                val draw = w.t
                if (draw.isBlank()) continue
                val style = TextStyle(fontFamily = ff, fontSize = (line.size * s).toSp(), color = inkOf(w.c))
                val res = measurer.measure(AnnotatedString(draw), style, maxLines = 1, softWrap = false)
                val tw = res.size.width.toFloat()
                if (tw <= 0f) continue
                val sx = ((bx1 - bx0) / tw)
                // رسمة واحدة فقط: لا حدّ ولا ظلّ ولا طبقة ثانية فوق الحرف
                withTransform({
                    translate(left = bx1 - tw, top = 0f)
                    scale(sx, line.vs, pivot = Offset(tw, base))
                }) {
                    drawText(res, topLeft = Offset(0f, base - res.firstBaseline))
                }
            }
        }
        // رقم الصفحة كما في الطبع: أرقام عربية بين شرطتين
        val numTxt = pg.page.toString().map { ch -> "٠١٢٣٤٥٦٧٨٩"[ch - '0'] }.joinToString("")
        val nStyle = TextStyle(fontFamily = ff, fontSize = (pg.numSize * s).toSp(), color = InkBlack)
        val nres = measurer.measure(AnnotatedString(numTxt), nStyle, maxLines = 1, softWrap = false)
        val nw = nres.size.width.toFloat()
        val nBase = pg.numBase * s
        val cx = pg.numCx * s
        drawText(nres, topLeft = Offset(cx - nw / 2f, nBase - nres.firstBaseline))
        val barH = (pg.numSize * 0.16f * s).coerceAtLeast(1.5f)
        val barY = nBase - barH - pg.numSize * 0.22f * s
        val gapPx = 6f * s
        val barW = (pg.numSize * 0.46f) * s
        drawRect(InkBlack, topLeft = Offset(cx + nw / 2f + gapPx, barY), size = androidx.compose.ui.geometry.Size(barW, barH))
        drawRect(InkBlack, topLeft = Offset(cx - nw / 2f - gapPx - barW, barY), size = androidx.compose.ui.geometry.Size(barW, barH))
    }
}
