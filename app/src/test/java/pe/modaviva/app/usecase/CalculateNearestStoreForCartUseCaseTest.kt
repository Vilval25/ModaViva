package pe.modaviva.app.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.modaviva.app.domain.model.CartItem
import pe.modaviva.app.domain.model.DestinoEntrega
import pe.modaviva.app.domain.model.Stock
import pe.modaviva.app.domain.model.Tienda
import pe.modaviva.app.domain.model.TipoDestino
import pe.modaviva.app.domain.usecase.CalculateNearestStoreForCartUseCase

class CalculateNearestStoreForCartUseCaseTest {

    private val useCase = CalculateNearestStoreForCartUseCase()

    private val tiendas = listOf(
        Tienda(id = "T01", nombre = "Miraflores", lat = -12.1219, lng = -77.0305, distrito = "Miraflores"),
        Tienda(id = "T02", nombre = "San Isidro", lat = -12.0975, lng = -77.0365, distrito = "San Isidro"),
        Tienda(id = "T03", nombre = "Surco", lat = -12.1350, lng = -76.9920, distrito = "Santiago de Surco"),
    )

    private val destinoSanIsidro = DestinoEntrega(
        tipo = TipoDestino.UBICACION_ACTUAL_GPS,
        lat = -12.0980,
        lng = -77.0360,
        distrito = "San Isidro",
    )

    private fun item(varianteId: String, cantidad: Int = 1) = CartItem(
        varianteId = varianteId,
        prendaId = varianteId.substringBefore("_"),
        talla = varianteId.substringAfter("_"),
        colorNombre = "Negro",
        colorHex = "#000000",
        cantidad = cantidad,
        precioAlAgregar = 100.0,
    )

    @Test
    fun `CA-08 solo muestra las tiendas con stock de todo el carrito`() {
        val cart = listOf(item("BL-1001_M"), item("JN-1001_28"))
        val stocks = mapOf(
            "BL-1001_M" to Stock("BL-1001_M", total = 4, porTienda = mapOf("T01" to 2, "T02" to 2)),
            "JN-1001_28" to Stock("JN-1001_28", total = 3, porTienda = mapOf("T01" to 1, "T03" to 2)),
        )

        val resultado = useCase(cart, stocks, tiendas, destinoSanIsidro)

        assertTrue(resultado.hayStockSuficiente)
        assertEquals(listOf("T01"), resultado.tiendasElegibles.map { it.tienda.id })
        assertEquals("Disponible hoy", resultado.tiendasElegibles.first().plazoRecojoTexto)
        assertEquals("T01", resultado.tiendaRecomendada?.tienda?.id)
    }

    @Test
    fun `CA-09 con ubicacion se ordenan de la mas cercana a la mas lejana`() {
        val cart = listOf(item("BL-1001_M"))
        val stocks = mapOf(
            "BL-1001_M" to Stock("BL-1001_M", total = 6, porTienda = mapOf("T01" to 2, "T02" to 2, "T03" to 2)),
        )

        val resultado = useCase(cart, stocks, tiendas, destinoSanIsidro)

        assertEquals(listOf("T02", "T01", "T03"), resultado.tiendasElegibles.map { it.tienda.id })
        assertTrue(resultado.tiendasElegibles.all { it.distanciaKm != null })
        assertEquals("T02", resultado.tiendaRecomendada?.tienda?.id)
    }

    @Test
    fun `CA-09 sin ubicacion se listan sin distancia y el flujo continua`() {
        val cart = listOf(item("BL-1001_M"))
        val stocks = mapOf(
            "BL-1001_M" to Stock("BL-1001_M", total = 4, porTienda = mapOf("T01" to 2, "T03" to 2)),
        )

        val resultado = useCase(cart, stocks, tiendas, destino = null)

        assertTrue(resultado.hayStockSuficiente)
        assertEquals(2, resultado.tiendasElegibles.size)
        assertTrue(resultado.tiendasElegibles.all { it.distanciaKm == null })
        assertNotNull(resultado.tiendaRecomendada)
    }

    @Test
    fun `prendas repartidas en distintas tiendas no permiten recojo`() {
        val cart = listOf(item("BL-1001_M"), item("JN-1001_28"))
        val stocks = mapOf(
            "BL-1001_M" to Stock("BL-1001_M", total = 2, porTienda = mapOf("T01" to 2)),
            "JN-1001_28" to Stock("JN-1001_28", total = 2, porTienda = mapOf("T03" to 2)),
        )

        val resultado = useCase(cart, stocks, tiendas, destinoSanIsidro)

        assertFalse(resultado.hayStockSuficiente)
        assertTrue(resultado.tiendasElegibles.isEmpty())
        assertNull(resultado.tiendaRecomendada)
    }

    @Test
    fun `sin stock global suficiente bloquea recojo y retorna lista vacia`() {
        val cart = listOf(item("BL-1001_M", cantidad = 5))
        val stocks = mapOf(
            "BL-1001_M" to Stock("BL-1001_M", total = 3, porTienda = mapOf("T01" to 2, "T02" to 1)),
        )

        val resultado = useCase(cart, stocks, tiendas, destinoSanIsidro)

        assertFalse(resultado.hayStockSuficiente)
        assertTrue(resultado.tiendasElegibles.isEmpty())
        assertNull(resultado.tiendaRecomendada)
    }
}

