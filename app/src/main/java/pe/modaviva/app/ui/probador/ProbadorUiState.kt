package pe.modaviva.app.ui.probador

import android.graphics.Bitmap

/**
 * Estado único de la pestaña del Probador Virtual: consentimiento (HU-10),
 * captura/validación/subida de fotografía de cuerpo completo (HU-11) y altura (HU-14).
 */
data class ProbadorUiState(
    // Paso 1: Consentimiento informado (HU-10)
    val enviandoConsentimiento: Boolean = false,
    val consentimientoRechazadoTemporalmente: Boolean = false,
    val errorConsentimiento: String? = null,

    // Paso 2 y 3: Captura, validación de pose y subida de fotografía (HU-11)
    val mostrarCamara: Boolean = false,
    val fotoPrevia: Bitmap? = null,
    val validandoFoto: Boolean = false,
    val subiendoFoto: Boolean = false,
    val progresoSubida: Float = 0f,
    val errorFoto: String? = null,
    val esErrorSubida: Boolean = false,

    // Paso 4: Registro de altura (HU-14)
    val mostrarDialogoAltura: Boolean = false,
    val guardandoAltura: Boolean = false,
    val errorAltura: String? = null,
)
