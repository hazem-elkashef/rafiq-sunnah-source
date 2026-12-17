package com.hazem.rafiqalsunnah

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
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
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** صور من التطبيق الحقيقي للنصوص التي صارت أطول بعد تحويلها إلى الفصحى. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ar-rSA-w360dp-h640dp-xxhdpi")
class Fusha93ShotsTest {

    private val dir = File(System.getProperty("shot.dir") ?: "/downloads/shots93").apply { mkdirs() }

    private fun idle(ms: Long = 600) {
        shadowOf(Looper.getMainLooper()).idle()
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun draw(view: View, name: String) {
        val w = if (view.width > 0) view.width else 1080
        val h = if (view.height > 0) view.height else 1920
        view.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        view.layout(0, 0, w, h)
        idle()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(android.graphics.Color.WHITE)
        view.draw(Canvas(bmp))
        File(dir, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("SHOT $name ${w}x$h")
    }

    private fun dismissDialogs() {
        ShadowDialog.getShownDialogs().forEach { d ->
            try { d.dismiss() } catch (e: Throwable) {}
        }
        idle(120)
    }

    /** A dialog lives in its own window, so it is drawn from its own decor view. */
    private fun capture(activity: Activity, name: String) {
        idle()
        val dlg = ShadowDialog.getLatestDialog()
        val view = if (dlg != null && dlg.isShowing) dlg.window!!.decorView else activity.window.decorView
        draw(view, name)
    }

    private fun swipeUp(root: View, times: Int) {
        repeat(times) {
            val x = (root.width / 2).toFloat()
            var t = SystemClock.uptimeMillis()
            root.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, root.height * 0.80f, 0))
            repeat(12) { i ->
                t += 16
                idle(10)
                root.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_MOVE, x, root.height * (0.80f - 0.45f * (i + 1) / 12f), 0))
            }
            t += 16
            root.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_UP, x, root.height * 0.35f, 0))
            idle(200)
        }
    }

    private fun tap(root: View, fx: Float, fy: Float) {
        val t = SystemClock.uptimeMillis()
        val x = root.width * fx
        val y = root.height * fy
        root.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        idle(60)
        root.dispatchTouchEvent(MotionEvent.obtain(t, t + 80, MotionEvent.ACTION_UP, x, y, 0))
        idle(120)
    }

    private fun tapFast(root: View, fx: Float, fy: Float) {
        val t = SystemClock.uptimeMillis()
        val x = root.width * fx
        val y = root.height * fy
        root.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        shadowOf(Looper.getMainLooper()).idle()
        root.dispatchTouchEvent(MotionEvent.obtain(t, t + 80, MotionEvent.ACTION_UP, x, y, 0))
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** شبكة فاشلة فورًا حتى تظهر رسالة تعذّر الاتصال في التطبيق الحقيقي. */
    private fun failNetwork() {
        java.net.ProxySelector.setDefault(object : java.net.ProxySelector() {
            override fun select(uri: java.net.URI): MutableList<java.net.Proxy> =
                mutableListOf(java.net.Proxy(java.net.Proxy.Type.HTTP, java.net.InetSocketAddress("127.0.0.1", 1)))
            override fun connectFailed(uri: java.net.URI, sa: java.net.SocketAddress, ioe: java.io.IOException) {}
        })
    }

    @Test
    fun errorShot() {
        failNetwork()
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val store = Store(ctx)
        val st = AppState(store)
        activity.setContent {
            CompositionLocalProvider(LocalPal provides st.pal(), LocalLayoutDirection provides LayoutDirection.Rtl) {
                RafiqTheme { Column(Modifier.fillMaxSize().background(ScreenBg)) { SettingsScreen(st) {} } }
            }
        }
        capture(activity, "tmp-layout.png")
        dismissDialogs()
        swipeUp(activity.window.decorView, 8)
        dismissDialogs()
        capture(activity, "tmp-layout2.png")
        tap(activity.window.decorView, 0.5f, 0.962f)
        idle(2000)
        dismissDialogs()
        capture(activity, "93-settings-error.png")
        swipeUp(activity.window.decorView, 2)
        dismissDialogs()
        capture(activity, "93-settings-error-scrolled.png")
    }

    @Test
    fun fushaShots() {
        java.net.ProxySelector.setDefault(null)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        val ctx = activity.applicationContext
        val store = Store(ctx)
        val st = AppState(store)

        fun shot(name: String, content: @Composable () -> Unit) {
            dismissDialogs()
            activity.setContent {
                CompositionLocalProvider(
                    LocalPal provides st.pal(),
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                ) {
                    RafiqTheme {
                        Column(Modifier.fillMaxSize().background(ScreenBg)) { content() }
                    }
                }
            }
            capture(activity, name)
        }

        // «لا توجد مجلدات مضافة بعد» — عنوان قسم فارغ في شاشة كتبي
        shot("93-books-empty.png") { BooksScreen(st) {} }
        swipeUp(activity.window.decorView, 2)
        dismissDialogs()
        capture(activity, "93-books-empty-scrolled.png")

        // «لم يُرفع بعد» — تحت خانة رفع كل مجلد في شاشة تحميل الملفات
        shot("93-import-dialog.png") { ImportDialog(st) {} }

        // «جارٍ التحقق…» ثم رسالة تعذّر الاتصال — في سطر التحقق من التحديثات
        shot("93-settings-top.png") { SettingsScreen(st) {} }
        swipeUp(activity.window.decorView, 8)
        dismissDialogs()
        capture(activity, "93-settings-bottom.png")
        // سطر «التحقق من التحديثات» هو آخر سطر في الشاشة
        tapFast(activity.window.decorView, 0.5f, 0.962f)
        capture(activity, "93-settings-checking.png")
        idle(3000)
        capture(activity, "93-settings-error.png")
        swipeUp(activity.window.decorView, 2)
        capture(activity, "93-settings-error-scrolled.png")
    }
}
