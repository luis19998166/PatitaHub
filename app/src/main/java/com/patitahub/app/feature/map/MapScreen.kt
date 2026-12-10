package com.patitahub.app.feature.map

import com.patitahub.app.core.model.BusinessType
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.patitahub.app.R
import kotlin.math.roundToInt

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION,
)

@Composable
fun MapScreen(
    onOpenBusiness: (businessId: String) -> Unit,
    onOpenPost: (postId: String) -> Unit,
    viewModel: MapViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result -> viewModel.onLocationPermissionResult(result.values.any { it }) }

    LaunchedEffect(Unit) {
        if (state.locationStatus == LocationStatus.UNKNOWN) {
            if (viewModel.hasLocationPermission()) viewModel.locate() else permissionLauncher.launch(LOCATION_PERMISSIONS)
        }
    }

    // Al volver (p. ej. después de publicar) se recargan los puntos.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshPoints()
        onPauseOrDispose { }
    }

    var panelHeightPx by remember { mutableIntStateOf(0) }

    Box(Modifier.fillMaxSize()) {
        OsmMap(
            state = state,
            onPointClick = { point ->
                if (point.layer == MapLayer.BUSINESSES) viewModel.select(point) else onOpenPost(point.id)
            },
            modifier = Modifier.fillMaxSize(),
            bottomPaddingPx = panelHeightPx,
        )

        LayerChips(
            state = state,
            onToggleLayer = viewModel::toggleLayer,
            onToggleType = viewModel::toggleBusinessType,
            modifier = Modifier.align(Alignment.TopStart),
        )

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp)
                .onSizeChanged { panelHeightPx = it.height },
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SmallFloatingActionButton(
                onClick = {
                    if (viewModel.hasLocationPermission()) viewModel.locate() else permissionLauncher.launch(LOCATION_PERMISSIONS)
                },
            ) {
                if (state.locationStatus == LocationStatus.LOCATING) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Filled.MyLocation, contentDescription = stringResource(R.string.map_my_location))
                }
            }
            state.selected?.let { point ->
                if (point.layer == MapLayer.BUSINESSES) {
                    BusinessPreviewCard(
                        point = point,
                        onOpen = { onOpenBusiness(point.id) },
                        onClose = { viewModel.select(null) },
                    )
                } else {
                    SelectedPointCard(point = point, onClose = { viewModel.select(null) })
                }
            }
            RadiusPanel(
                state = state,
                onRadiusChange = viewModel::onRadiusChange,
                onRadiusChangeFinished = viewModel::onRadiusChangeFinished,
            )
        }
    }
}

@Composable
private fun LayerChips(
    state: MapUiState,
    onToggleLayer: (MapLayer) -> Unit,
    onToggleType: (BusinessType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MapChip(MapLayer.BUSINESSES in state.layers, R.string.map_layer_businesses, Icons.Filled.Store) {
                onToggleLayer(MapLayer.BUSINESSES)
            }
            MapChip(MapLayer.LOST in state.layers, R.string.map_layer_lost, Icons.Filled.Pets) {
                onToggleLayer(MapLayer.LOST)
            }
            MapChip(MapLayer.ADOPTION in state.layers, R.string.map_layer_adoption, Icons.Filled.Favorite) {
                onToggleLayer(MapLayer.ADOPTION)
            }
        }
        if (MapLayer.BUSINESSES in state.layers) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MapChip(BusinessType.VET in state.businessTypes, R.string.map_type_vet, Icons.Filled.LocalHospital) {
                    onToggleType(BusinessType.VET)
                }
                MapChip(BusinessType.SHOP in state.businessTypes, R.string.map_type_shop, Icons.Filled.ShoppingBag) {
                    onToggleType(BusinessType.SHOP)
                }
            }
        }
    }
}

@Composable
private fun MapChip(selected: Boolean, label: Int, icon: ImageVector, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
        colors = FilterChipDefaults.filterChipColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = FilterChipDefaults.filterChipElevation(elevation = 2.dp),
    )
}

@Composable
private fun RadiusPanel(
    state: MapUiState,
    onRadiusChange: (Int) -> Unit,
    onRadiusChangeFinished: () -> Unit,
) {
    val config = state.config
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            statusMessage(state.locationStatus)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.map_radius), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(stringResource(R.string.map_radius_value, state.radiusKm), style = MaterialTheme.typography.titleSmall)
            }
            Slider(
                value = state.radiusKm.toFloat(),
                onValueChange = { onRadiusChange(it.roundToInt()) },
                onValueChangeFinished = onRadiusChangeFinished,
                valueRange = config.searchMinKm.toFloat()..config.searchMaxKm.toFloat(),
                steps = (config.searchMaxKm - config.searchMinKm - 1).coerceAtLeast(0),
            )
            if (state.visiblePoints.isEmpty()) {
                Text(
                    stringResource(R.string.map_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun statusMessage(status: LocationStatus): String? = when (status) {
    LocationStatus.NO_PERMISSION -> stringResource(R.string.map_status_no_permission)
    LocationStatus.OUTSIDE_ZONE -> stringResource(R.string.map_status_outside_zone)
    LocationStatus.UNAVAILABLE -> stringResource(R.string.map_status_unavailable)
    LocationStatus.LOCATING -> stringResource(R.string.map_status_locating)
    LocationStatus.UNKNOWN, LocationStatus.FOUND -> null
}

@Composable
private fun SelectedPointCard(point: MapPoint, onClose: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(point.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
            }
        }
    }
}
