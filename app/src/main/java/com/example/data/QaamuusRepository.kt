package com.example.data

import android.content.Context
import android.net.Uri
import android.util.JsonReader
import android.util.JsonToken
import androidx.room.withTransaction
import com.example.data.local.QaamuusDao
import com.example.data.local.QaamuusDatabase
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.WordEntity
import com.example.data.local.WordHistoryEntity
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.text.Normalizer
import java.util.Locale

data class ImportResult(
    val importedCount: Int,
    val skippedCount: Int,
    val errorMessage: String? = null
)

data class SeedingStatus(
    val isSeeding: Boolean = false,
    val loadedCount: Int = 0,
    val totalEstimate: Int = 47540
)

data class WordGameOption(
    val wordId: Long,
    val definitionText: String,
    val isCorrect: Boolean
)

data class WordGameQuestion(
    val targetWord: WordEntity,
    val options: List<WordGameOption>,
    val isDailyChallenge: Boolean,
    val epochDay: Long
)

class QaamuusRepository(
    private val context: Context,
    private val database: QaamuusDatabase,
    private val dao: QaamuusDao,
    private val prefs: UserPreferencesRepository
) {
    private val seedMutex = Mutex()

    private val _seedingStatus = MutableStateFlow(SeedingStatus())
    val seedingStatus: StateFlow<SeedingStatus> = _seedingStatus.asStateFlow()

    companion object {
        private const val CURRENT_SEED_VERSION = 2
        private const val ASSET_FILE_NAME = "qaamuus-data.json"
        private const val BATCH_SIZE = 1000
        private const val ESTIMATED_TOTAL_WORDS = 47540
        const val DEFAULT_PAGE_SIZE = 100

        // Official Somali Alphabet: 21 consonants followed by 5 vowels
        val SOMALI_CONSONANTS = listOf(
            "B", "T", "J", "X", "KH", "D", "R", "S", "SH", "DH",
            "C", "G", "F", "Q", "K", "L", "M", "N", "W", "H", "Y"
        )
        val SOMALI_VOWELS = listOf("A", "E", "I", "O", "U")
        val SOMALI_ALPHABET = SOMALI_CONSONANTS + SOMALI_VOWELS

        private val SOMALI_ORDER_INDEX = SOMALI_ALPHABET
            .mapIndexed { index, letter -> letter.lowercase(Locale.ROOT) to index }
            .toMap()

        fun excludePrefixForLetter(letterPrefix: String?): String? {
            return when (letterPrefix?.lowercase(Locale.ROOT)) {
                "d" -> "dh"
                "k" -> "kh"
                "s" -> "sh"
                else -> null
            }
        }

        fun somaliAlphabetRank(normalizedWord: String): Int {
            val low = normalizedWord.trim().lowercase(Locale.ROOT)
            if (low.isEmpty()) return 999
            if (low.length >= 2) {
                val digraph = low.substring(0, 2)
                SOMALI_ORDER_INDEX[digraph]?.let { return it }
            }
            return SOMALI_ORDER_INDEX[low.substring(0, 1)] ?: 999
        }

        private val CONTROL_CHAR_REGEX = Regex("[\\u0000-\\u001F]")
        private val COMBINING_MARKS_REGEX = Regex("\\p{Mn}+")
        private val SUPERSCRIPT_AND_PAREN_REGEX = Regex("[¹²³⁴⁵⁶⁷⁸⁹⁰]+|\\s*\\(\\d+\\)\\s*$")
        private val EDGE_PUNCTUATION_REGEX = Regex("^[\\p{Punct}“”‘’•…«»—–]+|[\\p{Punct}“”‘’•…«»—–]+$")
        private val DOUBLE_VOWEL_REGEX = Regex("([aeiou])\\1+")

        private val SOMALI_SUFFIXES = listOf(
            "nimada", "nimadu", "nimadii", "nimadi",
            "yaasha", "yaashu", "yaashii",
            "yada", "yadu", "yadii", "yadi",
            "aha", "uhu", "ihii",
            "eed", "ood", "aad",
            "sha", "shu", "shii", "shi",
            "kii", "gii", "hii", "tii", "dii",
            "ka", "ga", "ha", "ta", "da",
            "ku", "gu", "hu", "tu", "du",
            "ki", "gi", "hi", "ti", "di",
            "yaal", "yo", "o", "a", "u", "i", "e"
        )

        private val SOMALI_PREFIXES = listOf("isku ", "kala ", "soo ", "ku ", "ka ", "la ", "u ")

        private val DEFAULT_ABBREV_MAP = mapOf(
            "m" to "Magac",
            "f" to "Fal",
            "s" to "Sifo",
            "fk" to "Falkaab",
            "mu" to "Magacuyaal",
            "qr" to "Qurub",
            "xi" to "Xiriiriye",
            "e" to "Erey",
            "h" to "Horyaale",
            "q" to "Qodob",
            "t" to "Tiraale",
            "ti" to "Tilmaame",
            "u" to "Urur",
            "w" to "Wadar",
            "l" to "Lab",
            "dh" to "Dheddig",
            "g" to "Gudbe",
            "mg" to "Magudbe",
            "lg" to "Labagudbe",
            "kh" to "Khabar",
            "diid" to "Diidmo",
            "dk" to "Dibkabe",
            "we" to "Weyddiimeed",
            "dd" to "Diirad",
            "dhm" to "Dhimman",
            "lh" to "Lahaansho",
            "ly" to "Layeele",
            "y" to "Yeele",
            "a" to "Amar"
        )

        fun stripWordPunctuation(raw: String): String {
            return raw.trim().replace(EDGE_PUNCTUATION_REGEX, "").trim()
        }

        fun normalizeSomali(input: String): String {
            val cleaned = stripWordPunctuation(input)
                .replace("’", "'")
                .replace("‘", "'")
                .replace("`", "'")
                .replace(SUPERSCRIPT_AND_PAREN_REGEX, "")
            val decomposed = Normalizer.normalize(cleaned, Normalizer.Form.NFD)
            return COMBINING_MARKS_REGEX.replace(decomposed, "")
                .lowercase(Locale.ROOT)
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun foldSomaliVowelsAndApostrophe(input: String): String {
            val norm = normalizeSomali(input)
            return DOUBLE_VOWEL_REGEX.replace(norm, "$1")
                .replace("'", "")
                .replace("-", "")
                .replace(" ", "")
        }

        fun generateSomaliStems(rawInput: String): List<String> {
            val norm = normalizeSomali(rawInput)
            if (norm.isBlank()) return emptyList()

            val stems = linkedSetOf<String>()
            stems.add(norm)

            // Prefix stripping for multi-word verb phrases
            val baseVariants = mutableListOf(norm)
            SOMALI_PREFIXES.forEach { prefix ->
                if (norm.startsWith(prefix) && norm.length - prefix.length >= 3) {
                    val stripped = norm.removePrefix(prefix).trim()
                    baseVariants.add(stripped)
                    stems.add(stripped)
                }
            }

            // Suffix stripping for Somali noun/verb endings
            baseVariants.forEach { base ->
                for (suffix in SOMALI_SUFFIXES) {
                    val minStemLen = if (suffix.length == 1) 4 else 3
                    if (base.endsWith(suffix) && base.length - suffix.length >= minStemLen) {
                        val candidate = base.dropLast(suffix.length).trim()
                        if (candidate.isNotBlank()) {
                            stems.add(candidate)
                            // Handle geminated consonant before definite suffix (e.g. nabadda -> nabadd -> nabad)
                            if (candidate.length >= 4 && candidate.last() == candidate[candidate.length - 2]) {
                                stems.add(candidate.dropLast(1))
                            }
                            // Handle -yada -> -o or -e noun stems (e.g. hooyada -> hooyo)
                            if (suffix == "da" || suffix == "yada") {
                                stems.add("${candidate}o")
                                stems.add("${candidate}e")
                            }
                        }
                    }
                }
            }

            return stems.filter { it.length >= 2 }.toList()
        }

        fun mapPosGroup(posCode: String): String {
            val lower = posCode.trim().lowercase(Locale.ROOT)
            return when {
                lower.isEmpty() -> "Erey-hawleed"
                lower.startsWith("m.") || lower == "m" -> "Magac"
                lower.startsWith("f.") && !lower.startsWith("fk") -> "Fal"
                lower.startsWith("fk") || lower.contains(".fk") -> "Falkaab"
                lower.startsWith("s.") || lower == "s" || lower.endsWith(".kh") -> "Sifo"
                else -> "Erey-hawleed"
            }
        }

        fun expandGrammarLabel(posCode: String, abMap: Map<String, String>): String {
            val clean = posCode.trim()
            if (clean.isEmpty()) return "Qaamuus"
            val tokens = clean.split(".", "/", " ")
                .map { it.trim().replace(Regex("\\d+$"), "") }
                .filter { it.isNotEmpty() }
            val parts = tokens.mapNotNull { token ->
                abMap[token]?.substringBefore("·")?.trim()
            }.distinct()
            return if (parts.isNotEmpty()) {
                "${parts.joinToString(" · ")} ($clean)"
            } else {
                clean
            }
        }
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        seedMutex.withLock {
            val snapshot = prefs.getSnapshot()
            val existingCount = dao.getWordCountOnce()
            if (existingCount > 0 && snapshot.seedVersionLoaded >= CURRENT_SEED_VERSION) {
                return@withLock
            }

            _seedingStatus.value = SeedingStatus(
                isSeeding = true,
                loadedCount = 0,
                totalEstimate = ESTIMATED_TOTAL_WORDS
            )

            try {
                if (existingCount > 0 && snapshot.seedVersionLoaded < CURRENT_SEED_VERSION) {
                    dao.clearBundledWords()
                }

                context.assets.open(ASSET_FILE_NAME).use { rawStream ->
                    val inserted = streamInsertQaamuusStream(
                        inputStream = rawStream,
                        isCustom = false
                    ) { loadedSoFar ->
                        _seedingStatus.value = SeedingStatus(
                            isSeeding = true,
                            loadedCount = loadedSoFar,
                            totalEstimate = maxOf(ESTIMATED_TOTAL_WORDS, loadedSoFar)
                        )
                    }
                    if (inserted > 0) {
                        prefs.setSeedVersionLoaded(CURRENT_SEED_VERSION)
                    }
                }
            } finally {
                val finalCount = dao.getWordCountOnce()
                _seedingStatus.value = SeedingStatus(
                    isSeeding = false,
                    loadedCount = finalCount,
                    totalEstimate = finalCount
                )
            }
        }
    }

    private suspend fun streamInsertQaamuusStream(
        inputStream: InputStream,
        isCustom: Boolean,
        onBatchInserted: (Int) -> Unit
    ): Int {
        val buffered = BufferedInputStream(inputStream, 64 * 1024)
        val abbrevMap = DEFAULT_ABBREV_MAP.toMutableMap()
        var totalInserted = 0
        val batch = ArrayList<WordEntity>(BATCH_SIZE)

        JsonReader(InputStreamReader(buffered, Charsets.UTF_8)).use { reader ->
            val firstToken = reader.peek()
            if (firstToken == JsonToken.BEGIN_OBJECT) {
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "ab" -> {
                            if (reader.peek() == JsonToken.BEGIN_OBJECT) {
                                reader.beginObject()
                                while (reader.hasNext()) {
                                    val k = reader.nextName()
                                    val v = if (reader.peek() == JsonToken.STRING) reader.nextString() else {
                                        reader.skipValue()
                                        ""
                                    }
                                    if (v.isNotBlank()) abbrevMap[k] = v
                                }
                                reader.endObject()
                            } else {
                                reader.skipValue()
                            }
                        }
                        "d", "words", "entries", "data" -> {
                            if (reader.peek() == JsonToken.BEGIN_ARRAY) {
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    val entity = readQaamuusEntry(reader, abbrevMap, isCustom)
                                    if (entity != null) {
                                        batch.add(entity)
                                        if (batch.size >= BATCH_SIZE) {
                                            val snapshotBatch = batch.toList()
                                            database.withTransaction {
                                                dao.insertWordsBatch(snapshotBatch)
                                            }
                                            totalInserted += snapshotBatch.size
                                            batch.clear()
                                            onBatchInserted(totalInserted)
                                        }
                                    }
                                }
                                reader.endArray()
                            } else {
                                reader.skipValue()
                            }
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
            } else if (firstToken == JsonToken.BEGIN_ARRAY) {
                reader.beginArray()
                while (reader.hasNext()) {
                    val entity = readQaamuusEntry(reader, abbrevMap, isCustom)
                    if (entity != null) {
                        batch.add(entity)
                        if (batch.size >= BATCH_SIZE) {
                            val snapshotBatch = batch.toList()
                            database.withTransaction {
                                dao.insertWordsBatch(snapshotBatch)
                            }
                            totalInserted += snapshotBatch.size
                            batch.clear()
                            onBatchInserted(totalInserted)
                        }
                    }
                }
                reader.endArray()
            }
        }

        if (batch.isNotEmpty()) {
            val remainder = batch.toList()
            database.withTransaction {
                dao.insertWordsBatch(remainder)
            }
            totalInserted += remainder.size
            batch.clear()
            onBatchInserted(totalInserted)
        }

        return totalInserted
    }

    private fun readQaamuusEntry(
        reader: JsonReader,
        abbrevMap: Map<String, String>,
        isCustom: Boolean
    ): WordEntity? {
        if (reader.peek() != JsonToken.BEGIN_OBJECT) {
            reader.skipValue()
            return null
        }

        var headword = ""
        var posCode = ""
        var senseNumber = ""
        var inflections = ""
        val definitions = mutableListOf<String>()
        val synonymsList = mutableListOf<String>()
        val seeAlsoList = mutableListOf<String>()

        var flatPhonetic = ""
        var flatDefSo = ""
        var flatDefEn = ""
        var flatExampleSo = ""
        var flatExampleEn = ""
        var flatCategory = ""

        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            when (key) {
                "h", "word", "erey" -> headword = readSafeString(reader)
                "p", "partOfSpeech", "pos" -> posCode = readSafeString(reader)
                "n" -> senseNumber = readSafeString(reader)
                "i" -> inflections = readSafeString(reader)
                "d" -> {
                    when (reader.peek()) {
                        JsonToken.BEGIN_ARRAY -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                when (reader.peek()) {
                                    JsonToken.BEGIN_ARRAY -> {
                                        reader.beginArray()
                                        val innerParts = mutableListOf<String>()
                                        while (reader.hasNext()) {
                                            val part = readSafeString(reader)
                                            if (part.isNotBlank()) innerParts.add(part)
                                        }
                                        reader.endArray()
                                        if (innerParts.isNotEmpty()) {
                                            definitions.add(innerParts.joinToString(" "))
                                        }
                                    }
                                    JsonToken.STRING -> {
                                        val str = readSafeString(reader)
                                        if (str.isNotBlank()) definitions.add(str)
                                    }
                                    else -> reader.skipValue()
                                }
                            }
                            reader.endArray()
                        }
                        JsonToken.STRING -> {
                            val str = readSafeString(reader)
                            if (str.isNotBlank()) definitions.add(str)
                        }
                        else -> reader.skipValue()
                    }
                }
                "l", "synonyms" -> {
                    when (reader.peek()) {
                        JsonToken.BEGIN_ARRAY -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                val item = readSafeString(reader)
                                if (item.isNotBlank()) synonymsList.add(item)
                            }
                            reader.endArray()
                        }
                        JsonToken.STRING -> {
                            val str = readSafeString(reader)
                            if (str.isNotBlank()) {
                                synonymsList.addAll(str.split(",").map { it.trim() }.filter { it.isNotEmpty() })
                            }
                        }
                        else -> reader.skipValue()
                    }
                }
                "s" -> {
                    when (reader.peek()) {
                        JsonToken.BEGIN_ARRAY -> {
                            reader.beginArray()
                            while (reader.hasNext()) {
                                val item = readSafeString(reader)
                                if (item.isNotBlank()) seeAlsoList.add(item)
                            }
                            reader.endArray()
                        }
                        JsonToken.STRING -> {
                            val str = readSafeString(reader)
                            if (str.isNotBlank()) seeAlsoList.add(str)
                        }
                        else -> reader.skipValue()
                    }
                }
                "phonetic" -> flatPhonetic = readSafeString(reader)
                "definitionSo", "definition", "macnaha" -> flatDefSo = readSafeString(reader)
                "definitionEn", "english" -> flatDefEn = readSafeString(reader)
                "exampleSo", "example" -> flatExampleSo = readSafeString(reader)
                "exampleEn" -> flatExampleEn = readSafeString(reader)
                "category" -> flatCategory = readSafeString(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        val cleanWord = cleanText(headword)
        if (cleanWord.isBlank()) return null

        val cleanInflections = cleanText(inflections)
        val cleanSynonyms = synonymsList.map { cleanText(it) }.filter { it.isNotBlank() }
        val cleanSeeAlso = seeAlsoList.map { cleanText(it) }.filter { it.isNotBlank() }

        val combinedDefSo = when {
            flatDefSo.isNotBlank() -> cleanText(flatDefSo)
            definitions.size == 1 -> cleanText(definitions.first())
            definitions.size > 1 -> definitions.mapIndexed { idx, def -> "${idx + 1}. ${cleanText(def)}" }.joinToString("\n")
            cleanSeeAlso.isNotEmpty() && cleanSynonyms.isNotEmpty() ->
                "Eeg: ${cleanSeeAlso.joinToString(", ")} • La mid ah: ${cleanSynonyms.joinToString(", ")}"
            cleanSeeAlso.isNotEmpty() -> "Eeg: ${cleanSeeAlso.joinToString(", ")}"
            cleanSynonyms.isNotEmpty() -> "La mid ah: ${cleanSynonyms.joinToString(", ")}"
            flatDefEn.isNotBlank() -> cleanText(flatDefEn)
            else -> "Erey Af-Soomaali ah (${posCode.ifBlank { "Qaamuus" }})"
        }

        val extractedExample = if (flatExampleSo.isNotBlank()) {
            cleanText(flatExampleSo)
        } else {
            extractExampleFromDefinitions(definitions)
        }

        val posGroup = if (posCode in listOf("Magac", "Fal", "Sifo", "Falkaab", "Erey-hawleed")) {
            posCode
        } else {
            mapPosGroup(posCode)
        }

        val categoryLabel = flatCategory.ifBlank {
            expandGrammarLabel(posCode, abbrevMap)
        }

        val phoneticGuide = flatPhonetic.ifBlank {
            buildSomaliPhoneticGuide(cleanWord)
        }

        val isRichWotdCandidate = definitions.isNotEmpty() &&
            combinedDefSo.length >= 24 &&
            !combinedDefSo.startsWith("Eeg:") &&
            !combinedDefSo.startsWith("La mid ah:")

        return WordEntity(
            word = cleanWord,
            normalizedWord = normalizeSomali(cleanWord),
            phonetic = phoneticGuide,
            partOfSpeech = posGroup,
            posCode = posCode.trim(),
            senseNumber = senseNumber.trim(),
            inflections = cleanInflections,
            definitionSo = combinedDefSo,
            definitionEn = cleanText(flatDefEn),
            exampleSo = extractedExample,
            exampleEn = cleanText(flatExampleEn),
            synonyms = cleanSynonyms.joinToString(", "),
            seeAlso = cleanSeeAlso.joinToString(", "),
            category = categoryLabel,
            isCustom = isCustom,
            isWordOfDayCandidate = isRichWotdCandidate
        )
    }

    private fun readSafeString(reader: JsonReader): String {
        return when (reader.peek()) {
            JsonToken.STRING -> reader.nextString()
            JsonToken.NUMBER -> reader.nextString()
            JsonToken.BOOLEAN -> reader.nextBoolean().toString()
            else -> {
                reader.skipValue()
                ""
            }
        }
    }

    private fun cleanText(raw: String): String {
        return CONTROL_CHAR_REGEX.replace(raw, "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractExampleFromDefinitions(definitions: List<String>): String {
        for (def in definitions) {
            val idx = def.indexOf("Tus.")
            if (idx >= 0) {
                val snippet = cleanText(def.substring(idx + 4)).trimStart(':', ' ')
                if (snippet.isNotBlank()) return snippet
            }
        }
        return ""
    }

    private fun buildSomaliPhoneticGuide(word: String): String {
        val base = word.lowercase(Locale.ROOT)
            .replace(Regex("\\s*\\([^)]*\\)"), "")
            .trim()
        return "/${base}/"
    }

    fun observeWordCount(): Flow<Int> = dao.observeWordCount()

    fun countOrBrowseWords(
        query: String,
        partOfSpeech: String?,
        letterFilter: String?
    ): Flow<Int> {
        val cleaned = normalizeSomali(query)
        val posFilter = partOfSpeech?.takeIf { it.isNotBlank() && it != "Dhammaan" }
        return if (cleaned.isBlank()) {
            val prefix = letterFilter?.takeIf { it.isNotBlank() }?.let { normalizeSomali(it) }
            val excludePrefix = excludePrefixForLetter(prefix)
            dao.countBrowseWords(
                partOfSpeech = posFilter,
                letterPrefix = prefix,
                excludePrefix = excludePrefix
            )
        } else {
            val stems = generateSomaliStems(cleaned)
            val stem1 = stems.getOrNull(1) ?: cleaned
            val stem2 = stems.getOrNull(2) ?: stem1
            val collapsed = foldSomaliVowelsAndApostrophe(cleaned).ifBlank { cleaned }
            dao.countSearchForgiving(
                primary = cleaned,
                stem1 = stem1,
                stem2 = stem2,
                collapsed = collapsed,
                partOfSpeech = posFilter
            )
        }
    }

    fun searchOrBrowse(
        query: String,
        partOfSpeech: String?,
        letterFilter: String?,
        limit: Int = DEFAULT_PAGE_SIZE
    ): Flow<List<WordEntity>> {
        val cleaned = normalizeSomali(query)
        val posFilter = partOfSpeech?.takeIf { it.isNotBlank() && it != "Dhammaan" }
        val effectiveLimit = limit.coerceAtLeast(DEFAULT_PAGE_SIZE)
        return if (cleaned.isBlank()) {
            val prefix = letterFilter?.takeIf { it.isNotBlank() }?.let { normalizeSomali(it) }
            val excludePrefix = excludePrefixForLetter(prefix)
            dao.browseWords(
                partOfSpeech = posFilter,
                letterPrefix = prefix,
                excludePrefix = excludePrefix,
                limit = effectiveLimit
            )
        } else {
            val stems = generateSomaliStems(cleaned)
            val stem1 = stems.getOrNull(1) ?: cleaned
            val stem2 = stems.getOrNull(2) ?: stem1
            val collapsed = foldSomaliVowelsAndApostrophe(cleaned).ifBlank { cleaned }
            dao.searchForgiving(
                primary = cleaned,
                stem1 = stem1,
                stem2 = stem2,
                collapsed = collapsed,
                partOfSpeech = posFilter,
                limit = effectiveLimit
            ).map { candidates ->
                rankSearchResults(candidates, cleaned, stems, collapsed)
            }
        }
    }

    private fun rankSearchResults(
        candidates: List<WordEntity>,
        primary: String,
        stems: List<String>,
        collapsed: String
    ): List<WordEntity> {
        return candidates.sortedWith(
            compareBy<WordEntity>(
                { word ->
                    val norm = word.normalizedWord
                    val folded = foldSomaliVowelsAndApostrophe(norm)
                    when {
                        norm == primary -> 0
                        norm in stems -> 1
                        folded == collapsed -> 2
                        norm.startsWith(primary) -> 3
                        stems.any { s -> norm.startsWith(s) } -> 4
                        folded.startsWith(collapsed) -> 5
                        norm.contains(primary) -> 6
                        word.synonyms.lowercase(Locale.ROOT).contains(primary) -> 7
                        else -> 8
                    }
                },
                { somaliAlphabetRank(it.normalizedWord) },
                { it.normalizedWord },
                { it.senseNumber }
            )
        )
    }

    fun observeWordById(wordId: Long): Flow<WordEntity?> = dao.observeWordById(wordId)

    suspend fun getWordById(wordId: Long): WordEntity? = withContext(Dispatchers.IO) {
        dao.getWordById(wordId)
    }

    suspend fun findWordByText(wordText: String): WordEntity? = withContext(Dispatchers.IO) {
        val norm = normalizeSomali(wordText)
        if (norm.isBlank()) return@withContext null

        // 1. Exact normalized match
        dao.getWordByNormalized(norm)?.let { return@withContext it }

        // 2. Forgiving Somali stem stripping
        val stems = generateSomaliStems(norm)
        for (stem in stems) {
            if (stem != norm) {
                dao.getWordByNormalized(stem)?.let { return@withContext it }
            }
        }

        // 3. Doubled/single vowel & apostrophe folded match
        val collapsed = foldSomaliVowelsAndApostrophe(norm)
        if (collapsed.length >= 2) {
            dao.getWordByCollapsedExact(collapsed)?.let { return@withContext it }
        }

        null
    }

    fun observeBookmarks(): Flow<List<WordEntity>> = dao.observeBookmarks()

    suspend fun getBookmarksOnce(): List<WordEntity> = withContext(Dispatchers.IO) {
        dao.getBookmarksOnce()
    }

    suspend fun toggleBookmark(wordId: Long): Boolean = withContext(Dispatchers.IO) {
        val word = dao.getWordById(wordId) ?: return@withContext false
        val newState = !word.isBookmarked
        dao.setBookmark(
            wordId = wordId,
            bookmarked = newState,
            bookmarkedAt = if (newState) System.currentTimeMillis() else null
        )
        newState
    }

    suspend fun setBookmark(wordId: Long, bookmarked: Boolean) = withContext(Dispatchers.IO) {
        dao.setBookmark(
            wordId = wordId,
            bookmarked = bookmarked,
            bookmarkedAt = if (bookmarked) System.currentTimeMillis() else null
        )
    }

    fun observeWordHistory(): Flow<List<WordHistoryEntity>> = dao.observeWordHistory()

    suspend fun recordWordViewed(word: WordEntity) = withContext(Dispatchers.IO) {
        val preview = word.definitionSo.ifBlank { word.definitionEn }
        dao.upsertWordHistory(
            WordHistoryEntity(
                wordId = word.id,
                word = word.word,
                partOfSpeech = word.partOfSpeech,
                definitionPreview = preview,
                viewedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteWordHistory(wordId: Long) = withContext(Dispatchers.IO) {
        dao.deleteWordHistory(wordId)
    }

    suspend fun clearWordHistory() = withContext(Dispatchers.IO) {
        dao.clearWordHistory()
    }

    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>> = dao.observeSearchHistory()

    suspend fun recordSearchQuery(query: String) = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            dao.upsertSearchHistory(
                SearchHistoryEntity(
                    query = trimmed,
                    searchedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun deleteSearchHistory(id: Long) = withContext(Dispatchers.IO) {
        dao.deleteSearchHistory(id)
    }

    suspend fun clearSearchHistory() = withContext(Dispatchers.IO) {
        dao.clearSearchHistory()
    }

    suspend fun getOrPickWordOfDay(forceNext: Boolean = false): WordEntity? = withContext(Dispatchers.IO) {
        ensureSeeded()
        val candidateCount = dao.getWordOfDayCandidateCount()
        val totalCount = if (candidateCount > 0) candidateCount else dao.getWordCountOnce()
        if (totalCount == 0) return@withContext null

        val todayEpoch = System.currentTimeMillis() / 86_400_000L
        val prefSnapshot = prefs.getSnapshot()

        if (!forceNext && prefSnapshot.wordOfDayEpochDay == todayEpoch && prefSnapshot.wordOfDayId > 0L) {
            val saved = dao.getWordById(prefSnapshot.wordOfDayId)
            if (saved != null) return@withContext saved
        }

        val offset = if (forceNext && prefSnapshot.wordOfDayId > 0L) {
            val stride = ((prefSnapshot.wordOfDayId * 17L) + 1L) % totalCount
            stride.toInt()
        } else {
            (((todayEpoch * 37L) % totalCount) + totalCount).toInt() % totalCount
        }

        val chosen = if (candidateCount > 0) {
            dao.getWordOfDayCandidateAt(offset)
        } else {
            dao.getWordAt(offset)
        }

        if (chosen != null) {
            prefs.setWordOfDay(chosen.id, todayEpoch)
        }
        chosen
    }

    suspend fun generateDailyGameQuestion(
        epochDay: Long = System.currentTimeMillis() / 86_400_000L
    ): WordGameQuestion? = withContext(Dispatchers.IO) {
        ensureSeeded()
        val candidateCount = dao.getWordOfDayCandidateCount()
        if (candidateCount < 4) return@withContext null

        val targetOffset = (((epochDay * 37L) % candidateCount) + candidateCount).toInt() % candidateCount
        val target = dao.getWordOfDayCandidateAt(targetOffset) ?: return@withContext null
        buildGameQuestionFromTarget(
            target = target,
            candidateCount = candidateCount,
            seed = epochDay * 977L + 13L,
            isDailyChallenge = true,
            epochDay = epochDay
        )
    }

    suspend fun generatePracticeGameQuestion(
        randomSeed: Long = System.nanoTime()
    ): WordGameQuestion? = withContext(Dispatchers.IO) {
        ensureSeeded()
        val candidateCount = dao.getWordOfDayCandidateCount()
        if (candidateCount < 4) return@withContext null

        val rng = java.util.Random(randomSeed)
        val targetOffset = rng.nextInt(candidateCount)
        val target = dao.getWordOfDayCandidateAt(targetOffset) ?: return@withContext null
        buildGameQuestionFromTarget(
            target = target,
            candidateCount = candidateCount,
            seed = randomSeed,
            isDailyChallenge = false,
            epochDay = System.currentTimeMillis() / 86_400_000L
        )
    }

    private suspend fun buildGameQuestionFromTarget(
        target: WordEntity,
        candidateCount: Int,
        seed: Long,
        isDailyChallenge: Boolean,
        epochDay: Long
    ): WordGameQuestion? {
        val rng = java.util.Random(seed)
        val distractorWindowOffset = if (candidateCount > 40) {
            rng.nextInt(candidateCount - 40)
        } else {
            0
        }
        val pool = dao.getQuizCandidatesWindow(offset = distractorWindowOffset, limit = 40)
        val usedWords = hashSetOf(target.normalizedWord)
        val usedDefs = hashSetOf(target.definitionSo.trim())
        val distractors = mutableListOf<WordEntity>()

        for (candidate in pool) {
            val defClean = candidate.definitionSo.trim()
            if (candidate.id != target.id &&
                candidate.normalizedWord !in usedWords &&
                defClean !in usedDefs &&
                defClean.length >= 16 &&
                !defClean.startsWith("Eeg:")
            ) {
                usedWords += candidate.normalizedWord
                usedDefs += defClean
                distractors += candidate
                if (distractors.size == 3) break
            }
        }

        if (distractors.size < 3) {
            val fallbackPool = dao.getQuizCandidatesWindow(offset = 0, limit = 60)
            for (candidate in fallbackPool) {
                val defClean = candidate.definitionSo.trim()
                if (candidate.id != target.id &&
                    candidate.normalizedWord !in usedWords &&
                    defClean !in usedDefs
                ) {
                    usedWords += candidate.normalizedWord
                    usedDefs += defClean
                    distractors += candidate
                    if (distractors.size == 3) break
                }
            }
        }

        if (distractors.size < 3) return null

        val options = (listOf(
            WordGameOption(
                wordId = target.id,
                definitionText = target.definitionSo.trim(),
                isCorrect = true
            )
        ) + distractors.map {
            WordGameOption(
                wordId = it.id,
                definitionText = it.definitionSo.trim(),
                isCorrect = false
            )
        }).shuffled(rng)

        return WordGameQuestion(
            targetWord = target,
            options = options,
            isDailyChallenge = isDailyChallenge,
            epochDay = epochDay
        )
    }

    suspend fun generateDailyEreyLeWord(
        epochDay: Long = System.currentTimeMillis() / 86_400_000L
    ): WordEntity? = withContext(Dispatchers.IO) {
        ensureSeeded()
        val total = dao.countFiveLetterCandidates()
        if (total <= 0) return@withContext null
        val offset = (((epochDay * 53L + 19L) % total) + total).toInt() % total
        dao.getFiveLetterCandidateAt(offset)
    }

    suspend fun generatePracticeEreyLeWord(
        randomSeed: Long = System.nanoTime()
    ): WordEntity? = withContext(Dispatchers.IO) {
        ensureSeeded()
        val total = dao.countFiveLetterCandidates()
        if (total <= 0) return@withContext null
        val rng = java.util.Random(randomSeed)
        val offset = rng.nextInt(total)
        dao.getFiveLetterCandidateAt(offset)
    }

    suspend fun isValidSomaliWord(rawWord: String): Boolean = withContext(Dispatchers.IO) {
        val norm = normalizeSomali(rawWord)
        if (norm.length != EreyLeGameEngine.WORD_LENGTH) return@withContext false
        dao.countExactNormalizedWord(norm) > 0
    }

    suspend fun importFromUri(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        runCatching {
            val peekStream = context.contentResolver.openInputStream(uri)
                ?: return@withContext ImportResult(0, 0, "Faylka lama furi karin")
            val firstChar = peekStream.use { stream ->
                val br = BufferedReader(InputStreamReader(stream, Charsets.UTF_8))
                var ch: Int
                do {
                    ch = br.read()
                } while (ch != -1 && ch.toChar().isWhitespace())
                if (ch == -1) null else ch.toChar()
            } ?: return@withContext ImportResult(0, 0, "Faylku wuu maran yahay")

            if (firstChar == '{' || firstChar == '[') {
                val importedCount = context.contentResolver.openInputStream(uri)?.use { stream ->
                    streamInsertQaamuusStream(stream, isCustom = true) {}
                } ?: 0
                if (importedCount == 0) {
                    ImportResult(0, 0, "Ereyo sax ah lagama helin faylka JSON.")
                } else {
                    ImportResult(importedCount = importedCount, skippedCount = 0)
                }
            } else {
                val rawText = context.contentResolver.openInputStream(uri)?.use { stream ->
                    BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
                } ?: ""
                val parsed = parseDelimitedToWords(rawText)
                if (parsed.isEmpty()) {
                    return@withContext ImportResult(
                        importedCount = 0,
                        skippedCount = 0,
                        errorMessage = "Ereyo sax ah lagama helin faylka. Hubi qaabka JSON ama CSV."
                    )
                }
                parsed.chunked(BATCH_SIZE).forEach { chunk ->
                    database.withTransaction {
                        dao.insertWordsBatch(chunk)
                    }
                }
                ImportResult(importedCount = parsed.size, skippedCount = 0)
            }
        }.getOrElse { error ->
            ImportResult(0, 0, error.localizedMessage ?: "Khalad ayaa ka dhacay soo dejinta")
        }
    }

    private fun parseDelimitedToWords(rawText: String): List<WordEntity> {
        val lines = rawText.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        val delimiter = if (lines.first().contains('\t')) '\t' else ','
        val result = mutableListOf<WordEntity>()

        lines.forEachIndexed { index, line ->
            val cols = splitCsvLine(line, delimiter)
            if (cols.size < 2) return@forEachIndexed
            val firstLower = cols[0].trim().lowercase(Locale.ROOT)
            if (index == 0 && (firstLower == "word" || firstLower == "erey")) return@forEachIndexed

            val word = cols[0].trim()
            val defSo = cols[1].trim()
            if (word.isBlank() || defSo.isBlank()) return@forEachIndexed
            val pos = cols.getOrNull(2)?.trim()?.ifBlank { "Magac" } ?: "Magac"
            val defEn = cols.getOrNull(3)?.trim().orEmpty()
            val exampleSo = cols.getOrNull(4)?.trim().orEmpty()
            val synonyms = cols.getOrNull(5)?.trim().orEmpty()
            val phonetic = cols.getOrNull(6)?.trim()?.ifBlank { buildSomaliPhoneticGuide(word) }
                ?: buildSomaliPhoneticGuide(word)

            result += WordEntity(
                word = word,
                normalizedWord = normalizeSomali(word),
                phonetic = phonetic,
                partOfSpeech = mapPosGroup(pos),
                posCode = pos,
                definitionSo = defSo,
                definitionEn = defEn,
                exampleSo = exampleSo,
                exampleEn = "",
                synonyms = synonyms,
                category = pos,
                isCustom = true,
                isWordOfDayCandidate = true
            )
        }
        return result
    }

    private fun splitCsvLine(line: String, delimiter: Char): List<String> {
        val cells = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == delimiter && !inQuotes -> {
                    cells += current.toString().trim()
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        cells += current.toString().trim()
        return cells
    }
}
