package com.patitahub.app.feature.mypets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.model.ReminderKind
import com.patitahub.app.core.model.ReminderRepeat
import com.patitahub.app.feature.business.CenteredLoading
import com.patitahub.app.feature.business.ErrorText
import com.patitahub.app.feature.business.ErrorWithRetry
import com.patitahub.app.feature.business.MessageBlock
import com.patitahub.app.feature.credits.formatDateTime
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun ReminderEditScreen(
    onDone: () -> Unit,
    viewModel: ReminderEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.finished) { if (state.finished) onDone() }

    val title = stringResource(
        if (state.isEditing) R.string.reminder_edit_title_edit else R.string.reminder_edit_title_new,
    )
    Scaffold(topBar = { BackTopAppBar(title, onBack = onDone) }) { padding ->
        val loadError = state.loadError
        when {
            state.isLoading -> CenteredLoading(Modifier.padding(padding))
            loadError != null -> ErrorWithRetry(loadError, viewModel::retry, Modifier.padding(padding))
            state.notFound ->
                MessageBlock(null, stringResource(R.string.reminder_edit_not_found), Modifier.padding(padding))
            else -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ReminderForm(state, viewModel)
                state.saveError?.let { ErrorText(it.message()) }
                Button(
                    onClick = viewModel::save,
                    enabled = state.canSave,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.reminder_edit_save))
                    }
                }
                if (state.isEditing) {
                    TextButton(
                        onClick = { confirmDelete = true },
                        enabled = !state.busy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(R.string.reminder_edit_delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            text = { Text(stringResource(R.string.reminder_edit_delete_confirm)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) {
                    Text(stringResource(R.string.reminder_edit_delete_yes), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.reminder_edit_dialog_cancel))
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderForm(state: ReminderEditUiState, viewModel: ReminderEditViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.reminder_edit_kind), style = MaterialTheme.typography.titleSmall)
        ChipFlow {
            ReminderKind.entries.forEach { kind ->
                FilterChip(
                    selected = state.kind == kind,
                    onClick = { viewModel.onKindChange(kind) },
                    label = { Text(stringResource(kind.labelRes())) },
                )
            }
        }
        if (state.showErrors && state.kindMissing) ErrorText(stringResource(R.string.reminder_edit_kind_error))
    }

    val titleError = state.showErrors && state.titleTooLong
    OutlinedTextField(
        value = state.title,
        onValueChange = viewModel::onTitleChange,
        label = { Text(stringResource(R.string.reminder_edit_name)) },
        placeholder = { Text(stringResource(R.string.reminder_edit_name_hint)) },
        isError = titleError,
        supportingText = {
            Text(
                if (titleError) {
                    stringResource(R.string.reminder_edit_name_error, REMINDER_TITLE_MAX)
                } else {
                    stringResource(R.string.reminder_edit_counter, state.title.length, REMINDER_TITLE_MAX)
                },
            )
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )

    DueAtField(state, viewModel)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.reminder_edit_repeat), style = MaterialTheme.typography.titleSmall)
        ChipFlow {
            ReminderRepeat.entries.forEach { repeat ->
                FilterChip(
                    selected = state.repeat == repeat,
                    onClick = { viewModel.onRepeatChange(repeat) },
                    label = { Text(stringResource(repeat.labelRes())) },
                )
            }
        }
    }

    val notesError = state.showErrors && state.notesTooLong
    OutlinedTextField(
        value = state.notes,
        onValueChange = viewModel::onNotesChange,
        label = { Text(stringResource(R.string.reminder_edit_notes)) },
        isError = notesError,
        supportingText = {
            Text(
                if (notesError) {
                    stringResource(R.string.reminder_edit_notes_error, REMINDER_NOTES_MAX)
                } else {
                    stringResource(R.string.reminder_edit_counter, state.notes.length, REMINDER_NOTES_MAX)
                },
            )
        },
        minLines = 3,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(content: @Composable () -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) { content() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DueAtField(state: ReminderEditUiState, viewModel: ReminderEditViewModel) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    val local = state.dueAt.atZone(state.zone)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.reminder_edit_when), style = MaterialTheme.typography.titleSmall)
        Text(formatDateTime(state.dueAt, state.zone), style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { showDate = true }) { Text(stringResource(R.string.reminder_edit_date)) }
            OutlinedButton(onClick = { showTime = true }) { Text(stringResource(R.string.reminder_edit_time)) }
        }
        if (state.showErrors && state.dueInPast) ErrorText(stringResource(R.string.reminder_edit_past_error))
    }

    if (showDate) {
        val todayMillis = state.now.atZone(state.zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = local.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                // En alta solo desde hoy; en edición se puede dejar la fecha vieja.
                override fun isSelectableDate(utcTimeMillis: Long) = state.isEditing || utcTimeMillis >= todayMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        viewModel.onDateChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showDate = false
                }) { Text(stringResource(R.string.reminder_edit_dialog_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.reminder_edit_dialog_cancel)) }
            },
        ) { DatePicker(state = pickerState) }
    }

    if (showTime) {
        val pickerState = rememberTimePickerState(initialHour = local.hour, initialMinute = local.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.onTimeChange(pickerState.hour, pickerState.minute)
                    showTime = false
                }) { Text(stringResource(R.string.reminder_edit_dialog_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.reminder_edit_dialog_cancel)) }
            },
            text = { TimePicker(state = pickerState) },
        )
    }
}
