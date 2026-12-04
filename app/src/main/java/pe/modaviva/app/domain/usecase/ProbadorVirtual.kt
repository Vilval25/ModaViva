package pe.modaviva.app.domain.usecase

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import pe.modaviva.app.domain.model.Prenda
import pe.modaviva.app.domain.model.RecomendacionTalla
import pe.modaviva.app.domain.model.ResultadoPruebaVirtual
import pe.modaviva.app.domain.model.UserProfile
import pe.modaviva.app.domain.model.UsoProbadorHoy
import pe.modaviva.app.domain.repository.AuthRepository
import pe.modaviva.app.domain.repository.FittingConfigRepository
import pe.modaviva.app.domain.repository.FittingRepository
import pe.modaviva.app.domain.repository.SessionRepository
import pe.modaviva.app.domain.repository.TryOnRepository
import pe.modaviva.app.worker.TryOnWorker
import java.util.UUID
import javax.inject.Inject

/**
 * Caso de uso principal del Probador Virtual con IA (Capa de Dominio en MVVM + Clean Architecture).
 *
 * Centraliza en orden lineal el flujo completo desde el consentimiento y la fotografía del cliente
 * hasta la generación de la imagen con IA (Genlook VTO) y la gestión del resultado.
 * Es consumido por [pe.modaviva.app.ui.probador.ProbadorViewModel] y
 * [pe.modaviva.app.ui.probador.PruebaVirtualViewModel].
 */
