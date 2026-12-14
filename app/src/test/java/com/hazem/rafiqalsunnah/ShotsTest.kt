package com.hazem.rafiqalsunnah

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
class ShotsTest {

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

    private fun docx(paras: List<String>): ByteArray {
        val bos = java.io.ByteArrayOutputStream()
        ZipOutputStream(bos).use { z ->
            z.putNextEntry(ZipEntry("word/document.xml"))
            val sb = StringBuilder("<w:document><w:body>")
            paras.forEach { p ->
                sb.append("<w:p><w:r><w:t>").append(p.replace("&", "&amp;").replace("<", "&lt;")).append("</w:t></w:r></w:p>")
            }
            sb.append("</w:body></w:document>")
            z.write(sb.toString().toByteArray(Charsets.UTF_8))
            z.closeEntry()
        }
        return bos.toByteArray()
    }

    @Test
    fun shots() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext

        // بيانات تجريبية: الأربعون النووية محفوظ منها ١٢ حديثًا، بعضها مستحق للمراجعة.
        val store = Store(ctx)
        val now = System.currentTimeMillis()
        val day = 24L * 3600 * 1000
        val sp = ctx.getSharedPreferences("rafiq_alsunnah", android.content.Context.MODE_PRIVATE)
        val e = sp.edit()
        // أحاديث محفوظة في الأربعون النووية: ٢٦ محفوظًا سليمًا و٧ مستحقين للمراجعة
        for (i in 1..26) e.putString("b:1:$i", "${now - (i + 20) * day},${now - day},7")
        for (i in 27..33) e.putString("b:1:$i", "${now - 30 * day},${now - 9 * day},7")
        // رياض الصالحين: ١٢ حديثًا
        for (i in 1..12) e.putString("b:2:$i", "${now - (i + 6) * day},${now - 2 * day},7")
        // صفحات مجلد المستخدم 1001
        for (i in 1..1) e.putString("p:1001:$i", "${now - 3 * day},${now - 3 * day},7")
        e.apply()
        val data = store.snapshot()

        // ملف وورد من عند المستخدم: كتاب في مجلداتي + ملف مقروء.
        val bdir = File(ctx.filesDir, "books").apply { mkdirs() }
        File(bdir, "1001.docx").writeBytes(docx(listOf(
            "باب النية",
            "عن أمير المؤمنين أبي حفص عمر بن الخطاب رضي الله عنه قال: سمعت رسول الله ﷺ يقول: «إنما الأعمال بالنيات، وإنما لكل امرئ ما نوى».",
            "قال الإمام النووي رحمه الله: هذا حديث صحيح متفق على صحته، وهو أصل عظيم من أصول الدين.",
            "باب الإسلام والإيمان",
            "عن أبي هريرة رضي الله عنه قال: كان النبي ﷺ بارزًا يومًا للناس، فأتاه رجل فقال: ما الإيمان؟")
        ))
        ctx.getSharedPreferences("rafiq_books", android.content.Context.MODE_PRIVATE).edit()
            .putString("books", "[{\"id\":1001,\"name\":\"أربعون حديثًا في الأخلاق\",\"pages\":2,\"kind\":\"docx\",\"added\":0}]")
            .apply()

        val st = AppState(store)
        val today = day * (now / day)

        fun shot(name: String, content: @Composable () -> Unit) {
            activity.setContent {
                CompositionLocalProvider(
                    LocalPal provides st.pal(),
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) { RafiqTheme { content() } }
            }
            capture(activity, name)
        }

        shot("00-appbar.png") { AppBar("رفيق حفظ السُّنَّة", onMenu = {}, greenTitle = true, kufiTitle = true) }
        shot("01-home.png") { HomeScreen(st, data, today, {}) }
        shot("02-readpick.png") { ReadPickScreen(st) {} }
        st.readerBook = 1
        shot("03-reader.png") { BookReaderScreen(st) {} }
        shot("04-rawi.png") { RawiVolumesScreen(st) {} }
        shot("05-books.png") { BooksScreen(st) {} }
        st.vol = 1001
        st.jumpPage = 1
        shot("06-viewer.png") { BookViewerScreen(st, 1001) {} }
        shot("07-track.png") { PickerScreen(st, data, today, {}, {}, {}) }
        st.readerBook = 1
        shot("08-bookrecord.png") { BookRecordScreen(st, data, today) {} }
        shot("09-schedule.png") { ScheduleScreen(st, data, today) {} }
        shot("10-estimator.png") { EstimatorScreen(st, data, today) {} }
        shot("11-settings.png") { SettingsScreen(st) {} }
        shot("12-privacy.png") { PrivacyScreen {} }
    }
}
