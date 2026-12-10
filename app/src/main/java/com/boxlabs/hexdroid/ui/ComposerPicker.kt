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

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.boxlabs.hexdroid.R

/** Pages of the message box's formatting and emoji sheet, in the order shown. */
enum class ComposerPickerTab { FORMAT, EMOJI }

/** Formatting applied to the whole of the next message: style toggles and mIRC colours. */
internal data class MessageFormat(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val reverse: Boolean = false,
    val fg: Int? = null,
    val bg: Int? = null,
) {
    val isActive: Boolean get() = bold || italic || underline || reverse || fg != null || bg != null
}

private const val BOLD = '\u0002'
private const val ITALIC = '\u001D'
private const val UNDERLINE = '\u001F'
private const val REVERSE = '\u0016'

/**
 * The message box button for [ComposerPickerSheet]: the formatting glyph, in the message's colour
 * while [format] is active, with a paperclip badge when the network takes uploads ([canUpload])
 * and a ring while a file is [uploading].
 */
@Composable
internal fun ComposerPickerIcon(format: MessageFormat, canUpload: Boolean, uploading: Boolean = false) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val formatTint = if (format.isActive) format.fg?.let { mircColor(it) } ?: MaterialTheme.colorScheme.primary else muted
    Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
        if (uploading) {
            CircularProgressIndicator(Modifier.fillMaxSize(), strokeWidth = 2.dp)
        }
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.FormatColorText,
                contentDescription = null,
                tint = formatTint,
                modifier = if (canUpload) Modifier.size(20.dp).align(Alignment.TopStart) else Modifier.size(22.dp),
            )
            if (canUpload) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 2.dp, y = 2.dp)
                        .size(14.dp)
                        .background(MaterialTheme.colorScheme.surface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.AttachFile,
                        contentDescription = null,
                        tint = muted,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

/**
 * Formatting and emoji for the message box, one page each, and file upload when [onUpload] is
 * given. Emoji go to [onPickEmoji].
 *
 * Formatting with no [initialTarget] sets [format] for the whole of the next message. With a
 * range of the box's text it edits that text instead: see [FormattingPanel].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ComposerPickerSheet(
    tab: ComposerPickerTab,
    onTabChange: (ComposerPickerTab) -> Unit,
    initialTarget: TextRange?,
    input: TextFieldValue,
    onInputChange: (TextFieldValue) -> Unit,
    format: MessageFormat,
    onFormatChange: (MessageFormat) -> Unit,
    onPickEmoji: (String) -> Unit,
    onUpload: (() -> Unit)?,
    uploading: Boolean,
    textStyle: TextStyle,
    onDismiss: () -> Unit,
) {
    var target by remember { mutableStateOf(initialTarget) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Insets go on the content, not the sheet, or the sheet bounces as the keyboard moves.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = 600.dp,
        contentWindowInsets = { WindowInsets(0) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            val tabs = ComposerPickerTab.entries
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SingleChoiceSegmentedButtonRow(Modifier.weight(1f)) {
                    tabs.forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = tab == t,
                            onClick = { onTabChange(t) },
                            shape = SegmentedButtonDefaults.itemShape(index = i, count = tabs.size),
                            modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
                            icon = {
                                Icon(
                                    imageVector = if (t == ComposerPickerTab.EMOJI) Icons.Default.EmojiEmotions else Icons.Default.FormatColorText,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                        ) {
                            Text(stringResource(if (t == ComposerPickerTab.EMOJI) R.string.composer_tab_emoji else R.string.composer_tab_format))
                        }
                    }
                }
                if (onUpload != null) {
                    FilledTonalIconButton(
                        onClick = onUpload,
                        enabled = !uploading,
                        modifier = Modifier.focusHighlight(CircleShape),
                    ) {
                        if (uploading) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.AttachFile, contentDescription = stringResource(R.string.chat_cd_upload_file))
                        }
                    }
                }
            }
            when (tab) {
                ComposerPickerTab.EMOJI -> EmojiGrid(
                    onPick = { emoji ->
                        // The emoji replaces any selection, so there is no range left to format.
                        target = null
                        onPickEmoji(emoji)
                    },
                )
                ComposerPickerTab.FORMAT -> FormattingPanel(
                    format = format,
                    onFormatChange = onFormatChange,
                    input = input,
                    target = target,
                    onEdit = { edited ->
                        target = edited.selection
                        onInputChange(edited)
                    },
                    textStyle = textStyle,
                    onDone = onDismiss,
                )
            }
        }
    }
}

/**
 * The formatting page: a preview, style chips, text and background colour tabs, and the 99-colour
 * mIRC grid.
 *
 * With no [target] the controls set [format]; tapping the active swatch clears it. With a [target]
 * range they edit [input] there through [onEdit]: styles toggle around the range, and a colour
 * wraps it and closes the sheet. An empty range formats what is typed next at the cursor.
 */
@Composable
private fun FormattingPanel(
    format: MessageFormat,
    onFormatChange: (MessageFormat) -> Unit,
    input: TextFieldValue,
    target: TextRange?,
    onEdit: (TextFieldValue) -> Unit,
    textStyle: TextStyle,
    onDone: () -> Unit,
) {
    var colorMode by rememberSaveable { mutableIntStateOf(0) } // 0 = text, 1 = background
    val len = input.text.length
    val ranged = target?.let { input.copy(selection = TextRange(it.start.coerceIn(0, len), it.end.coerceIn(0, len))) }
    val hasSelection = ranged != null && !ranged.selection.collapsed

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (ranged != null) {
            Text(
                stringResource(if (hasSelection) R.string.chat_fmt_applies_selection else R.string.chat_fmt_applies_next),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // Preview: the selected text as it will look, or sample text in the message's format.
        val sample = stringResource(R.string.chat_font_preview)
        val preview: AnnotatedString? = when {
            ranged == null -> buildAnnotatedString {
                val style = MircStyleState(
                    fg = format.fg,
                    bg = format.bg,
                    bold = format.bold,
                    italic = format.italic,
                    underline = format.underline,
                    reverse = format.reverse,
                )
                withStyle(style.toSpanStyle()) { append(sample) }
            }
            hasSelection -> selectionPreview(ranged)
            else -> null
        }
        if (preview != null) {
            Surface(
                tonalElevation = 1.dp,
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(text = preview, modifier = Modifier.padding(12.dp), style = textStyle, maxLines = 4)
            }
        }

        // Style chips: B / I / U / Rev.
        @Composable
        fun StyleChip(code: Char, on: Boolean, onToggle: () -> Unit, label: @Composable () -> Unit) {
            FilterChip(
                selected = if (ranged != null) isWrapped(ranged, code) else on,
                onClick = { if (ranged != null) onEdit(toggleFormat(ranged, code)) else onToggle() },
                label = label,
                modifier = Modifier.focusHighlight(RoundedCornerShape(8.dp)),
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StyleChip(BOLD, format.bold, { onFormatChange(format.copy(bold = !format.bold)) }) {
                Text(stringResource(R.string.chat_fmt_bold), fontWeight = FontWeight.Bold)
            }
            StyleChip(ITALIC, format.italic, { onFormatChange(format.copy(italic = !format.italic)) }) {
                Text(stringResource(R.string.chat_fmt_italic), fontStyle = FontStyle.Italic)
            }
            StyleChip(UNDERLINE, format.underline, { onFormatChange(format.copy(underline = !format.underline)) }) {
                Text(stringResource(R.string.chat_fmt_underline), textDecoration = TextDecoration.Underline)
            }
            StyleChip(REVERSE, format.reverse, { onFormatChange(format.copy(reverse = !format.reverse)) }) {
                Text(stringResource(R.string.chat_fmt_reverse))
            }
            Spacer(Modifier.weight(1f))
            // The message's colours; tapping one clears it.
            if (ranged == null) {
                format.fg?.let { code ->
                    val fgCol = mircColor(code) ?: Color.Gray
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = fgCol,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(28.dp)
                            .focusHighlight(CircleShape)
                            .clickable { onFormatChange(format.copy(fg = null)) },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.chat_fmt_colour),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (fgCol.luminance() > 0.4f) Color.Black else Color.White,
                            )
                        }
                    }
                }
                format.bg?.let { code ->
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = mircColor(code) ?: Color.Gray,
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(28.dp)
                            .focusHighlight(CircleShape)
                            .clickable { onFormatChange(format.copy(bg = null)) },
                    ) {}
                }
            }
        }

        // Text / background colour selector.
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ColourModeTab(
                selected = colorMode == 0,
                label = stringResource(R.string.chat_text_colour),
                code = if (ranged == null) format.fg else null,
                onClick = { colorMode = 0 },
                modifier = Modifier.weight(1f),
            )
            ColourModeTab(
                selected = colorMode == 1,
                label = stringResource(R.string.chat_bg_colour),
                code = if (ranged == null) format.bg else null,
                onClick = { colorMode = 1 },
                modifier = Modifier.weight(1f),
            )
        }

        // Colour grid in the standard mIRC layout: codes 0-15, then 16-87 as a 6x12 spectrum
        // (dark to light, red through pink), then the 88-98 greyscale ramp.
        val activeSel = if (ranged != null) null else if (colorMode == 0) format.fg else format.bg

        @Composable
        fun ColorSwatch(code: Int, modifier: Modifier = Modifier) {
            val col = mircColor(code) ?: return
            val isSelected = activeSel == code
            Box(
                modifier = modifier
                    .background(col)
                    .then(if (isSelected) Modifier.border(2.dp, Color.White) else Modifier)
                    .focusHighlight(RoundedCornerShape(4.dp))
                    .clickable {
                        if (ranged != null) {
                            onEdit(
                                colourFormat(
                                    ranged,
                                    fg = if (colorMode == 0) code else null,
                                    bg = if (colorMode == 1) code else null,
                                )
                            )
                            onDone()
                        } else if (colorMode == 0) {
                            onFormatChange(format.copy(fg = if (format.fg == code) null else code))
                        } else {
                            onFormatChange(format.copy(bg = if (format.bg == code) null else code))
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (isSelected) {
                    // Filled marker, visible on light and dark swatches.
                    Box(
                        Modifier
                            .size(7.dp)
                            .background(
                                if (col.luminance() > 0.45f) Color(0xB3000000) else Color(0xCCFFFFFF),
                                CircleShape,
                            )
                    )
                }
            }
        }

        Column {
            Row(Modifier.fillMaxWidth()) {
                for (code in 0 until 16) {
                    ColorSwatch(code, Modifier.weight(1f).aspectRatio(1f))
                }
            }
            Spacer(Modifier.height(2.dp))
            for (row in 0 until 6) {
                Row(Modifier.fillMaxWidth()) {
                    for (col in 0 until 12) {
                        ColorSwatch(16 + row * 12 + col, Modifier.weight(1f).aspectRatio(0.85f))
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
            Row(Modifier.fillMaxWidth()) {
                for (code in 88 until MIRC_COLOR_COUNT) {
                    ColorSwatch(code, Modifier.weight(1f).aspectRatio(1f))
                }
                // Pad to the 16-column width so the greys stay the size of the first row.
                val greyPad = 16 - (MIRC_COLOR_COUNT - 88)
                if (greyPad > 0) Spacer(Modifier.weight(greyPad.toFloat()))
            }
        }

        if (activeSel != null) {
            val hexStr = "#%06X".format(MIRC_PALETTE.getOrNull(activeSel)?.and(0xFFFFFF) ?: 0)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(18.dp)
                        .background(mircColor(activeSel) ?: Color.Gray, RoundedCornerShape(4.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(4.dp))
                )
                Text(
                    "Code $activeSel  $hexStr",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = { if (ranged != null) onEdit(clearFormat(ranged)) else onFormatChange(MessageFormat()) },
                modifier = Modifier.weight(1f).focusHighlight(RoundedCornerShape(50)),
            ) { Text(stringResource(R.string.chat_clear_all)) }
            Button(
                onClick = onDone,
                modifier = Modifier.weight(1f).focusHighlight(RoundedCornerShape(50)),
            ) { Text(stringResource(R.string.done)) }
        }
    }
}

/** Text or background colour tab, with the colour chosen for it when there is one. */
@Composable
private fun ColourModeTab(
    selected: Boolean,
    label: String,
    code: Int?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .focusHighlight(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                Modifier
                    .size(16.dp)
                    .background(code?.let { mircColor(it) } ?: Color(0xFF888888), CircleShape)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (code != null) {
                Text(
                    "#%06X".format(MIRC_PALETTE.getOrNull(code)?.and(0xFFFFFF) ?: 0),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The selected text of [v] styled as the message box shows it. */
private fun selectionPreview(v: TextFieldValue): AnnotatedString {
    val shown = MircInputTransformation().filter(AnnotatedString(v.text))
    val from = shown.offsetMapping.originalToTransformed(v.selection.min)
    val to = shown.offsetMapping.originalToTransformed(v.selection.max)
    return shown.text.subSequence(from, to)
}

/** True when the selection of [v] is wrapped in [code], as [toggleFormat] would unwrap it. */
private fun isWrapped(v: TextFieldValue, code: Char): Boolean {
    val t = v.text
    val s = v.selection.min
    val e = v.selection.max
    if (s == e) return false
    if (s > 0 && e < t.length && t[s - 1] == code && t[e] == code) return true
    val inner = t.substring(s, e)
    return inner.length >= 2 && inner.first() == code && inner.last() == code
}
