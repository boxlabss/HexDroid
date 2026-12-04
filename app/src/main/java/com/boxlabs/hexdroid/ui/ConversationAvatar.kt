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

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boxlabs.hexdroid.UiState
import com.boxlabs.hexdroid.connection.ProxyType

/**
 * Metadata avatar of the channel or person a buffer key ("netId::name") is with, on an unproxied
 * network with image previews on. Null for server and DCC buffers.
 */
internal fun conversationAvatarUrl(state: UiState, bufferKey: String): String? {
    if (!state.settings.imagePreviewsEnabled) return null
    val idx = bufferKey.indexOf("::")
    if (idx <= 0) return null
    val netId = bufferKey.take(idx)
    val name = bufferKey.drop(idx + 2).trim()
    if (name.isEmpty() || name.startsWith("*") || name.startsWith("DCCCHAT:")) return null
    if (state.networks.firstOrNull { it.id == netId }?.proxyType != ProxyType.NONE) return null
    return state.connections[netId]?.avatarUrls?.get(name.lowercase())
}

/**
 * A channel's or person's metadata avatar as a circle of [size]. For someone on the notify list
 * ([watched]) their presence sits in its corner, or fills the space alone when there is no avatar.
 * With neither, the space is left empty so names in a list line up, unless [keepSpace] is false.
 */
@Composable
internal fun ConversationAvatar(
    url: String?,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    watched: Boolean = false,
    presence: Boolean? = null,
    keepSpace: Boolean = true,
    describePresence: Boolean = true,
) {
    val bmp = url?.let { u ->
        var loaded by remember(u) { mutableStateOf(RemoteImage.cached(u)) }
        LaunchedEffect(u) { if (loaded == null) loaded = RemoteImage.fetch(u) }
        loaded
    }
    if (bmp == null && !watched && !keepSpace) return
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = null,
                filterQuality = FilterQuality.High,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
            if (watched) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(11.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { PresenceDot(presence, describe = describePresence) }
            }
        } else if (watched) {
            PresenceDot(presence, describe = describePresence)
        }
    }
}
