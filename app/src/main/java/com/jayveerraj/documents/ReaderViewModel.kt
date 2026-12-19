package com.jayveerraj.documents

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jayveerraj.documents.epub.BookOpenException
import com.jayveerraj.documents.epub.EpubBook
import com.jayveerraj.documents.office.DocFile
import com.jayveerraj.documents.office.DocKind
import com.jayveerraj.documents.office.DocOpenException
import com.jayveerraj.documents.office.DocRenderer
import com.jayveerraj.documents.office.DocContent
import com.jayveerraj.documents.pdf.PdfFile
import com.jayveerraj.documents.pdf.PdfOpenException
import com.jayveerraj.documents.pdf.PdfSupport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/** Why a file couldn't be opened, as the message shown to the user. */
private class OpenFailure(val text: Int, val notFound: Boolean = false) : Exception()

class ReaderViewModel(application: Application) : AndroidViewModel(application) {
    private val app get() = getApplication<Application>()
    private val prefs = application.getSharedPreferences("reader", Context.MODE_PRIVATE)

    var recents by mutableStateOf(RecentFiles.decode(prefs.getString(KEY_RECENTS, null)))
        private set
    var document by mutableStateOf<OpenFile?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<Int?>(null)
        private set
    var passwordRequest by mutableStateOf<PasswordRequest?>(null)
        private set
    var settings by mutableStateOf(loadSettings())
        private set

    /**
     * Where the reader is, kept up to date by the viewer: the page of a PDF, the chapter of a book or
     * the sheet of a spreadsheet, and how far down it (books and office documents).
     */
    var currentPage = 0
    var currentFraction = 0f

    /** Removes copies left from last time; finished before a new copy can be made. */
    private val cleanup = viewModelScope.launch(Dispatchers.IO) { TempCopies.deleteAll(app) }

    /** Opens [uri] in the viewer for its type. A [password] is only ever given for a PDF that asked for one. */
    fun open(uri: Uri, external: Boolean, password: String? = null) {
        if (loading) return
        closeDocument()
        loading = true
        error = null
        passwordRequest = null
        viewModelScope.launch {
            val remembered = keepAccess(uri)
            try {
                cleanup.join()
                val saved = recents.firstOrNull { it.uri == uri.toString() }
                document = when (if (password != null) FileType.Pdf else detect(uri)) {
                    FileType.Pdf -> openPdf(uri, saved, password, external, remembered) ?: return@launch
                    FileType.Epub -> openBook(uri, saved, external, remembered)
                    FileType.Zip -> try {
                        openDoc(uri, saved, external, remembered)
                    } catch (e: DocOpenException) {
                        // Not an office document; it may still be a book whose first entry isn't "mimetype".
                        if (e.reason != DocOpenException.Reason.Unsupported) throw e
                        openBook(uri, saved, external, remembered)
                    }
                    FileType.Ole -> openDoc(uri, saved, external, remembered)
                    FileType.Unknown -> throw OpenFailure(R.string.error_unsupported)
                }
                savePosition()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val failure = failure(e)
                error = failure.text
                if (failure.notFound) recents.firstOrNull { it.uri == uri.toString() }?.let(::remove)
                if (remembered && recents.none { it.uri == uri.toString() }) releaseAccess(uri)
            } finally {
                loading = false
            }
        }
    }

    /** Works out the type from the first bytes of the file. */
    private suspend fun detect(uri: Uri): FileType = withContext(Dispatchers.IO) {
        val header = try {
            app.contentResolver.openInputStream(uri)?.use(FileType::readHeader)
                ?: throw FileNotFoundException(uri.toString())
        } catch (e: FileNotFoundException) {
            throw OpenFailure(R.string.error_not_found, notFound = true)
        } catch (e: SecurityException) {
            // Access to a recent file was taken back, for example after the file was moved.
            throw OpenFailure(R.string.error_not_found, notFound = true)
        } catch (e: Exception) {
            throw OpenFailure(R.string.error_damaged)
        }
        FileType.detect(header)
    }

