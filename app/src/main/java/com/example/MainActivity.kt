package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notifications.WordOfDayNotifier
import com.example.ui.QaamuusViewModel
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.CiyaarScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WordDetailScreen
import com.example.ui.theme.QaamuusTheme

enum class QaamuusTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    EXPLORE("explore", "Raadi", Icons.Rounded.Search, Icons.Outlined.Search),
    BOOKMARKS("bookmarks", "Kaydka", Icons.Rounded.Bookmark, Icons.Outlined.BookmarkBorder),
    HISTORY("history", "Taariikh", Icons.Rounded.History, Icons.Outlined.History),
    SETTINGS("settings", "Dejinta", Icons.Rounded.Settings, Icons.Outlined.Settings),
    CIYAAR("ciyaar", "Ciyaar", Icons.Rounded.Extension, Icons.Outlined.Extension)
}

class MainActivity : ComponentActivity() {

    private val viewModel: QaamuusViewModel by viewModels {
        val app = application as QaamuusApplication
        QaamuusViewModel.Factory(
            appContext = app,
            repository = app.repository,
            preferencesRepository = app.preferencesRepository
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleLaunchIntent(intent)

        setContent {
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()

            QaamuusTheme(themeMode = preferences.themeMode) {
                QaamuusAppRoot(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return
        val wordId = intent.getLongExtra(WordOfDayNotifier.EXTRA_WORD_ID, -1L)
        val focusSearch = intent.getBooleanExtra(WordOfDayNotifier.EXTRA_FOCUS_SEARCH, false)

        if (wordId > 0L) {
            viewModel.openWord(wordId)
            intent.removeExtra(WordOfDayNotifier.EXTRA_WORD_ID)
        } else if (focusSearch) {
            viewModel.closeAllWordDetails()
            viewModel.triggerSearchFocus()
            intent.removeExtra(WordOfDayNotifier.EXTRA_FOCUS_SEARCH)
        }
    }
}

@Composable
fun QaamuusAppRoot(viewModel: QaamuusViewModel) {
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedPos by viewModel.selectedPartOfSpeech.collectAsStateWithLifecycle()
    val selectedLetter by viewModel.selectedLetter.collectAsStateWithLifecycle()
    val words by viewModel.dictionaryWords.collectAsStateWithLifecycle()
    val filteredWordCount by viewModel.filteredWordCount.collectAsStateWithLifecycle()
    val wordOfDay by viewModel.wordOfDay.collectAsStateWithLifecycle()
    val totalWordCount by viewModel.totalWordCount.collectAsStateWithLifecycle()
    val selectedWord by viewModel.selectedWord.collectAsStateWithLifecycle()
    val wordBackStack by viewModel.wordBackStack.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val wordHistory by viewModel.wordHistory.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val seedingStatus by viewModel.seedingStatus.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val focusSearchTrigger by viewModel.focusSearchTrigger.collectAsStateWithLifecycle()
    val selectedGameType by viewModel.selectedGameType.collectAsStateWithLifecycle()
    val ereyLeUiState by viewModel.ereyLeUiState.collectAsStateWithLifecycle()
    val wordGameUiState by viewModel.wordGameUiState.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(QaamuusTab.EXPLORE) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(focusSearchTrigger) {
        if (focusSearchTrigger > 0) {
            currentTab = QaamuusTab.EXPLORE
        }
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

    val handleWordTap: (String) -> Unit = { term ->
        viewModel.openWordByTextOrSearch(term) {
            currentTab = QaamuusTab.EXPLORE
        }
    }

    val activeDetail = selectedWord
    if (activeDetail != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            WordDetailScreen(
                word = activeDetail,
                fontScale = preferences.readingFontScale,
                stackDepth = wordBackStack.size,
                onBack = { viewModel.popWordDetail() },
                onToggleBookmark = { viewModel.toggleBookmark(it) },
                onWordTap = handleWordTap,
                onSubmitSuggestion = viewModel::submitWordSuggestion,
                onShowMessage = { viewModel.notifyMessage(it) }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            )
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        QaamuusTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        QaamuusTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    AnimatedContent(
                        targetState = currentTab,
                        label = "tab_transition",
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) { tab ->
                        when (tab) {
                            QaamuusTab.EXPLORE -> {
                                ExploreScreen(
                                    searchQuery = searchQuery,
                                    selectedPartOfSpeech = selectedPos,
                                    selectedLetter = selectedLetter,
                                    words = words,
                                    filteredWordCount = filteredWordCount,
                                    wordOfDay = wordOfDay,
                                    totalWordCount = totalWordCount,
                                    seedingStatus = seedingStatus,
                                    fontScale = preferences.readingFontScale,
                                    focusSearchTrigger = focusSearchTrigger,
                                    onSearchQueryChange = viewModel::onSearchQueryChange,
                                    onSearchSubmitted = viewModel::onSearchSubmitted,
                                    onSelectPartOfSpeech = viewModel::onSelectPartOfSpeech,
                                    onSelectLetter = viewModel::onSelectLetter,
                                    onLoadMoreWords = viewModel::loadMoreWords,
                                    onOpenWord = { viewModel.openWord(it) },
                                    onWordTap = handleWordTap,
                                    onToggleBookmark = { viewModel.toggleBookmark(it) },
                                    onCycleWordOfDay = { viewModel.refreshWordOfDay(forceNext = true) },
                                    onShowMessage = { viewModel.notifyMessage(it) }
                                )
                            }

                            QaamuusTab.BOOKMARKS -> {
                                BookmarksScreen(
                                    bookmarks = bookmarks,
                                    fontScale = preferences.readingFontScale,
                                    onOpenWord = { viewModel.openWord(it) },
                                    onWordTap = handleWordTap,
                                    onToggleBookmark = { viewModel.toggleBookmark(it) },
                                    onShowMessage = { viewModel.notifyMessage(it) }
                                )
                            }

                            QaamuusTab.HISTORY -> {
                                HistoryScreen(
                                    wordHistory = wordHistory,
                                    searchHistory = searchHistory,
                                    onOpenWord = { viewModel.openWord(it) },
                                    onRunSearchQuery = { query ->
                                        viewModel.onSearchQueryChange(query)
                                        currentTab = QaamuusTab.EXPLORE
                                    },
                                    onDeleteWordHistory = { viewModel.deleteWordHistory(it) },
                                    onDeleteSearchHistory = { viewModel.deleteSearchHistory(it) },
                                    onClearAllHistory = { viewModel.clearAllHistory() }
                                )
                            }

                            QaamuusTab.SETTINGS -> {
                                SettingsScreen(
                                    preferences = preferences,
                                    totalWordCount = totalWordCount,
                                    isImporting = isImporting,
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onSetReadingFontScale = viewModel::setReadingFontScale,
                                    onToggleDailyNotification = viewModel::setDailyNotificationEnabled,
                                    onSendTestNotification = viewModel::sendWordOfDayNotificationNow,
                                    onSubmitSuggestion = viewModel::submitWordSuggestion,
                                    onDeleteSuggestion = viewModel::deleteSuggestion,
                                    onClearSuggestions = viewModel::clearSuggestions,
                                    onImportDictionaryUri = viewModel::importDictionaryUri,
                                    onShowMessage = { viewModel.notifyMessage(it) }
                                )
                            }

                            QaamuusTab.CIYAAR -> {
                                CiyaarScreen(
                                    selectedGameType = selectedGameType,
                                    onSelectGameType = viewModel::selectCiyaarGame,
                                    ereyLeState = ereyLeUiState,
                                    gameUiState = wordGameUiState,
                                    preferences = preferences,
                                    totalWordCount = totalWordCount,
                                    fontScale = preferences.readingFontScale,
                                    onSelectMode = viewModel::selectGameMode,
                                    onSubmitAnswer = viewModel::submitGameAnswer,
                                    onNextPractice = viewModel::loadNextPracticeQuestion,
                                    onSelectEreyLeMode = viewModel::selectEreyLeMode,
                                    onEreyLeLetterPress = viewModel::onEreyLeLetterPress,
                                    onEreyLeBackspace = viewModel::onEreyLeBackspace,
                                    onEreyLeSubmit = viewModel::onEreyLeSubmit,
                                    onToggleEreyLeClue = viewModel::toggleEreyLeClue,
                                    onNextPracticeEreyLe = viewModel::loadNextPracticeEreyLe,
                                    onOpenWord = { viewModel.openWord(it) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
