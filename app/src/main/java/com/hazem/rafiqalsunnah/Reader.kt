@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.hazem.rafiqalsunnah

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

const val TELEGRAM_URL = "https://t.me/sawtiaat7"

object Library {
    fun volFile(ctx: Context, vol: Int): File = File(File(ctx.filesDir, "vols").apply { mkdirs() }, "v%02d.pdf".format(vol))
    fun hasAsset(ctx: Context, vol: Int): Boolean {
        val name = "v%02d.pdf".format(vol)
        val opened = runCatching { ctx.assets.open("vols/$name").use { it.read() >= 0 } }.getOrDefault(false)
        return opened || runCatching { ctx.assets.list("vols")?.contains(name) == true }.getOrDefault(false)
    }
    fun versionName(ctx: Context): String = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?" }.getOrDefault("?")
    fun isReady(ctx: Context, vol: Int): Boolean = volFile(ctx, vol).let { it.exists() && it.length() > 0 }
    fun isAvailable(ctx: Context, vol: Int): Boolean = isReady(ctx, vol) || hasAsset(ctx, vol)

    /** copies the bundled PDF to private storage the first time (PdfRenderer needs a real file) */
    suspend fun prepare(ctx: Context, vol: Int): Boolean = withContext(Dispatchers.IO) {
        val f = volFile(ctx, vol)
        if (f.exists() && f.length() > 0) return@withContext true
        if (!hasAsset(ctx, vol)) return@withContext false
        val tmp = File(f.parentFile, f.name + ".tmp")
        runCatching {
            ctx.assets.open("vols/" + f.name).use { i -> tmp.outputStream().use { o -> i.copyTo(o, 256 * 1024) } }
            tmp.renameTo(f)
        }.onFailure { tmp.delete() }
        f.exists() && f.length() > 0
    }

    suspend fun importFrom(ctx: Context, vol: Int, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val f = volFile(ctx, vol)
        val tmp = File(f.parentFile, f.name + ".tmp")
        runCatching {
            ctx.contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { o -> i.copyTo(o, 256 * 1024) } }
            // must open as a PDF before we accept it
            ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { PdfRenderer(it).close() }
            f.delete(); tmp.renameTo(f)
        }.onFailure { tmp.delete() }.isSuccess && f.exists()
    }
}

class PdfDoc(file: File) {
    private val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(pfd)
    private val lock = Mutex()
    val pageCount: Int = renderer.pageCount
    private val cache = object : LruCache<String, Bitmap>(72 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    suspend fun size(index: Int): Pair<Int, Int> = lock.withLock {
        withContext(Dispatchers.IO) { renderer.openPage(index).use { it.width to it.height } }
    }
    suspend fun render(index: Int, widthPx: Int): Bitmap = withContext(Dispatchers.IO) {
        val key = "$index@$widthPx"
        cache.get(key)?.let { return@withContext it }
        lock.withLock {
            cache.get(key)?.let { return@withLock it }
            renderer.openPage(index).use { p ->
                val h = (widthPx.toFloat() * p.height / p.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(widthPx, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(AColor.WHITE)
                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                cache.put(key, bmp)
                bmp
            }
        }
    }
    fun close() { runCatching { renderer.close() }; runCatching { pfd.close() } }
}

// ---------- library ----------
@Composable
fun LibraryScreen(st: AppState, onBack: () -> Unit, onOpen: (Int) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var importVol by remember { mutableStateOf(0) }
    var msg by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && importVol > 0) {
            val v = importVol
            scope.launch2 {
                msg = if (Library.importFrom(ctx, v, uri)) "تم استيراد المجلد ${num(v)}" else "تعذّر فتح الملف، تأكد أنه PDF سليم"
                st.bump()
            }
        }
    }
    AppBar("تصفح وقراءة المجلدات", onBack = onBack)
    val last = st.store.lastVol
    val bundledCount = remember(st.tick, msg) { Seed.volumes.count { Library.isAvailable(ctx, it.num) } }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (last > 0 && Library.isAvailable(ctx, last)) item {
            Surface(color = Color(ColMemDef), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().clickable { onOpen(last) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PlayArrow, null, tint = Color.White)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("أكمل القراءة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${Seed.volume(last).title} — صفحة ${pageLabel(last, st.store.lastPage(last))}", color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
        item { Text("إصدار التطبيق ${Library.versionName(ctx)} • المجلدات المتاحة: ${num(bundledCount)} من ${num(Seed.volumes.size)}${if (bundledCount < Seed.volumes.size) "\nالنسخة الخفيفة: اضغط على أي مجلد لاستيراد ملف PDF الخاص به من هاتفك مرة واحدة، ثم يُحفظ داخل التطبيق." else ""}", color = SubText, fontSize = 12.sp, modifier = Modifier.padding(4.dp)) }
        if (msg != null) item { Text(msg!!, color = Teal, modifier = Modifier.padding(4.dp)) }
        items(Seed.volumes.size) { idx ->
            val v = Seed.volumes[idx]
            val ready = remember(st.tick, msg) { Library.isAvailable(ctx, v.num) }
            val lp = st.store.lastPage(v.num)
            val bms = st.store.bookmarks(v.num).size
            Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp, modifier = Modifier.fillMaxWidth()
                .clickable { if (ready) onOpen(v.num) else { importVol = v.num; picker.launch(arrayOf("application/pdf")) } }) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = if (ready) Color(ColMemDef) else Color(0xFF9E9E9E), shape = RoundedCornerShape(8.dp), modifier = Modifier.size(46.dp)) {
                        Box(contentAlignment = Alignment.Center) { Text(num(v.num), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp) }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(v.title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextDark)
                        Text(
                            if (!ready) "لم يُستورد بعد — اضغط واختر ملف PDF هذا المجلد من هاتفك"
                            else buildString {
                                if (lp > 0) append("وصلت إلى صفحة ${pageLabel(v.num, lp)}") else append("لم تبدأ القراءة")
                                if (bms > 0) append(" • ${num(bms)} علامة")
                            }, fontSize = 12.sp, color = SubText
                        )
                    }
                    if (!ready) Icon(Icons.Default.FileUpload, null, tint = SubText)
                    else IconButton(onClick = { importVol = v.num; picker.launch(arrayOf("application/pdf")) }) {
                        Icon(Icons.Default.FileUpload, "استبدال الملف", tint = SubText)
                    }
                }
            }
        }
    }
}

