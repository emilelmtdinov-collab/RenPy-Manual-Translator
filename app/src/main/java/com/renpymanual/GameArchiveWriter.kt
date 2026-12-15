
package com.renpymanual

import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object GameArchiveWriter {

    /**
     * Oyun qovluğundakı bütün faylları ZIP-ə yığır.
     * Tərcümə edilmiş .rpy fayllarını yeni mətnlə əvəz edir.
     * Digər faylları olduğu kimi saxlayır.
     */
    fun createTranslatedZip(
        rootDir: File,
        translatedFiles: Map<String, String>,
        output: OutputStream
    ) {

        if (!rootDir.exists() || !rootDir.isDirectory) {
            throw Exception("Oyun qovluğu tapılmadı.")
        }

        val files = rootDir.walkTopDown()
            .filter { it.isFile }
            .toList()

        if (files.isEmpty()) {
            throw Exception("Oyun qovluğu boşdur.")
        }

        ZipOutputStream(output).use { zip ->

            for (file in files) {

                val relativePath = rootDir.toPath()
                    .relativize(file.toPath())
                    .toString()
                    .replace(File.separatorChar, '/')

                if (relativePath.isBlank()) continue

                val zipEntry = ZipEntry(relativePath)

                zip.putNextEntry(zipEntry)

                val translatedText = translatedFiles[relativePath]

                if (
                    translatedText != null &&
                    relativePath.endsWith(".rpy", ignoreCase = true)
                ) {

                    zip.write(
                        translatedText.toByteArray(Charsets.UTF_8)
                    )

                } else {

                    file.inputStream().use { input ->
                        input.copyTo(zip)
                    }
                }

                zip.closeEntry()
            }

            zip.finish()
        }
    }
}
