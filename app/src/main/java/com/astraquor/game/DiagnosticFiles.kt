package com.astraquor.game

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.io.OutputStream

object DiagnosticFiles {
    fun save(context: Context, name: String, mime: String, write: (OutputStream) -> Unit): String {
        require(name.matches(Regex("[A-Za-z0-9_.-]+")) && name != "." && name != "..")
        if (Build.VERSION.SDK_INT >= 29) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/ASTRAQUOR/Diagnostics")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Cannot create diagnostic report")
            try {
                (resolver.openOutputStream(uri) ?: error("Cannot open diagnostic report")).use(write)
                val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                check(resolver.update(uri, ready, null, null) > 0)
                return "Download/ASTRAQUOR/Diagnostics"
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        }
        val dir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir, "ASTRAQUOR/Diagnostics")
        check(dir.isDirectory || dir.mkdirs())
        File(dir, name).outputStream().use(write)
        return dir.absolutePath
    }
}
