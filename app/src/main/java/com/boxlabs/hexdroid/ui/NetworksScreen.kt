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

@file:OptIn(ExperimentalMaterial3Api::class)
package com.boxlabs.hexdroid.ui

import com.boxlabs.hexdroid.ui.tour.TourTarget
import com.boxlabs.hexdroid.ui.tour.tourTarget

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.boxlabs.hexdroid.Avatars
import com.boxlabs.hexdroid.BouncerKind
import com.boxlabs.hexdroid.R
import com.boxlabs.hexdroid.UiState
import com.boxlabs.hexdroid.connection.ProxyType
import com.boxlabs.hexdroid.data.NetworkProfile
import kotlinx.coroutines.delay

/** Green status dot */
private val CONNECTED_DOT = Color(0xFF4CAF50)

/** Lazy list keys for section headers, which no network id starts with. */
private const val HEADER_KEY = "\u0000header:"

/** Networks needed before the list offers a search box. */
private const val SEARCH_THRESHOLD = 8

/** What the list and detail pane show about one network's connection. */
private data class NetworkLive(
    val connected: Boolean,
    val connecting: Boolean,
    val status: String,
    /** The status reports something that stops the network connecting until the user acts. */
    val problem: Boolean,
    /** The status is anything but plain "Disconnected". */
    val noteworthy: Boolean,
    val nick: String?,
    val account: String?,
    val lagMs: Long?,
    val channels: Int,
    val mentions: Int,
    val iconUrl: String?,
)

/**
 * Label plus a switch, used for the per-network toggles in the detail pane.
 */
@Composable
private fun DetailSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .focusHighlight(shape)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 4.dp)
            .heightIn(min = 44.dp)
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/**
 * Status dot, or a spinner while a connection attempt is in flight.
 */
@Composable
private fun StatusDot(connected: Boolean, connecting: Boolean, problem: Boolean = false) {
    if (connecting) {
        CircularProgressIndicator(modifier = Modifier.size(10.dp), strokeWidth = 1.5.dp)
    } else {
        Box(
            Modifier
                .size(8.dp)
                .background(
                    color = when {
                        connected -> CONNECTED_DOT
                        problem -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    shape = CircleShape
                )
        )
    }
}

/**
 * The network's server-advertised icon, or its initial on a colour of its own, with its
 * connection state on the corner: green when connected, red when stuck, a ring while connecting.
 */
@Composable
private fun NetworkAvatar(name: String, live: NetworkLive, size: Dp) {
    val iconBmp = live.iconUrl?.let { url ->
        var bmp by remember(url) { mutableStateOf(RemoteImage.cached(url)) }
        LaunchedEffect(url) { if (bmp == null) bmp = RemoteImage.fetch(url) }
        bmp
    }
    val tile = remember(name) { Color.hsv(Avatars.hueOf(name), 0.45f, 0.62f) }
    val shape = RoundedCornerShape(size * 0.28f)
    Box(Modifier.size(size + 4.dp), contentAlignment = Alignment.Center) {
        if (live.connecting) {
            CircularProgressIndicator(Modifier.fillMaxSize(), strokeWidth = 2.dp)
        }
        Box(
            Modifier
                .size(size)
                .clip(shape)
                .background(if (iconBmp != null) MaterialTheme.colorScheme.surfaceVariant else tile),
            contentAlignment = Alignment.Center,
        ) {
            if (iconBmp != null) {
                Image(iconBmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                // Sized to the tile rather than the font scale, so the letter always fits.
                Text(
                    Avatars.initialOf(name),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = with(LocalDensity.current) { (size * 0.45f).toSp() },
                )
            }
        }
        val badge = when {
            live.connected -> CONNECTED_DOT
            live.problem && !live.connecting -> MaterialTheme.colorScheme.error
            else -> null
        }
        if (badge != null) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(12.dp)
                    .background(badge, CircleShape)
                    .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
            )
        }
    }
}

