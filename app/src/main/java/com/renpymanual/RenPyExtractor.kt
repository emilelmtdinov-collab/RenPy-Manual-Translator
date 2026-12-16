
package com.renpymanual

data class RenPyText(
    val id: Int,
    val file: String,
    val line: Int,
    val original: String,
    val speaker: String,
    val category: String = "Oyun menyuları"
)

object RenPyExtractor {

    private val dialogueRegex = Regex(
        """^\s*(?:(\w+)\s+)?(["'])(.*?)\2\s*$"""
    )

    private val narrationRegex = Regex(
        """^\s*(["'])(.*?)\1\s*$"""
    )

    fun extract(
        files: Map<String, String>
    ): List<RenPyText> {

        val results = mutableListOf<RenPyText>()
        var nextId = 1

        for ((fileName, content) in files) {

            val lines = content.lines()

            for ((index, line) in lines.withIndex()) {

                val trimmed = line.trim()

                if (
                    trimmed.isEmpty() ||
                    trimmed.startsWith("#") ||
                    trimmed.startsWith("$") ||
                    trimmed.startsWith("label ") ||
                    trimmed.startsWith("define ") ||
                    trimmed.startsWith("image ") ||
                    trimmed.startsWith("scene ") ||
                    trimmed.startsWith("show ") ||
                    trimmed.startsWith("hide ") ||
                    trimmed.startsWith("play ") ||
                    trimmed.startsWith("stop ")
                ) {
                    continue
                }

                val category = classifyCategory(fileName)

                val dialogue = dialogueRegex.matchEntire(line)

                if (dialogue != null) {

                    val speaker = dialogue.groupValues[1]
                    val original = dialogue.groupValues[3]

                    if (isTranslatable(original)) {
                        results.add(
                            RenPyText(
                                id = nextId++,
                                file = fileName,
                                line = index + 1,
                                original = original,
                                speaker = speaker,
                                category = category
                            )
                        )
                    }

                    continue
                }

                val narration = narrationRegex.matchEntire(line)

                if (narration != null) {

                    val original = narration.groupValues[2]

                    if (isTranslatable(original)) {
                        results.add(
                            RenPyText(
                                id = nextId++,
                                file = fileName,
                                line = index + 1,
                                original = original,
                                speaker = "",
                                category = category
                            )
                        )
                    }
                }
            }
        }

        return results
    }

    private fun classifyCategory(fileName: String): String {

        return when {
            fileName.contains("x-renpy", ignoreCase = true) ->
                "Ren'Py sistem mətnləri"

            fileName.contains("x-chapters", ignoreCase = true) ->
                "Oyun mətni"

            fileName.contains("x-screens", ignoreCase = true) ||
            fileName.endsWith("screens.rpy", ignoreCase = true) ->
                "Oyun menyuları"

            else ->
                "Oyun menyuları"
        }
    }

    private fun isTranslatable(text: String): Boolean {

        if (text.isBlank()) return false

        if (!text.any { it.isLetter() }) return false

        return true
    }
}
