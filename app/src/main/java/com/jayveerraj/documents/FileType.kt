package com.jayveerraj.documents

import com.jayveerraj.documents.office.DocFormat
import java.io.InputStream

/** What the first bytes of a file say it is. The file name is never used. */
enum class FileType {
    Pdf,

    /** A zip whose first entry says it is an EPUB book. */
    Epub,

    /** Any other zip: an office document, or an EPUB book that doesn't follow the rule above. */
    Zip,

    /** An old binary Office file, or a password-protected Office file. */
    Ole,
    Unknown,
    ;

    companion object {
        /** How many bytes from the start of the file [detect] needs. */
        const val HEADER_BYTES = 1024

        /** The MIME types offered in the file picker; the same list is in the manifest's intent filters. */
        val MIME_TYPES = arrayOf("application/pdf", "application/epub+zip") + DocFormat.MIME_TYPES

        private val PDF_MAGIC = "%PDF-".toByteArray(Charsets.US_ASCII)
        private val ZIP_MAGIC = byteArrayOf(0x50, 0x4B, 0x03, 0x04)
        private val MIMETYPE = "mimetype".toByteArray(Charsets.US_ASCII)
        private val EPUB_MIMETYPE = "application/epub+zip".toByteArray(Charsets.US_ASCII)

        /** Reads the first [HEADER_BYTES] of [input], or fewer if the file is shorter. */
        fun readHeader(input: InputStream): ByteArray {
            val header = ByteArray(HEADER_BYTES)
            var size = 0
            while (size < header.size) {
                val read = input.read(header, size, header.size - size)
                if (read < 0) break
                size += read
            }
            return header.copyOf(size)
        }

        fun detect(header: ByteArray): FileType = when {
            header.startsWith(ZIP_MAGIC) -> if (isEpub(header)) Epub else Zip
            DocFormat.isOle(header) -> Ole
            // PDF readers accept a little junk before the "%PDF-" marker, so it is looked for in the whole header.
            header.indexOf(PDF_MAGIC) >= 0 -> Pdf
            else -> Unknown
        }

        /**
         * EPUB books must start with an uncompressed `mimetype` entry saying `application/epub+zip`
         * (OpenDocument files do the same with their own type).
         */
        private fun isEpub(header: ByteArray): Boolean {
            if (header.size < 30) return false
            val nameLength = header.u16(26)
            val extraLength = header.u16(28)
            if (nameLength != MIMETYPE.size || !header.startsWith(MIMETYPE, 30)) return false
            return header.startsWith(EPUB_MIMETYPE, 30 + nameLength + extraLength)
        }

        private fun ByteArray.u16(at: Int) = (this[at].toInt() and 0xFF) or ((this[at + 1].toInt() and 0xFF) shl 8)

        private fun ByteArray.startsWith(magic: ByteArray, at: Int = 0) =
            at >= 0 && size >= at + magic.size && magic.indices.all { this[at + it] == magic[it] }

        private fun ByteArray.indexOf(magic: ByteArray): Int = (0..size - magic.size).firstOrNull { startsWith(magic, it) } ?: -1
    }
}
