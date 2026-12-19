package com.jayveerraj.documents

import java.io.ByteArrayInputStream
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
class ZipPathsTest {
    @Test
    fun relativeLinksResolveAgainstTheirFile() {
        assertEquals(ZipLink("word/media/a b.png", null), ZipPaths.resolve("word/document.xml", "media/a%20b.png"))
        assertEquals(ZipLink("OEBPS/Text/c2.xhtml", "note"), ZipPaths.resolve("OEBPS/Text/c1.xhtml", "./c2.xhtml#note"))
        assertEquals(ZipLink("OEBPS/Text/c1.xhtml", "top"), ZipPaths.resolve("OEBPS/Text/c1.xhtml", "#top"))
        assertEquals(ZipLink("word/media/x.png", null), ZipPaths.resolve("word/document.xml", "/word/media/x.png"))
        assertEquals(ZipLink("word/document.xml", null), ZipPaths.resolve("", "word/document.xml"))
    }

    @Test
    fun linksOutOfTheZipAreRejected() {
        assertNull(ZipPaths.resolve("word/document.xml", "../../etc/passwd"))
        assertNull(ZipPaths.resolve("word/document.xml", "https://example.com/x.png"))
        assertNull(ZipPaths.resolve("word/document.xml", "mailto:a@b.c"))
        assertNull(ZipPaths.resolve("word/document.xml", "bad%zzname.png"))
        assertNull(ZipPaths.normalize("..\\evil.xml"))
        assertNull(ZipPaths.normalize("/abs.xml"))
    }
}

class ZipGuardTest {
    @Test
    fun normalFileIsAllowed() {
        assertTrue(ZipGuard.isSafe(sequenceOf("[Content_Types].xml" to 20L, "word/" to 0L, "word/document.xml" to 5_000L)))
    }

    @Test
    fun zipSlipNamesAreRejected() {
        assertFalse(ZipGuard.isSafe(sequenceOf("word/../../evil.so" to 10L)))
    }

    @Test
    fun tooManyOrTooLargeFilesAreRejected() {
        assertFalse(ZipGuard.isSafe(generateSequence(0) { it + 1 }.map { "f$it" to 1L }.take(ZipGuard.MAX_ENTRIES + 1)))
        assertFalse(ZipGuard.isSafe(sequenceOf("big.png" to ZipGuard.MAX_ENTRY_BYTES + 1)))
        val manyLarge = (0..ZipGuard.MAX_TOTAL_BYTES / ZipGuard.MAX_ENTRY_BYTES).asSequence().map { "f$it" to ZipGuard.MAX_ENTRY_BYTES }
        assertFalse(ZipGuard.isSafe(manyLarge))
    }

    @Test
    fun fileThatUnpacksLargerThanTheLimitFails() {
        val input = LimitedInputStream(ByteArrayInputStream(ByteArray(100)), 99)
        assertFailsWith<IOException> { input.readBytes() }
        assertEquals(100, LimitedInputStream(ByteArrayInputStream(ByteArray(100)), 100).readBytes().size)
    }
}

class RecentFilesTest {
    @Test
    fun encodeDecodeRoundTripCleansSeparators() {
        val files = listOf(
            RecentFile("content://a/1", "Report\tfinal\n.docx", FileKind.Document, 0, 0.25f),
            RecentFile("content://a/2", "Budget.xlsx", FileKind.Spreadsheet, 3, 0f),
            RecentFile("content://a/3", "Tale\tof\nTwo", FileKind.Book, 4, 0.5f, "Ann", "Chapter\tFive"),
            RecentFile("content://a/4", "Bill.pdf", FileKind.Pdf, 9, 0f),
        )
        assertEquals(
            listOf(
                RecentFile("content://a/1", "Report final .docx", FileKind.Document, 0, 0.25f),
                RecentFile("content://a/2", "Budget.xlsx", FileKind.Spreadsheet, 3, 0f),
                RecentFile("content://a/3", "Tale of Two", FileKind.Book, 4, 0.5f, "Ann", "Chapter Five"),
                RecentFile("content://a/4", "Bill.pdf", FileKind.Pdf, 9, 0f),
            ),
            RecentFiles.decode(RecentFiles.encode(files)),
        )
    }

