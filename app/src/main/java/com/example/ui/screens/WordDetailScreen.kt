package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SomaliEntryExtractor
import com.example.data.local.WordEntity
import com.example.ui.components.ClickableSomaliText
import com.example.ui.components.SuggestWordSheet
import com.example.ui.components.copyTextToClipboard

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WordDetailScreen(
    word: WordEntity,
    fontScale: Float,
    stackDepth: Int,
    onBack: () -> Unit,
    onToggleBookmark: (Long) -> Unit,
    onWordTap: (String) -> Unit,
    onSubmitSuggestion: (word: String, type: String, details: String) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val structured = remember(word) { SomaliEntryExtractor.extract(word) }
    var showSuggestSheet by remember { mutableStateOf(false) }
    var suggestInitialType by remember { mutableStateOf("Saxid") }
    var proverbsExpanded by remember(word.id) {
        mutableStateOf(structured.proverbsAndPoetry.isNotEmpty())
    }

    BackHandler(onBack = onBack)

    if (showSuggestSheet) {
        SuggestWordSheet(
            initialWord = word.word,
            initialType = suggestInitialType,
            onDismiss = { showSuggestSheet = false },
            onSaveOffline = onSubmitSuggestion
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = word.category,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (stackDepth > 1) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "#$stackDepth",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Dib u noqo"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            suggestInitialType = "Saxid"
                            showSuggestSheet = true
                        },
                        modifier = Modifier.testTag("detail_suggest_icon_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = "Soo jeedi erey ama saxid"
                        )
                    }
                    IconButton(
                        onClick = {
                            val shareBody = buildString {
                                append("${word.word} (${word.partOfSpeech}) ${word.phonetic}\n\n")
                                append("${word.definitionSo}\n")
                                if (word.definitionEn.isNotBlank()) append("English: ${word.definitionEn}\n")
                                if (word.exampleSo.isNotBlank()) append("\nTusaale: \"${word.exampleSo}\"")
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Qaamuus: ${word.word}")
                                putExtra(Intent.EXTRA_TEXT, shareBody)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "La wadaag ereyga"))
                        },
                        modifier = Modifier.testTag("detail_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "La wadaag ereyga"
                        )
                    }
                    IconButton(
                        onClick = { onToggleBookmark(word.id) },
                        modifier = Modifier.testTag("detail_bookmark_button")
                    ) {
                        Icon(
                            imageVector = if (word.isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (word.isBookmarked) "Ka saar kaydka" else "Kaydi ereyga",
                            tint = if (word.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "headword_block") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = word.posCode.ifBlank { word.partOfSpeech },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (word.senseNumber.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Macne #${word.senseNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        if (word.isCustom) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "La soo dejiyay",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = word.word,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = word.phonetic,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )

                    if (word.inflections.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Qaab-dhismeedka: ${word.inflections}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item(key = "copy_actions") {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            copyTextToClipboard(context, "Erey", word.word)
                            onShowMessage("Ereyga waa la koobiyeeyay: ${word.word}")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("copy_word_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Koobiyee Ereyga")
                    }

                    FilledTonalButton(
                        onClick = {
                            val defText = buildString {
                                append(word.definitionSo)
                                if (word.definitionEn.isNotBlank()) {
                                    append("\n(${word.definitionEn})")
                                }
                            }
                            copyTextToClipboard(context, "Macnaha", defText)
                            onShowMessage("Macnaha waa la koobiyeeyay")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("copy_definition_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Koobiyee Macnaha")
                    }

                    OutlinedButton(
                        onClick = {
                            val fullText = buildString {
                                append("${word.word} (${word.partOfSpeech}) ${word.phonetic}\n")
                                append(word.definitionSo)
                                if (word.definitionEn.isNotBlank()) append("\nEnglish: ${word.definitionEn}")
                                if (word.exampleSo.isNotBlank()) append("\nTusaale: ${word.exampleSo}")
                            }
                            copyTextToClipboard(context, word.word, fullText)
                            onShowMessage("Ereyga iyo faahfaahinta waa la koobiyeeyay")
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("copy_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Koobiyee Dhammaan")
                    }
                }
            }

            item(key = "somali_definition") {
                val baseBodyLarge = MaterialTheme.typography.bodyLarge
                val baseBodyMedium = MaterialTheme.typography.bodyMedium
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "QEEXIDDA AF-SOOMAALIGA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TouchApp,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Taabo erey kasta",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        ClickableSomaliText(
                            text = word.definitionSo,
                            style = baseBodyLarge.copy(
                                fontSize = (baseBodyLarge.fontSize.value * fontScale).sp,
                                lineHeight = (baseBodyLarge.lineHeight.value * fontScale).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            onWordTap = onWordTap
                        )

                        if (word.definitionEn.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "MACNAHA INGIRIISIGA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = word.definitionEn,
                                style = baseBodyMedium.copy(
                                    fontSize = (baseBodyMedium.fontSize.value * fontScale).sp,
                                    lineHeight = (baseBodyMedium.lineHeight.value * fontScale).sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Maahmaahyo & Suugaan (Proverbs, Poetry & Literary Examples)
            item(key = "maahmaahyo_suugaan") {
                val baseProverbStyle = MaterialTheme.typography.bodyLarge
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.testTag("proverbs_section_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { proverbsExpanded = !proverbsExpanded },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoStories,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "MAAHMAAHYO & SUUGAAN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Icon(
                                imageVector = if (proverbsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (proverbsExpanded) "Qari" else "Fidi",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        AnimatedVisibility(visible = proverbsExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (structured.proverbsAndPoetry.isNotEmpty()) {
                                    structured.proverbsAndPoetry.forEachIndexed { idx, line ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            ClickableSomaliText(
                                                text = "“$line”",
                                                style = baseProverbStyle.copy(
                                                    fontStyle = FontStyle.Italic,
                                                    fontSize = (baseProverbStyle.fontSize.value * fontScale).sp,
                                                    lineHeight = (baseProverbStyle.lineHeight.value * fontScale).sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                onWordTap = onWordTap,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = {
                                                    copyTextToClipboard(context, "Maahmaah / Tusaale", line)
                                                    onShowMessage("Waala koobiyeeyay")
                                                }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentCopy,
                                                    contentDescription = "Koobiyee sadar",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        if (idx < structured.proverbsAndPoetry.lastIndex) {
                                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                        }
                                    }
                                    if (word.exampleEn.isNotBlank()) {
                                        Text(
                                            text = word.exampleEn,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Weli maahmaah ama tix suugaaneed oo toos ah looguma xirin ereygan. Waad ku dari kartaa maahmaah la xiriirta.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            suggestInitialType = "Maahmaah"
                                            showSuggestSheet = true
                                        },
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Ku dar Maahmaah")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Synonyms, Antonyms & Dialect Notes
            val hasRelationsOrDialects = structured.synonyms.isNotEmpty() ||
                structured.seeAlso.isNotEmpty() ||
                structured.antonyms.isNotEmpty() ||
                structured.dialectNotes.isNotEmpty()

            if (hasRelationsOrDialects) {
                item(key = "synonyms_antonyms_dialects") {
                    val baseNoteStyle = MaterialTheme.typography.bodyMedium
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("relations_dialects_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "EREYO ISKU MACNE AH, LID AH & LAHJADO",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            if (structured.synonyms.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Isku macne ah",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        structured.synonyms.forEach { syn ->
                                            Surface(
                                                onClick = { onWordTap(syn) },
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text(
                                                    text = syn,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (structured.seeAlso.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Eeg sidoo kale (Asalka)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        structured.seeAlso.forEach { ref ->
                                            Surface(
                                                onClick = { onWordTap(ref) },
                                                shape = RoundedCornerShape(50),
                                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text(
                                                    text = ref,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (structured.antonyms.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Lid ah / Ka soo horjeeda",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    structured.antonyms.forEach { ant ->
                                        ClickableSomaliText(
                                            text = ant,
                                            style = baseNoteStyle.copy(
                                                fontSize = (baseNoteStyle.fontSize.value * fontScale).sp,
                                                lineHeight = (baseNoteStyle.lineHeight.value * fontScale).sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            onWordTap = onWordTap
                                        )
                                    }
                                }
                            }

                            if (structured.dialectNotes.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Lahjadaha & Deegaanka",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    structured.dialectNotes.forEach { dialect ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        text = dialect.regionLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                                ClickableSomaliText(
                                                    text = dialect.note,
                                                    style = baseNoteStyle.copy(
                                                        fontSize = (baseNoteStyle.fontSize.value * fontScale).sp,
                                                        lineHeight = (baseNoteStyle.lineHeight.value * fontScale).sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    onWordTap = onWordTap
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Suggest Word / Correction Card
            item(key = "suggest_correction_card") {
                OutlinedButton(
                    onClick = {
                        suggestInitialType = "Saxid"
                        showSuggestSheet = true
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("detail_suggest_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Soo jeedi erey ama saxid")
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
