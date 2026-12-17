package com.patitahub.app.feature.admin

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.patitahub.app.R
import com.patitahub.app.core.admin.AdminDashboard
import com.patitahub.app.feature.credits.labelRes

/** Portada del panel: qué hay que revisar, totales y últimos movimientos de créditos (D-036). */
@Composable
fun AdminHomeSection(
    state: AdminHomeState,
    onRetry: () -> Unit,
    onOpenPending: () -> Unit,
    onOpenVerified: () -> Unit,
    onOpenReports: () -> Unit,
) {
    val data = state.data
    Box(Modifier.fillMaxSize()) {
        when {
            state.loadError != null -> ErrorState(state.loadError, onRetry, Modifier.align(Alignment.Center))
            data == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            else -> Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ToReviewCard(data, onOpenPending, onOpenVerified, onOpenReports)
                SectionTitle(R.string.admin_home_totals)
                Totals(data)
                SectionTitle(R.string.admin_home_recent_credits)
                Text(
                    pluralStringResource(R.plurals.admin_home_circulation, data.creditsInCirculation, data.creditsInCirculation),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RecentCredits(data.recentCredits)
            }
        }
    }
}

@Composable
private fun SectionTitle(@StringRes text: Int) {
    Text(stringResource(text), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ToReviewCard(data: AdminDashboard, onPending: () -> Unit, onVerified: () -> Unit, onReports: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(
                stringResource(R.string.admin_home_to_review),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            if (data.businessesPending + data.reportsPending + data.proExpiring == 0) {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.admin_home_all_done))
                }
            }
            ReviewRow(R.plurals.admin_home_pending_businesses, data.businessesPending, onPending)
            ReviewRow(R.plurals.admin_home_pending_reports, data.reportsPending, onReports)
            ReviewRow(R.plurals.admin_home_pro_expiring, data.proExpiring, onVerified)
        }
    }
}

@Composable
private fun ReviewRow(text: Int, count: Int, onClick: () -> Unit) {
    if (count == 0) return
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(pluralStringResource(text, count, count), modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
    }
}

@Composable
private fun Totals(data: AdminDashboard) {
    TotalsRow(
        {
            TotalCard(
                it, R.drawable.ic_profile_filled, data.users, R.string.admin_home_users,
                pluralStringResource(R.plurals.admin_home_new_accounts, data.newAccountsWeek, data.newAccountsWeek),
            )
        },
        {
            TotalCard(
                it, R.drawable.ic_business_filled, data.businessesVerified, R.string.admin_home_businesses,
                pluralStringResource(R.plurals.admin_home_business_accounts, data.businessAccounts, data.businessAccounts),
            )
        },
    )
    TotalsRow(
        { TotalCard(it, R.drawable.ic_search_filled, data.lostActive, R.string.admin_home_lost) },
        { TotalCard(it, R.drawable.ic_heart_filled, data.adoptionActive, R.string.admin_home_adoption) },
    )
    TotalsRow(
        { TotalCard(it, R.drawable.ic_vet_filled, data.proActive, R.string.admin_home_pro) },
        { TotalCard(it, R.drawable.ic_paw_filled, data.pets, R.string.admin_home_pets) },
    )
}

@Composable
private fun TotalsRow(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        first(Modifier.weight(1f).fillMaxHeight())
        second(Modifier.weight(1f).fillMaxHeight())
    }
}

@Composable
private fun TotalCard(
    modifier: Modifier,
    @DrawableRes icon: Int,
    value: Int,
    @StringRes label: Int,
    detail: String? = null,
) {
    Card(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Icon(
                painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(value.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(label), style = MaterialTheme.typography.bodyMedium)
            detail?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun RecentCredits(movements: List<AdminDashboard.Movement>) {
    OutlinedCard(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        if (movements.isEmpty()) {
            Text(
                stringResource(R.string.admin_home_no_credits),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        movements.forEachIndexed { index, movement ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(movement.userName, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        listOfNotNull(stringResource(movement.reason.labelRes()), movement.createdAt?.let { formatDate(it) })
                            .joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    signedAmount(movement.amount),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (movement.amount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** `+5` / `−2` (con signo menos tipográfico). */
fun signedAmount(amount: Int): String = if (amount > 0) "+$amount" else "−${-amount}"
