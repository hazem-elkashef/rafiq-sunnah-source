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
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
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
    var msgBad by remember { mutableStateOf(false) }
    val books = remember(st.tick) { Books.list(ctx) }
    // استيراد ملف من الجهاز: الاسم وعدد الصفحات والنوع بيتقروا من الملف نفسه،
    // وبعد الحفظ بيفتح القارئ على طول — مفيش أي كتابة مطلوبة من المستخدم.
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? ->
        if (u != null) {
            when (val r = Books.importFile(ctx, u)) {
                is FileImport.Ok -> {
                    msgBad = false
                    msg = "تم استيراد «" + r.book.name + "» · " + num(r.book.pages) + " صفحة · " + Books.kindLabel(r.book.kind)
                    st.bump()
                    st.vol = r.book.id
                    st.jumpPage = 1
                    st.go(Scr.BookViewer)
                }
                is FileImport.Bad -> { msgBad = true; msg = r.why }
            }
        }
    }
    // وصل من «إضافة مجلد»: افتح نافذة الإضافة فورًا، مرة واحدة.
    LaunchedEffect(Unit) { if (st.addBook) { st.addBook = false; dlg = true } }
    AppBar("مجلداتي", onBack = onBack, icon = Icons.Default.Folder)
    // الشاشة كلها قائمة واحدة بتتسحب: كارت الاستيراد، ثم الكتب الثلاثة، ثم مجلداتك.
    // مفيش حاجة ثابتة فوق: الكتب بتطلع لفوق مع السحب زي أي عنصر تاني، والمجلدات المستوردة بتوصل كاملة.
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
                Column(Modifier.padding(14.dp)) {
                    Button(onClick = {
                        runCatching {
                            filePicker.launch(arrayOf("*/*"))
                        }
                    }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("استيراد ملف من الجهاز", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("PDF أو وورد (docx) أو صورة. يُحفظ الملف داخل التطبيق، ويمكنك قراءته وتكبيره دون إنترنت.",
                        fontSize = 13.sp, color = SubText)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { dlg = true }, modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("إضافة مجلد للتتبع", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("الاسم وعدد الصفحات فقط، دون ملف. للتسجيل والمراجعة على مجلد غير موجود لديك.",
                        fontSize = 13.sp, color = SubText)
                    if (msg.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(msg, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (msgBad) pal.miss else pal.mem)
                    }
                }
            }
        }
        // هذه الشاشة للتسجيل: كل بطاقة كتاب تفتح شاشة تسجيل الحفظ والمراجعة، لا القارئ.
        item { SectionHeader("الكتب الثلاثة · للتسجيل") }
        items(RawiCatalog.books.size) { i ->
            val bk = RawiCatalog.books[i]
            BookOpenCard(bk.v, bk.name) { st.readerBook = bk.v; st.go(Scr.BookRecord) }
            Spacer(Modifier.height(8.dp))
        }
        item { SectionHeader("مجلداتك") }
        if (books.isEmpty()) {
            item {
                Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
                    Column(Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("لا توجد مجلدات مضافة بعد", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        Text("الكتب الثلاثة متاحة دون إضافة شيء. إن كان لديك ملف PDF أو وورد أو صورة، فاضغط «استيراد ملف من الجهاز».", fontSize = 12.sp,
                            color = SubText, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp))
                    }
                }
            }
        } else {
            items(books.size) { i ->
                val b = books[i]
                Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).clickable {
                            st.vol = b.id
                            if (b.hasFile) { st.jumpPage = 1; st.go(Scr.BookViewer) } else st.go(Scr.BookPages)
                        }) {
                            Text(b.name, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                            Text(num(b.pages) + " صفحة · " + Books.kindLabel(b.kind), fontSize = 13.sp, color = SubText)
                        }
                        if (b.hasFile) {
                            TextButton(onClick = { st.vol = b.id; st.jumpPage = 1; st.go(Scr.BookViewer) }) {
                                Text("اقرأ", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        TextButton(onClick = { st.vol = b.id; st.go(Scr.BookPages) }) {
                            Text("تسجيل", fontSize = 14.sp, color = SubText)
                        }
                        IconButton(onClick = { del = b }) { Icon(Icons.Default.Delete, contentDescription = "حذف", tint = SubText, modifier = Modifier.size(20.dp)) }
                    }
                }
            }
        }
        item { Spacer(Modifier.fillMaxWidth().navigationBarsPadding().height(24.dp)) }
    }
    if (dlg) AddBookDialog(st) { dlg = false; msg = "" }
    val d = del
    if (d != null) {
        AlertDialog(
            onDismissRequest = { del = null },
            title = { Text("حذف المجلد") },
            text = { Text("سيُزال «" + d.name + "» من قائمتك. والصفحات التي سجّلتها سابقًا لن تُمسح.") },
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
                    Text("عدد الصفحات مقدَّر من الملف — عدّله إن كان مختلفًا.", fontSize = 13.sp, color = SubText)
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
                    if (b == null) err = "تعذّرت إضافة المجلد" else { st.bump(); onClose() }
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
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("المجلد غير موجود", color = SubText) }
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
                if (selected.isNotEmpty()) Text("محدَّد: " + arUnit(selected.size, "page"), fontSize = 13.sp, color = tint(Color(0xFF1565C0)))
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

/** إعدادات قراءة ملفات المستخدم: حجم خط الوورد، محفوظ في تفضيلات التطبيق. */
object BookReadStyle {
    val sizes = listOf(15f, 17f, 19f, 22f, 26f, 30f)
    val names = listOf("صغير", "عادي", "متوسط", "كبير", "كبير+", "الأكبر")
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("rafiq_app", Context.MODE_PRIVATE)
    fun sizeIndex(ctx: Context): Int = prefs(ctx).getInt("book_read_size", 1).coerceIn(0, sizes.size - 1)
    fun setSizeIndex(ctx: Context, i: Int) {
        prefs(ctx).edit().putInt("book_read_size", i.coerceIn(0, sizes.size - 1)).apply()
    }
}

/**
 * قارئ ملف المستخدم: PDF وصورة بيتكبّروا وبيتسحبوا بإصبعين، ووورد بخط بيتغيّر
 * وتمرير متصل مع فواصل الصفحات. كل حاجة جوه التطبيق ومن غير إنترنت.
 */
@Composable
fun BookViewerScreen(st: AppState, bookId: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    val kufi = LocalKufi.current
    val book = remember(bookId, st.tick) { Books.list(ctx).firstOrNull { it.id == bookId } }
    var page by remember(bookId) { mutableIntStateOf(st.jumpPage.coerceAtLeast(1)) }
    var zoom by remember(bookId) { mutableFloatStateOf(1f) }
    var panX by remember(bookId) { mutableFloatStateOf(0f) }
    var panY by remember(bookId) { mutableFloatStateOf(0f) }
    var fontIdx by remember { mutableIntStateOf(BookReadStyle.sizeIndex(ctx)) }
    var jumpDlg by remember { mutableStateOf(false) }
    var jumpText by remember { mutableStateOf("") }
    var bmPage by remember(bookId) { mutableIntStateOf(bookmarkPage(ctx, bookId)) }

    if (book == null || !book.hasFile) {
        AppBar(book?.name ?: "قراءة", onBack = onBack)
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text("هذا المجلد بلا ملف مرفق — التتبع بعدد الصفحات، ولا صفحات تُقرأ داخل التطبيق.",
                color = SubText, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        return
    }

    val f = remember(bookId, st.tick) { Books.file(ctx, book) }
    val isText = book.kind != "pdf" && book.kind != "img"
    fun resetZoom() { zoom = 1f; panX = 0f; panY = 0f }

    AppBar(book.name, onBack = onBack)
    Column(Modifier.fillMaxSize()) {
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth(), shadowElevation = 1.dp) {
            Column {
                // شريط التحكم: التالي يمين · رقم الصفحة في الوسط كزر مستقل · السابق شمال
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!isText) {
                        TextButton(onClick = { if (page < book.pages) { page += 1; resetZoom() } }, enabled = page < book.pages) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("التالي", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Box(Modifier.clip(RoundedCornerShape(20.dp)).background(RowBg)
                            .border(1.dp, LineCol, RoundedCornerShape(20.dp))
                            .clickable { jumpText = page.toString(); jumpDlg = true }
                            .padding(horizontal = 16.dp, vertical = 7.dp)) {
                            Text(
                                if (book.pages <= 1) "صفحة واحدة" else "صفحة " + num(page) + " من " + num(book.pages),
                                fontSize = 15.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        }
                    }
                    if (!isText) {
                        TextButton(onClick = { if (page > 1) { page -= 1; resetZoom() } }, enabled = page > 1) {
                            Text("السابق", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                    } else {
                        IconButton(onClick = {
                            fontIdx = (fontIdx - 1).coerceAtLeast(0); BookReadStyle.setSizeIndex(ctx, fontIdx)
                        }, enabled = fontIdx > 0) {
                            Icon(Icons.Default.Remove, contentDescription = "تصغير الخط", tint = if (fontIdx > 0) TextDark else SubText)
                        }
                        IconButton(onClick = {
                            fontIdx = (fontIdx + 1).coerceAtMost(BookReadStyle.sizes.size - 1); BookReadStyle.setSizeIndex(ctx, fontIdx)
                        }, enabled = fontIdx < BookReadStyle.sizes.size - 1) {
                            Icon(Icons.Default.Add, contentDescription = "تكبير الخط",
                                tint = if (fontIdx < BookReadStyle.sizes.size - 1) TextDark else SubText)
                        }
                    }
                }
                if (!isText) {
                    HorizontalDivider(color = LineCol, modifier = Modifier.padding(horizontal = 12.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        // الزوم: + على اليمين و− على الشمال، كل واحد في كادر مستقل وبينهم فاصل صغير
                        ZoomBtn(Icons.Default.Add) { zoom = (zoom + 0.4f).coerceAtMost(6f) }
                        Spacer(Modifier.width(8.dp))
                        ZoomBtn(Icons.Default.Remove) {
                            zoom = (zoom - 0.4f).coerceAtLeast(1f)
                            if (zoom <= 1f) { panX = 0f; panY = 0f }
                        }
                        Spacer(Modifier.weight(1f))
                        // علم الموضع: بيحفظ رقم الصفحة الحالية للملف ده، ولكل ملف موضعه
                        BarBtn(icon = Icons.Default.BookmarkBorder, label = "علم موضع", filled = false, enabled = true) {
                            setBookmarkPage(ctx, bookId, page)
                            bmPage = page
                        }
                        Spacer(Modifier.width(8.dp))
                        // الرجوع للموضع المحفوظ
                        BarBtn(icon = Icons.Default.Restore,
                            label = if (bmPage > 0) "موضعي ص " + num(bmPage) else "موضعي",
                            filled = bmPage > 0, enabled = bmPage > 0) {
                            if (bmPage > 0) { page = bmPage; resetZoom() }
                        }
                    }
                }
            }
        }

        when (book.kind) {
            "pdf" -> {
                val bmp by produceState<Bitmap?>(initialValue = null, bookId, page) {
                    value = withContext(Dispatchers.IO) { renderPdfPage(f, page - 1) }
                }
                val b = bmp
                if (b == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("جارٍ التجهيز…", color = SubText) }
                } else {
                    Box(Modifier.fillMaxSize().background(pal.bg).clipToBounds()
                        .pointerInput(bookId, page) {
                            detectTransformGestures { _, pan, z, _ ->
                                val nz = (zoom * z).coerceIn(1f, 6f)
                                if (nz <= 1.001f) { panX = 0f; panY = 0f } else { panX += pan.x; panY += pan.y }
                                zoom = nz
                            }
                        }, contentAlignment = Alignment.Center) {
                        Image(b.asImageBitmap(), contentDescription = null,
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                scaleX = zoom; scaleY = zoom; translationX = panX; translationY = panY
                            }, contentScale = ContentScale.Fit)
                    }
                }
            }
            "img" -> {
                val bmp by produceState<Bitmap?>(initialValue = null, bookId) {
                    value = withContext(Dispatchers.IO) { decodeImage(f) }
                }
                val b = bmp
                if (b == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("جارٍ التجهيز…", color = SubText) }
                } else {
                    Box(Modifier.fillMaxSize().background(pal.bg).clipToBounds()
                        .pointerInput(bookId) {
                            detectTransformGestures { _, pan, z, _ ->
                                val nz = (zoom * z).coerceIn(1f, 6f)
                                if (nz <= 1.001f) { panX = 0f; panY = 0f } else { panX += pan.x; panY += pan.y }
                                zoom = nz
                            }
                        }, contentAlignment = Alignment.Center) {
                        Image(b.asImageBitmap(), contentDescription = null,
                            modifier = Modifier.fillMaxSize().graphicsLayer {
                                scaleX = zoom; scaleY = zoom; translationX = panX; translationY = panY
                            }, contentScale = ContentScale.Fit)
                    }
                }
            }
            else -> {
                val pages = remember(bookId, st.tick) { Books.docxPagesText(f, Books.linesPerPage(ctx)) }
                val fs = BookReadStyle.sizes[fontIdx]
                LazyColumn(Modifier.fillMaxSize().background(pal.bg)) {
                    items(count = pages.size) { idx ->
                        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                            if (pages.size > 1) {
                                Text("— صفحة " + num(idx + 1) + " —", fontSize = 12.sp, color = SubText,
                                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp))
                            }
                            val lines = pages[idx]
                            if (lines.isEmpty()) {
                                Text("لا يوجد نص في هذه الصفحة من الملف", color = SubText, fontSize = 14.sp)
                            } else {
                                lines.forEach { ln ->
                                    Text(ln, fontSize = fs.sp, lineHeight = (fs * 1.9f).sp, color = pal.text,
                                        textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(40.dp)) }
                }
            }
        }
    }

    if (jumpDlg) {
        AlertDialog(
            onDismissRequest = { jumpDlg = false },
            title = { Text("انتقل إلى صفحة", fontFamily = kufi) },
            text = {
                OutlinedTextField(value = jumpText, onValueChange = { jumpText = it.filter { c -> c.isDigit() } },
                    singleLine = true, label = { Text("رقم الصفحة") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    val n = jumpText.toIntOrNull()
                    if (n != null && n in 1..book.pages) { page = n; resetZoom() }
                    jumpDlg = false
                }) { Text("انتقال") }
            },
            dismissButton = { TextButton(onClick = { jumpDlg = false }) { Text("إلغاء") } })
    }
}

/** موضع محفوظ لكل ملف: رقم الصفحة، في إعدادات الكتب نفسها. */
private fun bookmarkPage(ctx: android.content.Context, bookId: Int): Int =
    ctx.getSharedPreferences("rafiq_books", android.content.Context.MODE_PRIVATE).getInt("bm:" + bookId, 0)

private fun setBookmarkPage(ctx: android.content.Context, bookId: Int, page: Int) {
    ctx.getSharedPreferences("rafiq_books", android.content.Context.MODE_PRIVATE).edit()
        .putInt("bm:" + bookId, page).apply()
}

/** زر نصّي في شريط التحكم: معبّى أخضر لما يكون فعّال، وإطار فاتح لما يكون معطّل. */
@Composable
private fun BarBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String,
                   filled: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val pal = LocalPal.current
    val bg = if (filled) pal.mem else RowBg
    val fg = if (!enabled) Color(0xFFB0AAA0) else if (filled) Color.White else TextDark
    Row(Modifier.clip(RoundedCornerShape(12.dp)).background(bg)
        .border(1.dp, if (filled) pal.mem else LineCol, RoundedCornerShape(12.dp))
        .clickable(enabled = enabled) { onClick() }
        .padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = fg)
    }
}

/** زر تكبير/تصغير في كادر مستقل، بنفس شكل أزرار الشريط. */
@Composable
private fun ZoomBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(RowBg)
        .border(1.dp, LineCol, RoundedCornerShape(12.dp)).clickable { onClick() },
        contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = TextDark, modifier = Modifier.size(22.dp))
    }
}

private fun renderPdfPage(f: java.io.File, index: Int): Bitmap? = runCatching {
    if (!f.exists()) return null
    ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
        PdfRenderer(pfd).use { r ->
            if (index < 0 || index >= r.pageCount) return null
            r.openPage(index).use { pg ->
                val w = 1600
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
    while (bounds.outWidth / sample > 2400) sample *= 2
    BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
}.getOrNull()
