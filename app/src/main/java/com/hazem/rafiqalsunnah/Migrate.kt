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

    /** 1.4.71: مواضع الإدراج اللي زحزحت الترقيم (بعد 60 و176 و283 و324). */
    private val SHIFT_V1: Map<Int, List<Int>> = mapOf(
        3 to listOf(60, 176, 283, 324)
    )

    /** 1.4.72: إدخالات جديدة — (بعد السجل، عدد الأحاديث المدخلة بعده). */
    private val INSERTS_V2: Map<Int, List<Pair<Int, Int>>> = mapOf(
        // رياض: فصل السجل ٤ إلى حديثين (جابر، أنس)
        2 to listOf(4 to 1),
        // عمدة: ١٦ حديثًا ناقصًا
        3 to listOf(32 to 1, 43 to 4, 61 to 1, 95 to 2, 158 to 1, 185 to 1,
            232 to 1, 337 to 1, 373 to 1, 375 to 1, 401 to 1, 410 to 1)
    )

    /** 1.4.76: إعادة ترتيب عمدة — حديث «تقطع اليد في ربع دينار» رجع مكانه في باب حد السرقة. */
    private val REORDER_V3: Map<Int, Int> = mapOf(
        349 to 357, 350 to 349, 351 to 350, 352 to 351, 353 to 352,
        354 to 353, 355 to 354, 356 to 355, 357 to 356
    )

    /** آخر رقم صحيح في كل كتاب بعد 1.4.77. */
    private val LAST: Map<Int, Int> = mapOf(1 to 42, 2 to 1897, 3 to 430)

    /**
     * المرحلة ٤ (1.4.77): ترقيم عمدة بقى مطابق للمطبوع ١:١ (٤٣٠ حديثًا).
     * من ترقيم 1.4.76 إلى ترقيم 1.4.77:
     *  - المدخل ٩٩ اتضاف بعد ٩٨، فكل رقم من ٩٩ لفوق +١.
     *  - وجبير بن مطعم والبراء بن عازب رجعوا مكانهم بعد أبي قتادة: ١٠٢←١٠٤، ١٠٣←١٠٥، ١٠٤←١٠٣.
     *  - والمطبوع ٣٣٨ (إن الرضاعة تحرم ما يحرم من الولادة) اتضاف، فمن ٣٣٧ لفوق +١ كمان.
     *  - والمطبوع ٣٩٤ (ألفاظ الشعبي عن عدي) اتضاف، فمن ٣٩٢ لفوق +١ كمان.
     */
    fun mapN4(book: Int, n: Int): Int {
        if (book != 3) return n
        return when {
            n < 99 -> n
            n <= 101 -> n + 1
            n == 102 -> 104
            n == 103 -> 105
            n == 104 -> 103
            n <= 336 -> n + 1
            n <= 391 -> n + 2
            else -> n + 3
        }
    }

    fun mapN(book: Int, n: Int): Int {
        val ps = SHIFT_V1[book] ?: return n
        var s = 0
        for (p in ps) if (p < n) s++
        return n + s
    }

    /** يطبّق إدخالات 1.4.72 على رقم من ترقيم 1.4.71. */
    fun mapN2(book: Int, n: Int): Int {
        var s = 0
        for ((p, c) in INSERTS_V2[book] ?: emptyList()) if (p < n) s += c
        return n + s
    }

    /** الرقم النهائي انطلاقًا من أي ترقيم قديم. */
    fun finalN(book: Int, n: Int, fromV1: Boolean): Int = mapN2(book, if (fromV1) mapN(book, n) else n)

    /** صلاحية الرقم بعد المرحلة ٦: رياض ١٨٩٦ (المراحل القديمة بتفضل على LAST القديم). */
    fun validFinal(book: Int, n: Int): Boolean {
        val last = if (book == 2) 1896 else (LAST[book] ?: return false)
        return n in 1..last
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
    private fun runV1(ctx: Context): Report? {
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

    /** المرحلة ٢ (1.4.72): إدخال ١٦ حديثًا في عمدة وترحيل أرقام المستخدم. */
    private fun runV2(ctx: Context): Boolean {
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)
        if (sp.getInt("mig_split_v2", 0) >= 2) return false
        var moved2 = 0; var kept2 = 0; var parked2 = 0; var quiz2 = 0; var reader2 = 0

        val w2 = HashMap<String, String>(); val r2 = ArrayList<String>()
        for ((k, v) in sp.all) {
            if (!k.startsWith("b:") || v !is String) continue
            val parts = k.split(":")
            val book = parts.getOrNull(1)?.toIntOrNull()
            val n = parts.getOrNull(2)?.toIntOrNull()
            r2.add(k)
            if (book == null || n == null) { w2["qm:$k"] = v; parked2++; continue }
            val nn = mapN2(book, n)
            if (!valid(book, nn)) { w2["qm:$book:$n"] = v; parked2++; continue }
            if (nn == n) kept2++ else moved2++
            w2["b:$book:$nn"] = v
        }
        val e = sp.edit(); r2.forEach { e.remove(it) }; w2.forEach { (k, v) -> e.putString(k, v) }; e.apply()

        val q2 = HashMap<String, String>(); val qr2 = ArrayList<String>()
        for ((k, v) in q.all) {
            if (!k.startsWith("r:") || v !is String) continue
            val parts = k.split(":")
            val book = parts.getOrNull(1)?.toIntOrNull()
            val page = parts.getOrNull(2)?.toIntOrNull()
            val n = parts.getOrNull(3)?.toIntOrNull()
            qr2.add(k)
            if (book == null || page == null || n == null) { q2["qm:$k"] = v; continue }
            val nn = mapN2(book, n)
            if (!valid(book, nn)) { q2["qm:$book:$page:$n"] = v; continue }
            if (nn != n) quiz2++
            q2["r:$book:$page:$nn"] = v
        }
        val qe = q.edit(); qr2.forEach { qe.remove(it) }; q2.forEach { (k, v) -> qe.putString(k, v) }; qe.apply()

        val re = r.edit()
        for (book in listOf(1, 2, 3)) for (prefix in listOf("last:", "mk:")) {
            val key = "$prefix$book"
            if (!r.contains(key)) continue
            val n = r.getInt(key, 0); if (n <= 0) continue
            val nn = mapN2(book, n)
            if (!valid(book, nn)) { re.remove(key); re.putInt("qm:$key", n); continue }
            if (nn != n) { reader2++; re.putInt(key, nn) }
        }
        re.apply()
        sp.edit().putInt("mig_split_v2", 2)
            .putString("mig_split_v2_report", "$moved2,$kept2,$parked2,$quiz2,$reader2").apply()
    
        return true
    }

    /** المرحلة ٣ (1.4.76): إعادة ترتيب ٩ سجلات في عمدة. */
    private fun runV3(ctx: Context): Boolean {
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)
        if (sp.getInt("mig_reorder_v3", 0) >= 3) return false
        val w = HashMap<String, String>(); val rm = ArrayList<String>()
        for ((k, v) in sp.all) {
            if (!k.startsWith("b:3:") || v !is String) continue
            val n = k.substring(4).toIntOrNull() ?: continue
            val nn = REORDER_V3[n] ?: continue
            rm.add(k); w["b:3:$nn"] = v
        }
        if (rm.isNotEmpty()) {
            val e = sp.edit(); rm.forEach { e.remove(it) }; w.forEach { (k, v) -> e.putString(k, v) }; e.apply()
        }
        val qw = HashMap<String, String>(); val qr = ArrayList<String>()
        for ((k, v) in q.all) {
            if (!k.startsWith("r:3:") || v !is String) continue
            val parts = k.split(":")
            val n = parts.getOrNull(3)?.toIntOrNull() ?: continue
            val nn = REORDER_V3[n] ?: continue
            qr.add(k); qw["r:3:${parts[2]}:$nn"] = v
        }
        if (qr.isNotEmpty()) {
            val e = q.edit(); qr.forEach { e.remove(it) }; qw.forEach { (k, v) -> e.putString(k, v) }; e.apply()
        }
        val re = r.edit()
        for (n in REORDER_V3.keys) {
            val key = "mk:3"
            val cur = r.getInt(key, 0)
            if (cur == n) re.putInt(key, REORDER_V3[n]!!)
        }
        re.apply()
        sp.edit().putInt("mig_reorder_v3", 3).apply()
        return true
    }

    /** المرحلة ٤ (1.4.77): مطابقة ترقيم عمدة لترقيم المطبوع (٤٣٠ حديثًا). */
    private fun runV4(ctx: Context): Boolean {
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)
        if (sp.getInt("mig_print_v4", 0) >= 4) return false

        val w = HashMap<String, String>(); val rm = ArrayList<String>()
        for ((k, v) in sp.all) {
            if (!k.startsWith("b:3:") || v !is String) continue
            val n = k.substring(4).toIntOrNull() ?: continue
            val nn = mapN4(3, n)
            rm.add(k)
            if (!valid(3, nn)) { w["qm:3:$n"] = v; continue }
            w["b:3:$nn"] = v
        }
        if (rm.isNotEmpty()) {
            val e = sp.edit(); rm.forEach { e.remove(it) }; w.forEach { (k, v) -> e.putString(k, v) }; e.apply()
        }

        val qw = HashMap<String, String>(); val qr = ArrayList<String>()
        for ((k, v) in q.all) {
            if (!k.startsWith("r:3:") || v !is String) continue
            val parts = k.split(":")
            val page = parts.getOrNull(2)?.toIntOrNull()
            val n = parts.getOrNull(3)?.toIntOrNull() ?: continue
            val nn = mapN4(3, n)
            qr.add(k)
            if (page == null || !valid(3, nn)) { qw["qm:3:$n"] = v; continue }
            qw["r:3:$page:$nn"] = v
        }
        if (qr.isNotEmpty()) {
            val e = q.edit(); qr.forEach { e.remove(it) }; qw.forEach { (k, v) -> e.putString(k, v) }; e.apply()
        }

        val re = r.edit()
        for (prefix in listOf("last:", "mk:")) {
            val key = "$prefix" + "3"
            if (!r.contains(key)) continue
            val n = r.getInt(key, 0); if (n <= 0) continue
            val nn = mapN4(3, n)
            if (!valid(3, nn)) { re.remove(key); re.putInt("qm:$key", n); continue }
            re.putInt(key, nn)
        }
        re.apply()
        sp.edit().putInt("mig_print_v4", 4).apply()
        return true
    }

    /** المرحلة ٥ (1.4.78): تبديل سجلَي عمدة ٦٧ و٦٨.
     *  المطبوع (ص٦١–٦٢): ٦٧ عائشة «لم يكن على شيء من النوافل أشد تعاهداً من ركعتي الفجر»،
     *  ثم «١٠- باب الأذان»، ثم ٦٨ أنس «أمر بلال أن يشفع الأذان». البنك كان معكوسًا،
     *  فسجل المستخدم تحت ٦٧ كان لنص ٦٨ والعكس — فبيتبدّلوا مع بعض بدل ما يضيع أي سجل.
     *  التحديد المحفوظ للأبواب (sel:p) مش متأثر: التحديد مش بيتحفظ أصلًا بين الجلسات.
     */
    private fun runV5(ctx: Context): Boolean {
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)
        if (sp.getInt("mig_swap_v5", 0) >= 5) return false

        val a = sp.getString("b:3:67", null)
        val b = sp.getString("b:3:68", null)
        if (a != null || b != null) {
            val e = sp.edit()
            if (b != null) e.putString("b:3:67", b) else e.remove("b:3:67")
            if (a != null) e.putString("b:3:68", a) else e.remove("b:3:68")
            e.apply()
        }

        val q67 = HashMap<String, String>()
        val q68 = HashMap<String, String>()
        for ((k, v) in q.all) {
            if (v !is String || !k.startsWith("r:3:")) continue
            val parts = k.split(":")
            val n = parts.getOrNull(3)?.toIntOrNull() ?: continue
            if (n == 67) q67[k] = v else if (n == 68) q68[k] = v
        }
        if (q67.isNotEmpty() || q68.isNotEmpty()) {
            val e = q.edit()
            q67.forEach { (k, _) -> e.remove(k) }
            q68.forEach { (k, _) -> e.remove(k) }
            q67.forEach { (k, v) -> e.putString("r:3:" + k.split(":")[2] + ":68", v) }
            q68.forEach { (k, v) -> e.putString("r:3:" + k.split(":")[2] + ":67", v) }
            e.apply()
        }

        val re = r.edit()
        for (key in listOf("mk:3", "last:3")) {
            if (!r.contains(key)) continue
            val cur = r.getInt(key, 0)
            when (cur) {
                67 -> re.putInt(key, 68)
                68 -> re.putInt(key, 67)
            }
        }
        re.apply()
        sp.edit().putInt("mig_swap_v5", 5).apply()
        return true
    }


    /** المرحلة ٦ (1.4.81): ترقيم رياض الصالحين بقى مطابق لدار السلام (١٨٩٦ حديثًا).
     *  السجل ٥ (رواية أنس في البخاري، إحالة بلا رقم) اندمج في آخر متن السجل ٤،
     *  فكل رقم من ٦ لفوق نقص ١، و٥ نفسه بيروح لـ٤. */
    fun mapN6(n: Int): Int = when {
        n <= 4 -> n
        n == 5 -> 4
        else -> n - 1
    }

    private fun runV6(ctx: Context): Boolean {
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)
        if (sp.getInt("mig_riyad_v6", 0) >= 6) return false

        // حفظ الحديث: b:2:n
        val w = HashMap<String, String>(); val rm = ArrayList<String>()
        val had4 = sp.getString("b:2:4", null) != null
        for ((k, v) in sp.all) {
            if (!k.startsWith("b:2:") || v !is String) continue
            val n = k.substring(4).toIntOrNull() ?: continue
            if (n <= 4) continue
            rm.add(k)
            if (n == 5) {
                // لو ٤ عنده حالته، حالة ٥ تتحفظ ولا تضيع؛ وإلا تنتقل لـ٤
                if (had4) w["qm:2:5"] = v else w["b:2:4"] = v
                continue
            }
            val nn = mapN6(n)
            if (!validFinal(2, nn)) { w["qm:2:$n"] = v; continue }
            w["b:2:$nn"] = v
        }
        if (rm.isNotEmpty()) {
            val e = sp.edit(); rm.forEach { e.remove(it) }; w.forEach { (k, v) -> e.putString(k, v) }; e.apply()
        }

        // علامات الاختبار: r:2:page:n
        val qw = HashMap<String, String>(); val qr = ArrayList<String>()
        val have4 = HashSet<String>()
        for ((k, v) in q.all) {
            if (!k.startsWith("r:2:") || v !is String) continue
            val parts = k.split(":")
            if (parts.getOrNull(3)?.toIntOrNull() == 4) have4.add(parts.getOrNull(2) ?: "")
        }
        for ((k, v) in q.all) {
            if (!k.startsWith("r:2:") || v !is String) continue
            val parts = k.split(":")
            val page = parts.getOrNull(2)?.toIntOrNull()
            val n = parts.getOrNull(3)?.toIntOrNull() ?: continue
            if (n <= 4) continue
            qr.add(k)
            if (page == null) { qw["qm:2:$n"] = v; continue }
            if (n == 5) {
                if (have4.contains(page.toString())) qw["qm:2:5:$page"] = v else qw["r:2:$page:4"] = v
                continue
            }
            val nn = mapN6(n)
            if (!validFinal(2, nn)) { qw["qm:2:$n"] = v; continue }
            qw["r:2:$page:$nn"] = v
        }
        if (qr.isNotEmpty()) {
            val e = q.edit(); qr.forEach { e.remove(it) }; qw.forEach { (k, v) -> e.putString(k, v) }; e.apply()
        }

        // آخر موضع وعلامة القارئ
        val re = r.edit()
        for (prefix in listOf("last:", "mk:")) {
            val key = prefix + "2"
            if (!r.contains(key)) continue
            val n = r.getInt(key, 0); if (n <= 4) continue
            val nn = mapN6(n)
            if (!validFinal(2, nn)) { re.remove(key); re.putInt("qm:$key", n); continue }
            re.putInt(key, nn)
        }
        re.apply()
        sp.edit().putInt("mig_riyad_v6", 6).apply()
        return true
    }


    /** المرحلة ٧ (1.4.81): عمدة — تدوير ٢٤١–٢٤٤ ليطابق المطبوع (ص١٦٤–١٦٥).
     *  المطبوع: ٢٤١ عائشة غنمًا · ٢٤٢ أبو هريرة بدنة · ٢٤٣ علي · ٢٤٤ زياد بن جبير.
     *  البنك كان: ٢٤١ أبو هريرة · ٢٤٢ علي · ٢٤٣ زياد · ٢٤٤ عائشة. */
    fun mapN7(n: Int): Int = when (n) {
        244 -> 241
        241 -> 242
        242 -> 243
        243 -> 244
        else -> n
    }

    private fun runV7(ctx: Context): Boolean {
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)
        if (sp.getInt("mig_umdat_v7", 0) >= 7) return false

        // حفظ الحديث: b:3:n — تبديل دوري، فنجمع الكل ثم نكتب
        val w = HashMap<String, String>(); val rm = ArrayList<String>()
        for ((k, v) in sp.all) {
            if (!k.startsWith("b:3:") || v !is String) continue
            val n = k.substring(4).toIntOrNull() ?: continue
            val nn = mapN7(n); if (nn == n) continue
            rm.add(k); w["b:3:$nn"] = v
        }
        if (rm.isNotEmpty()) {
            val e = sp.edit(); rm.forEach { e.remove(it) }; w.forEach { (k, v) -> e.putString(k, v) }; e.apply()
        }

        // علامات الاختبار: r:3:page:n
        val qw = HashMap<String, String>(); val qr = ArrayList<String>()
        for ((k, v) in q.all) {
            if (!k.startsWith("r:3:") || v !is String) continue
            val parts = k.split(":")
            val page = parts.getOrNull(2) ?: continue
            val n = parts.getOrNull(3)?.toIntOrNull() ?: continue
            val nn = mapN7(n); if (nn == n) continue
            qr.add(k); qw["r:3:$page:$nn"] = v
        }
        if (qr.isNotEmpty()) {
            val e = q.edit(); qr.forEach { e.remove(it) }; qw.forEach { (k, v) -> e.putString(k, v) }; e.apply()
        }

        val re = r.edit()
        for (prefix in listOf("last:", "mk:")) {
            val key = prefix + "3"
            if (!r.contains(key)) continue
            val n = r.getInt(key, 0); if (n <= 0) continue
            re.putInt(key, mapN7(n))
        }
        re.apply()
        sp.edit().putInt("mig_umdat_v7", 7).apply()
        return true
    }

    /** المرحلة ٨ (1.4.83): رياض — مطابقة ترقيم دار السلام ١:١.
     *  دخل حديث العرباض بن سارية مستقلًا برقم ٤٥٦ (كان ذيلًا ملزوقًا في آخر ٤٥٥)،
     *  فكل رقم ٤٥٦..٨٥٤ زاد ١. والسجل ٨٥٥ كان نسخة مختصرة من ٨٥٨ فاتحذف،
     *  وعلامات من كان على ٨٥٥ تروح لـ٨٥٨ (نفس الحديث). الباقي ما بيتحركش. */
    fun mapN8(n: Int): Int = when {
        n <= 455 -> n
        n in 456..854 -> n + 1
        n == 855 -> 858
        else -> n
    }

    private fun runV8(ctx: Context): Boolean {
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", Context.MODE_PRIVATE)
        val q = ctx.getSharedPreferences("rafiq_quiz", Context.MODE_PRIVATE)
        val r = ctx.getSharedPreferences("rafiq_reader", Context.MODE_PRIVATE)
        if (sp.getInt("mig_riyad_v8", 0) >= 8) return false

        // حفظ الحديث: b:2:n — الهدف مشغول فقط لو رقم قديم تاني بيستقر عليه (زي ٨٥٨ مع ٨٥٥)
        val olds = sp.all.keys.filter { it.startsWith("b:2:") }
            .mapNotNull { it.substring(4).toIntOrNull() }.toSet()
        fun takenBy(n: Int, nn: Int) = olds.any { it != n && mapN8(it) == nn }
        val w = HashMap<String, String>(); val rm = ArrayList<String>()
        for ((k, v) in sp.all) {
            if (!k.startsWith("b:2:") || v !is String) continue
            val n = k.substring(4).toIntOrNull() ?: continue
            val nn = mapN8(n); if (nn == n) continue
            rm.add(k)
            if (!validFinal(2, nn) || takenBy(n, nn)) { w["qm:2:$n"] = v; continue }
            w["b:2:$nn"] = v
        }
        if (rm.isNotEmpty()) {
            val e = sp.edit(); rm.forEach { e.remove(it) }; w.forEach { (k, v) -> e.putString(k, v) }; e.apply()
        }

        // علامات الاختبار: r:2:page:n
        val qw = HashMap<String, String>(); val qr = ArrayList<String>()
        // خريطة (صفحة ← أرقام قديمة) لمعرفة الهدف المشغول جوه نفس الصفحة
        val qOlds = HashMap<String, MutableSet<Int>>()
        for (k in q.all.keys) {
            if (!k.startsWith("r:2:")) continue
            val parts = k.split(":")
            val page = parts.getOrNull(2) ?: continue
            val n = parts.getOrNull(3)?.toIntOrNull() ?: continue
            qOlds.getOrPut(page) { HashSet() }.add(n)
        }
        for ((k, v) in q.all) {
            if (!k.startsWith("r:2:") || v !is String) continue
            val parts = k.split(":")
            val page = parts.getOrNull(2) ?: continue
            val n = parts.getOrNull(3)?.toIntOrNull() ?: continue
            val nn = mapN8(n); if (nn == n) continue
            qr.add(k)
            val taken = qOlds[page]?.any { it != n && mapN8(it) == nn } ?: false
            if (!validFinal(2, nn) || taken) { qw["qm:2:$page:$n"] = v; continue }
            qw["r:2:$page:$nn"] = v
        }
        if (qr.isNotEmpty()) {
            val e = q.edit(); qr.forEach { e.remove(it) }; qw.forEach { (k, v) -> e.putString(k, v) }; e.apply()
        }

        // آخر موضع وعلامة القارئ
        val re = r.edit()
        for (prefix in listOf("last:", "mk:")) {
            val key = prefix + "2"
            if (!r.contains(key)) continue
            val n = r.getInt(key, 0); if (n <= 0) continue
            val nn = mapN8(n); if (nn == n) continue
            if (!validFinal(2, nn)) { re.remove(key); re.putInt("qm:$key", n); continue }
            re.putInt(key, nn)
        }
        re.apply()
        sp.edit().putInt("mig_riyad_v8", 8).apply()
        return true
    }

    /** بيشغّل المراحل اللي لسه ما اتعملوش. بيرجع null لو مفيش حاجة اتعملت. */
    fun run(ctx: Context): Report? {
        val a = runV1(ctx)
        val b = runV2(ctx)
        val c = runV3(ctx)
        val d = runV4(ctx)
        val f = runV5(ctx)
        val g = runV6(ctx)
        val h7 = runV7(ctx)
        val i8 = runV8(ctx)
        if (a != null) return a
        return if (b || c || d || f || g || h7 || i8) Report(0, 0, 0, 0, 0) else null
    }
}
