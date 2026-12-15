package com.hazem.rafiqalsunnah

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** مفتاح سجل الحديث في الكتب الثلاثة: نطاق مستقل عن مفاتيح مجلدات المستخدم. */
fun bpkey(book: Int, n: Int): Long = 900000000L + book * 100000L + n

/** صف تسجيل واحد: حديث واحد في وضع «الحديث»، أو صفحة تطبيق كاملة في وضع «الصفحة». */
data class BookRow(
    val index: Int,
    val label: String,
    val sub: String,
    val hadiths: List<Int>,
    val rec: PageRec?,      // الحالة المشتقة للصفحة، أو سجل الحديث نفسه
    val partial: Boolean = false,
    val recorded: Int = 0,
    val total: Int = 0
)

/** يبني صفوف التسجيل حسب الوحدة المختارة. الصفحة نافذة على أحاديثها، لا سجل مستقل. */
fun bookRows(poolIn: List<QHadith>, book: Int, unit: String, per: Int, data: Map<Long, PageRec>, today: Long): List<BookRow> {
    val pool = poolIn.filter { it.n > 0 }   // سجلات «باب بلا حديث» مش صفوف تسجيل
    if (pool.isEmpty()) return emptyList()
    return if (unit == "page") {
        val out = ArrayList<BookRow>()
        var i = 0
        var page = 1
        while (i < pool.size) {
            val slice = pool.subList(i, minOf(i + per, pool.size))
            val nums = slice.map { it.n }
            val recs = nums.mapNotNull { data[bpkey(book, it)] }
            val mem = recs.maxOfOrNull { it.memAt }
            val live = recs.filter { !it.finished }
            val derived = if (recs.isEmpty()) null
                else PageRec(mem ?: 0L, live.minOfOrNull { it.lastRev } ?: (mem ?: 0L), if (live.isEmpty()) 0 else live.first().interval)
            out.add(
                BookRow(
                    index = page - 1,
                    label = "صفحة التطبيق " + num(page),
                    sub = "الأحاديث " + num(nums.first()) + "–" + num(nums.last()),
                    hadiths = nums,
                    rec = derived,
                    partial = recs.size in 1 until nums.size,
                    recorded = recs.size,
                    total = nums.size
                )
            )
            i += per
            page++
        }
        out
    } else {
        pool.mapIndexed { idx, h ->
            BookRow(
                index = idx,
                label = "الحديث " + num(h.n),
                sub = listOfNotNull(h.k.takeIf { it.isNotBlank() }, h.b.takeIf { it.isNotBlank() }).joinToString(" · "),
                hadiths = listOf(h.n),
                rec = data[bpkey(book, h.n)],
                recorded = if (data[bpkey(book, h.n)] != null) 1 else 0,
                total = 1
            )
        }
    }
}

