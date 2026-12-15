
package com.renpymanual

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.util.zip.ZipInputStream

object GameArchiveManager {

    fun extractRpyFiles(
        context: Context,
        uri: Uri
    ): Map<String, String> {

        val result = mutableMapOf<String, String>()

        val input = context.contentResolver.openInputStream(uri)
            ?: throw Exception("Oyun faylı açıla bilmədi.")

        ZipInputStream(BufferedInputStream(input)).use { zip ->

            var entry = zip.nextEntry

            while (entry != null) {

                if (
                    !entry.isDirectory &&
                    entry.name.endsWith(".rpy", ignoreCase = true)
                ) {

                    val content = zip.readBytes()
                        .toString(Charsets.UTF_8)

                    result[entry.name] = content
                }

                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        if (result.isEmpty()) {
            throw Exception(
                "ZIP daxilində .rpy faylı tapılmadı. " +
                "Əvvəlcə .rpyc fayllarını dekompilyasiya etmək lazımdır."
            )
        }

        return result
    }
}
