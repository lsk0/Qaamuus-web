package com.example.data

import com.example.data.local.WordEntity
import java.util.Locale

enum class LetterMatchState {
    UNUSED,
    ABSENT,
    PRESENT,
    CORRECT;

    fun priority(): Int = when (this) {
        UNUSED -> 0
        ABSENT -> 1
        PRESENT -> 2
        CORRECT -> 3
    }
}

data class EreyLeTile(
    val letter: Char,
    val state: LetterMatchState
)

data class EreyLeClue(
    val partOfSpeech: String,
    val maskedDefinition: String
)

object EreyLeGameEngine {

    const val WORD_LENGTH = 5
    const val MAX_ATTEMPTS = 6

    // 23 single-letter Somali characters (digraphs DH, KH, SH are entered as pairs)
    val KEYBOARD_ROW_1 = listOf('Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O')
    val KEYBOARD_ROW_2 = listOf('A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L')
    val KEYBOARD_ROW_3 = listOf('X', 'C', 'B', 'N', 'M')

    /**
     * Standard two-pass Wordle evaluation handling duplicate letters accurately.
     */
    fun evaluateGuess(guessRaw: String, targetRaw: String): List<EreyLeTile> {
        val guess = guessRaw.trim().uppercase(Locale.ROOT)
        val target = targetRaw.trim().uppercase(Locale.ROOT)
        val length = target.length
        val states = Array(length) { LetterMatchState.ABSENT }
        val remainingCounts = HashMap<Char, Int>()

        // Pass 1: exact positional matches
        for (i in 0 until length) {
            val g = guess.getOrNull(i) ?: ' '
            val t = target[i]
            if (g == t) {
                states[i] = LetterMatchState.CORRECT
            } else {
                remainingCounts[t] = (remainingCounts[t] ?: 0) + 1
            }
        }

        // Pass 2: present in another position
        for (i in 0 until length) {
            if (states[i] == LetterMatchState.CORRECT) continue
            val g = guess.getOrNull(i) ?: ' '
            val count = remainingCounts[g] ?: 0
            if (count > 0) {
                states[i] = LetterMatchState.PRESENT
                remainingCounts[g] = count - 1
            }
        }

        return (0 until length).map { idx ->
            EreyLeTile(
                letter = guess.getOrNull(idx) ?: ' ',
                state = states[idx]
            )
        }
    }

    fun computeKeyboardStates(
        evaluatedGuesses: List<List<EreyLeTile>>
    ): Map<Char, LetterMatchState> {
        val map = mutableMapOf<Char, LetterMatchState>()
        evaluatedGuesses.forEach { row ->
            row.forEach { tile ->
                val ch = tile.letter.uppercaseChar()
                val existing = map[ch] ?: LetterMatchState.UNUSED
                if (tile.state.priority() > existing.priority()) {
                    map[ch] = tile.state
                }
            }
        }
        return map
    }

    fun buildHalxidhaaleClue(word: WordEntity): EreyLeClue {
        val posLabel = word.partOfSpeech.ifBlank { "Erey" }
        val targetLower = word.word.trim().lowercase(Locale.ROOT)
        val rawDef = word.definitionSo.trim()
        val firstSentence = rawDef.substringBefore("\n")
            .substringBefore("Tus.")
            .trim()
            .ifBlank { rawDef }

        val escaped = Regex.escape(targetLower)
        val redacted = firstSentence
            .replace(Regex(escaped, RegexOption.IGNORE_CASE), "_____")
            .take(150)
            .let { if (firstSentence.length > 150) "$it…" else it }

        return EreyLeClue(
            partOfSpeech = posLabel,
            maskedDefinition = redacted.ifBlank { "Erey Af-Soomaali ah oo 5 xaraf ka kooban." }
        )
    }

    fun buildShareText(
        evaluatedGuesses: List<List<EreyLeTile>>,
        won: Boolean,
        isDaily: Boolean,
        targetWord: String
    ): String {
        val modeLabel = if (isDaily) "Maalinle" else "Tababar"
        val scoreText = if (won) "${evaluatedGuesses.size}/$MAX_ATTEMPTS" else "X/$MAX_ATTEMPTS"
        val grid = evaluatedGuesses.joinToString("\n") { row ->
            row.joinToString("") { tile ->
                when (tile.state) {
                    LetterMatchState.CORRECT -> "🟩"
                    LetterMatchState.PRESENT -> "🟨"
                    else -> "⬛"
                }
            }
        }
        return "EreyLe Halxidhaale ($modeLabel) $scoreText\n$grid\n\nQaamuus Af-Soomaali" +
            if (!won) " — (${targetWord.uppercase(Locale.ROOT)})" else ""
    }
}
