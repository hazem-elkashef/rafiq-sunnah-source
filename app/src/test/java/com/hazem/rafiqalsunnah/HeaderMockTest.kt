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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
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

/** ماكيت هيدر التطبيق: الحالي، وبلا تشكيل بخط Cairo، وبالتشكيل بخط Amiri. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
class HeaderMockTest {

    private val dir = File("/downloads/header-mock").apply { mkdirs() }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400))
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

    /** نفس بناء AppBar الحقيقي: Surface + Row + أيقونة القائمة + أيقونة الرئيسية + العنوان بلون pal.mem. */
    @Composable
    private fun Header(title: String, fam: FontFamily?, weight: FontWeight, sizeSp: Int) {
        Surface(color = CardBg, shadowElevation = 2.dp) {
            Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {}) { Icon(Icons.Default.Menu, contentDescription = "القائمة", tint = Color(ColMemDef)) }
                Row(Modifier.weight(1f), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Home, contentDescription = null, tint = Color(ColMemDef), modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(title, color = Color(ColMemDef), fontSize = sizeSp.sp, fontWeight = weight,
                        textAlign = TextAlign.Center, maxLines = 1, softWrap = false, fontFamily = fam,
                        modifier = Modifier.padding(horizontal = 4.dp))
                }
                Spacer(Modifier.width(44.dp))
            }
        }
    }

    @Test
    fun mocks() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val cairo = FontFamily(
            Font("fonts/Cairo-Variable.ttf", ctx.assets, weight = FontWeight.Bold),
            Font("fonts/Cairo-Variable.ttf", ctx.assets, weight = FontWeight.Normal))
        val amiri = FontFamily(Font("fonts/Amiri-Regular.ttf", ctx.assets))

        fun render(name: String, caption: String, content: @Composable () -> Unit) {
            activity.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(Modifier.fillMaxSize().background(ScreenBg)) {
                        Text(caption, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF546E7A),
                            modifier = Modifier.fillMaxWidth().background(Color(0xFFECEFF1)).padding(10.dp), textAlign = TextAlign.Center)
                        content()
                        Spacer(Modifier.height(8.dp))
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("—", fontSize = 12.sp, color = Color(0xFFBDBDBD))
                        }
                    }
                }
            }
            capture(activity, name)
        }

        // ١) الحالي: Cairo بالتشكيل (زي 1.4.83)
        render("A-current-cairo-tashkeel.png", "الحالي في ١.٤.٨٣ — Cairo بالتشكيل (العلامات معلّقة فوق الكلمة)") { Header("رفيق حفظ السُّنَّة", cairo, FontWeight.Bold, 23) }
        // ٢) Cairo بلا تشكيل
        render("B-cairo-no-tashkeel.png", "مقترح ١ — نفس الخط Cairo من غير تشكيل") { Header("رفيق حفظ السنة", cairo, FontWeight.Bold, 23) }
        // ٣) Amiri بالتشكيل
        render("C-amiri-tashkeel.png", "مقترح ٢ — خط Amiri بالتشكيل") { Header("رفيق حفظ السُّنَّة", amiri, FontWeight.Bold, 23) }
    }
}
