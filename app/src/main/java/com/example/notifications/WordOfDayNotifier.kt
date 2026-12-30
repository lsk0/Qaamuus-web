package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.WordEntity

object WordOfDayNotifier {

    const val CHANNEL_ID = "qaamuus_wotd_channel"
    const val NOTIFICATION_ID = 2026
    const val EXTRA_WORD_ID = "extra_word_id"
    const val EXTRA_FOCUS_SEARCH = "extra_focus_search"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = context.getString(R.string.notification_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showWordOfDayNotification(context: Context, word: WordEntity): Boolean {
        ensureChannel(context)
        if (!hasNotificationPermission(context)) return false

        val openWordIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_WORD_ID, word.id)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            1001,
            openWordIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bookmarkIntent = Intent(context, WordOfDayActionReceiver::class.java).apply {
            action = WordOfDayActionReceiver.ACTION_TOGGLE_BOOKMARK
            putExtra(EXTRA_WORD_ID, word.id)
        }
        val bookmarkPendingIntent = PendingIntent.getBroadcast(
            context,
            1003,
            bookmarkIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val nextWordIntent = Intent(context, WordOfDayActionReceiver::class.java).apply {
            action = WordOfDayActionReceiver.ACTION_NEXT_WORD
        }
        val nextWordPendingIntent = PendingIntent.getBroadcast(
            context,
            1004,
            nextWordIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val shareBody = buildString {
            append("${word.word} (${word.posCode.ifBlank { word.partOfSpeech }}) ${word.phonetic}\n")
            append(word.definitionSo)
        }
        val shareIntent = Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "Ereyga Maanta: ${word.word}")
                putExtra(Intent.EXTRA_TEXT, shareBody)
            },
            "La wadaag ereyga"
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val sharePendingIntent = PendingIntent.getActivity(
            context,
            1005,
            shareIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bigBody = buildString {
            append("${word.posCode.ifBlank { word.partOfSpeech }}  ${word.phonetic}\n")
            append(word.definitionSo)
            if (word.definitionEn.isNotBlank()) {
                append("\n\nMacnaha Ingiriisiga: ${word.definitionEn}")
            }
            if (word.exampleSo.isNotBlank()) {
                append("\n\nTusaale: \"${word.exampleSo}\"")
            }
        }

        val bookmarkActionTitle = if (word.isBookmarked) "Kaydsan ✓" else "Kaydi"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_sort_alphabetically)
            .setContentTitle("Ereyga Maanta · ${word.word}")
            .setContentText("${word.posCode.ifBlank { word.partOfSpeech }} — ${word.definitionSo}")
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigBody))
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(false)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, bookmarkActionTitle, bookmarkPendingIntent)
            .addAction(0, "Erey Kale", nextWordPendingIntent)
            .addAction(0, "La Wadaag", sharePendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        return true
    }
}
