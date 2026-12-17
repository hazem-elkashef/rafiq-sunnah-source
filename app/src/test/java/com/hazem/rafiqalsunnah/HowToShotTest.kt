package com.hazem.rafiqalsunnah

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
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

/** لقطات من شاشة «شرح استخدام التطبيق» الحقيقية بعد بنائها. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
class HowToShotTest {

    private val dir = File(System.getProperty("shot.dir") ?: "/downloads/howto-shots").apply { mkdirs() }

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

    @Composable
    private fun Screen(st: AppState) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            RafiqTheme {
                CompositionLocalProvider(LocalPal provides st.pal()) {
                    Column(Modifier.fillMaxSize().background(ScreenBg)) { HowToScreen(st) {} }
                }
            }
        }
    }

    @Test
    fun howToClosed() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val st = AppState(Store(activity))
        activity.setContent { Screen(st) }
        idle(1500)
        draw(activity, "howto-1.png")
    }

    @Test
    fun howToAllOpen() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val st = AppState(Store(activity))
        activity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme {
                    CompositionLocalProvider(LocalPal provides st.pal()) {
                        Column(Modifier.fillMaxSize().background(ScreenBg)) {
                            AppBar(HowTo.TITLE, onBack = {}, icon = Icons.Default.HelpOutline, iconTint = tint(Teal), greenTitle = true, kufiTitle = true)
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                Text(HowTo.SUBTITLE, fontSize = 13.sp, color = SubText, lineHeight = 19.sp,
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
                                HowTo.items.forEach { item -> HowToCard(item, open = true, onToggle = {}, onOpen = {}) }
                                Spacer(Modifier.height(22.dp))
                            }
                        }
                    }
                }
            }
        }
        idle(1500)
        draw(activity, "howto-all.png")
    }

    @Test
    fun drawerOrder() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val st = AppState(Store(activity))
        activity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme {
                    CompositionLocalProvider(LocalPal provides st.pal()) {
                        Box(Modifier.fillMaxSize().background(ScreenBg)) {
                            ModalDrawerSheet(modifier = Modifier.width(300.dp), drawerContainerColor = CardBg) {
                                Column(Modifier.fillMaxHeight().padding(top = 30.dp)) {
                                    Text("رفيق حفظ السُّنَّة", color = Color(ColMemDef), fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
                                    DrawerItem(Icons.Default.Home, "الرئيسية", tint(Color(0xFF455A64))) {}
                                    DrawerItem(Icons.Default.MenuBook, "القراءة والحفظ", tint(Color(0xFF5D4037))) {}
                                    DrawerItem(Icons.Default.Check, "تسجيل حفظ أو مراجعة", Color(ColMemDef)) {}
                                    DrawerItem(Icons.Default.Person, "من الراوي", tint(Color(0xFF6A1B9A))) {}
                                    DrawerItem(Icons.Default.Folder, "كتبي", Color(ColMemDef)) {}
                                    DrawerItem(Icons.Default.DateRange, "جدول المراجعة", SubText) {}
                                    DrawerItem(Icons.Default.CalendarMonth, "تقدير تاريخ الختم", tint(Color(0xFFC62828))) {}
                                    DrawerItem(Icons.Default.Settings, "الإعدادات", tint(Color(0xFF6D4C41))) {}
                                    DrawerItem(Icons.Default.HelpOutline, HowTo.TITLE, tint(Teal)) {}
                                    DrawerItem(Icons.Default.Update, "التحقق من التحديثات", tint(Color(0xFF2E7D32))) {}
                                    DrawerItem(Icons.Default.Share, "مشاركة التطبيق", tint(Color(0xFFC62828))) {}
                                }
                            }
                        }
                    }
                }
            }
        }
        idle(1200)
        draw(activity, "howto-drawer.png")
    }
}
