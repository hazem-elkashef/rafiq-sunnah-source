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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

/** فحص علامات التشكيل في عنوان التطبيق: نفس النص بأربعة خطوط وبمقاس كبير. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
class TitleCheckTest {

    private val dir = File("/downloads/titlecheck").apply { mkdirs() }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500))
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
    fun fonts() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val title = "السُّنة   السّنة   السُّنَّة"
        val fonts = listOf(
            "Cairo Variable + وزن Bold مُصنَّع (زي العنوان)" to
                (FontFamily(Font("fonts/Cairo-Variable.ttf", ctx.assets, weight = FontWeight.Bold),
                            Font("fonts/Cairo-Variable.ttf", ctx.assets, weight = FontWeight.Normal)) to FontWeight.Bold),
            "Cairo Variable + وزن Normal" to
                (FontFamily(Font("fonts/Cairo-Variable.ttf", ctx.assets)) to FontWeight.Normal),
            "Cairo Variable + variationSettings wght=700" to
                (FontFamily(Font("fonts/Cairo-Variable.ttf", ctx.assets,
                    variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(
                        androidx.compose.ui.text.font.FontVariation.weight(700)))) to FontWeight.Normal),
            "Noto Kufi" to (FontFamily(Font("fonts/NotoKufiArabic-Regular.ttf", ctx.assets)) to FontWeight.Normal),
            "Amiri" to (FontFamily(Font("fonts/Amiri-Regular.ttf", ctx.assets)) to FontWeight.Normal)
        )
        activity.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Column(Modifier.fillMaxSize().background(Color.White).padding(8.dp)) {
                    fonts.forEach { (name, pair) ->
                        val (fam, w) = pair
                        Text(name, fontSize = 13.sp, color = Color.Gray)
                        Text(title, fontSize = 50.sp, fontWeight = w, fontFamily = fam, color = Color(0xFF157A3C))
                        Text(title, fontSize = 23.sp, fontWeight = w, fontFamily = fam, color = Color(0xFF157A3C))
                    }
                }
            }
        }
        capture(activity, "title-fonts.png")
    }
}
