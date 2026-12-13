package com.hazem.rafiqalsunnah

/**
 * نسخة جوجل بلاي: بلا أي بيانات لمجلدات الشيخ يحيى اليحيى.
 *
 * شاشات المجلدات مقفولة في النسختين أصلًا (Features.VOLUMES = false)، وهذه النسخة
 * لا تحمل حتى أسماء المجلدات وأرقام صفحاتها. البيانات كاملة موجودة في نسخة direct.
 */
object Seed {
    val volumes: List<VolumeDef> = emptyList()
    val totalPages: Int = 0
    fun volume(n: Int): VolumeDef = volumes.firstOrNull { it.num == n } ?: VolumeDef(0, "", "", 0, emptyList())
}
