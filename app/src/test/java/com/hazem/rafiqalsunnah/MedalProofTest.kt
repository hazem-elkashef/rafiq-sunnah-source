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

/** إثبات بصري: ميداليات التبجيل في القارئ مقابل المطبوع — عمدة ٣ (عنهم) وعمدة ٦٢ (عنهما). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
class MedalProofTest {

    private val dir = File(System.getProperty("shot.dir") ?: "/downloads/shots").apply { mkdirs() }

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
    fun medals() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val store = Store(ctx)
        val st = AppState(store)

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

        st.readerBook = 3
        st.readerHadith = 3
        shot("proof-amdah-003.png") { BookReaderScreen(st) {} }
        st.readerHadith = 62
        shot("proof-amdah-062.png") { BookReaderScreen(st) {} }
        st.readerHadith = 338
        shot("proof-amdah-338.png") { BookReaderScreen(st) {} }
        st.readerBook = 2
        st.readerHadith = 926
        shot("proof-riyad-926.png") { BookReaderScreen(st) {} }
        st.readerHadith = 1077
        shot("proof-riyad-1077.png") { BookReaderScreen(st) {} }

        st.readerBook = 1
        st.readerHadith = 18
        shot("v81-nawawi-018.png") { BookReaderScreen(st) {} }
        st.readerBook = 3
        st.readerHadith = 241
        shot("v81-amdah-241.png") { BookReaderScreen(st) {} }
        st.readerBook = 2
        st.readerHadith = 4
        shot("v81-riyad-004.png") { BookReaderScreen(st) {} }
        st.readerHadith = 1076
        shot("v81-riyad-1076.png") { BookReaderScreen(st) {} }
        st.readerHadith = 1896
        shot("v81-riyad-1896.png") { BookReaderScreen(st) {} }
    }
}
