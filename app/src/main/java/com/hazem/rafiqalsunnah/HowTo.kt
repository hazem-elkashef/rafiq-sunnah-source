package com.hazem.rafiqalsunnah

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDropUp
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * شاشة «شرح استخدام التطبيق» — تفتح من القائمة الجانبية، تحت «الإعدادات».
 *
 * كل قسم قابل للفتح، وكل قسم فيه زر بينقل المستخدم للشاشة نفسها (رابط عميق)،
 * فالشاشة دليل عملي مش نص مقروء بس.
 * النصوص بالفصحى، ومصطلحاتها هي نفسها المكتوبة جوه التطبيق بالحرف.
 */
object HowTo {

    /** عنوان الشاشة والبند في القائمة الجانبية. */
    const val TITLE: String = "شرح استخدام التطبيق"

    /** سطر تحت العنوان. */
    const val SUBTITLE: String = "كل قسم مكتوب بالفصحى، وفيه زر ينقلك إلى الشاشة نفسها."

    class Item(
        val title: String,
        val paragraphs: List<String>,
        /** اسم الشاشة كما هو مكتوب في التطبيق، يظهر في الزر. */
        val target: String,
        val open: (AppState) -> Unit
    )

    /** يفتح قارئ الكتب الثلاثة على الكتاب الذي كان فيه. */
    private fun openReader(st: AppState) {
        st.readerHadith = 0
        st.go(Scr.BookRead)
    }

    val items: List<Item> = listOf(

        Item(
            "الرئيسية",
            listOf(
                "تعرض لك حالة حفظك في الكتب الثلاثة كلها مرة واحدة. الدائرة الكبيرة تبيّن نسبة ما حفظته، وبجانبها ثلاثة أعداد: **محفوظ** (ما حفظته ولم يحن موعد مراجعته بعد، باللون الأخضر)، **يحتاج مراجعة** (ما حفظته وقد فات موعده، باللون الأحمر)، **غير محفوظ** (ما لم تسجّله بعد، باللون الرمادي). وإذا ضغطت على أي عدد منها عرضت لك قائمته بالتفصيل.",
                "وتحت ذلك «آخر حفظ» (يفتح لك آخر حديث توقفت عنده)، و«مراجعات اليوم»، و«المراجعة القادمة» (أقرب تاريخ قادم)، وبطاقة «من الراوي»."
            ),
            "الرئيسية"
        ) { st -> st.go(Scr.Track) },

        Item(
            "القراءة والحفظ",
            listOf(
                "فيها الكتب الثلاثة: الأربعون النووية، ورياض الصالحين، وعمدة الأحكام. تحت كل كتاب عدد أحاديثه وآخر موضع وصلت إليه. وفي أعلاها **فلتر**: اكتب فيه اسم راوٍ (مثل «أبو هريرة») أو كلمة من الحديث أو اسم كتاب، فتقتصر الكتب الثلاثة على ما فيه هذه الكلمة فقط. ويبقى الفلتر فعّالًا حتى تضغط «مسح»، ويعرض لك كل كتاب عدد النتائج داخله."
            ),
            "القراءة والحفظ"
        ) { st -> st.go(Scr.ReadPick) },

        Item(
            "القارئ وشريط الكتاب",
            listOf(
                "عند فتح كتاب، يعرض الشريط العلوي اسم الكتاب الذي أنت فيه، وتحته اسم الباب. وأسفلهما أزرار: تكبير الخط وتصغيره، و«الألوان» (لون المتن ولون الورق)، و«الفهرس»، و«بحث في الكتاب»، و«تسجيل»، و«علّم موضعي على الحديث»، و«الرجوع لموضع الحفظ».",
                "**الفهرس** يعرض الأبواب بترتيب الكتاب، وفيه شريط جانبي يبيّن موضعك من الكتاب. اضغط أي باب ينتقل بك إلى أول حديث فيه.",
                "**بحث في الكتاب** يبحث داخل الكتاب المفتوح فقط: اكتب رقم حديث (مثل ٧٣٥) أو أي كلمة في الحديث، فيعرض النتائج، واضغط النتيجة تنتقل إليها.",
                "وإذا كان **الفلتر** فعّالًا، جرى البحث داخل نتائجه، ويظهر شريط صغير في الأعلى يبيّن أن الفلتر فعّال مع زر «مسح»."
            ),
            "القارئ"
        ) { st -> openReader(st) },

        Item(
            "علامة الموضع",
            listOf(
                "على كل حديث في القارئ أيقونة علامة. اضغط عليها يُحفظ موضعك في هذا الكتاب، وتمتلئ الأيقونة. **علامة واحدة لكل كتاب**: إذا حددت علامة جديدة أُزيلت القديمة، فيبقى المحفوظ دائمًا آخر موضع توقفت عنده. وزر «الرجوع لموضع الحفظ» يعيدك إليه في أي وقت."
            ),
            "القارئ"
        ) { st -> openReader(st) },

        Item(
            "تسجيل حفظ أو مراجعة",
            listOf(
                "هنا تسجّل ما حفظته. حدّد الأحاديث التي حفظتها (أو الصفحة كاملة)، واختر «دورية المراجعة» (كل كم يوم تحب أن تراجعها)، واضغط **حفظ** إن كانت المرة الأولى، أو **مراجعة** إن راجعتها مرة أخرى، أو **إزالة** إن أردت إزالتها من حسابك. وفيه فلتر في الأعلى مثل فلتر «القراءة والحفظ»، و«نطاق التسجيل» إن أردت تسجيل باب واحد فقط. وفي أعلى اليمين «تاريخ التسجيل» يعرض آخر تاريخ سجلت فيه في الكتاب."
            ),
            "تسجيل حفظ أو مراجعة"
        ) { st -> st.go(Scr.Grid) },

        Item(
            "من الراوي",
            listOf(
                "اختبار لنفسك: يعرض طرفًا من الحديث ويسألك عن راويه، وتختار من ثلاث إجابات. وتختار الكتاب والباب الذي تريد أن تُختبر فيه. وتظهر النسبة بعد الإجابة عن ١٠ أسئلة، وقبل ذلك يعرض عدد إجاباتك فقط. وما تخطئ فيه يُسجَّل لتراجعه."
            ),
            "من الراوي"
        ) { st -> st.go(Scr.Rawi) },

        Item(
            "جدول المراجعة",
            listOf(
                "كل ما حان موعد مراجعته، مرتبًا بالتاريخ: «اليوم» و«غدًا» و«هذا الأسبوع» (من الاثنين إلى الأحد) و«الكل». كل بطاقة تبيّن الكتاب وعدد الأحاديث المستحقة اليوم، وزر «مراجعة» ينقلك إلى التسجيل مباشرة. وما فات موعده عليه علامة ⚠."
            ),
            "جدول المراجعة"
        ) { st -> st.go(Scr.Schedule) },

        Item(
            "تقدير تاريخ الختم",
            listOf(
                "يبيّن لك: لو سرت على وتيرة معيّنة (كم حديثًا في اليوم أو الأسبوع أو الشهر)، فمتى تختم. ويمكنك تحديد «نطاق التقدير» (كل الكتب أو كتاب أو باب معيّن)، واختيار «الباقي من النطاق» أو «النطاق كاملًا»."
            ),
            "تقدير تاريخ الختم"
        ) { st -> st.go(Scr.Estimator) },

        Item(
            "الإعدادات",
            listOf(
                "فيها اسمك (يظهر في الترحيب)، وحجم خط التطبيق وألوانه، و«وحدة الحفظ» (حديث أو صفحة)، و«تفعيل التنبيهات» ووقتها، ولون كل حالة (محفوظ/مراجعة/غير محفوظ)، والنسخ الاحتياطي والاسترجاع، و«التحقق من التحديثات»، وسياسة الخصوصية والمصادر."
            ),
            "الإعدادات"
        ) { st -> st.go(Scr.Settings) }
    )
}

