
package com.renpymanual

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class ExtractedGame(
    val rootDir: File,
    val rpyFiles: Map<String, String>
)

object GameArchiveManager {

    fun extractGame(
        context: Context,
        uri: Uri
    ): ExtractedGame {

        val rootDir = File(
            context.cacheDir,
            "renpy_manual_game"
        )

        if (rootDir.exists()) {
            rootDir.deleteRecursively()
        }

        if (!rootDir.mkdirs()) {
            throw Exception("İş qovluğu yaradıla bilmədi.")
        }

        val rpyFiles = mutableMapOf<String, String>()

        var entryCount = 0
        var totalBytes = 0L

        val input = context.contentResolver.openInputStream(uri)
            ?: throw Exception("ZIP faylı açıla bilmədi.")

        ZipInputStream(BufferedInputStream(input)).use { zip ->

            var entry = zip.nextEntry

            while (entry != null) {

                entryCount++

                if (entryCount > 20000) {
                    throw Exception("ZIP daxilində həddindən artıq fayl var.")
                }

                val outputFile = File(rootDir, entry.name)
                val canonicalRoot = rootDir.canonicalPath + File.separator
                val canonicalOutput = outputFile.canonicalPath

                if (!canonicalOutput.startsWith(canonicalRoot)) {
                    throw Exception("ZIP daxilində təhlükəli fayl yolu aşkarlandı.")
                }

                if (entry.isDirectory) {
                    outputFile.mkdirs()
                } else {

                    outputFile.parentFile?.mkdirs()

                    FileOutputStream(outputFile).use { output ->

                        val buffer = ByteArray(8192)
                        var count: Int

                        while (zip.read(buffer).also { count = it } != -1) {

                            totalBytes += count

                            if (totalBytes > 1024L * 1024L * 1024L) {
                                throw Exception("ZIP ölçüsü 1 GB limitini keçir.")
                            }

                            output.write(buffer, 0, count)
                        }
                    }

                    if (entry.name.endsWith(".rpy", ignoreCase = true)) {
                        val relativePath = rootDir.toPath()
                            .relativize(outputFile.toPath())
                            .toString()
                            .replace(File.separatorChar, '/')

                        rpyFiles[relativePath] =
                            outputFile.readText(Charsets.UTF_8)
                    }
                }

                zip.closeEntry()
                entry = zip.nextEntry
            }
        }

        if (rpyFiles.isEmpty()) {
            rootDir.deleteRecursively()

            throw Exception(
                "ZIP daxilində .rpy faylı tapılmadı. " +
                "Bu versiya hələ yalnız .rpy mənbə fayllarını dəstəkləyir."
            )
        }

        return ExtractedGame(
            rootDir = rootDir,
            rpyFiles = rpyFiles
        )
    }
}
