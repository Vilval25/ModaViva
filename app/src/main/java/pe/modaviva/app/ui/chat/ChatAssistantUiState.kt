package pe.modaviva.app.ui.chat

import pe.modaviva.app.domain.model.MensajeChat

/** Primer mensaje del asistente; siempre se muestra arriba y no se guarda en la conversación. */
internal val BIENVENIDA = MensajeChat(
    id = "welcome",
    texto = "¡Hola! Soy el asistente de ModaViva. Puedo ayudarte con tallas, envíos, cambios y devoluciones, " +
        "pagos y las prendas del catálogo.",
    esUsuario = false,
    timestampMillis = 0L,
)

/**
 * Estado único de la pantalla del Asistente Virtual (HU-27): todo lo que la pantalla necesita
 * dibujar. La pantalla solo lo lee; el [ChatAssistantViewModel] es el único que lo cambia.
 */
data class ChatAssistantUiState(
    // Paso 1: Conversación guardada + mensajes aún no guardados (CA-04)
    val mensajes: List<MensajeChat> = listOf(BIENVENIDA),
    val cargandoHistorial: Boolean = true,

    // Paso 3: Pregunta en camino al asistente ("Asistente escribiendo…")
    val enviando: Boolean = false,

    // Paso 3: Pregunta que falló y su motivo; muestra el error y Reintentar (CA-05)
    val mensajeFallidoId: String? = null,
    val error: String? = null,
) {
    /** Hay algo más que la bienvenida: se muestra el botón Nueva conversación. */
    val hayConversacion: Boolean get() = mensajes.any { it.id != BIENVENIDA.id }
}
