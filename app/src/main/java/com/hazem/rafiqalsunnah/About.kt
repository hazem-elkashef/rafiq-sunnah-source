package com.hazem.rafiqalsunnah

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * صفحة «حول التطبيق» في الإعدادات: التواصل مع المطور، والمصادر والرخص.
 *
 * كل قيمة هنا في مكان واحد، فتتغيّر في سطر واحد.
 * المصادر تُشحن مع التطبيق (مش بتتحمّل من الشبكة)، لأن الترخيص بيطلب
 * إن الإسناد يظهر للمستخدم، فيبقى متاح حتى من غير إنترنت.
 */
object About {

    /** واتساب المطور: القناة اللي بيستخدمها. */
    const val WHATSAPP_URL: String = "https://wa.me/Dr.HazemElkashef"

    /** بريد المطور. */
    const val DEV_EMAIL: String = "hazem.elkashef@gmail.com"

    /** عنوان قسم المصادر. */
    const val SOURCES_TITLE: String = "مصادر المحتوى"

    /** الكتب ومصدرها ورابط كل كتاب كما هو مكتوب في الإسناد. */
    val SOURCES: List<Triple<String, String, String>> = listOf(
        Triple("الأربعون النووية", "islamhouse.com/ar/books/5271", "https://islamhouse.com/ar/books/5271"),
        Triple("رياض الصالحين", "islamhouse.com/ar/books/111275", "https://islamhouse.com/ar/books/111275"),
        Triple("عمدة الأحكام", "islamhouse.com/ar/books/2832683", "https://islamhouse.com/ar/books/2832683")
    )

    /** إشعار رخصة خط العناوين (Cairo — SIL OFL 1.1)، مطلوب مع الخط. */
    const val FONT_LICENSE: String =
        "خط العناوين Cairo — حقوق ٢٠٠٩ لمشروع Cairo (github.com/Gue3bara/Cairo) — رخصة SIL Open Font License 1.1. النص الكامل للرخصة مرفق داخل التطبيق: assets/licenses/OFL-Cairo.txt"

    /** نص الإسناد كما وصل، بالعربية. */
    const val SOURCES_NOTE_AR: String =
        "النصوص من دار الإسلام (islamhouse.com)، تُستعمل وتُنشر بمختلف الوسائل دون تغيير في المحتوى العلمي، مع الإشارة إلى المصدر."

    /** نفس الإسناد بالإنجليزية. */
    const val SOURCES_NOTE_EN: String =
        "Content from IslamHouse (islamhouse.com), used and republished by any means without change to the scholarly content, with attribution to the source."

    /** بيفتح واتساب لو متثبّت، وإلا صفحة wa.me في المتصفح. */
    fun openWhatsApp(ctx: Context) {
        val direct = Intent(Intent.ACTION_VIEW, Uri.parse(WHATSAPP_URL)).apply {
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val ok = runCatching { ctx.startActivity(direct) }.isSuccess
        if (!ok) openUrl(ctx, WHATSAPP_URL)
    }

    /** بيفتح تطبيق البريد على العنوان. */
    fun openMail(ctx: Context) {
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + DEV_EMAIL)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val ok = runCatching { ctx.startActivity(i) }.isSuccess
        if (!ok) openUrl(ctx, "mailto:" + DEV_EMAIL)
    }
}
