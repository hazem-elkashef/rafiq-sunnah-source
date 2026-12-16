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
class BookViewerBarTest {

    private val dir = File(System.getProperty("shot.dir") ?: "/downloads/fix90").apply { mkdirs() }

    private fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(800))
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
        println("SHOT $name ${w}x$h")
    }

    @Test
    @Config(sdk = [35], qualifiers = "ar-rSA-w400dp-h888dp-xxhdpi")
    fun viewerBar() {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val store = Store(ctx)
        val bdir = File(ctx.filesDir, "books").apply { mkdirs() }
        File("/downloads/fix90/page.png").copyTo(File(bdir, "1005.png"), overwrite = true)
        ctx.getSharedPreferences("rafiq_books", android.content.Context.MODE_PRIVATE).edit()
            .putString("books", "[{\"id\":1005,\"name\":\"المستورد.pdf\",\"pages\":112,\"kind\":\"img\",\"added\":0}]")
            .apply()
        val st = AppState(store)
        st.vol = 1005
        st.jumpPage = 1
        activity.setContent {
            CompositionLocalProvider(
                LocalPal provides st.pal(),
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                RafiqTheme {
                    Column(Modifier.fillMaxSize().background(ScreenBg)) { BookViewerScreen(st, 1005) {} }
                }
            }
        }
        capture(activity, "viewer-bar-1200x2664.png")
    }
}
