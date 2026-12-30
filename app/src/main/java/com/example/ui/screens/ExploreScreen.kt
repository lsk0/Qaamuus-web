package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.SeedingStatus
import com.example.data.local.WordEntity
import com.example.ui.components.AlphabetQuickStrip
import com.example.ui.components.DatabaseSeedingCard
import com.example.ui.components.EmptyQaamuusState
import com.example.ui.components.PartOfSpeechFilterRow
import com.example.ui.components.WordListCard
import com.example.ui.components.WordOfDayHeroCard
import com.example.ui.components.copyTextToClipboard
import java.text.NumberFormat
import java.util.Locale

@Composable
fun ExploreScreen(
    searchQuery: String,
    selectedPartOfSpeech: String,
    selectedLetter: String?,
    words: List<WordEntity>,
    filteredWordCount: Int,
    wordOfDay: WordEntity?,
    totalWordCount: Int,
    seedingStatus: SeedingStatus,
    fontScale: Float,
    focusSearchTrigger: Int,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmitted: () -> Unit,
    onSelectPartOfSpeech: (String) -> Unit,
    onSelectLetter: (String) -> Unit,
    onLoadMoreWords: () -> Unit,
    onOpenWord: (Long) -> Unit,
    onWordTap: (String) -> Unit,
    onToggleBookmark: (Long) -> Unit,
    onCycleWordOfDay: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val formattedCount = remember(totalWordCount) {
        NumberFormat.getIntegerInstance(Locale.US).format(totalWordCount)
    }
    val formattedFilteredCount = remember(filteredWordCount, words.size) {
        val displayCount = maxOf(filteredWordCount, words.size)
        NumberFormat.getIntegerInstance(Locale.US).format(displayCount)
    }
    val previewLogo = if (LocalInspectionMode.current) {
        painterResource(R.drawable.qaamuus_logo)
    } else {
        null
    }

    val shouldLoadMore by remember(words.size, filteredWordCount) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            words.isNotEmpty() &&
                words.size < filteredWordCount &&
                lastVisible >= listState.layoutInfo.totalItemsCount - 12
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            onLoadMoreWords()
        }
    }

    LaunchedEffect(searchQuery, selectedPartOfSpeech, selectedLetter) {
        if (listState.firstVisibleItemIndex > 0) {
            listState.scrollToItem(0)
        }
    }

    LaunchedEffect(focusSearchTrigger) {
        if (focusSearchTrigger > 0) {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.size(44.dp)
                        ) {
                            AsyncImage(
                                model = R.drawable.qaamuus_logo,
                                contentDescription = "Astaanta Qaamuus",
                                placeholder = previewLogo,
                                error = previewLogo,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Qaamuus",
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Af-Soomaali • Offline Dictionary",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (seedingStatus.isSeeding && totalWordCount == 0) {
                                "Diyaarin…"
                            } else {
                                "$formattedCount erey"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            text = "Raadi erey, macne, ama tusaale…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Raadi",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Nadiifi raadinta",
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            onSearchSubmitted()
                            keyboardController?.hide()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                PartOfSpeechFilterRow(
                    selected = selectedPartOfSpeech,
                    onSelect = onSelectPartOfSpeech
                )

                Spacer(modifier = Modifier.height(8.dp))

                AlphabetQuickStrip(
                    selectedLetter = selectedLetter,
                    onSelectLetter = onSelectLetter
                )
            }
        }

        if (seedingStatus.isSeeding || totalWordCount == 0) {
            item(key = "seeding_progress") {
                DatabaseSeedingCard(seedingStatus = seedingStatus)
            }
        }

        if (searchQuery.isBlank() && selectedLetter == null && wordOfDay != null) {
            item(key = "wotd_hero") {
                WordOfDayHeroCard(
                    word = wordOfDay,
                    fontScale = fontScale,
                    onOpenWord = { onOpenWord(wordOfDay.id) },
                    onToggleBookmark = { onToggleBookmark(wordOfDay.id) },
                    onCopyWordAndDef = {
                        val payload = "${wordOfDay.word} (${wordOfDay.posCode.ifBlank { wordOfDay.partOfSpeech }}) ${wordOfDay.phonetic}\n${wordOfDay.definitionSo}"
                        copyTextToClipboard(context, wordOfDay.word, payload)
                        onShowMessage("Ereyga iyo macnaha waa la koobiyeeyay")
                    },
                    onCycleNext = onCycleWordOfDay,
                    onWordTap = onWordTap
                )
            }
        }

        if (!seedingStatus.isSeeding || words.isNotEmpty()) {
            item(key = "results_count") {
                val label = when {
                    searchQuery.isNotBlank() -> "Natiijooyinka \"$searchQuery\" ($formattedFilteredCount)"
                    selectedLetter != null -> "Xarafka \"$selectedLetter\" ($formattedFilteredCount)"
                    else -> "Ereyada Qaamuuska ($formattedFilteredCount)"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("results_count_label")
                    )
                    if (words.size < filteredWordCount) {
                        Text(
                            text = "${words.size} / $formattedFilteredCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        }

        if (words.isEmpty() && !seedingStatus.isSeeding && totalWordCount > 0) {
            item(key = "empty_results") {
                EmptyQaamuusState(
                    title = "Erey lama helin",
                    subtitle = "Isku day inaad raadiso erey kale ama nadiifi shaandhada xarfaha."
                )
            }
        } else {
            items(words, key = { it.id }) { word ->
                WordListCard(
                    word = word,
                    fontScale = fontScale,
                    onClick = { onOpenWord(word.id) },
                    onToggleBookmark = { onToggleBookmark(word.id) },
                    onCopy = {
                        val payload = "${word.word}: ${word.definitionSo}"
                        copyTextToClipboard(context, word.word, payload)
                        onShowMessage("La koobiyeeyay: ${word.word}")
                    },
                    onWordTap = onWordTap
                )
            }

            if (words.size < filteredWordCount) {
                item(key = "load_more_footer") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onLoadMoreWords,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("load_more_words_button")
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "  Soo rar 100 kale (${words.size} / $formattedFilteredCount)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }
}
