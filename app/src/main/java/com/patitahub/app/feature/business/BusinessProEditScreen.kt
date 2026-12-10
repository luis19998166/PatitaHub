package com.patitahub.app.feature.business

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.model.AccentColor
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message

@Composable
fun BusinessProEditScreen(onDone: () -> Unit, viewModel: BusinessProEditViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    Scaffold(topBar = { BackTopAppBar(stringResource(R.string.biz_pro_edit_title), onBack = onDone) }) { padding ->
        val modifier = Modifier.padding(padding)
        when {
            state.isLoading -> CenteredLoading(modifier)
            state.loadError != null -> ErrorWithRetry(state.loadError!!, viewModel::load, modifier)
            state.business == null -> MessageBlock(null, stringResource(R.string.biz_pro_edit_no_business), modifier)
            !state.hasPro -> MessageBlock(null, stringResource(R.string.biz_pro_edit_not_pro), modifier)
            else -> ProEditContent(state, viewModel, modifier)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProEditContent(state: ProEditUiState, viewModel: BusinessProEditViewModel, modifier: Modifier) {
    val form = state.form
    val errors = state.errors
    val busy = state.isSaving || state.uploading != null

    Column(
        modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        OutlinedTextField(
            value = form.phone,
            onValueChange = viewModel::onPhoneChange,
            label = { Text(stringResource(R.string.biz_pro_phone)) },
            isError = errors.phone,
            supportingText = if (errors.phone) ({ Text(stringResource(R.string.biz_pro_phone_error)) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.description,
            onValueChange = viewModel::onDescriptionChange,
            label = { Text(stringResource(R.string.biz_pro_description)) },
            isError = errors.description,
            supportingText = {
                Text(
                    if (errors.description) {
                        stringResource(R.string.biz_pro_description_error)
                    } else {
                        "${form.description.length}/$DESCRIPTION_MAX"
                    },
                )
            },
            minLines = 3,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.hours,
            onValueChange = viewModel::onHoursChange,
            label = { Text(stringResource(R.string.biz_pro_hours)) },
            placeholder = { Text(stringResource(R.string.biz_pro_hours_hint)) },
            isError = errors.hours,
            supportingText = if (errors.hours) ({ Text(stringResource(R.string.biz_pro_hours_error)) }) else null,
            modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.biz_pro_accent), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FilterChip(
                    selected = form.accent == null,
                    onClick = { viewModel.onAccentChange(null) },
                    label = { Text(stringResource(R.string.biz_pro_accent_none)) },
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
                AccentColor.entries.forEach { color ->
                    AccentSwatch(color, selected = form.accent == color, onClick = { viewModel.onAccentChange(color) })
                }
            }
        }

        OutlinedTextField(
            value = form.facebook,
            onValueChange = viewModel::onFacebookChange,
            label = { Text(stringResource(R.string.biz_pro_facebook)) },
            placeholder = { Text(stringResource(R.string.biz_pro_facebook_hint)) },
            isError = errors.facebook,
            supportingText = if (errors.facebook) ({ Text(stringResource(R.string.biz_pro_facebook_error)) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = form.instagram,
            onValueChange = viewModel::onInstagramChange,
            label = { Text(stringResource(R.string.biz_pro_instagram)) },
            placeholder = { Text(stringResource(R.string.biz_pro_instagram_hint)) },
            isError = errors.instagram,
            supportingText = if (errors.instagram) ({ Text(stringResource(R.string.biz_pro_instagram_error)) }) else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
            modifier = Modifier.fillMaxWidth(),
        )

        PhotoField(
            label = stringResource(R.string.biz_pro_logo),
            photoUrl = form.logoKey?.let(viewModel::mediaUrl),
            isUploading = state.uploading == MediaKind.LOGO,
            error = null,
            onPicked = { viewModel.onPhotoPicked(MediaKind.LOGO, it) },
            onRemove = { viewModel.removePhoto(MediaKind.LOGO) },
            aspectRatio = 1.6f,
        )
        PhotoField(
            label = stringResource(R.string.biz_pro_cover),
            photoUrl = form.coverKey?.let(viewModel::mediaUrl),
            isUploading = state.uploading == MediaKind.COVER,
            error = null,
            onPicked = { viewModel.onPhotoPicked(MediaKind.COVER, it) },
            onRemove = { viewModel.removePhoto(MediaKind.COVER) },
        )

        state.photoError?.let { ErrorText(it.message()) }
        state.saveError?.let { ErrorText(it.message()) }

        Button(onClick = viewModel::save, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
            if (state.isSaving) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text(stringResource(R.string.biz_save))
            }
        }
    }
}

@Composable
private fun AccentSwatch(color: AccentColor, selected: Boolean, onClick: () -> Unit) {
    val name = stringResource(color.nameRes())
    val description = if (selected) stringResource(R.string.biz_pro_accent_selected, name) else name
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(color.argb))
            .border(
                if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else BorderStroke(0.dp, Color.Transparent),
                CircleShape,
            )
            .clickable(onClickLabel = description, role = Role.RadioButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Filled.Check, contentDescription = description, tint = Color.White)
    }
}

private fun AccentColor.nameRes(): Int = when (this) {
    AccentColor.NARANJA -> R.string.biz_color_naranja
    AccentColor.VERDE -> R.string.biz_color_verde
    AccentColor.AZUL -> R.string.biz_color_azul
    AccentColor.VIOLETA -> R.string.biz_color_violeta
    AccentColor.ROSA -> R.string.biz_color_rosa
    AccentColor.ROJO -> R.string.biz_color_rojo
    AccentColor.TURQUESA -> R.string.biz_color_turquesa
    AccentColor.MARRON -> R.string.biz_color_marron
}
