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

/** رندر بعد تعديلي الشكل: شريط الكتاب + الباب فقط + من غير رقم مكرر قبل المتن. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h1500dp-xxhdpi")
class KitabAfterTest {

    private val dir = File("/downloads/kitab4").apply { mkdirs() }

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
    }

    @Test
    fun after() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val st = AppState(Store(ctx))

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

        st.readerBook = 2
        st.readerHadith = 727
        shot("after-727.png") { BookReaderScreen(st) {} }

        st.readerHadith = 680
        shot("n680.png") { BookReaderScreen(st) {} }
        st.readerHadith = 681
        shot("n681.png") { BookReaderScreen(st) {} }
        st.readerHadith = 726
        shot("n726.png") { BookReaderScreen(st) {} }
        st.readerHadith = 727
        shot("n727.png") { BookReaderScreen(st) {} }
    }
}
