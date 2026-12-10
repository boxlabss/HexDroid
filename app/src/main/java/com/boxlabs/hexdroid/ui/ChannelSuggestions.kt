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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.boxlabs.hexdroid.R
import com.boxlabs.hexdroid.data.ChannelDirectory
import com.boxlabs.hexdroid.data.ChannelDirectoryStore
import com.boxlabs.hexdroid.data.ChannelPick
import com.boxlabs.hexdroid.data.ChannelSearchPage
import com.boxlabs.hexdroid.data.DirectoryChannel
import com.boxlabs.hexdroid.data.DirectoryState
import com.boxlabs.hexdroid.data.DirectoryTopic
import com.boxlabs.hexdroid.data.NetworkProfile
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

enum class SetupStep { LANGUAGE, TOPICS, CHANNELS }

/** Adds [item] to the list if absent, removes it if present. */
internal fun List<String>.toggled(item: String): List<String> =
    if (item in this) this - item else this + item

@Composable
fun topicLabel(topic: DirectoryTopic): String = when (topic.id) {
    "chat" -> stringResource(R.string.topic_chat)
    "linux" -> stringResource(R.string.topic_linux)
    "programming" -> stringResource(R.string.topic_programming)
    "gaming" -> stringResource(R.string.topic_gaming)
    "music" -> stringResource(R.string.topic_music)
    "anime" -> stringResource(R.string.topic_anime)
    "retro" -> stringResource(R.string.topic_retro)
    "security" -> stringResource(R.string.topic_security)
    "science" -> stringResource(R.string.topic_science)
    "sports" -> stringResource(R.string.topic_sports)
    "movies" -> stringResource(R.string.topic_movies)
    "books" -> stringResource(R.string.topic_books)
    "news" -> stringResource(R.string.topic_news)
    "help" -> stringResource(R.string.topic_help)
    else -> topic.label
}

