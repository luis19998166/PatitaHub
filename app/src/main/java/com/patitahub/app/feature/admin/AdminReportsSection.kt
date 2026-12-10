package com.patitahub.app.feature.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.core.model.ReportedItem
import com.patitahub.app.feature.reports.label
import com.patitahub.app.ui.components.message

@Composable
fun ReportsSection(
    snackbar: SnackbarHostState,
    viewModel: AdminReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val message = state.message
    val messageText = when (message) {
        is AdminReportsMessage.Resolved ->
            stringResource(if (message.hidden) R.string.admin_reports_hidden_done else R.string.admin_reports_restored)
        is AdminReportsMessage.Failure -> message.error.message()
        null -> null
    }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            viewModel.messageShown()
        }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            state.isLoading && state.items.isEmpty() -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.loadError != null -> Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(state.loadError!!.message(), color = MaterialTheme.colorScheme.error)
                Button(onClick = viewModel::refresh) { Text(stringResource(R.string.admin_retry)) }
            }
            state.items.isEmpty() -> Text(
                stringResource(R.string.admin_reports_empty),
                Modifier.align(Alignment.Center).padding(24.dp),
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.items, key = { "${it.targetDb}-${it.targetId}" }) { item ->
                    ReportedCard(item, viewModel::mediaUrl, onRestore = { viewModel.ask(item, hide = false) }, onHide = {
                        viewModel.ask(item, hide = true)
                    })
                }
            }
        }
    }

    state.pending?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::cancel,
            text = {
                Text(
                    stringResource(
                        if (pending.hide) R.string.admin_reports_hide_confirm else R.string.admin_reports_restore_confirm,
                        pending.item.title,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirm, enabled = !state.isActing) {
                    Text(stringResource(if (pending.hide) R.string.admin_reports_hide else R.string.admin_reports_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::cancel, enabled = !state.isActing) {
                    Text(stringResource(R.string.admin_reports_cancel))
                }
            },
        )
    }
}

@Composable
private fun ReportedCard(
    item: ReportedItem,
    mediaUrl: (String) -> String,
    onRestore: () -> Unit,
    onHide: () -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                item.photoKey?.let { key ->
                    AsyncImage(
                        model = mediaUrl(key),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)),
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(
                            when (item.target) {
                                ReportTarget.POST -> R.string.admin_reports_target_post
                                ReportTarget.SIGHTING -> R.string.admin_reports_target_sighting
                                ReportTarget.BUSINESS -> R.string.admin_reports_target_business
                            },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        stringResource(R.string.admin_reports_owner, item.ownerName, item.ownerPhone),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = {},
                    label = {
                        Text(
                            stringResource(if (item.isHidden) R.string.admin_reports_hidden else R.string.admin_reports_visible),
                            color = if (item.isHidden) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                )
                AssistChip(
                    onClick = {},
                    label = { Text(pluralStringResource(R.plurals.admin_reports_count, item.reportCount, item.reportCount)) },
                )
            }
            Text(
                item.reasons.distinct().map { it.label() }.joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
            )
            item.details.take(3).forEach { detail ->
                Text("“$detail”", style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                OutlinedButton(onClick = onRestore) { Text(stringResource(R.string.admin_reports_restore)) }
                Button(
                    onClick = onHide,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.admin_reports_hide)) }
            }
        }
    }
}
