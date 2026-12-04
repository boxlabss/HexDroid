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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.boxlabs.hexdroid.R
import kotlinx.coroutines.delay

/** The tabs of the channel tools sheet. */
internal enum class ChannelToolsTab { CHANNEL, MODES, PEOPLE }

/** The channel and what we may do in it, for [ChannelToolsSheet]. */
internal data class ChannelToolsInfo(
    val netName: String,
    val channel: String,
    val topic: String?,
    /** TOPICLEN from the server, or 0 when it gives none. */
    val topicLimit: Int,
    /** Mode letters, e.g. "+nt". */
    val modeLetters: String?,
    /** Modes with their parameters, e.g. "+ntl 50". */
    val modeDisplay: String?,
    val canTopic: Boolean,
    val canMode: Boolean,
    val canKick: Boolean,
    val canBan: Boolean,
    /** The server keeps draft/metadata-2 values for channels. */
    val metadataSupported: Boolean,
    /** The channel's metadata avatar (https only), and whether images may be loaded for it. */
    val avatarUrl: String?,
    val showImages: Boolean,
    val displayName: String?,
)

/**
 * Topic, channel profile, modes, and kick/ban for a channel we hold rank in. Commands go out
 * through [onSend]; metadata changes through [onSetMetadata] (a null value removes the key).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChannelToolsSheet(
    info: ChannelToolsInfo,
    startTab: ChannelToolsTab,
    initialNick: String,
    onSend: (String) -> Unit,
    onRefresh: () -> Unit,
    onSetMetadata: (key: String, value: String?) -> Unit,
    onOpenLists: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tabs = buildList {
        add(ChannelToolsTab.CHANNEL)
        if (info.canMode) add(ChannelToolsTab.MODES)
        if (info.canKick || info.canBan) add(ChannelToolsTab.PEOPLE)
    }
    var tab by remember(info.channel) { mutableStateOf(startTab.takeIf { it in tabs } ?: ChannelToolsTab.CHANNEL) }

    LaunchedEffect(info.channel) { onRefresh() }

    // Insets belong to the content, not the sheet, or the sheet bounces as the keyboard opens.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (info.showImages && info.avatarUrl != null) {
                ConversationAvatar(info.avatarUrl, size = 40.dp, keepSpace = false)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    info.channel,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                info.displayName?.takeIf { it.isNotBlank() && !it.equals(info.channel, ignoreCase = true) }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    listOfNotNull(info.netName, info.modeDisplay ?: info.modeLetters).joinToString("  ·  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRefresh, modifier = Modifier.focusHighlight(RoundedCornerShape(50))) {
                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.chan_tools_refresh))
            }
        }
        if (tabs.size > 1) {
            PrimaryTabRow(selectedTabIndex = tabs.indexOf(tab)) {
                tabs.forEach { t ->
                    Tab(
                        selected = t == tab,
                        onClick = { tab = t },
                        modifier = Modifier.focusHighlight(RoundedCornerShape(4.dp)),
                        text = {
                            Text(stringResource(when (t) {
                                ChannelToolsTab.CHANNEL -> R.string.chan_tools_tab_channel
                                ChannelToolsTab.MODES -> R.string.chan_tools_tab_modes
                                ChannelToolsTab.PEOPLE -> R.string.chan_tools_tab_people
                            }))
                        },
                    )
                }
            }
        } else {
            HorizontalDivider()
        }
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.8f)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (tab) {
                ChannelToolsTab.CHANNEL -> ChannelTab(info, onSend, onSetMetadata, onDismiss)
                ChannelToolsTab.MODES -> ModesTab(info, onSend)
                ChannelToolsTab.PEOPLE -> PeopleTab(info, initialNick, onSend, onOpenLists, onDismiss)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Topic and the channel's metadata profile. */
