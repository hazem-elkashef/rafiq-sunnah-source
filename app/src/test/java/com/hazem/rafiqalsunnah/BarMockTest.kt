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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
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

/** شريط الكتاب المثبّت: الحالي مقابل Cairo بدرجة ودرجتين. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
class BarMockTest {

    private val dir = File("/downloads/bar-mock").apply { mkdirs() }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(400))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun capture(activity: Activity, name: String) {
        idle()
        val root: View = activity.window.decorView
        val w = if (root.width > 0) root.width else 1080
        val h = if (root.height > 0) root.height else 400
        root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, w, h)
        idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        root.draw(Canvas(bmp))
        File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** نفس بناء BabBar في القارئ: خلفية F3EAD9 + سطر فاصل، بخط واختياري. */
    @Composable
    private fun Bar(text: String, sp: Int, fam: FontFamily?) {
        Column(Modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().background(Color(0xFFF3EAD9)).padding(horizontal = 14.dp, vertical = 7.dp)) {
                Text(text, fontSize = sp.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1A1A1A),
                    maxLines = 1, fontFamily = fam)
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFFD8CCB4)))
        }
    }

    @Test
    fun bars() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val cairo = FontFamily(
            Font("fonts/Cairo-Variable.ttf", ctx.assets, weight = FontWeight.Bold),
            Font("fonts/Cairo-Variable.ttf", ctx.assets, weight = FontWeight.Normal))
        val kitab = "كتاب آداب الطعام"

        fun render(name: String, content: @Composable () -> Unit) {
            activity.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(Modifier.fillMaxSize().background(Color.White)) { content() }
                }
            }
            capture(activity, name)
        }

        render("bar-current-14-default.png") { Bar(kitab, 14, null) }
        render("bar-16-cairo.png") { Bar(kitab, 16, cairo) }
        render("bar-18-cairo.png") { Bar(kitab, 18, cairo) }
    }
}
