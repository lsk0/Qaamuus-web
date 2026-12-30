package com.example.data

import com.example.data.local.WordEntity

data class DialectNote(
    val regionLabel: String,
    val note: String
)

data class StructuredEntryDetails(
    val proverbsAndPoetry: List<String>,
    val synonyms: List<String>,
    val seeAlso: List<String>,
    val antonyms: List<String>,
    val dialectNotes: List<DialectNote>
)

object SomaliEntryExtractor {

    private val SENTENCE_SPLIT_REGEX = Regex("(?<=[.!?])\\s+|\\n+")

    fun extract(word: WordEntity): StructuredEntryDetails {
        val rawSentences = word.definitionSo
            .split(SENTENCE_SPLIT_REGEX)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val sentences = buildList {
            var i = 0
            while (i < rawSentences.size) {
                val cur = rawSentences[i]
                if (cur.equals("Tus.", ignoreCase = true) && i + 1 < rawSentences.size) {
                    add("$cur ${rawSentences[i + 1]}")
                    i += 2
                } else {
                    add(cur)
                    i += 1
                }
            }
        }

        // 1. Maahmaahyo & Suugaan (Proverbs, Poetry & Literary Examples)
        val proverbs = linkedSetOf<String>()
        if (word.exampleSo.isNotBlank()) {
            proverbs.add(word.exampleSo.trim())
        }
        val lowerWord = word.word.lowercase()
        val isLiteraryPos = word.posCode.contains("suug", ignoreCase = true) ||
            word.posCode.contains("maah", ignoreCase = true) ||
            word.partOfSpeech.equals("Maahmaah", ignoreCase = true)

        sentences.forEach { sentence ->
            val low = sentence.lowercase()
            if (isLiteraryPos ||
                low.contains("(suug") ||
                low.contains("(maah") ||
                low.contains("(riw") ||
                low.contains("maahmaah") ||
                low.contains("gabay") ||
                low.contains("maanso") ||
                low.contains("tix ") ||
                low.contains("oraah") ||
                low.startsWith("tus.") ||
                low.contains(" tus.")
            ) {
                val cleaned = sentence.replace(Regex("^Tus\\.:?\\s*", RegexOption.IGNORE_CASE), "").trim()
                if (cleaned.isNotBlank()) {
                    proverbs.add(cleaned)
                }
            }
        }
        if (proverbs.isEmpty() && (lowerWord.contains("gabay") || lowerWord.contains("maahmaah") || lowerWord.contains("suugaan"))) {
            proverbs.addAll(sentences)
        }

        // 2. Synonyms & See Also
        val synonyms = word.synonyms.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        val seeAlso = word.seeAlso.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinct()

        // 3. Antonyms (Lid ah)
        val antonyms = linkedSetOf<String>()
        sentences.forEach { sentence ->
            val low = sentence.lowercase()
            if (low.contains("liddi") ||
                low.contains("lid ku ah") ||
                low.contains("lid:") ||
                low.contains("caksi") ||
                low.contains("ka soo horjeed") ||
                low.contains("iska soo horjeed") ||
                low.contains("kasoo horjeed")
            ) {
                antonyms.add(sentence)
            }
        }

        // 4. Dialect & Regional Notes (Lahjado)
        val dialects = mutableListOf<DialectNote>()
        val seenNotes = hashSetOf<String>()
        sentences.forEach { sentence ->
            val low = sentence.lowercase()
            val region = when {
                low.contains("waqooyi") || low.contains("woqooyi") || low.contains("(waq") -> "Waqooyi"
                low.contains("maay") || low.contains("af-maay") -> "Maay"
                low.contains("koonfur") || low.contains("koofur") || low.contains("xamar") ||
                    low.contains("banaadir") || low.contains("marka") || low.contains("kismaayo") -> "Koonfur"
                low.contains("afguri") || low.contains("lahjad") || low.contains("degaan") -> "Lahjad / Deegaan"
                else -> null
            }
            if (region != null && seenNotes.add(sentence)) {
                dialects.add(DialectNote(regionLabel = region, note = sentence))
            }
        }

        return StructuredEntryDetails(
            proverbsAndPoetry = proverbs.toList(),
            synonyms = synonyms,
            seeAlso = seeAlso,
            antonyms = antonyms.toList(),
            dialectNotes = dialects
        )
    }
}
