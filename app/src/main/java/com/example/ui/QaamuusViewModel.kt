package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.EreyLeGameEngine
import com.example.data.EreyLeTile
import com.example.data.QaamuusRepository
import com.example.data.SeedingStatus
import com.example.data.WordGameQuestion
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.WordEntity
import com.example.data.local.WordHistoryEntity
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.notifications.WordOfDayNotifier
import com.example.notifications.WordOfDayScheduler
import com.example.widget.QaamuusGlanceWidget
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

enum class CiyaarGameType {
    EREYLE,
    QEEXIDDA
}

enum class WordGameMode {
    DAILY,
    PRACTICE
}

data class WordGameUiState(
    val mode: WordGameMode = WordGameMode.DAILY,
    val question: WordGameQuestion? = null,
    val selectedOptionIndex: Int? = null,
    val isLoading: Boolean = true
)

data class EreyLeUiState(
    val mode: WordGameMode = WordGameMode.DAILY,
    val targetWord: WordEntity? = null,
    val epochDay: Long = 0L,
    val evaluatedGuesses: List<List<EreyLeTile>> = emptyList(),
    val submittedGuessWords: List<String> = emptyList(),
    val currentInput: String = "",
    val finished: Boolean = false,
    val won: Boolean = false,
    val showClue: Boolean = false,
    val feedbackMessage: String? = null,
    val isLoading: Boolean = true
)

private data class QueryParams(
    val query: String,
    val pos: String,
    val letter: String?,
    val limit: Int
)

