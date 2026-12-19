package com.patitahub.app.testing

import com.patitahub.app.core.business.AdminBusinessRepository
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.business.ProOffer
import com.patitahub.app.core.data.DataError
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

/** Repositorio en memoria. [failWith] hace fallar la próxima llamada con ese error. */
class FakeBusinessRepository : BusinessRepository, AdminBusinessRepository {
    var business: Business? = null
    val products = mutableListOf<Product>()
    var publicBusinesses = mutableMapOf<String, PublicBusiness>()
    var publicProductsById = mutableMapOf<String, List<Product>>()
    var pins = listOf<BusinessPin>()
    var adminBusinesses = mutableListOf<AdminBusiness>()
    var failWith: DataError? = null
    var offer = ProOffer(costCredits = 50, days = 30)

    /** Saldo del dueño para buyPro; se descuenta como en la BD. */
    var ownerCredits = 0

    val calls = mutableListOf<String>()
    private var nextId = 1

    private fun <T> respond(name: String, value: () -> T): DataResult<T> {
        calls += name
        failWith?.let { failWith = null; return DataResult.Failure(it) }
        return DataResult.Success(value())
    }

    override suspend fun myBusiness() = respond("myBusiness") { business }

    override suspend fun create(draft: BusinessDraft) = respond("create") {
        testBusiness(name = draft.name, type = draft.type.db, lat = draft.location.lat, lng = draft.location.lng)
            .also { business = it }
    }

    override suspend fun update(id: String, draft: BusinessDraft) = respond("update") {
        val old = requireNotNull(business)
        old.copy(name = draft.name, typeDb = draft.type.db, lat = draft.location.lat, lng = draft.location.lng)
            .also { business = it }
    }

    override suspend fun updatePro(id: String, pro: ProDetails) = respond("updatePro") {
        requireNotNull(business).copy(
            contactPhone = pro.contactPhone, description = pro.description, openingHours = pro.openingHours,
            accentColorKey = pro.accentColor?.key, facebookUrl = pro.facebookUrl, instagramUrl = pro.instagramUrl,
            logoKey = pro.logoKey, coverKey = pro.coverKey,
        ).also { business = it }
    }

    override suspend fun proOffer() = respond("proOffer") { offer }

    override suspend fun buyPro(): DataResult<Instant> {
        calls += "buyPro"
        failWith?.let { failWith = null; return DataResult.Failure(it) }
        val b = business ?: return DataResult.Failure(DataError.NOT_FOUND)
        if (b.status != BusinessStatus.VERIFIED) return DataResult.Failure(DataError.NOT_ALLOWED)
        if (ownerCredits < offer.costCredits) return DataResult.Failure(DataError.INSUFFICIENT_CREDITS)
        ownerCredits -= offer.costCredits
        val now = Instant.now()
        val base = b.proUntil?.takeIf { it.isAfter(now) } ?: now
        val until = base.plusSeconds(offer.days * 86_400L)
        business = b.copy(proUntilRaw = until.toString())
        return DataResult.Success(until)
    }

    override suspend fun myProducts(businessId: String) = respond("myProducts") { products.toList() }

    override suspend fun saveProduct(businessId: String, productId: String?, draft: ProductDraft) = respond("saveProduct") {
        val product = Product(
            id = productId ?: "p${nextId++}", name = draft.name, brand = draft.brand,
            priceBs = draft.priceBs, photoKey = draft.photoKey, available = draft.available,
        )
        products.removeAll { it.id == product.id }
        products += product
        product
    }

    override suspend fun setProductAvailable(productId: String, available: Boolean) = respond("setProductAvailable") {
        val i = products.indexOfFirst { it.id == productId }
        if (i >= 0) products[i] = products[i].copy(available = available)
    }

    override suspend fun deleteProduct(productId: String) = respond("deleteProduct") {
        products.removeAll { it.id == productId }
        Unit
    }

    override suspend fun nearby(center: LatLng, radiusKm: Int) = respond("nearby") { pins }
    override suspend fun publicBusiness(id: String) = respond("publicBusiness") { publicBusinesses[id] }
    override suspend fun publicProducts(businessId: String) =
        respond("publicProducts") { publicProductsById[businessId].orEmpty() }

    override suspend fun list() = respond("list") { adminBusinesses.toList() }

    override suspend fun verify(id: String) = respond("verify:$id") {
        adminBusinesses.replaceAll { if (it.id == id) it.copy(statusDb = "verificado", rejectionReason = null) else it }
    }

    override suspend fun reject(id: String, reason: String) = respond("reject:$id:$reason") {
        adminBusinesses.replaceAll { if (it.id == id) it.copy(statusDb = "rechazado", rejectionReason = reason) else it }
    }

    override suspend fun setPro(id: String, until: Instant?) = respond("setPro:$id:${until != null}") {
        adminBusinesses.replaceAll { if (it.id == id) it.copy(proUntilRaw = until?.toString()) else it }
    }
}

fun testBusiness(
    id: String = "b1",
    name: String = "Veterinaria Central",
    type: String = "veterinaria",
    status: String = "pendiente",
    lat: Double = -17.784,
    lng: Double = -63.182,
    proUntil: Instant? = null,
    rejectionReason: String? = null,
) = Business(
    id = id, ownerId = "owner", name = name, typeDb = type, lat = lat, lng = lng, statusDb = status,
    rejectionReason = rejectionReason, proUntilRaw = proUntil?.toString(),
)
