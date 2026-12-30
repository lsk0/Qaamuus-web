package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.EreyLeGameEngine
import com.example.data.LetterMatchState
import com.example.data.QaamuusRepository
import com.example.data.SomaliEntryExtractor
import com.example.data.local.QaamuusDatabase
import com.example.data.local.WordEntity
import com.example.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: QaamuusDatabase
    private lateinit var prefs: UserPreferencesRepository
    private lateinit var repository: QaamuusRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, QaamuusDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = UserPreferencesRepository(context)
        repository = QaamuusRepository(context, db, db.qaamuusDao(), prefs)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `read string from context`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Qaamuus", appName)
    }

    @Test
    fun `stream seed real qaamuus-data json in batches and search works`() = runBlocking {
        repository.ensureSeeded()
        val count = repository.observeWordCount().first()
        assertTrue("Expected full real dictionary > 40000 entries, got $count", count > 40000)

        val results = repository.searchOrBrowse(
            query = "aabbe",
            partOfSpeech = "Dhammaan",
            letterFilter = null
        ).first()
        assertTrue("Expected search results for aabbe", results.isNotEmpty())
        assertEquals("aabbe", results.first().word.lowercase())

        val letterFiltered = repository.searchOrBrowse(
            query = "",
            partOfSpeech = "Magac",
            letterFilter = "DH"
        ).first()
        assertTrue("Expected DH noun entries", letterFiltered.isNotEmpty())
        assertTrue(letterFiltered.all { it.normalizedWord.startsWith("dh") && it.partOfSpeech == "Magac" })
    }

    @Test
    fun `forgiving somali search vowel folding stem matching and punctuation stripping work`() = runBlocking {
        repository.ensureSeeded()

        // Doubled vs single vowel tolerance (abbe -> aabbe)
        val vowelFoldedResults = repository.searchOrBrowse(
            query = "abbe",
            partOfSpeech = "Dhammaan",
            letterFilter = null
        ).first()
        assertTrue("Expected vowel-folded search for 'abbe' to match 'aabbe'", vowelFoldedResults.any { it.normalizedWord == "aabbe" })

        // Inflected suffix stripping (guriga -> guri, nabaad -> nabad)
        val stemmedWord = repository.findWordByText("guriga")
        assertNotNull("Expected stem lookup for 'guriga' to find an entry", stemmedWord)
        assertTrue(
            "Expected 'guriga' to match headword 'guri' or 'guriga', got ${stemmedWord!!.word}",
            stemmedWord.normalizedWord == "guri" || stemmedWord.normalizedWord == "guriga"
        )

        // Punctuation stripping for tap-every-word lookup
        val punctuated = repository.findWordByText("“aabbe,”")
        assertNotNull(punctuated)
        assertEquals("aabbe", punctuated!!.normalizedWord)

        // Stem generator unit verification
        val stems = QaamuusRepository.generateSomaliStems("nabadda")
        assertTrue(stems.contains("nabad"))
        assertEquals("goan", QaamuusRepository.foldSomaliVowelsAndApostrophe("go'aan"))
    }

    @Test
    fun `bookmark and history persistence works offline`() = runBlocking {
        repository.ensureSeeded()
        val word = repository.findWordByText("aabbe")
        assertNotNull(word)
        val id = word!!.id

        val bookmarked = repository.toggleBookmark(id)
        assertTrue(bookmarked)
        assertTrue(repository.getBookmarksOnce().any { it.id == id })

        val unbookmarked = repository.toggleBookmark(id)
        assertFalse(unbookmarked)
        assertFalse(repository.getBookmarksOnce().any { it.id == id })

        repository.recordWordViewed(word)
        repository.recordSearchQuery("aabbe")
        assertTrue(repository.observeWordHistory().first().any { it.wordId == id })
        assertTrue(repository.observeSearchHistory().first().any { it.query == "aabbe" })
    }

    @Test
    fun `entry extractor parses proverbs antonyms and dialect notes`() {
        val sample = WordEntity(
            word = "tijaabo",
            normalizedWord = "tijaabo",
            phonetic = "/ti.jaa.bo/",
            partOfSpeech = "Magac",
            posCode = "m.dh",
            category = "Magac (m.dh)",
            definitionSo = "Wax la eego. Waqooyi waxaa looga yaqaannaa eegis. Lid ku ah hubaal. Tus. Nin aan tijaabin ma oga.",
            definitionEn = "",
            exampleSo = "Tijaabo wanaagsan baa la sameeyay.",
            exampleEn = "",
            synonyms = "eegis, hubin",
            seeAlso = "tijaabi"
        )
        val details = SomaliEntryExtractor.extract(sample)
        assertTrue(details.proverbsAndPoetry.any { it.contains("Tijaabo wanaagsan") })
        assertTrue(details.proverbsAndPoetry.any { it.contains("Nin aan tijaabin ma oga") })
        assertEquals(listOf("eegis", "hubin"), details.synonyms)
        assertEquals(listOf("tijaabi"), details.seeAlso)
        assertTrue(details.antonyms.any { it.contains("Lid ku ah hubaal") })
        assertTrue(details.dialectNotes.any { it.regionLabel == "Waqooyi" })
    }

    @Test
    fun `word of day cycles and suggestion queue plus font scale persist`() = runBlocking {
        repository.ensureSeeded()
        val first = repository.getOrPickWordOfDay(forceNext = false)
        val second = repository.getOrPickWordOfDay(forceNext = true)
        assertNotNull(first)
        assertNotNull(second)
        assertTrue("Expected cycling Word of the Day to pick a different word", first!!.id != second!!.id)

        prefs.setReadingFontScale(1.22f)
        val added = prefs.addSuggestion("Bishaaro", "Talo / Erey Cusub", "War farxad leh")
        val snap = prefs.preferencesFlow.first()
        assertEquals(1.22f, snap.readingFontScale, 0.01f)
        assertTrue(snap.savedSuggestions.any { it.id == added.id && it.word == "Bishaaro" })

        prefs.deleteSuggestion(added.id)
        val afterDelete = prefs.preferencesFlow.first()
        assertFalse(afterDelete.savedSuggestions.any { it.id == added.id })
    }

    @Test
    fun `somali alphabet order digraph exclusion and uncapped pagination work`() = runBlocking {
        repository.ensureSeeded()

        val expectedOrder = listOf(
            "B", "T", "J", "X", "KH", "D", "R", "S", "SH", "DH",
            "C", "G", "F", "Q", "K", "L", "M", "N", "W", "H", "Y",
            "A", "E", "I", "O", "U"
        )
        assertEquals(expectedOrder, QaamuusRepository.SOMALI_ALPHABET)

        // Default browse starts with 'B', not 'A'
        val firstPage = repository.searchOrBrowse(
            query = "",
            partOfSpeech = "Dhammaan",
            letterFilter = null,
            limit = 100
        ).first()
        assertEquals(100, firstPage.size)
        assertTrue(firstPage.first().normalizedWord.startsWith("b"))

        // No 200-word cap for letter 'B': real count > 200 and limit = 350 returns 350
        val realBCount = repository.countOrBrowseWords("", "Dhammaan", "B").first()
        assertTrue("Expected real B count > 500, got $realBCount", realBCount > 500)
        val expandedB = repository.searchOrBrowse("", "Dhammaan", "B", limit = 350).first()
        assertEquals(350, expandedB.size)

        // Digraph exclusions: D excludes DH, S excludes SH, K excludes KH
        val dOnly = repository.searchOrBrowse("", "Dhammaan", "D", limit = 150).first()
        assertTrue(dOnly.isNotEmpty())
        assertTrue(dOnly.all { it.normalizedWord.startsWith("d") && !it.normalizedWord.startsWith("dh") })

        val dhOnly = repository.searchOrBrowse("", "Dhammaan", "DH", limit = 150).first()
        assertTrue(dhOnly.isNotEmpty())
        assertTrue(dhOnly.all { it.normalizedWord.startsWith("dh") })

        val khOnly = repository.searchOrBrowse("", "Dhammaan", "KH", limit = 100).first()
        assertTrue(khOnly.isNotEmpty())
        assertTrue(khOnly.all { it.normalizedWord.startsWith("kh") })
    }

    @Test
    fun `offline word game generates daily challenge and tracks streak in DataStore`() = runBlocking {
        repository.ensureSeeded()

        val day1A = repository.generateDailyGameQuestion(epochDay = 20000L)
        val day1B = repository.generateDailyGameQuestion(epochDay = 20000L)
        val day2 = repository.generateDailyGameQuestion(epochDay = 20001L)

        assertNotNull(day1A)
        assertNotNull(day1B)
        assertNotNull(day2)
        assertEquals(day1A!!.targetWord.id, day1B!!.targetWord.id)
        assertTrue("Daily question should change on a new day", day1A.targetWord.id != day2!!.targetWord.id)
        assertEquals(4, day1A.options.size)
        assertEquals(1, day1A.options.count { it.isCorrect })

        val practice = repository.generatePracticeGameQuestion(randomSeed = 42L)
        assertNotNull(practice)
        assertEquals(4, practice!!.options.size)
        assertEquals(1, practice.options.count { it.isCorrect })

        prefs.recordGameAnswer(isCorrect = true, isDailyChallenge = true, epochDay = 20000L)
        prefs.recordGameAnswer(isCorrect = true, isDailyChallenge = false, epochDay = 20000L)
        val midStats = prefs.preferencesFlow.first()
        assertEquals(2, midStats.gameCurrentStreak)
        assertEquals(2, midStats.gameBestScore)
        assertEquals(20000L, midStats.gameDailyCompletedEpochDay)
        assertTrue(midStats.gameDailyWon)

        prefs.recordGameAnswer(isCorrect = false, isDailyChallenge = false, epochDay = 20000L)
        val afterMiss = prefs.preferencesFlow.first()
        assertEquals(0, afterMiss.gameCurrentStreak)
        assertEquals(2, afterMiss.gameBestScore)
    }

    @Test
    fun `ereyle halxidhaale evaluation clue masking and dictionary validation work`() = runBlocking {
        repository.ensureSeeded()

        // Duplicate-letter two-pass check: target = AABBE, guess = ABABA
        val eval = EreyLeGameEngine.evaluateGuess("ABABA", "AABBE")
        assertEquals(LetterMatchState.CORRECT, eval[0].state) // A == A
        assertEquals(LetterMatchState.PRESENT, eval[1].state) // B present at index 2/3
        assertEquals(LetterMatchState.PRESENT, eval[2].state) // A present at index 1
        assertEquals(LetterMatchState.CORRECT, eval[3].state) // B == B
        assertEquals(LetterMatchState.ABSENT, eval[4].state)  // extra A already used

        val keyStates = EreyLeGameEngine.computeKeyboardStates(listOf(eval))
        assertEquals(LetterMatchState.CORRECT, keyStates['A'])
        assertEquals(LetterMatchState.CORRECT, keyStates['B'])

        // Real 5-letter Somali word generation & daily determinism
        val day1A = repository.generateDailyEreyLeWord(epochDay = 20100L)
        val day1B = repository.generateDailyEreyLeWord(epochDay = 20100L)
        val day2 = repository.generateDailyEreyLeWord(epochDay = 20101L)
        assertNotNull(day1A)
        assertNotNull(day1B)
        assertNotNull(day2)
        assertEquals(5, day1A!!.normalizedWord.length)
        assertEquals(day1A.id, day1B!!.id)
        assertTrue("Expected daily EreyLe word to rotate on a new day", day1A.id != day2!!.id)

        // Dictionary guess validation
        assertTrue(repository.isValidSomaliWord("aabbe"))
        assertFalse(repository.isValidSomaliWord("zzzzz"))

        // Clue masking redacts the target word
        val clue = EreyLeGameEngine.buildHalxidhaaleClue(
            day1A.copy(definitionSo = "${day1A.word} waa erey tijaabo ah.")
        )
        assertFalse(clue.maskedDefinition.lowercase().contains(day1A.word.lowercase()))
        assertTrue(clue.maskedDefinition.contains("_____"))

        // Share text includes emoji row
        val share = EreyLeGameEngine.buildShareText(
            evaluatedGuesses = listOf(EreyLeGameEngine.evaluateGuess("aabbe", "aabbe")),
            won = true,
            isDaily = true,
            targetWord = "aabbe"
        )
        assertTrue(share.contains("🟩🟩🟩🟩🟩"))
        assertTrue(share.contains("EreyLe Halxidhaale"))

        // DataStore streak & daily progress persistence
        prefs.saveEreyLeDailyProgress(epochDay = 20100L, guesses = listOf("aabbe"), finished = false, won = false)
        val inProgress = prefs.preferencesFlow.first()
        assertEquals(listOf("aabbe"), inProgress.ereyleDailyGuesses)
        assertFalse(inProgress.ereyleDailyFinished)

        prefs.recordEreyLeResult(won = true, isDaily = true, epochDay = 20100L, guesses = listOf("aabbe", "nabad"))
        val afterWin = prefs.preferencesFlow.first()
        assertEquals(1, afterWin.ereyleCurrentStreak)
        assertEquals(1, afterWin.ereyleBestStreak)
        assertTrue(afterWin.ereyleDailyFinished)
        assertTrue(afterWin.ereyleDailyWon)
    }
}
