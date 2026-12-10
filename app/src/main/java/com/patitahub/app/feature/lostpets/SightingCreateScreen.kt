package com.patitahub.app.feature.lostpets

import android.Manifest
import android.widget.Toast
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.feature.business.CenteredLoading
import com.patitahub.app.feature.business.ErrorText
import com.patitahub.app.feature.business.ErrorWithRetry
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
fun SightingCreateScreen(
    postId: String,
    onDone: () -> Unit,
    viewModel: SightingCreateViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result -> viewModel.onLocationPermissionResult(result.values.any { it }) }

    LaunchedEffect(postId) { viewModel.start(postId) }

    val thanks = stringResource(R.string.sighting_thanks, state.post?.ownerName.orEmpty())
    LaunchedEffect(state.done) {
        if (state.done) {
            Toast.makeText(context, thanks, Toast.LENGTH_LONG).show()
            onDone()
        }
    }

    var showDate by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }

    Scaffold(topBar = { BackTopAppBar(stringResource(R.string.sighting_title), onBack = onDone) }) { padding ->
        val post = state.post
        when {
            state.isLoading -> CenteredLoading(Modifier.padding(padding))
            state.loadError != null -> ErrorWithRetry(state.loadError!!, viewModel::load, Modifier.padding(padding))
            post == null || !state.canSight -> Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    stringResource(R.string.sighting_unavailable),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Button(onClick = onDone) { Text(stringResource(R.string.sighting_back)) }
            }
            else -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = viewModel.mediaUrl(post.photoKey),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
                    )
                    Column {
                        Text(
                            stringResource(R.string.sighting_for),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(postTitle(post.petName, post.species, post.kind), style = MaterialTheme.typography.titleMedium)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PhotoField(
                        label = stringResource(R.string.sighting_photo_label),
                        photoUrl = state.photoKey?.let(viewModel::mediaUrl),
                        isUploading = state.isUploading,
                        error = state.photoError,
                        onPicked = viewModel::onPhotoPicked,
                        onRemove = viewModel::removePhoto,
                    )
                    if (state.photoMissing && !state.isUploading) ErrorText(stringResource(R.string.sighting_photo_required))
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.sighting_location_title), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.sighting_location_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LocationPickerMap(
                        center = state.center,
                        recenterVersion = state.recenterVersion,
                        config = state.config,
                        onCenterChange = viewModel::onCenterChange,
                        modifier = Modifier.fillMaxWidth().height(320.dp).clip(RoundedCornerShape(16.dp)),
                    )
                    OutlinedButton(
                        onClick = {
                            if (viewModel.hasLocationPermission()) viewModel.useMyLocation() else permissionLauncher.launch(LOCATION_PERMISSIONS)
                        },
                        enabled = !state.isLocating,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (state.isLocating) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text(stringResource(R.string.sighting_locating), Modifier.padding(start = 8.dp))
                        } else {
                            Text(stringResource(R.string.sighting_use_my_location))
                        }
                    }
                    state.locationNotice?.let {
                        Text(
                            stringResource(
                                when (it) {
                                    LocationNotice.NO_PERMISSION -> R.string.sighting_no_permission
                                    LocationNotice.UNAVAILABLE -> R.string.sighting_location_unavailable
                                },
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (state.zoneError) ErrorText(stringResource(R.string.sighting_outside_zone))
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.sighting_when_title), style = MaterialTheme.typography.titleSmall)
                    Text(formatDateTime(state.seenAt, viewModel.zone), style = MaterialTheme.typography.bodyLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showDate = true }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.sighting_pick_date))
                        }
                        OutlinedButton(onClick = { showTime = true }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.sighting_pick_time))
                        }
                    }
                    if (state.dateError) ErrorText(stringResource(R.string.sighting_future_error))
                }

                OutlinedTextField(
                    value = state.comment,
                    onValueChange = viewModel::onCommentChange,
                    label = { Text(stringResource(R.string.sighting_comment_label)) },
                    supportingText = {
                        Text(stringResource(R.string.sighting_comment_counter, state.comment.length, SIGHTING_COMMENT_MAX))
                    },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )

                state.sendError?.let { ErrorText(it.message()) }

                Button(
                    onClick = viewModel::send,
                    enabled = state.canSend,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isSending) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.sighting_send))
                    }
                }
            }
        }
    }

    if (showDate) {
        DateDialog(
            current = state.seenAt,
            zone = viewModel.zone,
            onDismiss = { showDate = false },
            onPicked = { utcMillis ->
                showDate = false
                val local = state.seenAt.atZone(viewModel.zone)
                viewModel.onSeenAtChange(combineDateTime(utcMillis, local.hour, local.minute, viewModel.zone))
            },
        )
    }
    if (showTime) {
        TimeDialog(
            current = state.seenAt,
            zone = viewModel.zone,
            onDismiss = { showTime = false },
            onPicked = { hour, minute ->
                showTime = false
                val day = state.seenAt.atZone(viewModel.zone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant()
                viewModel.onSeenAtChange(combineDateTime(day.toEpochMilli(), hour, minute, viewModel.zone))
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(current: Instant, zone: java.time.ZoneId, onDismiss: () -> Unit, onPicked: (Long) -> Unit) {
    val localDate = current.atZone(zone).toLocalDate()
    val todayUtc = java.time.LocalDate.now(zone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtc
        },
    )
    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { pickerState.selectedDateMillis?.let(onPicked) ?: onDismiss() },
            ) { Text(stringResource(R.string.sighting_dialog_ok)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.sighting_dialog_cancel)) } },
    ) { DatePicker(state = pickerState) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(current: Instant, zone: java.time.ZoneId, onDismiss: () -> Unit, onPicked: (Int, Int) -> Unit) {
    val local = current.atZone(zone)
    val pickerState = rememberTimePickerState(initialHour = local.hour, initialMinute = local.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { TimePicker(state = pickerState) },
        confirmButton = {
            TextButton(onClick = { onPicked(pickerState.hour, pickerState.minute) }) {
                Text(stringResource(R.string.sighting_dialog_ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.sighting_dialog_cancel)) } },
    )
}