/** شاشة تسجيل الحفظ والمراجعة على كتاب: نفس شاشة المجلدات، على الوحدة اللي اختارها. */
@Composable
fun BookRecordScreen(st: AppState, data: Map<Long, PageRec>, today: Long, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val book = st.readerBook
    val name = RawiCatalog.nameOf(book)
    val rp = remember { ReaderPrefs(ctx) }
    val unit = st.store.unit
    val per = rp.perPage
    // فلتر نصّي عام (اسم كتاب أو راوٍ أو كلمة في الحديث) — نفس فلتر «القراءة والحفظ»
    var filterQ by remember { mutableStateOf(rp.filter) }
    val rawPool = remember(book) { QuizData.readingForBook(ctx, book) }
    val allPool = remember(book, filterQ) {
        if (filterQ.isBlank()) rawPool else SearchIndex.search(ctx, book, filterQ)
    }
    val sections = remember(book) { RawiSections.of(ctx, book) }
    var secIdx by remember(book) { mutableStateOf(-1) }
    var secDlg by remember { mutableStateOf(false) }
    val pool = remember(book, secIdx) {
        if (secIdx < 0 || secIdx >= sections.size) allPool
        else {
            val sec = sections[secIdx]
            allPool.filter { it.k == sec.k && it.b == sec.b }
        }
    }
    val rows = remember(book, unit, per, st.tick, secIdx) { bookRows(pool, book, unit, per, data, today) }
    var selected by remember(book, unit) { mutableStateOf<Set<Int>>(emptySet()) }
    var menu by remember { mutableStateOf(false) }
    var selIv by remember(book) { mutableStateOf<Int?>(null) }
    var ivDlg by remember(book) { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var dragAnchor by remember(book) { mutableStateOf<Int?>(null) }
    var lastDragEnd by remember(book) { mutableStateOf(0L) }
    fun rowAt(y: Float): Int? {
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size } ?: return null
        val k = info.key as? String ?: return null
        return if (k.startsWith("r")) k.drop(1).toIntOrNull() else null
    }
    fun hadithsOf(sel: Set<Int>): List<Int> = sel.flatMap { rows.getOrNull(it)?.hadiths ?: emptyList() }
    AppBar(name, onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (unit == "page") "التسجيل بالصفحة · " + num(per) + " أحاديث في الصفحة"
                            else "التسجيل بالحديث",
                            fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark
                        )
                        Text(num(rows.size) + (if (unit == "page") " صفحة" else " حديثًا"), fontSize = 12.sp, color = SubText)
                        if (sections.size > 1) {
                            Spacer(Modifier.height(8.dp))
                            // صف صريح: ما الذي تسجّل فيه الآن، وكيف تغيّره
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(pal.line.copy(alpha = 0.35f))
                                .clickable { secDlg = true }.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.List, contentDescription = null, tint = pal.mem, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("نطاق التسجيل", fontSize = 12.sp, color = SubText)
                                    Text(
                                        if (secIdx < 0 || secIdx >= sections.size) "الكتاب كله · " + num(allPool.size) + " حديثًا"
                                        else (sections[secIdx].b.ifBlank { sections[secIdx].k }) + " · " + num(sections[secIdx].count) + " حديثًا",
                                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = TextDark, maxLines = 2
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("تغيير", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.mem)
                            }
                            Spacer(Modifier.height(2.dp))
                            Text("اختر بابًا واحدًا لتسجّل فيه وحده، أو اتركه على الكتاب كله.",
                                fontSize = 11.sp, color = SubText)
                            if (filterQ.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                    .background(pal.mem.copy(alpha = 0.14f))
                                    .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = pal.mem, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("فلتر: " + filterQ + " · " + num(allPool.count { it.n > 0 }) + " حديثًا",
                                        fontSize = 12.sp, fontWeight = FontWeight.Bold, color = pal.mem,
                                        maxLines = 1, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { rp.filter = ""; filterQ = "" }) { Text("مسح", fontSize = 12.sp) }
                                }
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "خيارات", tint = TextDark) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("تحديد الكل") }, onClick = {
                                selected = rows.indices.toSet(); menu = false
                            })
                            DropdownMenuItem(text = { Text("تحديد غير المحفوظ") }, onClick = {
                                selected = rows.filter { it.rec == null }.map { it.index }.toSet(); menu = false
                            })
                            DropdownMenuItem(text = { Text("إلغاء التحديد") }, onClick = { selected = emptySet(); menu = false })
                        }
                    }
                }
                if (selected.isNotEmpty()) Text("محدَّد: " + arUnit(selected.size, unit),
                    fontSize = 13.sp, color = tint(Color(0xFF1565C0)))
                else Text("اضغط مطوّلًا على صف ثم اسحب لتحديد عدة صفوف", fontSize = 12.sp, color = SubText)
            }
        }
        LazyColumn(Modifier.weight(1f).pointerInput(book, unit) {
            detectDragGesturesAfterLongPress(
                onDragStart = { off ->
                    val i = rowAt(off.y) ?: return@detectDragGesturesAfterLongPress
                    dragAnchor = i
                    selected = selected + i
                },
                onDrag = { change, _ ->
                    change.consume()
                    val a = dragAnchor ?: return@detectDragGesturesAfterLongPress
                    val i = rowAt(change.position.y) ?: return@detectDragGesturesAfterLongPress
                    selected = selected + (minOf(a, i)..maxOf(a, i)).toSet()
                },
                onDragEnd = { dragAnchor = null; lastDragEnd = System.currentTimeMillis() },
                onDragCancel = { dragAnchor = null; lastDragEnd = System.currentTimeMillis() }
            )
        }, state = listState) {
            items(count = rows.size, key = { i -> "r" + i }) { i ->
                val r = rows[i]
                val isSel = selected.contains(i)
                val selColor = tint(Color(0xFF1565C0))
                Row(Modifier.fillMaxWidth().background(if (isSel) selColor.copy(alpha = 0.08f) else CardBg)
                    .clickable {
                        if (System.currentTimeMillis() - lastDragEnd > 300) selected = if (isSel) selected - i else selected + i
                    }
                    .padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        when {
                            isSel -> Box(Modifier.size(22.dp).clip(CircleShape).background(selColor), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Check, contentDescription = "محدَّد", tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                            r.rec == null -> Box(Modifier.size(18.dp).clip(CircleShape).background(pal.none))
                            r.rec.overdue(today) -> Box(Modifier.size(18.dp).clip(CircleShape).background(pal.miss))
                            else -> Box(Modifier.size(18.dp).clip(CircleShape).background(pal.mem))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r.label, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        if (r.sub.isNotBlank()) Text(r.sub, fontSize = 12.sp, color = SubText, maxLines = 1)
                        if (r.rec != null) {
                            Row(Modifier.padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("تسجيل: " + fmtDate(r.rec.memAt), fontSize = 11.sp, color = pal.mem,
                                    modifier = Modifier.background(pal.mem.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (r.rec.finished) "المراجعة منتهية"
                                    else (if (r.rec.overdue(today)) "مستحق: " else "قادم: ") + fmtDate(r.rec.nextRev()),
                                    fontSize = 11.sp, color = pal.miss,
                                    modifier = Modifier.background(pal.miss.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                        .padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                                if (r.partial) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(num(r.recorded) + " من " + num(r.total), fontSize = 11.sp, color = SubText)
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = RowBg)
            }
            item { Spacer(Modifier.height(90.dp)) }
        }
        // بلا تحديد: آخر تسجيل في الكتاب كله (نفس منطق شاشتي المجلدات وكتبي)
        val lastReg = (if (selected.isNotEmpty()) hadithsOf(selected) else rows.flatMap { it.hadiths })
            .mapNotNull { data[bpkey(book, it)]?.memAt }.maxOrNull()
        Surface(shadowElevation = 8.dp, color = CardBg) {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(10.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("دورية المراجعة:", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Spacer(Modifier.width(8.dp))
                    Surface(color = pal.miss.copy(alpha = 0.12f), shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.clickable { ivDlg = true }) {
                        Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(ivLabel(selIv ?: st.store.defaultInterval), fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                color = pal.miss, textDecoration = TextDecoration.Underline)
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "مدة المراجعة", tint = pal.miss, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (selIv == null) { Spacer(Modifier.width(6.dp)); Text("(الافتراضي)", fontSize = 12.sp, color = SubText) }
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("تاريخ التسجيل:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SubText, maxLines = 1, softWrap = false)
                        Text(lastReg?.let { fmtDate(it) } ?: "—", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SubText, maxLines = 1, softWrap = false)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        val now = System.currentTimeMillis()
                        val days = selIv ?: st.store.defaultInterval
                        hadithsOf(selected).forEach { st.store.putBook(book, it, PageRec(now, now, days)) }
                        selected = emptySet(); st.bump()
                    }, enabled = selected.isNotEmpty(), modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = pal.mem)) { Text("حفظ") }
                    Button(onClick = {
                        val now = System.currentTimeMillis()
                        val days = selIv ?: st.store.defaultInterval
                        hadithsOf(selected).forEach { n ->
                            val r = st.store.getBook(book, n)
                            st.store.putBook(book, n, PageRec(r?.memAt ?: now, now, days))
                        }
                        selected = emptySet(); st.bump()
                    }, enabled = selected.isNotEmpty(), modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = pal.miss)) { Text("مراجعة") }
                    OutlinedButton(onClick = {
                        hadithsOf(selected).forEach { st.store.putBook(book, it, null) }
                        selected = emptySet(); st.bump()
                    }, enabled = selected.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("إزالة") }
                }
            }
        }
    }
    if (secDlg) {
        AlertDialog(
            onDismissRequest = { secDlg = false },
            title = { Text("اختَر الباب") },
            text = {
                Column(Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 420.dp).verticalScroll(rememberScrollState())) {
                    Column(Modifier.fillMaxWidth().clickable { secIdx = -1; secDlg = false }.padding(vertical = 10.dp)) {
                        Text("الكتاب كله", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        Text(num(allPool.size) + " حديثًا", fontSize = 12.sp, color = SubText)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
                    sections.forEachIndexed { i, sec ->
                        Column(Modifier.fillMaxWidth().clickable { secIdx = i; secDlg = false }.padding(vertical = 10.dp)) {
                            Text(
                                when {
                                    sec.b.isNotBlank() && sec.k.isNotBlank() -> sec.k + " · " + sec.b
                                    sec.b.isNotBlank() -> sec.b
                                    else -> sec.k
                                },
                                fontSize = 14.sp, color = TextDark, maxLines = 2
                            )
                            Text(num(sec.count) + " حديثًا", fontSize = 12.sp, color = SubText)
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { secDlg = false }) { Text("إغلاق") } }
        )
    }
    if (ivDlg) IntervalDialog(selIv, st.store.defaultInterval, onPick = { selIv = it; ivDlg = false }, onDismiss = { ivDlg = false })
}

// =====================  نطاق موحّد: كتاب/كتب/أبواب  =====================

/** نطاق واحد يستخدمه التسجيل والمقدّر معًا: مجموعة كتب، وداخل كل كتاب مجموعة أبواب.
 *  مجموعة كتب فاضية = كل الكتب، ومجموعة أبواب فاضية = الكتاب كله. */
data class ScopeSel(val books: Set<Int> = emptySet(), val babs: Map<Int, Set<String>> = emptyMap())

fun secKey(k: String, b: String): String = k + "\u0001" + b

fun ScopeSel.allows(bk: Int, k: String, b: String): Boolean {
    if (books.isNotEmpty() && !books.contains(bk)) return false
    val s = babs[bk]
    return s.isNullOrEmpty() || s.contains(secKey(k, b))
}

/** ملخّص النطاق بكلمات: ما الذي يشمله الآن. */
fun ScopeSel.summary(books: List<Pair<Int, String>>, sectionsOf: (Int) -> List<RawiSection>): String {
    val picked = if (books.isEmpty()) emptyList() else books.filter { this.books.contains(it.first) }
    if (this.books.isEmpty() || picked.size == books.size) return "كل الكتب الثلاثة"
    if (picked.size == 1) {
        val bk = picked.first()
        val secs = this.babs[bk.first].orEmpty()
        return if (secs.isEmpty()) bk.second + " كله"
        else bk.second + " · " + num(secs.size) + (if (secs.size == 1) " باب" else " أبواب")
    }
    return num(picked.size) + " كتب: " + picked.joinToString("، ") { it.second }
}

/** اختيار النطاق: كتاب أو أكثر، وداخل الكتاب باب أو أكثر. نفس الشكل في كل شاشة. */
@Composable
fun ScopeDialog(
    title: String,
    books: List<Pair<Int, String>>,
    sectionsOf: (Int) -> List<RawiSection>,
    sel: ScopeSel,
    onApply: (ScopeSel) -> Unit,
    onDismiss: () -> Unit
) {
    val pal = LocalPal.current
    var booksSel by remember { mutableStateOf(sel.books) }
    var babsSel by remember { mutableStateOf(sel.babs) }
    val allKey = "all"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                // كل الكتب
                Row(Modifier.fillMaxWidth().clickable {
                    booksSel = emptySet(); babsSel = emptyMap()
                }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = booksSel.isEmpty(), onCheckedChange = { booksSel = emptySet(); babsSel = emptyMap() })
                    Spacer(Modifier.width(4.dp))
                    Text("كل الكتب الثلاثة", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
                books.forEach { (bv, name) ->
                    val secs = remember(bv) { sectionsOf(bv) }
                    val on = booksSel.contains(bv)
                    Row(Modifier.fillMaxWidth().clickable {
                        booksSel = if (on) booksSel - bv else booksSel + bv
                        if (on) babsSel = babsSel - bv
                    }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = on, onCheckedChange = { v ->
                            booksSel = if (v) booksSel + bv else booksSel - bv
                            if (!v) babsSel = babsSel - bv
                        })
                        Spacer(Modifier.width(4.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            Text(if (secs.size <= 1) num(secs.sumOf { it.count }) + " حديثًا"
                                 else num(secs.size) + " بابًا · " + num(secs.sumOf { it.count }) + " حديثًا",
                                fontSize = 11.sp, color = SubText)
                        }
                    }
                    if (on && secs.size > 1) {
                        val chosen = babsSel[bv].orEmpty()
                        Column(Modifier.padding(start = 34.dp)) {
                            Row(Modifier.fillMaxWidth().clickable { babsSel = babsSel - bv }.padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = chosen.isEmpty(), onCheckedChange = { babsSel = babsSel - bv })
                                Spacer(Modifier.width(4.dp))
                                Text("كل أبواب " + name, fontSize = 13.sp, color = TextDark)
                            }
                            secs.forEach { s ->
                                val key = secKey(s.k, s.b)
                                val sOn = chosen.contains(key)
                                Row(Modifier.fillMaxWidth().clickable {
                                    babsSel = if (sOn) babsSel + (bv to (chosen - key)) else babsSel + (bv to (chosen + key))
                                }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = sOn, onCheckedChange = { v ->
                                        babsSel = if (v) babsSel + (bv to (chosen + key)) else babsSel + (bv to (chosen - key))
                                    })
                                    Spacer(Modifier.width(4.dp))
                                    Text(s.b.ifBlank { s.k }, fontSize = 12.sp, color = TextDark, maxLines = 2)
                                    Spacer(Modifier.width(6.dp))
                                    Text(num(s.count), fontSize = 11.sp, color = SubText)
                                }
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onApply(ScopeSel(booksSel, babsSel)) }) { Text("موافق", fontSize = 15.sp, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("إلغاء", fontSize = 15.sp) } }
    )
}
