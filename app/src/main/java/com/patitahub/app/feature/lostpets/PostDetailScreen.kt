package com.patitahub.app.feature.lostpets

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.core.model.PostDetail
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostStatus
import com.patitahub.app.core.model.ReportTarget
import com.patitahub.app.core.model.Sighting
import com.patitahub.app.feature.reports.ReportIconButton
import com.patitahub.app.feature.reports.ReportTextButton
import com.patitahub.app.feature.business.CenteredLoading
import com.patitahub.app.feature.business.ErrorWithRetry
import com.patitahub.app.feature.business.MessageBlock
import com.patitahub.app.feature.businessdetail.dialUri
import com.patitahub.app.feature.businessdetail.geoUri
import com.patitahub.app.feature.businessdetail.launchUri
import com.patitahub.app.feature.businessdetail.whatsappUrl
import com.patitahub.app.feature.credits.formatDateTime
import com.patitahub.app.ui.components.BackTopAppBar
import com.patitahub.app.ui.components.message
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostDetailScreen(
    postId: String,
    onBack: () -> Unit,
    onAddSighting: () -> Unit,
    viewModel: PostDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmResolve by remember { mutableStateOf(false) }

    // Recarga al volver (p. ej. de agregar un avistamiento).
    LifecycleResumeEffect(postId) {
        viewModel.start(postId)
        onPauseOrDispose { }
    }

    val markedLost = stringResource(R.string.post_detail_marked_lost)
    val markedAdoption = stringResource(R.string.post_detail_marked_adoption)
    LaunchedEffect(state.resolvedKind) {
        val kind = state.resolvedKind ?: return@LaunchedEffect
        snackbar.showSnackbar(if (kind == PostKind.LOST) markedLost else markedAdoption)
        viewModel.consumeResolved()
    }
    val resolveError = state.resolveError?.message()
    LaunchedEffect(state.resolveError) {
        if (resolveError != null) {
            snackbar.showSnackbar(resolveError)
            viewModel.consumeResolveError()
        }
    }

    val post = state.post
    Scaffold(
        topBar = {
            BackTopAppBar(post?.kind?.label().orEmpty(), onBack = onBack) {
                // Reportar (spec 5.6): solo publicaciones ajenas y vigentes.
                if (post != null && !post.isMine && post.status == PostStatus.ACTIVE) {
                    ReportIconButton(ReportTarget.POST, post.id)
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        when {
            state.isLoading -> CenteredLoading(Modifier.padding(padding))
            state.error != null -> ErrorWithRetry(state.error!!, viewModel::refresh, Modifier.padding(padding))
            post == null || state.unavailable ->
                MessageBlock(null, stringResource(R.string.post_detail_unavailable), Modifier.padding(padding))
            else -> PostContent(
                post = post,
                state = state,
                viewModel = viewModel,
                onAddSighting = onAddSighting,
                onMarkResolved = { confirmResolve = true },
                modifier = Modifier.padding(padding),
            )
        }
    }

    if (confirmResolve && post != null) {
        AlertDialog(
            onDismissRequest = { confirmResolve = false },
            text = {
                Text(
                    stringResource(
                        if (post.kind == PostKind.LOST) R.string.post_detail_confirm_lost else R.string.post_detail_confirm_adoption,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmResolve = false
                    viewModel.resolve()
                }) { Text(stringResource(R.string.post_detail_confirm_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmResolve = false }) { Text(stringResource(R.string.post_detail_confirm_no)) }
            },
        )
    }
}

@Composable
private fun PostContent(
    post: PostDetail,
    state: PostDetailUiState,
    viewModel: PostDetailViewModel,
    onAddSighting: () -> Unit,
    onMarkResolved: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val zone = viewModel.zone
    val title = postTitle(post.petName, post.species, post.kind)
    val whatsappText = Uri.encode(stringResource(R.string.post_detail_whatsapp_text))
    val directionsLabel = title

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AsyncImage(
            model = viewModel.mediaUrl(post.photoKey),
            contentDescription = stringResource(R.string.post_detail_photo_description),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(260.dp),
        )
        Column(
            Modifier.padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.headlineSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusChip(state.status, post.kind)
                    Text(
                        stringResource(R.string.post_detail_species, post.species.label()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (post.kind == PostKind.LOST) {
                    post.lostAt?.let { Text(stringResource(R.string.post_detail_lost_at, formatDateTime(it, zone))) }
                } else {
                    post.reason?.let { Text(stringResource(R.string.post_detail_reason, it)) }
                    post.approxAge?.takeIf { it.isNotBlank() }?.let {
                        Text(stringResource(R.string.post_detail_age, it))
                    }
                }
                post.description?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(top = 4.dp))
                }
                val dateStyle = MaterialTheme.typography.bodySmall
                val dateColor = MaterialTheme.colorScheme.onSurfaceVariant
                post.createdAt?.let {
                    Text(stringResource(R.string.post_detail_published, formatDateTime(it, zone)), style = dateStyle, color = dateColor)
                }
                if (state.status == PostStatus.ACTIVE) {
                    post.expiresAt?.let {
                        Text(stringResource(R.string.post_detail_expires, formatDateTime(it, zone)), style = dateStyle, color = dateColor)
                    }
                }
            }

            OutlinedButton(
                onClick = { context.launchUri(geoUri(post.lat, post.lng, directionsLabel)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(R.string.post_detail_directions)) }

            if (state.canReportSighting) {
                Button(onClick = onAddSighting, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.post_detail_i_saw_it))
                }
            }

            if (state.canContact) {
                ContactBlock(
                    heading = stringResource(R.string.post_detail_contact, post.ownerName),
                    phone = post.ownerPhone,
                    whatsappText = whatsappText,
                )
            }

            if (state.canResolve) {
                Button(onClick = onMarkResolved, enabled = !state.isResolving, modifier = Modifier.fillMaxWidth()) {
                    if (state.isResolving) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            stringResource(
                                if (post.kind == PostKind.LOST) R.string.post_detail_mark_lost else R.string.post_detail_mark_adoption,
                            ),
                        )
                    }
                }
            }

            if (post.kind == PostKind.LOST && post.isMine) {
                HorizontalDivider()
                OwnerSightings(post, state.sightings, viewModel, zone, whatsappText)
            } else if (post.kind == PostKind.LOST && state.sightings.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    stringResource(R.string.post_detail_my_sightings_title, state.sightings.size),
                    style = MaterialTheme.typography.titleMedium,
                )
                state.sightings.forEach { SightingItem(it, viewModel, zone, whatsappText, showAuthor = false) }
            }
        }
    }
}

