package com.patitahub.app.feature.lostpets

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.Species
import com.patitahub.app.feature.business.ErrorText
import com.patitahub.app.feature.business.LocationNotice
import com.patitahub.app.feature.business.LocationPickerMap
import com.patitahub.app.feature.business.PhotoField
import com.patitahub.app.feature.credits.formatDateTime
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message
import java.time.Instant
import java.time.ZoneOffset

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

@Composable
fun PostCreateScreen(
    kind: PostKind,
    onBack: () -> Unit,
    onPublished: (postId: String) -> Unit,
    viewModel: PostCreateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result -> viewModel.onLocationPermissionResult(result.values.any { it }) }

    LaunchedEffect(state.publishedId) { state.publishedId?.let(onPublished) }

    val title = stringResource(
        if (kind == PostKind.LOST) R.string.post_create_title_lost else R.string.post_create_title_adoption,
    )
    Scaffold(topBar = { BackTopAppBar(title, onBack = onBack) }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PhotoField(
                    label = stringResource(R.string.post_create_photo),
                    photoUrl = state.photoKey?.let(viewModel::mediaUrl),
                    isUploading = state.isUploading,
                    error = state.photoError,
                    onPicked = viewModel::onPhotoPicked,
                    onRemove = viewModel::removePhoto,
                )
                if (state.showErrors && state.photoMissing) ErrorText(stringResource(R.string.post_create_photo_error))
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.post_create_species), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Species.entries.forEach { species ->
                        FilterChip(
                            selected = state.species == species,
                            onClick = { viewModel.onSpeciesChange(species) },
                            label = { Text(species.label()) },
                        )
                    }
                }
                if (state.showErrors && state.speciesMissing) ErrorText(stringResource(R.string.post_create_species_error))
            }

            val nameError = state.showErrors && !state.nameValid
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::onNameChange,
                label = {
                    Text(stringResource(if (state.isLost) R.string.post_create_name_lost else R.string.post_create_name_adoption))
                },
                isError = nameError,
                supportingText = if (nameError) {
                    {
                        Text(
                            stringResource(
                                if (state.isLost) R.string.post_create_name_lost_error else R.string.post_create_name_adoption_error,
                            ),
                        )
                    }
                } else {
                    null
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )

            if (state.isLost) {
                LostAtField(state, viewModel)
            } else {
                val reasonError = state.showErrors && !state.reasonValid
                OutlinedTextField(
                    value = state.reason,
                    onValueChange = viewModel::onReasonChange,
                    label = { Text(stringResource(R.string.post_create_reason)) },
                    isError = reasonError,
                    supportingText = {
                        if (reasonError) {
                            Text(stringResource(R.string.post_create_reason_error))
                        } else {
                            Text(stringResource(R.string.post_create_counter, state.reason.length, POST_REASON_MAX))
                        }
                    },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.approxAge,
                    onValueChange = viewModel::onApproxAgeChange,
                    label = { Text(stringResource(R.string.post_create_age)) },
                    placeholder = { Text(stringResource(R.string.post_create_age_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = state.description,
                onValueChange = viewModel::onDescriptionChange,
                label = { Text(stringResource(R.string.post_create_description)) },
                supportingText = {
                    Text(stringResource(R.string.post_create_counter, state.description.length, POST_DESCRIPTION_MAX))
                },
                minLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.post_create_location), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(
                        if (state.isLost) R.string.post_create_location_hint_lost else R.string.post_create_location_hint_adoption,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LocationPickerMap(
                    center = state.center,
                    recenterVersion = state.recenterVersion,
                    config = state.config,
                    onCenterChange = viewModel::onCenterChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(16.dp)),
                )
                OutlinedButton(
                    onClick = {
                        if (viewModel.hasLocationPermission()) {
                            viewModel.useMyLocation()
                        } else {
                            permissionLauncher.launch(LOCATION_PERMISSIONS)
                        }
                    },
                    enabled = !state.isLocating,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isLocating) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(stringResource(R.string.biz_edit_locating), Modifier.padding(start = 8.dp))
                    } else {
                        Text(stringResource(R.string.biz_edit_use_my_location))
                    }
                }
                state.locationNotice?.let {
                    Text(
                        stringResource(
                            when (it) {
                                LocationNotice.NO_PERMISSION -> R.string.biz_edit_no_permission
                                LocationNotice.UNAVAILABLE -> R.string.biz_edit_location_unavailable
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.showErrors && !state.inZone) ErrorText(stringResource(R.string.post_create_outside_zone))
            }

            CostBlock(state)
            state.publishError?.let { ErrorText(it.message()) }

            val cost = state.cost
            Button(
                onClick = viewModel::publish,
                enabled = state.canPublish,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (state.isPublishing) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        when {
                            cost == null -> stringResource(R.string.post_create_publish_plain)
                            cost == 1 -> stringResource(R.string.post_create_publish_one)
                            else -> stringResource(R.string.post_create_publish, cost)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CostBlock(state: PostCreateUiState) {
    val cost = state.cost
    val balance = state.balance
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (cost != null && balance != null) {
            Text(
                if (cost == 1) {
                    stringResource(R.string.post_create_cost_one, balance)
                } else {
                    stringResource(R.string.post_create_cost, cost, balance)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (state.insufficientCredits) ErrorText(stringResource(R.string.post_create_insufficient))
        }
        if (state.costError != null) {
            Text(
                stringResource(R.string.post_create_cost_load_error),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LostAtField(state: PostCreateUiState, viewModel: PostCreateViewModel) {
    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    val local = state.lostAt.atZone(state.zone)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.post_create_lost_at), style = MaterialTheme.typography.titleSmall)
        Text(formatDateTime(state.lostAt, state.zone), style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { showDate = true }) { Text(stringResource(R.string.post_create_change_date)) }
            OutlinedButton(onClick = { showTime = true }) { Text(stringResource(R.string.post_create_change_time)) }
        }
        if (state.showErrors && state.lostAtInFuture) ErrorText(stringResource(R.string.post_create_lost_at_future))
    }

    if (showDate) {
        val todayMillis = state.now.atZone(state.zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = local.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        viewModel.onLostDateChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    showDate = false
                }) { Text(stringResource(R.string.post_create_dialog_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.post_create_dialog_cancel)) }
            },
        ) { DatePicker(state = pickerState) }
    }

    if (showTime) {
        val pickerState = rememberTimePickerState(initialHour = local.hour, initialMinute = local.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showTime = false },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.onLostTimeChange(pickerState.hour, pickerState.minute)
                    showTime = false
                }) { Text(stringResource(R.string.post_create_dialog_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showTime = false }) { Text(stringResource(R.string.post_create_dialog_cancel)) }
            },
            text = { TimePicker(state = pickerState) },
        )
    }
}
