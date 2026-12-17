package com.patitahub.app.feature.admin

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge as CountBadge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
fun AdminScreen(
    onBack: () -> Unit,
    viewModel: AdminViewModel = hiltViewModel(),
    home: AdminHomeViewModel = hiltViewModel(),
    users: AdminUsersViewModel = hiltViewModel(),
    reports: AdminReportsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val homeState by home.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var section by rememberSaveable { mutableStateOf(AdminSection.HOME) }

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

    // Al entrar, al cambiar de sección y después de cada acción se actualizan los totales y los avisos.
    LaunchedEffect(section, state.isActing) { if (!state.isActing) home.refresh() }

    val data = homeState.data
    Scaffold(
        topBar = {
            BackTopAppBar(stringResource(if (section == AdminSection.HOME) R.string.screen_admin else section.label), onBack) {
                IconButton(
                    onClick = {
                        home.refresh()
                        when (section) {
                            AdminSection.HOME -> Unit
                            AdminSection.USERS -> users.search()
                            AdminSection.BUSINESSES -> viewModel.reload()
                            AdminSection.REPORTS -> reports.refresh()
                        }
                    },
                ) { Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.admin_refresh)) }
            }
        },
        bottomBar = {
            NavigationBar {
                AdminSection.entries.forEach { item ->
                    val count = when (item) {
                        AdminSection.BUSINESSES -> data?.businessesPending ?: 0
                        AdminSection.REPORTS -> data?.reportsPending ?: 0
                        else -> 0
                    }
                    NavigationBarItem(
                        selected = section == item,
                        onClick = { section = item },
                        icon = {
                            BadgedBox(badge = { if (count > 0) CountBadge { Text(count.toString()) } }) {
                                Icon(
                                    painterResource(if (section == item) item.selectedIcon else item.icon),
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        },
                        label = { Text(stringResource(item.label)) },
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            when (section) {
                AdminSection.HOME -> AdminHomeSection(
                    state = homeState,
                    onRetry = home::refresh,
                    onOpenPending = { viewModel.selectFilter(BusinessStatus.PENDING); section = AdminSection.BUSINESSES },
                    onOpenVerified = { viewModel.selectFilter(BusinessStatus.VERIFIED); section = AdminSection.BUSINESSES },
                    onOpenReports = { section = AdminSection.REPORTS },
                )
                AdminSection.USERS -> UsersSection(snackbar, users)
                AdminSection.BUSINESSES -> BusinessesSection(state, viewModel)
                AdminSection.REPORTS -> ReportsSection(snackbar, reports)
            }
        }
    }
}

/** Secciones del panel, en la barra inferior (D-036). */
enum class AdminSection(
    @param:StringRes val label: Int,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int,
) {
    HOME(R.string.admin_section_home, R.drawable.ic_dashboard, R.drawable.ic_dashboard_filled),
    USERS(R.string.admin_section_users, R.drawable.ic_profile, R.drawable.ic_profile_filled),
    BUSINESSES(R.string.admin_section_businesses, R.drawable.ic_business, R.drawable.ic_business_filled),
    REPORTS(R.string.admin_section_reports, R.drawable.ic_flag, R.drawable.ic_flag_filled),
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
            state.loadError != null -> ErrorState(state.loadError, viewModel::reload, Modifier.align(Alignment.Center))
            state.businesses.isEmpty() ->
                EmptyState(R.drawable.ic_business, stringResource(R.string.admin_empty), Modifier.align(Alignment.Center))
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
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                IconAvatar(if (business.type == BusinessType.VET) R.drawable.ic_vet_filled else R.drawable.ic_shop_filled)
                Column(Modifier.weight(1f)) {
                    Text(business.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        listOfNotNull(
                            stringResource(if (business.type == BusinessType.VET) R.string.admin_type_vet else R.string.admin_type_shop),
                            parseTimestamp(business.createdAt)?.let { stringResource(R.string.admin_created, formatDate(it)) },
                        ).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                BusinessMenu(
                    canReject = business.status == BusinessStatus.VERIFIED,
                    enabled = enabled,
                    onLocation = { context.launchUri(geoUri(business.lat, business.lng, business.name)) },
                    onPro = { proDialog = true },
                    onReject = { rejecting = true },
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusBadge(business.status)
                val proUntil = business.proUntil
                if (business.isPro() && proUntil != null) {
                    Badge(stringResource(R.string.admin_pro_until, formatDate(proUntil)), MaterialTheme.colorScheme.tertiaryContainer)
                }
                if (business.hidden) Badge(stringResource(R.string.admin_badge_hidden), MaterialTheme.colorScheme.errorContainer)
            }
            business.owner?.let { owner ->
                val phone = PhoneNumber.parse(owner.phone)?.display ?: owner.phone
                Text(stringResource(R.string.admin_owner, owner.fullName, phone), style = MaterialTheme.typography.bodyMedium)
            }
            if (business.hidden) ErrorLine(stringResource(R.string.admin_business_hidden))
            if (business.status == BusinessStatus.REJECTED) {
                business.rejectionReason?.let { ErrorLine(stringResource(R.string.admin_rejection_reason, it)) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (business.status == BusinessStatus.PENDING) {
                    OutlinedButton(onClick = { rejecting = true }, enabled = enabled, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.admin_reject))
                    }
                } else {
                    business.owner?.let { owner ->
                        OutlinedButton(onClick = { context.dial(owner.phone) }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.admin_call))
                        }
                    }
                }
                when {
                    business.hidden -> Button(
                        onClick = { viewModel.show(business.id) },
                        enabled = enabled,
                        modifier = Modifier.weight(1.4f),
                    ) { Text(stringResource(R.string.admin_business_show)) }
                    business.status != BusinessStatus.VERIFIED -> Button(
                        onClick = { viewModel.verify(business.id) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.admin_verify)) }
                    else -> FilledTonalButton(onClick = { proDialog = true }, enabled = enabled, modifier = Modifier.weight(1f)) {
                        Text(stringResource(R.string.admin_pro_plan))
                    }
                }
            }
            if (business.status == BusinessStatus.PENDING) {
                business.owner?.let { owner ->
                    TextButton(onClick = { context.dial(owner.phone) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.admin_call_to_verify))
                    }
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

@Composable
private fun ErrorLine(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
}

/** Abre el marcador con el número cargado (no llama solo). */
internal fun Context.dial(phone: String) = launchUri("tel:${PhoneNumber.parse(phone)?.e164 ?: phone}", Intent.ACTION_DIAL)

/** Acciones menos usadas, para no llenar la tarjeta de botones. */
@Composable
private fun BusinessMenu(canReject: Boolean, enabled: Boolean, onLocation: () -> Unit, onPro: () -> Unit, onReject: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.admin_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.admin_see_location)) }, onClick = { open = false; onLocation() })
            DropdownMenuItem(
                text = { Text(stringResource(R.string.admin_pro_plan)) },
                enabled = enabled,
                onClick = { open = false; onPro() },
            )
            if (canReject) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.admin_reject), color = MaterialTheme.colorScheme.error) },
                    enabled = enabled,
                    onClick = { open = false; onReject() },
                )
            }
        }
    }
}
