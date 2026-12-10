package com.patitahub.app.feature.businessdetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.media.MediaRepository
import com.patitahub.app.core.model.Product
import com.patitahub.app.core.model.PublicBusiness
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface BusinessDetailState {
    data object Loading : BusinessDetailState
    data class Failed(val error: DataError) : BusinessDetailState

    /** No verificado o ya no existe. */
    data object Unavailable : BusinessDetailState
    data class Content(val business: PublicBusiness, val products: List<Product>) : BusinessDetailState
}

@HiltViewModel
class BusinessDetailViewModel @Inject constructor(
    private val repository: BusinessRepository,
    private val media: MediaRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<BusinessDetailState>(BusinessDetailState.Loading)
    val state: StateFlow<BusinessDetailState> = _state.asStateFlow()

    private var currentId: String? = null

    fun load(id: String) {
        currentId = id
        _state.value = BusinessDetailState.Loading
        viewModelScope.launch {
            when (val result = repository.publicBusiness(id)) {
                is DataResult.Failure -> _state.value = BusinessDetailState.Failed(result.error)
                is DataResult.Success -> {
                    val business = result.value
                    if (business == null) {
                        _state.value = BusinessDetailState.Unavailable
                        return@launch
                    }
                    // El stock solo existe con Pro vigente: sin Pro ni lo pedimos.
                    val products = if (business.isPro) {
                        when (val p = repository.publicProducts(id)) {
                            is DataResult.Failure -> {
                                _state.value = BusinessDetailState.Failed(p.error)
                                return@launch
                            }
                            is DataResult.Success -> p.value
                        }
                    } else {
                        emptyList()
                    }
                    _state.value = BusinessDetailState.Content(business, products)
                }
            }
        }
    }

    fun retry() {
        currentId?.let(::load)
    }

    fun photoUrl(key: String): String = media.urlFor(key)
}