/** Small label on a list row: no TLS, the bouncer kind, a proxy. */
@Composable
private fun TagChip(text: String, warning: Boolean = false) {
    Surface(
        color = if (warning) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (warning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        shape = RoundedCornerShape(6.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
        )
    }
}

/** Display name of a bouncer kind, or null for none. */
@Composable
private fun bouncerLabel(kind: BouncerKind): String? = when (kind) {
    BouncerKind.NONE -> null
    BouncerKind.SOJU -> "soju"
    BouncerKind.ZNC -> "ZNC"
    BouncerKind.GENERIC -> stringResource(R.string.networks_info_bouncer)
}

/** The line under a network's name: who you are there when connected, else what's happening. */
@Composable
private fun subtitleOf(profile: NetworkProfile, live: NetworkLive): Pair<String, Boolean> = when {
    live.connected -> {
        val channels = pluralStringResource(R.plurals.networks_channel_count, live.channels, live.channels)
        listOfNotNull(live.nick, channels).joinToString("  ·  ") to false
    }
    live.connecting || live.noteworthy -> live.status to live.problem
    else -> "${profile.host}:${profile.port}" to false
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, top = 12.dp, bottom = 2.dp),
    )
}

/**
 * One network in the list. The body opens its details; [action] is the one thing to do from
 * here (open, connect or cancel), or null beside a detail pane, where the row is a single stop
 * for a remote.
 */
@Composable
private fun NetworkRow(
    profile: NetworkProfile,
    live: NetworkLive,
    isSelected: Boolean,
    onClick: () -> Unit,
    action: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
    dragHandle: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(16.dp)
    val bg = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
             else MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
    val fg = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
    val detailsLabel = stringResource(R.string.networks_open_details)
    val (subtitle, subtitleIsProblem) = subtitleOf(profile, live)
    val bouncer = bouncerLabel(profile.bouncerKind)
    val mentionsLabel = if (live.mentions > 0) {
        pluralStringResource(R.plurals.networks_mentions, live.mentions, live.mentions)
    } else null

    Surface(color = bg, contentColor = fg, shape = shape, modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .focusHighlight(shape)
                    .clickable(onClickLabel = detailsLabel, onClick = onClick)
                    .padding(start = 10.dp, top = 10.dp, bottom = 10.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                NetworkAvatar(profile.name, live, size = 40.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            profile.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (profile.isFavourite) {
                            Icon(
                                Icons.Filled.Star,
                                contentDescription = stringResource(R.string.networks_favourite),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        if (mentionsLabel != null) {
                            Badge(Modifier.semantics { contentDescription = mentionsLabel }) {
                                Text(if (live.mentions > 99) "99+" else live.mentions.toString())
                            }
                        }
                    }
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (subtitleIsProblem) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val noTls = !profile.useTls
                    val proxied = profile.proxyType != ProxyType.NONE
                    if (noTls || bouncer != null || proxied) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 2.dp),
                        ) {
                            if (noTls) TagChip(stringResource(R.string.networks_tag_no_tls), warning = true)
                            if (bouncer != null) TagChip(bouncer)
                            if (proxied) TagChip(profile.proxyType.name)
                        }
                    }
                }
            }
            if (action != null) {
                Box(Modifier.padding(end = if (dragHandle == null) 10.dp else 0.dp)) { action() }
            }
            if (dragHandle != null) dragHandle()
        }
    }
}

/**
 * The row's single action: open when connected, cancel while connecting, else connect. Quieter
 * than the detail pane's buttons, since every row has one.
 */
@Composable
private fun RowAction(
    live: NetworkLive,
    onOpen: () -> Unit,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val padding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
    val mod = modifier.heightIn(min = 36.dp).focusHighlight(RoundedCornerShape(50))
    when {
        live.connected -> FilledTonalButton(onClick = onOpen, contentPadding = padding, modifier = mod) {
            Text(stringResource(R.string.networks_open), maxLines = 1)
        }
        live.connecting -> TextButton(onClick = onDisconnect, contentPadding = padding, modifier = mod) {
            Text(stringResource(R.string.cancel), maxLines = 1)
        }
        else -> OutlinedButton(onClick = onConnect, contentPadding = padding, modifier = mod) {
            Text(stringResource(R.string.networks_connect), maxLines = 1)
        }
    }
}

/** One label and value in the detail pane's summary card. */
@Composable
private fun InfoRow(label: String, value: String, valueColor: Color = Color.Unspecified) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(112.dp).padding(end = 8.dp),
        )
        Text(value, style = MaterialTheme.typography.bodyMedium, color = valueColor, modifier = Modifier.weight(1f))
    }
}

/**
 * Everything you can do to one network: open, connect, edit, its connection details, the
 * per-network toggles, reorder and delete, then the server's latest status line. Shown in the
 * right pane on TV and tablets, and in a bottom sheet on phones.
 */
