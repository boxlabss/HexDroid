/*
* HexDroidIRC - An IRC Client for Android
* Copyright (C) 2026 boxlabs
*
* This program is free software: you can redistribute it and/or modify
* it under the terms of the GNU General Public License as published by
* the Free Software Foundation, either version 3 of the License, or
* (at your option) any later version.
*
* This program is distributed in the hope that it will be useful,
* but WITHOUT ANY WARRANTY; without even the implied warranty of
* MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
* GNU General Public License for more details.
*
* You should have received a copy of the GNU General Public License
* along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package com.boxlabs.hexdroid.ui

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.boxlabs.hexdroid.R
import com.boxlabs.hexdroid.data.ChannelDirectoryStore
import com.boxlabs.hexdroid.data.ChannelPick
import com.boxlabs.hexdroid.data.DirectoryState
import com.boxlabs.hexdroid.data.NetworkProfile
import java.util.Locale

/**
 * Data class for supported languages.
 * [code] is the BCP-47 tag (e.g. "en", "es").
 * [nativeName] is shown to users in their own language so they can always find it.
 */
data class SupportedLanguage(
    val code: String,
    val nativeName: String,
)

/** All languages that have a values-xx/strings.xml translation. */
val SUPPORTED_LANGUAGES = listOf(
    SupportedLanguage("en", "English"),
    SupportedLanguage("de", "Deutsch"),
    SupportedLanguage("es", "Español"),
    SupportedLanguage("fr", "Français"),
    SupportedLanguage("hu", "Magyar"),
    SupportedLanguage("it", "Italiano"),
    SupportedLanguage("nl", "Nederlands"),
    SupportedLanguage("pl", "Polski"),
    SupportedLanguage("pt", "Português"),
    SupportedLanguage("ru", "Русский"),
    SupportedLanguage("tr", "Türkçe"),
    SupportedLanguage("uk", "Українська"),
    SupportedLanguage("ar", "العربية"),
    SupportedLanguage("ja", "日本語"),
    SupportedLanguage("ko", "한국어"),
    SupportedLanguage("zh", "中文"),
)

/** Regex that matches valid IRC nicknames (RFC 2812 plus common extensions). */
private val NICK_REGEX = Regex("^[A-Za-z_\\\\\\[\\]{}^`|][A-Za-z0-9_\\\\\\[\\]{}^`|\\-]{0,15}$")

/**
 * First-run setup: language and nickname, then topics and suggested channels from netsplit.de.
 * Shown before the intro tour. Skipping the topics leaves the default profiles as they are.
 */