/** The netsplit.de credit shown wherever suggestions appear. Opens netsplit.de. */
@Composable
fun NetsplitCredit(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    TextButton(
        onClick = { runCatching { uriHandler.openUri(ChannelDirectoryStore.NETSPLIT_URL) } },
        modifier = modifier.focusHighlight(RoundedCornerShape(50)),
    ) {
        Text(
            stringResource(R.string.setup_suggested_by_netsplit),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** Step label, title and subtitle for a setup page. */
@Composable
fun SetupHeader(title: String, subtitle: String, stepLabel: String? = null) {
    if (stepLabel != null) {
        Text(
            stepLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
    }
    Text(
        title,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(6.dp))
    Text(
        subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Topic chips, or a loading or unavailable message. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TopicPicker(
    state: DirectoryState,
    selected: List<String>,
    onToggle: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val topics = (state as? DirectoryState.Ready)?.directory?.usableTopics.orEmpty()
    Column(modifier) {
        when {
            state is DirectoryState.Loading -> {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.setup_topics_loading))
                }
            }
            topics.isEmpty() -> {
                Text(
                    stringResource(R.string.setup_topics_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
                OutlinedButton(
                    onClick = onRetry,
                    modifier = Modifier.focusHighlight(RoundedCornerShape(50)).tvInitialFocus(),
                ) { Text(stringResource(R.string.list_retry)) }
            }
            else -> {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    topics.forEachIndexed { i, t ->
                        val on = t.id in selected
                        FilterChip(
                            selected = on,
                            onClick = { onToggle(t.id) },
                            label = { Text(topicLabel(t)) },
                            leadingIcon = if (on) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                            } else null,
                            modifier = Modifier
                                .focusHighlight(RoundedCornerShape(8.dp))
                                .then(if (i == 0) Modifier.tvInitialFocus() else Modifier),
                        )
                    }
                }
            }
        }
    }
}

/** How many of a topic's channels show before "Show all". */
private const val TOPIC_PREVIEW = 10

/**
 * Channels for the chosen topics, grouped under topic headings, each with a checkbox. A channel
 * that fits several topics is listed under the first; one already added in [networks] is ticked
 * and can't be changed.
 */
@Composable
fun ChannelPicker(
    directory: ChannelDirectory,
    topicIds: List<String>,
    picked: List<String>,
    onToggle: (String) -> Unit,
    networks: List<NetworkProfile>,
    modifier: Modifier = Modifier,
) {
    val groups = directory.channelsFor(topicIds)
    var expanded by rememberSaveable { mutableStateOf(listOf<String>()) }
    val numbers = remember { NumberFormat.getIntegerInstance() }
    val firstKey = groups.firstOrNull()?.second?.firstOrNull()?.key

    LazyColumn(modifier, contentPadding = PaddingValues(bottom = 8.dp)) {
        groups.forEach { (topic, channels) ->
            item(key = "topic:" + topic.id) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp, bottom = 4.dp)
                        .semantics(mergeDescendants = true) { heading() },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        topicLabel(topic),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        numbers.format(channels.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val shown = if (topic.id in expanded) channels else channels.take(TOPIC_PREVIEW)
            items(shown, key = { it.key }) { ch ->
                ChannelRow(
                    channel = ch,
                    networkName = directory.network(ch.networkId)?.name.orEmpty(),
                    usersText = numbers.format(ch.users),
                    checked = ch.key in picked,
                    added = ChannelDirectoryStore.isAdded(networks, ch),
                    onToggle = { onToggle(ch.key) },
                    initialFocus = ch.key == firstKey,
                )
                HorizontalDivider()
            }
            if (shown.size < channels.size) {
                item(key = "more:" + topic.id) {
                    TextButton(
                        onClick = { expanded = expanded + topic.id },
                        modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                    ) { Text(stringResource(R.string.setup_topic_show_all, channels.size)) }
                }
            }
        }
    }
}

/** [text] with each of [words] picked out wherever it appears, ignoring case. */
@Composable
private fun highlighted(text: String, words: List<String>): AnnotatedString {
    val color = MaterialTheme.colorScheme.primary
    return remember(text, words, color) {
        val lower = text.lowercase(Locale.ROOT)
        // Lowercasing can change the length, which would put the marks in the wrong place.
        if (words.isEmpty() || lower.length != text.length) return@remember AnnotatedString(text)
        buildAnnotatedString {
            append(text)
            for (w in words) {
                val word = w.lowercase(Locale.ROOT)
                if (word.isEmpty()) continue
                var at = lower.indexOf(word)
                while (at >= 0) {
                    addStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold), at, at + word.length)
                    at = lower.indexOf(word, at + word.length)
                }
            }
        }
    }
}

@Composable
private fun ChannelRow(
    channel: DirectoryChannel,
    networkName: String,
    usersText: String,
    checked: Boolean,
    added: Boolean,
    onToggle: () -> Unit,
    initialFocus: Boolean,
    highlight: List<String> = emptyList(),
) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (initialFocus) Modifier.tvInitialFocus() else Modifier)
            .focusHighlight(RoundedCornerShape(8.dp))
            .toggleable(value = checked || added, enabled = !added, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Checkbox(checked = checked || added, onCheckedChange = null, enabled = !added)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    highlighted(channel.name, highlight),
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    networkName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.setup_channel_users, usersText),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (added) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        stringResource(R.string.discover_added),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (channel.topic.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    channel.topic,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * The topics and channels pages, shared by first-run setup and the Find channels screen. The
 * caller supplies the button row.
 */
@Composable
fun ColumnScope.SuggestionsPages(
    step: SetupStep,
    state: DirectoryState,
    topics: List<String>,
    picked: List<String>,
    onToggleTopic: (String) -> Unit,
    onTogglePick: (String) -> Unit,
    onRetry: () -> Unit,
    stepLabel: String?,
    networks: List<NetworkProfile>,
    topSpace: Dp = 24.dp,
    buttons: @Composable RowScope.() -> Unit,
) {
    Column(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(Modifier.height(topSpace))
        if (step == SetupStep.CHANNELS) {
            SetupHeader(
                title = stringResource(R.string.setup_channels_title),
                subtitle = stringResource(R.string.setup_channels_subtitle),
                stepLabel = stepLabel,
            )
            val dir = (state as? DirectoryState.Ready)?.directory
            if (dir != null) {
                ChannelPicker(
                    directory = dir,
                    topicIds = topics,
                    picked = picked,
                    onToggle = onTogglePick,
                    networks = networks,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
        } else {
            SetupHeader(
                title = stringResource(R.string.setup_topics_title),
                subtitle = stringResource(R.string.setup_topics_subtitle),
                stepLabel = stepLabel,
            )
            Spacer(Modifier.height(20.dp))
            TopicPicker(
                state = state,
                selected = topics,
                onToggle = onToggleTopic,
                onRetry = onRetry,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            )
        }
    }
    CreditAndButtons(buttons)
}

/** The netsplit.de credit above a row of buttons, at the foot of a suggestions page. */
@Composable
fun ColumnScope.CreditAndButtons(buttons: @Composable RowScope.() -> Unit) {
    NetsplitCredit(Modifier.align(Alignment.CenterHorizontally))
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 24.dp, top = 4.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = buttons,
    )
}

private const val MIN_SEARCH = 2
private const val SEARCH_DELAY_MS = 400L

/** Results for the search box on Find channels. */
private data class SearchResults(
    val query: String = "",
    val channels: List<DirectoryChannel> = emptyList(),
    val networkNames: Map<String, String> = emptyMap(),
    val total: Int = 0,
    val next: Int? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
) {
    fun withPage(page: ChannelSearchPage) = copy(
        channels = (channels + page.channels).distinctBy { it.key },
        networkNames = networkNames + page.networks.associate { it.id to it.name },
        total = page.total,
        next = page.next,
        loading = false,
        failed = false,
    )
}

@Composable
private fun ChannelSearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val keyboard = LocalSoftwareKeyboardController.current
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(60)) },
        modifier = modifier.focusHighlight(RoundedCornerShape(4.dp)),
        singleLine = true,
        placeholder = { Text(stringResource(R.string.discover_search_hint)) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = if (value.isNotEmpty()) {
            {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.discover_search_clear))
                }
            }
        } else null,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
    )
}

