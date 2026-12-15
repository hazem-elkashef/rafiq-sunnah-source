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

/** ترحيل 1.4.72: إدخال ١٦ حديثًا في عمدة — من ترقيم 1.4.71 ومن ترقيم أقدم. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class Migrate2Test {

    private fun load(p: String): Map<Pair<Int, Int>, String> {
        val out = HashMap<Pair<Int, Int>, String>()
        val arr = JSONArray(File(p).readText())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out[Pair(o.getInt("v"), o.getInt("n"))] = o.getString("m")
        }
        return out
    }

    // السجلات اللي الحزمة عدّلت نصها فعلاً (٢٠ إصلاح نصي + ٤٧ مفرد→مثنى)
    private val edited = setOf(32, 46, 55, 83, 99, 123, 124, 149, 163, 186, 190, 206, 213, 225,
        236, 239, 241, 244, 251, 254, 264, 276, 277, 314, 321, 339, 352, 362, 370, 402, 411) + setOf(15, 18, 20, 21, 24, 38, 40, 41, 47, 51, 54, 63, 65,
        69, 71, 81, 82, 85, 98, 105, 107, 109, 111, 122, 129, 130, 131, 133, 139, 140, 150, 152,
        158, 162, 166, 175, 210, 211, 215, 219, 221, 222, 223, 224, 225, 236, 237, 242, 243, 244,
        271, 290, 342)

    // إعادة ترتيب 1.4.76 (المرحلة ٣)
    private val ro = mapOf(349 to 357, 350 to 349, 351 to 350, 352 to 351, 353 to 352,
        354 to 353, 355 to 354, 356 to 355, 357 to 356)

    private val oldBank = "/downloads/rafiq-mig/quiz_bank_171.json"
    private val newBank = "/downloads/rafiq-mig/quiz_bank_181.json"

    @Test
    fun migrateFrom171AndFromOlder() {
        val ctx: Context = RuntimeEnvironment.getApplication()
        val old = load(oldBank)
        val new = load(newBank)
        val log = StringBuilder()
        val sample = listOf(1, 32, 33, 43, 44, 61, 62, 95, 96, 158, 159, 185, 186,
            232, 233, 337, 338, 373, 374, 375, 376, 401, 402, 410, 411)

        // ===== (أ) مستخدم على 1.4.71: العلم الأول متسجل، فهيشتغل عليه ستيب ٢ بس =====
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)
        sp.edit().clear().apply(); q.edit().clear().apply(); r.edit().clear().apply()
        sp.edit().putInt("mig_split_v1", 1).apply()

        var stamp = 1_700_000_000_000L
        val e = sp.edit()
        for (n in sample) {
            e.putString("b:3:$n", "$stamp,${stamp + 5000},7"); stamp += 1_000_000
        }
        e.putString("b:3:999", "1700000999999,1700000999999,7")
        e.apply()
        q.edit().putString("r:3:0:95", "2,1").putString("r:3:0:410", "1,1").apply()
        r.edit().putInt("last:3", 158).putInt("mk:3", 32).apply()

        val rep = SplitMig.run(ctx)
        log.appendLine("من 1.4.71 → الترحيل اشتغل: ${rep != null}")
        var bad = 0
        for (n in sample) {
            val nn0 = SplitMig.mapN2(3, n)
            // المرحلة ٥ (1.4.78) بتعمل تبديل ٦٧↔٦٨ بعد الترقيم
            val n4 = SplitMig.mapN4(3, ro[nn0] ?: nn0)
            val nn = SplitMig.mapN7(if (n4 == 67) 68 else if (n4 == 68) 67 else n4)   // + تدوير 1.4.81
            val val2 = sp.getString("b:3:$nn", null)
            assertTrue("السجل $n لازم يبقى تحت $nn", val2 != null)
            if (n !in edited) {
                assertEquals("نص السجل $n اختلف بعد الترحيل", old[Pair(3, n)], new[Pair(3, nn)])
            } else {
                // المعدّل: لازم النص الجديد يبدأ بنفس البداية (مش سجل تاني)
                val a = old[Pair(3, n)]!!.take(25)
                val b = new[Pair(3, nn)]!!.take(25)
                if (a != b) { bad++; log.appendLine("  ⚠ $n → $nn بدايته اتغيرت: «$a» ≠ «$b»") }
            }
            if (n % 60 == 0 || n in listOf(32, 43, 61, 95, 158, 185, 232, 337, 373, 375, 401, 410, 411))
                log.appendLine("  $n → $nn")
        }
        assertEquals("qm:3:999", "1700000999999,1700000999999,7", sp.getString("qm:3:999", null))
        assertEquals("2,1", q.getString("r:3:0:102", null))     // ٩٥ → ١٠١ → ١٠٢
        assertEquals(167, r.getInt("last:3", 0))                // ١٥٨ → ١٦٦ → ١٦٧
        assertEquals(32, r.getInt("mk:3", 0))                   // ٣٢ ثابت — الجديد بعده
        assertNull("التشغيل التاني", SplitMig.run(ctx))
        log.appendLine("إعادة التشغيل: مفيش تغيير · سجلات بدايتها اتغيرت: $bad")

        // ===== (ب) مستخدم على 1.4.70 أو أقدم: مفيش أي علم → ستيب ١ ثم ستيب ٢ =====
        sp.edit().clear().apply(); q.edit().clear().apply(); r.edit().clear().apply()
        val e2 = sp.edit()
        stamp = 1_600_000_000_000L
        for (n in listOf(60, 61, 176, 177, 283, 284, 324, 325, 407)) {
            e2.putString("b:3:$n", "$stamp,${stamp + 5000},7"); stamp += 1_000_000
        }
        e2.apply()
        SplitMig.run(ctx)
        val finalMap = mapOf(60 to 65, 61 to 68, 176 to 187, 177 to 189, 283 to 297,
            284 to 299, 324 to 340, 325 to 342, 407 to 430)
        log.appendLine()
        log.appendLine("من 1.4.70 (ستيب ١ + ستيب ٢):")
        for ((n, e0) in finalMap) {
            val exp = if (e0 == 67) 68 else if (e0 == 68) 67 else e0   // تبديل 1.4.78
            val got = sp.getString("b:3:$exp", null)
            log.appendLine("  $n → $exp · ${if (got != null) "موجود" else "مفقود"}")
            assertTrue("من 1.4.70: $n لازم يبقى $exp", got != null)
        }
        // ===== (ج) رياض: فصل السجل ٤ → +١ من ٥ لفوق =====
        sp.edit().clear().apply(); q.edit().clear().apply(); r.edit().clear().apply()
        val e3 = sp.edit()
        stamp = 1_500_000_000_000L
        for (n in listOf(3, 4, 5, 6, 1896)) { e3.putString("b:2:$n", "$stamp,${stamp + 5000},7"); stamp += 1_000_000 }
        e3.apply()
        q.edit().putString("r:2:0:5", "1,1").putString("r:2:0:1896", "2,2").apply()
        r.edit().putInt("last:2", 1896).putInt("mk:2", 4).apply()
        SplitMig.run(ctx)
        log.appendLine()
        log.appendLine("رياض (فصل ٤):")
        val ryMap = mapOf(3 to 3, 4 to 4, 5 to 5, 6 to 6, 1896 to 1896)   // v2 يزيح +١ ثم v6 ينقص ١
        for ((n, exp) in ryMap) {
            val got = sp.getString("b:2:$exp", null)
            log.appendLine("  $n → $exp · ${if (got != null) "موجود" else "مفقود"}")
            assertTrue("رياض: $n لازم يبقى $exp", got != null)
        }
        assertEquals("1,1", q.getString("r:2:0:5", null))
        assertEquals("2,2", q.getString("r:2:0:1896", null))
        assertEquals(1896, r.getInt("last:2", 0))
        assertEquals(4, r.getInt("mk:2", 0))

        // ===== (د) إعادة ترتيب عمدة 1.4.76 =====
        sp.edit().clear().apply(); q.edit().clear().apply(); r.edit().clear().apply()
        // مستخدم على 1.4.75: المرحلتين الأولانيين متسجلين، فاضي له إعادة الترتيب بس
        sp.edit().putInt("mig_split_v1", 1).putInt("mig_split_v2", 2).apply()
        val e4 = sp.edit()
        stamp = 1_400_000_000_000L
        for (n in listOf(348, 349, 350, 357, 358)) { e4.putString("b:3:$n", "$stamp,${stamp + 5000},7"); stamp += 1_000_000 }
        e4.apply()
        q.edit().putString("r:3:0:350", "3,3").apply()
        r.edit().putInt("mk:3", 349).apply()
        SplitMig.run(ctx)
        log.appendLine()
        log.appendLine("إعادة ترتيب عمدة (1.4.76):")
        val roMap = mapOf(348 to 350, 349 to 359, 350 to 351, 357 to 358, 358 to 360)
        for ((n, exp) in roMap) {
            val got = sp.getString("b:3:$exp", null)
            log.appendLine("  $n → $exp · ${if (got != null) "موجود" else "مفقود"}")
            assertTrue("إعادة الترتيب: $n لازم يبقى $exp", got != null)
        }
        assertEquals("3,3", q.getString("r:3:0:351", null))
        assertEquals(359, r.getInt("mk:3", 0))

        // ===== (هـ) مطابقة ترقيم عمدة للمطبوع (1.4.77) =====
        sp.edit().clear().apply(); q.edit().clear().apply(); r.edit().clear().apply()
        sp.edit().putInt("mig_split_v1", 1).putInt("mig_split_v2", 2).putInt("mig_reorder_v3", 3).apply()
        val e5 = sp.edit()
        stamp = 1_300_000_000_000L
        val v4in = listOf(98, 99, 101, 102, 103, 104, 105, 336, 337, 391, 392, 427)
        for (n in v4in) { e5.putString("b:3:$n", "$stamp,${stamp + 5000},7"); stamp += 1_000_000 }
        e5.apply()
        q.edit().putString("r:3:0:104", "5,5").apply()
        r.edit().putInt("mk:3", 392).putInt("last:3", 337).apply()
        SplitMig.run(ctx)
        log.appendLine()
        log.appendLine("مطابقة ترقيم المطبوع (1.4.77):")
        val v4map = mapOf(98 to 98, 99 to 100, 101 to 102, 102 to 104, 103 to 105, 104 to 103,
            105 to 106, 336 to 337, 337 to 339, 391 to 393, 392 to 395, 427 to 430)
        for ((n, exp) in v4map) {
            val got = sp.getString("b:3:$exp", null)
            log.appendLine("  $n → $exp · ${if (got != null) "موجود" else "مفقود"}")
            assertTrue("1.4.77: $n لازم يبقى $exp", got != null)
        }
        assertEquals("5,5", q.getString("r:3:0:103", null))   // ١٠٤ → ١٠٣
        assertEquals(395, r.getInt("mk:3", 0))                 // ٣٩٢ → ٣٩٥
        assertEquals(339, r.getInt("last:3", 0))               // ٣٣٧ → ٣٣٩
        assertNull("تشغيل تاني بعد 1.4.77", SplitMig.run(ctx))

        // ===== (و) تبديل سجلَي عمدة ٦٧ و٦٨ (1.4.78) =====
        sp.edit().clear().apply(); q.edit().clear().apply(); r.edit().clear().apply()
        sp.edit().putInt("mig_split_v1", 1).putInt("mig_split_v2", 2)
            .putInt("mig_reorder_v3", 3).putInt("mig_print_v4", 4).apply()
        sp.edit().putString("b:3:67", "نص أنس الأذان").putString("b:3:68", "نص عائشة ركعتي الفجر")
            .putString("b:3:69", "نص أبو جحيفة").apply()
        q.edit().putString("r:3:0:67", "1,1").putString("r:3:0:68", "2,2")
            .putString("r:3:1:69", "3,3").apply()
        r.edit().putInt("mk:3", 67).putInt("last:3", 68).apply()
        SplitMig.run(ctx)
        log.appendLine()
        log.appendLine("تبديل ٦٧/٦٨ (1.4.78):")
        assertEquals("نص عائشة ركعتي الفجر", sp.getString("b:3:67", null))
        assertEquals("نص أنس الأذان", sp.getString("b:3:68", null))
        assertEquals("نص أبو جحيفة", sp.getString("b:3:69", null))
        assertEquals("2,2", q.getString("r:3:0:67", null))
        assertEquals("1,1", q.getString("r:3:0:68", null))
        assertEquals("3,3", q.getString("r:3:1:69", null))
        assertEquals(68, r.getInt("mk:3", 0))
        assertEquals(67, r.getInt("last:3", 0))
        log.appendLine("  ٦٧ ← عائشة · ٦٨ ← أنس · التحديد والمؤشر اتبدلوا")
        assertNull("تشغيل تاني بعد 1.4.78", SplitMig.run(ctx))


        // ===== (ز) رياض ١٨٩٦: دمج ٥ في ٤ وإزاحة ٦..١٨٩٧ (1.4.81) =====
        sp.edit().clear().apply(); q.edit().clear().apply(); r.edit().clear().apply()
        sp.edit().putInt("mig_split_v1", 1).putInt("mig_split_v2", 2).putInt("mig_reorder_v3", 3)
            .putInt("mig_print_v4", 4).putInt("mig_swap_v5", 5).apply()
        sp.edit().putString("b:2:3", "ن3").putString("b:2:5", "ن5").putString("b:2:6", "ن6")
            .putString("b:2:1897", "ن1897").apply()
        q.edit().putString("r:2:0:5", "5,5").putString("r:2:0:6", "6,6").putString("r:2:1:1897", "9,9").apply()
        r.edit().putInt("mk:2", 5).putInt("last:2", 1897).apply()
        SplitMig.run(ctx)
        log.appendLine()
        log.appendLine("رياض ١٨٩٦ (1.4.81) — ٥ ← ٤ بدون تعارض:")
        assertEquals("ن3", sp.getString("b:2:3", null))
        assertEquals("ن5", sp.getString("b:2:4", null))     // ٥ → ٤
        assertEquals("ن6", sp.getString("b:2:5", null))     // ٦ → ٥
        assertEquals("ن1897", sp.getString("b:2:1896", null))
        assertNull(sp.getString("b:2:1897", null))
        assertEquals("5,5", q.getString("r:2:0:4", null))
        assertEquals("6,6", q.getString("r:2:0:5", null))
        assertEquals("9,9", q.getString("r:2:1:1896", null))
        assertEquals(4, r.getInt("mk:2", 0))
        assertEquals(1896, r.getInt("last:2", 0))
        log.appendLine("  ٣←٣ · ٥←٤ · ٦←٥ · ١٨٩٧←١٨٩٦ · mk ٥←٤ · last ١٨٩٧←١٨٩٦")
        assertNull("تشغيل تاني بعد v6", SplitMig.run(ctx))

        // تعارض: المستخدم عنده حالة تحت ٤ وتحت ٥
        sp.edit().clear().apply(); q.edit().clear().apply(); r.edit().clear().apply()
        sp.edit().putInt("mig_split_v1", 1).putInt("mig_split_v2", 2).putInt("mig_reorder_v3", 3)
            .putInt("mig_print_v4", 4).putInt("mig_swap_v5", 5).apply()
        sp.edit().putString("b:2:4", "ن4").putString("b:2:5", "ن5").putString("b:2:6", "ن6").apply()
        q.edit().putString("r:2:0:4", "4,4").putString("r:2:0:5", "5,5").apply()
        SplitMig.run(ctx)
        log.appendLine("رياض ١٨٩٦ — تعارض ٤/٥:")
        assertEquals("ن4", sp.getString("b:2:4", null))
        assertEquals("ن6", sp.getString("b:2:5", null))
        assertEquals("ن5", sp.getString("qm:2:5", null))   // اتحفظت ومااتحذفتش
        assertEquals("4,4", q.getString("r:2:0:4", null))
        assertEquals("5,5", q.getString("qm:2:5:0", null))
        log.appendLine("  ٤ فضل بحالته · حالة ٥ اتحفظت في qm:2:5 · ٦←٥")


        // ===== (ح) عمدة: تدوير ٢٤١–٢٤٤ (1.4.81) =====
        sp.edit().clear().apply(); q.edit().clear().apply(); r.edit().clear().apply()
        sp.edit().putInt("mig_split_v1", 1).putInt("mig_split_v2", 2).putInt("mig_reorder_v3", 3)
            .putInt("mig_print_v4", 4).putInt("mig_swap_v5", 5).putInt("mig_riyad_v6", 6).apply()
        sp.edit().putString("b:3:240", "ع240").putString("b:3:241", "ع241").putString("b:3:242", "ع242")
            .putString("b:3:243", "ع243").putString("b:3:244", "ع244").putString("b:3:245", "ع245").apply()
        q.edit().putString("r:3:0:241", "1,1").putString("r:3:0:244", "4,4").putString("r:3:1:245", "5,5").apply()
        r.edit().putInt("mk:3", 244).putInt("last:3", 242).apply()
        SplitMig.run(ctx)
        log.appendLine()
        log.appendLine("عمدة تدوير ٢٤١–٢٤٤ (1.4.81):")
        assertEquals("ع240", sp.getString("b:3:240", null))
        assertEquals("ع244", sp.getString("b:3:241", null))   // ٢٤٤ → ٢٤١
        assertEquals("ع241", sp.getString("b:3:242", null))   // ٢٤١ → ٢٤٢
        assertEquals("ع242", sp.getString("b:3:243", null))   // ٢٤٢ → ٢٤٣
        assertEquals("ع243", sp.getString("b:3:244", null))   // ٢٤٣ → ٢٤٤
        assertEquals("ع245", sp.getString("b:3:245", null))
        assertEquals("4,4", q.getString("r:3:0:241", null))
        assertEquals("1,1", q.getString("r:3:0:242", null))
        assertEquals("5,5", q.getString("r:3:1:245", null))
        assertEquals(241, r.getInt("mk:3", 0))
        assertEquals(243, r.getInt("last:3", 0))
        log.appendLine("  ٢٤٤←٢٤١ · ٢٤١←٢٤٢ · ٢٤٢←٢٤٣ · ٢٤٣←٢٤٤ · ٢٤٠ و٢٤٥ ثابتين · mk ٢٤٤←٢٤١ · last ٢٤٢←٢٤٣")
        assertNull("تشغيل تاني بعد v7", SplitMig.run(ctx))

        File("/downloads/rafiq-mig/migrate-172-evidence.txt").writeText(log.toString())
    }
}
