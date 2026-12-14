package com.hazem.rafiqalsunnah

import android.content.Context
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrateTest {

    private val v1 = File("/downloads/rafiq-mig/quiz_bank_v1.json")
    private val v2 = File("/downloads/rafiq-mig/quiz_bank_v2.json")

    private fun load(f: File): Map<Pair<Int, Int>, String> {
        val out = HashMap<Pair<Int, Int>, String>()
        val arr = JSONArray(f.readText())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out[Pair(o.getInt("v"), o.getInt("n"))] = o.getString("m")
        }
        return out
    }

    @Test
    fun migrationKeepsTextAndDates() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val old = load(v1)
        val new = load(v2)
        val log = StringBuilder()

        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)
        sp.edit().clear().apply(); q.edit().clear().apply(); r.edit().clear().apply()

        // سجلات تجريبية على الأرقام اللي حوالي كل نقطة فصل، وواحد في آخر كل كتاب، وواحد رقمه غلط
        val sample = listOf(
            3 to listOf(1, 59, 60, 61, 62, 63, 175, 176, 177, 178, 282, 283, 284, 285, 323, 324, 325, 326, 400, 407),
            2 to listOf(934, 935, 936, 1064, 1065, 1066, 1067, 1896),
            1 to listOf(1, 20, 42)
        )
        val before = HashMap<Pair<Int, Int>, Pair<String, String>>()  // (book,n) -> (text, value)
        val e = sp.edit()
        var stamp = 1_700_000_000_000L
        for ((book, ns) in sample) for (n in ns) {
            val text = old[Pair(book, n)] ?: continue
            val v = "$stamp,${stamp + 5_000},7"
            e.putString("b:$book:$n", v)
            before[Pair(book, n)] = Pair(text, v)
            stamp += 1_000_000
        }
        e.putString("b:3:999", "1700000999999,1700000999999,7")   // رقم مفيش حديث بيه
        e.putString("b:9:5", "1700000888888,1700000888888,7")     // كتاب مش موجود
        e.apply()

        // اختبار: سجلين لكتاب ٣، واحد قبل نقطة الفصل وواحد بعدها
        q.edit().putString("r:3:0:60", "2,1").putString("r:3:0:283", "3,0")
            .putString("r:2:0:935", "1,1").putInt("tot", 3).putInt("cor", 2).apply()
        // موضع القراءة والعلامة
        r.edit().putInt("last:3", 283).putInt("mk:3", 61).putInt("last:2", 1065).putInt("fs", 21).apply()

        val rep = SplitMig.run(ctx)
        assertTrue("الترحيل لازم يشتغل أول مرة", rep != null)
        log.appendLine("تقرير الترحيل: نقل ${rep!!.moved} · ثبت ${rep.kept} · حجز ${rep.parked} · اختبار ${rep.quizMoved} · قراءة ${rep.readerMoved}")
        log.appendLine()

        // ١) كل سجل: نصه القديم هو نفسه نص السجل اللي بقى تحت الرقم الجديد، والتواريخ زي ما هي
        log.appendLine("كتاب/رقم قديم -> رقم جديد | نفس النص؟ | نفس التواريخ؟ | أول ٤٥ حرف")
        var checked = 0
        for ((key, pair) in before) {
            val (book, n) = key
            val (oldText, oldVal) = pair
            val nn = SplitMig.mapN(book, n)
            val nowVal = sp.getString("b:$book:$nn", null)
            assertEquals("السجل $book:$n لازم يكون تحت $book:$nn", oldVal, nowVal)
            val newText = new[Pair(book, nn)]
            assertTrue("السجل $book:$nn مالوش نص في البنك الجديد", newText != null)
            fun nz(t: String) = t
                .replace(" رضي الله عنهما،", " ،").replace(" رضي الله عنها،", " ،")
                .replace(" رضي الله عنهما ", " ").replace(" رضي الله عنها ", " ")
                .replace(" ب،", " ،").replace(" ل،", " ،")
            val sameText = oldText == newText
            val prefix = nz(oldText).startsWith(nz(newText!!))
            assertTrue("نص السجل $book:$n اختلف بعد الترحيل", sameText || prefix)
            assertEquals("التواريخ اتغيّرت في $book:$n", oldVal.split(",")[0], nowVal!!.split(",")[0])
            if (n <= 62 || nn != n) {
                log.appendLine("$book:$n -> $book:$nn | ${if (sameText) "مطابق" else "مطابق بعد القطع"} | نعم | ${oldText.take(45)}")
            }
            checked++
        }
        assertEquals("عدد السجلات اللي اتفحصت", before.size, checked)

        // ٢) الأرقام اللي مالهاش حديث اتحفظت مش اتمسحت
        assertEquals("1700000999999,1700000999999,7", sp.getString("qm:3:999", null))
        assertEquals("1700000888888,1700000888888,7", sp.getString("qm:9:5", null))
        assertNull("مفتاح b:3:999 القديم لازم يختفي", sp.getString("b:3:999", null))

        // ٣) الاختبار والقراءة
        assertEquals("2,1", q.getString("r:3:0:60", null))
        assertEquals("3,0", q.getString("r:3:0:285", null))       // ٢٨٣ -> ٢٨٥
        assertEquals("1,1", q.getString("r:2:0:935", null))       // رياض ما اتحركش
        assertNull(q.getString("r:3:0:283", null))
        assertEquals(285, r.getInt("last:3", 0))
        assertEquals(62, r.getInt("mk:3", 0))                     // ٦١ -> ٦٢
        assertEquals(1065, r.getInt("last:2", 0))                 // رياض ما اتحركش
        assertEquals(21, r.getInt("fs", 0))                       // إعدادات القراءة ما اتلمستش

        // ٤) إعادة التشغيل ما تعملش حاجة (idempotent)
        val snapshot = sp.all.entries.associate { it.key to it.value.toString() }
        val second = SplitMig.run(ctx)
        assertNull("الترحيل ما يتنفذش تاني", second)
        val snapshot2 = sp.all.entries.associate { it.key to it.value.toString() }
        assertEquals("الترحيل التاني غيّر حاجة", snapshot, snapshot2)

        // ٥) الأرقام الجديدة بقت موجودة والنصوص متسقة
        log.appendLine()
        log.appendLine("كتاب ٢: ٩٣٥ ثم ٩٣٦ (الحديث اللي كان مدسوس) ثم ٩٣٧؟ " +
            (new[Pair(2, 936)] != null) + " · أقصى رقم ${new.keys.filter { it.first == 2 }.maxOf { it.second }}")
        log.appendLine("كتاب ٣: أقصى رقم ${new.keys.filter { it.first == 3 }.maxOf { it.second }} · عدد السجلات ${new.keys.count { it.first == 3 }}")
        log.appendLine("كتاب ٢: عدد السجلات ${new.keys.count { it.first == 2 }}")

        File("/downloads/rafiq-mig/migrate-evidence.txt").writeText(log.toString())
    }
}
