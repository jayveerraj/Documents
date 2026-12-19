package com.jayveerraj.documents.pdf

import com.jayveerraj.documents.ReaderTheme

/** How PDF pages are coloured for each reader theme: white paper becomes [paper] and black text becomes [ink]. */
enum class PageTheme(val readerTheme: ReaderTheme, val background: Long, val paper: Long, val ink: Long) {
    Light(ReaderTheme.Light, 0xFFE4E4E4, 0xFFFFFFFF, 0xFF000000),
    Paper(ReaderTheme.Paper, 0xFFE2DCCF, 0xFFF6F1E7, 0xFF2E2A24),
    Sepia(ReaderTheme.Sepia, 0xFFD8CCB2, 0xFFF4ECD8, 0xFF5B4636),
    Dark(ReaderTheme.Dark, 0xFF121212, 0xFF000000, 0xFFDDDDDD),
    ;

    companion object {
        fun of(theme: ReaderTheme): PageTheme = entries.first { it.readerTheme == theme }
    }
}
