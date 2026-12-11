package com.patitahub.app.feature.mypets

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.core.model.Extension
import com.patitahub.app.core.model.Pet
import com.patitahub.app.feature.business.CenteredLoading
import com.patitahub.app.feature.business.ErrorWithRetry
import com.patitahub.app.feature.credits.formatDateTime
import com.patitahub.app.feature.lostpets.label
import com.patitahub.app.ui.components.message
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DAY_MONTH_FORMAT = DateTimeFormatter.ofPattern("dd/MM")

private fun formatDayMonth(instant: Instant, zone: ZoneId): String = DAY_MONTH_FORMAT.format(instant.atZone(zone))

@Composable
fun MyPetsScreen(
    onOpenPet: (petId: String) -> Unit,
    onAddPet: () -> Unit,
    viewModel: MyPetsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHost = remember { SnackbarHostState() }

    LifecycleResumeEffect(viewModel) {
        viewModel.refresh()
        onPauseOrDispose { }
    }

    LaunchedEffect(state.addPetRequested) {
        if (state.addPetRequested) {
            viewModel.onAddPetHandled()
            onAddPet()
        }
    }

    val completeMessage = state.completeError?.message()
    LaunchedEffect(state.completeError) {
        if (completeMessage != null) {
            snackbarHost.showSnackbar(completeMessage)
            viewModel.onCompleteErrorShown()
        }
    }

    NotificationPermissionEffect(hasReminders = state.reminders.isNotEmpty())

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHost) },
        floatingActionButton = {
            if (state.limits != null) {
                ExtendedFloatingActionButton(
                    onClick = viewModel::onAddPetClick,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.mypets_add)) },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val error = state.error
            when {
                state.isLoading -> CenteredLoading()
                error != null -> ErrorWithRetry(error, onRetry = viewModel::retry)
                state.pets.isEmpty() -> EmptyPets(onAdd = viewModel::onAddPetClick)
                else -> PetsContent(state, viewModel, onOpenPet)
            }
        }
    }

    val limits = state.limits
    if (state.showExtend && limits != null) {
        ExtendDialog(
            extension = Extension.PETS,
            limits = limits,
            isBuying = state.isBuying,
            error = state.extendError,
            onConfirm = viewModel::confirmExtend,
            onDismiss = viewModel::dismissExtend,
        )
    }
}

@Composable
private fun NotificationPermissionEffect(hasReminders: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    // Se pide una sola vez por apertura de la pantalla; si lo niegan, no se insiste.
    var asked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(hasReminders) {
        if (!hasReminders || asked) return@LaunchedEffect
        asked = true
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

@Composable
private fun EmptyPets(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MessageBlockText(stringResource(R.string.mypets_empty))
        Button(onClick = onAdd) { Text(stringResource(R.string.mypets_add)) }
    }
}

@Composable
private fun MessageBlockText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun PetsContent(state: MyPetsUiState, viewModel: MyPetsViewModel, onOpenPet: (String) -> Unit) {
    val limits = state.limits
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (limits != null) {
            item {
                Text(
                    stringResource(
                        R.string.mypets_usage,
                        limits.petsUsed,
                        limits.petsLimit,
                        limits.remindersUsed,
                        limits.remindersLimit,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (state.upcoming.isNotEmpty()) {
            item {
                Text(
                    stringResource(R.string.mypets_upcoming_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            items(state.upcoming, key = { "r-" + it.reminder.id }) { item ->
                UpcomingRow(state, item, onDone = { viewModel.complete(item.reminder.id) })
            }
            item { Spacer(Modifier.size(8.dp)) }
        }
        items(state.pets, key = { "p-" + it.id }) { pet ->
            PetCard(state, pet, photoUrl = pet.photoKey?.let(viewModel::mediaUrl), onClick = { onOpenPet(pet.id) })
        }
    }
}

@Composable
private fun UpcomingRow(state: MyPetsUiState, item: UpcomingReminder, onDone: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.mypets_reminder_line, stringResource(item.reminder.kind.labelRes()), item.petName),
                style = MaterialTheme.typography.bodyLarge,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    formatDateTime(item.dueAt, state.zone),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.isOverdue(item)) {
                    Text(
                        stringResource(R.string.mypets_overdue),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        TextButton(onClick = onDone) { Text(stringResource(R.string.mypets_done)) }
    }
}

@Composable
private fun PetCard(state: MyPetsUiState, pet: Pet, photoUrl: String?, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (photoUrl != null) {
                AsyncImage(
                    model = photoUrl,
                    contentDescription = pet.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(56.dp).clip(CircleShape),
                )
            } else {
                Box(
                    Modifier.size(56.dp).clip(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(painterResource(R.drawable.ic_paw_filled), contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(pet.name, style = MaterialTheme.typography.titleMedium)
                Text(pet.species.label(), style = MaterialTheme.typography.bodyMedium)
                val next = state.nextFor(pet.id)
                Text(
                    if (next != null) {
                        stringResource(
                            R.string.mypets_next,
                            stringResource(next.reminder.kind.labelRes()),
                            formatDayMonth(next.dueAt, state.zone),
                        )
                    } else {
                        stringResource(R.string.mypets_no_reminders)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
