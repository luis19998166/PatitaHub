package com.patitahub.app.feature.business

import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.view.MotionEvent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.patitahub.app.R
import com.patitahub.app.core.config.MapConfig
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.feature.map.setNightMode
import com.patitahub.app.ui.theme.Error
import com.patitahub.app.ui.theme.LocalDarkTheme
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Polygon

private const val PIN_SIZE_DP = 44
private const val INITIAL_ZOOM = 16.0

/** Estado interno que no debe provocar recomposición. */
private class PickerHolder {
    var shownVersion = -1
    var zoneKey: List<Any>? = null
}

/**
 * Selector de ubicación: mapa osmdroid con un pin fijo en el centro; el punto elegido es el centro del mapa.
 * [recenterVersion] sube cada vez que hay que mover el mapa a [center] (p. ej. "Usar mi ubicación").
 */
@Composable
fun LocationPickerMap(
    center: LatLng,
    recenterVersion: Int,
    config: MapConfig,
    onCenterChange: (LatLng) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val zoneColor = MaterialTheme.colorScheme.secondary.toArgb()
    val pinColor = Error // rojo fuerte también de noche
    val night = LocalDarkTheme.current
    val currentOnCenterChange = rememberUpdatedState(onCenterChange)
    val holder = remember { PickerHolder() }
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
            controller.setZoom(INITIAL_ZOOM)
            // El mapa vive dentro de una pantalla con scroll: que el dedo mueva el mapa y no la pantalla.
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> view.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> view.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
            addMapListener(object : MapListener {
                override fun onScroll(event: ScrollEvent?): Boolean {
                    if (width == 0) return false
                    val c = mapCenter
                    currentOnCenterChange.value(LatLng(c.latitude, c.longitude))
                    return false
                }

                override fun onZoom(event: ZoomEvent?): Boolean = false
            })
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

    Box(modifier.clipToBounds()) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.matchParentSize(),
            update = { map ->
                map.setNightMode(night, copyright)
                val zoneKey = listOf(config.zoneCenter.lat, config.zoneCenter.lng, config.zoneRadiusKm, zoneColor)
                if (holder.zoneKey != zoneKey) {
                    holder.zoneKey = zoneKey
                    map.overlays.clear()
                    map.overlays += Polygon(map).apply {
                        points = Polygon.pointsAsCircle(
                            GeoPoint(config.zoneCenter.lat, config.zoneCenter.lng),
                            config.zoneRadiusKm * 1000,
                        )
                        val width = 2f * density
                        outlinePaint.color = zoneColor
                        outlinePaint.strokeWidth = width
                        outlinePaint.pathEffect = DashPathEffect(floatArrayOf(width * 4, width * 3), 0f)
                        fillPaint.color = AndroidColor.TRANSPARENT
                        infoWindow = null
                        setOnClickListener { _, _, _ -> false }
                    }
                    map.overlays += copyright
                    map.invalidate()
                }
                if (holder.shownVersion != recenterVersion) {
                    holder.shownVersion = recenterVersion
                    map.controller.setCenter(GeoPoint(center.lat, center.lng))
                }
            },
        )
        // Pin fijo: la punta queda justo en el centro del mapa.
        Icon(
            Icons.Filled.LocationOn,
            contentDescription = stringResource(R.string.biz_edit_pin_description),
            tint = pinColor,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-PIN_SIZE_DP / 2).dp)
                .size(PIN_SIZE_DP.dp),
        )
    }
}
