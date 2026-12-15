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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** فهرس الكتاب بعد إضافة الأبواب التلاتة، وفتح القارئ على بلوك باب بلا حديث. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h1500dp-xxhdpi")
class IndexBabTest {

    private val dir = File("/downloads/indexbab").apply { mkdirs() }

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
    fun index() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val st = AppState(Store(ctx))
        val pool = QuizData.readingForBook(ctx, 2)
        val rows = buildIndexRows(pool, "رياض الصالحين")

        // ١) الفهرس: نعرض الجزء اللي فيه الأبواب التلاتة الجديدة
        val from = rows.indexOfFirst { it.n == -812 }.coerceAtLeast(0)
        val slice = rows.subList(maxOf(0, from - 3), minOf(rows.size, from + 6))
        activity.setContent {
            CompositionLocalProvider(LocalPal provides st.pal(), LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme {
                    Column(Modifier.fillMaxSize().background(ScreenBg).padding(16.dp)) {
                        Text("فهرس الكتاب · " + num(rows.size), fontSize = 18.sp, color = TextDark)
                        Text("عرض من الصف " + num(from + 1) + " من " + num(rows.size), fontSize = 12.sp, color = SubText)
                        BookIndexList(slice, onPick = {}, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        capture(activity, "index-bab126.png")

        // ٢) فهرس الأبواب ٢٦٠–٢٦٦ (فيها ٢٦١ و٢٦٥)
        val f2 = rows.indexOfFirst { it.n == -1547 }.coerceAtLeast(0)
        val slice2 = rows.subList(maxOf(0, f2 - 2), minOf(rows.size, f2 + 5))
        val act2 = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        act2.setContent {
            CompositionLocalProvider(LocalPal provides st.pal(), LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme {
                    Column(Modifier.fillMaxSize().background(ScreenBg).padding(16.dp)) {
                        Text("فهرس الكتاب · " + num(rows.size), fontSize = 18.sp, color = TextDark)
                        Text("عرض من الصف " + num(f2 + 1) + " من " + num(rows.size), fontSize = 12.sp, color = SubText)
                        BookIndexList(slice2, onPick = {}, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
        capture(act2, "index-bab261-265.png")

        // ٣) القفز: القارئ يفتح على الحديث ٨١٢ ثم بلوك الباب ١٢٦
        val act3 = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val st3 = AppState(Store(ctx))
        st3.readerBook = 2
        st3.readerHadith = 812
        act3.setContent {
            CompositionLocalProvider(LocalPal provides st3.pal(), LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme { Column(Modifier.fillMaxSize().background(ScreenBg)) { BookReaderScreen(st3) {} } }
            }
        }
        capture(act3, "reader-812.png")

        // ٤) نفس القفز لكن الهدف البلوك نفسه (الرقم السالب) — لازم يفتح على باب ١٢٦
        val act4 = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val st4 = AppState(Store(ctx))
        st4.readerBook = 2
        st4.readerHadith = -812
        act4.setContent {
            CompositionLocalProvider(LocalPal provides st4.pal(), LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme { Column(Modifier.fillMaxSize().background(ScreenBg)) { BookReaderScreen(st4) {} } }
            }
        }
        capture(act4, "reader-jump-bab126.png")
    }
}
