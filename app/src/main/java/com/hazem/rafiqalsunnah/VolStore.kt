package com.hazem.rafiqalsunnah

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.zip.ZipInputStream

/**
 * مخزن المجلدات المستوردة على الجهاز: نص الوورد وملف الـPDF الأصلي لكل مجلد،
 * والاتنين بيتخزنوا لنفس رقم المجلد. الوورد هو اللي بيستخدمه البحث واختبار الرواة،
 * والـPDF هو اللي بيتفتح لما المستخدم يطلب «افتح في الأصل».
 */
object VolStore {

    private fun wordDir(ctx: Context) = File(ctx.filesDir, "vols").apply { mkdirs() }

    private fun pdfDir(ctx: Context): File {
        val base = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        return File(base, "vols_pdf").apply { mkdirs() }
    }

    fun wordFile(ctx: Context, vol: Int) = File(wordDir(ctx), "vol-%02d.docx".format(vol))

    fun pdfFile(ctx: Context, vol: Int) = File(pdfDir(ctx), "vol-%02d.pdf".format(vol))

    fun hasWord(ctx: Context, vol: Int) = wordFile(ctx, vol).length() > 0

    fun hasPdf(ctx: Context, vol: Int) = pdfFile(ctx, vol).length() > 0

    /** بيحفظ ملف وورد متحقَّق منه. بيرجع false لو الحفظ فشل. */
    fun saveWord(ctx: Context, f: VolFile): Boolean = try {
        val out = wordFile(ctx, f.vol)
        val tmp = File(out.parentFile, out.name + ".part")
        tmp.outputStream().use { it.write(f.docx) }
        if (out.exists()) out.delete()
        tmp.renameTo(out)
    } catch (e: Exception) {
        false
    }

    /** بينسخ ملف PDF من ذاكرة الموبايل لمجلد المجلد. */
    fun savePdf(ctx: Context, vol: Int, uri: Uri): Boolean = try {
        val out = pdfFile(ctx, vol)
        val tmp = File(out.parentFile, out.name + ".part")
        val input = ctx.contentResolver.openInputStream(uri)
        if (input == null) false else {
            input.use { i -> tmp.outputStream().use { o -> i.copyTo(o) } }
            if (out.exists()) out.delete()
            tmp.renameTo(out)
        }
    } catch (e: Exception) {
        false
    }

    fun delete(ctx: Context, vol: Int) {
        wordFile(ctx, vol).delete()
        pdfFile(ctx, vol).delete()
    }

    /** أرقام المجلدات اللي عندها وورد على الجهاز، مرتبة. */
    fun importedVols(ctx: Context): List<Int> =
        (wordDir(ctx).listFiles() ?: emptyArray())
            .filter { it.name.startsWith("vol-") && it.name.endsWith(".docx") && it.length() > 0 }
            .mapNotNull { it.name.removePrefix("vol-").removeSuffix(".docx").toIntOrNull() }
            .sorted()

    /** نص المجلد من ملف الوورد المحفوظ: فقرة في كل سطر، زي ما التوقيع اتحسب. */
    fun wordText(ctx: Context, vol: Int): String? = try {
        val f = wordFile(ctx, vol)
        if (!f.exists()) null else {
            var doc: String? = null
            ZipInputStream(f.inputStream()).use { zip ->
                var e = zip.nextEntry
                while (e != null) {
                    if (e.name == "word/document.xml") doc = String(zip.readBytes(), Charsets.UTF_8)
                    e = zip.nextEntry
                }
            }
            doc?.let { RafiqImport.canonicalText(it) }
        }
    } catch (e: Exception) {
        null
    }
}
