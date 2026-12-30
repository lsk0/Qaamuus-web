package com.example.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.MainActivity
import com.example.QaamuusApplication
import com.example.data.local.WordEntity
import com.example.notifications.WordOfDayNotifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val KEY_WORD_ID = ActionParameters.Key<Long>("widget_word_id")

class QaamuusGlanceWidget : GlanceAppWidget() {

    companion object {
        suspend fun updateAllWidgets(context: Context) {
            val manager = GlanceAppWidgetManager(context.applicationContext)
            val ids = manager.getGlanceIds(QaamuusGlanceWidget::class.java)
            ids.forEach { id ->
                QaamuusGlanceWidget().update(context.applicationContext, id)
            }
        }
    }

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val word = withContext(Dispatchers.IO) {
            val app = context.applicationContext as QaamuusApplication
            app.repository.getOrPickWordOfDay()
        }

        provideContent {
            WidgetContent(context = context, word = word)
        }
    }

    @Composable
    private fun WidgetContent(context: Context, word: WordEntity?) {
        val bgDark = ColorProvider(Color(0xFF141A22))
        val surfaceDark = ColorProvider(Color(0xFF1E2733))
        val goldAccent = ColorProvider(Color(0xFFE8A838))
        val tealAccent = ColorProvider(Color(0xFF4ECDC4))
        val textPrimary = ColorProvider(Color(0xFFF5F2EB))
        val textSecondary = ColorProvider(Color(0xFFA7B3C2))
        val buttonBg = ColorProvider(Color(0xFF273242))

        val searchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(WordOfDayNotifier.EXTRA_FOCUS_SEARCH, true)
        }

        val openWordIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (word != null) putExtra(WordOfDayNotifier.EXTRA_WORD_ID, word.id)
        }

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(bgDark)
                .cornerRadius(20.dp)
                .padding(14.dp)
        ) {
            // Quick-access search bar
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(surfaceDark)
                    .cornerRadius(12.dp)
                    .clickable(actionStartActivity(searchIntent))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "QAAMUUS",
                    style = TextStyle(
                        color = goldAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                Text(
                    text = "Raadi erey Af-Soomaali…",
                    style = TextStyle(
                        color = textSecondary,
                        fontSize = 12.sp
                    ),
                    maxLines = 1
                )
            }

            Spacer(modifier = GlanceModifier.height(10.dp))

            if (word != null) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .clickable(actionStartActivity(openWordIntent))
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "EREYGA MAANTA",
                            style = TextStyle(
                                color = tealAccent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Text(
                            text = "${word.partOfSpeech} • ${word.phonetic}",
                            style = TextStyle(
                                color = textSecondary,
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.height(4.dp))

                    Text(
                        text = word.word,
                        style = TextStyle(
                            color = textPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )

                    Spacer(modifier = GlanceModifier.height(3.dp))

                    Text(
                        text = word.definitionSo,
                        style = TextStyle(
                            color = textSecondary,
                            fontSize = 12.sp
                        ),
                        maxLines = 2
                    )
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(buttonBg)
                            .cornerRadius(10.dp)
                            .clickable(
                                actionRunCallback<ToggleWidgetBookmarkAction>(
                                    actionParametersOf(KEY_WORD_ID to word.id)
                                )
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (word.isBookmarked) "★ Kaydsan" else "☆ Kaydi",
                            style = TextStyle(
                                color = if (word.isBookmarked) goldAccent else textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(8.dp))

                    Box(
                        modifier = GlanceModifier
                            .background(buttonBg)
                            .cornerRadius(10.dp)
                            .clickable(actionRunCallback<NextWidgetWordAction>())
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "↻ Erey Kale",
                            style = TextStyle(
                                color = textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }
            } else {
                Text(
                    text = "Fur Qaamuus si aad u bilowdo",
                    style = TextStyle(color = textSecondary, fontSize = 13.sp)
                )
            }
        }
    }
}

class ToggleWidgetBookmarkAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val wordId = parameters[KEY_WORD_ID] ?: return
        val app = context.applicationContext as QaamuusApplication
        app.repository.toggleBookmark(wordId)
        QaamuusGlanceWidget().update(context, glanceId)
    }
}

class NextWidgetWordAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val app = context.applicationContext as QaamuusApplication
        app.repository.getOrPickWordOfDay(forceNext = true)
        QaamuusGlanceWidget().update(context, glanceId)
    }
}

class QaamuusGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QaamuusGlanceWidget()
}
