package com.patitahub.app.feature.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.model.ReportReason
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.ui.components.message

@Composable
fun ReportReason.label(): String = stringResource(
    when (this) {
        ReportReason.FAKE -> R.string.report_reason_fake
        ReportReason.INAPPROPRIATE -> R.string.report_reason_inappropriate
        ReportReason.SPAM -> R.string.report_reason_spam
        ReportReason.ALREADY_RESOLVED -> R.string.report_reason_resolved
        ReportReason.OTHER -> R.string.report_reason_other
    },
)

/** Ícono de bandera para la barra superior. */
@Composable
fun ReportIconButton(target: ReportTarget, targetId: String) {
    val viewModel: ReportViewModel = hiltViewModel(key = "report-${target.db}-$targetId")
    IconButton(onClick = { viewModel.open(target, targetId) }) {
        Icon(Icons.Outlined.Flag, contentDescription = stringResource(R.string.report_action))
    }
    ReportDialogHost(viewModel)
}

/** Botón de texto "Reportar" (p. ej. en la tarjeta de un avistamiento). */
@Composable
fun ReportTextButton(target: ReportTarget, targetId: String, modifier: Modifier = Modifier) {
    val viewModel: ReportViewModel = hiltViewModel(key = "report-${target.db}-$targetId")
    TextButton(onClick = { viewModel.open(target, targetId) }, modifier = modifier) {
        Text(stringResource(R.string.report_action))
    }
    ReportDialogHost(viewModel)
}

@Composable
private fun ReportDialogHost(viewModel: ReportViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    if (!state.isOpen) return

    val outcome = state.outcome
    if (outcome != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismiss,
            title = { Text(stringResource(R.string.report_thanks_title)) },
            text = {
                Text(
                    stringResource(
                        if (outcome == ReportOutcome.SENT) R.string.report_thanks_body else R.string.report_already_body,
                    ),
                )
            },
            confirmButton = { TextButton(onClick = viewModel::dismiss) { Text(stringResource(R.string.report_close)) } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = viewModel::dismiss,
        title = { Text(stringResource(R.string.report_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.report_intro), style = MaterialTheme.typography.bodyMedium)
                Column(Modifier.selectableGroup()) {
                    state.target.reasons().forEach { reason ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = state.reason == reason,
                                    onClick = { viewModel.selectReason(reason) },
                                    role = Role.RadioButton,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = state.reason == reason, onClick = null)
                            Text(reason.label(), Modifier.padding(start = 8.dp))
                        }
                    }
                }
                if (state.showErrors && state.reasonMissing) {
                    Text(stringResource(R.string.report_reason_missing), color = MaterialTheme.colorScheme.error)
                }
                OutlinedTextField(
                    value = state.detail,
                    onValueChange = viewModel::onDetailChange,
                    label = { Text(stringResource(R.string.report_detail)) },
                    supportingText = { Text("${state.detail.trim().length}/$REPORT_DETAIL_MAX") },
                    isError = state.showErrors && state.detailTooLong,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                state.error?.let { Text(it.message(), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = viewModel::send, enabled = !state.isSending) {
                if (state.isSending) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.padding(end = 8.dp).size(16.dp))
                }
                Text(stringResource(R.string.report_send))
            }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismiss, enabled = !state.isSending) {
                Text(stringResource(R.string.report_cancel))
            }
        },
    )
}