class ProbadorVirtual @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
    private val sessionRepository: SessionRepository,
    private val fittingRepository: FittingRepository,
    private val fittingConfigRepository: FittingConfigRepository,
    private val tryOnRepository: TryOnRepository,
    private val recommendSizeUseCase: RecommendSizeUseCase,
) {
    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    val categoriasDeshabilitadas: StateFlow<Set<String>> = fittingConfigRepository.disabledCategories

    // =========================================================================
    // PASO 1: Consentimiento informado para uso de fotografía (HU-10 / Ley N° 29733)
    // =========================================================================

    /**
     * Registra en Firebase la aceptación del aviso de privacidad biométrica y actualiza la sesión
     * local del usuario para habilitar la captura de fotografía.
     */
    suspend fun aceptarConsentimiento(usuario: UserProfile): Result<UserProfile> {
        return authRepository.acceptProbadorConsent(UserProfile.PROBADOR_AVISO_VERSION_ACTUAL)
            .map {
                val actualizado = usuario.copy(
                    consentimientoProbadorAceptado = true,
                    consentimientoProbadorVersion = UserProfile.PROBADOR_AVISO_VERSION_ACTUAL,
                )
                sessionRepository.signIn(actualizado)
                actualizado
            }
    }

    // =========================================================================
    // PASO 2: Validación de la fotografía de cuerpo completo (HU-11)
    // =========================================================================

    /**
     * Valida con ML Kit Pose Detection que la foto capturada por cámara muestre el cuerpo completo
     * del cliente (ojos, hombros, caderas, rodillas y tobillos).
     */
    suspend fun validarFotoCapturada(bitmap: Bitmap): Result<Boolean> {
        return fittingRepository.validatePose(bitmap)
    }

    /**
     * Valida los metadatos de una imagen elegida de galería (formato, peso y dimensiones mínimas)
     * y la decodifica a [Bitmap] para continuar con la detección de pose.
     */
    suspend fun prepararFotoDeGaleria(uri: Uri): Result<Bitmap> {
        val metaResult = fittingRepository.validateImageMetadata(uri)
        if (metaResult.isFailure) {
            return Result.failure(
                metaResult.exceptionOrNull()
                    ?: IllegalArgumentException("La imagen no cumple con los requisitos mínimos.")
            )
        }

        val bitmap = withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } catch (_: Exception) {
                null
            }
        } ?: return Result.failure(IllegalStateException("No se pudo leer la imagen seleccionada."))

        return Result.success(bitmap)
    }

    // =========================================================================
    // PASO 3: Compresión y subida de la fotografía del cliente (HU-11)
    // =========================================================================

    /**
     * Comprime la foto a WebP, calcula los ratios anatómicos con ML Kit, sube el archivo a
     * Cloud Storage y persiste la URL y métricas en Firestore (`clientes/{uid}`).
     */
    suspend fun subirFotoDelCliente(
        bitmap: Bitmap,
        onProgress: (Float) -> Unit = {},
    ): Result<String> {
        return fittingRepository.uploadFittingPhoto(bitmap, onProgress)
    }

    // =========================================================================
    // PASO 4: Altura del cliente y recomendación de talla (HU-14 / HU-15)
    // =========================================================================

    /**
     * Persiste la altura en centímetros en el perfil del cliente para el cálculo de talla.
     */
    suspend fun guardarAltura(alturaCm: Int): Result<Unit> {
        return fittingRepository.updateHeight(alturaCm)
    }

    /**
     * Estima la talla recomendada combinando la altura del cliente, los ratios corporales extraídos
     * de su fotografía y la tabla de medidas de la prenda.
     */
    fun calcularRecomendacionTalla(prenda: Prenda, usuario: UserProfile?): RecomendacionTalla {
        return recommendSizeUseCase(prenda, usuario)
    }

    // =========================================================================
    // PASO 5: Validación de prenda habilitada y cuota diaria (HU-16 / HU-12 CA-07)
    // =========================================================================

    /**
     * Verifica si la prenda y su categoría están habilitadas para el probador virtual.
     */
    fun esPrendaHabilitada(prenda: Prenda): Boolean {
        return fittingConfigRepository.isPrendaHabilitadaParaProbador(prenda)
    }

    /**
     * Observa en tiempo real cuántas pruebas virtuales ha consumido hoy el cliente (límite diario).
     */
    fun observarUsoHoy(): Flow<UsoProbadorHoy?> {
        return tryOnRepository.observarUsoHoy()
    }

    // =========================================================================
    // PASO 6: Generación de la imagen con la prenda puesta mediante IA (HU-12)
    // =========================================================================

    /**
     * Encola la generación de la prueba virtual en WorkManager ([TryOnWorker]) para que el llamado
     * a la Cloud Function `probarPrenda` y a la IA de Genlook continúe aunque el cliente salga de
     * la pantalla. Devuelve el [UUID] del trabajo para observar su progreso.
     */
    fun solicitarGeneracionImagen(
        prenda: Prenda,
        talla: String,
        forzarRegeneracion: Boolean = false,
    ): UUID {
        val solicitud = TryOnWorker.solicitud(
            prendaId = prenda.codigo,
            nombre = prenda.nombre,
            talla = talla,
            color = prenda.color.nombre,
            forzar = forzarRegeneracion,
        )
        workManager.enqueueUniqueWork(
            TryOnWorker.nombreUnico(prenda.codigo),
            ExistingWorkPolicy.KEEP,
            solicitud,
        )
        return solicitud.id
    }

    /**
     * Observa el estado del trabajo de generación en segundo plano (en cola, procesando, éxito o error).
     */
    fun observarGeneracionEnCurso(codigoPrenda: String): Flow<List<WorkInfo>> {
        return workManager.getWorkInfosForUniqueWorkFlow(TryOnWorker.nombreUnico(codigoPrenda))
    }

    /**
     * Recupera desde el historial/caché del servidor una prueba virtual ya generada para esta prenda.
     */
    suspend fun obtenerResultadoGuardado(codigoPrenda: String): Result<ResultadoPruebaVirtual> {
        return tryOnRepository.probarPrenda(prendaId = codigoPrenda, soloHistorial = true)
    }

    // =========================================================================
    // PASO 7: Gestión del resultado generado — Guardar o Descartar (HU-12 CA-06)
    // =========================================================================

    /**
     * Confirma si el cliente desea conservar la imagen generada en su historial (`guardar = true`)
     * o descartarla eliminándola de Storage, caché e historial (`guardar = false`).
     */
    suspend fun gestionarResultado(codigoPrenda: String, guardar: Boolean): Result<Unit> {
        return tryOnRepository.gestionarResultado(codigoPrenda, guardar)
    }
}

