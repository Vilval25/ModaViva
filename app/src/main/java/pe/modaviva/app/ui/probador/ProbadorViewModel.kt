package pe.modaviva.app.ui.probador

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.modaviva.app.data.network.MonitorDeConexion
import pe.modaviva.app.domain.model.UserProfile
import pe.modaviva.app.domain.repository.FittingRepository
import pe.modaviva.app.domain.repository.SessionRepository
import pe.modaviva.app.domain.usecase.ProbadorVirtual
import pe.modaviva.app.ui.probador.deletion.EliminacionDeFoto
import javax.inject.Inject

/**
 * ViewModel dedicado a la preparación del cliente para el Probador Virtual (pestaña Probador).
 *
 * Orden del flujo:
 * 1. Consentimiento informado de uso de fotografía (HU-10).
 * 2. Captura por cámara o selección en galería + validación de cuerpo completo (HU-11).
 * 3. Confirmación y subida de la fotografía del cliente (HU-11).
 * 4. Registro de altura para recomendación de talla (HU-14).
 * 5. Eliminación de la fotografía y datos derivados (HU-17).
 */
@HiltViewModel
class ProbadorViewModel @Inject constructor(
    sessionRepository: SessionRepository,
    fittingRepository: FittingRepository,
    private val probadorVirtual: ProbadorVirtual,
    private val monitorDeConexion: MonitorDeConexion,
) : ViewModel() {

    val usuarioActual: StateFlow<UserProfile?> = sessionRepository.currentUser

    private val _estado = MutableStateFlow(ProbadorUiState())
    val estado: StateFlow<ProbadorUiState> = _estado.asStateFlow()

    // =========================================================================
    // PASO 1: Consentimiento informado (HU-10 / Ley N° 29733)
    // =========================================================================

    fun aceptarConsentimiento(alCompletar: () -> Unit = {}) {
        val usuario = usuarioActual.value ?: return
        viewModelScope.launch {
            _estado.update { it.copy(enviandoConsentimiento = true, errorConsentimiento = null) }
            val resultado = probadorVirtual.aceptarConsentimiento(usuario)
            resultado.onSuccess {
                _estado.update {
                    it.copy(
                        enviandoConsentimiento = false,
                        consentimientoRechazadoTemporalmente = false,
                    )
                }
                alCompletar()
            }.onFailure { error ->
                _estado.update {
                    it.copy(
                        enviandoConsentimiento = false,
                        errorConsentimiento = error.localizedMessage ?: "No se pudo registrar el consentimiento.",
                    )
                }
            }
        }
    }

    fun rechazarConsentimiento() {
        _estado.update { it.copy(consentimientoRechazadoTemporalmente = true) }
    }

    fun solicitarConsentimientoNuevamente() {
        _estado.update { it.copy(consentimientoRechazadoTemporalmente = false) }
    }

    // =========================================================================
    // PASO 2: Captura por cámara / galería y validación de pose (HU-11)
    // =========================================================================

    fun abrirCamara() {
        _estado.update { it.copy(errorFoto = null, mostrarCamara = true) }
    }

    fun cerrarCamara() {
        _estado.update { it.copy(mostrarCamara = false) }
    }

    fun alCapturarFoto(imagen: Bitmap) {
        _estado.value.fotoPrevia?.recycle()
        _estado.update {
            it.copy(
                mostrarCamara = false,
                fotoPrevia = imagen,
                errorFoto = null,
                esErrorSubida = false,
                validandoFoto = true,
            )
        }

        // Validar que la foto capturada detecte cuerpo completo (HU-11 CA-03)
        viewModelScope.launch {
            val resultadoPose = probadorVirtual.validarFotoCapturada(imagen)
            _estado.update { actual ->
                actual.copy(
                    validandoFoto = false,
                    errorFoto = resultadoPose.exceptionOrNull()?.let { error ->
                        error.message ?: "Necesitamos ver tu cuerpo completo, de pies a cabeza"
                    },
                )
            }
        }
    }

    fun alSeleccionarFotoDeGaleria(uri: Uri) {
        viewModelScope.launch {
            _estado.update {
                it.copy(
                    validandoFoto = true,
                    errorFoto = null,
                    esErrorSubida = false,
                )
            }

            // 1. Validar metadata y decodificar bitmap (HU-11 CA-02)
            val resultadoImagen = probadorVirtual.prepararFotoDeGaleria(uri)
            val imagen = resultadoImagen.getOrNull()
            if (imagen == null) {
                _estado.update {
                    it.copy(
                        validandoFoto = false,
                        errorFoto = resultadoImagen.exceptionOrNull()?.message
                            ?: "La imagen no cumple con los requisitos mínimos.",
                    )
                }
                return@launch
            }

            _estado.value.fotoPrevia?.recycle()
            _estado.update { it.copy(fotoPrevia = imagen) }

            // 2. Validar pose de cuerpo completo (HU-11 CA-03)
            val resultadoPose = probadorVirtual.validarFotoCapturada(imagen)
            _estado.update { actual ->
                actual.copy(
                    validandoFoto = false,
                    errorFoto = resultadoPose.exceptionOrNull()?.let { error ->
                        error.message ?: "Necesitamos ver tu cuerpo completo, de pies a cabeza"
                    },
                )
            }
        }
    }

    fun repetirFoto() {
        _estado.value.fotoPrevia?.recycle()
        _estado.update {
            it.copy(
                fotoPrevia = null,
                errorFoto = null,
                esErrorSubida = false,
                progresoSubida = 0f,
            )
        }
    }

    // =========================================================================
    // PASO 3: Confirmación y subida de fotografía (HU-11)
    // =========================================================================

    fun confirmarYSubirFoto() {
        val actual = _estado.value
        val imagen = actual.fotoPrevia ?: return
        if ((actual.errorFoto != null && !actual.esErrorSubida) || actual.validandoFoto) return

        viewModelScope.launch {
            _estado.update {
                it.copy(
                    subiendoFoto = true,
                    progresoSubida = 0f,
                    errorFoto = null,
                    esErrorSubida = false,
                )
            }

            val resultado = probadorVirtual.subirFotoDelCliente(imagen) { progreso ->
                _estado.update { it.copy(progresoSubida = progreso) }
            }

            resultado.onSuccess {
                _estado.value.fotoPrevia?.recycle()
                // HU-14 CA-01: Si no tiene altura registrada, mostrar modal de altura
                val pedirAltura = usuarioActual.value?.alturaCm == null
                _estado.update {
                    it.copy(
                        subiendoFoto = false,
                        fotoPrevia = null,
                        mostrarDialogoAltura = pedirAltura,
                    )
                }
            }.onFailure { error ->
                val mensajeCrudo = error.localizedMessage.orEmpty()
                val mensajeAmigable = when {
                    mensajeCrudo.contains("permission", ignoreCase = true) ->
                        "No se pudo acceder al almacenamiento. Asegúrate de tener tu sesión activa."
                    mensajeCrudo.contains("network", ignoreCase = true) ||
                        mensajeCrudo.contains("connection", ignoreCase = true) ->
                        "Error de conexión. Verifica tu conexión a internet e inténtalo de nuevo."
                    else -> mensajeCrudo.ifBlank { "No se pudo subir la fotografía. Inténtalo de nuevo." }
                }
                _estado.update {
                    it.copy(
                        subiendoFoto = false,
                        esErrorSubida = true,
                        errorFoto = mensajeAmigable,
                    )
                }
            }
        }
    }

    // =========================================================================
    // PASO 4: Registro de altura del cliente (HU-14)
    // =========================================================================

    fun abrirDialogoAltura() {
        _estado.update { it.copy(mostrarDialogoAltura = true) }
    }

    fun cerrarDialogoAltura() {
        _estado.update { it.copy(mostrarDialogoAltura = false) }
    }

    fun guardarAltura(alturaCm: Int) {
        viewModelScope.launch {
            _estado.update { it.copy(guardandoAltura = true, errorAltura = null) }
            val resultado = probadorVirtual.guardarAltura(alturaCm)
            resultado.onSuccess {
                _estado.update { it.copy(guardandoAltura = false, mostrarDialogoAltura = false) }
            }.onFailure { error ->
                _estado.update {
                    it.copy(
                        guardandoAltura = false,
                        errorAltura = error.localizedMessage ?: "No se pudo guardar la altura.",
                    )
                }
            }
        }
    }

    fun limpiarErrores() {
        _estado.update {
            it.copy(errorConsentimiento = null, errorFoto = null, errorAltura = null)
        }
    }

    // =========================================================================
    // PASO 5: Eliminación de la fotografía (HU-17)
    // =========================================================================

    val eliminacion = EliminacionDeFoto(
        repositorio = fittingRepository,
        hayConexion = { monitorDeConexion.conectado.first() },
        scope = viewModelScope,
    )

    override fun onCleared() {
        super.onCleared()
        _estado.value.fotoPrevia?.recycle()
        _estado.update { it.copy(fotoPrevia = null) }
    }
}
