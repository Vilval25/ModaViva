package pe.modaviva.app.orders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.modaviva.app.domain.model.EstadoPedido
import pe.modaviva.app.domain.model.Pedido
import pe.modaviva.app.domain.model.TipoMedioPago

/**
 * HU-23 CA-08 y HU-24 CA-01: cuándo se puede pedir un cambio o una devolución.
 * HU-21 CA-01: medios de pago y estados después de quitar contra entrega y 'Pendiente'.
 */
class PedidoTest {

    private val ahora = 1_760_000_000_000L
    private val dia = 24L * 3_600_000L

    private fun pedido(estado: EstadoPedido, entregadoEn: Long? = null) = Pedido(
        id = "ped_mv-000001",
        numeroPedido = "MV-000001",
        uidCliente = "cliente_1",
        estado = estado,
        tipoEntrega = "delivery",
        creadoEnMillis = ahora - 10 * dia,
        actualizadoEnMillis = ahora - 10 * dia,
        entregadoEnMillis = entregadoEn,
    )

    @Test
    fun `entregado hace 2 dias permite cambio o devolucion`() {
        assertTrue(pedido(EstadoPedido.ENTREGADO, ahora - 2 * dia).puedeSolicitarCambioODevolucion(ahora))
    }

    @Test
    fun `entregado hace 8 dias ya no lo permite`() {
        assertFalse(pedido(EstadoPedido.ENTREGADO, ahora - 8 * dia).puedeSolicitarCambioODevolucion(ahora))
    }

    @Test
    fun `en otros estados no aparece`() {
        listOf(
            EstadoPedido.APROBADO,
            EstadoPedido.EN_PREPARACION,
            EstadoPedido.DESPACHADO,
            EstadoPedido.ANULADO,
        ).forEach { estado ->
            assertFalse(estado.name, pedido(estado, ahora - dia).puedeSolicitarCambioODevolucion(ahora))
        }
    }

    @Test
    fun `CA-01 hay 3 medios de pago y ninguno es contra entrega`() {
        assertEquals(
            listOf("TARJETA_CREDITO", "TARJETA_DEBITO", "BILLETERA_ELECTRONICA"),
            TipoMedioPago.entries.map { it.codigo },
        )
    }

    @Test
    fun `un pedido de prueba antiguo en estado Pendiente se muestra como anulado`() {
        assertEquals(EstadoPedido.ANULADO, EstadoPedido.desdeCodigo("PENDIENTE"))
        assertEquals(EstadoPedido.EN_PREPARACION, EstadoPedido.desdeCodigo("EN_PREPARACION"))
    }
}
