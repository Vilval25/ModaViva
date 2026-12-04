package pe.modaviva.app.ui.product

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pe.modaviva.app.domain.model.DestinoEntrega
import pe.modaviva.app.domain.model.Prenda
import pe.modaviva.app.domain.model.UserProfile
import pe.modaviva.app.domain.model.aDestinoEntrega
import pe.modaviva.app.domain.repository.BackendRepository
import pe.modaviva.app.domain.repository.CartRepository
import pe.modaviva.app.domain.repository.CatalogoRepository
import pe.modaviva.app.domain.repository.DireccionRepository
import pe.modaviva.app.domain.repository.SessionRepository
import pe.modaviva.app.domain.usecase.CalculateDeliveryEstimateUseCase
import pe.modaviva.app.ui.format.formatearSoles
import pe.modaviva.app.ui.product.components.EnvioEstimado
import java.time.Instant
import javax.inject.Inject

/**
 * ViewModel dedicado a la ficha de producto: datos de la prenda, envío estimado y carrito.
 * La lógica del Probador Virtual con IA vive separada en [pe.modaviva.app.ui.probador.PruebaVirtualViewModel].
 */
@HiltViewModel
class ProductDetailViewModel @Inject constructor(
    catalogoRepository: CatalogoRepository,
    private val cartRepository: CartRepository,
    sessionRepository: SessionRepository,
    private val direccionRepository: DireccionRepository,
    private val backendRepository: BackendRepository,
    private val calcularEntrega: CalculateDeliveryEstimateUseCase,
) : ViewModel() {

    val currentUser: StateFlow<UserProfile?> = sessionRepository.currentUser

    private val prendas: Flow<List<Prenda>> = catalogoRepository.prendas

    val cartItemCount: StateFlow<Int> = cartRepository.totalItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    /**
     * HU-07 CA-05: plazo de envío a domicilio. Con dirección principal registrada se calcula para
     * su distrito; si no, se muestra el rango general de Lima según las tarifas.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val envioEstimado: StateFlow<EnvioEstimado?> = combine(
        sessionRepository.currentUser
            .map { it?.uid?.ifBlank { null } }
            .distinctUntilChanged()
            .flatMapLatest { uid -> if (uid == null) flowOf(emptyList()) else direccionRepository.observarDirecciones() },
        flow { emit(backendRepository.obtenerTarifasEnvio().getOrDefault(emptyList())) },
    ) { direcciones, tarifas ->
        if (tarifas.isEmpty()) return@combine null
        val principal = direcciones.firstOrNull { it.esPrincipal } ?: direcciones.firstOrNull()
        if (principal != null) {
            val est = calcularEntrega(principal.aDestinoEntrega(), tarifas)
            if (est.tieneCobertura) {
                EnvioEstimado(
                    titulo = "Envío a ${principal.distrito}: ${est.rangoDiasTexto}",
                    detalle = "A tu dirección principal. Costo de envío: ${formatearSoles(est.costoEnvio)}.",
                )
            } else {
                EnvioEstimado(
                    titulo = "Envío a domicilio: ${est.rangoDiasTexto}",
                    detalle = est.mensajeInformativo ?: "Puedes elegir otra dirección o recojo en tienda al pagar.",
                )
            }
        } else {
            val plazos = tarifas.filter { it.cobertura }.map {
                calcularEntrega(DestinoEntrega(distrito = it.distrito, distritoSlug = it.id), tarifas)
            }.filter { it.tieneCobertura }
            if (plazos.isEmpty()) {
                null
            } else {
                EnvioEstimado(
                    titulo = "Envío a domicilio: ${plazos.minOf { it.plazoMinDias }} a ${plazos.maxOf { it.plazoMaxDias }} días hábiles",
                    detalle = "Según tu distrito en Lima Metropolitana. Registra una dirección para ver tu plazo exacto.",
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun obtenerPrenda(codigo: String): Flow<Prenda?> {
        return prendas.map { lista ->
            lista.firstOrNull { prenda ->
                prenda.codigo == codigo
            }
        }
    }

    /**
     * CA-01 y CA-02: Agrega al carrito con talla, color y cantidad elegidos.
     * Si la prenda ya está en el carrito con la misma variante, suma la cantidad.
     */
    fun agregarAlCarrito(
        prenda: Prenda,
        talla: String,
        cantidad: Int,
        onCompletado: () -> Unit = {},
    ) {
        viewModelScope.launch {
            cartRepository.agregarAlCarrito(
                prendaId = prenda.codigo,
                talla = talla,
                colorNombre = prenda.color.nombre,
                colorHex = prenda.color.hex,
                cantidad = cantidad,
                precioAlAgregar = prenda.precioVigente(Instant.now()),
            )
            onCompletado()
        }
    }
}
