package com.jayveerraj.documents

enum class FileKind { Pdf, Book, Document, Spreadsheet, Presentation }

/**
 * A file the user opened before. [page] is zero-based: the page of a PDF, the chapter of a book or
 * the sheet of a spreadsheet. [fraction] is how far down the chapter or document (0 to 1).
 * [author] and [chapterTitle] are only set for books.
 */
data class RecentFile(
    val uri: String,
    val name: String,
    val kind: FileKind,
    val page: Int,
    val fraction: Float,
    val author: String = "",
    val chapterTitle: String = "",
)

object RecentFiles {
    const val MAX = 20

    /** One file per line: `kind<TAB>page<TAB>fraction<TAB>uri<TAB>name<TAB>author<TAB>chapterTitle`. */
    fun encode(files: List<RecentFile>): String =
        files.joinToString("\n") {
            listOf(it.kind.name, it.page, it.fraction, it.uri, clean(it.name), clean(it.author), clean(it.chapterTitle)).joinToString("\t")
        }

    fun decode(text: String?): List<RecentFile> =
        text.orEmpty().lineSequence().mapNotNull { line ->
            val parts = line.split('\t', limit = 7)
            if (parts.size != 7 || parts[3].isBlank()) return@mapNotNull null
            RecentFile(
                uri = parts[3],
                name = parts[4],
                kind = FileKind.entries.firstOrNull { it.name == parts[0] } ?: return@mapNotNull null,
                page = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0,
                fraction = parts[2].toFloatOrNull()?.takeIf { !it.isNaN() }?.coerceIn(0f, 1f) ?: 0f,
                author = parts[5],
                chapterTitle = parts[6],
            )
        }.toList()

    /** Puts [file] at the top, replacing an older entry for the same file, and keeps at most [MAX]. */
    fun add(files: List<RecentFile>, file: RecentFile): List<RecentFile> =
        (listOf(file) + files.filter { it.uri != file.uri }).take(MAX)

    private fun clean(text: String) = text.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')
}
