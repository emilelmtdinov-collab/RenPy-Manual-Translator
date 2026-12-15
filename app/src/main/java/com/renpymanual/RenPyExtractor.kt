
package com.renpymanual

data class RenPyText(
    val id: Int,
    val file: String,
    val line: Int,
    val original: String,
    val speaker: String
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
                                speaker = speaker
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
                                speaker = ""
                            )
                        )
                    }
                }
            }
        }

        return results
    }

    private fun isTranslatable(text: String): Boolean {

        if (text.isBlank()) return false

        if (!text.any { it.isLetter() }) return false

        return true
    }
}
