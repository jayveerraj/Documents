package com.jayveerraj.documents

import android.net.Uri
import com.jayveerraj.documents.epub.EpubBook
import com.jayveerraj.documents.office.DocContent
import com.jayveerraj.documents.office.DocFile
import com.jayveerraj.documents.pdf.PdfFile

/** The file being read, with the viewer that shows it. */
sealed class OpenFile {
    abstract val uri: Uri
    abstract val name: String

    /** Opened from another app ("Open with" or share), so going back returns to that app. */
    abstract val external: Boolean

    /** The app may keep reading this file later, so it is listed under Recent. */
    abstract val remembered: Boolean

    abstract fun close()
}

class OpenPdf(
    override val uri: Uri,
    override val name: String,
    val file: PdfFile,
    val startPage: Int,
    override val external: Boolean,
    override val remembered: Boolean,
) : OpenFile() {
    override fun close() = file.close()
}

class OpenBook(
    override val uri: Uri,
    val book: EpubBook,
    val title: String,
    val startChapter: Int,
    val startFraction: Float,
    override val external: Boolean,
    override val remembered: Boolean,
) : OpenFile() {
    override val name get() = title
    override fun close() = book.close()
}

class OpenDoc(
    override val uri: Uri,
    val file: DocFile,
    val content: DocContent,
    override val name: String,
    val startPage: Int,
    val startFraction: Float,
    override val external: Boolean,
    override val remembered: Boolean,
) : OpenFile() {
    override fun close() = file.close()
}

/** A password-protected PDF waiting for its password. The password itself is never stored. */
data class PasswordRequest(val uri: Uri, val external: Boolean, val wrongPassword: Boolean)
