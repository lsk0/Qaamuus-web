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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.local.WordEntity
import com.example.ui.components.EmptyQaamuusState
import com.example.ui.components.WordListCard
import com.example.ui.components.copyTextToClipboard

@Composable
fun BookmarksScreen(
    bookmarks: List<WordEntity>,
    fontScale: Float,
    onOpenWord: (Long) -> Unit,
    onWordTap: (String) -> Unit,
    onToggleBookmark: (Long) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "bookmarks_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Kaydkaaga",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Ereyada aad calaamadaysatay • Saved Words",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "${bookmarks.size} kaydsan",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }

        if (bookmarks.isEmpty()) {
            item(key = "empty_bookmarks") {
                EmptyQaamuusState(
                    title = "Weli erey ma aadan kaydin",
                    subtitle = "Taabo calaamadda kaydinta (☆) ee erey kasta si aad hadhow si degdeg ah ugu soo noqoto."
                )
            }
        } else {
            items(bookmarks, key = { it.id }) { word ->
                WordListCard(
                    word = word,
                    fontScale = fontScale,
                    onClick = { onOpenWord(word.id) },
                    onToggleBookmark = { onToggleBookmark(word.id) },
                    onCopy = {
                        copyTextToClipboard(context, word.word, "${word.word}: ${word.definitionSo}")
                        onShowMessage("La koobiyeeyay: ${word.word}")
                    },
                    onWordTap = onWordTap
                )
            }
        }
    }
}
