package com.hazem.rafiqalsunnah

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun displayName(ctx: Context, uri: Uri): String = runCatching {
    ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (i >= 0 && c.moveToFirst()) c.getString(i) else null
    }
}.getOrNull() ?: ""

/** شاشة «مجلداتي»: مجلدات المستخدم (اسم + عدد صفحات + ملف اختياري). */
@Composable
fun BooksScreen(st: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    var dlg by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<Book?>(null) }
    var msg by remember { mutableStateOf("") }
    val books = remember(st.tick) { Books.list(ctx) }
    // وصل من «إضافة مجلد»: افتح نافذة الإضافة فورًا، مرة واحدة.
    LaunchedEffect(Unit) { if (st.addBook) { st.addBook = false; dlg = true } }
    AppBar("مجلداتي", onBack = onBack, icon = Icons.Default.Folder)
    Column(Modifier.fillMaxSize()) {
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
            Column(Modifier.padding(14.dp)) {
                Button(onClick = { dlg = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إضافة مجلد", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text("اسم من اختيارك وعدد صفحات. الملف اختياري: لو رفعته تقدر تقراه جوه التطبيق، ولو ما رفعتوش التتبع شغال عادي.",
                    fontSize = 13.sp, color = SubText)
                if (msg.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text(msg, fontSize = 13.sp, color = pal.miss) }
            }
        }
        // هذه الشاشة للتسجيل: كل بطاقة كتاب تفتح شاشة تسجيل الحفظ والمراجعة، لا القارئ.
        SectionHeader("الكتب الثلاثة · للتسجيل")
        RawiCatalog.books.forEach { bk ->
            BookOpenCard(bk.v, bk.name) { st.readerBook = bk.v; st.go(Scr.BookRecord) }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(4.dp))
        SectionHeader("مجلداتك")
        if (books.isEmpty()) {
            Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
                Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("مفيش مجلدات من عندك لسه", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                    Text("الكتب الثلاثة فوق شغالة من غير ما تضيف حاجة. لو عندك ملف، اضغط «إضافة مجلد».", fontSize = 12.sp,
                        color = SubText, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().weight(1f).navigationBarsPadding()) {
                items(count = books.size) { i ->
                    val b = books[i]
                    Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f).clickable { st.vol = b.id; st.go(Scr.BookPages) }) {
                                Text(b.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                                Text(num(b.pages) + " صفحة · " + Books.kindLabel(b.kind), fontSize = 13.sp, color = SubText)
                            }
                            IconButton(onClick = { del = b }) { Icon(Icons.Default.Delete, contentDescription = "حذف", tint = SubText, modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
            }
        }
    }
    if (dlg) AddBookDialog(st) { dlg = false; msg = "" }
    val d = del
    if (d != null) {
        AlertDialog(
            onDismissRequest = { del = null },
            title = { Text("حذف المجلد") },
            text = { Text("هيتشال «" + d.name + "» من قائمتك. الصفحات اللي سجلتها قبل كده مش هتتمسح.") },
            confirmButton = { TextButton(onClick = { Books.remove(ctx, d.id); del = null; st.bump() }) { Text("حذف") } },
            dismissButton = { TextButton(onClick = { del = null }) { Text("إلغاء") } }
        )
    }
}

/** إضافة مجلد: الاسم وعدد الصفحات مطلوبين، والملف اختياري. */
@Composable
private fun AddBookDialog(st: AppState, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf("") }
    var pages by remember { mutableStateOf("") }
    var uri by remember { mutableStateOf<Uri?>(null) }
    var fileName by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            uri = u
            fileName = displayName(ctx, u)
            if (name.isBlank()) name = fileName.substringBeforeLast('.')
            val sug = Books.suggestedPages(ctx, u)
            if (sug > 0) pages = sug.toString()
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("مجلد جديد") },
        text = {
            Column(Modifier.height(320.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text("الاسم") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = pages, onValueChange = { pages = it.filter { ch -> ch.isDigit() } }, singleLine = true,
                    label = { Text("عدد الصفحات") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = {
                    picker.launch(arrayOf(
                        "application/pdf",
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "image/*"))
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (uri == null) "إرفاق ملف (اختياري)" else "تغيير الملف")
                }
                if (uri != null) {
                    Spacer(Modifier.height(6.dp))
                    Text("مرفق: " + fileName, fontSize = 13.sp, color = SubText)
                    Text("عدد الصفحات مقدَّر من الملف — عدّله لو مختلف.", fontSize = 13.sp, color = SubText)
                }
                if (err.isNotBlank()) { Spacer(Modifier.height(6.dp)); Text(err, fontSize = 13.sp, color = LocalPal.current.miss) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val n = pages.toIntOrNull() ?: 0
                if (name.isBlank()) { err = "اكتب اسم المجلد" }
                else if (n <= 0) { err = "اكتب عدد الصفحات" }
                else {
                    val b = Books.add(ctx, name, n, uri)
                    if (b == null) err = "مش عارف أضيف المجلد" else { st.bump(); onClose() }
                }
            }) { Text("إضافة") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("إلغاء") } }
    )
}

