package com.patitahub.app.feature.lostpets

import android.graphics.drawable.Drawable
import android.view.MotionEvent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.patitahub.app.R
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.feature.map.MarkerIcons
import com.patitahub.app.feature.map.MarkerStyle
import com.patitahub.app.feature.map.setNightMode
import com.patitahub.app.ui.theme.Blanco
import com.patitahub.app.ui.theme.LocalDarkTheme
import com.patitahub.app.ui.theme.LocalMarkerColors
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker

data class SightingMarker(val position: LatLng, val title: String)

/** Estado que no debe provocar recomposición. */
private class FitHolder {
    var fittedKey: Any? = null
}

/**
 * Mapa chico de la ficha de una perdida (vista del dueño): la publicación (huella)
 * y un marcador por avistamiento (lupa). Encuadra todos los puntos.
 */
@Composable
fun SightingsMap(
    postLocation: LatLng,
    postTitle: String,
    sightings: List<SightingMarker>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val medium = LocalMarkerColors.current.strong.toArgb()
    val white = Blanco.toArgb()
    val night = LocalDarkTheme.current
    val markers = remember { MarkerIcons(context) }
    val postStyle = MarkerStyle(R.drawable.ic_paw_filled, fill = medium, content = white, ring = white)
    val sightingStyle = MarkerStyle(R.drawable.ic_search_filled, fill = white, content = medium, ring = medium)
    val holder = remember { FitHolder() }
    val copyright = remember { CopyrightOverlay(context) }
    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 9.0
            maxZoomLevel = 19.0
            isVerticalMapRepetitionEnabled = false
            isHorizontalMapRepetitionEnabled = false
            controller.setZoom(16.0)
            // Está dentro de una pantalla con scroll: que el dedo mueva el mapa y no la pantalla.
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> view.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }
    }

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
        modifier = modifier.clipToBounds(),
        update = { map ->
            map.setNightMode(night, copyright)
            map.overlays.clear()
            map.overlays += marker(map, postLocation, postTitle, markers.get(postStyle))
            sightings.forEach { map.overlays += marker(map, it.position, it.title, markers.get(sightingStyle)) }
            map.overlays += copyright
            map.invalidate()

            val key = listOf(postLocation) + sightings.map { it.position }
            if (holder.fittedKey != key) {
                holder.fittedKey = key
                fit(map, key)
            }
        },
    )
}

private fun marker(map: MapView, position: LatLng, title: String, pin: Drawable) = Marker(map).apply {
    this.position = GeoPoint(position.lat, position.lng)
    this.title = title
    icon = pin
    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
}

private fun fit(map: MapView, points: List<LatLng>) {
    val geo = points.map { GeoPoint(it.lat, it.lng) }
    val apply = {
        val box = BoundingBox.fromGeoPoints(geo)
        if (geo.size == 1 || (box.latitudeSpan < 1e-4 && box.longitudeSpan < 1e-4)) {
            map.controller.setZoom(16.0)
            map.controller.setCenter(geo.first())
        } else {
            map.zoomToBoundingBox(box, false, (48 * map.resources.displayMetrics.density).toInt())
        }
    }
    if (map.width > 0 && map.height > 0) apply() else map.addOnFirstLayoutListener { _, _, _, _, _ -> apply() }
}
