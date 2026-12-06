package pe.modaviva.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import pe.modaviva.app.domain.model.MensajeChat
import pe.modaviva.app.domain.usecase.AsistenteVirtual
import javax.inject.Inject

/** Pregunta del cliente que todavía no aparece guardada en la conversación. */
private data class Pendiente(
    val pregunta: MensajeChat,
    val prendaCodigo: String?,
    val respuestaProvisional: MensajeChat? = null,
    val fallo: String? = null,
)

/**
 * ViewModel de la pantalla del Asistente Virtual con IA (HU-27).
 *
 * Recibe los eventos de la pantalla, le pide cada paso al caso de uso [AsistenteVirtual] y
 * publica el resultado en un único [ChatAssistantUiState].
 *
 * Orden del flujo:
 * 1. Cargar la conversación guardada (CA-04).
 * 2. Validar la pregunta escrita o la sugerencia rápida tocada.
 * 3. Enviar la pregunta al asistente; mostrar la respuesta o el error con Reintentar (CA-05).
 * 4. Reconocer que la respuesta ya quedó guardada (CA-04).
 * 5. Empezar una conversación nueva.
 */
@HiltViewModel
class ChatAssistantViewModel @Inject constructor(
    private val asistenteVirtual: AsistenteVirtual,
) : ViewModel() {

    private val pendiente = MutableStateFlow<Pendiente?>(null)
    private val enviando = MutableStateFlow(false)
    private var conversacionGuardada: List<MensajeChat> = emptyList()

    // =========================================================================
    // PASO 1 y 4: Estado de la pantalla = conversación guardada + pregunta pendiente
    // =========================================================================

    val uiState: StateFlow<ChatAssistantUiState> = combine(
        asistenteVirtual.observarConversacion().onStart { emit(emptyList()) },
        pendiente,
        enviando,
    ) { guardados, pend, enviandoAhora ->
        conversacionGuardada = guardados

        // Paso 4: si la respuesta ya llegó guardada, se deja de mostrar la copia provisional.
        val yaGuardada = pend != null && pend.fallo == null && pend.respuestaProvisional != null &&
            asistenteVirtual.yaQuedoGuardada(pend.pregunta, guardados)
        if (yaGuardada) pendiente.value = null
        val vigente = pend.takeUnless { yaGuardada }

        ChatAssistantUiState(
            mensajes = listOf(BIENVENIDA) + guardados +
                listOfNotNull(vigente?.pregunta, vigente?.respuestaProvisional),
            cargandoHistorial = false,
            enviando = enviandoAhora,
            mensajeFallidoId = vigente?.takeIf { it.fallo != null }?.pregunta?.id,
            error = vigente?.fallo,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatAssistantUiState())

    // =========================================================================
    // PASO 2 y 3: El cliente envía una pregunta
    // =========================================================================

    fun enviarMensaje(textoEscrito: String, prendaCodigo: String? = null) {
        if (enviando.value) return
        val pregunta = asistenteVirtual.prepararPregunta(textoEscrito) ?: return
        // Una pregunta fallida que no se reintentó se reemplaza por la nueva.
        enviar(Pendiente(pregunta, prendaCodigo))
    }

    /** HU-27 CA-05: vuelve a enviar la pregunta que falló. */
    fun reintentar() {
        val actual = pendiente.value ?: return
        if (actual.fallo == null || enviando.value) return
        enviar(actual.copy(fallo = null))
    }

    private fun enviar(p: Pendiente) {
        pendiente.value = p
        enviando.value = true
        viewModelScope.launch {
            asistenteVirtual.enviarPregunta(
                pregunta = p.pregunta,
                conversacion = conversacionGuardada,
                prendaCodigo = p.prendaCodigo,
            ).onSuccess { respuesta ->
                // La respuesta se muestra al instante; la versión guardada llega por Firestore.
                pendiente.update { actual ->
                    actual?.copy(
                        respuestaProvisional = MensajeChat(
                            id = "respuesta-${p.pregunta.id}",
                            texto = respuesta.respuesta,
                            esUsuario = false,
                            prendasSugeridas = respuesta.prendasSugeridas,
                        ),
                    )
                }
            }.onFailure { error ->
                pendiente.update { actual ->
                    actual?.copy(
                        fallo = error.localizedMessage?.takeIf { it.isNotBlank() }
                            ?: "No se pudo conectar con el asistente.",
                    )
                }
            }
            enviando.value = false
        }
    }

    // =========================================================================
    // PASO 5: Nueva conversación
    // =========================================================================

    fun nuevaConversacion() {
        pendiente.value = null
        viewModelScope.launch { asistenteVirtual.borrarConversacion() }
    }
}
