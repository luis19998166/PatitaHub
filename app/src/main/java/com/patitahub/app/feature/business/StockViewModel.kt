package com.patitahub.app.feature.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.model.Business
import com.patitahub.app.core.model.Product
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StockUiState(
    val isLoading: Boolean = true,
    val loaded: Boolean = false,
    val business: Business? = null,
    val hasPro: Boolean = false,
    val products: List<Product> = emptyList(),
    val error: DataError? = null,
    /** Error de la última acción (cambiar disponibilidad). */
    val actionError: DataError? = null,
)

@HiltViewModel
class StockViewModel @Inject constructor(
    private val repository: BusinessRepository,
    private val photos: PhotoUploader,
) : ViewModel() {

    private val _state = MutableStateFlow(StockUiState())
    val state: StateFlow<StockUiState> = _state.asStateFlow()

    private var job: Job? = null

    fun refresh() {
        job?.cancel()
        _state.update { it.copy(isLoading = !it.loaded, error = null) }
        job = viewModelScope.launch {
            val business = when (val result = repository.myBusiness()) {
                is DataResult.Success -> result.value
                is DataResult.Failure -> return@launch fail(result.error)
            }
            if (business == null || !business.isPro()) {
                _state.value = StockUiState(isLoading = false, loaded = true, business = business, hasPro = false)
                return@launch
            }
            when (val products = repository.myProducts(business.id)) {
                is DataResult.Success -> _state.value = StockUiState(
                    isLoading = false, loaded = true, business = business, hasPro = true, products = products.value,
                )
                is DataResult.Failure -> fail(products.error)
            }
        }
    }

    private fun fail(error: DataError) {
        _state.update { it.copy(isLoading = false, error = error) }
    }

    /** Actualiza el switch al instante y lo revierte si la BD rechaza el cambio. */
    fun setAvailable(productId: String, available: Boolean) {
        _state.update { s ->
            s.copy(actionError = null, products = s.products.map { if (it.id == productId) it.copy(available = available) else it })
        }
        viewModelScope.launch {
            val result = repository.setProductAvailable(productId, available)
            if (result is DataResult.Failure) {
                _state.update { s ->
                    s.copy(
                        actionError = result.error,
                        products = s.products.map { if (it.id == productId) it.copy(available = !available) else it },
                    )
                }
            }
        }
    }

    fun mediaUrl(key: String): String = photos.urlFor(key)

    fun dismissActionError() = _state.update { it.copy(actionError = null) }
}
