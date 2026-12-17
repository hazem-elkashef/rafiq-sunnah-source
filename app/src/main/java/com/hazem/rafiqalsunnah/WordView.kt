package com.hazem.rafiqalsunnah

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * حجم ولون خط عرض ملف الوورد. الاختيارات محفوظة في نفس تفضيلات التطبيق
 * ("rafiq_app") وتخصّ شاشة عرض الوورد وحدها، ولا تغيّر خط التطبيق.
 */
object WordStyle {
    /** خمس خطوات من صغير لكبير، بالقيمة sp. */
    val sizes = listOf(7f, 8f, 9f, 10.5f, 12.5f)
    val sizeNames = listOf("صغير", "صغير+", "متوسط", "كبير", "كبير+")

    /** ألوان مقروءة على خلفية القراءة الفاتحة. */
    val colors = listOf(
        0xFF212121, 0xFF3E2723, 0xFF0D47A1, 0xFF1B5E20, 0xFF4A148C, 0xFFB71C1C
    )
    val colorNames = listOf("أسود", "بني", "أزرق", "أخضر", "بنفسجي", "أحمر")

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("rafiq_app", Context.MODE_PRIVATE)

    fun sizeIndex(ctx: Context): Int = prefs(ctx).getInt("word_size", 2).coerceIn(0, sizes.size - 1)
    fun colorIndex(ctx: Context): Int = prefs(ctx).getInt("word_color", 0).coerceIn(0, colors.size - 1)

    fun setSizeIndex(ctx: Context, i: Int) {
        prefs(ctx).edit().putInt("word_size", i.coerceIn(0, sizes.size - 1)).apply()
    }

    fun setColorIndex(ctx: Context, i: Int) {
        prefs(ctx).edit().putInt("word_color", i.coerceIn(0, colors.size - 1)).apply()
    }
}

/** أزرار الحجم والألوان، مشتركة بين شاشة العرض وقسم الإعدادات. */
@Composable
fun WordStyleControls(
    sizeIdx: Int,
    colorIdx: Int,
    onSize: (Int) -> Unit,
    onColor: (Int) -> Unit
) {
    val pal = LocalPal.current
    Column(Modifier.fillMaxWidth()) {
        Text("حجم الخط", fontSize = 15.sp, fontFamily = LocalKufi.current, color = SubStrong)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in WordStyle.sizes.indices) {
                val on = i == sizeIdx
                Box(
                    Modifier.weight(1f).height(38.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (on) pal.mem.copy(alpha = 0.18f) else pal.row)
                        .border(1.dp, if (on) pal.mem else pal.line, RoundedCornerShape(8.dp))
                        .clickable { onSize(i) },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "أ", fontSize = (11 + i * 3).sp, fontFamily = LocalKufi.current,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        color = if (on) pal.mem else pal.text
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(WordStyle.sizeNames[sizeIdx], fontSize = 13.sp, fontFamily = LocalKufi.current, color = SubStrong)
        Spacer(Modifier.height(10.dp))
        Text("لون الخط", fontSize = 15.sp, fontFamily = LocalKufi.current, color = SubStrong)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (i in WordStyle.colors.indices) {
                val on = i == colorIdx
                Box(
                    Modifier.size(34.dp).clip(CircleShape)
                        .background(Color(WordStyle.colors[i]))
                        .border(if (on) 3.dp else 1.dp, if (on) pal.mem else pal.line, CircleShape)
                        .clickable { onColor(i) }
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(WordStyle.colorNames[colorIdx], fontSize = 13.sp, fontFamily = LocalKufi.current, color = SubStrong)
    }
}

/** بيحوّل سطر علامة الصفحة [[صفحة 12]] لسطر فاصل مقروء، وبيسيب باقي النص زي ما هو. */
fun wordDisplayText(t: String): String = t.split("\n").joinToString("\n") { line ->
    val m = Regex("^\\[\\[\\s*صفحة\\s*([0-9٠-٩]+)\\s*\\]\\]$").find(line.trim())
    if (m == null) line else "— صفحة " + m.groupValues[1] + " —"
}

/**
 * شاشة عرض نص ملف الوورد المستورد لمجلد. التغيير في الحجم أو اللون يظهر
 * فورًا على النص، ويُحفظ ليصبح الافتراضي بعد كده.
 */
@Composable
fun WordViewDialog(vol: Int, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    var sizeIdx by remember { mutableIntStateOf(WordStyle.sizeIndex(ctx)) }
    var colorIdx by remember { mutableIntStateOf(WordStyle.colorIndex(ctx)) }
    val text = remember(vol) { VolStore.wordText(ctx, vol)?.let { wordDisplayText(it) } }

    AlertDialog(
        onDismissRequest = onClose,
        containerColor = pal.card,
        titleContentColor = pal.text,
        textContentColor = pal.text,
        title = {
            Text("المجلد " + num(vol) + " · ملف الوورد · " + num(Seed.volume(vol).pages) + " صفحة",
                fontSize = 18.sp, fontFamily = LocalKufi.current, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                WordStyleControls(
                    sizeIdx = sizeIdx, colorIdx = colorIdx,
                    onSize = { sizeIdx = it; WordStyle.setSizeIndex(ctx, it) },
                    onColor = { colorIdx = it; WordStyle.setColorIndex(ctx, it) }
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().heightIn(max = 380.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(pal.bg)
                        .border(1.dp, pal.line, RoundedCornerShape(10.dp))
                        .verticalScroll(rememberScrollState())
                        .padding((WordStyle.sizes[sizeIdx] * 0.8f).dp)
                ) {
                    if (text.isNullOrBlank()) {
                        Text("لا يوجد ملف وورد محفوظ لهذا المجلد.",
                            fontSize = 15.sp, fontFamily = LocalKufi.current, color = pal.sub)
                    } else {
                        Text(
                            text, fontFamily = LocalKufi.current,
                            fontSize = WordStyle.sizes[sizeIdx].sp,
                            lineHeight = (WordStyle.sizes[sizeIdx] * 1.9f).sp,
                            color = Color(WordStyle.colors[colorIdx])
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("إغلاق", fontFamily = LocalKufi.current) } }
    )
}

/** قسم الإعدادات: نفس التحكم، ويُحفظ كافتراضي لشاشة عرض الوورد. */
@Composable
fun WordStyleSettingRow() {
    val ctx = LocalContext.current
    var sizeIdx by remember { mutableIntStateOf(WordStyle.sizeIndex(ctx)) }
    var colorIdx by remember { mutableIntStateOf(WordStyle.colorIndex(ctx)) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp)) {
        WordStyleControls(
            sizeIdx = sizeIdx, colorIdx = colorIdx,
            onSize = { sizeIdx = it; WordStyle.setSizeIndex(ctx, it) },
            onColor = { colorIdx = it; WordStyle.setColorIndex(ctx, it) }
        )
    }
}
