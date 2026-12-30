package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.UserPreferences
import com.example.ui.CiyaarGameType
import com.example.ui.EreyLeUiState
import com.example.ui.WordGameMode
import com.example.ui.WordGameUiState
import java.text.NumberFormat
import java.util.Locale

@Composable
fun CiyaarScreen(
    selectedGameType: CiyaarGameType,
    onSelectGameType: (CiyaarGameType) -> Unit,
    ereyLeState: EreyLeUiState,
    gameUiState: WordGameUiState,
    preferences: UserPreferences,
    totalWordCount: Int,
    fontScale: Float,
    onSelectMode: (WordGameMode) -> Unit,
    onSubmitAnswer: (Int) -> Unit,
    onNextPractice: () -> Unit,
    onSelectEreyLeMode: (WordGameMode) -> Unit,
    onEreyLeLetterPress: (Char) -> Unit,
    onEreyLeBackspace: () -> Unit,
    onEreyLeSubmit: () -> Unit,
    onToggleEreyLeClue: () -> Unit,
    onNextPracticeEreyLe: () -> Unit,
    onOpenWord: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val formattedCount = remember(totalWordCount) {
        NumberFormat.getIntegerInstance(Locale.US).format(totalWordCount)
    }
    val accuracyPercent = remember(preferences.gameTotalPlayed, preferences.gameTotalCorrect) {
        if (preferences.gameTotalPlayed == 0) 0
        else ((preferences.gameTotalCorrect * 100f) / preferences.gameTotalPlayed).toInt()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "ciyaar_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                ) {
                    Text(
                        text = "Ciyaar",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (selectedGameType == CiyaarGameType.EREYLE) {
                            "EreyLe Halxidhaale • Wordle Af-Soomaali"
                        } else {
                            "Qeexidda saxda ah • Offline Quiz"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "$formattedCount erey",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        item(key = "ciyaar_game_selector") {
            val games = listOf(
                CiyaarGameType.EREYLE to "EreyLe",
                CiyaarGameType.QEEXIDDA to "Qeexidda"
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                games.forEachIndexed { index, (gameType, label) ->
                    SegmentedButton(
                        selected = selectedGameType == gameType,
                        onClick = { onSelectGameType(gameType) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = games.size),
                        modifier = Modifier.testTag("game_tab_${gameType.name.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (selectedGameType == CiyaarGameType.EREYLE) {
            item(key = "ereyle_section") {
                EreyLeGameSection(
                    state = ereyLeState,
                    preferences = preferences,
                    fontScale = fontScale,
                    onSelectMode = onSelectEreyLeMode,
                    onLetterPress = onEreyLeLetterPress,
                    onBackspace = onEreyLeBackspace,
                    onSubmit = onEreyLeSubmit,
                    onToggleClue = onToggleEreyLeClue,
                    onNextPractice = onNextPracticeEreyLe,
                    onOpenWord = onOpenWord
                )
            }
        } else {
            item(key = "ciyaar_stats") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GameStatTile(
                        label = "Taxane",
                        value = "${preferences.gameCurrentStreak}",
                        icon = Icons.Rounded.LocalFireDepartment,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("game_streak_stat")
                    )
                    GameStatTile(
                        label = "Rikoorka",
                        value = "${preferences.gameBestScore}",
                        icon = Icons.Rounded.EmojiEvents,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("game_best_stat")
                    )
                    GameStatTile(
                        label = "Saxnaan",
                        value = if (preferences.gameTotalPlayed == 0) "—" else "$accuracyPercent%",
                        icon = Icons.Rounded.Verified,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("game_accuracy_stat")
                    )
                }
            }

            item(key = "ciyaar_mode_switcher") {
                val modes = listOf(
                    WordGameMode.DAILY to "Tartanka Maanta",
                    WordGameMode.PRACTICE to "Tababar Joogto ah"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = gameUiState.mode == mode,
                            onClick = { onSelectMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                            modifier = Modifier.testTag("game_mode_${mode.name.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (gameUiState.isLoading || gameUiState.question == null) {
                item(key = "ciyaar_loading") {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Waxaa la diyaarinayaa su'aasha Qaamuus…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val question = gameUiState.question
                val selectedIdx = gameUiState.selectedOptionIndex
                val answered = selectedIdx != null
                val target = question.targetWord
                val isDailyAlreadyDone = question.isDailyChallenge &&
                    preferences.gameDailyCompletedEpochDay == question.epochDay

                item(key = "ciyaar_prompt_card") {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("game_question_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = if (question.isDailyChallenge) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = if (question.isDailyChallenge) "EREYGA MAANTA" else "SU'AAL CUSUB",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (question.isDailyChallenge) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = target.posCode.ifBlank { target.partOfSpeech },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = target.word,
                                style = MaterialTheme.typography.displayMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Text(
                                text = target.phonetic,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )

                            Text(
                                text = "Dooro qeexidda saxda ah ee ereygan:",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item(key = "ciyaar_options") {
                    val baseOptionStyle = MaterialTheme.typography.bodyMedium
                    val labels = listOf("A", "B", "C", "D")
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        question.options.forEachIndexed { index, option ->
                            val isChosen = selectedIdx == index
                            val isCorrectOption = option.isCorrect
                            val containerColor = when {
                                !answered -> MaterialTheme.colorScheme.surfaceContainerLow
                                isCorrectOption -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                isChosen && !isCorrectOption -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
                                else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
                            }
                            val borderColor = when {
                                !answered -> MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                isCorrectOption -> MaterialTheme.colorScheme.secondary
                                isChosen && !isCorrectOption -> MaterialTheme.colorScheme.error
                                else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            }

                            Surface(
                                onClick = { onSubmitAnswer(index) },
                                enabled = !answered,
                                shape = RoundedCornerShape(18.dp),
                                color = containerColor,
                                border = BorderStroke(1.5.dp, borderColor),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("game_option_$index")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = when {
                                            answered && isCorrectOption -> MaterialTheme.colorScheme.secondary
                                            answered && isChosen && !isCorrectOption -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                            Text(
                                                text = labels.getOrElse(index) { "${index + 1}" },
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = when {
                                                    answered && isCorrectOption -> MaterialTheme.colorScheme.onSecondary
                                                    answered && isChosen && !isCorrectOption -> MaterialTheme.colorScheme.onError
                                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }

                                    Text(
                                        text = option.definitionText,
                                        style = baseOptionStyle.copy(
                                            fontSize = (baseOptionStyle.fontSize.value * fontScale).sp,
                                            lineHeight = (baseOptionStyle.lineHeight.value * fontScale).sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (answered && isCorrectOption) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = "Sax",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else if (answered && isChosen && !isCorrectOption) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Khalad",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "ciyaar_result_actions") {
                    AnimatedVisibility(visible = answered) {
                        val userGotCorrect = selectedIdx != null &&
                            (question.options.getOrNull(selectedIdx)?.isCorrect == true ||
                                (isDailyAlreadyDone && preferences.gameDailyWon))

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (userGotCorrect) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (userGotCorrect) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = when {
                                        isDailyAlreadyDone && question.isDailyChallenge ->
                                            if (preferences.gameDailyWon) "Tartanka Maanta waad ku guuleysatay!"
                                            else "Tartanka Maanta waa la dhammeeyay — isku day berri!"
                                        userGotCorrect -> "Sax! Taxanahaagu waa ${preferences.gameCurrentStreak}"
                                        else -> "Khalad — eeg qeexidda saxda ah ee kor ku calaamadsan."
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { onOpenWord(target.id) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("game_open_word_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoStories,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Fur Ereyga",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            if (question.isDailyChallenge) {
                                                onSelectMode(WordGameMode.PRACTICE)
                                            } else {
                                                onNextPractice()
                                            }
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("game_next_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (question.isDailyChallenge) "Tababar" else "Su'aal Kale",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
internal fun GameStatTile(
    label: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
