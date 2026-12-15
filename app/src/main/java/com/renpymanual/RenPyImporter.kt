
package com.renpymanual

object RenPyImporter {

    fun applyTranslations(
        originalFiles: Map<String, String>,
        extractedTexts: List<RenPyText>,
        translations: Map<Int, String>
    ): Map<String, String> {

        val result = originalFiles.toMutableMap()

        val grouped = extractedTexts.groupBy { it.file }

        for ((fileName, entries) in grouped) {

            val content = result[fileName] ?: continue
            val lines = content.lines().toMutableList()

            for (entry in entries.sortedByDescending { it.line }) {

                val translated = translations[entry.id] ?: continue

                val index = entry.line - 1

                if (index !in lines.indices) continue

                val originalLine = lines[index]

                val start = originalLine.indexOf('"')
                val end = originalLine.lastIndexOf('"')

                if (
                    start >= 0 &&
                    end > start &&
                    originalLine.substring(start + 1, end) == entry.original
                ) {
                    lines[index] =
                        originalLine.substring(0, start + 1) +
                        translated +
                        originalLine.substring(end)
                }
            }

            result[fileName] = lines.joinToString("\n")
        }

        return result
    }
}
