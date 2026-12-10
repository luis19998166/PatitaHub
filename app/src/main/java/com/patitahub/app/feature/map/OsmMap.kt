package com.patitahub.app.feature.map

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.patitahub.app.core.geo.LatLng
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon

/** Colores del mapa, tomados del tema. */
private data class MapColors(
    val zone: Int,
    val search: Int,
    val searchFill: Int,
    val business: Int,
    val businessPro: Int,
    val lost: Int,
    val adoption: Int,
)

/** Estado que no debe provocar recomposición (cámara ya encuadrada). */
private class CameraHolder {
    var fittedVersion = -1
}

/**
 * Mapa OpenStreetMap (osmdroid, D-021) envuelto para Compose.
 * Dibuja la zona de servicio, el círculo de búsqueda, la ubicación del usuario y los puntos.
 */
@Composable
fun OsmMap(
    state: MapUiState,
    onPointClick: (MapPoint) -> Unit,
    modifier: Modifier = Modifier,
    bottomPaddingPx: Int = 0,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val colors = remember(scheme) {
        MapColors(
            zone = scheme.secondary.toArgb(),
            search = scheme.primary.toArgb(),
            searchFill = scheme.primary.copy(alpha = 0.12f).toArgb(),
            business = scheme.secondary.toArgb(),
            businessPro = scheme.tertiary.toArgb(),
            lost = Color(0xFFD32F2F).toArgb(),
            adoption = scheme.primary.toArgb(),
        )
    }
    val currentOnPointClick = rememberUpdatedState(onPointClick)
    val camera = remember { CameraHolder() }
    val mapView = remember { createMapView(context) }
    val copyright = remember { CopyrightOverlay(context) }
    val userIcon = remember { userLocationIcon(density.density) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.clipToBounds(), // el MapView dibuja fuera de sus límites (barra de estado)
        update = { map ->
            map.overlays.clear()
            map.overlays += circle(map, state.config.zoneCenter, state.config.zoneRadiusKm, colors.zone, null, 2f * density.density, dashed = true)
            map.overlays += circle(map, state.center, state.radiusKm.toDouble(), colors.search, colors.searchFill, 2.5f * density.density)
            // Los Pro se dibujan al final para quedar encima.
            state.visiblePoints.sortedBy { it.isPro }.forEach { point ->
                val color = when (point.layer) {
                    MapLayer.BUSINESSES -> point.accentArgb?.toInt() ?: if (point.isPro) colors.businessPro else colors.business
                    MapLayer.LOST -> colors.lost
                    MapLayer.ADOPTION -> colors.adoption
                }
                map.overlays += Marker(map).apply {
                    position = point.position.toGeoPoint()
                    title = point.title
                    icon = pinIcon(map.context, color, if (point.isPro) PRO_PIN_SCALE else 1f)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    setOnMarkerClickListener { _, _ ->
                        currentOnPointClick.value(point)
                        true
                    }
                }
            }
            state.userLocation?.let { location ->
                map.overlays += Marker(map).apply {
                    position = location.toGeoPoint()
                    icon = userIcon
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    infoWindow = null
                    setOnMarkerClickListener { _, _ -> true }
                }
            }
            map.overlays += copyright
            map.invalidate()

            if (camera.fittedVersion != state.cameraVersion) {
                val animate = camera.fittedVersion >= 0
                camera.fittedVersion = state.cameraVersion
                fitCircle(map, state.center, state.radiusKm, animate, (24 * density.density).toInt(), bottomPaddingPx)
            }
        },
    )
}

private fun createMapView(context: Context) = MapView(context).apply {
    setTileSource(TileSourceFactory.MAPNIK)
    setMultiTouchControls(true)
    zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
    isTilesScaledToDpi = true
    minZoomLevel = 9.0
    maxZoomLevel = 19.0
    isVerticalMapRepetitionEnabled = false
    isHorizontalMapRepetitionEnabled = false
}

private fun circle(
    map: MapView,
    center: LatLng,
    radiusKm: Double,
    stroke: Int,
    fill: Int?,
    strokeWidth: Float,
    dashed: Boolean = false,
) = Polygon(map).apply {
    points = Polygon.pointsAsCircle(center.toGeoPoint(), radiusKm * 1000)
    outlinePaint.color = stroke
    outlinePaint.strokeWidth = strokeWidth
    if (dashed) {
        outlinePaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(strokeWidth * 4, strokeWidth * 3), 0f)
    }
    fillPaint.color = fill ?: AndroidColor.TRANSPARENT
    infoWindow = null
    setOnClickListener { _, _, _ -> false } // los toques pasan al mapa
}

/** Encuadra el círculo de búsqueda, dejando lugar abajo para el panel de controles. */
private fun fitCircle(map: MapView, center: LatLng, radiusKm: Int, animate: Boolean, borderPx: Int, bottomPx: Int) {
    val box = BoundingBox.fromGeoPoints(Polygon.pointsAsCircle(center.toGeoPoint(), radiusKm * 1000.0))
    // Se agranda la caja hacia el sur para que el círculo quede sobre el panel inferior.
    val apply = {
        val height = map.height.coerceAtLeast(1)
        val extra = box.latitudeSpan * bottomPx / (height - bottomPx).coerceAtLeast(1)
        val adjusted = BoundingBox(box.latNorth, box.lonEast, box.latSouth - extra, box.lonWest)
        map.zoomToBoundingBox(adjusted, animate, borderPx)
    }
    if (map.width > 0 && map.height > 0) apply() else map.addOnFirstLayoutListener { _, _, _, _, _ -> apply() }
}

private const val PRO_PIN_SCALE = 1.5f

private fun pinIcon(context: Context, color: Int, scale: Float = 1f): Drawable? {
    val base = ContextCompat.getDrawable(context, org.osmdroid.library.R.drawable.marker_default)?.mutate()
        ?.apply { setTint(color) } ?: return null
    if (scale == 1f) return base
    val width = (base.intrinsicWidth * scale).toInt()
    val height = (base.intrinsicHeight * scale).toInt()
    val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
    base.setBounds(0, 0, width, height)
    base.draw(android.graphics.Canvas(bitmap))
    return android.graphics.drawable.BitmapDrawable(context.resources, bitmap)
}

private fun userLocationIcon(density: Float) = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(0xFF1E88E5.toInt())
    setStroke((3 * density).toInt(), AndroidColor.WHITE)
    val size = (18 * density).toInt()
    setSize(size, size)
}

private fun LatLng.toGeoPoint() = GeoPoint(lat, lng)
