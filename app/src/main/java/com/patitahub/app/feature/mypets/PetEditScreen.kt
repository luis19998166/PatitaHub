package com.patitahub.app.feature.mypets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.rememberDatePickerState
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
import com.patitahub.app.core.model.PetSex
import com.patitahub.app.core.model.Species
import com.patitahub.app.feature.business.CenteredLoading
import com.patitahub.app.feature.business.ErrorText
import com.patitahub.app.feature.business.ErrorWithRetry
import com.patitahub.app.feature.business.MessageBlock
import com.patitahub.app.feature.business.PhotoField
import com.patitahub.app.feature.lostpets.label
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val BIRTH_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
fun PetEditScreen(
    onBack: () -> Unit,
    onSaved: (petId: String) -> Unit,
    onDeleted: () -> Unit,
    viewModel: PetEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.savedId) { state.savedId?.let(onSaved) }
    LaunchedEffect(state.deleted) { if (state.deleted) onDeleted() }

    val title = stringResource(if (state.isNew) R.string.pet_edit_title_new else R.string.pet_edit_title_edit)
    Scaffold(topBar = { BackTopAppBar(title, onBack = onBack) }) { padding ->
        val loadError = state.loadError
        when {
            state.isLoading -> CenteredLoading(Modifier.padding(padding))
            loadError != null -> ErrorWithRetry(loadError, onRetry = viewModel::retry, modifier = Modifier.padding(padding))
            state.notFound -> MessageBlock(null, stringResource(R.string.pet_edit_not_found), Modifier.padding(padding))
            else -> PetForm(state, viewModel, Modifier.padding(padding))
        }
    }
}

@Composable
private fun PetForm(state: PetEditUiState, viewModel: PetEditViewModel, modifier: Modifier) {
    var confirmDelete by remember { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        PhotoField(
            label = stringResource(R.string.pet_edit_photo),
            photoUrl = state.photoKey?.let(viewModel::mediaUrl),
            isUploading = state.isUploading,
            error = state.photoError,
            onPicked = viewModel::onPhotoPicked,
            onRemove = viewModel::removePhoto,
            aspectRatio = 1f,
        )

        val nameError = state.showErrors && !state.nameValid
        OutlinedTextField(
            value = state.name,
            onValueChange = viewModel::onNameChange,
            label = { Text(stringResource(R.string.pet_edit_name)) },
            isError = nameError,
            supportingText = if (nameError) {
                { Text(stringResource(R.string.pet_edit_name_error)) }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.pet_edit_species), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Species.entries.forEach { species ->
                    FilterChip(
                        selected = state.species == species,
                        onClick = { viewModel.onSpeciesChange(species) },
                        label = { Text(species.label()) },
                    )
                }
            }
            if (state.showErrors && state.speciesMissing) ErrorText(stringResource(R.string.pet_edit_species_error))
        }

        val breedError = state.showErrors && !state.breedValid
        OutlinedTextField(
            value = state.breed,
            onValueChange = viewModel::onBreedChange,
            label = { Text(stringResource(R.string.pet_edit_breed)) },
            isError = breedError,
            supportingText = if (breedError) {
                { Text(stringResource(R.string.pet_edit_breed_error)) }
            } else {
                null
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.pet_edit_sex), style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PetSex.entries.forEach { sex ->
                    FilterChip(
                        selected = state.sex == sex,
                        onClick = { viewModel.onSexChange(sex) },
                        label = { Text(stringResource(sex.labelRes())) },
                    )
                }
            }
        }

        BirthDateField(state, viewModel)

        val notesError = state.showErrors && !state.notesValid
        OutlinedTextField(
            value = state.notes,
            onValueChange = viewModel::onNotesChange,
            label = { Text(stringResource(R.string.pet_edit_notes)) },
            isError = notesError,
            supportingText = {
                Text(
                    if (notesError) {
                        stringResource(R.string.pet_edit_notes_error)
                    } else {
                        stringResource(R.string.pet_edit_counter, state.notes.length, PET_NOTES_MAX)
                    },
                )
            },
            minLines = 3,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )

        state.saveError?.let { ErrorText(it.message()) }

        Button(
            onClick = viewModel::save,
            enabled = state.canSave,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text(stringResource(R.string.pet_edit_save))
            }
        }

        if (!state.isNew) {
            OutlinedButton(
                onClick = { confirmDelete = true },
                enabled = state.canSave,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.pet_edit_delete), color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.pet_edit_delete_title)) },
            text = { Text(stringResource(R.string.pet_edit_delete_confirm, state.trimmedName)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; viewModel.delete() }) {
                    Text(stringResource(R.string.pet_edit_delete_yes), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.pet_edit_dialog_cancel)) }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDateField(state: PetEditUiState, viewModel: PetEditViewModel) {
    var showPicker by remember { mutableStateOf(false) }
    val birth = state.birthDate

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.pet_edit_birth), style = MaterialTheme.typography.titleSmall)
        Text(
            birth?.let { BIRTH_FORMAT.format(it) } ?: stringResource(R.string.pet_edit_birth_none),
            style = MaterialTheme.typography.bodyLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { showPicker = true }) { Text(stringResource(R.string.pet_edit_birth_pick)) }
            if (birth != null) {
                OutlinedButton(onClick = { viewModel.onBirthDateChange(null) }) {
                    Text(stringResource(R.string.pet_edit_birth_clear))
                }
            }
        }
        if (state.showErrors && state.birthInFuture) ErrorText(stringResource(R.string.pet_edit_birth_future))
    }

    if (showPicker) {
        val todayMillis = state.today.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (birth ?: state.today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        viewModel.onBirthDateChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showPicker = false
                }) { Text(stringResource(R.string.pet_edit_dialog_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.pet_edit_dialog_cancel)) }
            },
        ) { DatePicker(state = pickerState) }
    }
}
