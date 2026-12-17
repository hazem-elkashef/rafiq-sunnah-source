package com.hazem.rafiqalsunnah

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import java.time.Duration

/** موك أب لشاشة «شرح استخدام التطبيق» ولشكلها في القائمة الجانبية. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
class AboutMockTest {

    private val dir = File(System.getProperty("shot.dir") ?: "/downloads/about-mock").apply { mkdirs() }

    private fun idle(ms: Long = 700) {
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun draw(activity: Activity, name: String) {
        val view: View = activity.window.decorView
        val w = if (view.width > 0) view.width else 1080
        val h = if (view.height > 0) view.height else 1920
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        view.draw(Canvas(bmp))
        File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private data class Section(val title: String, val body: String, val target: String)

    private val sections = listOf(
        Section("الرئيسية", "تعرض لك حالة حفظك في الكتب الثلاثة كلها مرة واحدة. الدائرة الكبيرة تبيّن نسبة ما حفظته، وبجانبها ثلاثة أعداد: محفوظ (أخضر)، ويحتاج مراجعة (أحمر)، وغير محفوظ (رمادي). وتحت ذلك «آخر حفظ» و«مراجعات اليوم» و«المراجعة القادمة» وبطاقة «من الراوي».", "الرئيسية"),
        Section("القراءة والحفظ", "فيها الكتب الثلاثة، وتحت كل كتاب عدد أحاديثه وآخر موضع وصلت إليه، وفي أعلاها فلتر بالاسم أو الكلمة أو اسم الكتاب.", "القراءة والحفظ"),
        Section("القارئ وشريط الكتاب", "الشريط العلوي يعرض الكتاب والباب، وأسفله أزرار التكبير والألوان والفهرس وبحث في الكتاب والتسجيل وعلّم موضعي والرجوع لموضع الحفظ.", "القارئ"),
        Section("علامة الموضع", "على كل حديث أيقونة علامة، وعلامة واحدة لكل كتاب: الجديدة تلغي القديمة.", "القارئ"),
        Section("تسجيل حفظ أو مراجعة", "تحدد الأحاديث أو الصفحة، وتختار دورية المراجعة، ثم حفظ أو مراجعة أو إزالة.", "تسجيل"),
        Section("من الراوي", "اختبار يعرض طرفًا من الحديث ويسألك عن راويه، وتختار من ثلاث إجابات.", "من الراوي"),
        Section("جدول المراجعة", "كل ما حان موعد مراجعته مرتبًا بالتاريخ: اليوم، وغدًا، وهذا الأسبوع، والكل.", "جدول المراجعة"),
        Section("تقدير تاريخ الختم", "يبيّن متى تختم على وتيرة معيّنة، مع تحديد نطاق التقدير.", "تقدير تاريخ الختم"),
        Section("الإعدادات", "الاسم وحجم الخط والألوان ووحدة الحفظ والتنبيهات والنسخ الاحتياطي والتحقق من التحديثات وسياسة الخصوصية.", "الإعدادات"),
    )

    @Composable
    private fun MockAppBar(title: String) {
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth(), shadowElevation = 1.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.HelpOutline, contentDescription = null, tint = tint(Teal), modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = tint(Teal), fontFamily = LocalKufi.current)
            }
        }
    }

    @Composable
    private fun SectionCard(s: Section, open: Boolean) {
        Surface(color = CardBg, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp), shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp) {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextDark, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                    Icon(if (open) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown, contentDescription = null, tint = tint(Teal))
                }
                if (open) {
                    Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                        Text(s.body, fontSize = 14.sp, color = TextDark, lineHeight = 22.sp)
                        Spacer(Modifier.height(10.dp))
                        Surface(color = tint(Teal).copy(alpha = 0.10f), shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable { }) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.MenuBook, contentDescription = null, tint = tint(Teal), modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("افتح الشاشة: " + s.target, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tint(Teal))
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aboutScreen() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme {
                    Column(Modifier.fillMaxSize().background(ScreenBg)) {
                        MockAppBar("شرح استخدام التطبيق")
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            Spacer(Modifier.height(6.dp))
                            Text("كل قسم مكتوب بالفصحى، وفيه زر ينقلك إلى الشاشة نفسها.",
                                fontSize = 13.sp, color = SubText, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
                            sections.forEachIndexed { i, s -> SectionCard(s, open = i < 2) }
                            Spacer(Modifier.height(20.dp))
                        }
                    }
                }
            }
        }
        idle(1500)
        draw(activity, "about-screen.png")
    }

    @Test
    fun aboutDrawer() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme {
                    Box(Modifier.fillMaxSize().background(ScreenBg)) {
                        ModalDrawerSheet(modifier = Modifier.width(300.dp), drawerContainerColor = CardBg) {
                            Column(Modifier.fillMaxHeight().padding(top = 30.dp)) {
                                Text("رفيق حفظ السُّنَّة", color = Color(0xFF157A3C), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
                                DrawerItem(Icons.Default.Home, "الرئيسية", tint(Color(0xFF455A64))) {}
                                DrawerItem(Icons.Default.MenuBook, "القراءة والحفظ", tint(Color(0xFF5D4037))) {}
                                DrawerItem(Icons.Default.Check, "تسجيل حفظ أو مراجعة", Color(0xFF157A3C)) {}
                                DrawerItem(Icons.Default.Person, "من الراوي", tint(Color(0xFF6A1B9A))) {}
                                DrawerItem(Icons.Default.Folder, "كتبي", Color(0xFF157A3C)) {}
                                DrawerItem(Icons.Default.DateRange, "جدول المراجعة", SubText) {}
                                DrawerItem(Icons.Default.Star, "تقدير تاريخ الختم", tint(Color(0xFFC62828))) {}
                                // الجديد: مكانه هنا في القائمة نفسها
                                Surface(color = Color(0xFF157A3C).copy(alpha = 0.10f), modifier = Modifier.fillMaxWidth()) {
                                    DrawerItem(Icons.Default.HelpOutline, "شرح استخدام التطبيق", tint(Color(0xFF157A3C))) {}
                                }
                                DrawerItem(Icons.Default.Settings, "الإعدادات", tint(Color(0xFF6D4C41))) {}
                            }
                        }
                    }
                }
            }
        }
        idle(1200)
        draw(activity, "about-drawer.png")
    }
}
