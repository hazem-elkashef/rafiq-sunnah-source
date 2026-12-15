package com.hazem.rafiqalsunnah

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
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
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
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
        // نفس أرقام الرئيسية الحقيقية: ١٨٥ محفوظًا، ٠ مستحق، والباقي ٢١٨١ من ٢٣٦٦
        for (i in 1..14) e.putString("b:1:$i", "${now - 7200000},${now - 7200000},1")
        for (i in 1..124) e.putString("b:2:$i", "${now - 7200000},${now - 7200000},1")
        for (i in 1..47) e.putString("b:3:$i", "${now - 7200000},${now - 7200000},1")
        // صفحات مجلد المستخدم 1001
        // الأحاديث الستة الجديدة (من 1.4.71) مستحقة النهاردة عشان تبان في الجدول
        e.putString("b:3:66", "${now - 9 * day},${now - 9 * day},1")
        e.putString("b:2:937", "${now - 9 * day},${now - 9 * day},1")
        e.putString("b:2:1067", "${now - 9 * day},${now - 9 * day},1")
        e.putString("p:1001:1", "${now - 7200000},${now - 7200000},1")   // مستحق بكرة
        e.putString("p:1001:2", "${now - 3 * day},${now - 3 * day},3")   // مستحق النهاردة
        e.apply()
        run {
            val h = QuizData.byKey(ctx, 1, 0, 20) ?: QuizData.all(ctx).first { it.v == 1 && it.n == 20 }
            ctx.getSharedPreferences("rafiq_quiz", android.content.Context.MODE_PRIVATE).edit()
                .putInt("schema", 4).putString("r:1:${h.p}:${h.n}", "1,1")
                .putInt("tot", 1).putInt("cor", 1).putInt("la", 1).putInt("lc", 1).putLong("lat", now).apply()
        }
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
                ) {
                    RafiqTheme {
                        // نفس إطار Root: عمود واحد، فشريط العنوان والشاشة يترتبوا فوق بعض.
                        androidx.compose.foundation.layout.Column(
                            androidx.compose.ui.Modifier.fillMaxSize()
                                .background(ScreenBg)
                        ) { content() }
                    }
                }
            }
            capture(activity, name)
        }

        fun shotD(name: String, d: Float, content: @Composable () -> Unit) {
            activity.setContent {
                CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d),
                    LocalPal provides st.pal(),
                    LocalLayoutDirection provides LayoutDirection.Rtl
                ) {
                    RafiqTheme {
                        androidx.compose.foundation.layout.Column(
                            androidx.compose.ui.Modifier.fillMaxSize()
                                .background(ScreenBg)
                        ) { content() }
                    }
                }
            }
            capture(activity, name)
        }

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
        shotD("07b-track.png", 2.72f) { PickerScreen(st, data, today, {}, {}, {}) }
        st.readerBook = 1
        shot("08-bookrecord.png") { BookRecordScreen(st, data + store.bookSnapshot(), today) {} }
        st.readerBook = 3
        st.readerHadith = 61
        shot("30-amdah61.png") { BookReaderScreen(st) {} }
        st.readerHadith = 312
        shot("31-amdah312.png") { BookReaderScreen(st) {} }
        st.readerHadith = 70
        shot("32-amdah70.png") { BookReaderScreen(st) {} }
        st.readerBook = 3
        st.readerHadith = 1
        shot("40-amdah1.png") { BookReaderScreen(st) {} }
        st.readerHadith = 312
        shot("41-amdah312.png") { BookReaderScreen(st) {} }
        st.readerBook = 2
        st.readerHadith = 936
        shot("42-riyad936.png") { BookReaderScreen(st) {} }
        st.readerHadith = 1066
        shot("43-riyad1066.png") { BookReaderScreen(st) {} }
        shot("44-bookrecord-riyad.png") { BookRecordScreen(st, data + store.bookSnapshot(), today) {} }
        shot("45-schedule.png") { ScheduleScreen(st, data, today, {}, 2) }
        shot("09-schedule.png") { ScheduleScreen(st, data, today, {}, 2) }
        shot("22-schedule-today.png") { ScheduleScreen(st, data, today, {}, 0) }
        shot("10-estimator.png") { EstimatorScreen(st, data, today) {} }
        shot("11-settings.png") { SettingsScreen(st) {} }
        shot("12-privacy.png") { PrivacyScreen {} }
        st.rawiBook = 1
        shot("13-rawibabs.png") { RawiBabsScreen(st) {} }
        val pool = QuizData.forBook(ctx, 1)
        st.quiz = QuizSession(1, "الأربعون النووية", pool, Scr.Rawi, shuffle = false)
        shot("14-rawiquiz.png") { RawiQuizScreen(st, {}, {}) }
        st.qHadith = pool.firstOrNull()
        shot("15-rawihadith.png") { RawiHadithScreen(st) {} }
        shot("16-list.png") { StateListScreen(st, data, today, 1) {} }
        shot("17-bookpages.png") { BookPagesScreen(st, data, today, 1001) {} }
        shot("18-files.png") { FilesScreen(st) {} }
        val h20 = QuizData.byKey(ctx, 1, QuizData.forBook(ctx, 1).first { it.n == 20 }.p, 20)!!
        val q20 = QuizSession(1, "الأربعون النووية", listOf(h20), Scr.Rawi, shuffle = false)
        val opts20 = q20.options(ctx)
        q20.chosen = opts20.indexOfFirst { it != h20.s }.coerceAtLeast(0)
        st.quiz = q20
        st.qHadith = h20
        shot("20-quiz20.png") { RawiQuizScreen(st, {}, {}) }
        run {
            val poolAll = QuizData.forBook(ctx, 1)
            val qa = QuizSession(1, "الأربعون النووية", poolAll, Scr.Rawi, shuffle = false)
            val cur = qa.cur()
            val opts = qa.options(ctx)
            qa.chosen = opts.indexOfFirst { it != cur.s }.coerceAtLeast(0)
            st.quiz = qa
            st.qHadith = cur
            shot("21-quiz41.png") { RawiQuizScreen(st, {}, {}) }
            shotD("21b-quiz41.png", 2.78f) { RawiQuizScreen(st, {}, {}) }
        }
        shot("19-welcome.png") {
            androidx.compose.foundation.layout.Box(
                androidx.compose.ui.Modifier.fillMaxSize()
                    .background(androidx.compose.ui.graphics.Color(0x66000000)),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) { WelcomeCard(onClose = {}) }
        }
    }
}