    /** Opens a PDF, or asks for its password and returns null. */
    private suspend fun openPdf(uri: Uri, saved: RecentFile?, password: String?, external: Boolean, remembered: Boolean): OpenPdf? {
        val file = try {
            PdfFile.open(app, uri, password)
        } catch (e: PdfOpenException) {
            if (e.reason == PdfOpenException.Reason.Password && PdfSupport.advanced) {
                // Access is kept while the password is asked for, and given up in cancelPassword.
                passwordRequest = PasswordRequest(uri, external, wrongPassword = password != null)
                return null
            }
            throw e
        }
        val startPage = (saved?.takeIf { it.kind == FileKind.Pdf }?.page ?: 0).coerceIn(0, file.pageCount - 1)
        currentPage = startPage
        currentFraction = 0f
        return OpenPdf(uri, displayName(uri, "PDF"), file, startPage, external, remembered)
    }

    private suspend fun openBook(uri: Uri, saved: RecentFile?, external: Boolean, remembered: Boolean): OpenBook {
        val book = EpubBook.open(app, uri)
        val title = book.title.ifBlank { displayName(uri, "eBook").removeSuffix(".epub") }
        val position = saved?.takeIf { it.kind == FileKind.Book && it.page in book.spine.indices }
        currentPage = position?.page ?: 0
        currentFraction = position?.fraction ?: 0f
        return OpenBook(uri, book, title, currentPage, currentFraction, external, remembered)
    }

    private suspend fun openDoc(uri: Uri, saved: RecentFile?, external: Boolean, remembered: Boolean): OpenDoc {
        val file = DocFile.open(app, uri)
        val position = saved?.takeIf { it.kind.officeKind != null }
        val content = try {
            render(file, position?.page ?: 0)
        } catch (e: Exception) {
            file.close()
            if (e is CancellationException) throw e
            throw e as? DocOpenException ?: DocOpenException(DocOpenException.Reason.Damaged, e)
        }
        currentPage = position?.page?.takeIf { it in content.pages.indices } ?: 0
        currentFraction = position?.fraction ?: 0f
        return OpenDoc(uri, file, content, displayName(uri, "Document"), currentPage, currentFraction, external, remembered)
    }

    /**
     * Builds the pages away from the main thread, including the page shown first, so a broken file is
     * reported here. A file too large for memory gets a clear message.
     */
    private suspend fun render(file: DocFile, page: Int): DocContent = withContext(Dispatchers.Default) {
        try {
            DocRenderer.render(file).also { content -> content.html(if (page in content.pages.indices) page else 0) }
        } catch (e: OutOfMemoryError) {
            throw DocOpenException(DocOpenException.Reason.TooLarge, e)
        }
    }

    private fun failure(e: Exception): OpenFailure = when (e) {
        is OpenFailure -> e
        is PdfOpenException -> when (e.reason) {
            PdfOpenException.Reason.NotFound -> OpenFailure(R.string.error_not_found, notFound = true)
            PdfOpenException.Reason.Password -> OpenFailure(R.string.error_password)
            PdfOpenException.Reason.Damaged -> OpenFailure(R.string.error_damaged)
        }
        is BookOpenException -> when (e.reason) {
            BookOpenException.Reason.NotFound -> OpenFailure(R.string.error_not_found, notFound = true)
            BookOpenException.Reason.Drm -> OpenFailure(R.string.error_drm)
            BookOpenException.Reason.Damaged -> OpenFailure(R.string.error_damaged)
            BookOpenException.Reason.Unsupported -> OpenFailure(R.string.error_unsupported)
        }
        is DocOpenException -> when (e.reason) {
            DocOpenException.Reason.NotFound -> OpenFailure(R.string.error_not_found, notFound = true)
            DocOpenException.Reason.Damaged -> OpenFailure(R.string.error_damaged)
            DocOpenException.Reason.Unsupported -> OpenFailure(R.string.error_unsupported)
            DocOpenException.Reason.OldOrProtected -> OpenFailure(R.string.error_old_or_protected)
            DocOpenException.Reason.TooLarge -> OpenFailure(R.string.error_too_large)
        }
        else -> OpenFailure(R.string.error_damaged)
    }

