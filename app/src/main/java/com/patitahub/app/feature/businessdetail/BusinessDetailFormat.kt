package com.patitahub.app.feature.businessdetail

import com.patitahub.app.core.validation.PhoneNumber
import java.net.URLEncoder
import java.util.Locale

/** Funciones puras (sin Android) para armar textos y enlaces de la ficha; así se pueden testear. */

/** Precio en formato boliviano: "Bs 85,50" (coma decimal, punto de miles). */
fun formatBs(amount: Double): String {
    val text = String.format(Locale.US, "%,.2f", amount) // 1,234.50
    val swapped = text.replace(',', '#').replace('.', ',').replace('#', '.')
    return "Bs $swapped"
}

private fun encode(text: String): String = URLEncoder.encode(text, "UTF-8").replace("+", "%20")

/** `geo:lat,lng?q=lat,lng(nombre)` para abrir en cualquier app de mapas. */
fun geoUri(lat: Double, lng: Double, label: String): String {
    val coords = String.format(Locale.US, "%.6f,%.6f", lat, lng)
    return "geo:$coords?q=$coords(${encode(label)})"
}

/** `tel:+591XXXXXXXX`, o null si el número no es válido. */
fun dialUri(phone: String?): String? = PhoneNumber.parse(phone)?.let { "tel:${it.e164}" }

/** `https://wa.me/591XXXXXXXX` (sin el +), o null si el número no es válido. */
fun whatsappUrl(phone: String?): String? =
    PhoneNumber.parse(phone)?.let { "https://wa.me/${it.e164.removePrefix("+")}" }

/** Deja la URL lista para abrir (agrega https:// si falta). Null si está vacía. */
fun normalizeWebUrl(raw: String?): String? {
    val url = raw?.trim().orEmpty()
    if (url.isEmpty()) return null
    return if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
}
