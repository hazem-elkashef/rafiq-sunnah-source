package com.hazem.rafiqalsunnah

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

/** الأربعة اللي بيتغيروا في المتجر: الرئيسية، من الراوي، الكتب، سجل الحفظ. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
class Store4Test {

    private val dir = File(System.getProperty("shot.dir") ?: "/downloads/shots-172").apply { mkdirs() }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun capture(activity: ComponentActivity, name: String) {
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
        bmp.recycle()
    }

    @Test
    fun store4() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val store = Store(ctx)
        val now = System.currentTimeMillis()
        val day = 24L * 3600 * 1000
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", android.content.Context.MODE_PRIVATE)
        val e = sp.edit()
        for (i in 1..14) e.putString("b:1:$i", "${now - 7200000},${now - 7200000},1")
        for (i in 1..124) e.putString("b:2:$i", "${now - 7200000},${now - 7200000},1")
        for (i in 1..47) e.putString("b:3:$i", "${now - 7200000},${now - 7200000},1")
        e.apply()
        ctx.getSharedPreferences("rafiq_books", android.content.Context.MODE_PRIVATE).edit()
            .putString("books", "[{\"id\":1001,\"name\":\"أربعون حديثًا في الأخلاق\",\"pages\":2,\"kind\":\"docx\",\"added\":0}]")
            .apply()
        val data = store.snapshot()
        val st = AppState(store)
        val today = day * (now / day)

        fun shot(name: String, content: @Composable () -> Unit) {
            activity.setContent {
                CompositionLocalProvider(
                    LocalPal provides st.pal(),
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    RafiqTheme {
                        Column(Modifier.fillMaxSize().background(ScreenBg)) { content() }
                    }
                }
            }
            capture(activity, name)
        }

        shot("01-home.png") { HomeScreen(st, data, today, {}) }
        shot("04-rawi.png") { RawiVolumesScreen(st) {} }
        shot("05-books.png") { BooksScreen(st) {} }
        shot("07-track.png") { PickerScreen(st, data, today, {}, {}, {}) }
    }
}