@Composable
fun WelcomeScreen(
    networks: List<NetworkProfile>,
    onContinue: (languageCode: String, nick: String, picks: List<ChannelPick>) -> Unit,
) {
    val context = LocalContext.current

    val deviceLang = remember {
        val tag = Locale.getDefault().language
        SUPPORTED_LANGUAGES.firstOrNull { it.code == tag }?.code ?: "en"
    }

    var step by rememberSaveable { mutableStateOf(SetupStep.LANGUAGE) }
    var selectedLang by rememberSaveable { mutableStateOf(deviceLang) }
    var nick by rememberSaveable { mutableStateOf("") }
    var nickError by rememberSaveable { mutableStateOf<String?>(null) }
    var topics by rememberSaveable { mutableStateOf(listOf<String>()) }
    var picked by rememberSaveable { mutableStateOf(listOf<String>()) }
    var showContent by remember { mutableStateOf(false) }

    val dirState by ChannelDirectoryStore.state.collectAsState()
    val dir = (dirState as? DirectoryState.Ready)?.directory
    val picks = dir?.picksFor(topics, picked).orEmpty()

    LaunchedEffect(Unit) { showContent = true }
    LaunchedEffect(step) {
        if (step != SetupStep.LANGUAGE) ChannelDirectoryStore.request(context)
    }
    BackHandler(enabled = step != SetupStep.LANGUAGE) {
        step = if (step == SetupStep.CHANNELS) SetupStep.TOPICS else SetupStep.LANGUAGE
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .imePadding()
    ) {
        AnimatedVisibility(
            visible = showContent,
            enter = fadeIn() + slideInVertically { it / 4 }
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (step == SetupStep.LANGUAGE) {
                    LanguageAndNickPage(
                        selectedLang = selectedLang,
                        onSelectLang = { selectedLang = it },
                        nick = nick,
                        onNickChange = { nick = it; nickError = null },
                        nickError = nickError,
                        onContinue = {
                            val trimmed = nick.trim()
                            nickError = when {
                                trimmed.isEmpty() -> context.getString(R.string.welcome_nick_error_empty)
                                trimmed.length > 16 -> context.getString(R.string.welcome_nick_error_long)
                                !NICK_REGEX.matches(trimmed) -> context.getString(R.string.welcome_nick_error_invalid)
                                else -> null
                            }
                            if (nickError == null) {
                                nick = trimmed
                                step = SetupStep.TOPICS
                                applyLocale(context, selectedLang)
                            }
                        },
                    )
                } else {
                    val stepNumber = if (step == SetupStep.TOPICS) 2 else 3
                    SuggestionsPages(
                        step = step,
                        state = dirState,
                        topics = topics,
                        picked = picked,
                        onToggleTopic = { topics = topics.toggled(it) },
                        onTogglePick = { picked = picked.toggled(it) },
                        onRetry = { ChannelDirectoryStore.request(context) },
                        stepLabel = stringResource(R.string.setup_step, stepNumber, SETUP_STEPS),
                        networks = networks,
                    ) {
                        TextButton(
                            onClick = {
                                step = if (step == SetupStep.CHANNELS) SetupStep.TOPICS else SetupStep.LANGUAGE
                            },
                            modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                        ) { Text(stringResource(R.string.back)) }
                        Spacer(Modifier.weight(1f))
                        if (step == SetupStep.TOPICS) {
                            TextButton(
                                onClick = { onContinue(selectedLang, nick, emptyList()) },
                                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                            ) { Text(stringResource(R.string.skip)) }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { step = SetupStep.CHANNELS },
                                enabled = dir != null && topics.isNotEmpty(),
                                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                            ) { Text(stringResource(R.string.next)) }
                        } else {
                            Button(
                                onClick = { onContinue(selectedLang, nick, picks) },
                                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                            ) {
                                Text(
                                    if (picks.isEmpty()) stringResource(R.string.setup_finish)
                                    else stringResource(R.string.setup_finish_count, picks.size)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private const val SETUP_STEPS = 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColumnScope.LanguageAndNickPage(
    selectedLang: String,
    onSelectLang: (String) -> Unit,
    nick: String,
    onNickChange: (String) -> Unit,
    nickError: String?,
    onContinue: () -> Unit,
) {
    val selectedName = remember(selectedLang) {
        SUPPORTED_LANGUAGES.firstOrNull { it.code == selectedLang }?.nativeName ?: "English"
    }
    var langMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(48.dp))

        Text(
            text = stringResource(R.string.welcome_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.welcome_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.setup_step, 1, SETUP_STEPS),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(32.dp))

        Text(
            text = stringResource(R.string.welcome_language_label),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        ExposedDropdownMenuBox(
            expanded = langMenu,
            onExpandedChange = { langMenu = !langMenu },
        ) {
            OutlinedTextField(
                value = selectedName,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = langMenu) },
                modifier = Modifier
                    .fillMaxWidth()
                    .tvInitialFocus()
                    .focusHighlight(RoundedCornerShape(4.dp))
                    .dpadActivate { langMenu = !langMenu }
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
            )
            ExposedDropdownMenu(
                expanded = langMenu,
                onDismissRequest = { langMenu = false },
            ) {
                SUPPORTED_LANGUAGES.forEach { lang ->
                    DropdownMenuItem(
                        text = { Text(lang.nativeName) },
                        trailingIcon = {
                            if (lang.code == selectedLang) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        },
                        onClick = {
                            onSelectLang(lang.code)
                            langMenu = false
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.welcome_nick_label),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = nick,
            onValueChange = { v -> onNickChange(v.trim().take(16)) },
            modifier = Modifier
                .fillMaxWidth()
                .focusHighlight(RoundedCornerShape(4.dp)),
            singleLine = true,
            placeholder = { Text(stringResource(R.string.welcome_nick_hint)) },
            supportingText = {
                if (nickError != null) {
                    Text(nickError, color = MaterialTheme.colorScheme.error)
                } else {
                    Text(stringResource(R.string.welcome_nick_helper))
                }
            },
            isError = nickError != null,
        )

        Spacer(Modifier.height(24.dp))
    }

    // Outside the scroll, so it is on screen from the moment the page opens whatever the window height.
    Button(
        onClick = onContinue,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .height(52.dp)
            .focusHighlight(),
        shape = RoundedCornerShape(14.dp)
    ) {
        Text(
            stringResource(R.string.welcome_continue),
            style = MaterialTheme.typography.titleMedium
        )
    }
}

/**
 * Apply the selected locale using the per-app language API (Android 13+) or the
 * AppCompat fallback for older versions.
 */
fun applyLocale(context: Context, langCode: String) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val localeManager = context.getSystemService(LocaleManager::class.java)
        localeManager?.applicationLocales = LocaleList.forLanguageTags(langCode)
    } else {
        val appLocale = LocaleListCompat.forLanguageTags(langCode)
        AppCompatDelegate.setApplicationLocales(appLocale)
    }
}
