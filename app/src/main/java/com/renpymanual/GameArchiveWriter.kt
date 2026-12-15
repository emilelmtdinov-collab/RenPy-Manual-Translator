
package com.renpymanual

import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object GameArchiveWriter {

    fun createTranslatedZip(
        rootDir: File,
        translatedFiles: Map<String, String>,
        output: OutputStream
    ) {

        if (!rootDir.exists() || !rootDir.isDirectory) {
            throw Exception("Oyun qovluğu tapılmadı.")
        }

        ZipOutputStream(output).use { zip ->

            val files = rootDir.walkTopDown()
                .filter { it.isFile }
                .toList()

            if (files.isEmpty()) {
                throw Exception("Oyun qovluğu boşdur.")
            }

            for (file in files) {

                val relativePath = rootDir.toPath()
                    .relativize(file.toPath())
                    .toString()
                    .replace(File.separatorChar, '/')

                if (relativePath.isBlank()) continue

                zip.putNextEntry(ZipEntry(relativePath))

                val translated = translatedFiles[relativePath]

                if (
                    translated != null &&
                    relativePath.endsWith(".rpy", ignoreCase = true)
                ) {
                    zip.write(translated.toByteArray(Charsets.UTF_8))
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
