
package com.renpymanual

object RenPyImporter {

    private val placeholderRegex = Regex(
        """\[[^\]]+\]|\{[^{}]*\}"""
    )

    fun applyTranslations(
        originalFiles: Map<String, String>,
        extractedTexts: List<RenPyText>,
        translations: Map<Int, String>
    ): Map<String, String> {

        val result = originalFiles.toMutableMap()

        val grouped = extractedTexts.groupBy { it.file }

        for ((fileName, entries) in grouped) {

            var content = result[fileName] ?: continue

            for (entry in entries.sortedByDescending { it.line }) {

                val translated = translations[entry.id]
                    ?: continue

                if (translated.isBlank()) continue

                // Placeholder və format işarələrini yoxla
                if (!placeholdersMatch(
                    entry.original,
                    translated
                )) {
                    continue
                }

                val lines = content.split("\n").toMutableList()
                val index = entry.line - 1

                if (index !in lines.indices) continue

                val line = lines[index]

                val match = findQuotedText(
                    line,
                    entry.original
                ) ?: continue

                val escaped = escapeRenPyString(
                    translated,
                    match.quote
                )

                lines[index] =
                    line.substring(0, match.start) +
                    escaped +
                    line.substring(match.end)

                content = lines.joinToString("\n")
            }

            result[fileName] = content
        }

        return result
    }

    // Placeholder-lərin eyni olub-olmadığını yoxlayır
    private fun placeholdersMatch(
        original: String,
        translated: String
    ): Boolean {

        val originalTokens = placeholderRegex
            .findAll(original)
            .map { it.value }
            .toList()
            .sorted()

        val translatedTokens = placeholderRegex
            .findAll(translated)
            .map { it.value }
            .toList()
            .sorted()

        return originalTokens == translatedTokens
    }

    private data class TextMatch(
        val start: Int,
        val end: Int,
        val quote: Char
    )

    private fun findQuotedText(
        line: String,
        original: String
    ): TextMatch? {

        for (quote in listOf('"', '\'')) {

            var index = 0

            while (index < line.length) {

                if (line[index] == quote) {

                    val start = index + 1
                    var end = start
                    var escaped = false

                    while (end < line.length) {

                        val char = line[end]

                        if (escaped) {
                            escaped = false
                        } else if (char == '\\') {
                            escaped = true
                        } else if (char == quote) {
                            break
                        }

                        end++
                    }

                    if (end < line.length) {

                        val value = line.substring(start, end)

                        if (value == original) {
                            return TextMatch(
                                start,
                                end,
                                quote
                            )
                        }
                    }

                    index = end + 1

                } else {
                    index++
                }
            }
        }

        return null
    }

    private fun escapeRenPyString(
        text: String,
        quote: Char
    ): String {

        return text
            .replace("\\", "\\\\")
            .replace(quote.toString(), "\\$quote")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
    }
}
