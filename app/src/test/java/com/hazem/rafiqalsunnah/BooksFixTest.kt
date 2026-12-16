package com.hazem.rafiqalsunnah

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BooksFixTest {

    private val dir = File(System.getProperty("shot.dir") ?: "/downloads/fix90").apply { mkdirs() }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun capture(activity: Activity, name: String) {
        idle()
        val root: View = activity.window.decorView
        val w = if (root.width > 0) root.width else 1080
        val h = if (root.height > 0) root.height else 1920
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        root.draw(Canvas(bmp))
        File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name ${w}x$h")
    }

    private fun setupBooks(ctx: android.content.Context, n: Int) {
        val bdir = File(ctx.filesDir, "books").apply { mkdirs() }
        val arr = StringBuilder("[")
        for (i in 1..n) {
            val id = 1000 + i
            File(bdir, "$id.docx").writeText("x")
            if (i > 1) arr.append(",")
            val name = if (i == 1) "ملف مستورد من الجهاز" else if (i == 2) "مجلد متتبع بدون ملف" else "ملف إضافي رقم $i"
            val kind = if (i == 2) "none" else "docx"
            arr.append("{\"id\":$id,\"name\":\"$name\",\"pages\":${5 + i},\"kind\":\"$kind\",\"added\":0}")
        }
        arr.append("]")
        ctx.getSharedPreferences("rafiq_books", android.content.Context.MODE_PRIVATE).edit()
            .putString("books", arr.toString()).apply()
    }

    private fun render(name: String, n: Int, content: @Composable (AppState, Map<Long, PageRec>, Long) -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val store = Store(ctx)
        setupBooks(ctx, n)
        val st = AppState(store)
        val data = store.snapshot()
        val today = dayStart(System.currentTimeMillis())
        activity.setContent {
            CompositionLocalProvider(
                LocalPal provides st.pal(),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                RafiqTheme {
                    Column(Modifier.fillMaxSize().background(ScreenBg)) { content(st, data, today) }
                }
            }
        }
        capture(activity, name)
    }

    @Test
    @Config(sdk = [35], qualifiers = "ar-rSA-w400dp-h888dp-xxhdpi")
    fun booksHisDevice() = render("books-his-1200x2664.png", 3) { st, data, today -> BooksScreen(st) {} }

    @Test
    @Config(sdk = [35], qualifiers = "ar-rSA-w400dp-h888dp-xxhdpi")
    fun booksMany() = render("books-many-1200x2664.png", 12) { st, data, today -> BooksScreen(st) {} }

    @Test
    @Config(sdk = [35], qualifiers = "ar-rSA-w400dp-h888dp-xxhdpi")
    fun readPick() = render("readpick-his-1200x2664.png", 3) { st, data, today -> ReadPickScreen(st) {} }
}
