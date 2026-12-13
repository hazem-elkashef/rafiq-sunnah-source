package com.hazem.rafiqalsunnah

data class BookDef(val name: String, val start: Int)
data class VolumeDef(val num: Int, val title: String, val sub: String, val pages: Int, val books: List<BookDef>) {
    fun endOf(i: Int): Int = if (i + 1 < books.size) books[i + 1].start - 1 else pages
    fun bookAt(page: Int): Int = books.indexOfLast { it.start <= page }.coerceAtLeast(0)
}