    fun submitPassword(password: String) {
        val request = passwordRequest ?: return
        open(request.uri, request.external, password)
    }

    fun cancelPassword() {
        val request = passwordRequest ?: return
        passwordRequest = null
        if (recents.none { it.uri == request.uri.toString() }) releaseAccess(request.uri)
    }

    /** Remembers where the reader is, so the file opens there next time. */
    fun savePosition() {
        val doc = document ?: return
        if (!doc.remembered) return
        val uri = doc.uri.toString()
        val entry = when (doc) {
            is OpenPdf -> RecentFile(uri, doc.name, FileKind.Pdf, currentPage, 0f)
            is OpenBook -> RecentFile(
                uri = uri,
                name = doc.title,
                kind = FileKind.Book,
                page = currentPage,
                fraction = currentFraction,
                author = doc.book.author,
                chapterTitle = doc.book.chapterTitle(currentPage),
            )
            is OpenDoc -> RecentFile(uri, doc.name, doc.content.kind.fileKind, currentPage, currentFraction)
        }
        updateRecents(RecentFiles.add(recents, entry))
    }

    fun closeDocument() {
        val doc = document ?: return
        savePosition()
        document = null
        doc.close()
    }

    fun remove(file: RecentFile) {
        updateRecents(recents.filter { it.uri != file.uri })
    }

    fun clearRecents() {
        updateRecents(emptyList())
    }

    fun clearError() {
        error = null
    }

    fun updateSettings(new: ReaderSettings) {
        settings = new
        prefs.edit {
            putInt(KEY_TEXT_ZOOM, new.textZoom)
            putString(KEY_THEME, new.theme.name)
            putString(KEY_LINE_SPACING, new.lineSpacing.name)
        }
    }

    override fun onCleared() {
        closeDocument()
    }

    private fun loadSettings() = ReaderSettings(
        textZoom = prefs.getInt(KEY_TEXT_ZOOM, 100).coerceIn(ReaderSettings.MIN_ZOOM, ReaderSettings.MAX_ZOOM),
        theme = ReaderTheme.entries.firstOrNull { it.name == prefs.getString(KEY_THEME, null) } ?: ReaderTheme.Light,
        lineSpacing = LineSpacing.entries.firstOrNull { it.name == prefs.getString(KEY_LINE_SPACING, null) } ?: LineSpacing.Normal,
    )

    private fun updateRecents(files: List<RecentFile>) {
        val kept = files.map { it.uri }.toSet()
        // Files that drop off the list are no longer readable by the app.
        recents.filter { it.uri !in kept && it.uri != document?.uri?.toString() }.forEach { releaseAccess(Uri.parse(it.uri)) }
        recents = files
        prefs.edit { putString(KEY_RECENTS, RecentFiles.encode(files)) }
    }

    /** Asks to keep read access after the app closes; only possible for files picked in the system file picker (and some apps). */
    private fun keepAccess(uri: Uri): Boolean {
        val resolver = app.contentResolver
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            // Not offered by the app that shared the file.
        }
        return resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
    }

    private fun releaseAccess(uri: Uri) {
        try {
            app.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            // Already gone.
        }
    }

    private suspend fun displayName(uri: Uri, fallback: String): String = withContext(Dispatchers.IO) {
        val fromProvider = try {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
        fromProvider?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/') ?: fallback
    }

    private companion object {
        const val KEY_RECENTS = "recent_files"
        const val KEY_TEXT_ZOOM = "text_zoom"
        const val KEY_THEME = "theme"
        const val KEY_LINE_SPACING = "line_spacing"
    }
}

val DocKind.fileKind: FileKind
    get() = when (this) {
        DocKind.Document -> FileKind.Document
        DocKind.Spreadsheet -> FileKind.Spreadsheet
        DocKind.Presentation -> FileKind.Presentation
    }

val FileKind.officeKind: DocKind?
    get() = when (this) {
        FileKind.Document -> DocKind.Document
        FileKind.Spreadsheet -> DocKind.Spreadsheet
        FileKind.Presentation -> DocKind.Presentation
        FileKind.Pdf, FileKind.Book -> null
    }
