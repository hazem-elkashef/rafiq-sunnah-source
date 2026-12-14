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
 * مجلد المستخدم: اسم من اختياره وعدد صفحات، والملف اختياري.
 * التتبع بيقوم على عدد الصفحات لوحده، فالمستخدم يقدر يضيف أي كتاب
 * (الأربعون النووية، جزء من عنده، أي حاجة) من غير ما يرفع ملف.
 * لو رفع ملف، بيقدر يفتحه ويقرأه جوه التطبيق.
 */
data class Book(val id: Int, val name: String, val pages: Int, val kind: String, val added: Long) {
    val hasFile: Boolean get() = kind != "none"
}

/** عنصر على رفّ المستخدم: مجلد من مجلدات الشيخ، أو مجلد من عند المستخدم. */
data class ShelfItem(val id: Int, val name: String, val pages: Int, val kind: String)

/** نتيجة استيراد ملف من الجهاز. */
sealed class FileImport {
    data class Ok(val book: Book) : FileImport()
    data class Bad(val why: String) : FileImport()
}

object Books {

    /** معرّفات مجلدات المستخدم تبدأ من هنا، عشان ما تتعارضش مع أرقام مجلدات الشيخ ١-١٢. */
    const val BASE = 1000
    const val NO_FILE = "none"

    private const val PREFS = "rafiq_books"
    private const val KEY = "books"
    private const val LINES = "word_lines"

    fun isBookId(id: Int) = id >= BASE

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** عدد السطور في الصفحة لملفات الوورد اللي مالهاش فواصل صفحات. */
    fun linesPerPage(ctx: Context): Int = prefs(ctx).getInt(LINES, 25).coerceIn(5, 200)
    fun setLinesPerPage(ctx: Context, n: Int) { prefs(ctx).edit().putInt(LINES, n.coerceIn(5, 200)).apply() }

    fun dir(ctx: Context) = File(ctx.filesDir, "books").apply { mkdirs() }

    fun extFor(kind: String) = when (kind) { "pdf" -> "pdf"; "img" -> "img"; "docx" -> "docx"; else -> "dat" }

    fun file(ctx: Context, b: Book): File = File(dir(ctx), "${b.id}.${extFor(b.kind)}")

    fun fileFor(ctx: Context, id: Int): File? = list(ctx).firstOrNull { it.id == id && it.hasFile }?.let { file(ctx, it) }

