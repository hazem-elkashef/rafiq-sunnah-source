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

    /** بذور بيانات صاحب التطبيق الحقيقية (من لقطاته): ١٨٧ محفوظًا موزّعة على خمس دفعات. */
    private fun seed(st: AppState) {
        val day = 86_400_000L
        val today = dayStart(java.util.Calendar.getInstance().apply {
            set(2026, 11, 15, 12, 0, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis)
        fun put(book: Int, from: Int, count: Int, dueOffsetDays: Int, interval: Int = 7) {
            val due = today + dueOffsetDays * day
            val lastRev = due - interval * day
            for (n in from until from + count) st.store.putBook(book, n, PageRec(lastRev - 3 * day, lastRev, interval))
        }
        put(2, 1, 102, 0)      // رياض: ١٠٢ مستحقة ١٥ ديسمبر
        put(2, 103, 22, 6)     // رياض: ٢٢ مستحقة ٢١ ديسمبر
        put(1, 1, 14, 6)       // الأربعون: ١٤ مستحقة ٢١ ديسمبر
        put(3, 1, 47, 6)       // عمدة: ٤٧ مستحقة ٢١ ديسمبر
        put(3, 48, 2, 7)       // عمدة: ٢ مستحقة ٢٢ ديسمبر
        st.bump()
    }

    private fun today15(): Long = dayStart(java.util.Calendar.getInstance().apply {
        set(2026, 11, 15, 12, 0, 0); set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis)

    @Test
    fun shots() {
        // ١) الرئيسية ببياناته الحقيقية: ١٨٧ محفوظًا · ٢١٨١ غير محفوظ · ٧٪
        shot("1-home.png") { st ->
            seed(st)
            HomeScreen(st, st.store.snapshot(), today15(), {})
        }

        // ٢) القارئ: شريط الكتاب Cairo 16sp + سطر الباب + أيقونة العلامة
        shot("2-reader.png") { st ->
            st.readerBook = 2
            st.readerHadith = 735
            BookReaderScreen(st) {}
        }

        // ٣) من الراوي
        shot("3-rawi.png") { st -> RawiVolumesScreen(st) {} }

        // ٤) الإعدادات
        shot("4-settings.png") { st -> SettingsScreen(st) {} }

        // ٥) الفهرس بمسطرة التمرير
        shot("5-index.png") { st ->
            val pool = QuizData.readingForBook(LocalContext.current, 2)
            val rows = buildIndexRows(pool, "رياض الصالحين")
            Column(Modifier.fillMaxWidth().background(ScreenBg).padding(14.dp)) {
                Text("فهرس الكتاب · " + num(rows.size), fontSize = 18.sp, color = TextDark)
                BookIndexList(rows.take(14), onPick = {}, modifier = Modifier.fillMaxWidth())
            }
        }

        // ٦) تقدير تاريخ الختم: ٧٪ · ٢١٩ يومًا · ٢١٨١ حديثًا متبقية · ١٠ في اليوم
        shot("6-estimator.png") { st ->
            seed(st)
            EstimatorScreen(st, st.store.snapshot(), today15(), {})
        }

        // ٧) جدول المراجعة (تاب «الكل»): نفس كروته الخمسة
        shot("7-schedule.png") { st ->
            seed(st)
            ScheduleScreen(st, st.store.snapshot(), today15(), {}, startTab = 3)
        }
    }
}
