package com.patitahub.app.feature.credits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import com.patitahub.app.core.model.CreditReason
import com.patitahub.app.core.model.CreditTransaction
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message

@Composable
fun CreditHistoryScreen(onBack: () -> Unit, viewModel: CreditHistoryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Scaffold(
        topBar = { BackTopAppBar(stringResource(R.string.credits_history_title), onBack) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val error = state.error
            when {
                state.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                error != null -> Column(
                    Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(error.message(), color = MaterialTheme.colorScheme.error)
                    Button(onClick = viewModel::load) { Text(stringResource(R.string.credits_retry)) }
                }
                else -> LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    stringResource(R.string.credits_history_current),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Text(
                                    (state.balance ?: 0).toString(),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    if (state.transactions.isEmpty()) {
                        item {
                            Text(
                                stringResource(R.string.credits_history_empty),
                                modifier = Modifier.padding(top = 24.dp).fillMaxWidth(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        items(state.transactions, key = { it.id }) { tx ->
                            TransactionRow(tx)
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransactionRow(tx: CreditTransaction) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(tx.reason.labelRes()), style = MaterialTheme.typography.titleSmall)
            tx.note?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            tx.createdAt?.let {
                Text(
                    formatDateTime(it),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                formatSignedAmount(tx.amount),
                style = MaterialTheme.typography.titleMedium,
                color = if (tx.amount < 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.credits_balance_label, tx.balanceAfter),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal fun CreditReason?.labelRes(): Int = when (this) {
    CreditReason.ADMIN_GRANT -> R.string.credits_reason_admin_grant
    CreditReason.ADMIN_ADJUST -> R.string.credits_reason_admin_adjust
    CreditReason.LOST_PET -> R.string.credits_reason_lost_pet
    CreditReason.ADOPTION -> R.string.credits_reason_adoption
    CreditReason.EXTRA_PETS -> R.string.credits_reason_extra_pets
    CreditReason.EXTRA_REMINDERS -> R.string.credits_reason_extra_reminders
    CreditReason.PRO_PLAN -> R.string.credits_reason_pro_plan
    null -> R.string.credits_reason_unknown
}
