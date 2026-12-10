package com.patitahub.app.feature.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.media.MediaError
import com.patitahub.app.core.media.MediaKind
import com.patitahub.app.core.media.MediaResult
import com.patitahub.app.core.model.Business
import com.patitahub.app.core.model.ProductDraft
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val PRODUCT_NAME_MIN = 2
const val PRODUCT_NAME_MAX = 80
const val PRODUCT_BRAND_MAX = 60
const val PRODUCT_PRICE_MAX = 100_000.0

private val PRICE_FORMAT = Regex("""^\d{1,6}([.,]\d{1,2})?$""")

/** Acepta coma o punto decimal, hasta 2 decimales, entre 0 y 100.000. Null si no es válido. */
fun parsePrice(text: String): Double? {
    val trimmed = text.trim()
    if (!PRICE_FORMAT.matches(trimmed)) return null
    return trimmed.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.0..PRODUCT_PRICE_MAX }
}

data class ProductForm(
    val name: String = "",
    val brand: String = "",
    val price: String = "",
    val available: Boolean = true,
    val photoKey: String? = null,
)

data class ProductErrors(val name: Boolean = false, val brand: Boolean = false, val price: Boolean = false) {
    val hasAny: Boolean get() = name || brand || price
}

fun ProductForm.validate() = ProductErrors(
    name = name.trim().length !in PRODUCT_NAME_MIN..PRODUCT_NAME_MAX,
    brand = brand.trim().length > PRODUCT_BRAND_MAX,
    price = parsePrice(price) == null,
)

data class ProductEditUiState(
    val isLoading: Boolean = true,
    val loadError: DataError? = null,
    val business: Business? = null,
    val hasPro: Boolean = false,
    /** null = producto nuevo. */
    val productId: String? = null,
    val form: ProductForm = ProductForm(),
    val showErrors: Boolean = false,
    val isSaving: Boolean = false,
    val saveError: DataError? = null,
    val isUploading: Boolean = false,
    val photoError: MediaError? = null,
    val saved: Boolean = false,
) {
    val errors: ProductErrors get() = if (showErrors) form.validate() else ProductErrors()
    val isEditing: Boolean get() = productId != null
}

@HiltViewModel
class ProductEditViewModel @Inject constructor(
    private val repository: BusinessRepository,
    private val photos: PhotoUploader,
) : ViewModel() {

    private val _state = MutableStateFlow(ProductEditUiState())
    val state: StateFlow<ProductEditUiState> = _state.asStateFlow()

    private var requestedId: String? = null
    private var started = false

    /** Carga el negocio y, si [productId] no es null, el producto a editar. Es seguro llamarlo varias veces. */
    fun start(productId: String?) {
        if (started && requestedId == productId) return
        started = true
        requestedId = productId
        load()
    }

    fun load() {
        val productId = requestedId
        _state.update { it.copy(isLoading = true, loadError = null, productId = productId) }
        viewModelScope.launch {
            val business = when (val result = repository.myBusiness()) {
                is DataResult.Success -> result.value
                is DataResult.Failure -> return@launch _state.update { it.copy(isLoading = false, loadError = result.error) }
            }
            if (business == null || !business.isPro()) {
                _state.update { it.copy(isLoading = false, business = business, hasPro = false) }
                return@launch
            }
            var form = ProductForm()
            if (productId != null) {
                when (val result = repository.myProducts(business.id)) {
                    is DataResult.Failure ->
                        return@launch _state.update { it.copy(isLoading = false, loadError = result.error) }
                    is DataResult.Success -> {
                        val product = result.value.firstOrNull { it.id == productId }
                            ?: return@launch _state.update { it.copy(isLoading = false, loadError = DataError.NOT_FOUND) }
                        form = ProductForm(
                            name = product.name,
                            brand = product.brand.orEmpty(),
                            price = formatPrice(product.priceBs),
                            available = product.available,
                            photoKey = product.photoKey,
                        )
                    }
                }
            }
            _state.update { it.copy(isLoading = false, business = business, hasPro = true, form = form) }
        }
    }

    fun mediaUrl(key: String): String = photos.urlFor(key)

    fun onNameChange(value: String) = updateForm { copy(name = value.take(PRODUCT_NAME_MAX + 20)) }
    fun onBrandChange(value: String) = updateForm { copy(brand = value.take(PRODUCT_BRAND_MAX + 20)) }
    fun onPriceChange(value: String) = updateForm { copy(price = value.filter { it.isDigit() || it == ',' || it == '.' }.take(12)) }
    fun onAvailableChange(value: Boolean) = updateForm { copy(available = value) }
    fun removePhoto() = updateForm { copy(photoKey = null) }

    fun onPhotoPicked(uri: String) {
        val current = _state.value
        if (!current.hasPro || current.isUploading || current.isSaving) return
        _state.update { it.copy(isUploading = true, photoError = null) }
        viewModelScope.launch {
            when (val result = photos.upload(MediaKind.PRODUCT, uri)) {
                is MediaResult.Success ->
                    _state.update { it.copy(isUploading = false, form = it.form.copy(photoKey = result.value)) }
                is MediaResult.Failure -> _state.update { it.copy(isUploading = false, photoError = result.error) }
            }
        }
    }

    fun save() {
        val current = _state.value
        val business = current.business ?: return
        if (!current.hasPro || current.isSaving || current.isUploading) return
        val form = current.form
        if (form.validate().hasAny) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        val draft = ProductDraft(
            name = form.name.trim(),
            brand = form.brand.blankToNull(),
            priceBs = parsePrice(form.price)!!,
            photoKey = form.photoKey,
            available = form.available,
        )
        _state.update { it.copy(showErrors = true, isSaving = true, saveError = null) }
        viewModelScope.launch {
            val result = repository.saveProduct(business.id, current.productId, draft)
            _state.update {
                when (result) {
                    is DataResult.Success -> it.copy(isSaving = false, saved = true)
                    is DataResult.Failure -> it.copy(isSaving = false, saveError = result.error)
                }
            }
        }
    }

    fun delete() {
        val current = _state.value
        val productId = current.productId ?: return
        if (current.isSaving || current.isUploading) return
        _state.update { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            val result = repository.deleteProduct(productId)
            _state.update {
                when (result) {
                    is DataResult.Success -> it.copy(isSaving = false, saved = true)
                    is DataResult.Failure -> it.copy(isSaving = false, saveError = result.error)
                }
            }
        }
    }

    private fun updateForm(change: ProductForm.() -> ProductForm) {
        _state.update { it.copy(form = it.form.change(), saveError = null) }
    }
}
