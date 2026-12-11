package com.patitahub.app.feature.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import com.patitahub.app.R
import com.patitahub.app.core.model.BusinessType

/** Aspecto de un marcador: ícono [content] sobre un círculo [fill] con borde [ring]. */
data class MarkerStyle(
    @param:DrawableRes val icon: Int,
    val fill: Int,
    val content: Int,
    val ring: Int,
    val scale: Float = 1f,
)

/** Ícono que representa al punto en el mapa: el mismo de los filtros, en su versión rellena. */
@DrawableRes
fun MapPoint.markerIcon(): Int = when (layer) {
    MapLayer.LOST -> R.drawable.ic_paw_filled
    MapLayer.ADOPTION -> R.drawable.ic_heart_filled
    MapLayer.BUSINESSES -> when (businessType) {
        BusinessType.VET -> R.drawable.ic_vet_filled
        BusinessType.SHOP -> R.drawable.ic_shop_filled
        null -> R.drawable.ic_business_filled
    }
}

/** Dibuja y guarda los marcadores, para no rehacerlos en cada actualización del mapa. */
class MarkerIcons(private val context: Context) {
    private val cache = mutableMapOf<MarkerStyle, Drawable>()

    fun get(style: MarkerStyle): Drawable = cache.getOrPut(style) { draw(style) }

    /** La punta queda en el centro de abajo: usar `ANCHOR_CENTER, ANCHOR_BOTTOM`. */
    private fun draw(style: MarkerStyle): BitmapDrawable {
        val unit = context.resources.displayMetrics.density * style.scale
        val bitmap: Bitmap = createBitmap((DIAMETER * unit).toInt(), ((DIAMETER + TIP) * unit).toInt())
        val canvas = Canvas(bitmap)
        val center = DIAMETER * unit / 2
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        paint.color = style.ring
        canvas.drawPath(
            Path().apply {
                moveTo(center - 8 * unit, (DIAMETER - 5) * unit)
                lineTo(center + 8 * unit, (DIAMETER - 5) * unit)
                lineTo(center, (DIAMETER + TIP) * unit)
                close()
            },
            paint,
        )
        canvas.drawCircle(center, center, center, paint)
        paint.color = style.fill
        canvas.drawCircle(center, center, center - RING * unit, paint)

        ContextCompat.getDrawable(context, style.icon)?.mutate()?.apply {
            val half = ICON * unit / 2
            setTint(style.content)
            setBounds((center - half).toInt(), (center - half).toInt(), (center + half).toInt(), (center + half).toInt())
            draw(canvas)
        }
        return bitmap.toDrawable(context.resources)
    }

    private companion object {
        // En dp.
        const val DIAMETER = 38f
        const val TIP = 6f
        const val RING = 2.5f
        const val ICON = 19f
    }
}
