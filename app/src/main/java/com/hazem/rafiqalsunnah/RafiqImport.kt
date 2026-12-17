package com.hazem.rafiqalsunnah

import android.content.Context
import android.net.Uri
import android.util.Base64
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.zip.ZipInputStream

/**
 * بوابة الاستيراد: كل ملف وورد بيوصل للتطبيق لازم يكون موقّع بمفتاح رفيق،
 * ومحتواه مطابق للبصمة اللي في المانيفست، ورقم المجلد وعدد أحاديثه مطابقين
 * لجدول ثابت. أي اختلاف = «الملف غير صالح» والاستيراد كله بيقف.
 */

/** ملف مجلد بعد التحقق منه. */
data class VolFile(val vol: Int, val count: Int, val nums: String, val docx: ByteArray)

sealed class ImportResult {
    data class Ok(val file: VolFile) : ImportResult()
    data class Bad(val why: String) : ImportResult()
}

object RafiqImport {

    /** المفتاح العام الوحيد المقبول (ECDSA P-256). الخاص منه مش موجود في التطبيق. */
    private const val PUB_B64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEUCygCx6IqB1uFIlM0GXr8+6Q9IaIvoDOj/4xQqJtY4rQhwrMK/Cl0ZmtgIwKSAWgZEbgZbwzcKfJPEKgJV0MlA=="

    private val P_RE = Regex("<w:p[ >][\\s\\S]*?</w:p>|<w:p/>")
    private val T_RE = Regex("<w:t(?: [^>]*)?>([\\s\\S]*?)</w:t>")
    private val A_RE = Regex("([A-Za-z_][A-Za-z0-9_]*)=\"([^\"]*)\"")
    /** سطر علامة الصفحة الصريح: [[صفحة 12]] — وهو اللي بيتحقق عليه عدد الصفحات. */
    private val MARK_RE = Regex("^\\[\\[\\s*صفحة\\s*([0-9٠-٩]+)\\s*\\]\\]$")

    /** عدد أحاديث كل مجلد من ١ لـ٦. المجلدات ٧-١٢ ترقيمها لكل مصدر فمش بتتحقق هنا. */
    private val EXPECTED = mapOf(1 to 373, 2 to 387, 3 to 393, 4 to 337, 5 to 418, 6 to 550)

    /** النص القانوني اللي بيتحسب عليه التوقيع: كل <w:t> جوه كل <w:p>، والفقرات بفاصل سطر. */
    fun canonicalText(documentXml: String): String {
        val paras = ArrayList<String>()
        for (m in P_RE.findAll(documentXml)) {
            val sb = StringBuilder()
            for (t in T_RE.findAll(m.value)) sb.append(unescape(t.groupValues[1]))
            paras.add(sb.toString())
        }
        return paras.joinToString("\n")
    }

    /** أرقام الصفحات اللي معلَنة صراحة في الملف، بترتيب ظهورها. */
    fun pageMarkers(documentXml: String): List<Int> {
        val out = ArrayList<Int>()
        for (m in P_RE.findAll(documentXml)) {
            val sb = StringBuilder()
            for (t in T_RE.findAll(m.value)) sb.append(unescape(t.groupValues[1]))
            val mm = MARK_RE.find(sb.toString().trim()) ?: continue
            val digits = mm.groupValues[1].map { c ->
                if (c in '٠'..'٩') ('0' + (c - '٠')) else c
            }.joinToString("")
            digits.toIntOrNull()?.let { out.add(it) }
        }
        return out
    }

