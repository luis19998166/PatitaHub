package com.patitahub.app.feature.mypets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.patitahub.app.R
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.model.Extension
import com.patitahub.app.core.model.PetLimits
import com.patitahub.app.feature.business.ErrorText
import com.patitahub.app.ui.components.message

/** "Llegaste al límite": ofrece ampliar con 1 crédito (D-011). Lo comparten mascotas y recordatorios. */
@Composable
fun ExtendDialog(
    extension: Extension,
    limits: PetLimits,
    isBuying: Boolean,
    error: DataError?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val hasCredits = limits.credits >= 1
    AlertDialog(
        onDismissRequest = { if (!isBuying) onDismiss() },
        title = { Text(stringResource(R.string.mypets_extend_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val (limit, extra) = when (extension) {
                    Extension.PETS -> limits.petsLimit to limits.extraPetsPerCredit
                    Extension.REMINDERS -> limits.remindersLimit to limits.extraRemindersPerCredit
                }
                Text(
                    pluralStringResource(
                        if (extension == Extension.PETS) R.plurals.mypets_extend_pets else R.plurals.mypets_extend_reminders,
                        limit,
                        limit,
                        extra,
                    ),
                )
                Text(pluralStringResource(R.plurals.mypets_extend_credits, limits.credits, limits.credits))
                if (!hasCredits) Text(stringResource(R.string.mypets_extend_no_credits))
                error?.let { ErrorText(it.message()) }
            }
        },
        confirmButton = {
            if (hasCredits) {
                TextButton(onClick = onConfirm, enabled = !isBuying) {
                    if (isBuying) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.mypets_extend_confirm))
                    }
                }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.mypets_extend_close)) }
            }
        },
        dismissButton = if (hasCredits) {
            { TextButton(onClick = onDismiss, enabled = !isBuying) { Text(stringResource(R.string.mypets_extend_cancel)) } }
        } else {
            null
        },
    )
}
