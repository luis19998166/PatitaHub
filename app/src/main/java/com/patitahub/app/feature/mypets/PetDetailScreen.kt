package com.patitahub.app.feature.mypets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.core.model.Extension
import com.patitahub.app.core.model.Pet
import com.patitahub.app.core.model.Reminder
import com.patitahub.app.core.model.ReminderDone
import com.patitahub.app.feature.business.CenteredLoading
import com.patitahub.app.feature.business.ErrorWithRetry
import com.patitahub.app.feature.business.MessageBlock
import com.patitahub.app.feature.credits.formatDateTime
import com.patitahub.app.feature.lostpets.label
import com.patitahub.app.ui.components.message
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetDetailScreen(
    petId: String,
    onBack: () -> Unit,
    onEditPet: () -> Unit,
    onAddReminder: () -> Unit,
    onEditReminder: (reminderId: String) -> Unit,
    viewModel: PetDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current

    // Recarga al volver (de editar la mascota o un recordatorio).
    LifecycleResumeEffect(petId) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LaunchedEffect(state.doneEvent) {
        val event = state.doneEvent ?: return@LaunchedEffect
        val message = event.next?.let {
            resources.getString(R.string.pet_detail_done_next, formatDate(it, viewModel.zone))
        } ?: resources.getString(R.string.pet_detail_done_history)
        viewModel.consumeDone()
        snackbar.showSnackbar(message)
    }
    val actionError = state.actionError?.message()
    LaunchedEffect(state.actionError) {
        if (actionError != null) {
            viewModel.consumeActionError()
            snackbar.showSnackbar(actionError)
        }
    }
    LaunchedEffect(state.goToAddReminder) {
        if (state.goToAddReminder) {
            viewModel.consumeGoToAdd()
            onAddReminder()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.pet?.name.orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (state.pet != null) {
                        IconButton(onClick = onEditPet) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.pet_detail_edit))
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        val pet = state.pet
        val error = state.error
        when {
            state.isLoading -> CenteredLoading(Modifier.padding(padding))
            error != null -> ErrorWithRetry(error, viewModel::refresh, Modifier.padding(padding))
            pet == null || state.notFound -> Column(Modifier.padding(padding).fillMaxSize()) {
                MessageBlock(null, stringResource(R.string.pet_detail_not_found), Modifier.weight(1f))
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                ) { Text(stringResource(R.string.back)) }
            }
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { PetHeader(pet, state, viewModel) }
                item {
                    Text(
                        stringResource(R.string.pet_detail_reminders, state.reminders.size),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (state.reminders.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.pet_detail_reminders_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(state.reminders, key = { it.id }) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            overdue = reminder.dueAt?.isBefore(state.now) == true,
                            zone = viewModel.zone,
                            completing = state.completingId == reminder.id,
                            enabled = state.completingId == null,
                            onClick = { onEditReminder(reminder.id) },
                            onDone = { viewModel.complete(reminder.id) },
                        )
                    }
                }
                item {
                    Button(onClick = viewModel::requestAddReminder, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.pet_detail_add_reminder))
                    }
                }
                item {
                    Text(
                        stringResource(R.string.pet_detail_history),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
                if (state.history.isEmpty()) {
                    item {
                        Text(
                            stringResource(R.string.pet_detail_history_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    items(state.history, key = { it.id }) { done -> HistoryRow(done, viewModel.zone) }
                }
            }
        }
    }

    val limits = state.limits
    if (state.showExtend && limits != null) {
        ExtendDialog(
            extension = Extension.REMINDERS,
            limits = limits,
            isBuying = state.isBuying,
            error = state.extendError,
            onConfirm = viewModel::confirmExtend,
            onDismiss = viewModel::dismissExtend,
        )
    }
}

@Composable
private fun PetHeader(pet: Pet, state: PetDetailUiState, viewModel: PetDetailViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            val key = pet.photoKey
            if (key != null) {
                AsyncImage(
                    model = viewModel.mediaUrl(key),
                    contentDescription = stringResource(R.string.pet_detail_photo, pet.name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.secondaryContainer) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painterResource(R.drawable.ic_paw_filled),
                            contentDescription = null,
                            modifier = Modifier.size(96.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
        Text(
            "${pet.species.label()} · ${stringResource(pet.sex.labelRes())}",
            style = MaterialTheme.typography.titleMedium,
        )
        pet.breed?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
        pet.birthDate?.let { birth ->
            Text(
                stringResource(R.string.pet_detail_born, formatDate(birth)) +
                    " (" + approxAge(birth, state.today).label() + ")",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        pet.notes?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PetAge.label(): String = when (this) {
    PetAge.LessThanMonth -> stringResource(R.string.pet_detail_age_less_than_month)
    is PetAge.Months -> pluralStringResource(R.plurals.pet_detail_age_months, count, count)
    is PetAge.Years -> pluralStringResource(R.plurals.pet_detail_age_years, count, count)
}

@Composable
private fun ReminderCard(
    reminder: Reminder,
    overdue: Boolean,
    zone: ZoneId,
    completing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    onDone: () -> Unit,
) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val kind = stringResource(reminder.kind.labelRes())
                Text(
                    reminder.title?.takeIf { it.isNotBlank() }?.let { "$kind · $it" } ?: kind,
                    style = MaterialTheme.typography.titleSmall,
                )
                reminder.dueAt?.let { Text(formatDateTime(it, zone), style = MaterialTheme.typography.bodyMedium) }
                if (reminder.repeat != com.patitahub.app.core.model.ReminderRepeat.NONE) {
                    Text(
                        stringResource(reminder.repeat.labelRes()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (overdue) {
                    Text(
                        stringResource(R.string.pet_detail_overdue),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
            OutlinedButton(onClick = onDone, enabled = enabled) {
                if (completing) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.pet_detail_done))
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(done: ReminderDone, zone: ZoneId) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val kind = stringResource(done.kind.labelRes())
        Text(
            done.title?.takeIf { it.isNotBlank() }?.let { "$kind · $it" } ?: kind,
            style = MaterialTheme.typography.bodyLarge,
        )
        done.doneAt?.let {
            Text(
                stringResource(R.string.pet_detail_history_done_on, formatDate(it, zone)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