@OptIn(ExperimentalCoroutinesApi::class)
class QaamuusViewModel(
    private val appContext: Context,
    private val repository: QaamuusRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedPartOfSpeech = MutableStateFlow("Dhammaan")
    val selectedPartOfSpeech: StateFlow<String> = _selectedPartOfSpeech.asStateFlow()

    private val _selectedLetter = MutableStateFlow<String?>(null)
    val selectedLetter: StateFlow<String?> = _selectedLetter.asStateFlow()

    private val _browseLimit = MutableStateFlow(QaamuusRepository.DEFAULT_PAGE_SIZE)

    private val _wordBackStack = MutableStateFlow<List<Long>>(emptyList())
    val wordBackStack: StateFlow<List<Long>> = _wordBackStack.asStateFlow()

    private val _wordOfDay = MutableStateFlow<WordEntity?>(null)
    val wordOfDay: StateFlow<WordEntity?> = _wordOfDay.asStateFlow()

    private val _selectedGameType = MutableStateFlow(CiyaarGameType.EREYLE)
    val selectedGameType: StateFlow<CiyaarGameType> = _selectedGameType.asStateFlow()

    private val _wordGameUiState = MutableStateFlow(WordGameUiState())
    val wordGameUiState: StateFlow<WordGameUiState> = _wordGameUiState.asStateFlow()

    private val _ereyLeUiState = MutableStateFlow(EreyLeUiState())
    val ereyLeUiState: StateFlow<EreyLeUiState> = _ereyLeUiState.asStateFlow()

    private val _focusSearchTrigger = MutableStateFlow(0)
    val focusSearchTrigger: StateFlow<Int> = _focusSearchTrigger.asStateFlow()

    private val _uiMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val uiMessages = _uiMessages.asSharedFlow()

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    val seedingStatus: StateFlow<SeedingStatus> = repository.seedingStatus

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    val totalWordCount: StateFlow<Int> = repository.observeWordCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val filteredWordCount: StateFlow<Int> = combine(
        _searchQuery,
        _selectedPartOfSpeech,
        _selectedLetter
    ) { query, pos, letter ->
        Triple(query, pos, letter)
    }.flatMapLatest { (query, pos, letter) ->
        repository.countOrBrowseWords(query = query, partOfSpeech = pos, letterFilter = letter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val dictionaryWords: StateFlow<List<WordEntity>> = combine(
        _searchQuery,
        _selectedPartOfSpeech,
        _selectedLetter,
        _browseLimit
    ) { query, pos, letter, limit ->
        QueryParams(query, pos, letter, limit)
    }.flatMapLatest { params ->
        repository.searchOrBrowse(
            query = params.query,
            partOfSpeech = params.pos,
            letterFilter = params.letter,
            limit = params.limit
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedWord: StateFlow<WordEntity?> = _wordBackStack
        .map { it.lastOrNull() }
        .flatMapLatest { wordId ->
            if (wordId == null || wordId <= 0L) flowOf(null) else repository.observeWordById(wordId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val bookmarks: StateFlow<List<WordEntity>> = repository.observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val wordHistory: StateFlow<List<WordHistoryEntity>> = repository.observeWordHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val searchHistory: StateFlow<List<SearchHistoryEntity>> = repository.observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            refreshWordOfDay(forceNext = false)
            loadGameQuestion(WordGameMode.DAILY)
            loadEreyLe(WordGameMode.DAILY)
        }

        viewModelScope.launch {
            seedingStatus.collect { status ->
                if (!status.isSeeding && status.loadedCount > 0) {
                    if (_wordOfDay.value == null) {
                        refreshWordOfDay(forceNext = false)
                    }
                    if (_wordGameUiState.value.question == null) {
                        loadGameQuestion(_wordGameUiState.value.mode)
                    }
                    if (_ereyLeUiState.value.targetWord == null) {
                        loadEreyLe(_ereyLeUiState.value.mode)
                    }
                }
            }
        }

        viewModelScope.launch {
            bookmarks.collect {
                val current = _wordOfDay.value ?: return@collect
                val updated = repository.getWordById(current.id)
                if (updated != null && updated != current) {
                    _wordOfDay.value = updated
                }
            }
        }
    }

    fun refreshWordOfDay(forceNext: Boolean = false) {
        viewModelScope.launch {
            val wotd = repository.getOrPickWordOfDay(forceNext = forceNext)
            _wordOfDay.value = wotd
            QaamuusGlanceWidget.updateAllWidgets(appContext)
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _browseLimit.value = QaamuusRepository.DEFAULT_PAGE_SIZE
        _searchQuery.value = newQuery
    }

    fun onSearchSubmitted() {
        val current = _searchQuery.value.trim()
        if (current.length >= 2) {
            viewModelScope.launch {
                repository.recordSearchQuery(current)
            }
        }
    }

    fun onSelectPartOfSpeech(pos: String) {
        _browseLimit.value = QaamuusRepository.DEFAULT_PAGE_SIZE
        _selectedPartOfSpeech.value = pos
    }

    fun onSelectLetter(letter: String?) {
        _browseLimit.value = QaamuusRepository.DEFAULT_PAGE_SIZE
        _selectedLetter.value = if (_selectedLetter.value == letter) null else letter
    }

    fun loadMoreWords() {
        val currentCount = dictionaryWords.value.size
        val total = filteredWordCount.value
        if (currentCount < total && _browseLimit.value <= currentCount + QaamuusRepository.DEFAULT_PAGE_SIZE) {
            _browseLimit.value += QaamuusRepository.DEFAULT_PAGE_SIZE
        }
    }

    fun selectCiyaarGame(gameType: CiyaarGameType) {
        _selectedGameType.value = gameType
    }

    // ---- Definition Match (Qeexidda) ----
    fun selectGameMode(mode: WordGameMode) {
        if (_wordGameUiState.value.mode == mode && _wordGameUiState.value.question != null) return
        loadGameQuestion(mode)
    }

    fun loadNextPracticeQuestion() {
        loadGameQuestion(WordGameMode.PRACTICE)
    }

    private fun loadGameQuestion(mode: WordGameMode) {
        viewModelScope.launch {
            _wordGameUiState.value = _wordGameUiState.value.copy(
                mode = mode,
                isLoading = true,
                selectedOptionIndex = null
            )
            val question = when (mode) {
                WordGameMode.DAILY -> repository.generateDailyGameQuestion()
                WordGameMode.PRACTICE -> repository.generatePracticeGameQuestion()
            }
            val prefsSnap = preferencesRepository.getSnapshot()
            val alreadyDoneDaily = mode == WordGameMode.DAILY &&
                question != null &&
                prefsSnap.gameDailyCompletedEpochDay == question.epochDay
            val preSelectedIdx = if (alreadyDoneDaily) {
                question.options.indexOfFirst { it.isCorrect }.takeIf { it >= 0 }
            } else {
                null
            }
            _wordGameUiState.value = WordGameUiState(
                mode = mode,
                question = question,
                selectedOptionIndex = preSelectedIdx,
                isLoading = false
            )
        }
    }

    fun submitGameAnswer(optionIndex: Int) {
        val state = _wordGameUiState.value
        val question = state.question ?: return
        if (state.selectedOptionIndex != null) return
        val chosen = question.options.getOrNull(optionIndex) ?: return

        _wordGameUiState.value = state.copy(selectedOptionIndex = optionIndex)
        viewModelScope.launch {
            preferencesRepository.recordGameAnswer(
                isCorrect = chosen.isCorrect,
                isDailyChallenge = question.isDailyChallenge,
                epochDay = question.epochDay
            )
        }
    }

    // ---- EreyLe Halxidhaale (Somali Wordle) ----
    fun selectEreyLeMode(mode: WordGameMode) {
        if (_ereyLeUiState.value.mode == mode && _ereyLeUiState.value.targetWord != null) return
        loadEreyLe(mode)
    }

    fun loadNextPracticeEreyLe() {
        loadEreyLe(WordGameMode.PRACTICE)
    }

    private fun loadEreyLe(mode: WordGameMode) {
        viewModelScope.launch {
            _ereyLeUiState.value = _ereyLeUiState.value.copy(
                mode = mode,
                isLoading = true,
                feedbackMessage = null
            )
            val todayEpoch = System.currentTimeMillis() / 86_400_000L
            val target = when (mode) {
                WordGameMode.DAILY -> repository.generateDailyEreyLeWord(todayEpoch)
                WordGameMode.PRACTICE -> repository.generatePracticeEreyLeWord()
            }
            if (target == null) {
                _ereyLeUiState.value = EreyLeUiState(mode = mode, isLoading = false)
                return@launch
            }
            val prefsSnap = preferencesRepository.getSnapshot()
            val savedGuesses = if (mode == WordGameMode.DAILY && prefsSnap.ereyleDailyEpochDay == todayEpoch) {
                prefsSnap.ereyleDailyGuesses
            } else {
                emptyList()
            }
            val evaluated = savedGuesses.map { guess ->
                EreyLeGameEngine.evaluateGuess(guess, target.normalizedWord)
            }
            val won = mode == WordGameMode.DAILY &&
                prefsSnap.ereyleDailyEpochDay == todayEpoch &&
                prefsSnap.ereyleDailyWon
            val finished = mode == WordGameMode.DAILY &&
                prefsSnap.ereyleDailyEpochDay == todayEpoch &&
                prefsSnap.ereyleDailyFinished

            _ereyLeUiState.value = EreyLeUiState(
                mode = mode,
                targetWord = target,
                epochDay = todayEpoch,
                evaluatedGuesses = evaluated,
                submittedGuessWords = savedGuesses,
                currentInput = "",
                finished = finished,
                won = won,
                showClue = false,
                feedbackMessage = null,
                isLoading = false
            )
        }
    }

    fun onEreyLeLetterPress(letter: Char) {
        val state = _ereyLeUiState.value
        if (state.finished || state.isLoading || state.targetWord == null) return
        if (state.currentInput.length >= EreyLeGameEngine.WORD_LENGTH) return
        _ereyLeUiState.value = state.copy(
            currentInput = state.currentInput + letter.uppercaseChar(),
            feedbackMessage = null
        )
    }

    fun onEreyLeBackspace() {
        val state = _ereyLeUiState.value
        if (state.finished || state.currentInput.isEmpty()) return
        _ereyLeUiState.value = state.copy(
            currentInput = state.currentInput.dropLast(1),
            feedbackMessage = null
        )
    }

    fun toggleEreyLeClue() {
        val state = _ereyLeUiState.value
        _ereyLeUiState.value = state.copy(showClue = !state.showClue)
    }

    fun onEreyLeSubmit() {
        val state = _ereyLeUiState.value
        val target = state.targetWord ?: return
        if (state.finished || state.isLoading) return

        val rawGuess = state.currentInput.trim().lowercase(Locale.ROOT)
        if (rawGuess.length < EreyLeGameEngine.WORD_LENGTH) {
            _ereyLeUiState.value = state.copy(
                feedbackMessage = "Fadlan geli ${EreyLeGameEngine.WORD_LENGTH} xaraf"
            )
            return
        }

        viewModelScope.launch {
            val isValid = rawGuess == target.normalizedWord || repository.isValidSomaliWord(rawGuess)
            if (!isValid) {
                _ereyLeUiState.value = _ereyLeUiState.value.copy(
                    feedbackMessage = "Ereygan \"$rawGuess\" kuma jiro Qaamuuska"
                )
                return@launch
            }

            val latest = _ereyLeUiState.value
            val evaluatedRow = EreyLeGameEngine.evaluateGuess(rawGuess, target.normalizedWord)
            val updatedEvaluated = latest.evaluatedGuesses + listOf(evaluatedRow)
            val updatedWords = latest.submittedGuessWords + rawGuess
            val won = rawGuess == target.normalizedWord
            val finished = won || updatedWords.size >= EreyLeGameEngine.MAX_ATTEMPTS
            val isDaily = latest.mode == WordGameMode.DAILY

            _ereyLeUiState.value = latest.copy(
                evaluatedGuesses = updatedEvaluated,
                submittedGuessWords = updatedWords,
                currentInput = "",
                finished = finished,
                won = won,
                feedbackMessage = when {
                    won -> "Hambalyo! Waad heshay halxidhaalaha!"
                    finished -> "Isku daygu waa dhammaaday — ereygu wuxuu ahaa ${target.word.uppercase(Locale.ROOT)}"
                    else -> null
                }
            )

            if (finished) {
                preferencesRepository.recordEreyLeResult(
                    won = won,
                    isDaily = isDaily,
                    epochDay = latest.epochDay,
                    guesses = updatedWords
                )
            } else if (isDaily) {
                preferencesRepository.saveEreyLeDailyProgress(
                    epochDay = latest.epochDay,
                    guesses = updatedWords,
                    finished = false,
                    won = false
                )
            }
        }
    }

    fun triggerSearchFocus() {
        _focusSearchTrigger.value += 1
    }

    fun openWord(wordId: Long) {
        if (wordId <= 0L) return
        val currentStack = _wordBackStack.value
        if (currentStack.lastOrNull() != wordId) {
            _wordBackStack.value = currentStack + wordId
        }
        viewModelScope.launch {
            val word = repository.getWordById(wordId) ?: return@launch
            repository.recordWordViewed(word)
            val currentQuery = _searchQuery.value.trim()
            if (currentQuery.length >= 2) {
                repository.recordSearchQuery(currentQuery)
            }
        }
    }

    fun openWordByTextOrSearch(rawTerm: String, onFallbackSearch: () -> Unit = {}) {
        val clean = QaamuusRepository.stripWordPunctuation(rawTerm)
        if (clean.isBlank()) return
        viewModelScope.launch {
            val found = repository.findWordByText(clean)
            if (found != null) {
                openWord(found.id)
            } else {
                _wordBackStack.value = emptyList()
                _browseLimit.value = QaamuusRepository.DEFAULT_PAGE_SIZE
                _searchQuery.value = clean
                _selectedLetter.value = null
                _selectedPartOfSpeech.value = "Dhammaan"
                repository.recordSearchQuery(clean)
                onFallbackSearch()
                emitMessage("Lama helin \"$clean\" toos ah — waa la raadinayaa")
            }
        }
    }

    fun popWordDetail() {
        val current = _wordBackStack.value
        if (current.isNotEmpty()) {
            _wordBackStack.value = current.dropLast(1)
        }
    }

    fun closeAllWordDetails() {
        _wordBackStack.value = emptyList()
    }

    fun toggleBookmark(wordId: Long) {
        viewModelScope.launch {
            val saved = repository.toggleBookmark(wordId)
            if (_wordOfDay.value?.id == wordId) {
                _wordOfDay.value = repository.getWordById(wordId)
            }
            QaamuusGlanceWidget.updateAllWidgets(appContext)
            emitMessage(if (saved) "Ereyga waxaa lagu daray Kaydka" else "Ereyga waa laga saaray Kaydka")
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setReadingFontScale(scale: Float) {
        viewModelScope.launch {
            preferencesRepository.setReadingFontScale(scale)
        }
    }

    fun setDailyNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setDailyNotificationEnabled(enabled)
            if (enabled) {
                WordOfDayScheduler.scheduleDaily(appContext)
                emitMessage("Ogeysiiska maalinlaha ah ee Ereyga Maanta waa la daaray")
            } else {
                WordOfDayScheduler.cancelDaily(appContext)
                emitMessage("Ogeysiiska maalinlaha ah waa la damiyay")
            }
        }
    }

    fun sendWordOfDayNotificationNow() {
        viewModelScope.launch {
            val word = _wordOfDay.value ?: repository.getOrPickWordOfDay()
            if (word == null) {
                emitMessage("Erey lama helin")
                return@launch
            }
            val posted = WordOfDayNotifier.showWordOfDayNotification(appContext, word)
            if (posted) {
                emitMessage("Ogeysiis is-dhexgal ah waa la diray: ${word.word}")
            } else {
                emitMessage("Fadlan ogolow ogeysiisyada si aad u hesho Ereyga Maanta")
            }
        }
    }

    fun submitWordSuggestion(word: String, type: String, details: String) {
        if (word.isBlank() || details.isBlank()) {
            emitMessage("Fadlan buuxi ereyga iyo faahfaahinta")
            return
        }
        viewModelScope.launch {
            preferencesRepository.addSuggestion(word = word, type = type, details = details)
            emitMessage("Talo-soojeedintaada waxaa lagu kaydiyay liiska offline-ka")
        }
    }

    fun deleteSuggestion(id: Long) {
        viewModelScope.launch {
            preferencesRepository.deleteSuggestion(id)
        }
    }

    fun clearSuggestions() {
        viewModelScope.launch {
            preferencesRepository.clearSuggestions()
            emitMessage("Liiska talo-soojeedinta waa la nadiifiyay")
        }
    }

    fun deleteWordHistory(wordId: Long) {
        viewModelScope.launch {
            repository.deleteWordHistory(wordId)
        }
    }

    fun deleteSearchHistory(id: Long) {
        viewModelScope.launch {
            repository.deleteSearchHistory(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearWordHistory()
            repository.clearSearchHistory()
            emitMessage("Taariikhda oo dhan waa la tirtiray")
        }
    }

    fun importDictionaryUri(uri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            val result = repository.importFromUri(uri)
            _isImporting.value = false
            if (result.errorMessage != null) {
                emitMessage(result.errorMessage)
            } else {
                refreshWordOfDay(forceNext = false)
                emitMessage("Waxaa lagu daray ${result.importedCount} erey oo cusub!")
            }
        }
    }

    fun notifyMessage(message: String) {
        emitMessage(message)
    }

    private fun emitMessage(message: String) {
        _uiMessages.tryEmit(message)
    }

    class Factory(
        private val appContext: Context,
        private val repository: QaamuusRepository,
        private val preferencesRepository: UserPreferencesRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return QaamuusViewModel(
                appContext = appContext,
                repository = repository,
                preferencesRepository = preferencesRepository
            ) as T
        }
    }
}
