package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.QaamuusApplication
import com.example.widget.QaamuusGlanceWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WordOfDayActionReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_TOGGLE_BOOKMARK = "com.example.action.WOTD_TOGGLE_BOOKMARK"
        const val ACTION_NEXT_WORD = "com.example.action.WOTD_NEXT_WORD"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val app = context.applicationContext as QaamuusApplication
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (intent.action) {
                    ACTION_TOGGLE_BOOKMARK -> {
                        val wordId = intent.getLongExtra(WordOfDayNotifier.EXTRA_WORD_ID, -1L)
                        if (wordId > 0L) {
                            app.repository.toggleBookmark(wordId)
                            val updatedWord = app.repository.getWordById(wordId)
                            if (updatedWord != null) {
                                WordOfDayNotifier.showWordOfDayNotification(context, updatedWord)
                            }
                            QaamuusGlanceWidget.updateAllWidgets(context)
                        }
                    }
                    ACTION_NEXT_WORD -> {
                        val nextWord = app.repository.getOrPickWordOfDay(forceNext = true)
                        if (nextWord != null) {
                            WordOfDayNotifier.showWordOfDayNotification(context, nextWord)
                            QaamuusGlanceWidget.updateAllWidgets(context)
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
