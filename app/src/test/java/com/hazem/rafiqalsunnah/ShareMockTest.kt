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
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** إثبات بصري: ميداليات التبجيل في القارئ مقابل المطبوع — عمدة ٣ (عنهم) وعمدة ٦٢ (عنهما). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h760dp-xxhdpi")
class ShareMockTest {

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
    fun mock() {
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
        ActionsProto = 2
        shot("mock-A-buttons-under.png") { BookReaderScreen(st) {} }
        ActionsProto = 1
        shot("mock-B-icons-header.png") { BookReaderScreen(st) {} }
        ActionsProto = 2
        // لقطة «اتنسخ»: شريط سفلي فوق الشاشة
        activity.setContent {
            CompositionLocalProvider(LocalPal provides st.pal(), LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme {
                    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(ScreenBg)) {
                        Column(Modifier.fillMaxSize()) { BookReaderScreen(st) {} }
                        androidx.compose.foundation.layout.Box(
                            Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                                .padding(bottom = 28.dp, start = 16.dp, end = 16.dp)
                                .background(androidx.compose.ui.graphics.Color(0xFF323232), androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                        ) {
                            androidx.compose.material3.Text("اتنسخ الحديث ٣", color = androidx.compose.ui.graphics.Color.White, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
        capture(activity, "mock-C-snackbar.png")
        // عينات النص
        val sb = StringBuilder()
        fun sample(book: Int, n: Int, label: String) {
            val h = QuizData.readingForBook(ctx, book).first { it.n == n }
            val bn = RawiCatalog.nameOf(book)
            for (v in 1..2) {
                SourceProto = v
                sb.appendLine("──── " + label + " · صياغة المصدر " + v + " ────")
                sb.appendLine(hadithShareText(h, bn)); sb.appendLine()
            }
        }
        sample(2, 1076, "ﷺ فقط (رياض ١٠٧٦)")
        sample(2, 85, "رضي الله عنه فقط (رياض ٨٥)")
        sample(3, 3, "الاتنين (عمدة ٣)")
        File(dir, "share-samples.txt").writeText(sb.toString())
    }
}
