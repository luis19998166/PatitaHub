package com.patitahub.app.core.business

import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.data.dataCall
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
import com.patitahub.app.core.model.parseTimestamp
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

@Singleton
class SupabaseBusinessRepository @Inject constructor(
    private val client: SupabaseClient,
) : BusinessRepository, AdminBusinessRepository {

    @Serializable
    private data class ConfigRow(val key: String, val value: JsonElement)

    // Solo las columnas que la BD deja escribir (grants de 0002).
    @Serializable
    private data class BusinessInsert(
        @SerialName("owner_id") val ownerId: String,
        val name: String,
        val type: String,
        val lat: Double,
        val lng: Double,
    )

    @Serializable
    private data class BusinessCoreUpdate(val name: String, val type: String, val lat: Double, val lng: Double)

    @Serializable
    private data class BusinessProUpdate(
        @SerialName("contact_phone") val contactPhone: String?,
        val description: String?,
        @SerialName("opening_hours") val openingHours: String?,
        @SerialName("accent_color") val accentColor: String?,
        @SerialName("facebook_url") val facebookUrl: String?,
        @SerialName("instagram_url") val instagramUrl: String?,
        @SerialName("logo_key") val logoKey: String?,
        @SerialName("cover_key") val coverKey: String?,
    )

    @Serializable
    private data class ProductInsert(
        @SerialName("business_id") val businessId: String,
        val name: String,
        val brand: String?,
        @SerialName("price_bs") val priceBs: Double,
        @SerialName("photo_key") val photoKey: String?,
        val available: Boolean,
    )

    @Serializable
    private data class ProductUpdate(
        val name: String,
        val brand: String?,
        @SerialName("price_bs") val priceBs: Double,
        @SerialName("photo_key") val photoKey: String?,
        val available: Boolean,
    )

    @Serializable
    private data class AvailableUpdate(val available: Boolean)

    private val productColumns = Columns.list("id", "name", "brand", "price_bs", "photo_key", "available")

    private fun currentUserId(): String? = client.auth.currentUserOrNull()?.id

    // ---------------------------------------------------------------- Dueño

    override suspend fun myBusiness(): DataResult<Business?> {
        val uid = currentUserId() ?: return DataResult.Failure(DataError.NOT_ALLOWED)
        return dataCall {
            client.from("businesses").select { filter { eq("owner_id", uid) } }.decodeSingleOrNull<Business>()
        }
    }

    override suspend fun create(draft: BusinessDraft): DataResult<Business> {
        val uid = currentUserId() ?: return DataResult.Failure(DataError.NOT_ALLOWED)
        return dataCall {
            client.from("businesses")
                .insert(BusinessInsert(uid, draft.name.trim(), draft.type.db, draft.location.lat, draft.location.lng)) {
                    select()
                }
                .decodeSingle<Business>()
        }
    }

    override suspend fun update(id: String, draft: BusinessDraft): DataResult<Business> = dataCall {
        client.from("businesses")
            .update(BusinessCoreUpdate(draft.name.trim(), draft.type.db, draft.location.lat, draft.location.lng)) {
                select()
                filter { eq("id", id) }
            }
            .decodeSingle<Business>()
    }

    override suspend fun updatePro(id: String, pro: ProDetails): DataResult<Business> = dataCall {
        val body = BusinessProUpdate(
            contactPhone = pro.contactPhone.blankToNull(),
            description = pro.description.blankToNull(),
            openingHours = pro.openingHours.blankToNull(),
            accentColor = pro.accentColor?.key,
            facebookUrl = pro.facebookUrl.blankToNull(),
            instagramUrl = pro.instagramUrl.blankToNull(),
            logoKey = pro.logoKey,
            coverKey = pro.coverKey,
        )
        client.from("businesses")
            .update(body) {
                select()
                filter { eq("id", id) }
            }
            .decodeSingle<Business>()
    }

    override suspend fun myProducts(businessId: String): DataResult<List<Product>> = dataCall {
        client.from("products")
            .select(productColumns) {
                filter { eq("business_id", businessId) }
                order("name", Order.ASCENDING)
            }
            .decodeList<Product>()
    }

    override suspend fun saveProduct(businessId: String, productId: String?, draft: ProductDraft): DataResult<Product> =
        dataCall {
            val name = draft.name.trim()
            val brand = draft.brand.blankToNull()
            if (productId == null) {
                client.from("products")
                    .insert(ProductInsert(businessId, name, brand, draft.priceBs, draft.photoKey, draft.available)) {
                        select(productColumns)
                    }
                    .decodeSingle<Product>()
            } else {
                client.from("products")
                    .update(ProductUpdate(name, brand, draft.priceBs, draft.photoKey, draft.available)) {
                        select(productColumns)
                        filter { eq("id", productId) }
                    }
                    .decodeSingle<Product>()
            }
        }

    override suspend fun proOffer(): DataResult<ProOffer> = dataCall {
        val rows = client.from("app_config")
            .select(Columns.list("key", "value")) { filter { isIn("key", listOf("pro_cost_credits", "pro_period_days")) } }
            .decodeList<ConfigRow>()
            .associate { it.key to (it.value as? JsonPrimitive)?.content?.toDoubleOrNull()?.toInt() }
        ProOffer(
            costCredits = rows["pro_cost_credits"] ?: error("Falta pro_cost_credits"),
            days = rows["pro_period_days"] ?: error("Falta pro_period_days"),
        )
    }

    override suspend fun buyPro(): DataResult<Instant> = dataCall {
        val raw = client.postgrest.rpc("buy_business_pro").decodeAs<String>()
        parseTimestamp(raw) ?: error("Fecha inválida: $raw")
    }

    override suspend fun setProductAvailable(productId: String, available: Boolean): DataResult<Unit> = dataCall {
        client.from("products").update(AvailableUpdate(available)) { filter { eq("id", productId) } }
        Unit
    }

    override suspend fun deleteProduct(productId: String): DataResult<Unit> = dataCall {
        client.from("products").delete { filter { eq("id", productId) } }
        Unit
    }

    // --------------------------------------------------------------- Público

    override suspend fun nearby(center: LatLng, radiusKm: Int): DataResult<List<BusinessPin>> = dataCall {
        client.postgrest.rpc(
            "businesses_near",
            buildJsonObject {
                put("p_lat", center.lat)
                put("p_lng", center.lng)
                put("p_radius_km", radiusKm.toDouble())
            },
        ).decodeList<BusinessPin>()
    }

    override suspend fun publicBusiness(id: String): DataResult<PublicBusiness?> = dataCall {
        client.postgrest.rpc("business_public", buildJsonObject { put("p_business_id", id) })
            .decodeList<PublicBusiness>()
            .firstOrNull()
    }

    override suspend fun publicProducts(businessId: String): DataResult<List<Product>> = dataCall {
        client.postgrest.rpc("business_products_public", buildJsonObject { put("p_business_id", businessId) })
            .decodeList<Product>()
    }

    // ----------------------------------------------------------------- Admin

    override suspend fun list(): DataResult<List<AdminBusiness>> = dataCall {
        client.from("businesses")
            .select(
                Columns.raw(
                    "id,name,type,lat,lng,status,rejection_reason,pro_until,created_at,hidden," +
                        "owner:profiles!businesses_owner_id_fkey(first_name,last_name,phone)",
                ),
            ) {
                order("name", Order.ASCENDING)
            }
            .decodeList<AdminBusiness>()
    }

    override suspend fun verify(id: String): DataResult<Unit> = review(id, BusinessStatus.VERIFIED, null)

    override suspend fun reject(id: String, reason: String): DataResult<Unit> =
        review(id, BusinessStatus.REJECTED, reason.trim())

    private suspend fun review(id: String, status: BusinessStatus, reason: String?): DataResult<Unit> = dataCall {
        client.postgrest.rpc(
            "admin_review_business",
            buildJsonObject {
                put("p_business_id", id)
                put("p_status", status.db)
                put("p_reason", reason)
            },
        )
        Unit
    }

    override suspend fun setPro(id: String, until: Instant?): DataResult<Unit> = dataCall {
        client.postgrest.rpc(
            "admin_set_business_pro",
            buildJsonObject {
                put("p_business_id", id)
                put("p_until", until?.toString())
            },
        )
        Unit
    }

    private fun String?.blankToNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}