fun CoroutineScopeAlias.launch2(block: suspend () -> Unit) { this.launch { block() } }
typealias CoroutineScopeAlias = kotlinx.coroutines.CoroutineScope

// ---------- reader ----------
@Composable
fun ReaderScreen(st: AppState, vol: Int, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val v = Seed.volume(vol)
    var doc by remember(vol) { mutableStateOf<PdfDoc?>(null) }
    var failed by remember(vol) { mutableStateOf(false) }
    LaunchedEffect(vol) {
        val ok = Library.prepare(ctx, vol)
        if (ok) runCatching { doc = withContext(Dispatchers.IO) { PdfDoc(Library.volFile(ctx, vol)) } }.onFailure { failed = true } else failed = true
    }
    DisposableEffect(vol) { onDispose { doc?.close() } }
    val d = doc
    if (d == null) {
        AppBar(v.title, onBack = onBack)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (failed) Text("تعذّر فتح الملف", color = SubText) else Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = Color(ColMemDef)); Spacer(Modifier.height(12.dp)); Text("جارٍ تجهيز المجلد…", color = SubText)
            }
        }
        return
    }
    ReaderBody(st, vol, v, d, onBack)
}

@Composable
fun ReaderBody(st: AppState, vol: Int, v: VolumeDef, d: PdfDoc, onBack: () -> Unit) {
    val store = st.store
    val ctx = LocalContext.current
    // الوضع الأصلي هو الافتراضي: صفحة الطبع مرسومة من ملف التخطيط. الصفحات التي لا ملف لها بعد تُعرض من الـPDF.
    var aslMode by remember(vol) { mutableStateOf(true) }
    val aslPages = remember(vol) { Asl.pages(ctx, vol) }
    val start = (if (st.jumpPage >= 0) st.jumpPage else store.lastPage(vol)).coerceIn(0, d.pageCount - 1)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = start)
    LaunchedEffect(Unit) { if (st.jumpPage >= 0) st.jumpPage = -1 }
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableStateOf(1f) }
    var bmTick by remember { mutableStateOf(0) }
    var showBm by remember { mutableStateOf(false) }
    var showGo by remember { mutableStateOf(false) }
    val screenW = LocalConfiguration.current.screenWidthDp
    val density = LocalDensity.current.density
    val current = listState.firstVisibleItemIndex
    val bookmarks = remember(bmTick) { store.bookmarks(vol) }
    val isMarked = current in bookmarks

    // auto-save the position (also saved when leaving)
    LaunchedEffect(current) { delay(400); store.setLast(vol, current) }
    DisposableEffect(vol) { onDispose { store.setLast(vol, listState.firstVisibleItemIndex) } }

    Surface(color = CardBg, shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { store.toggleBookmark(vol, current); bmTick++ }) {
                Icon(if (isMarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, "علامة مرجعية", tint = if (isMarked) Color(0xFFF9A825) else TextDark)
            }
            IconButton(onClick = { showBm = true }) { Icon(Icons.Default.Bookmarks, "العلامات", tint = TextDark) }
            IconButton(onClick = { showGo = true }) { Icon(Icons.Default.Search, "اذهب إلى صفحة", tint = TextDark) }
            Text("${pageLabel(vol, current)} / ${num(v.pages)}", modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, color = TextDark)
            Surface(
                color = if (aslMode) Color(ColMemDef) else Color(0xFFE0E0E0),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable { aslMode = !aslMode }
            ) {
                Text(
                    if (aslMode) "الوضع الأصلي" else "الطبع",
                    color = if (aslMode) Color.White else TextDark,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
            IconButton(onClick = { zoom = (zoom - 0.5f).coerceAtLeast(1f) }) { Icon(Icons.Default.ZoomOut, "تصغير", tint = TextDark) }
            IconButton(onClick = { zoom = (zoom + 0.5f).coerceAtMost(3f) }) { Icon(Icons.Default.ZoomIn, "تكبير", tint = TextDark) }
            IconButton(onClick = { store.setLast(vol, listState.firstVisibleItemIndex); onBack() }) { Icon(Icons.Default.ArrowBack, "رجوع", tint = TextDark) }
        }
    }
    val pageWdp = (screenW * zoom).toInt()
    // quantised to 160 px steps so a pinch does not force a fresh bitmap render on every frame
    val widthPx = ((((screenW * zoom) * density) / 160).toInt() * 160).coerceIn(300, 2600)
    Box(Modifier.fillMaxSize().background(if (LocalPal.current.night) Color(0xFF0A0E0B) else Color(0xFF616161))) {
        Box(
            Modifier.fillMaxSize()
                .then(if (zoom > 1f) Modifier.horizontalScroll(rememberScrollState()) else Modifier)
                // pinch-to-zoom: only a two-finger gesture is consumed, so one-finger scrolling still works
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        do {
                            val ev = awaitPointerEvent()
                            if (ev.changes.size >= 2) {
                                val z = ev.calculateZoom()
                                if (z != 1f) {
                                    zoom = (zoom * z).coerceIn(1f, 3f)
                                    ev.changes.forEach { it.consume() }
                                }
                            }
                        } while (ev.changes.any { it.pressed })
                    }
                }
        ) {
            LazyColumn(state = listState, modifier = Modifier.width(pageWdp.dp).fillMaxHeight()) {
                items(d.pageCount) { i ->
                    val pg = if (aslMode && aslPages.isNotEmpty()) Asl.load(ctx, vol, printedPage(vol, i)) else null
                    if (pg != null) AslPage(pg, pageWdp) else PdfPage(d, i, widthPx, pageWdp)
                }
            }
        }
    }
    if (showGo) {
        var txt by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showGo = false },
            title = { Text("اذهب إلى صفحة") },
            text = { OutlinedTextField(txt, { txt = it.filter { c -> c.isDigit() }.take(4) }, singleLine = true, label = { Text("رقم الصفحة (١ - ${num(v.pages)})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)) },
            confirmButton = { TextButton(onClick = {
                val n = txt.toIntOrNull()
                if (n != null) scope.launch2 { listState.scrollToItem(readerIndex(vol, n).coerceIn(0, d.pageCount - 1)) }
                showGo = false
            }) { Text("اذهب") } },
            dismissButton = { TextButton(onClick = { showGo = false }) { Text("إلغاء") } })
    }
    if (showBm) {
        AlertDialog(onDismissRequest = { showBm = false },
            title = { Text("العلامات المرجعية — ${v.title}") },
            text = {
                if (bookmarks.isEmpty()) Text("لا توجد علامات. اضغط أيقونة العلامة في الأعلى لحفظ الصفحة الحالية.")
                else Column(Modifier.verticalScroll(rememberScrollState())) {
                    bookmarks.forEach { p ->
                        Row(Modifier.fillMaxWidth().clickable { scope.launch2 { listState.scrollToItem(p) }; showBm = false }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Bookmark, null, tint = Color(0xFFF9A825))
                            Spacer(Modifier.width(8.dp))
                            Text("صفحة ${pageLabel(vol, p)}", Modifier.weight(1f), fontSize = 16.sp)
                            IconButton(onClick = { store.toggleBookmark(vol, p); bmTick++ }) { Icon(Icons.Default.Delete, "حذف", tint = SubText) }
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBm = false }) { Text("إغلاق") } })
    }
}

@Composable
fun AslPage(pg: AslPage, widthDp: Int) {
    Box(Modifier.width(widthDp.dp).padding(vertical = 3.dp).background(Color.White)) {
        AslPageView(pg)
    }
}

@Composable
fun PdfPage(d: PdfDoc, index: Int, widthPx: Int, widthDp: Int) {
    var bmp by remember(index, widthPx) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(index, widthPx) { bmp = runCatching { d.render(index, widthPx) }.getOrNull() }
    val b = bmp
    val ratio = b?.let { it.height.toFloat() / it.width } ?: 1.42f
    Box(Modifier.width(widthDp.dp).padding(vertical = 3.dp).background(Color.White).then(Modifier.height((widthDp * ratio).dp))) {
        if (b != null) Image(b.asImageBitmap(), "صفحة ${index + 1}", Modifier.fillMaxSize(), contentScale = ContentScale.FillWidth)
        else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = SubText, modifier = Modifier.size(28.dp)) }
    }
}

