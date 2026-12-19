package com.patitahub.app.feature.business

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.model.Business
import com.patitahub.app.core.model.BusinessStatus
import com.patitahub.app.ui.components.message
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

private fun formatDate(instant: Instant): String = DATE_FORMAT.format(instant.atZone(ZoneId.systemDefault()))

@Composable
fun MyBusinessScreen(
    onEdit: () -> Unit,
    onEditPro: () -> Unit,
    onOpenPublic: (businessId: String) -> Unit,
    viewModel: MyBusinessViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    val business = state.business
    when {
        state.isLoading -> CenteredLoading()
        state.error != null && !state.loaded -> ErrorWithRetry(state.error!!, viewModel::refresh)
        !state.loaded -> CenteredLoading()
        business == null -> MessageBlockWithAction(
            title = stringResource(R.string.biz_my_empty_title),
            body = stringResource(R.string.biz_my_empty_body),
            action = stringResource(R.string.biz_my_register),
            onAction = onEdit,
        )
        else -> BusinessSummary(
            business = business,
            state = state,
            onEdit = onEdit,
            onEditPro = onEditPro,
            onOpenPublic = onOpenPublic,
            onBuyPro = viewModel::requestBuyPro,
        )
    }

    if (state.confirmBuy) {
        val offer = state.proOffer
        if (offer != null) {
            AlertDialog(
                onDismissRequest = viewModel::cancelBuyPro,
                title = { Text(stringResource(R.string.biz_pro_confirm_title)) },
                text = { Text(stringResource(R.string.biz_pro_confirm_body, offer.costCredits, offer.days)) },
                confirmButton = {
                    Button(onClick = viewModel::confirmBuyPro, enabled = !state.isBuying) {
                        Text(stringResource(R.string.biz_pro_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::cancelBuyPro, enabled = !state.isBuying) {
                        Text(stringResource(R.string.biz_pro_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun MessageBlockWithAction(title: String, body: String, action: String, onAction: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, androidx.compose.ui.Alignment.CenterVertically),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Button(onClick = onAction, modifier = Modifier.fillMaxWidth()) { Text(action) }
    }
}

@Composable
private fun BusinessSummary(
    business: Business,
    state: MyBusinessUiState,
    onEdit: () -> Unit,
    onEditPro: () -> Unit,
    onOpenPublic: (String) -> Unit,
    onBuyPro: () -> Unit,
) {
    val isPro = business.isPro()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column {
            Text(business.name, style = MaterialTheme.typography.headlineSmall)
            Text(
                business.type.label(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        StatusCard(business)

        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val until = business.proUntil
                if (isPro && until != null) {
                    Text(
                        stringResource(R.string.biz_pro_active, formatDate(until)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                } else {
                    Text(stringResource(R.string.biz_pro_inactive_title), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.biz_pro_inactive_body), style = MaterialTheme.typography.bodyMedium)
                }
                ProPurchase(state, isPro, onBuyPro)
            }
        }

        Button(onClick = onEdit, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.biz_my_edit)) }
        OutlinedButton(onClick = onEditPro, enabled = isPro, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.biz_my_edit_pro))
        }
        if (business.status == BusinessStatus.VERIFIED && !business.hidden) {
            OutlinedButton(onClick = { onOpenPublic(business.id) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.biz_my_open_public))
            }
        }
    }
}

/** Precio, saldo y botón para activar o renovar el Pro con créditos (D-037). */
@Composable
private fun ProPurchase(state: MyBusinessUiState, isPro: Boolean, onBuyPro: () -> Unit) {
    val offer = state.proOffer ?: return
    if (state.business?.status != BusinessStatus.VERIFIED) {
        Text(
            stringResource(R.string.biz_pro_needs_verification),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    Text(stringResource(R.string.biz_pro_price, offer.costCredits, offer.days), style = MaterialTheme.typography.bodyMedium)
    state.credits?.let { Text(stringResource(R.string.biz_pro_balance, it), style = MaterialTheme.typography.bodyMedium) }
    val missing = state.missingCredits
    if (missing > 0) {
        Text(
            stringResource(R.string.biz_pro_missing, missing),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    state.boughtUntil?.let {
        Text(stringResource(R.string.biz_pro_bought, formatDate(it)), color = MaterialTheme.colorScheme.primary)
    }
    state.buyError?.let { Text(it.message(), color = MaterialTheme.colorScheme.error) }
    FilledTonalButton(
        onClick = onBuyPro,
        enabled = missing == 0 && !state.isBuying,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(if (isPro) stringResource(R.string.biz_pro_renew, offer.days) else stringResource(R.string.biz_pro_buy))
    }
}

@Composable
private fun StatusCard(business: Business) {
    val (title, containerColor) = when {
        business.status == BusinessStatus.VERIFIED && business.hidden ->
            R.string.biz_status_hidden_title to MaterialTheme.colorScheme.errorContainer
        else -> when (business.status) {
            BusinessStatus.PENDING -> R.string.biz_status_pending_title to MaterialTheme.colorScheme.secondaryContainer
            BusinessStatus.VERIFIED -> R.string.biz_status_verified_title to MaterialTheme.colorScheme.primaryContainer
            BusinessStatus.REJECTED -> R.string.biz_status_rejected_title to MaterialTheme.colorScheme.errorContainer
        }
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = containerColor)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
            when (business.status) {
                BusinessStatus.PENDING -> Text(stringResource(R.string.biz_status_pending_body))
                BusinessStatus.VERIFIED -> Text(
                    stringResource(if (business.hidden) R.string.biz_status_hidden_body else R.string.biz_status_verified_body),
                )
                BusinessStatus.REJECTED -> {
                    business.rejectionReason?.takeIf { it.isNotBlank() }?.let {
                        Text(stringResource(R.string.biz_status_rejected_reason, it))
                    }
                    Text(stringResource(R.string.biz_status_rejected_body))
                }
            }
        }
    }
}
