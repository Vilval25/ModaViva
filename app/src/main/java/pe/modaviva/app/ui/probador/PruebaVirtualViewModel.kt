package pe.modaviva.app.ui.probador

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import pe.modaviva.app.domain.model.Prenda
import pe.modaviva.app.domain.model.RecomendacionTalla
import pe.modaviva.app.domain.model.UserProfile
import pe.modaviva.app.domain.model.UsoProbadorHoy
import pe.modaviva.app.domain.repository.SessionRepository
import pe.modaviva.app.domain.usecase.ProbadorVirtual
import pe.modaviva.app.worker.TryOnWorker
import java.util.UUID
import javax.inject.Inject

/**
 * ViewModel dedicado exclusivamente a la generación de imagen con IA del Probador Virtual
 * (HU-12, HU-15 y HU-16).
 *
 * Orden del flujo:
 * 1. Validación previa (habilitación de prenda, recomendación de talla y cuota diaria).
 * 2. Solicitud de generación en segundo plano (WorkManager -> Cloud Function -> Genlook VTO).
 * 3. Seguimiento del estado hasta mostrar el resultado ([PruebaVirtualUiState]).
 * 4. Gestión del resultado generado (guardar en historial o descartar).
 */
@HiltViewModel
class PruebaVirtualViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    sessionRepository: SessionRepository,
    private val probadorVirtual: ProbadorVirtual,
) : ViewModel() {

    private val codigoPrenda: String? = savedStateHandle["codigo"]

    /** Trabajo de generación que esta pantalla está siguiendo (HU-12 CA-04). */
    private var trabajoSeguido: UUID? = null
    private var inicioGeneracion: Long? = null

    val usuarioActual: StateFlow<UserProfile?> = sessionRepository.currentUser

    val categoriasDeshabilitadas: StateFlow<Set<String>> = probadorVirtual.categoriasDeshabilitadas

    private val _estadoPrueba = MutableStateFlow<PruebaVirtualUiState>(PruebaVirtualUiState.Inactivo)
    val estadoPrueba: StateFlow<PruebaVirtualUiState> = _estadoPrueba.asStateFlow()

    private val _mensajes = MutableSharedFlow<String>(extraBufferCapacity = 1)
    /** Mensajes breves para el snackbar (guardada, descartada…). */
    val mensajes: SharedFlow<String> = _mensajes.asSharedFlow()

    /** HU-12 CA-07: pruebas usadas hoy; se vuelve a leer al iniciar o cerrar sesión. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val usoProbadorHoy: StateFlow<UsoProbadorHoy?> = sessionRepository.currentUser
        .map { it?.uid?.ifBlank { null } }
        .distinctUntilChanged()
        .flatMapLatest { uid -> if (uid == null) flowOf(null) else probadorVirtual.observarUsoHoy() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        codigoPrenda?.let { codigo ->
            seguirGeneracion(codigo)
            // HU-12 CA-04: al llegar desde el aviso 'Tu prueba virtual está lista' se abre el resultado.
            if (savedStateHandle.get<Boolean>("abrirPrueba") == true) {
                abrirResultadoGuardado(codigo)
            }
        }
    }

    // =========================================================================
    // PASO 1: Validaciones previas y recomendación de talla (HU-15 / HU-16)
    // =========================================================================

    /** HU-16 CA-01 y CA-04: Verifica si la prenda puede probarse en el probador virtual. */
    fun esPrendaHabilitada(prenda: Prenda): Boolean {
        return probadorVirtual.esPrendaHabilitada(prenda)
    }

    /** HU-15: Calcula la talla recomendada según altura y fotografía del cliente. */
    fun calcularRecomendacionTalla(prenda: Prenda): RecomendacionTalla {
        return probadorVirtual.calcularRecomendacionTalla(prenda, usuarioActual.value)
    }

    // =========================================================================
    // PASO 2: Inicio de la generación con IA en segundo plano (HU-12 CA-02, CA-04)
    // =========================================================================

    /**
     * Ejecuta la prueba virtual con Genlook (reutiliza caché en backend si ya fue generada).
     */
    fun iniciarPruebaVirtual(
        prenda: Prenda,
        talla: String,
        forzarRegeneracion: Boolean = false,
    ) {
        if (_estadoPrueba.value is PruebaVirtualUiState.Cargando) return
        trabajoSeguido = probadorVirtual.solicitarGeneracionImagen(
            prenda = prenda,
            talla = talla,
            forzarRegeneracion = forzarRegeneracion,
        )
        inicioGeneracion = System.currentTimeMillis()
        _estadoPrueba.value = PruebaVirtualUiState.Cargando
    }

    // =========================================================================
    // PASO 3: Seguimiento del proceso y actualización de PruebaVirtualUiState (HU-12 CA-03, CA-04)
    // =========================================================================

    /**
     * Sigue el trabajo de generación de esta prenda. Si al entrar ya hay uno en curso (el cliente
     * salió y volvió), se muestra el progreso y luego el resultado.
     */
    private fun seguirGeneracion(codigo: String) {
        viewModelScope.launch {
            probadorVirtual.observarGeneracionEnCurso(codigo).collect { trabajos ->
                if (trabajoSeguido == null) {
                    trabajos.firstOrNull { !it.state.isFinished }?.let { trabajoSeguido = it.id }
                }
                val trabajo = trabajos.firstOrNull { it.id == trabajoSeguido } ?: return@collect
                _estadoPrueba.value = when (trabajo.state) {
                    WorkInfo.State.ENQUEUED,
                    WorkInfo.State.RUNNING,
                    WorkInfo.State.BLOCKED,
                    -> PruebaVirtualUiState.Cargando

                    WorkInfo.State.SUCCEEDED -> PruebaVirtualUiState.Exito(
                        resultado = TryOnWorker.resultado(trabajo),
                        segundosEspera = inicioGeneracion?.let { (System.currentTimeMillis() - it) / 1000.0 },
                    )

                    WorkInfo.State.FAILED -> PruebaVirtualUiState.Error(TryOnWorker.error(trabajo))
                    WorkInfo.State.CANCELLED -> PruebaVirtualUiState.Inactivo
                }
                if (trabajo.state.isFinished) {
                    trabajoSeguido = null
                    inicioGeneracion = null
                }
            }
        }
    }

    /** Abre directamente un resultado guardado cuando el usuario llega desde una notificación. */
    private fun abrirResultadoGuardado(codigo: String) {
        viewModelScope.launch {
            _estadoPrueba.value = PruebaVirtualUiState.Cargando
            probadorVirtual.obtenerResultadoGuardado(codigo)
                .onSuccess { _estadoPrueba.value = PruebaVirtualUiState.Exito(it) }
                .onFailure {
                    _estadoPrueba.value = PruebaVirtualUiState.Error(
                        it.message ?: "Esta prueba virtual ya no está disponible."
                    )
                }
        }
    }

    // =========================================================================
    // PASO 4: Gestión del resultado generado — Guardar o Descartar (HU-12 CA-06)
    // =========================================================================

    /** HU-12 CA-06: Guardar deja la imagen en el historial; Descartar la borra. */
    fun gestionarResultado(prendaCodigo: String, guardar: Boolean) {
        val actual = _estadoPrueba.value as? PruebaVirtualUiState.Exito ?: return
        if (actual.accionEnCurso) return
        _estadoPrueba.value = actual.copy(accionEnCurso = true)
        viewModelScope.launch {
            probadorVirtual.gestionarResultado(prendaCodigo, guardar)
                .onSuccess {
                    if (guardar) {
                        _estadoPrueba.value = actual.copy(
                            resultado = actual.resultado.copy(guardada = true),
                            accionEnCurso = false,
                        )
                        _mensajes.tryEmit("Prueba guardada en tu historial.")
                    } else {
                        _estadoPrueba.value = PruebaVirtualUiState.Inactivo
                        _mensajes.tryEmit("Prueba descartada. La imagen no se guardó.")
                    }
                }
                .onFailure { error ->
                    _estadoPrueba.value = actual
                    _mensajes.tryEmit(error.message ?: "No se pudo completar la acción.")
                }
        }
    }

    fun cerrarPruebaVirtual() {
        _estadoPrueba.value = PruebaVirtualUiState.Inactivo
    }
}