@Composable
private fun StatusChip(status: PostStatus, kind: PostKind) {
    val highlighted = status != PostStatus.ACTIVE
    AssistChip(
        onClick = {},
        label = { Text(status.label(kind)) },
        colors = if (highlighted) {
            androidx.compose.material3.AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                labelColor = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        } else {
            androidx.compose.material3.AssistChipDefaults.assistChipColors()
        },
    )
}

@Composable
private fun ContactBlock(heading: String, phone: String, whatsappText: String) {
    val context = LocalContext.current
    val whatsapp = whatsappUrl(phone)?.let { "$it?text=$whatsappText" }
    val dial = dialUri(phone)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(heading, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (whatsapp != null) {
                Button(onClick = { context.launchUri(whatsapp) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.post_detail_whatsapp))
                }
            }
            if (dial != null) {
                OutlinedButton(onClick = { context.launchUri(dial) }, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.post_detail_call))
                }
            }
        }
    }
}

@Composable
private fun OwnerSightings(
    post: PostDetail,
    sightings: List<Sighting>,
    viewModel: PostDetailViewModel,
    zone: ZoneId,
    whatsappText: String,
) {
    Text(
        stringResource(R.string.post_detail_sightings_title, sightings.size),
        style = MaterialTheme.typography.titleMedium,
    )
    val postPin = stringResource(R.string.post_detail_map_post)
    val markers = sightings.map { s ->
        SightingMarker(
            s.location,
            stringResource(
                R.string.post_detail_map_sighting,
                s.seenAt?.let { formatDateTime(it, zone) }.orEmpty(),
            ),
        )
    }
    SightingsMap(
        postLocation = post.location,
        postTitle = postPin,
        sightings = markers,
        modifier = Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(16.dp)),
    )
    if (sightings.isEmpty()) {
        Text(
            stringResource(R.string.post_detail_sightings_empty),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    } else {
        sightings.forEach { SightingItem(it, viewModel, zone, whatsappText, showAuthor = true) }
    }
}

@Composable
private fun SightingItem(
    sighting: Sighting,
    viewModel: PostDetailViewModel,
    zone: ZoneId,
    whatsappText: String,
    showAuthor: Boolean,
) {
    val seenAt: Instant? = sighting.seenAt
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AsyncImage(
                    model = viewModel.mediaUrl(sighting.photoKey),
                    contentDescription = stringResource(R.string.post_detail_sighting_photo_description),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)),
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    seenAt?.let {
                        Text(
                            stringResource(R.string.post_detail_sighting_date, formatDateTime(it, zone)),
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    sighting.comment?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    if (showAuthor) {
                        Text(
                            stringResource(R.string.post_detail_sighting_by, sighting.authorName),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (showAuthor) {
                val context = LocalContext.current
                val whatsapp = whatsappUrl(sighting.authorPhone)?.let { "$it?text=$whatsappText" }
                val dial = dialUri(sighting.authorPhone)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (whatsapp != null) {
                        Button(onClick = { context.launchUri(whatsapp) }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.post_detail_whatsapp))
                        }
                    }
                    if (dial != null) {
                        OutlinedButton(onClick = { context.launchUri(dial) }, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.post_detail_call))
                        }
                    }
                }
                if (!sighting.isMine) {
                    ReportTextButton(ReportTarget.SIGHTING, sighting.id, Modifier.align(Alignment.End))
                }
            }
        }
    }
}