@Composable
private fun NetworkDetailPane(
    state: UiState,
    profile: NetworkProfile,
    live: NetworkLive,
    orderedIds: List<String>,
    onSelect: (String) -> Unit,
    onOpen: (String) -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onConnect: (String) -> Unit,
    onDisconnect: (String) -> Unit,
    onSetAutoConnect: (String, Boolean) -> Unit,
    onSetShowInSidebar: (String, Boolean) -> Unit,
    onToggleFavourite: (String) -> Unit,
    onReorder: (Int, Int) -> Unit,
    bouncerActions: BouncerNetworkActions,
    onActionTaken: () -> Unit,
    modifier: Modifier = Modifier,
    connectModifier: Modifier = Modifier,
) {
    val index = orderedIds.indexOf(profile.id)
    var confirmDelete by remember(profile.id) { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.network_delete_title, profile.name)) },
            text = { Text(stringResource(R.string.network_delete_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete(profile.id)
                        onActionTaken()
                    },
                    modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                ) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDelete = false },
                    modifier = Modifier.tvInitialFocus().focusHighlight(RoundedCornerShape(50)),
                ) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    // Bouncer discovery only applies to a live root bouncer profile: an imported
    // per-upstream clone binds to one upstream and never sees the discovery list.
    val showBouncer = (profile.bouncerKind == BouncerKind.SOJU || profile.bouncerKind == BouncerKind.ZNC) &&
        profile.bouncerNetworkName.isNullOrBlank() &&
        live.connected

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NetworkAvatar(profile.name, live, size = 52.dp)
            Column(Modifier.weight(1f)) {
                Text(profile.name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    stringResource(
                        when {
                            live.connected -> R.string.vm_status_connected
                            live.connecting -> R.string.vm_status_connecting
                            else -> R.string.vm_status_disconnected
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = when {
                        live.connected -> CONNECTED_DOT
                        live.problem -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                )
            }
        }

        val buttonMod = Modifier.focusHighlight(RoundedCornerShape(50))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            when {
                live.connected -> {
                    Button(
                        onClick = { onOpen(profile.id); onActionTaken() },
                        modifier = connectModifier.weight(1f).then(buttonMod),
                    ) { Text(stringResource(R.string.networks_open)) }
                    FilledTonalButton(
                        onClick = { onSelect(profile.id); onDisconnect(profile.id); onActionTaken() },
                        modifier = Modifier.weight(1f).then(buttonMod),
                    ) { Text(stringResource(R.string.networks_disconnect)) }
                }
                live.connecting -> FilledTonalButton(
                    onClick = { onSelect(profile.id); onDisconnect(profile.id); onActionTaken() },
                    modifier = connectModifier.weight(1f).then(buttonMod),
                ) { Text(stringResource(R.string.cancel)) }
                else -> Button(
                    onClick = { onSelect(profile.id); onConnect(profile.id); onActionTaken() },
                    modifier = connectModifier.weight(1f).then(buttonMod),
                ) { Text(stringResource(R.string.networks_connect)) }
            }
        }

        OutlinedButton(
            onClick = { onEdit(profile.id); onActionTaken() },
            modifier = Modifier.fillMaxWidth().then(buttonMod),
        ) {
            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.networks_edit))
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                InfoRow(stringResource(R.string.networks_info_server), "${profile.host}:${profile.port}")
                InfoRow(
                    stringResource(R.string.networks_info_security),
                    stringResource(if (profile.useTls) R.string.networks_info_tls else R.string.networks_info_plaintext),
                    valueColor = if (profile.useTls) Color.Unspecified else MaterialTheme.colorScheme.error,
                )
                InfoRow(
                    stringResource(R.string.network_nickname_label),
                    live.nick ?: (profile.nick + (profile.altNick?.takeIf { it.isNotBlank() }?.let { " / $it" } ?: "")),
                )
                live.account?.let { InfoRow(stringResource(R.string.networks_info_account), it) }
                live.lagMs?.let { InfoRow(stringResource(R.string.networks_info_lag), stringResource(R.string.networks_info_lag_ms, it.toInt())) }
                if (profile.proxyType != ProxyType.NONE) {
                    InfoRow(
                        stringResource(R.string.networks_info_proxy),
                        "${profile.proxyType.name}  ·  ${profile.proxyHost}:${profile.proxyPort}",
                    )
                }
                bouncerLabel(profile.bouncerKind)?.let { kind ->
                    InfoRow(
                        stringResource(R.string.networks_info_bouncer),
                        listOfNotNull(kind, profile.bouncerNetworkName?.takeIf { it.isNotBlank() }).joinToString("  ·  "),
                    )
                }
            }
        }

        Column {
            DetailSwitch(
                label = stringResource(R.string.networks_favourite),
                checked = profile.isFavourite,
                onCheckedChange = { onToggleFavourite(profile.id) },
            )
            DetailSwitch(
                label = stringResource(R.string.networks_auto_connect),
                checked = profile.autoConnect,
                onCheckedChange = { onSetAutoConnect(profile.id, it) },
            )
            DetailSwitch(
                label = stringResource(R.string.network_show_in_switcher_label),
                checked = profile.showInSidebar,
                onCheckedChange = { onSetShowInSidebar(profile.id, it) },
            )
        }

        // Reorder without dragging, which is the only way to do it from a remote.
        Text(stringResource(R.string.networks_order), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { if (index > 0) onReorder(index, index - 1) },
                enabled = index > 0,
                modifier = Modifier.weight(1f).then(buttonMod),
            ) {
                Icon(Icons.Default.ArrowUpward, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.networks_move_up))
            }
            OutlinedButton(
                onClick = { if (index >= 0 && index < orderedIds.lastIndex) onReorder(index, index + 1) },
                enabled = index >= 0 && index < orderedIds.lastIndex,
                modifier = Modifier.weight(1f).then(buttonMod),
            ) {
                Icon(Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.networks_move_down))
            }
        }

        if (showBouncer) {
            HorizontalDivider()
            BouncerNetworksSection(
                parent = profile,
                upstreams = state.bouncerNetworks[profile.id] ?: emptyMap(),
                existingProfiles = state.networks,
                actions = bouncerActions,
            )
        }

        HorizontalDivider()

        OutlinedButton(
            onClick = { confirmDelete = true },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().then(buttonMod),
        ) {
            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.delete))
        }

        // The server's latest status line, in full.
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        ) {
            Box(Modifier.padding(top = 6.dp)) {
                StatusDot(connected = live.connected, connecting = live.connecting, problem = live.problem)
            }
            Text(
                live.status,
                style = MaterialTheme.typography.bodySmall,
                color = if (live.problem && !live.connected) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}

/** One row of the networks list: a section header or a network. */
private sealed interface ListEntry {
    val key: String

    data class Header(val title: String) : ListEntry {
        override val key = HEADER_KEY + title
    }

    data class Network(val profile: NetworkProfile) : ListEntry {
        override val key = profile.id
    }
}

@Composable
fun NetworksScreen(
    state: UiState,
    onBack: () -> Unit,
    onSelect: (String) -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onSetAutoConnect: (String, Boolean) -> Unit,
    onSetShowInSidebar: (String, Boolean) -> Unit,
    onConnect: (String) -> Unit,
    onDisconnect: (String) -> Unit,
    onAllowPlaintextConnect: (String) -> Unit,
    onDismissPlaintextWarning: () -> Unit,
    onRequestLocalNetworkPermission: (String) -> Unit = {},
    onDismissLocalNetworkWarning: () -> Unit = {},
    onOpenSettings: () -> Unit,
    /** Go to a connected network's conversations. */
    onOpen: (String) -> Unit = {},
    onFindChannels: () -> Unit = {},
    onReorder: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onToggleFavourite: (String) -> Unit = {},
    /** Listing, importing and managing a bouncer's upstream networks. */
    bouncerActions: BouncerNetworkActions = BouncerNetworkActions(),
    /** Acknowledge the transient clone-result message so the snackbar can dismiss. */
    onDismissBouncerCloneMessage: () -> Unit = {},
    tourActive: Boolean = false,
    tourTarget: TourTarget? = null,
) {
    val active = state.activeNetworkId

    val listState = rememberLazyListState()
    // Rows are keyed by network id, so the key is the entry id the drag engine needs.
    val reorder = rememberGroupReorderState(listState) { key ->
        (key as? String)?.takeUnless { it.startsWith(HEADER_KEY) }
    }

    // Sort: favourites first, then by sortOrder, then alphabetically
    val naturalNetworks = state.networks
        .sortedWith(compareBy({ !it.isFavourite }, { it.sortOrder }, { it.name }))
    val naturalIds = naturalNetworks.map { it.id }

    // While a drag is in progress the list follows the preview order instead of the
    // stored one, so the row under the finger is the only thing that moves with it.
    val sortedNetworks = remember(naturalNetworks, reorder.previewOrder) {
        val preview = reorder.previewOrder
        if (preview == null) {
            naturalNetworks
        } else {
            val byId = naturalNetworks.associateBy { it.id }
            preview.mapNotNull { byId[it] } + naturalNetworks.filter { it.id !in preview }
        }
    }
    val orderedIds = sortedNetworks.map { it.id }

    // Values the drag gesture reads. The gesture modifier outlives a recomposition, so
    // it must not capture the lists directly or it would act on a stale order.
    val currentOrder by rememberUpdatedState(orderedIds)
    val currentNaturalIds by rememberUpdatedState(naturalIds)
    val favouriteById by rememberUpdatedState(state.networks.associate { it.id to it.isFavourite })

    // Hold the dropped order on screen until the saved order matches it, otherwise the
    // list flicks back to the old positions for the frame before the save lands.
    LaunchedEffect(naturalIds, reorder.previewOrder, reorder.draggedId) {
        if (reorder.draggedId != null) return@LaunchedEffect
        val preview = reorder.previewOrder ?: return@LaunchedEffect
        if (naturalIds == preview) {
            reorder.clearPreview()
        } else {
            delay(1000)
            reorder.clearPreview()
        }
    }

    // Open channels and unseen mentions on each network, from its buffers.
    val (channelCounts, mentionCounts) = remember(state.buffers, state.connections) {
        val channels = HashMap<String, Int>()
        val mentions = HashMap<String, Int>()
        for ((key, buf) in state.buffers) {
            val sep = key.indexOf("::")
            if (sep <= 0) continue
            val netId = key.substring(0, sep)
            val name = key.substring(sep + 2)
            val chanTypes = state.connections[netId]?.chanTypes ?: "#&!+"
            if (name.isNotEmpty() && name[0] in chanTypes) channels[netId] = (channels[netId] ?: 0) + 1
            if (buf.highlights > 0) mentions[netId] = (mentions[netId] ?: 0) + buf.highlights
        }
        channels to mentions
    }
    val disconnectedText = stringResource(R.string.vm_status_disconnected)
    val problemStatuses = setOf(
        stringResource(R.string.vm_status_auth_halted),
        stringResource(R.string.vm_status_tls_halted),
        stringResource(R.string.vm_status_unreachable_halted),
        stringResource(R.string.vm_status_rejected_halted),
        stringResource(R.string.vm_status_unstable_reconnect),
        stringResource(R.string.vm_status_plaintext_disabled),
        stringResource(R.string.vm_status_lan_perm),
        stringResource(R.string.vm_status_not_configured),
    )
    fun liveOf(n: NetworkProfile): NetworkLive {
        val conn = state.connections[n.id]
        val connected = conn?.connected == true
        val status = conn?.status?.takeIf { it.isNotBlank() } ?: disconnectedText
        return NetworkLive(
            connected = connected,
            connecting = conn?.connecting == true,
            status = status,
            problem = status in problemStatuses,
            noteworthy = status != disconnectedText && status != "Disconnected",
            nick = conn?.myNick?.takeIf { connected },
            account = conn?.myAccount?.takeIf { connected },
            lagMs = conn?.lagMs?.takeIf { connected },
            channels = channelCounts[n.id] ?: 0,
            mentions = mentionCounts[n.id] ?: 0,
            iconUrl = conn?.networkIconUrl
                ?.replace("{size}", "64")
                ?.takeIf {
                    // ICON / draft/ICON: https only, with image previews on, and never on a
                    // proxied profile, where the fetch would bypass the proxy.
                    it.startsWith("https://") &&
                        state.settings.imagePreviewsEnabled &&
                        n.proxyType == ProxyType.NONE
                },
        )
    }

    val snackbarHostState = remember { SnackbarHostState() }

    // Two panes on TV and tablets: names on the left, everything you can do to the
    // highlighted network on the right. Phones keep a plain list and open the same
    // detail content as a sheet.
    val railLayout = useSideRailNav()
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var sheetId by rememberSaveable { mutableStateOf<String?>(null) }
    // Fully open, so Edit and the toggles are in view without dragging the sheet up.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    val searching = query.isNotBlank()

    val detailProfile = sortedNetworks.firstOrNull { it.id == selectedId }
        ?: sortedNetworks.firstOrNull { it.id == active }
        ?: sortedNetworks.firstOrNull()
    val sheetProfile = sortedNetworks.firstOrNull { it.id == sheetId }

    val favouritesTitle = stringResource(R.string.networks_section_favourites)
    val othersTitle = stringResource(R.string.networks_section_other)
    val entries: List<ListEntry> = remember(sortedNetworks, query, favouritesTitle, othersTitle) {
        if (searching) {
            val q = query.trim()
            sortedNetworks
                .filter { it.name.contains(q, ignoreCase = true) || it.host.contains(q, ignoreCase = true) }
                .map { ListEntry.Network(it) }
        } else {
            val (favs, others) = sortedNetworks.partition { it.isFavourite }
            buildList {
                // Headers only when there is a split to show.
                if (favs.isNotEmpty() && others.isNotEmpty()) add(ListEntry.Header(favouritesTitle))
                favs.forEach { add(ListEntry.Network(it)) }
                if (favs.isNotEmpty() && others.isNotEmpty()) add(ListEntry.Header(othersTitle))
                others.forEach { add(ListEntry.Network(it)) }
            }
        }
    }
    val connectedCount = sortedNetworks.count { state.connections[it.id]?.connected == true }

    BackHandler(enabled = sheetId != null) { sheetId = null }
    BackHandler(enabled = sheetId == null && searching) { query = "" }

    // Show bouncerCloneMessage once as a snackbar, then clear it (in finally, so a cancelled
    // display still clears).
    LaunchedEffect(state.bouncerCloneMessage) {
        val msg = state.bouncerCloneMessage ?: return@LaunchedEffect
        try {
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
        } finally {
            onDismissBouncerCloneMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.networks_title))
                        if (sortedNetworks.isNotEmpty()) {
                            Text(
                                stringResource(R.string.networks_summary, connectedCount, sortedNetworks.size),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack, modifier = Modifier.focusHighlight()) { Text("←") } },
                actions = {
                    IconButton(onClick = onFindChannels, modifier = Modifier.focusHighlight()) {
                        Icon(Icons.Default.Explore, contentDescription = stringResource(R.string.discover_title))
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.tourTarget(TourTarget.NETWORKS_SETTINGS).focusHighlight()
                    ) { Text("⚙") }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                expanded = !listState.canScrollBackward,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.networks_add)) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .tourTarget(TourTarget.NETWORKS_ADD_FAB)
                    .focusHighlight(RoundedCornerShape(16.dp))
                    .then(if (sortedNetworks.isEmpty()) Modifier.tvInitialFocus() else Modifier)
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        // Tour: scroll AfterNET into view when highlighted
        LaunchedEffect(tourActive, tourTarget, state.networks) {
            if (!tourActive) return@LaunchedEffect
            if (tourTarget == TourTarget.NETWORKS_AFTERNET_ITEM ||
                tourTarget == TourTarget.NETWORKS_CONNECT_BUTTON
            ) {
                query = ""
                val idx = entries.indexOfFirst {
                    it is ListEntry.Network && (
                        it.profile.id.equals("AfterNET", ignoreCase = true) ||
                            it.profile.name.equals("AfterNET", ignoreCase = true))
                }
                if (idx >= 0) {
                    runCatching { listState.animateScrollToItem(idx) }
                    // The connect button lives in the detail pane, so the tour step
                    // only has a target once that network is the selected one.
                    selectedId = (entries[idx] as ListEntry.Network).profile.id
                }
            }
        }

        Row(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                Modifier
                    .then(if (railLayout) Modifier.width(380.dp) else Modifier.weight(1f))
                    .fillMaxHeight()
                    .padding(horizontal = 12.dp)
            ) {
                if (sortedNetworks.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            stringResource(R.string.networks_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            stringResource(R.string.networks_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = onAdd,
                            modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.networks_add))
                        }
                        OutlinedButton(
                            onClick = onFindChannels,
                            modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                        ) {
                            Icon(Icons.Default.Explore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.discover_title))
                        }
                    }
                }

                if (railLayout && sortedNetworks.isNotEmpty()) {
                    // A remote can reach the FAB, but a labelled button at the top of
                    // the list is the first thing a D-pad lands on.
                    OutlinedButton(
                        onClick = onAdd,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp)
                            .focusHighlight(RoundedCornerShape(50)),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.networks_add))
                    }
                }

                if (sortedNetworks.size >= SEARCH_THRESHOLD || searching) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.networks_search)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        trailingIcon = if (searching) {
                            {
                                IconButton(onClick = { query = "" }, modifier = Modifier.focusHighlight()) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cancel))
                                }
                            }
                        } else null,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        shape = RoundedCornerShape(28.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 4.dp),
                    )
                }

                if (searching && entries.isEmpty()) {
                    Text(
                        stringResource(R.string.networks_search_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                    )
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
                ) {
                    items(entries, key = { it.key }) { entry ->
                        when (entry) {
                            is ListEntry.Header -> SectionHeader(entry.title)
                            is ListEntry.Network -> {
                                val n = entry.profile
                                val live = liveOf(n)
                                val isAfterNet = n.id.equals("AfterNET", ignoreCase = true) ||
                                    n.name.equals("AfterNET", ignoreCase = true)
                                val isDragging = reorder.isDragging(n.id)
                                val isFirst = entry === entries.firstOrNull { it is ListEntry.Network }

                                Box(
                                    modifier = Modifier
                                        // The dragged row is placed by the finger, so it opts out
                                        // of the item animation the other rows use to slide aside.
                                        .then(if (isDragging) Modifier else Modifier.animateItem())
                                        .graphicsLayer { translationY = if (isDragging) reorder.translation else 0f }
                                        .zIndex(if (isDragging) 1f else 0f)
                                ) {
                                    NetworkRow(
                                        profile = n,
                                        live = live,
                                        isSelected = railLayout && n.id == detailProfile?.id,
                                        onClick = {
                                            selectedId = n.id
                                            if (!railLayout) sheetId = n.id
                                        },
                                        // Beside a detail pane the actions live there, so the row
                                        // stays one focus stop and the tour target isn't claimed twice.
                                        action = if (railLayout) null else ({
                                            RowAction(
                                                live = live,
                                                onOpen = { onOpen(n.id) },
                                                onConnect = { onSelect(n.id); onConnect(n.id) },
                                                onDisconnect = { onSelect(n.id); onDisconnect(n.id) },
                                                modifier = if (n.id == active) {
                                                    Modifier.tourTarget(TourTarget.NETWORKS_CONNECT_BUTTON)
                                                } else {
                                                    Modifier
                                                },
                                            )
                                        }),
                                        modifier = (if (isAfterNet) {
                                            Modifier.tourTarget(TourTarget.NETWORKS_AFTERNET_ITEM)
                                        } else {
                                            Modifier
                                        })
                                            .then(if (isFirst) Modifier.tvInitialFocus() else Modifier)
                                            .then(if (isDragging) Modifier.shadow(8.dp, RoundedCornerShape(16.dp)) else Modifier),
                                        // Touch reorder lives on its own handle so the row body
                                        // stays a single focus stop for a remote. The detail
                                        // pane's move buttons are the D-pad equivalent. Not while
                                        // searching, when neighbours on screen aren't neighbours
                                        // in the order.
                                        dragHandle = if (railLayout || searching) null else ({
                                            Box(
                                                modifier = Modifier
                                                    .size(width = 32.dp, height = 48.dp)
                                                    .pointerInput(n.id) {
                                                        var accumulated = 0f
                                                        detectDragGesturesAfterLongPress(
                                                            onDragStart = {
                                                                accumulated = 0f
                                                                reorder.start(n.id, currentOrder)
                                                            },
                                                            onDrag = { change, dragAmount ->
                                                                change.consume()
                                                                accumulated += dragAmount.y
                                                                reorder.drag(accumulated) { movedId, otherId ->
                                                                    // Favourites always sort above the
                                                                    // rest, so a drag across that line
                                                                    // would be undone by the next sort.
                                                                    favouriteById[movedId] == favouriteById[otherId]
                                                                }
                                                            },
                                                            onDragEnd = {
                                                                val dropped = reorder.end()
                                                                if (dropped != null) {
                                                                    reorderIndices(currentNaturalIds, dropped, n.id)
                                                                        ?.let { (from, to) -> onReorder(from, to) }
                                                                }
                                                            },
                                                            onDragCancel = { reorder.cancel() },
                                                        )
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    Icons.Default.DragHandle,
                                                    contentDescription = stringResource(R.string.networks_drag_reorder),
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (railLayout) {
                VerticalDivider()
                if (detailProfile != null) {
                    NetworkDetailPane(
                        state = state,
                        profile = detailProfile,
                        live = liveOf(detailProfile),
                        orderedIds = orderedIds,
                        onSelect = onSelect,
                        onOpen = onOpen,
                        onEdit = onEdit,
                        onDelete = onDelete,
                        onConnect = onConnect,
                        onDisconnect = onDisconnect,
                        onSetAutoConnect = onSetAutoConnect,
                        onSetShowInSidebar = onSetShowInSidebar,
                        onToggleFavourite = onToggleFavourite,
                        onReorder = onReorder,
                        bouncerActions = bouncerActions,
                        onActionTaken = { },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        connectModifier = if (detailProfile.id == active) {
                            Modifier.tourTarget(TourTarget.NETWORKS_CONNECT_BUTTON)
                        } else {
                            Modifier
                        },
                    )
                } else {
                    Box(
                        Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            stringResource(R.string.networks_empty_detail),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (!railLayout && sheetProfile != null) {
        ModalBottomSheet(
            onDismissRequest = { sheetId = null },
            sheetState = sheetState,
            contentWindowInsets = { WindowInsets(0) },
        ) {
            NetworkDetailPane(
                state = state,
                profile = sheetProfile,
                live = liveOf(sheetProfile),
                orderedIds = orderedIds,
                onSelect = onSelect,
                onOpen = onOpen,
                onEdit = onEdit,
                onDelete = onDelete,
                onConnect = onConnect,
                onDisconnect = onDisconnect,
                onSetAutoConnect = onSetAutoConnect,
                onSetShowInSidebar = onSetShowInSidebar,
                onToggleFavourite = onToggleFavourite,
                onReorder = onReorder,
                bouncerActions = bouncerActions,
                onActionTaken = { sheetId = null },
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
            )
        }
    }

    // Warn when user attempts to connect without TLS and without explicit opt-in.
    val warnNetId = state.plaintextWarningNetworkId
    if (warnNetId != null) {
        val prof = state.networks.firstOrNull { it.id == warnNetId }
        val hostPort = if (prof != null) "${prof.host}:${prof.port}" else stringResource(R.string.net_this_network)
        AlertDialog(
            onDismissRequest = onDismissPlaintextWarning,
            title = { Text(stringResource(R.string.networks_insecure_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.networks_insecure_body))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.networks_insecure_body2, hostPort))
                }
            },
            confirmButton = {
                TextButton(onClick = { onAllowPlaintextConnect(warnNetId) }, modifier = Modifier.tvInitialFocus().focusHighlight(RoundedCornerShape(50))) {
                    Text(stringResource(R.string.networks_allow_connect))
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { onEdit(warnNetId); onDismissPlaintextWarning() }, modifier = Modifier.focusHighlight(RoundedCornerShape(50))) { Text(stringResource(R.string.network_edit_title)) }
                    TextButton(onClick = onDismissPlaintextWarning, modifier = Modifier.focusHighlight(RoundedCornerShape(50))) { Text(stringResource(R.string.cancel)) }
                }
            }
        )
    }

    // Android 17+: warn when a connection to a local IP is blocked due to missing
    // ACCESS_LOCAL_NETWORK permission. The user must grant it before retrying.
    val localWarnNetId = state.localNetworkWarningNetworkId
    if (localWarnNetId != null) {
        val prof = state.networks.firstOrNull { it.id == localWarnNetId }
        // Through a proxy, the proxy is what is on the local network.
        val hostPort = when {
            prof == null -> stringResource(R.string.net_this_network)
            prof.proxyType != ProxyType.NONE && prof.proxyHost.isNotBlank() ->
                "${prof.proxyHost}:${prof.proxyPort}"
            else -> "${prof.host}:${prof.port}"
        }
        AlertDialog(
            onDismissRequest = onDismissLocalNetworkWarning,
            title = { Text(stringResource(R.string.networks_local_title)) },
            text = { Text(stringResource(R.string.networks_local_body, hostPort)) },
            confirmButton = {
                TextButton(onClick = { onRequestLocalNetworkPermission(localWarnNetId) }, modifier = Modifier.tvInitialFocus().focusHighlight(RoundedCornerShape(50))) {
                    Text(stringResource(R.string.networks_local_grant))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissLocalNetworkWarning, modifier = Modifier.focusHighlight(RoundedCornerShape(50))) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
