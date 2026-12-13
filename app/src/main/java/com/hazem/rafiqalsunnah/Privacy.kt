package com.hazem.rafiqalsunnah

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * سياسة الخصوصية: نصّها مضمَّن في التطبيق (res/raw/privacy_policy.txt) ويُقرأ من الملف،
 * فتتغيّر في مكان واحد وتظهر في الإعدادات بدون إنترنت.
 */
object Privacy {
    fun text(ctx: android.content.Context): String = runCatching {
        ctx.resources.openRawResource(R.raw.privacy_policy)
            .bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrDefault("")
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val body = remember { Privacy.text(ctx) }
    AppBar("سياسة الخصوصية", onBack = onBack, icon = Icons.Default.PrivacyTip)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Surface(
            color = CardBg,
            modifier = Modifier.fillMaxWidth().padding(10.dp),
            shape = RoundedCornerShape(8.dp)
        ) {
            Text(body, fontSize = 14.sp, lineHeight = 24.sp, color = TextDark, modifier = Modifier.padding(14.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
}
