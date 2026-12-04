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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.boxlabs.hexdroid.R
import com.boxlabs.hexdroid.data.BackupCrypto

/** A passphrase field with a button to show or hide what is typed. */
@Composable
private fun PassphraseField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    shown: Boolean,
    onToggleShown: () -> Unit,
    isError: Boolean,
    supportingText: (@Composable () -> Unit)?,
    imeAction: ImeAction,
    onIme: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        keyboardActions = KeyboardActions(onNext = { onIme() }, onDone = { onIme() }),
        trailingIcon = {
            IconButton(onClick = onToggleShown, modifier = Modifier.focusHighlight(CircleShape)) {
                Icon(
                    if (shown) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = stringResource(if (shown) R.string.passphrase_hide else R.string.passphrase_show),
                )
            }
        },
        isError = isError,
        supportingText = supportingText,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Asks whether the backup should carry the passwords, and for the passphrase that guards them. */
@Composable
fun ExportBackupDialog(onExport: (passphrase: String?) -> Unit, onDismiss: () -> Unit) {
    var include by remember { mutableStateOf(false) }
    var pass by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val tooShort = pass.length < BackupCrypto.MIN_PASSPHRASE_LENGTH
    val mismatch = repeat != pass
    val ok = !include || (!tooShort && !mismatch)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_export_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.backup_include_passwords))
                        Text(
                            stringResource(R.string.backup_include_passwords_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = include,
                        onCheckedChange = { include = it },
                        modifier = Modifier.focusHighlight(RoundedCornerShape(16.dp)),
                    )
                }
                if (include) {
                    PassphraseField(
                        value = pass,
                        onValueChange = { pass = it },
                        label = stringResource(R.string.backup_passphrase),
                        shown = shown,
                        onToggleShown = { shown = !shown },
                        isError = pass.isNotEmpty() && tooShort,
                        supportingText = { Text(stringResource(R.string.backup_passphrase_short, BackupCrypto.MIN_PASSPHRASE_LENGTH)) },
                        imeAction = ImeAction.Next,
                        onIme = { focus.moveFocus(FocusDirection.Down) },
                    )
                    PassphraseField(
                        value = repeat,
                        onValueChange = { repeat = it },
                        label = stringResource(R.string.backup_passphrase_confirm),
                        shown = shown,
                        onToggleShown = { shown = !shown },
                        isError = repeat.isNotEmpty() && mismatch,
                        supportingText = if (repeat.isNotEmpty() && mismatch) {
                            { Text(stringResource(R.string.backup_passphrase_mismatch)) }
                        } else null,
                        imeAction = ImeAction.Done,
                        onIme = { if (ok) onExport(pass) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onExport(if (include) pass else null) },
                enabled = ok,
                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
            ) { Text(stringResource(R.string.backup_export_action)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.focusHighlight(RoundedCornerShape(50))) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

/** Asks for the passphrase of a backup's passwords, or to restore without them. */
@Composable
fun RestorePassphraseDialog(
    wrong: Boolean,
    onRestore: (String) -> Unit,
    onRestoreWithout: () -> Unit,
    onDismiss: () -> Unit,
) {
    var pass by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.restore_passphrase_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.restore_passphrase_body))
                PassphraseField(
                    value = pass,
                    onValueChange = { pass = it },
                    label = stringResource(R.string.backup_passphrase),
                    shown = shown,
                    onToggleShown = { shown = !shown },
                    isError = wrong,
                    supportingText = if (wrong) {
                        { Text(stringResource(R.string.restore_passphrase_wrong)) }
                    } else null,
                    imeAction = ImeAction.Done,
                    onIme = { if (pass.isNotEmpty()) onRestore(pass) },
                )
                TextButton(onClick = onRestoreWithout, modifier = Modifier.focusHighlight(RoundedCornerShape(50))) {
                    Text(stringResource(R.string.restore_without_passwords))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onRestore(pass) },
                enabled = pass.isNotEmpty(),
                modifier = Modifier.focusHighlight(RoundedCornerShape(50)),
            ) { Text(stringResource(R.string.restore_with_passwords)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.focusHighlight(RoundedCornerShape(50))) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