    private fun unescape(s: String): String {
        if (s.indexOf('&') < 0) return s
        val out = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '&') {
                val semi = s.indexOf(';', i)
                if (semi in (i + 1) until (i + 12)) {
                    val ent = s.substring(i + 1, semi)
                    val rep = when {
                        ent == "amp" -> "&"
                        ent == "lt" -> "<"
                        ent == "gt" -> ">"
                        ent == "quot" -> "\""
                        ent == "apos" -> "'"
                        ent.startsWith("#x") || ent.startsWith("#X") ->
                            ent.substring(2).toIntOrNull(16)?.let { String(Character.toChars(it)) }
                        ent.startsWith("#") ->
                            ent.substring(1).toIntOrNull()?.let { String(Character.toChars(it)) }
                        else -> null
                    }
                    if (rep != null) { out.append(rep); i = semi + 1; continue }
                }
            }
            out.append(c)
            i++
        }
        return out.toString()
    }

    private fun publicKey(): PublicKey? = try {
        val der = Base64.decode(PUB_B64, Base64.DEFAULT)
        KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(der))
    } catch (e: Exception) {
        null
    }

    private fun sha256Hex(b: ByteArray): String {
        val d = MessageDigest.getInstance("SHA-256").digest(b)
        val sb = StringBuilder(d.size * 2)
        for (x in d) sb.append(String.format("%02x", x.toInt() and 0xff))
        return sb.toString()
    }

    /** بيقرا الملف من ذاكرة الموبايل ويتحقق منه. مفيش كتابة على التخزين هنا. */
    fun check(ctx: Context, uri: Uri): ImportResult {
        var docXml: ByteArray? = null
        var manifest: String? = null
        try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zip ->
                    var e = zip.nextEntry
                    while (e != null) {
                        when (e.name) {
                            "word/document.xml" -> docXml = zip.readBytes()
                            "rafiq/manifest.xml" -> manifest = String(zip.readBytes(), Charsets.UTF_8)
                        }
                        e = zip.nextEntry
                    }
                }
            }
        } catch (ex: Exception) {
            return ImportResult.Bad("تعذّرت قراءة الملف")
        }
        val doc = docXml ?: return ImportResult.Bad("ليس ملف وورد")
        val man = manifest ?: return ImportResult.Bad("الملف غير صالح")

        val attrs = HashMap<String, String>()
        for (m in A_RE.findAll(man)) attrs[m.groupValues[1]] = m.groupValues[2]
        if (attrs["alg"] != "SHA256withECDSA" || attrs["key"] != "rafiq-1") return ImportResult.Bad("الملف غير صالح")
        val vol = attrs["vol"]?.toIntOrNull() ?: return ImportResult.Bad("الملف غير صالح")
        if (vol !in 1..12) return ImportResult.Bad("الملف غير صالح")
        val count = attrs["count"]?.toIntOrNull() ?: return ImportResult.Bad("الملف غير صالح")
        val nums = attrs["nums"] ?: return ImportResult.Bad("الملف غير صالح")

        val canon = canonicalText(String(doc, Charsets.UTF_8)).toByteArray(Charsets.UTF_8)
        if (sha256Hex(canon) != attrs["sha256"]) return ImportResult.Bad("الملف غير صالح")

        val sigB64 = attrs["sig"] ?: return ImportResult.Bad("الملف غير صالح")
        val pub = publicKey() ?: return ImportResult.Bad("الملف غير صالح")
        val ok = try {
            val s = Signature.getInstance("SHA256withECDSA")
            s.initVerify(pub)
            s.update(canon)
            s.verify(Base64.decode(sigB64, Base64.DEFAULT))
        } catch (ex: Exception) {
            false
        }
        if (!ok) return ImportResult.Bad("الملف غير صالح")

        val want = EXPECTED[vol]
        if (want != null) {
            if (count != want) return ImportResult.Bad("عدد الأحاديث غير مطابق للمجلد " + vol)
            val first = nums.substringBefore('-').toIntOrNull()
            val last = nums.substringAfter('-').toIntOrNull()
            if (first == null || last == null || first + count - 1 != last) {
                return ImportResult.Bad("مدى الأرقام غير مطابق للمجلد " + vol)
            }
        }
        // علامات الصفحات الصريحة: مفيش تقدير بالطول خالص. الملف لازم يعلن كل صفحة،
        // وعددها لازم يطابق عدد صفحات المجلد في Seed. أي اختلاف = رفض برسالة واضحة.
        val marks = pageMarkers(String(doc, Charsets.UTF_8))
        val volPages = Seed.volume(vol).pages
        if (marks.isEmpty()) {
            return ImportResult.Bad("الملف لا يحتوي على علامات صفحات. ويجب أن ينتهي كل صفحة بسطر [[صفحة رقم]].")
        }
        if (marks.size != volPages) {
            return ImportResult.Bad("عدد صفحات الملف " + marks.size + " غير مطابق لعدد صفحات المجلد " +
                vol + " (" + volPages + " صفحة)")
        }
        for (i in marks.indices) {
            if (marks[i] != i + 1) {
                return ImportResult.Bad("ترقيم الصفحات في الملف غير متسلسل: المتوقع صفحة " + (i + 1) +
                    " والموجود " + marks[i])
            }
        }

        return ImportResult.Ok(VolFile(vol, count, nums, doc))
    }
}
