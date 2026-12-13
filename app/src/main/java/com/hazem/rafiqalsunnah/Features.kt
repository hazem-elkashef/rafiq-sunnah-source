package com.hazem.rafiqalsunnah

/**
 * مفاتيح الميزات (feature switches).
 *
 * كل ميزة هنا مقفولة بقيمة ثابتة، والكود بتاعها فاضل في المشروع زي ما هو.
 * لما الميزة تتفتح، بتتغيّر القيمة دي لوحدها من غير أي تعديل تاني.
 *
 * المجلدات الاثنا عشر للشيخ يحيى اليحيى مقفولة لحد ما يوصل إذن المؤلف.
 */
object Features {

    /** المجلدات: القراءة والتصفح فقط. تسجيل الحفظ على المجلدات شغال دايمًا. */
    const val VOLUMES: Boolean = false

    /** استيراد ملفات المجلدات (وورد/PDF) من شاشة الملفات. */
    const val VOLUME_IMPORT: Boolean = false

    /** صفحة «روابط مهمة» (الصوتيات والشروح). */
    const val LINKS: Boolean = false

    /** هل الشاشة دي مسموح الوصول ليها في الوضع الحالي؟ */
    fun routeAllowed(sc: Scr): Boolean = when (sc) {
        Scr.Library, Scr.Reader, Scr.Grid, Scr.Volume -> VOLUMES
        Scr.Links -> LINKS
        else -> true
    }
}
