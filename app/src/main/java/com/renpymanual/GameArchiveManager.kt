
package com.renpymanual

import android.content.Context
import android.net.Uri
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipInputStream

data class ExtractedGame(
    val rootDir: File,
    val rpyFiles: Map<String, String>,
    val rpycFiles: List<String>
)

object GameArchiveManager {

    fun extractGame(
        context: Context,
        uri: Uri
    ): ExtractedGame {

        val rootDir = File(context.cacheDir, "renpy_manual_game")

        if (rootDir.exists()) {
            rootDir.deleteRecursively()
        }

        if (!rootDir.mkdirs()) {
            throw Exception("İş qovluğu yaradıla bilmədi.")
        }

        val rpyFiles = mutableMapOf<String, String>()
        val rpycFiles = mutableListOf<String>()

        var entryCount = 0
        var totalBytes = 0L

        val input = context.contentResolver.openInputStream(uri)
            ?: throw Exception("APK/ZIP açıla bilmədi.")

        try {
            ZipInputStream(BufferedInputStream(input)).use { zip ->

                var entry = zip.nextEntry

                while (entry != null) {

                    entryCount++

                    if (entryCount > 20000) {
                        throw Exception("Fayl sayı limitini keçir.")
                    }

                    val outputFile = File(rootDir, entry.name)

                    val canonicalRoot =
                        rootDir.canonicalPath + File.separator

                    if (!outputFile.canonicalPath.startsWith(canonicalRoot)) {
                        throw Exception("Təhlükəli fayl yolu aşkarlandı.")
                    }

                    if (entry.isDirectory) {
                        outputFile.mkdirs()
                    } else {

                        outputFile.parentFile?.mkdirs()

                        FileOutputStream(outputFile).use { output ->

                            val buffer = ByteArray(8192)
                            var count: Int

                            while (
                                zip.read(buffer).also { count = it } != -1
                            ) {
                                totalBytes += count

                                if (totalBytes > 1024L * 1024L * 1024L) {
                                    throw Exception("Arxiv 1 GB limitini keçir.")
                                }

                                output.write(buffer, 0, count)
                            }
                        }

                        val relativePath = rootDir.toPath()
                            .relativize(outputFile.toPath())
                            .toString()
                            .replace(File.separatorChar, '/')

                        when {
                            relativePath.endsWith(".rpy", true) -> {
                                rpyFiles[relativePath] =
                                    outputFile.readText(Charsets.UTF_8)
                            }

                            relativePath.endsWith(".rpyc", true) -> {
                                rpycFiles.add(relativePath)
                            }
                        }
                    }

                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } catch (e: Exception) {
            rootDir.deleteRecursively()
            throw e
        }

        if (rpyFiles.isEmpty() && rpycFiles.isEmpty()) {
            rootDir.deleteRecursively()
            throw Exception("APK/ZIP daxilində .rpy və ya .rpyc tapılmadı.")
        }

        return ExtractedGame(
            rootDir = rootDir,
            rpyFiles = rpyFiles,
            rpycFiles = rpycFiles
        )
    }
}
