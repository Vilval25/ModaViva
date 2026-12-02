package pe.modaviva.app.ui.orders.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.modaviva.app.domain.model.Pedido
import pe.modaviva.app.domain.model.SolicitudPostventa
import pe.modaviva.app.domain.repository.OrderRepository
import pe.modaviva.app.domain.repository.SolicitudRepository
import javax.inject.Inject

data class OrderDetailUiState(
    val pedido: Pedido? = null,
    val cargando: Boolean = true,
    val mensaje: String? = null,
    /** HU-24: solicitudes de cambio o devolución de este pedido. */
    val solicitudes: List<SolicitudPostventa> = emptyList(),
)

@HiltViewModel
class OrderDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val orderRepository: OrderRepository,
    solicitudRepository: SolicitudRepository,
) : ViewModel() {

    private val pedidoId: String = checkNotNull(savedStateHandle["pedidoId"])
    private val _uiState = MutableStateFlow(OrderDetailUiState())
    val uiState: StateFlow<OrderDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            orderRepository.observarPedidoPorId(pedidoId).collect { p ->
                _uiState.update {
                    it.copy(pedido = p, cargando = false)
                }
            }
        }

        viewModelScope.launch {
            solicitudRepository.observarSolicitudesDePedido(pedidoId).collect { lista ->
                _uiState.update { it.copy(solicitudes = lista) }
            }
        }
    }

    fun limpiarMensaje() {
        _uiState.update { it.copy(mensaje = null) }
    }
}

