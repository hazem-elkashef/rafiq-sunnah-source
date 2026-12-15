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
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
/**
 * قاعدة إلزامية: أي شاشة بنرندرها هنا لازم تتنادى بنفس النداء اللي التطبيق بينادي بيه في MainActivity.
 * مثال: الجدول بينادى `ScheduleScreen(st, data, today, {})` و`data` = صفحات المجلدات فقط
 * (`store.snapshot()`)، وسجلات الكتب بتوصل عن طريق `bookSnapshot()` جوّه الشاشة نفسها.
 * تمرير `data + bookSnapshot()` بيخلق صفوف وهمية «مجلد : الصفحات» مش موجودة في التطبيق.
 */
class MiniShotsTest {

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
    fun mini() {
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
        // الأحاديث الجديدة من 1.4.71 مستحقة النهاردة
        e.putString("b:3:61", "${now - 9 * day},${now - 9 * day},1")
        e.putString("b:2:936", "${now - 9 * day},${now - 9 * day},1")
        e.putString("b:2:1066", "${now - 9 * day},${now - 9 * day},1")
        e.apply()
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

        st.readerBook = 3
        st.readerHadith = 1
        shot("50-singular-amdah1.png") { BookReaderScreen(st) {} }
        st.readerHadith = 312
        shot("51-amdah312.png") { BookReaderScreen(st) {} }
        st.readerBook = 2
        st.readerHadith = 936
        shot("52-riyad936.png") { BookReaderScreen(st) {} }
        st.readerHadith = 1066
        shot("53-riyad1066.png") { BookReaderScreen(st) {} }
        shot("54-record-riyad.png") { BookRecordScreen(st, data + store.bookSnapshot(), today) {} }
        shot("55-schedule.png") { ScheduleScreen(st, data, today, {}, 2) }
        store.unit = "hadith"
        val data2 = store.snapshot()
        shot("57-schedule-today-real.png") { ScheduleScreen(st, data2, today, {}, 0) }
    }
}
