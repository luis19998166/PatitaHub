package com.patitahub.app.feature.lostpets

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.patitahub.app.R
import com.patitahub.app.core.model.PostKind
import com.patitahub.app.core.model.PostPin
import com.patitahub.app.feature.business.CenteredLoading
import com.patitahub.app.feature.business.ErrorWithRetry
import com.patitahub.app.feature.business.MessageBlock
import com.patitahub.app.feature.credits.formatDateTime


@Composable
fun LostPetsScreen(
    onOpenPost: (postId: String) -> Unit,
    onCreatePost: (kind: PostKind) -> Unit,
    viewModel: LostPetsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = LostTab.entries[tabIndex]
    var menuOpen by remember { mutableStateOf(false) }

    LifecycleResumeEffect(viewModel, tab) {
        viewModel.refresh(tab)
        onPauseOrDispose { }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            Box {
                ExtendedFloatingActionButton(
                    onClick = { menuOpen = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.posts_list_fab)) },
                )
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.posts_list_fab_lost)) },
                        onClick = { menuOpen = false; onCreatePost(PostKind.LOST) },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.posts_list_fab_adoption)) },
                        onClick = { menuOpen = false; onCreatePost(PostKind.ADOPTION) },
                    )
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(selectedTabIndex = tabIndex) {
                val labels = listOf(
                    R.string.posts_list_tab_lost,
                    R.string.posts_list_tab_adoption,
                    R.string.posts_list_tab_mine,
                )
                labels.forEachIndexed { index, res ->
                    Tab(
                        selected = tabIndex == index,
                        onClick = { tabIndex = index },
                        text = { Text(stringResource(res), maxLines = 1) },
                    )
                }
            }
            when (tab) {
                LostTab.LOST -> NearbyList(
                    list = state.lost,
                    emptyRes = R.string.posts_list_empty_lost,
                    radiusKm = state.radiusKm,
                    usingZoneCenter = state.usingZoneCenter,
                    mediaUrl = viewModel::mediaUrl,
                    onOpenPost = onOpenPost,
                    onRetry = { viewModel.refresh(LostTab.LOST) },
                )
                LostTab.ADOPTION -> NearbyList(
                    list = state.adoption,
                    emptyRes = R.string.posts_list_empty_adoption,
                    radiusKm = state.radiusKm,
                    usingZoneCenter = state.usingZoneCenter,
                    mediaUrl = viewModel::mediaUrl,
                    onOpenPost = onOpenPost,
                    onRetry = { viewModel.refresh(LostTab.ADOPTION) },
                )
                LostTab.MINE -> MineList(
                    list = state.mine,
                    mediaUrl = viewModel::mediaUrl,
                    onOpenPost = onOpenPost,
                    onRetry = { viewModel.refresh(LostTab.MINE) },
                )
            }
        }
    }
}

private val LIST_PADDING = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp)

@Composable
private fun NearbyList(
    list: PostListState<PostPin>,
    emptyRes: Int,
    radiusKm: Int,
    usingZoneCenter: Boolean,
    mediaUrl: (String) -> String,
    onOpenPost: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when {
        list.isLoading -> CenteredLoading()
        list.error != null && !list.loaded -> ErrorWithRetry(list.error, onRetry)
        else -> LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = LIST_PADDING,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(R.string.posts_list_radius, radiusKm),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (usingZoneCenter) {
                        Text(
                            stringResource(R.string.posts_list_zone_center),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (list.items.isEmpty()) {
                item {
                    MessageBlock(null, stringResource(emptyRes), Modifier.padding(top = 32.dp))
                }
            }
            items(list.items, key = { it.id }) { pin ->
                PostCard(
                    photoUrl = mediaUrl(pin.photoKey),
                    title = postTitle(pin.petName, pin.species, pin.kind),
                    subtitle = pin.species.label(),
                    detail = pin.lostAt.takeIf { pin.kind == PostKind.LOST }
                        ?.let { stringResource(R.string.posts_list_lost_at, formatDateTime(it)) }
                        ?: pin.createdAt?.let { stringResource(R.string.posts_list_published_at, formatDateTime(it)) },
                    trailing = distanceText(pin.distanceKm),
                    onClick = { onOpenPost(pin.id) },
                )
            }
        }
    }
}

@Composable
private fun MineList(
    list: PostListState<MyPostItem>,
    mediaUrl: (String) -> String,
    onOpenPost: (String) -> Unit,
    onRetry: () -> Unit,
) {
    when {
        list.isLoading -> CenteredLoading()
        list.error != null && !list.loaded -> ErrorWithRetry(list.error, onRetry)
        list.items.isEmpty() -> MessageBlock(null, stringResource(R.string.posts_list_empty_mine))
        else -> LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = LIST_PADDING,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(list.items, key = { it.post.id }) { item ->
                val post = item.post
                PostCard(
                    photoUrl = mediaUrl(post.photoKey),
                    title = postTitle(post.petName, post.species, post.kind),
                    subtitle = post.kind.label(),
                    detail = post.createdAt?.let { stringResource(R.string.posts_list_published_at, formatDateTime(it)) },
                    statusLabel = item.status.label(post.kind),
                    onClick = { onOpenPost(post.id) },
                )
            }
        }
    }
}

@Composable
private fun distanceText(km: Double): String =
    if (km < 1.0) {
        stringResource(R.string.posts_list_distance_meters, (Math.round(km * 100.0) * 10).toInt())
    } else {
        stringResource(R.string.posts_list_distance, formatKm(km))
    }

@Composable
private fun PostCard(
    photoUrl: String,
    title: String,
    subtitle: String,
    detail: String?,
    onClick: () -> Unit,
    trailing: String? = null,
    statusLabel: String? = null,
) {
    OutlinedCard(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = photoUrl,
                contentDescription = stringResource(R.string.posts_list_photo_description),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(12.dp)),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium)
                detail?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                trailing?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
                statusLabel?.let {
                    AssistChip(onClick = onClick, label = { Text(it) })
                }
            }
        }
    }
}
