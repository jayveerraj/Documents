package com.jayveerraj.documents

import android.content.Context
import java.io.File
import java.util.UUID

/**
 * Private copies of files that another app shared as a stream that can only be read from start to end.
 * Each viewer deletes its copy when the file is closed.
 */
object TempCopies {
    private const val PREFIX = "opened-"

    fun create(context: Context, suffix: String = ""): File = File(context.cacheDir, PREFIX + UUID.randomUUID() + suffix)

    /** Removes copies left behind if the app was stopped while a file was open. */
    fun deleteAll(context: Context) {
        context.cacheDir.listFiles { file -> file.name.startsWith(PREFIX) }?.forEach { it.delete() }
    }
}
