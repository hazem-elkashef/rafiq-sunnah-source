package com.hazem.rafiqalsunnah

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.util.zip.ZipInputStream

/**
 * كتب المستخدم: كل ملف بيضيفه هو بنفسه ويسمّيه بيبقى «كتاب» له معرّف وصفحات،
 * والتطبيق بيتعامل معاه زي ما كان بيتعامل مع المجلد: صفحة صفحة، حفظ ومراجعة.
 */
data class Book(val id: Int, val name: String, val kind: String, val pages: Int, val added: Long)

/** عنصر على رفّ المستخدم: كتاب من عنده، أو مجلد من مجلدات الشيخ لما المفتاح يتفتح. */
data class ShelfItem(val id: Int, val name: String, val pages: Int, val kind: String)

object Books {

    /** معرّفات الكتب تبدأ من هنا، عشان ما تتعارضش أبدًا مع أرقام المجلدات ١-١٢. */
    const val BASE = 1000

    private const val PREFS = "rafiq_books"
    private const val KEY = "books"
    private const val LINES = "word_lines"
    private const val PAGEBREAK = "\u0000PB"

    fun isBookId(id: Int) = id >= BASE

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** عدد السطور في الصفحة لملفات الوورد اللي مالهاش فواصل صفحات. */
    fun linesPerPage(ctx: Context): Int = prefs(ctx).getInt(LINES, 25).coerceIn(5, 200)
    fun setLinesPerPage(ctx: Context, n: Int) { prefs(ctx).edit().putInt(LINES, n.coerceIn(5, 200)).apply() }

    fun dir(ctx: Context) = File(ctx.filesDir, "books").apply { mkdirs() }

    fun extFor(kind: String) = when (kind) { "pdf" -> "pdf"; "img" -> "img"; else -> "docx" }

    fun file(ctx: Context, b: Book) = File(dir(ctx), "${b.id}.${extFor(b.kind)}")

    fun fileFor(ctx: Context, id: Int): File? = list(ctx).firstOrNull { it.id == id }?.let { file(ctx, it) }

    fun list(ctx: Context): List<Book> {
        val raw = prefs(ctx).getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Book>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(Book(o.optInt("id"), o.optString("name"), o.optString("kind"), o.optInt("pages"), o.optLong("added")))
        }
        return out
    }

    private fun save(ctx: Context, books: List<Book>) {
        val arr = JSONArray()
        books.forEach { b ->
            arr.put(JSONObject().put("id", b.id).put("name", b.name).put("kind", b.kind).put("pages", b.pages).put("added", b.added))
        }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
    }

    fun nextId(ctx: Context) = ((list(ctx).maxOfOrNull { it.id } ?: BASE) + 1)

    /** بيضيف ملف المستخدم بعد ما ينسخه وبيحسب صفحاته. بيرجع null لو الملف مقروءش. */
    fun add(ctx: Context, uri: Uri, name: String): Book? {
        val resolver = ctx.contentResolver
        val mime = runCatching { resolver.getType(uri) }.getOrNull() ?: ""
        val kind = when {
            mime.contains("pdf") -> "pdf"
            mime.startsWith("image/") -> "img"
            else -> "docx"
        }
        val id = nextId(ctx)
        val tmp = File(dir(ctx), "$id.${extFor(kind)}")
        val copied = runCatching {
            resolver.openInputStream(uri)?.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
        }.getOrNull()
        if (copied == null || tmp.length() <= 0L) { runCatching { tmp.delete() }; return null }
        val pages = when (kind) {
            "pdf" -> pdfPages(tmp)
            "img" -> 1
            else -> docxPages(ctx, tmp)
        }
        if (pages <= 0) { runCatching { tmp.delete() }; return null }
        val b = Book(id, name.trim().ifBlank { "كتاب" }, kind, pages, System.currentTimeMillis())
        save(ctx, list(ctx) + b)
        return b
    }

    fun remove(ctx: Context, id: Int) {
        val b = list(ctx).firstOrNull { it.id == id } ?: return
        runCatching { file(ctx, b).delete() }
        save(ctx, list(ctx).filterNot { it.id == id })
    }

    /** رفّ المستخدم: كتبه، والمجلدات كمان لو مفتاح المجلدات مفتوح. */
    fun shelf(ctx: Context): List<ShelfItem> {
        val out = ArrayList<ShelfItem>()
        if (Features.VOLUMES) Seed.volumes.forEach { out.add(ShelfItem(it.num, it.title, it.pages, "vol")) }
        list(ctx).forEach { out.add(ShelfItem(it.id, it.name, it.pages, it.kind)) }
        return out
    }

    fun nameOf(ctx: Context, id: Int): String =
        list(ctx).firstOrNull { it.id == id }?.name
            ?: if (Features.VOLUMES && id in 1..12) Seed.volume(id).title else "كتاب"

    fun totalPages(ctx: Context): Int = shelf(ctx).sumOf { it.pages }

    fun kindLabel(kind: String) = when (kind) { "pdf" -> "PDF"; "img" -> "صورة"; "vol" -> "مجلد"; else -> "وورد" }

    // ---------- PDF ----------
    fun pdfPages(f: File): Int = runCatching {
        ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { p ->
            PdfRenderer(p).use { it.pageCount }
        }
    }.getOrDefault(0)

    // ---------- Word ----------
    fun docxPages(ctx: Context, f: File): Int = docxPagesText(f, linesPerPage(ctx)).size

    /** نص الوورد مقسّم صفحات: فواصل الصفحات لو موجودة، وإلا عدد سطور ثابت. */
    fun docxPagesText(f: File, perPage: Int): List<List<String>> {
        val paras = docxParagraphs(f)
        val pages = ArrayList<List<String>>()
        var cur = ArrayList<String>()
        paras.forEach { p ->
            if (p == PAGEBREAK) {
                if (cur.isNotEmpty()) { pages.add(cur); cur = ArrayList() }
            } else {
                cur.add(p)
                if (cur.size >= perPage) { pages.add(cur); cur = ArrayList() }
            }
        }
        if (cur.isNotEmpty()) pages.add(cur)
        if (pages.isEmpty()) pages.add(listOf(""))
        return pages
    }

    private fun docxParagraphs(f: File): List<String> {
        val xml = runCatching {
            ZipInputStream(FileInputStream(f)).use { z ->
                var e = z.nextEntry
                while (e != null) {
                    if (e.name == "word/document.xml") return@use z.readBytes().toString(Charsets.UTF_8)
                    e = z.nextEntry
                }
                ""
            }
        }.getOrDefault("")
        if (xml.isBlank()) return emptyList()
        val out = ArrayList<String>()
        xml.split("</w:p>").forEach { chunk ->
            val sb = StringBuilder()
            var i = 0
            while (true) {
                val s = chunk.indexOf("<w:t", i)
                if (s < 0) break
                val gt = chunk.indexOf('>', s)
                if (gt < 0) break
                val end = chunk.indexOf("</w:t>", gt)
                if (end < 0) break
                sb.append(unescape(chunk.substring(gt + 1, end)))
                i = end + 6
            }
            val brk = chunk.contains("w:type=\"page\"") || chunk.contains("<w:lastRenderedPageBreak")
            when {
                brk && sb.isNotEmpty() -> { out.add(sb.toString()); out.add(PAGEBREAK) }
                brk -> out.add(PAGEBREAK)
                sb.isNotBlank() -> out.add(sb.toString())
            }
        }
        return out
    }

    private fun unescape(s: String) = s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&apos;", "'")
}