/** الشاشة كاملة: عنوان، سطر تعريفي، ثم الأقسام التسعة. */
@Composable
fun HowToScreen(st: AppState, onBack: () -> Unit) {
    // القسم الأول مفتوح عند الفتح، والباقي يُفتح بالضغط؛ ويُسمح بفتح أكثر من قسم معًا.
    var open by remember { mutableStateOf(setOf(0)) }
    AppBar(HowTo.TITLE, onBack = onBack, icon = Icons.Default.HelpOutline, iconTint = tint(Teal), greenTitle = true, kufiTitle = true)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Text(HowTo.SUBTITLE, fontSize = 13.sp, color = SubText, lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
        HowTo.items.forEachIndexed { i, item ->
            HowToCard(
                item = item,
                open = open.contains(i),
                onToggle = { open = if (open.contains(i)) open - i else open + i },
                onOpen = { item.open(st) }
            )
        }
        Spacer(Modifier.height(22.dp))
    }
}

@Composable
internal fun HowToCard(item: HowTo.Item, open: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    Surface(color = CardBg, shape = RoundedCornerShape(10.dp), shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp)) {
        Column(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().clickable { onToggle() }.padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(item.title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = TextDark,
                    modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
                Icon(if (open) Icons.Default.ArrowDropUp else Icons.Default.ArrowDropDown,
                    contentDescription = if (open) "طيّ القسم" else "فتح القسم", tint = tint(Teal), modifier = Modifier.size(26.dp))
            }
            if (open) {
                Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
                    item.paragraphs.forEachIndexed { i, p ->
                        if (i > 0) Spacer(Modifier.height(8.dp))
                        HowToBody(p)
                    }
                    Spacer(Modifier.height(11.dp))
                    Surface(color = tint(Teal).copy(alpha = 0.10f), shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth().clickable { onOpen() }) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MenuBook, contentDescription = null, tint = tint(Teal), modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("افتح الشاشة: " + item.target, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = tint(Teal))
                        }
                    }
                }
            }
        }
    }
}

/** نص الفقرة، مع تمييز الكلمات المحصورة بين **نجمتين** بالخط العريض. */
@Composable
private fun HowToBody(text: String) {
    val styled = remember(text) { bold(text) }
    Text(styled, fontSize = 14.sp, color = TextDark, lineHeight = 23.sp)
}

/** يحوّل **كلمة** إلى خط عريض داخل النص. */
private fun bold(text: String): AnnotatedString {
    val plain = StringBuilder()
    val ranges = ArrayList<IntRange>()
    var i = 0
    var strong = false
    while (i < text.length) {
        if (text.startsWith("**", i)) { strong = !strong; i += 2; continue }
        if (strong) {
            val from = plain.length
            while (i < text.length && !text.startsWith("**", i)) { plain.append(text[i]); i++ }
            if (plain.length > from) ranges.add(from until plain.length)
        } else {
            plain.append(text[i]); i++
        }
    }
    if (ranges.isEmpty()) return AnnotatedString(plain.toString())
    val b = AnnotatedString.Builder(plain.toString())
    ranges.forEach { b.addStyle(SpanStyle(fontWeight = FontWeight.Bold), it.first, it.last + 1) }
    return b.toAnnotatedString()
}
