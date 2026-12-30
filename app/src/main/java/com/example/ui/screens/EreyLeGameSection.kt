package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EreyLeGameEngine
import com.example.data.LetterMatchState
import com.example.data.preferences.UserPreferences
import com.example.ui.EreyLeUiState
import com.example.ui.WordGameMode
import java.util.Locale

@Composable
fun EreyLeGameSection(
    state: EreyLeUiState,
    preferences: UserPreferences,
    fontScale: Float,
    onSelectMode: (WordGameMode) -> Unit,
    onLetterPress: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    onToggleClue: () -> Unit,
    onNextPractice: () -> Unit,
    onOpenWord: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val keyboardStates = remember(state.evaluatedGuesses) {
        EreyLeGameEngine.computeKeyboardStates(state.evaluatedGuesses)
    }
    val winRate = remember(preferences.ereyleTotalPlayed, preferences.ereyleTotalWon) {
        if (preferences.ereyleTotalPlayed == 0) 0
        else ((preferences.ereyleTotalWon * 100f) / preferences.ereyleTotalPlayed).toInt()
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Stats row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GameStatTile(
                label = "Taxane",
                value = "${preferences.ereyleCurrentStreak}",
                icon = Icons.Rounded.LocalFireDepartment,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ereyle_streak_stat")
            )
            GameStatTile(
                label = "Rikoorka",
                value = "${preferences.ereyleBestStreak}",
                icon = Icons.Rounded.EmojiEvents,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ereyle_best_stat")
            )
            GameStatTile(
                label = "Guul",
                value = if (preferences.ereyleTotalPlayed == 0) "—" else "$winRate%",
                icon = Icons.Rounded.Verified,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier
                    .weight(1f)
                    .testTag("ereyle_winrate_stat")
            )
        }

        // Daily / Practice Mode Selector
        val modes = listOf(
            WordGameMode.DAILY to "Maalinle",
            WordGameMode.PRACTICE to "Tababar"
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            modes.forEachIndexed { index, (mode, label) ->
                SegmentedButton(
                    selected = state.mode == mode,
                    onClick = { onSelectMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size),
                    modifier = Modifier.testTag("ereyle_mode_${mode.name.lowercase()}")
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

        if (state.isLoading || state.targetWord == null) {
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
                        text = "Waxaa la diyaarinayaa EreyLe Halxidhaale…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return@Column
        }

        val target = state.targetWord
        val clue = remember(target.id) { EreyLeGameEngine.buildHalxidhaaleClue(target) }

        // Title + Halxidhaale hint button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "EreyLe Halxidhaale",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Qiyaas erey 5 xaraf ah (6 isku day)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedButton(
                onClick = onToggleClue,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("ereyle_clue_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lightbulb,
                    contentDescription = "Tilmaan",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.showClue) "Qari" else "Tilmaan",
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        AnimatedVisibility(visible = state.showClue) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ereyle_clue_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "HALXIDHAALE • ${clue.partOfSpeech.uppercase(Locale.ROOT)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    val baseStyle = MaterialTheme.typography.bodyMedium
                    Text(
                        text = clue.maskedDefinition,
                        style = baseStyle.copy(
                            fontSize = (baseStyle.fontSize.value * fontScale).sp,
                            lineHeight = (baseStyle.lineHeight.value * fontScale).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Feedback banner
        AnimatedVisibility(visible = state.feedbackMessage != null && !state.finished) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ereyle_feedback_banner")
            ) {
                Text(
                    text = state.feedbackMessage.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }

        // 6x5 Wordle Board
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .align(Alignment.CenterHorizontally)
                .testTag("ereyle_board"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (rowIndex in 0 until EreyLeGameEngine.MAX_ATTEMPTS) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val evaluatedRow = state.evaluatedGuesses.getOrNull(rowIndex)
                    val isCurrentRow = rowIndex == state.evaluatedGuesses.size && !state.finished
                    for (colIndex in 0 until EreyLeGameEngine.WORD_LENGTH) {
                        val tile = evaluatedRow?.getOrNull(colIndex)
                        val activeChar = if (isCurrentRow) state.currentInput.getOrNull(colIndex) else null
                        val displayChar = tile?.letter ?: activeChar
                        val matchState = tile?.state ?: LetterMatchState.UNUSED

                        EreyLeBoardTile(
                            letter = displayChar,
                            state = matchState,
                            isCurrentFilled = activeChar != null,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Result card when finished
        AnimatedVisibility(visible = state.finished) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (state.won) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.38f)
                    }
                ),
                border = BorderStroke(
                    1.dp,
                    if (state.won) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ereyle_result_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (state.won) {
                            "Guul! \"${target.word.uppercase(Locale.ROOT)}\" (${state.evaluatedGuesses.size}/${EreyLeGameEngine.MAX_ATTEMPTS})"
                        } else {
                            "Ereygu wuxuu ahaa: ${target.word.uppercase(Locale.ROOT)}"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val baseDef = MaterialTheme.typography.bodySmall
                    Text(
                        text = target.definitionSo,
                        style = baseDef.copy(
                            fontSize = (baseDef.fontSize.value * fontScale).sp,
                            lineHeight = (baseDef.lineHeight.value * fontScale).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onOpenWord(target.id) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ereyle_open_word_button")
                        ) {
                            Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Fur Ereyga", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }

                        OutlinedButton(
                            onClick = {
                                val text = EreyLeGameEngine.buildShareText(
                                    evaluatedGuesses = state.evaluatedGuesses,
                                    won = state.won,
                                    isDaily = state.mode == WordGameMode.DAILY,
                                    targetWord = target.word
                                )
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "La wadaag EreyLe"))
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("ereyle_share_button")
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = "La wadaag", modifier = Modifier.size(16.dp))
                        }
                    }

                    Button(
                        onClick = {
                            if (state.mode == WordGameMode.DAILY) {
                                onSelectMode(WordGameMode.PRACTICE)
                            } else {
                                onNextPractice()
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ereyle_next_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.mode == WordGameMode.DAILY) "Tababar Halxidhaale Kale" else "Erey Kale",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // On-screen Somali Keyboard
        EreyLeKeyboard(
            keyStates = keyboardStates,
            enabled = !state.finished,
            onLetterPress = onLetterPress,
            onBackspace = onBackspace,
            onSubmit = onSubmit
        )

        // Legend
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = MaterialTheme.colorScheme.secondary, label = "Meel sax ah")
            LegendDot(color = MaterialTheme.colorScheme.primary, label = "Wuu ku jiraa")
            LegendDot(color = MaterialTheme.colorScheme.surfaceContainerHigh, label = "Kuma jiro")
        }
    }
}

@Composable
private fun EreyLeBoardTile(
    letter: Char?,
    state: LetterMatchState,
    isCurrentFilled: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = when (state) {
            LetterMatchState.CORRECT -> MaterialTheme.colorScheme.secondary
            LetterMatchState.PRESENT -> MaterialTheme.colorScheme.primary
            LetterMatchState.ABSENT -> MaterialTheme.colorScheme.surfaceContainerHigh
            LetterMatchState.UNUSED -> MaterialTheme.colorScheme.surfaceContainerLow
        },
        label = "tile_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            state == LetterMatchState.CORRECT -> MaterialTheme.colorScheme.secondary
            state == LetterMatchState.PRESENT -> MaterialTheme.colorScheme.primary
            state == LetterMatchState.ABSENT -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            isCurrentFilled -> MaterialTheme.colorScheme.onSurfaceVariant
            else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
        },
        label = "tile_border"
    )
    val textColor = when (state) {
        LetterMatchState.CORRECT -> MaterialTheme.colorScheme.onSecondary
        LetterMatchState.PRESENT -> MaterialTheme.colorScheme.onPrimary
        LetterMatchState.ABSENT -> MaterialTheme.colorScheme.onSurfaceVariant
        LetterMatchState.UNUSED -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = modifier.aspectRatio(1f),
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(if (isCurrentFilled && state == LetterMatchState.UNUSED) 2.dp else 1.2.dp, borderColor)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            if (letter != null) {
                Text(
                    text = letter.uppercaseChar().toString(),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun EreyLeKeyboard(
    keyStates: Map<Char, LetterMatchState>,
    enabled: Boolean,
    onLetterPress: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ereyle_keyboard"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EreyLeGameEngine.KEYBOARD_ROW_1.forEach { keyChar ->
                EreyLeKeyButton(
                    label = keyChar.toString(),
                    state = keyStates[keyChar] ?: LetterMatchState.UNUSED,
                    enabled = enabled,
                    onClick = { onLetterPress(keyChar) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("key_$keyChar")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EreyLeGameEngine.KEYBOARD_ROW_2.forEach { keyChar ->
                EreyLeKeyButton(
                    label = keyChar.toString(),
                    state = keyStates[keyChar] ?: LetterMatchState.UNUSED,
                    enabled = enabled,
                    onClick = { onLetterPress(keyChar) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("key_$keyChar")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                onClick = onSubmit,
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .weight(1.7f)
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .testTag("key_enter")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Dir",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            EreyLeGameEngine.KEYBOARD_ROW_3.forEach { keyChar ->
                EreyLeKeyButton(
                    label = keyChar.toString(),
                    state = keyStates[keyChar] ?: LetterMatchState.UNUSED,
                    enabled = enabled,
                    onClick = { onLetterPress(keyChar) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("key_$keyChar")
                )
            }

            Surface(
                onClick = onBackspace,
                enabled = enabled,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .weight(1.5f)
                    .minimumInteractiveComponentSize()
                    .height(48.dp)
                    .testTag("key_backspace")
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = "Tirtir",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EreyLeKeyButton(
    label: String,
    state: LetterMatchState,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when (state) {
        LetterMatchState.CORRECT -> MaterialTheme.colorScheme.secondary
        LetterMatchState.PRESENT -> MaterialTheme.colorScheme.primary
        LetterMatchState.ABSENT -> MaterialTheme.colorScheme.surfaceContainerLowest
        LetterMatchState.UNUSED -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fgColor = when (state) {
        LetterMatchState.CORRECT -> MaterialTheme.colorScheme.onSecondary
        LetterMatchState.PRESENT -> MaterialTheme.colorScheme.onPrimary
        LetterMatchState.ABSENT -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        LetterMatchState.UNUSED -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = if (state == LetterMatchState.ABSENT) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        } else {
            null
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = fgColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun LegendDot(
    color: androidx.compose.ui.graphics.Color,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Surface(
            color = color,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.size(12.dp)
        ) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}
