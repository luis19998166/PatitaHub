package com.patitahub.app.feature.admin

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.model.AdminBusiness
import com.patitahub.app.core.model.BusinessStatus
import com.patitahub.app.core.model.BusinessType
import com.patitahub.app.core.model.parseTimestamp
import com.patitahub.app.core.validation.PhoneNumber
import com.patitahub.app.feature.businessdetail.geoUri
import com.patitahub.app.feature.businessdetail.launchUri
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message

@Composable
fun AdminScreen(onBack: () -> Unit, viewModel: AdminViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    val message = state.message
    val messageText = when (message) {
        is AdminMessage.Success -> stringResource(
            when (message.what) {
                AdminMessage.Done.VERIFIED -> R.string.admin_done_verified
                AdminMessage.Done.REJECTED -> R.string.admin_done_rejected
                AdminMessage.Done.PRO_SET -> R.string.admin_done_pro_set
                AdminMessage.Done.PRO_REMOVED -> R.string.admin_done_pro_removed
                AdminMessage.Done.SHOWN -> R.string.admin_done_shown
            },
        )
        is AdminMessage.Failure -> message.error.message()
        null -> null
    }
    LaunchedEffect(message) {
        if (messageText != null) {
            snackbar.showSnackbar(messageText)
            viewModel.messageShown()
        }
    }

    Scaffold(
        topBar = { BackTopAppBar(stringResource(R.string.screen_admin), onBack) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    text = { Text(stringResource(R.string.admin_section_users)) },
                )
                Tab(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    text = { Text(stringResource(R.string.admin_section_businesses)) },
                )
                Tab(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    text = { Text(stringResource(R.string.admin_section_reports)) },
                )
            }
            when (tab) {
                0 -> UsersSection(snackbar)
                1 -> BusinessesSection(state, viewModel)
                else -> ReportsSection(snackbar)
            }
        }
    }
}

@Composable
private fun BusinessesSection(state: AdminUiState, viewModel: AdminViewModel) {
    SearchField(
        value = state.query,
        onValueChange = viewModel::onQueryChange,
        placeholder = stringResource(R.string.admin_businesses_search),
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
    )
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        listOf(
            null to R.string.admin_filter_all,
            BusinessStatus.PENDING to R.string.admin_filter_pending,
            BusinessStatus.VERIFIED to R.string.admin_filter_verified,
            BusinessStatus.REJECTED to R.string.admin_filter_rejected,
        ).forEach { (status, label) ->
            FilterChip(
                selected = state.filter == status,
                onClick = { viewModel.selectFilter(status) },
                label = { Text("${stringResource(label)} (${state.count(status)})") },
            )
        }
    }

    Box(Modifier.fillMaxSize()) {
        when {
            state.isLoading && state.all.isEmpty() ->
                CircularProgressIndicator(Modifier.align(Alignment.Center))
            state.loadError != null -> Column(
                Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(state.loadError.message(), color = MaterialTheme.colorScheme.error)
                Button(onClick = viewModel::reload) { Text(stringResource(R.string.admin_retry)) }
            }
            state.businesses.isEmpty() -> Text(
                stringResource(R.string.admin_empty),
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.businesses, key = { it.id }) { business ->
                    BusinessCard(business, enabled = !state.isActing, viewModel = viewModel)
                }
            }
        }
    }
}

