package com.patitahub.app.core.business

import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.geo.LatLng
import com.patitahub.app.core.model.AdminBusiness
import com.patitahub.app.core.model.Business
import com.patitahub.app.core.model.BusinessDraft
import com.patitahub.app.core.model.BusinessPin
import com.patitahub.app.core.model.BusinessStatus
import com.patitahub.app.core.model.ProDetails
import com.patitahub.app.core.model.Product
import com.patitahub.app.core.model.ProductDraft
import com.patitahub.app.core.model.PublicBusiness
import java.time.Instant

/** Precio del plan Pro (app_config, D-037): [costCredits] créditos por [days] días. */
data class ProOffer(val costCredits: Int, val days: Int)

/** Negocios y stock (tablas `businesses` y `products`, migración 0002). */
interface BusinessRepository {
    // Dueño
    suspend fun myBusiness(): DataResult<Business?>
    suspend fun create(draft: BusinessDraft): DataResult<Business>
    suspend fun update(id: String, draft: BusinessDraft): DataResult<Business>
    suspend fun updatePro(id: String, pro: ProDetails): DataResult<Business>
    suspend fun myProducts(businessId: String): DataResult<List<Product>>

    /** Precio vigente del plan Pro. */
    suspend fun proOffer(): DataResult<ProOffer>

    /**
     * Compra un período de Pro con los créditos del dueño (la BD cobra y extiende, D-037).
     * Devuelve el nuevo vencimiento. Falla con INSUFFICIENT_CREDITS si no alcanza.
     */
    suspend fun buyPro(): DataResult<Instant>

    /** Crea ([productId] null) o edita un producto. */
    suspend fun saveProduct(businessId: String, productId: String?, draft: ProductDraft): DataResult<Product>
    suspend fun setProductAvailable(productId: String, available: Boolean): DataResult<Unit>
    suspend fun deleteProduct(productId: String): DataResult<Unit>

    // Público (solo negocios verificados)
    suspend fun nearby(center: LatLng, radiusKm: Int): DataResult<List<BusinessPin>>
    suspend fun publicBusiness(id: String): DataResult<PublicBusiness?>
    suspend fun publicProducts(businessId: String): DataResult<List<Product>>
}

/** Acciones del panel admin sobre negocios (spec 5.7). */
interface AdminBusinessRepository {
    /** Todos los negocios (el panel filtra y ordena). */
    suspend fun list(): DataResult<List<AdminBusiness>>
    suspend fun verify(id: String): DataResult<Unit>
    suspend fun reject(id: String, reason: String): DataResult<Unit>

    /** Activa el Pro hasta [until] o lo quita con null. */
    suspend fun setPro(id: String, until: Instant?): DataResult<Unit>
}