/** تسجيل الحفظ والمراجعة على مجلد المستخدم: نفس شاشة مجلدات الشيخ بالظبط —
 *  كل صفحة وتاريخها: المحفوظ بالأخضر بتاريخ تسجيله، والمستحق للمراجعة بالأحمر بتاريخها،
 *  ونفس اختيار دورية المراجعة ونفس أزرار الحفظ والمراجعة والإزالة. */
@Composable
fun BookPagesScreen(st: AppState, data: Map<Long, PageRec>, today: Long, bookId: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val book = remember(bookId, st.tick) { Books.list(ctx).firstOrNull { it.id == bookId } }
    val pages = book?.pages ?: 0
    var selected by remember(bookId) { mutableStateOf(st.preSel.filter { it in 1..pages }.toSet()) }
    var fromDue by remember(bookId) { mutableStateOf(st.preSel.isNotEmpty()) }
    LaunchedEffect(bookId) { st.preSel = emptySet() }
    var menu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var dragAnchor by remember(bookId) { mutableStateOf<Int?>(null) }
    var lastDragEnd by remember(bookId) { mutableStateOf(0L) }
    var selIv by remember(bookId) { mutableStateOf<Int?>(null) }
    var ivDlg by remember(bookId) { mutableStateOf(false) }
    fun pageAt(y: Float): Int? {
        val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { y >= it.offset && y < it.offset + it.size } ?: return null
        val k = info.key as? String ?: return null
        return if (k.startsWith("p")) k.drop(1).toIntOrNull() else null
    }
    if (book == null) {
        AppBar("مجلد", onBack = onBack)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("المجلد مش موجود", color = SubText) }
        return
    }
    AppBar(book.name, onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(num(book.pages) + " صفحة · " + Books.kindLabel(book.kind), fontSize = 14.sp, color = SubText,
                        modifier = Modifier.weight(1f))
                    if (book.hasFile) {
                        TextButton(onClick = {
                            st.vol = bookId
                            st.jumpPage = (if (selected.size == 1) selected.first() else 1)
                            st.go(Scr.BookViewer)
                        }) { Text("اقرأ", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "خيارات", tint = TextDark) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("تحديد كل الصفحات") }, onClick = { selected = (1..book.pages).toSet(); menu = false })
                            DropdownMenuItem(text = { Text("تحديد غير المحفوظ") }, onClick = {
                                selected = (1..book.pages).filter { data[pkey(bookId, it)] == null }.toSet(); menu = false
                            })
                            DropdownMenuItem(text = { Text("إلغاء التحديد") }, onClick = { selected = emptySet(); menu = false })
                        }
                    }
                }
                if (fromDue && selected.isNotEmpty()) Text("الصفحات المستحقة محدَّدة — راجعها ثم اضغط «مراجعة» تحت",
                    fontSize = 12.sp, color = pal.miss, modifier = Modifier.padding(bottom = 3.dp))
                if (selected.isNotEmpty()) Text("محدَّد: ${num(selected.size)} صفحة", fontSize = 13.sp, color = tint(Color(0xFF1565C0)))
                else Text("اضغط مطوّلًا على صفحة ثم اسحب لتحديد عدة صفحات", fontSize = 12.sp, color = SubText)
            }
        }
        LazyColumn(Modifier.weight(1f).pointerInput(bookId) {
            detectDragGesturesAfterLongPress(
                onDragStart = { off ->
                    val p = pageAt(off.y) ?: return@detectDragGesturesAfterLongPress
                    dragAnchor = p
                    selected = selected + p
                },
                onDrag = { change, _ ->
                    change.consume()
                    val a = dragAnchor ?: return@detectDragGesturesAfterLongPress
                    val p = pageAt(change.position.y) ?: return@detectDragGesturesAfterLongPress
                    selected = selected + (minOf(a, p)..maxOf(a, p)).toSet()
                },
                onDragEnd = { dragAnchor = null; lastDragEnd = System.currentTimeMillis() },
                onDragCancel = { dragAnchor = null; lastDragEnd = System.currentTimeMillis() }
            )
        }, state = listState) {
            items(count = book.pages, key = { idx -> "p" + (idx + 1) }) { idx ->
                val p = idx + 1
                val r = data[pkey(bookId, p)]
                val isSel = selected.contains(p)
                val selColor = tint(Color(0xFF1565C0))
                Row(Modifier.fillMaxWidth().background(if (isSel) selColor.copy(alpha = 0.08f) else CardBg)
                    .clickable {
                        if (System.currentTimeMillis() - lastDragEnd > 300) selected = if (isSel) selected - p else selected + p
                    }
                    .padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                        when {
                            isSel -> Box(Modifier.size(22.dp).clip(CircleShape).background(selColor), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Check, contentDescription = "محدَّد", tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                            r == null -> Box(Modifier.size(18.dp).clip(CircleShape).border(1.5.dp, pal.none, CircleShape))
                            r.overdue(today) -> Box(Modifier.size(18.dp).clip(CircleShape).background(pal.miss))
                            else -> Box(Modifier.size(18.dp).clip(CircleShape).background(pal.mem))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text((if (r != null && r.overdue(today)) "⚠ " else "") + "صفحة ${num(p)}", fontSize = 15.sp, modifier = Modifier.weight(0.7f))
                    if (r != null) {
                        Box(Modifier.weight(1.5f).padding(start = 4.dp)) {
                            Text(if (r.finished) "المراجعة منتهية" else (if (r.overdue(today)) "مستحق مراجعة: " else "المراجعة القادمة: ") + fmtDate(r.nextRev()),
                                fontSize = 10.sp, maxLines = 2, color = pal.miss,
                                modifier = Modifier.background(pal.miss.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp))
                        }
                        Box(Modifier.weight(1.3f).padding(start = 4.dp)) {
                            Text("تسجيل: " + fmtDate(r.memAt), fontSize = 10.sp, maxLines = 2, color = pal.mem,
                                modifier = Modifier.background(pal.mem.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                                    .padding(horizontal = 4.dp, vertical = 2.dp))
                        }
                    }
                }
                HorizontalDivider(color = RowBg)
            }
            item { Spacer(Modifier.height(90.dp)) }
        }
        val lastReg = (if (selected.isNotEmpty()) selected.toList() else (1..book.pages).toList())
            .mapNotNull { data[pkey(bookId, it)]?.memAt }.maxOrNull()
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
                            Icon(Icons.Default.ArrowDropDown, contentDescription = "اختيار مدة المراجعة",
                                tint = pal.miss, modifier = Modifier.size(20.dp))
                        }
                    }
                    if (selIv == null) {
                        Spacer(Modifier.width(6.dp))
                        Text("(الافتراضي)", fontSize = 12.sp, color = SubText)
                    }
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("تاريخ التسجيل:", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = SubText,
                            maxLines = 1, softWrap = false)
                        Text(lastReg?.let { fmtDate(it) } ?: "—", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            color = SubText, maxLines = 1, softWrap = false)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { memorize(st, bookId, selected.toList(), selIv); selected = emptySet() }, enabled = selected.isNotEmpty(),
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.mem)) { Text("حفظ") }
                    Button(onClick = { reviewPages(st, bookId, selected.toList(), selIv); selected = emptySet() }, enabled = selected.isNotEmpty(),
                        modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = pal.miss)) { Text("مراجعة") }
                    OutlinedButton(onClick = { clearPages(st, bookId, selected.toList()); selected = emptySet() }, enabled = selected.isNotEmpty(),
                        modifier = Modifier.weight(1f)) { Text("إزالة") }
                }
            }
        }
    }
    if (ivDlg) IntervalDialog(selIv, st.store.defaultInterval, onPick = { selIv = it; ivDlg = false }, onDismiss = { ivDlg = false })
}

