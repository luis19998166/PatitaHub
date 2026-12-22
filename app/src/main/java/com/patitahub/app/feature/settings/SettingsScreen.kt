package com.patitahub.app.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.theme.ThemeMode
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.ProfileAvatar
import com.patitahub.app.ui.components.message
import com.patitahub.app.ui.theme.AppColor
import com.patitahub.app.ui.theme.Blanco
import com.patitahub.app.ui.theme.CelesteMedio
import com.patitahub.app.ui.theme.tintedTo

/** Opciones (D-039): foto de perfil, tema y color principal. */
@Composable
fun SettingsScreen(onBack: () -> Unit, viewModel: SettingsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val mode by viewModel.mode.collectAsStateWithLifecycle()
    val color by viewModel.color.collectAsStateWithLifecycle()

    Scaffold(topBar = { BackTopAppBar(stringResource(R.string.screen_settings), onBack) }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (state.canHavePhoto) {
                Section(R.string.settings_photo) { PhotoOptions(state, viewModel::onPhotoPicked, viewModel::removePhoto) }
            }
            Section(R.string.settings_theme) { ThemeOptions(mode, viewModel::setMode) }
            Section(R.string.settings_color) { ColorOptions(color, viewModel::setColor) }
        }
    }
}

@Composable
private fun Section(title: Int, content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun PhotoOptions(state: SettingsUiState, onPicked: (String) -> Unit, onRemove: () -> Unit) {
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let { onPicked(it.toString()) }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(contentAlignment = Alignment.Center) {
            ProfileAvatar(state.photoUrl, 88.dp)
            if (state.isWorking) CircularProgressIndicator()
        }
        Column {
            Button(
                onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = !state.isWorking,
            ) {
                Text(stringResource(if (state.photoUrl == null) R.string.settings_photo_add else R.string.biz_photo_change))
            }
            if (state.photoUrl != null) {
                TextButton(onClick = onRemove, enabled = !state.isWorking) {
                    Text(stringResource(R.string.biz_photo_remove))
                }
            }
        }
    }
    val error = state.mediaError?.message() ?: state.saveError?.message()
    if (error != null) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun ThemeOptions(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        ThemeMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = mode == selected,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                icon = {},
                label = { Text(stringResource(mode.labelRes()), maxLines = 1) },
            )
        }
    }
    Text(
        stringResource(R.string.settings_theme_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ColorOptions(selected: AppColor, onSelect: (AppColor) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppColor.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { color ->
                    val isSelected = color == selected
                    val swatch = CelesteMedio.tintedTo(color)
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .selectable(isSelected, role = Role.RadioButton) { onSelect(color) }
                            .padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            Modifier
                                .size(52.dp)
                                .border(3.dp, if (isSelected) MaterialTheme.colorScheme.onSurface else swatch, CircleShape)
                                .padding(5.dp)
                                .background(swatch, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = Blanco)
                        }
                        Text(stringResource(color.labelRes()), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
    ThemeMode.SYSTEM -> R.string.settings_theme_system
}

private fun AppColor.labelRes(): Int = when (this) {
    AppColor.AZUL -> R.string.settings_color_blue
    AppColor.TURQUESA -> R.string.settings_color_teal
    AppColor.VERDE -> R.string.settings_color_green
    AppColor.LILA -> R.string.settings_color_lilac
    AppColor.ROSA -> R.string.settings_color_pink
    AppColor.NARANJA -> R.string.settings_color_orange
}
