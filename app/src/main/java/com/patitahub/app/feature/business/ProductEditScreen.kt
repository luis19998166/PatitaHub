package com.patitahub.app.feature.business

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message

@Composable
fun ProductEditScreen(
    productId: String?,
    onDone: () -> Unit,
    viewModel: ProductEditViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(productId) { viewModel.start(productId) }
    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    val title = stringResource(if (productId == null) R.string.biz_product_title_new else R.string.biz_product_title_edit)
    Scaffold(topBar = { BackTopAppBar(title, onBack = onDone) }) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> CenteredLoading(modifier)
            state.loadError != null -> ErrorWithRetry(state.loadError!!, viewModel::load, modifier)
            !state.hasPro -> MessageBlock(null, stringResource(R.string.biz_product_not_pro), modifier)
            else -> ProductForm(state, viewModel, modifier)
        }
    }
}

@Composable
private fun ProductForm(state: ProductEditUiState, viewModel: ProductEditViewModel, modifier: Modifier) {
    val form = state.form
    val errors = state.errors
    val busy = state.isSaving || state.isUploading
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OutlinedTextField(
            value = form.name,
            onValueChange = viewModel::onNameChange,
            label = { Text(stringResource(R.string.biz_product_name)) },
            isError = errors.name,
            supportingText = if (errors.name) ({ Text(stringResource(R.string.biz_product_name_error)) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.brand,
            onValueChange = viewModel::onBrandChange,
            label = { Text(stringResource(R.string.biz_product_brand)) },
            isError = errors.brand,
            supportingText = if (errors.brand) ({ Text(stringResource(R.string.biz_product_brand_error)) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.price,
            onValueChange = viewModel::onPriceChange,
            label = { Text(stringResource(R.string.biz_product_price)) },
            isError = errors.price,
            supportingText = if (errors.price) ({ Text(stringResource(R.string.biz_product_price_error)) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(stringResource(R.string.biz_product_available), style = MaterialTheme.typography.bodyLarge)
            Switch(checked = form.available, onCheckedChange = viewModel::onAvailableChange)
        }

        PhotoField(
            label = stringResource(R.string.biz_product_photo),
            photoUrl = form.photoKey?.let(viewModel::mediaUrl),
            isUploading = state.isUploading,
            error = state.photoError,
            onPicked = viewModel::onPhotoPicked,
            onRemove = viewModel::removePhoto,
            aspectRatio = 1.5f,
        )

        state.saveError?.let { ErrorText(it.message()) }

        Button(onClick = viewModel::save, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            if (state.isSaving) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text(stringResource(R.string.biz_save))
            }
        }
        if (state.isEditing) {
            OutlinedButton(
                onClick = { confirmDelete = true },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.biz_delete), color = MaterialTheme.colorScheme.error) }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.biz_product_delete_title)) },
            text = { Text(stringResource(R.string.biz_product_delete_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete()
                }) { Text(stringResource(R.string.biz_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.biz_cancel)) }
            },
        )
    }
}
