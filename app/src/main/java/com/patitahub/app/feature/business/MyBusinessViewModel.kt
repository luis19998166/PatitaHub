package com.patitahub.app.feature.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.patitahub.app.core.business.BusinessRepository
import com.patitahub.app.core.business.ProOffer
import com.patitahub.app.core.credits.CreditsRepository
import com.patitahub.app.core.data.DataError
import com.patitahub.app.core.data.DataResult
import com.patitahub.app.core.data.getOrNull
import com.patitahub.app.core.model.Business
import com.patitahub.app.core.model.BusinessStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MyBusinessUiState(
    /** Solo true mientras no hay nada que mostrar (al volver a la pantalla se recarga sin parpadeo). */
    val isLoading: Boolean = true,
    val loaded: Boolean = false,
    val business: Business? = null,
    val error: DataError? = null,
    /** Saldo del dueño; null si no se pudo leer (no bloquea la pantalla). */
    val credits: Int? = null,
    /** Precio del Pro; null si no se pudo leer (se oculta la compra). */
    val proOffer: ProOffer? = null,
    /** Diálogo "¿Activar Pro por X créditos?" abierto. */
    val confirmBuy: Boolean = false,
    val isBuying: Boolean = false,
    val buyError: DataError? = null,
    /** Compra hecha: nuevo vencimiento (para el aviso). */
    val boughtUntil: Instant? = null,
) {
    /** La compra se ofrece solo a negocios verificados y con el precio cargado. */
    val canBuyPro: Boolean get() = business?.status == BusinessStatus.VERIFIED && proOffer != null
    val missingCredits: Int
        get() = proOffer?.let { offer -> (offer.costCredits - (credits ?: 0)).coerceAtLeast(0) } ?: 0
}

@HiltViewModel
class MyBusinessViewModel @Inject constructor(
    private val repository: BusinessRepository,
    private val credits: CreditsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(MyBusinessUiState())
    val state: StateFlow<MyBusinessUiState> = _state.asStateFlow()

    private var job: Job? = null

    /** Carga (o recarga) el negocio, el saldo y el precio del Pro; la pantalla lo llama en cada ON_RESUME. */
    fun refresh() {
        if (_state.value.isBuying) return
        job?.cancel()
        _state.update { it.copy(isLoading = !it.loaded, error = null) }
        job = viewModelScope.launch {
            val balance = async { credits.balance() }
            val offer = async { repository.proOffer() }
            when (val result = repository.myBusiness()) {
                is DataResult.Success -> _state.update {
                    it.copy(
                        isLoading = false,
                        loaded = true,
                        business = result.value,
                        error = null,
                        credits = balance.await().getOrNull() ?: it.credits,
                        proOffer = offer.await().getOrNull() ?: it.proOffer,
                    )
                }
                is DataResult.Failure -> {
                    balance.cancel()
                    offer.cancel()
                    _state.update { it.copy(isLoading = false, error = result.error) }
                }
            }
        }
    }

    fun requestBuyPro() {
        if (_state.value.canBuyPro) _state.update { it.copy(confirmBuy = true, buyError = null) }
    }

    fun cancelBuyPro() = _state.update { if (it.isBuying) it else it.copy(confirmBuy = false) }

    /** Cobra y extiende en la BD; después recarga negocio y saldo. */
    fun confirmBuyPro() {
        val s = _state.value
        if (s.isBuying || !s.confirmBuy) return
        job?.cancel()
        _state.update { it.copy(isBuying = true, buyError = null) }
        viewModelScope.launch {
            when (val result = repository.buyPro()) {
                is DataResult.Success -> {
                    _state.update {
                        it.copy(
                            isBuying = false,
                            confirmBuy = false,
                            boughtUntil = result.value,
                            business = it.business?.copy(proUntilRaw = result.value.toString()),
                            credits = it.credits?.let { c -> c - (it.proOffer?.costCredits ?: 0) },
                        )
                    }
                    refresh()
                }
                is DataResult.Failure -> _state.update {
                    it.copy(isBuying = false, confirmBuy = false, buyError = result.error)
                }
            }
        }
    }

    fun messageShown() = _state.update { it.copy(boughtUntil = null, buyError = null) }
}
