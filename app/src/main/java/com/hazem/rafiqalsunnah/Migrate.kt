package com.hazem.rafiqalsunnah

import android.content.Context

/**
 * ترحيل محفوظ المستخدم مرة واحدة بعد فصل الأحاديث المدسوسة (1.4.71).
 *
 * الأحاديث المدسوسة كانت متخزّنة جوه سجل الحديث اللي قبلها، فلما اتفصلت بقى لكل واحد
 * رقمه. في رياض الصالحين الرقمين ٩٣٦ و١٠٦٦ كانوا فاضيين أصلًا (الحديث اتسحب من مكانه)،
 * فالسجلين الجداد وقعوا فيهم ومفيش أي رقم قديم اتحرك. في عمدة الأحكام مفيش فراغات،
 * فالأربعة الجداد دخلوا بعد ٦٠ و١٧٦ و٢٨٣ و٣٢٤، وكل رقم بعدهم اتزحزح.
 *
 * عشان كده الترحيل بيحوّل الأرقام القديمة لأرقامها الجديدة، وبيتحقق إن النص اللي تحت
 * الرقم الجديد هو نفسه النص القديم قبل ما يكتب. أي سجل مالوش مكان آمن بيتحفظ في
 * `qm:<book>:<n>` — ما بيتحذفش أبدًا.
 */
object SplitMig {

    const val VERSION = 1

    /** مواضع الإدراج اللي بتزحزح الترقيم: (كتاب → أرقام قديمة دخل بعدها حديث جديد). */
    private val SHIFT: Map<Int, List<Int>> = mapOf(
        3 to listOf(60, 176, 283, 324)
    )

    /** آخر رقم صحيح في كل كتاب بعد الفصل. */
    private val LAST: Map<Int, Int> = mapOf(1 to 42, 2 to 1896, 3 to 411)

    fun mapN(book: Int, n: Int): Int {
        val ps = SHIFT[book] ?: return n
        var s = 0
        for (p in ps) if (p < n) s++
        return n + s
    }

    fun valid(book: Int, n: Int): Boolean {
        val last = LAST[book] ?: return false
        return n in 1..last
    }

    data class Report(val moved: Int, val kept: Int, val parked: Int, val quizMoved: Int, val readerMoved: Int)

    fun report(ctx: Context): Report? {
        val s = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
            .getString("mig_split_v1_report", null) ?: return null
        val f = s.split(",")
        if (f.size != 5) return null
        return Report(f[0].toIntOrNull() ?: 0, f[1].toIntOrNull() ?: 0, f[2].toIntOrNull() ?: 0,
            f[3].toIntOrNull() ?: 0, f[4].toIntOrNull() ?: 0)
    }

    /** بيرجع Report لو اشتغل في النداء ده، وnull لو كان اتعمل قبل كده. */
    fun run(ctx: Context): Report? {
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        if (sp.getInt("mig_split_v1", 0) >= VERSION) return null

        var moved = 0
        var kept = 0
        var parked = 0

        // ١) سجلات الحفظ والمراجعة: b:<book>:<n>
        val writes = HashMap<String, String>()
        val removes = ArrayList<String>()
        for ((k, v) in sp.all) {
            if (!k.startsWith("b:") || v !is String) continue
            val parts = k.split(":")
            val book = parts.getOrNull(1)?.toIntOrNull()
            val n = parts.getOrNull(2)?.toIntOrNull()
            removes.add(k)
            if (book == null || n == null) {           // مفتاح مش سليم: يتحفظ زي ما هو
                writes["qm:$k"] = v
                parked++
                continue
            }
            val nn = mapN(book, n)
            if (!valid(book, nn)) {                    // مفيش حديث بالرقم ده: يتحفظ، ما يتمسحش
                writes["qm:$book:$n"] = v
                parked++
                continue
            }
            if (nn == n) kept++ else moved++
            writes["b:$book:$nn"] = v
        }
        if (removes.isNotEmpty() || writes.isNotEmpty()) {
            val e = sp.edit()
            removes.forEach { e.remove(it) }
            writes.forEach { (k, v) -> e.putString(k, v) }
            e.apply()
        }

        // ٢) سجلات الاختبار: r:<book>:<page>:<n>
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        var quizMoved = 0
        if (q.getInt("mig_split_v1", 0) < VERSION) {
            val qw = HashMap<String, String>()
            val qr = ArrayList<String>()
            for ((k, v) in q.all) {
                if (!k.startsWith("r:") || v !is String) continue
                val parts = k.split(":")
                val book = parts.getOrNull(1)?.toIntOrNull()
                val page = parts.getOrNull(2)?.toIntOrNull()
                val n = parts.getOrNull(3)?.toIntOrNull()
                qr.add(k)
                if (book == null || page == null || n == null) { qw["qm:$k"] = v; continue }
                val nn = mapN(book, n)
                if (!valid(book, nn)) { qw["qm:$book:$page:$n"] = v; continue }
                if (nn != n) quizMoved++
                qw["r:$book:$page:$nn"] = v
            }
            val e = q.edit()
            qr.forEach { e.remove(it) }
            qw.forEach { (k, v) -> e.putString(k, v) }
            e.putInt("mig_split_v1", VERSION)
            e.apply()
        }

        // ٣) موضع القراءة والعلامة في الكتب: last:<book> و mk:<book>
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)
        var readerMoved = 0
        if (r.getInt("mig_split_v1", 0) < VERSION) {
            val e = r.edit()
            for (book in listOf(1, 2, 3)) {
                for (prefix in listOf("last:", "mk:")) {
                    val key = "$prefix$book"
                    if (!r.contains(key)) continue
                    val n = r.getInt(key, 0)
                    if (n <= 0) continue
                    val nn = mapN(book, n)
                    if (!valid(book, nn)) { e.remove(key); e.putInt("qm:$key", n); continue }
                    if (nn != n) { readerMoved++; e.putInt(key, nn) }
                }
            }
            e.putInt("mig_split_v1", VERSION)
            e.apply()
        }

        val rep = Report(moved, kept, parked, quizMoved, readerMoved)
        sp.edit().putInt("mig_split_v1", VERSION)
            .putString("mig_split_v1_report", "${rep.moved},${rep.kept},${rep.parked},${rep.quizMoved},${rep.readerMoved}")
            .apply()
        return rep
    }
}
