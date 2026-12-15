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
import androidx.compose.ui.platform.LocalContext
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

/** لقطات المتجر: 1080×1920 (9:16) من شاشات التطبيق نفسه. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
class StoreShotsTest {

    private val dir = File("/downloads/store").apply { mkdirs() }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun capture(activity: Activity, name: String): Bitmap {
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
        return bmp
    }

    private fun shot(name: String, content: @Composable (AppState) -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val st = AppState(Store(ctx))
        activity.setContent {
            CompositionLocalProvider(LocalPal provides st.pal(), LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme { Column(Modifier.fillMaxSize().background(ScreenBg)) { content(st) } }
            }
        }
        capture(activity, name)
    }

    @Test
    fun shots() {
        // ١) الرئيسية ببيانات تجريبية (٧٣٠ محفوظًا · ١٦٠ يحتاج مراجعة) عشان اللوحة تبان حيّة
        shot("1-home.png") { st ->
            val now = System.currentTimeMillis()
            val day = 86_400_000L
            for (n in 1..730) st.store.putBook(2, n, PageRec(now - (n % 40) * day, now - (n % 25) * day, 30))
            for (n in 731..890) st.store.putBook(2, n, PageRec(now - 60 * day, now - 45 * day, 7))
            st.bump()
            val data = st.store.snapshot()
            HomeScreen(st, data, dayStart(System.currentTimeMillis()), {})
        }

        // ٢) القارئ: شريط الكتاب + سطر الباب
        shot("2-reader.png") { st ->
            st.readerBook = 2
            st.readerHadith = 735
            BookReaderScreen(st) {}
        }

        // ٣) من الراوي
        shot("3-rawi.png") { st -> RawiVolumesScreen(st) {} }

        // ٤) الإعدادات
        shot("4-settings.png") { st -> SettingsScreen(st) {} }

        // ٥) الفهرس (جسم الحوار نفسه كما يرسمه التطبيق)
        shot("5-index.png") { st ->
            val pool = QuizData.readingForBook(LocalContext.current, 2)
            val rows = buildIndexRows(pool, "رياض الصالحين")
            Column(Modifier.fillMaxWidth().background(ScreenBg).padding(14.dp)) {
                Text("فهرس الكتاب · " + num(rows.size), fontSize = 18.sp, color = TextDark)
                BookIndexList(rows.take(14), onPick = {}, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}