/**
 * Search results with checkboxes, then a loading, empty, failed or load more footer. The next
 * page loads by itself when the footer scrolls into view.
 */
@Composable
private fun ColumnScope.SearchResultsPane(
    results: SearchResults,
    picked: List<String>,
    networks: List<NetworkProfile>,
    onToggle: (String) -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
) {
    val numbers = remember { NumberFormat.getIntegerInstance() }
    val words = remember(results.query) { results.query.split(' ').filter { it.isNotBlank() } }
    val listState = rememberLazyListState()
    val current by rememberUpdatedState(results)
    val loadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(listState) {
        snapshotFlow {
            val r = current
            r.next != null && !r.loading && !r.failed && r.channels.isNotEmpty() &&
                listState.layoutInfo.visibleItemsInfo.lastOrNull()?.key == "footer"
        }
            .distinctUntilChanged()
            .collect { ready -> if (ready) loadMore() }
    }
    LazyColumn(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        state = listState,
        contentPadding = PaddingValues(top = 12.dp, bottom = 8.dp),
    ) {
        if (results.channels.isNotEmpty()) {
            item(key = "count") {
                Text(
                    stringResource(R.string.discover_results_count, numbers.format(results.total)),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        items(results.channels, key = { it.key }) { ch ->
            ChannelRow(
                channel = ch,
                networkName = results.networkNames[ch.networkId].orEmpty(),
                usersText = numbers.format(ch.users),
                checked = ch.key in picked,
                added = ChannelDirectoryStore.isAdded(networks, ch),
                onToggle = { onToggle(ch.key) },
                initialFocus = false,
                highlight = words,
            )
            HorizontalDivider()
        }
        item(key = "footer") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when {
                    results.loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.discover_searching))
                    }
                    results.failed -> {
                        Text(stringResource(R.string.discover_search_failed), textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onRetry,
                            modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                        ) { Text(stringResource(R.string.list_retry)) }
                    }
                    results.channels.isEmpty() -> Text(
                        stringResource(R.string.discover_no_results),
                        textAlign = TextAlign.Center,
                    )
                    results.next != null -> OutlinedButton(
                        onClick = onLoadMore,
                        modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                    ) { Text(stringResource(R.string.discover_load_more)) }
                }
            }
        }
    }
}

