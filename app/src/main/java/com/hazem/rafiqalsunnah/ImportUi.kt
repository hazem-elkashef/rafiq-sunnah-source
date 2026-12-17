package com.hazem.rafiqalsunnah

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Whatsapp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/** اسم الملف زي ما بيتعرض في منتقي الملفات. */
private fun displayName(ctx: Context, uri: Uri): String? = try {
    ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
        val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (i >= 0 && c.moveToFirst()) c.getString(i) else null
    }
} catch (e: Exception) {
    null
}

/**
 * شاشة تحميل الملفات: استيراد ملف وورد موقّع لمجلد واحد، أو ملفات PDF للسكان الأصلي.
 * رقم مجلد الـPDF بيتقرا من اسم الملف: vol-03.pdf.
 */
@Composable
fun ImportDialog(st: AppState, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    var msg by remember { mutableStateOf("") }
    var tick by remember { mutableStateOf(0) }
    var openVol by remember { mutableStateOf(0) }

    val wordPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            when (val r = RafiqImport.check(ctx, uri)) {
                is ImportResult.Ok -> {
                    msg = if (VolStore.saveWord(ctx, r.file))
                        "تم استيراد المجلد " + r.file.vol + " — " + r.file.count + " حديثًا · " +
                            Seed.volume(r.file.vol).pages + " صفحة"
                    else "تعذّر حفظ الملف على الجهاز"
                    tick++
                }
                is ImportResult.Bad -> msg = r.why
            }
        }
    }

    // 1.4.30: رفع ملف PDF لكل مجلد على حدة. المجلد بيتحدد بالخانة اللي اترفع فيها،
    // واسم الملف اللي جاي من بره مالوش أي دور.
    var pendingVol by remember { mutableStateOf(0) }
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val vol = pendingVol
        pendingVol = 0
        if (uri != null && vol in 1..12) {
            val nm = displayName(ctx, uri)
            msg = if (VolStore.savePdf(ctx, vol, uri))
                "حُفظ ملف PDF للمجلد " + num(vol) + (if (nm.isNullOrBlank()) "" else " · " + nm)
            else "تعذّر حفظ الملف للمجلد " + num(vol)
            tick++
        }
    }

    val vols = remember(tick) { VolStore.importedVols(ctx) }

    AlertDialog(
        onDismissRequest = onClose,
        containerColor = pal.card, titleContentColor = pal.text, textContentColor = pal.text,
        title = { Text("تحميل الملفات", fontFamily = LocalKufi.current) },
        text = {
            Column(Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState())) {
                Text("استورد ملفات المجلدات الموقّعة. أي ملف معدَّل أو بلا توقيع رفيق يُرفض كاملًا. " +
                    "ويجب أن ينتهي كل صفحة بسطر علامة [[صفحة رقم]]، وأن يطابق عدد الصفحات عدد صفحات المجلد.",
                    fontSize = 14.sp, fontFamily = LocalKufi.current, color = SubText)
                Spacer(Modifier.height(14.dp))
                Button(onClick = {
                    wordPicker.launch(arrayOf(
                        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                        "application/octet-stream"))
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("استيراد ملف وورد", fontFamily = LocalKufi.current)
                }
                Spacer(Modifier.height(16.dp))
                Text("ملفات PDF — كل مجلد على حدة", fontSize = 16.sp, fontFamily = LocalKufi.current,
                    fontWeight = FontWeight.Bold, color = pal.text)
                Spacer(Modifier.height(4.dp))
                Text("اضغط «رفع» بجانب المجلد المطلوب. اسم الملف لا يهم، فالمجلد يُحدَّد بالخانة.",
                    fontSize = 13.sp, fontFamily = LocalKufi.current, color = SubText)
                Spacer(Modifier.height(6.dp))
                for (v in 1..12) {
                    val has = VolStore.hasPdf(ctx, v)
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("المجلد " + num(v), fontSize = 15.sp, fontFamily = LocalKufi.current,
                            color = pal.text, modifier = Modifier.weight(1f))
                        Text(if (has) "مرفوع ✓" else "لم يُرفع بعد", fontSize = 13.sp, fontFamily = LocalKufi.current,
                            color = if (has) pal.mem else SubText, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(0.dp))
                        OutlinedButton(onClick = { pendingVol = v; pdfPicker.launch(arrayOf("application/pdf")) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                            Text(if (has) "استبدال" else "رفع", fontSize = 13.sp, fontFamily = LocalKufi.current)
                        }
                    }
                }
                if (msg.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    Text(msg, fontSize = 15.sp, fontFamily = LocalKufi.current,
                        fontWeight = FontWeight.Bold, color = pal.text)
                }
                Spacer(Modifier.height(14.dp))
                Text("المجلدات على الجهاز", fontSize = 16.sp, fontFamily = LocalKufi.current, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                if (vols.isEmpty()) {
                    Text("لا توجد مجلدات بعد.", fontSize = 14.sp, fontFamily = LocalKufi.current, color = SubText)
                } else {
                    for (v in vols) {
                        Row(Modifier.fillMaxWidth()
                            .clickable(enabled = VolStore.hasWord(ctx, v)) { openVol = v }
                            .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("المجلد " + v + " · وورد " + (if (VolStore.hasWord(ctx, v)) "✓" else "—") +
                                " · PDF " + (if (VolStore.hasPdf(ctx, v)) "✓" else "—"),
                                fontSize = 15.sp, fontFamily = LocalKufi.current, color = pal.text,
                                modifier = Modifier.weight(1f))
                            if (VolStore.hasWord(ctx, v))
                                Text("عرض", fontSize = 14.sp, fontFamily = LocalKufi.current,
                                    fontWeight = FontWeight.Bold, color = pal.mem)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("إغلاق") } })

    if (openVol > 0) WordViewDialog(openVol) { openVol = 0 }
}

/** شاشة أول استخدام: رسالة دعم وزرارين بأيقونتين — واتساب وميل — من غير ما يظهر رقم ولا عنوان. بتظهر مرة واحدة بس. */
@Composable
fun WelcomeDialog() {
    val ctx = LocalContext.current
    val sp = remember { ctx.getSharedPreferences("rafiq_app", Context.MODE_PRIVATE) }
    var show by remember { mutableStateOf(!sp.getBoolean("welcome_seen", false)) }
    if (!show) return
    fun close() {
        sp.edit().putBoolean("welcome_seen", true).apply()
        show = false
    }
    Dialog(onDismissRequest = { close() }) { WelcomeCard(onClose = { close() }) }
}

/** جسم شاشة الترحيب. الكومبوزابل دي هي اللي بتترسم في التطبيق وفي صورة المراجعة، فالشكل واحد. */
@Composable
fun WelcomeCard(onClose: () -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val pal = LocalPal.current
    Surface(color = pal.card, shape = RoundedCornerShape(22.dp), shadowElevation = 10.dp,
        modifier = modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("أهلًا بك في رفيق حفظ السُّنَّة", fontSize = 21.sp, fontWeight = FontWeight.Bold,
                fontFamily = LocalKufi.current, color = pal.text, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
            Text("إن كان لديك كتاب أو ملف تريد حفظه، فاستورده من «مجلداتي» ← «استيراد ملف من الجهاز».",
                fontSize = 16.sp, fontFamily = LocalKufi.current, color = pal.text, textAlign = TextAlign.Center, lineHeight = 27.sp)
            Spacer(Modifier.height(10.dp))
            Text("وإن احتجت مساعدة، فراسلنا على واتساب أو أرسل لنا بريدًا إلكترونيًا.", fontSize = 15.sp,
                fontFamily = LocalKufi.current, color = SubText, textAlign = TextAlign.Center, lineHeight = 24.sp)
            Spacer(Modifier.height(20.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                ContactIcon(Icons.Default.Whatsapp, "واتساب", Color(0xFF25D366)) { About.openWhatsApp(ctx) }
                ContactIcon(Icons.Default.Mail, "ميل", Color(0xFF1565C0)) { About.openMail(ctx) }
            }
            Spacer(Modifier.height(18.dp))
            TextButton(onClick = onClose) {
                Text("إغلاق", fontSize = 16.sp, fontWeight = FontWeight.Bold, fontFamily = LocalKufi.current)
            }
        }
    }
}

@Composable
private fun ContactIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
        Surface(color = color, shape = CircleShape, modifier = Modifier.size(66.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color, fontFamily = LocalKufi.current)
    }
}
