package pe.modaviva.app.domain.usecase

import kotlinx.coroutines.flow.Flow
import pe.modaviva.app.domain.model.MensajeChat
import pe.modaviva.app.domain.model.RespuestaChatAsistente
import pe.modaviva.app.domain.repository.ChatAssistantRepository
import java.util.UUID
import javax.inject.Inject

/**
 * Caso de uso principal del Asistente Virtual con IA (Capa de Dominio en MVVM + Clean Architecture).
 *
 * Centraliza en orden lineal el flujo completo del chat de soporte (HU-27): desde cargar la
 * conversación guardada hasta enviar la pregunta al LLM (Cloud Function `chatAsistente` → Groq),
 * reconocer cuándo la respuesta ya quedó guardada y empezar una conversación nueva.
 * Es consumido por [pe.modaviva.app.ui.chat.ChatAssistantViewModel].
 */
class AsistenteVirtual @Inject constructor(
    private val chatRepository: ChatAssistantRepository,
) {

    // =========================================================================
    // PASO 1: Cargar la conversación guardada (HU-27 CA-04)
    // =========================================================================

    /**
     * Observa en tiempo real la conversación del cliente guardada en Firestore
     * (`clientes/{uid}/chat`), de la más antigua a la más reciente. Así, al salir y volver al chat
     * en la misma sesión, el cliente ve su historial.
     */
    fun observarConversacion(): Flow<List<MensajeChat>> {
        return chatRepository.observarConversacion()
    }

    // =========================================================================
    // PASO 2: Validar la pregunta del cliente
    // =========================================================================

    /**
     * Limpia el texto escrito y lo convierte en un mensaje del cliente. Devuelve `null` si está
     * vacío. Los mensajes más largos que [MAX_CARACTERES] se recortan, porque el servidor los
     * rechazaría.
     */
    fun prepararPregunta(textoEscrito: String): MensajeChat? {
        val texto = textoEscrito.trim().take(MAX_CARACTERES)
        if (texto.isEmpty()) return null
        return MensajeChat(
            id = UUID.randomUUID().toString(),
            texto = texto,
            esUsuario = true,
        )
    }

    // =========================================================================
    // PASO 3: Enviar la pregunta al asistente con IA (HU-27 CA-02 / CA-03 / CA-05)
    // =========================================================================

    /**
     * Envía la pregunta a la Cloud Function `chatAsistente`, que arma el contexto (políticas de la
     * tienda, catálogo, tarifas de envío y pedidos del cliente) y consulta al LLM. Si se abrió el
     * chat desde una prenda, se envía su código para que el asistente responda sobre ella.
     *
     * Si responde, el servidor guarda la pregunta y la respuesta en la conversación. Si falla, no
     * se guarda nada y el resultado trae el error para ofrecer Reintentar (CA-05). Reintentar es
     * volver a llamar a este paso con la misma pregunta.
     */
    suspend fun enviarPregunta(
        pregunta: MensajeChat,
        conversacion: List<MensajeChat>,
        prendaCodigo: String?,
    ): Result<RespuestaChatAsistente> {
        return chatRepository.enviarMensaje(
            mensaje = pregunta.texto,
            historial = conversacion,
            prendaCodigo = prendaCodigo,
        )
    }

    // =========================================================================
    // PASO 4: Reconocer que la respuesta ya quedó guardada (HU-27 CA-04)
    // =========================================================================

    /**
     * La respuesta se muestra apenas llega, antes de que Firestore la devuelva guardada. Este paso
     * indica cuándo la pregunta y su respuesta ya aparecen como el último par de la conversación
     * guardada, para dejar de mostrar la copia provisional y no verla repetida.
     */
    fun yaQuedoGuardada(pregunta: MensajeChat, conversacion: List<MensajeChat>): Boolean {
        val ultimo = conversacion.lastOrNull() ?: return false
        val ultimaPregunta = conversacion.lastOrNull { it.esUsuario } ?: return false
        return !ultimo.esUsuario && ultimaPregunta.texto == pregunta.texto
    }

    // =========================================================================
    // PASO 5: Empezar una conversación nueva
    // =========================================================================

    /**
     * Borra la conversación guardada del cliente para empezar desde cero.
     */
    suspend fun borrarConversacion(): Result<Unit> {
        return chatRepository.borrarConversacion()
    }

    companion object {
        /** Mismo límite que valida la Cloud Function `chatAsistente`. */
        const val MAX_CARACTERES = 1000
    }
}
