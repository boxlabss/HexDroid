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

package com.boxlabs.hexdroid

import androidx.lifecycle.viewModelScope
import com.boxlabs.hexdroid.data.AutoJoinChannel
import com.boxlabs.hexdroid.data.ChannelPick
import com.boxlabs.hexdroid.data.profileFor
import com.boxlabs.hexdroid.data.NetworkProfile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.UUID

private val FACTORY_NICKS = setOf("HexDroidUser", "HexDroid", "HexDroidUser_")
private const val SETUP_REALNAME = "HexDroid IRC for Android"

private data class SetupIdentity(val nick: String, val altNick: String, val username: String, val realname: String)

/**
 * Finish first-run setup: save the language, put [nick] on the profiles still using the factory
 * nick, add [picks] to their networks' autojoin lists and connect those networks.
 */
fun IrcViewModel.completeSetup(languageCode: String, nick: String, picks: List<ChannelPick>) {
    updateSettings { copy(welcomeCompleted = true, appLanguage = languageCode) }
    viewModelScope.launch {
        for (net in _state.value.networks) {
            if (net.nick !in FACTORY_NICKS) continue
            repo.updateNetworkProfile(net.id) {
                it.copy(nick = nick, altNick = "${nick}_", username = nick.lowercase())
            }
        }
        val saved = saveChannelPicks(picks, SetupIdentity(nick, "${nick}_", nick.lowercase(), SETUP_REALNAME))
        connectPicked(saved, navigate = false)
    }
}

/** Add channels chosen on the Find channels screen, then join them or connect their networks. */
fun IrcViewModel.addSuggestedChannels(picks: List<ChannelPick>) {
    if (picks.isEmpty()) {
        goTo(AppScreen.NETWORKS)
        return
    }
    viewModelScope.launch {
        val st = _state.value
        val ref = st.networks.firstOrNull { it.id == st.activeNetworkId } ?: st.networks.firstOrNull()
        val identity = if (ref != null) {
            SetupIdentity(ref.nick, ref.altNick ?: "${ref.nick}_", ref.username, ref.realname)
        } else {
            SetupIdentity("HexDroidUser", "HexDroidUser_", "hexdroid", SETUP_REALNAME)
        }
        val saved = saveChannelPicks(picks, identity)
        connectPicked(saved, navigate = true)
    }
}

/**
 * Add each network's picks to its autojoin list, creating a TLS profile for networks the user
 * doesn't have, and wait for the profiles to reach the UI state. Returns profile id to channels.
 */
private suspend fun IrcViewModel.saveChannelPicks(
    picks: List<ChannelPick>,
    identity: SetupIdentity,
): List<Pair<String, List<String>>> {
    val saved = mutableListOf<Pair<String, List<String>>>()
    for ((net, group) in picks.groupBy { it.network }) {
        val channels = group.map { it.channel }.distinctBy { it.lowercase(Locale.ROOT) }
        val existing = _state.value.networks.profileFor(net)
        val id = if (existing != null) {
            repo.updateNetworkProfile(existing.id) { p ->
                val have = p.autoJoin.map { it.channel.lowercase(Locale.ROOT) }.toSet()
                val added = channels.filter { it.lowercase(Locale.ROOT) !in have }.map { AutoJoinChannel(it) }
                p.copy(autoJoin = p.autoJoin + added, showInSidebar = true)
            }
            existing.id
        } else {
            val profile = NetworkProfile(
                id = "net_" + UUID.randomUUID().toString().replace("-", ""),
                name = net.name,
                host = net.host,
                port = net.port,
                useTls = true,
                allowInvalidCerts = false,
                nick = identity.nick,
                altNick = identity.altNick,
                username = identity.username,
                realname = identity.realname,
                saslEnabled = false,
                saslMechanism = SaslMechanism.PLAIN,
                caps = CapPrefs(),
                autoJoin = channels.map { AutoJoinChannel(it) },
            )
            repo.upsertNetwork(profile)
            profile.id
        }
        saved += id to channels
    }

    withTimeoutOrNull(5_000) {
        _state.first { st ->
            saved.all { (id, chans) ->
                val p = st.networks.firstOrNull { it.id == id } ?: return@all false
                val have = p.autoJoin.map { it.channel.lowercase(Locale.ROOT) }.toSet()
                chans.all { it.lowercase(Locale.ROOT) in have }
            }
        }
    }
    return saved
}

/**
 * Join the channels on networks that are already connected and connect the others, whose autojoin
 * lists now hold them. With [navigate], the first network's channel or server buffer is opened.
 */
private suspend fun IrcViewModel.connectPicked(saved: List<Pair<String, List<String>>>, navigate: Boolean) {
    var opened = !navigate
    for ((id, channels) in saved) {
        val conn = _state.value.connections[id]
        when {
            conn?.connected == true -> {
                runtimes[id]?.let { it.client.sendRaw("JOIN " + channels.joinToString(",")) }
                if (!opened) {
                    openBuffer(resolveBufferKey(id, channels.first()))
                    opened = true
                }
            }
            conn?.connecting == true -> Unit
            else -> {
                connectNetwork(id, openServerBuffer = !opened)
                opened = true
            }
        }
    }
    if (!opened) backToChat()
}