// ---------- links ----------
fun openUrl(ctx: Context, url: String) {
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

data class LinkItem(val title: String, val url: String)

/** Read-only links. The user cannot add, edit or delete anything here.
 *  The Telegram audio channel is fixed in the app and always shown first.
 *  Extra links come from links.json published next to version.json, so the list can change
 *  without shipping a new build; if the fetch fails the last good copy is kept. */
object LinksSource {
    const val LINKS_JSON_URL = "https://github.com/hazem-elkashef/rafiq-sunnah-apk/releases/latest/download/links.json"
    private val pinned = listOf(LinkItem("صوتيات الجمع بين الصحيحين وملحقاته (تيليجرام)", TELEGRAM_URL))
    private fun sp(ctx: Context) = ctx.getSharedPreferences("rafiq_links", Context.MODE_PRIVATE)

    fun load(ctx: Context): List<LinkItem> {
        val raw = sp(ctx).getString("cache", null) ?: return pinned
        return pinned + parse(raw).filter { it.url != TELEGRAM_URL }
    }

    fun parse(txt: String): List<LinkItem> = runCatching {
        val out = ArrayList<LinkItem>()
        val arr = org.json.JSONObject(txt).optJSONArray("links")
        if (arr != null) for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val t = o.optString("title").trim()
            val u = o.optString("url").trim()
            if (t.isNotEmpty() && u.startsWith("https://") && out.none { it.url == u }) out.add(LinkItem(t, u))
        }
        out
    }.getOrDefault(emptyList())

    /** Fetches the published list once per launch. Never throws. */
    suspend fun refresh(ctx: Context) = withContext(Dispatchers.IO) {
        val txt = Updater.fetchText(LINKS_JSON_URL) ?: return@withContext
        val hasList = runCatching { org.json.JSONObject(txt).has("links") }.getOrDefault(false)
        if (hasList) sp(ctx).edit().putString("cache", txt).apply()
    }
}

@Composable
fun LinkCard(title: String, sub: String, url: String) {
    val ctx = LocalContext.current
    Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp).clickable { openUrl(ctx, url) }) {
        Row(Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Send, null, tint = Color(0xFF229ED9), modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = TextDark)
                Text(sub, fontSize = 12.sp, color = SubText, maxLines = 1)
            }
        }
    }
}

@Composable
fun LinksScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val items = LinksSource.load(ctx)
    AppBar("روابط مهمة", onBack = onBack)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SectionHeader("الصوتيات والشروح وروابط أخرى")
        items.forEach { LinkCard(it.title, it.url, it.url) }
        Text("هذه الروابط ثابتة من إعداد التطبيق، ولا يمكن إضافتها أو تعديلها أو حذفها.",
            fontSize = 11.sp, color = SubText, modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp))
        Spacer(Modifier.height(20.dp))
    }
}