@Composable
private fun ChannelTab(
    info: ChannelToolsInfo,
    onSend: (String) -> Unit,
    onSetMetadata: (key: String, value: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val current = info.topic.orEmpty()
    var topic by remember(info.channel, current) { mutableStateOf(current) }
    val trimmed = topic.trim()
    val changed = trimmed != current.trim()
    val clearing = trimmed.isEmpty() && current.isNotBlank()
    val tooLong = info.topicLimit in 1 until trimmed.length

    SectionTitle(stringResource(R.string.chat_topic_panel))
    OutlinedTextField(
        value = topic,
        // Topics are one line.
        onValueChange = { topic = it.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ') },
        modifier = Modifier.fillMaxWidth().tvInitialFocus(),
        maxLines = 4,
        label = { Text(stringResource(R.string.chat_new_topic)) },
        isError = tooLong,
        supportingText = if (info.topicLimit > 0) ({ Text("${trimmed.length} / ${info.topicLimit}") }) else null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            enabled = changed && !tooLong,
            onClick = {
                onSend(if (clearing) "/raw TOPIC ${info.channel} :" else "/topic ${info.channel} $trimmed")
                onDismiss()
            },
            modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
        ) { Text(stringResource(if (clearing) R.string.topic_clear else R.string.topic_set)) }
        TextButton(
            enabled = changed,
            onClick = { topic = current },
            modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
        ) { Text(stringResource(R.string.chan_topic_undo)) }
    }

    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    SectionTitle(stringResource(R.string.chan_profile_title))
    if (info.metadataSupported) {
        Hint(stringResource(R.string.chan_profile_desc))
        ChannelProfile(info, onSetMetadata)
    } else {
        Hint(stringResource(R.string.chan_profile_unsupported))
    }
}

/**
 * Avatar and display name. Each field follows the server's value until edited, then keeps the
 * edit; saving sends only the fields that differ and waits for the server to echo them back.
 */
@Composable
private fun ChannelProfile(info: ChannelToolsInfo, onSetMetadata: (key: String, value: String?) -> Unit) {
    val server = mapOf("avatar" to info.avatarUrl.orEmpty(), "display-name" to info.displayName.orEmpty())
    val edited = remember(info.channel) { mutableStateMapOf<String, String>() }
    val seen = remember(info.channel) { mutableStateMapOf<String, String>() }
    LaunchedEffect(info.channel, info.avatarUrl, info.displayName) {
        for ((k, v) in server) {
            val cur = edited[k]
            if (cur == null || cur == seen[k].orEmpty()) edited[k] = v
            seen[k] = v
        }
    }
    var pending by remember(info.channel) { mutableStateOf<Map<String, String>?>(null) }
    var timedOut by remember(info.channel) { mutableStateOf(false) }
    LaunchedEffect(pending) {
        timedOut = false
        if (pending != null) {
            delay(8_000)
            timedOut = true
        }
    }

    val avatar = edited["avatar"].orEmpty().trim()
    val name = edited["display-name"].orEmpty().trim()
    val avatarValid = avatar.isEmpty() || (avatar.startsWith("https://") && avatar.length > 8 && avatar.none { it.isWhitespace() })
    val changes = mapOf("avatar" to avatar, "display-name" to name).filter { (k, v) -> v != server[k].orEmpty().trim() }

    OutlinedTextField(
        value = edited["avatar"].orEmpty(),
        onValueChange = { edited["avatar"] = it.trim().take(512) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.chan_profile_avatar)) },
        placeholder = { Text("https://", fontFamily = FontFamily.Monospace) },
        isError = !avatarValid,
        supportingText = if (!avatarValid) ({ Text(stringResource(R.string.chan_profile_avatar_error)) }) else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
    )
    OutlinedTextField(
        value = edited["display-name"].orEmpty(),
        onValueChange = { edited["display-name"] = it.replace('\n', ' ').take(40) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.chan_profile_display_name)) },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
    )
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            enabled = changes.isNotEmpty() && avatarValid,
            onClick = {
                changes.forEach { (k, v) -> onSetMetadata(k, v.ifEmpty { null }) }
                pending = changes
            },
            modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
        ) { Text(stringResource(R.string.chan_profile_save)) }
        val sent = pending
        if (sent != null) {
            val confirmed = sent.all { (k, v) -> server[k].orEmpty().trim() == v }
            Text(
                stringResource(when {
                    confirmed -> R.string.chan_profile_saved
                    timedOut -> R.string.chan_profile_no_reply
                    else -> R.string.chan_profile_waiting
                }),
                style = MaterialTheme.typography.bodySmall,
                color = if (!confirmed && timedOut) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
    Hint(stringResource(R.string.chan_profile_clear_hint))
}

/** Channel mode switches, grouped by what they govern, plus the key and the user limit. */
@Composable
private fun ModesTab(info: ChannelToolsInfo, onSend: (String) -> Unit) {
    val chan = info.channel
    // Local copy so a switch moves at once; the server's reply replaces it.
    var active by remember(info.modeLetters) { mutableStateOf(info.modeLetters?.removePrefix("+").orEmpty()) }

    @Composable
    fun Toggle(flag: Char, label: Int, desc: Int) {
        val on = flag in active
        fun toggle() {
            active = if (on) active.filter { it != flag } else active + flag
            onSend("/mode $chan ${if (on) "-" else "+"}$flag")
        }
        Row(
            Modifier
                .fillMaxWidth()
                .focusHighlight(RoundedCornerShape(8.dp))
                .clickable { toggle() }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "+$flag",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(stringResource(desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = on, onCheckedChange = { toggle() })
        }
    }

    @Composable
    fun ParamMode(label: Int, fieldLabel: Int, digitsOnly: Boolean, onSet: (String) -> Unit, onRemove: () -> Unit) {
        var value by remember { mutableStateOf("") }
        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
        OutlinedTextField(
            value = value,
            onValueChange = { if (!digitsOnly || it.all(Char::isDigit)) value = it.trim() },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(fieldLabel)) },
            keyboardOptions = KeyboardOptions(keyboardType = if (digitsOnly) KeyboardType.Number else KeyboardType.Text),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = value.isNotEmpty(),
                onClick = { onSet(value) },
                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
            ) { Text(stringResource(R.string.set)) }
            OutlinedButton(
                onClick = { onRemove(); value = "" },
                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
            ) { Text(stringResource(R.string.ignore_remove)) }
        }
    }

    SectionTitle(stringResource(R.string.chan_modes_joining))
    Toggle('i', R.string.chat_mode_invite_only, R.string.chat_mode_invite_only_desc)
    Toggle('r', R.string.chat_mode_registered, R.string.chat_mode_registered_desc)
    ParamMode(R.string.chat_mode_key_label, R.string.chat_key_password_label, digitsOnly = false,
        onSet = { onSend("/mode $chan +k $it") }, onRemove = { onSend("/mode $chan -k *") })
    ParamMode(R.string.chat_mode_limit_label, R.string.chat_max_users_label, digitsOnly = true,
        onSet = { onSend("/mode $chan +l $it") }, onRemove = { onSend("/mode $chan -l") })

    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    SectionTitle(stringResource(R.string.chan_modes_messages))
    Toggle('n', R.string.chat_mode_no_external, R.string.chat_mode_no_external_desc)
    Toggle('m', R.string.chat_mode_moderated, R.string.chat_mode_moderated_desc)
    Toggle('c', R.string.chat_mode_no_colour, R.string.chat_mode_no_colour_desc)
    Toggle('C', R.string.chat_mode_no_ctcp, R.string.chat_mode_no_ctcp_desc)

    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    SectionTitle(stringResource(R.string.chan_modes_listing))
    Toggle('t', R.string.chat_mode_ops_topic, R.string.chat_mode_ops_topic_desc)
    Toggle('s', R.string.chat_mode_secret, R.string.chat_mode_secret_desc)
    Toggle('p', R.string.chat_mode_private, R.string.chat_mode_private_desc)
}