    fun list(ctx: Context): List<Book> {
        val raw = prefs(ctx).getString(KEY, "[]") ?: "[]"
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val out = ArrayList<Book>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(Book(o.optInt("id"), o.optString("name"), o.optInt("pages"),
                o.optString("kind", NO_FILE), o.optLong("added")))
        }
        return out
    }

    private fun save(ctx: Context, books: List<Book>) {
        val arr = JSONArray()
        books.forEach { b ->
            arr.put(JSONObject().put("id", b.id).put("name", b.name).put("pages", b.pages)
                .put("kind", b.kind).put("added", b.added))
        }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
    }

    fun nextId(ctx: Context) = ((list(ctx).maxOfOrNull { it.id } ?: BASE) + 1)

    /**
     * بيضيف مجلد للمستخدم: الاسم وعدد الصفحات مطلوبين، والملف اختياري.
     * بيرجع null لو الاسم فاضي أو عدد الصفحات مش صالح.
     */
    fun add(ctx: Context, name: String, pages: Int, uri: Uri?, kindHint: String? = null): Book? {
        val nm = name.trim()
        if (nm.isBlank() || pages <= 0) return null
        val id = nextId(ctx)
        var kind = NO_FILE
        if (uri != null) {
            kind = kindHint ?: kindOf(ctx, uri)
            if (kind == NO_FILE) return null
            val dst = File(dir(ctx), "$id.${extFor(kind)}")
            val ok = runCatching {
                ctx.contentResolver.openInputStream(uri)?.use { i -> dst.outputStream().use { o -> i.copyTo(o) } }
            }.getOrNull()
            if (ok == null || dst.length() <= 0L) { runCatching { dst.delete() }; kind = NO_FILE }
        }
        val b = Book(id, nm, pages, kind, System.currentTimeMillis())
        save(ctx, list(ctx) + b)
        return b
    }

    /** عدد الصفحات المقترح من الملف نفسه (PDF: صفحاته، صورة: صفحة واحدة، وورد: تقدير بالسطور). */
    fun suggestedPages(ctx: Context, uri: Uri): Int = pagesOf(ctx, uri, kindOf(ctx, uri))

    /** اسم الملف زي ما بيتعرض في منتقي الملفات. */
    fun displayName(ctx: Context, uri: Uri): String = runCatching {
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) c.getString(i) else null
        }
    }.getOrNull() ?: ""

    /** نوع الملف من الـMIME أو من امتداد الاسم لو الـMIME ضايع. NO_FILE = نوع مش مدعوم. */
    fun kindOf(ctx: Context, uri: Uri): String {
        val mime = (runCatching { ctx.contentResolver.getType(uri) }.getOrNull() ?: "").lowercase()
        val nm = displayName(ctx, uri).lowercase()
        return when {
            mime.contains("pdf") || nm.endsWith(".pdf") -> "pdf"
            mime.startsWith("image/") || nm.endsWith(".jpg") || nm.endsWith(".jpeg") ||
                nm.endsWith(".png") || nm.endsWith(".webp") || nm.endsWith(".bmp") ||
                nm.endsWith(".heic") || nm.endsWith(".heif") || nm.endsWith(".gif") -> "img"
            mime.contains("wordprocessingml") || nm.endsWith(".docx") -> "docx"
            else -> NO_FILE
        }
    }

    /** عدد صفحات الملف بنوعه المعروف. */
    fun pagesOf(ctx: Context, uri: Uri, kind: String): Int {
        val tmp = File(dir(ctx), "probe." + extFor(kind))
        runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
        }
        val n = when (kind) {
            "pdf" -> pdfPages(tmp)
            "img" -> 1
            else -> docxPages(ctx, tmp)
        }
        runCatching { tmp.delete() }
        return n.coerceAtLeast(0)
    }

    /**
     * استيراد ملف من أي مكان على الجهاز: النوع والاسم وعدد الصفحات بيتحددوا من الملف نفسه،
     * والملف بيتنسخ جوه التطبيق فيبقى مقروء من غير إنترنت ومن غير صلاحيات.
     */
    fun importFile(ctx: Context, uri: Uri): FileImport {
        val kind = kindOf(ctx, uri)
        if (kind == NO_FILE) {
            return FileImport.Bad("النوع ده مش مدعوم. المسموح: PDF، وورد (docx)، صور.")
        }
        val pages = pagesOf(ctx, uri, kind).coerceAtLeast(1)
        val nm = displayName(ctx, uri).substringBeforeLast('.').trim().ifBlank { "ملف" }
        val b = add(ctx, nm, pages, uri, kind)
            ?: return FileImport.Bad("مش عارف أقرا الملف أو أحفظه على الجهاز")
        if (!b.hasFile) return FileImport.Bad("مش عارف أحفظ الملف على الجهاز")
        return FileImport.Ok(b)
    }

    fun setPages(ctx: Context, id: Int, pages: Int) {
        if (pages <= 0) return
        save(ctx, list(ctx).map { if (it.id == id) it.copy(pages = pages) else it })
    }

    fun remove(ctx: Context, id: Int) {
        val b = list(ctx).firstOrNull { it.id == id } ?: return
        if (b.hasFile) runCatching { file(ctx, b).delete() }
        save(ctx, list(ctx).filterNot { it.id == id })
    }

    /** رفّ المستخدم: مجلدات الشيخ دايمًا (التتبع مبني عليها)، ومجلدات المستخدم فوقها. */
    fun shelf(ctx: Context): List<ShelfItem> {
        val out = ArrayList<ShelfItem>()
        list(ctx).forEach { out.add(ShelfItem(it.id, it.name, it.pages, it.kind)) }
        return out
    }

    fun nameOf(ctx: Context, id: Int): String =
        list(ctx).firstOrNull { it.id == id }?.name
            ?: "مجلد"

    fun totalPages(ctx: Context): Int = shelf(ctx).sumOf { it.pages }

    fun kindLabel(kind: String) = when (kind) {
        "pdf" -> "PDF"; "img" -> "صورة"; "docx" -> "وورد"; "vol" -> "مجلد"; else -> "من غير ملف"
    }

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

    private const val PAGEBREAK = "\u0000PB"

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