@Composable
private fun BusinessCard(business: AdminBusiness, enabled: Boolean, viewModel: AdminViewModel) {
    val context = LocalContext.current
    var rejecting by remember { mutableStateOf(false) }
    var proDialog by remember { mutableStateOf(false) }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(business.status)
                if (business.isPro()) Badge(stringResource(R.string.admin_badge_pro), MaterialTheme.colorScheme.tertiaryContainer)
                if (business.hidden) Badge(stringResource(R.string.admin_badge_hidden), MaterialTheme.colorScheme.errorContainer)
            }
            Text(business.name, style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(if (business.type == BusinessType.VET) R.string.admin_type_vet else R.string.admin_type_shop),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            business.owner?.let { owner ->
                val phone = PhoneNumber.parse(owner.phone)?.display ?: owner.phone
                Text(stringResource(R.string.admin_owner, owner.fullName, phone), style = MaterialTheme.typography.bodyMedium)
            }
            parseTimestamp(business.createdAt)?.let {
                Text(stringResource(R.string.admin_created, formatDate(it)), style = MaterialTheme.typography.bodySmall)
            }
            val proUntil = business.proUntil
            Text(
                if (business.isPro() && proUntil != null) {
                    stringResource(R.string.admin_pro_until, formatDate(proUntil))
                } else {
                    stringResource(R.string.admin_no_pro)
                },
                style = MaterialTheme.typography.bodySmall,
            )
            if (business.hidden) {
                Text(
                    stringResource(R.string.admin_business_hidden),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Button(onClick = { viewModel.show(business.id) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.admin_business_show))
                }
            }
            if (business.status == BusinessStatus.REJECTED) {
                business.rejectionReason?.let {
                    Text(
                        stringResource(R.string.admin_rejection_reason, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                business.owner?.let { owner ->
                    OutlinedButton(
                        onClick = { context.launchUri("tel:${PhoneNumber.parse(owner.phone)?.e164 ?: owner.phone}", Intent.ACTION_DIAL) },
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.admin_call_owner)) }
                }
                OutlinedButton(
                    onClick = { context.launchUri(geoUri(business.lat, business.lng, business.name)) },
                    modifier = Modifier.weight(1f),
                ) { Text(stringResource(R.string.admin_see_location)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (business.status != BusinessStatus.VERIFIED) {
                    Button(onClick = { viewModel.verify(business.id) }, enabled = enabled, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.admin_verify))
                    }
                }
                if (business.status != BusinessStatus.REJECTED) {
                    OutlinedButton(onClick = { rejecting = true }, enabled = enabled, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.admin_reject))
                    }
                }
                OutlinedButton(onClick = { proDialog = true }, enabled = enabled, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.admin_pro_plan))
                }
            }
        }
    }

    if (rejecting) {
        RejectDialog(
            onDismiss = { rejecting = false },
            onConfirm = { reason -> if (viewModel.reject(business.id, reason)) rejecting = false },
        )
    }
    if (proDialog) {
        ProDialog(
            hasPro = business.isPro(),
            enabled = enabled,
            onDismiss = { proDialog = false },
            onMonths = { months -> proDialog = false; viewModel.grantPro(business, months) },
            onRemove = { proDialog = false; viewModel.removePro(business.id) },
        )
    }
}

@Composable
private fun RejectDialog(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.admin_reject_title)) },
        text = {
            OutlinedTextField(
                value = reason,
                onValueChange = { if (it.length <= REJECT_REASON_MAX) reason = it },
                label = { Text(stringResource(R.string.admin_reject_reason_label)) },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }, enabled = isValidRejectReason(reason)) {
                Text(stringResource(R.string.admin_reject_confirm))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.admin_cancel)) } },
    )
}

@Composable
private fun ProDialog(
    hasPro: Boolean,
    enabled: Boolean,
    onDismiss: () -> Unit,
    onMonths: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    val labels = mapOf(
        1 to R.string.admin_pro_months_1,
        3 to R.string.admin_pro_months_3,
        6 to R.string.admin_pro_months_6,
        12 to R.string.admin_pro_months_12,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.admin_pro_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.admin_pro_dialog_hint))
                PRO_MONTH_OPTIONS.forEach { months ->
                    OutlinedButton(onClick = { onMonths(months) }, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(labels.getValue(months)))
                    }
                }
                if (hasPro) {
                    TextButton(onClick = onRemove, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.admin_pro_remove), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.admin_pro_close)) } },
    )
}

@Composable
private fun StatusBadge(status: BusinessStatus) {
    val (label, color) = when (status) {
        BusinessStatus.PENDING -> R.string.admin_status_pending to MaterialTheme.colorScheme.secondaryContainer
        BusinessStatus.VERIFIED -> R.string.admin_status_verified to MaterialTheme.colorScheme.primaryContainer
        BusinessStatus.REJECTED -> R.string.admin_status_rejected to MaterialTheme.colorScheme.errorContainer
    }
    Badge(stringResource(label), color)
}

/** Etiqueta chica de color (estado, Pro, oculto, tipo de cuenta). */
@Composable
internal fun Badge(text: String, color: androidx.compose.ui.graphics.Color) {
    Surface(color = color, shape = MaterialTheme.shapes.small) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

/** Buscador del panel (negocios y usuarios). */
@Composable
internal fun SearchField(value: String, onValueChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null, modifier = Modifier.size(20.dp)) },
        trailingIcon = {
            if (value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                }
            }
        },
        singleLine = true,
        modifier = modifier.fillMaxWidth(),
    )
}
