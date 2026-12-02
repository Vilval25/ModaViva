package pe.modaviva.app.domain.repository

/** Ubicación del celular para ordenar las tiendas de recojo por cercanía (HU-20 CA-09). */
interface UbicacionRepository {
    fun tienePermiso(): Boolean

    /** Latitud y longitud actuales, o null si no hay permiso, GPS o señal. */
    suspend fun ubicacionActual(): Pair<Double, Double>?
}
