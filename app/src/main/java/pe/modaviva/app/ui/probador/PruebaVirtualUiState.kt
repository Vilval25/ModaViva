package pe.modaviva.app.ui.probador

import pe.modaviva.app.domain.model.ResultadoPruebaVirtual

/**
 * Estado de la pantalla/hoja de generación de imagen del Probador Virtual con IA (HU-12).
 */
sealed interface PruebaVirtualUiState {
    data object Inactivo : PruebaVirtualUiState
    data object Cargando : PruebaVirtualUiState

    /** [accionEnCurso]: se está guardando o descartando el resultado (HU-12 CA-06). */
    data class Exito(
        val resultado: ResultadoPruebaVirtual,
        val accionEnCurso: Boolean = false,
        /** HU-12 CA-03: segundos desde que el cliente tocó 'Probarme' hasta ver el resultado. */
        val segundosEspera: Double? = null,
    ) : PruebaVirtualUiState

    data class Error(val mensaje: String) : PruebaVirtualUiState
}
