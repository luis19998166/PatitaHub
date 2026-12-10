package com.patitahub.app.feature.business

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.model.BusinessType
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BusinessEditScreen(onDone: () -> Unit, viewModel: BusinessEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result -> viewModel.onLocationPermissionResult(result.values.any { it }) }

    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    val title = stringResource(
        if (state.existing == null) R.string.biz_edit_title_new else R.string.biz_edit_title_edit,
    )
    Scaffold(topBar = { BackTopAppBar(title, onBack = onDone) }) { padding ->
        when {
            state.isLoading -> CenteredLoading(Modifier.padding(padding))
            state.loadError != null -> ErrorWithRetry(state.loadError!!, viewModel::load, Modifier.padding(padding))
            else -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (state.showReviewWarning) {
                    Text(
                        stringResource(R.string.biz_edit_review_warning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = state.name,
                    onValueChange = viewModel::onNameChange,
                    label = { Text(stringResource(R.string.biz_edit_name)) },
                    isError = state.nameError,
                    supportingText = if (state.nameError) {
                        { Text(stringResource(R.string.biz_edit_name_error)) }
                    } else {
                        null
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.biz_edit_type), style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        BusinessType.entries.forEachIndexed { index, type ->
                            SegmentedButton(
                                selected = state.type == type,
                                onClick = { viewModel.onTypeChange(type) },
                                shape = SegmentedButtonDefaults.itemShape(index, BusinessType.entries.size),
                            ) { Text(type.label()) }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.biz_edit_location), style = MaterialTheme.typography.titleSmall)
                    Text(
                        stringResource(R.string.biz_edit_location_hint),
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
                            .height(320.dp)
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
                    if (state.zoneError) ErrorText(stringResource(R.string.biz_edit_outside_zone))
                }

                state.saveError?.let { ErrorText(it.message()) }

                Button(
                    onClick = viewModel::save,
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.isSaving) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.biz_save))
                    }
                }
            }
        }
    }
}
