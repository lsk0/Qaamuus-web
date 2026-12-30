package com.example.ui.screens

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.preferences.ThemeMode
import com.example.data.preferences.UserPreferences
import com.example.notifications.WordOfDayNotifier
import com.example.ui.components.SuggestWordSheet
import com.example.ui.components.copyTextToClipboard
import com.example.widget.QaamuusGlanceWidgetReceiver
import kotlin.math.abs

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    totalWordCount: Int,
    isImporting: Boolean,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetReadingFontScale: (Float) -> Unit,
    onToggleDailyNotification: (Boolean) -> Unit,
    onSendTestNotification: () -> Unit,
    onSubmitSuggestion: (word: String, type: String, details: String) -> Unit,
    onDeleteSuggestion: (Long) -> Unit,
    onClearSuggestions: () -> Unit,
    onImportDictionaryUri: (android.net.Uri) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showFormatGuide by remember { mutableStateOf(false) }
    var showSuggestSheet by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleDailyNotification(true)
            onSendTestNotification()
        } else {
            onShowMessage("Ogolaanshaha ogeysiisyada lama siin")
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportDictionaryUri(uri)
        }
    }

    if (showSuggestSheet) {
        SuggestWordSheet(
            initialWord = "",
            initialType = "Talo / Erey Cusub",
            onDismiss = { showSuggestSheet = false },
            onSaveOffline = onSubmitSuggestion
        )
    }

    if (showFormatGuide) {
        val sampleJson = """
            [
              {
                "word": "Bishaaro",
                "phonetic": "/bi.shaa.ro/",
                "partOfSpeech": "Magac",
                "definitionSo": "War farxad leh oo qof loo keeno.",
                "definitionEn": "Good news, glad tidings.",
                "exampleSo": "Bishaaro wanaagsan baan kuu sidaa.",
                "synonyms": "War fiican, Raynrayn"
              }
            ]
        """.trimIndent()

        AlertDialog(
            onDismissRequest = { showFormatGuide = false },
            title = { Text("Qaabka Xogta Qaamuus") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Waxaad soo dejin kartaa fayl JSON ah ama CSV (word, definitionSo, partOfSpeech, definitionEn, exampleSo, synonyms):",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = sampleJson,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        copyTextToClipboard(context, "Qaamuus JSON Template", sampleJson)
                        onShowMessage("Tusaalaha JSON waa la koobiyeeyay")
                        showFormatGuide = false
                    }
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Koobiyee JSON")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFormatGuide = false }) {
                    Text("Xir")
                }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_header") {
            Column {
                Text(
                    text = "Dejinta",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Habka akhriska, muuqaalka, ogeysiisyada, iyo xogta Qaamuus",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Reading Mode & Font Size Card
        item(key = "reading_font_scale_card") {
            SettingsCard(
                title = "Cabbirka Farta (Habka Akhriska)",
                icon = Icons.Rounded.FormatSize
            ) {
                Text(
                    text = "Dooro cabbirka farta ee qeexidda iyo maahmaahyada adiga oo ku raaxaysanaya akhris mugdi ah oo offline ah.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))

                val presets = listOf(
                    0.88f to "Yar",
                    1.0f to "Dhexdhexaad",
                    1.22f to "Weyn"
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    presets.forEachIndexed { index, (scale, label) ->
                        val isSelected = abs(preferences.readingFontScale - scale) < 0.06f
                        SegmentedButton(
                            selected = isSelected,
                            onClick = { onSetReadingFontScale(scale) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = presets.size),
                            modifier = Modifier.testTag("font_preset_$label")
                        ) {
                            Text(label)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Slider(
                    value = preferences.readingFontScale,
                    onValueChange = onSetReadingFontScale,
                    valueRange = 0.85f..1.35f,
                    modifier = Modifier.testTag("font_scale_slider")
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val sampleStyle = MaterialTheme.typography.bodyMedium
                    Text(
                        text = "Tusaale akhris: Aqoon la’aani waa iftiin la’aan — erey kasta waad taaban kartaa.",
                        style = sampleStyle.copy(
                            fontSize = (sampleStyle.fontSize.value * preferences.readingFontScale).sp,
                            lineHeight = (sampleStyle.lineHeight.value * preferences.readingFontScale).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Theme Card
        item(key = "theme_card") {
            SettingsCard(
                title = "Muuqaalka & Habka Mugdiga",
                icon = Icons.Rounded.DarkMode
            ) {
                Text(
                    text = "Habka mugdiga (Dark Mode) waa habka aasaasiga ah ee loogu talagalay indho-raaxo iyo akhris dheer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        ThemeMode.DARK to "Mugdi",
                        ThemeMode.SYSTEM to "Nidaamka",
                        ThemeMode.LIGHT to "Iftiin"
                    )
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = preferences.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = modes.size)
                        ) {
                            Text(label)
                        }
                    }
                }
            }
        }

        // Suggest a Word / Correction Card
        item(key = "suggest_word_card") {
            SettingsCard(
                title = "Soo jeedi erey ama saxid",
                icon = Icons.Rounded.EditNote
            ) {
                Text(
                    text = "Ku biiri erey cusub, saxid, ama maahmaah. Waxaa lagu kaydin karaa offline ama si toos ah loogu diri karaa Email/Share.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = { showSuggestSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_suggest_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Soo Jeedi Erey / Saxid")
                }

                if (preferences.savedSuggestions.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Liiska Offline (${preferences.savedSuggestions.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(onClick = onClearSuggestions) {
                            Text("Nadiifi")
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        preferences.savedSuggestions.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${item.word} • ${item.type}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = item.details,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "Qaamuus (${item.type}): ${item.word}")
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "Qaamuus Af-Soomaali\nNooca: ${item.type}\nEreyga: ${item.word}\n\n${item.details}"
                                                )
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "Dir talo-soojeedinta"))
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Send,
                                            contentDescription = "Dir ${item.word}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteSuggestion(item.id) }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Tirtir ${item.word}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Interactive Notification Card
        item(key = "notification_card") {
            SettingsCard(
                title = "Ogeysiiska Ereyga Maanta",
                icon = Icons.Rounded.NotificationsActive
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Ogeysiis maalinle ah",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Waxaa ku jira badhamada Kaydi, Erey Kale, iyo La Wadaag",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = preferences.dailyNotificationEnabled,
                        onCheckedChange = { enable ->
                            if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !WordOfDayNotifier.hasNotificationPermission(context)
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onToggleDailyNotification(enable)
                            }
                        },
                        modifier = Modifier.testTag("notification_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !WordOfDayNotifier.hasNotificationPermission(context)
                        ) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onSendTestNotification()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_notification_button")
                ) {
                    Text("Dir Ogeysiiska Ereyga Maanta Hadda")
                }
            }
        }

        // Home Screen Widget Card
        item(key = "widget_card") {
            SettingsCard(
                title = "Widget-ka Shaashadda Hore",
                icon = Icons.Rounded.Widgets
            ) {
                Text(
                    text = "Helitaanka degdegga ah ee raadinta iyo Ereyga Maanta adiga oo ka jooga shaashadda hore ee taleefanka.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val appWidgetManager = AppWidgetManager.getInstance(context)
                            val provider = ComponentName(context, QaamuusGlanceWidgetReceiver::class.java)
                            if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                val callbackIntent = PendingIntent.getBroadcast(
                                    context,
                                    0,
                                    Intent(context, QaamuusGlanceWidgetReceiver::class.java),
                                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                )
                                appWidgetManager.requestPinAppWidget(provider, null, callbackIntent)
                            } else {
                                onShowMessage("Riix meel bannaan oo shaashadda hore ah si aad ugu darto Qaamuus Widget")
                            }
                        } else {
                            onShowMessage("Riix meel bannaan oo shaashadda hore ah si aad ugu darto Qaamuus Widget")
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_widget_button")
                ) {
                    Text("Ku Dar Widget Shaashadda Hore")
                }
            }
        }

        // Offline Data & Import Card
        item(key = "data_import_card") {
            SettingsCard(
                title = "Xogta Offline & Soo Dejin ($totalWordCount erey)",
                icon = Icons.Rounded.UploadFile
            ) {
                Text(
                    text = "Qaamuus wuxuu ku shaqeeyaa offline 100%. Waxaad ku dari kartaa xogtaada gaarka ah ee Qaamuus (fayl JSON ama CSV ah).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            openDocumentLauncher.launch(
                                arrayOf("application/json", "text/csv", "text/comma-separated-values", "text/plain", "*/*")
                            )
                        },
                        enabled = !isImporting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_data_button")
                    ) {
                        Text(if (isImporting) "Soo dejinaya…" else "Soo Deji Fayl")
                    }

                    OutlinedButton(
                        onClick = { showFormatGuide = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("format_guide_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Code,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Qaabka")
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}
