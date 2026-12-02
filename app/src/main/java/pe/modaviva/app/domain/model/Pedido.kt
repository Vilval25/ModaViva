package pe.modaviva.app.domain.model

import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Estados del pedido (HU-21, HU-23). Un pedido nace 'Aprobado' cuando se
 * aprueba el pago; no hay estado 'Pendiente' (SUPUESTOS → Stock solo al pagar).
 */
enum class EstadoPedido(val codigo: String, val etiqueta: String) {
    APROBADO("APROBADO", "Aprobado"),
    EN_PREPARACION("EN_PREPARACION", "En preparación"),
    DESPACHADO("DESPACHADO", "Despachado"),
    ENTREGADO("ENTREGADO", "Entregado"),
    ANULADO("ANULADO", "Anulado");

    companion object {
        /**
         * Un código desconocido solo aparece en pedidos de prueba anteriores al
         * cambio (estado 'PENDIENTE', nunca pagados): se tratan como anulados.
         */
        fun desdeCodigo(codigo: String?): EstadoPedido {
            if (codigo.isNullOrBlank()) return ANULADO
            val limpio = codigo.trim().uppercase()
                .replace("Á", "A")
                .replace("É", "E")
                .replace("Í", "I")
                .replace("Ó", "O")
                .replace("Ú", "U")
                .replace(" ", "_")
            return entries.firstOrNull {
                it.codigo.equals(limpio, ignoreCase = true) ||
                        it.etiqueta.equals(codigo.trim(), ignoreCase = true)
            } ?: ANULADO
        }
    }
}

/**
 * Hito dentro de la línea de tiempo vertical de un pedido (HU-23 CA-04).
 */
data class HitoPedido(
    val estado: EstadoPedido,
    val titulo: String,
    val descripcion: String,
    val fechaEpochMillis: Long,
)

/**
 * Prenda incluida en un pedido.
 */
data class ItemPedido(
    val prendaId: String,
    val codigo: String,
    val nombre: String,
    val fotoUrl: String,
    val talla: String,
    val cantidad: Int,
    val precioUnitario: Double,
    val subtotal: Double,
    val usoProbadorVirtual: Boolean = false,
    /**
     * Precio sin promoción al momento de comprar (HU-25 CA-03). Los pedidos
     * anteriores a este campo no lo tienen y usan el precio actual del catálogo.
     */
    val precioRegular: Double? = null,
)

/**
 * Modelo principal de un Pedido de ModaViva (HU-21, HU-23, HU-24, HU-25).
 */
data class Pedido(
    val id: String,
    val numeroPedido: String,
    val uidCliente: String,
    val estado: EstadoPedido,
    val tipoEntrega: String, // "delivery" | "recojo"
    val direccionEntrega: String = "",
    val referenciaEntrega: String? = null,
    val distrito: String = "",
    val distritoSlug: String = "",
    val tiendaRecojoId: String? = null,
    val tiendaRecojoNombre: String? = null,
    val tiendaRecojoDireccion: String? = null,
    val tiendaRecojoHorario: String? = null,
    val destinatario: String = "",
    val telefonoContacto: String = "",
    val medioPago: TipoMedioPago = TipoMedioPago.TARJETA_CREDITO,
    val resumenMedioPago: String = "",
    val items: List<ItemPedido> = emptyList(),
    val subtotal: Double = 0.0,
    val descuentoTotal: Double = 0.0,
    val costoEnvio: Double = 0.0,
    val total: Double = 0.0,
    val cuponAplicado: String? = null,
    val creadoEnMillis: Long = System.currentTimeMillis(),
    val actualizadoEnMillis: Long = System.currentTimeMillis(),
    val entregadoEnMillis: Long? = null,
    val empresaTransporte: String? = null,
    val numeroSeguimiento: String? = null,
    val listoParaRecoger: Boolean = false,
    val hitos: List<HitoPedido> = emptyList(),
) {
    val totalPrendas: Int
        get() = items.sumOf { it.cantidad }

    val esRecojoEnTienda: Boolean
        get() = tipoEntrega.equals("recojo", ignoreCase = true)

    /**
     * HU-23 CA-08 y HU-24 CA-01:
     * Solo los pedidos en estado ENTREGADO dentro de los últimos 7 días calendario
     * pueden iniciar una solicitud de cambio o devolución.
     */
    fun puedeSolicitarCambioODevolucion(ahoraMillis: Long = System.currentTimeMillis()): Boolean {
        if (estado != EstadoPedido.ENTREGADO) return false
        val fechaEntrega = entregadoEnMillis ?: actualizadoEnMillis
        val diasTranscurridos = ChronoUnit.DAYS.between(
            Instant.ofEpochMilli(fechaEntrega),
            Instant.ofEpochMilli(ahoraMillis),
        )
        return diasTranscurridos in 0..VENTANA_POSTVENTA_DIAS
    }

    companion object {
        const val VENTANA_POSTVENTA_DIAS: Long = 7L // 7 días calendario (HU-24)
    }
}