/** قارئ صفحة من ملف المجلد المرفق: PDF أو صورة أو نص وورد. */
@Composable
fun BookViewerScreen(st: AppState, bookId: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val book = remember(bookId, st.tick) { Books.list(ctx).firstOrNull { it.id == bookId } }
    var page by remember(bookId) { mutableStateOf(st.jumpPage.coerceAtLeast(1)) }
    if (book == null || !book.hasFile) {
        AppBar(book?.name ?: "قراءة", onBack = onBack)
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("المجلد ده من غير ملف مرفق — التتبع شغال بعدد الصفحات، ومفيش صفحات تتقرا جوه التطبيق.",
                color = SubText, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        return
    }
    val f = remember(bookId, st.tick) { Books.file(ctx, book) }
    AppBar(book.name, onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { if (page > 1) page -= 1 }, enabled = page > 1) { Text("السابق") }
                Text("صفحة " + num(page) + " من " + num(book.pages), fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
                TextButton(onClick = { if (page < book.pages) page += 1 }, enabled = page < book.pages) { Text("التالي") }
            }
        }
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            when (book.kind) {
                "pdf" -> {
                    val bmp by produceState<Bitmap?>(initialValue = null, bookId, page) {
                        value = withContext(Dispatchers.IO) { renderPdfPage(f, page - 1) }
                    }
                    val b = bmp
                    if (b == null) Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) { Text("بيتجهّز…", color = SubText) }
                    else Image(b.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                }
                "img" -> {
                    val bmp by produceState<Bitmap?>(initialValue = null, bookId) {
                        value = withContext(Dispatchers.IO) { decodeImage(f) }
                    }
                    val b = bmp
                    if (b == null) Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) { Text("بيتجّهز…", color = SubText) }
                    else Image(b.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
                }
                else -> {
                    val pages = remember(bookId) { Books.docxPagesText(f, Books.linesPerPage(ctx)) }
                    val lines = pages.getOrNull(page - 1) ?: emptyList()
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        lines.forEach { ln -> Text(ln, fontSize = 17.sp, color = TextDark, modifier = Modifier.padding(bottom = 8.dp)) }
                        if (lines.isEmpty()) Text("مفيش نص في الصفحة دي من الملف", color = SubText)
                    }
                }
            }
        }
    }
}

private fun renderPdfPage(f: java.io.File, index: Int): Bitmap? = runCatching {
    if (!f.exists()) return null
    ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { r ->
            if (index < 0 || index >= r.pageCount) return null
            r.openPage(index).use { pg ->
                val w = 1400
                val h = (w.toFloat() * pg.height / pg.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(AColor.WHITE)
                pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }
    }
}.getOrNull()

private fun decodeImage(f: java.io.File): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(f.absolutePath, bounds)
    var sample = 1
    while (bounds.outWidth / sample > 2000) sample *= 2
    BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()