/**
 * Find channels: search every channel gathered on hexdroid.org, or browse suggestions by topic,
 * then add the chosen channels to their networks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverChannelsScreen(
    networks: List<NetworkProfile>,
    onBack: () -> Unit,
    onJoin: (List<ChannelPick>) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dirState by ChannelDirectoryStore.state.collectAsState()
    var step by rememberSaveable { mutableStateOf(SetupStep.TOPICS) }
    var topics by rememberSaveable { mutableStateOf(listOf<String>()) }
    var picked by rememberSaveable { mutableStateOf(listOf<String>()) }
    var query by rememberSaveable { mutableStateOf("") }
    var retries by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf(SearchResults()) }

    val searchText = query.trim()
    val searching = searchText.length >= MIN_SEARCH

    LaunchedEffect(Unit) { ChannelDirectoryStore.request(context) }
    LaunchedEffect(searchText, retries) {
        if (searchText.length < MIN_SEARCH) {
            results = SearchResults()
            return@LaunchedEffect
        }
        results = results.copy(query = searchText, loading = true, failed = false)
        delay(SEARCH_DELAY_MS)
        val page = ChannelDirectoryStore.search(searchText)
        results = page?.let { SearchResults(query = searchText).withPage(it) } ?: SearchResults(query = searchText, failed = true)
    }
    val loadMore: () -> Unit = {
        val from = results.next
        val q = results.query
        if (from != null && !results.loading) {
            results = results.copy(loading = true, failed = false)
            scope.launch {
                val page = ChannelDirectoryStore.search(q, from)
                if (results.query == q) {
                    results = page?.let { results.withPage(it) } ?: results.copy(loading = false, failed = true)
                }
            }
        }
    }

    val goBack: () -> Unit = {
        when {
            searching -> query = ""
            step == SetupStep.CHANNELS -> step = SetupStep.TOPICS
            else -> onBack()
        }
    }
    BackHandler(enabled = searching || step == SetupStep.CHANNELS) { goBack() }

    val dir = (dirState as? DirectoryState.Ready)?.directory
    val picks = ChannelDirectoryStore.resolvePicks(picked)
    val joinLabel = stringResource(R.string.discover_join_count, picks.size)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.discover_title)) },
                navigationIcon = {
                    IconButton(onClick = goBack, modifier = Modifier.focusHighlight()) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ChannelSearchField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 8.dp),
            )
            if (searching) {
                SearchResultsPane(
                    results = results,
                    picked = picked,
                    networks = networks,
                    onToggle = { picked = picked.toggled(it) },
                    onRetry = { if (results.channels.isEmpty()) retries++ else loadMore() },
                    onLoadMore = loadMore,
                )
                CreditAndButtons {
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { onJoin(picks) },
                        enabled = picks.isNotEmpty(),
                        modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                    ) { Text(joinLabel) }
                }
            } else {
                SuggestionsPages(
                    step = step,
                    state = dirState,
                    topics = topics,
                    picked = picked,
                    onToggleTopic = { topics = topics.toggled(it) },
                    onTogglePick = { picked = picked.toggled(it) },
                    onRetry = { ChannelDirectoryStore.request(context) },
                    stepLabel = null,
                    networks = networks,
                    topSpace = 16.dp,
                ) {
                    Spacer(Modifier.weight(1f))
                    if (step == SetupStep.TOPICS) {
                        if (picks.isNotEmpty()) {
                            TextButton(
                                onClick = { onJoin(picks) },
                                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                            ) { Text(joinLabel) }
                            Spacer(Modifier.width(8.dp))
                        }
                        Button(
                            onClick = { step = SetupStep.CHANNELS },
                            enabled = dir != null && topics.isNotEmpty(),
                            modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                        ) { Text(stringResource(R.string.next)) }
                    } else {
                        Button(
                            onClick = { onJoin(picks) },
                            enabled = picks.isNotEmpty(),
                            modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                        ) { Text(joinLabel) }
                    }
                }
            }
        }
    }
}