    @Test
    fun decodeSkipsBrokenLinesAndUnknownKinds() {
        assertEquals(
            listOf(RecentFile("content://a/1", "A", FileKind.Book, 0, 1f, "B", "C")),
            RecentFiles.decode(
                "Book\tx\t7.5\tcontent://a/1\tA\tB\tC\nonly-one-part\nPdf\t0\t0\t \tB\t\t\nUnknown\t0\t0\tcontent://a/2\tD\t\t",
            ),
        )
    }

    @Test
    fun addMovesFileToTopAndKeepsAtMostMax() {
        val files = (1..RecentFiles.MAX).map { RecentFile("content://a/$it", "$it", FileKind.Pdf, 0, 0f) }
        val updated = RecentFiles.add(files, RecentFile("content://a/5", "5", FileKind.Pdf, 9, 0f))
        assertEquals(RecentFile("content://a/5", "5", FileKind.Pdf, 9, 0f), updated.first())
        assertEquals(RecentFiles.MAX, updated.size)
        assertEquals(1, updated.count { it.uri == "content://a/5" })

        val withNew = RecentFiles.add(files, RecentFile("content://b/1", "new", FileKind.Book, 0, 0f))
        assertEquals(RecentFiles.MAX, withNew.size)
        assertTrue(withNew.none { it.uri == "content://a/${RecentFiles.MAX}" })
    }
}

class FileTypeTest {
    /** The start of a zip whose first entry is [name], stored uncompressed with [content]. */
    private fun zipHeader(name: String, content: String, extra: Int = 0): ByteArray {
        val header = ByteArray(30)
        byteArrayOf(0x50, 0x4B, 0x03, 0x04).copyInto(header)
        header[26] = name.length.toByte()
        header[28] = extra.toByte()
        return header + name.toByteArray() + ByteArray(extra) + content.toByteArray()
    }

    @Test
    fun detectsPdfEvenAfterLeadingJunk() {
        assertEquals(FileType.Pdf, FileType.detect("%PDF-1.7\n".toByteArray()))
        assertEquals(FileType.Pdf, FileType.detect(ByteArray(100) { ' '.code.toByte() } + "%PDF-1.4".toByteArray()))
    }

    @Test
    fun detectsEpubFromItsMimetypeEntry() {
        assertEquals(FileType.Epub, FileType.detect(zipHeader("mimetype", "application/epub+zip")))
        assertEquals(FileType.Epub, FileType.detect(zipHeader("mimetype", "application/epub+zip", extra = 4)))
    }

    @Test
    fun otherZipsAreLeftToTheOfficeReader() {
        assertEquals(FileType.Zip, FileType.detect(zipHeader("mimetype", "application/vnd.oasis.opendocument.text")))
        assertEquals(FileType.Zip, FileType.detect(zipHeader("[Content_Types].xml", "<?xml")))
        assertEquals(FileType.Zip, FileType.detect(byteArrayOf(0x50, 0x4B, 0x03, 0x04)))
    }

    @Test
    fun detectsOldOfficeFilesAndRejectsTheRest() {
        assertEquals(FileType.Ole, FileType.detect(byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(), 0, 0)))
        assertEquals(FileType.Unknown, FileType.detect("Hello, world".toByteArray()))
        assertEquals(FileType.Unknown, FileType.detect(ByteArray(0)))
    }

    @Test
    fun readHeaderStopsAtTheLimitOrTheEnd() {
        assertEquals(FileType.HEADER_BYTES, FileType.readHeader(ByteArrayInputStream(ByteArray(5000))).size)
        assertEquals(10, FileType.readHeader(ByteArrayInputStream(ByteArray(10))).size)
    }
}