/** Kick and ban someone, and the channel's ban, quiet and exception lists. */
@Composable
private fun PeopleTab(
    info: ChannelToolsInfo,
    initialNick: String,
    onSend: (String) -> Unit,
    onOpenLists: () -> Unit,
    onDismiss: () -> Unit,
) {
    val chan = info.channel
    var nick by remember(chan, initialNick) { mutableStateOf(initialNick) }
    var reason by remember(chan, initialNick) { mutableStateOf("") }
    // Ban mask keyword for /ban and /kb: h host, n nick, a account, d domain.
    var banType by remember { mutableStateOf("h") }
    val n = nick.trim()
    val r = reason.trim()

    SectionTitle(stringResource(R.string.chat_mode_kick_ban))
    OutlinedTextField(
        value = nick,
        onValueChange = { nick = it.trim() },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.chat_nick)) },
    )
    OutlinedTextField(
        value = reason,
        onValueChange = { reason = it },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(stringResource(R.string.chat_reason)) },
    )
    if (info.canBan) {
        Hint(stringResource(R.string.chat_ban_by))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "h" to R.string.chat_ban_type_host,
                "n" to R.string.chat_ban_type_nick,
                "a" to R.string.chat_ban_type_account,
                "d" to R.string.chat_ban_type_domain,
            ).forEach { (kw, label) ->
                FilterChip(
                    selected = banType == kw,
                    onClick = { banType = kw },
                    label = { Text(stringResource(label)) },
                    modifier = Modifier.focusHighlight(RoundedCornerShape(8.dp)),
                )
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (info.canKick) {
            Button(
                enabled = n.isNotEmpty(),
                onClick = {
                    onSend(if (r.isEmpty()) "/kick $chan $n" else "/kick $chan $n $r")
                    onDismiss()
                },
                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
            ) { Text(stringResource(R.string.chat_kick)) }
        }
        if (info.canBan) {
            OutlinedButton(
                enabled = n.isNotEmpty(),
                onClick = {
                    onSend("/ban $chan $n $banType")
                    onDismiss()
                },
                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
            ) { Text(stringResource(R.string.chat_ban)) }
            Button(
                enabled = n.isNotEmpty(),
                onClick = {
                    onSend(if (r.isEmpty()) "/kb $chan $n $banType" else "/kb $chan $n $banType $r")
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
            ) { Text(stringResource(R.string.chat_kick_ban_btn)) }
        }
    }
    if (info.canBan) {
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        OutlinedButton(
            onClick = onOpenLists,
            modifier = Modifier.fillMaxWidth().focusHighlight(RoundedCornerShape(50)),
        ) { Text(stringResource(R.string.chat_channel_lists)) }
    }
}
