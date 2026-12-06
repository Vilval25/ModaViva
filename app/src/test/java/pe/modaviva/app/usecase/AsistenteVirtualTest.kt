package pe.modaviva.app.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pe.modaviva.app.domain.model.MensajeChat
import pe.modaviva.app.domain.model.RespuestaChatAsistente
import pe.modaviva.app.domain.repository.ChatAssistantRepository
import pe.modaviva.app.domain.usecase.AsistenteVirtual

class AsistenteVirtualTest {

    private class RepositorioFalso(
        private val resultado: Result<RespuestaChatAsistente> = Result.success(RespuestaChatAsistente("Hola")),
    ) : ChatAssistantRepository {
        var ultimoMensaje: String? = null
        var ultimaPrenda: String? = null

        override suspend fun enviarMensaje(
            mensaje: String,
            historial: List<MensajeChat>,
            prendaCodigo: String?,
        ): Result<RespuestaChatAsistente> {
            ultimoMensaje = mensaje
            ultimaPrenda = prendaCodigo
            return resultado
        }

        override fun observarConversacion(): Flow<List<MensajeChat>> = flowOf(emptyList())

        override suspend fun borrarConversacion(): Result<Unit> = Result.success(Unit)
    }

    private fun mensaje(texto: String, esUsuario: Boolean) =
        MensajeChat(id = texto, texto = texto, esUsuario = esUsuario)

    @Test
    fun `paso 2 - una pregunta vacía o con solo espacios no se envía`() {
        val asistente = AsistenteVirtual(RepositorioFalso())
        assertNull(asistente.prepararPregunta(""))
        assertNull(asistente.prepararPregunta("   "))
    }

    @Test
    fun `paso 2 - la pregunta se limpia y queda como mensaje del cliente`() {
        val pregunta = AsistenteVirtual(RepositorioFalso()).prepararPregunta("  ¿Qué talla soy?  ")!!
        assertEquals("¿Qué talla soy?", pregunta.texto)
        assertTrue(pregunta.esUsuario)
    }

    @Test
    fun `paso 2 - una pregunta muy larga se recorta al límite del servidor`() {
        val pregunta = AsistenteVirtual(RepositorioFalso()).prepararPregunta("a".repeat(1500))!!
        assertEquals(AsistenteVirtual.MAX_CARACTERES, pregunta.texto.length)
    }

    @Test
    fun `paso 3 - envía el texto y la prenda de contexto al asistente`() = runTest {
        val repo = RepositorioFalso()
        val asistente = AsistenteVirtual(repo)
        val pregunta = asistente.prepararPregunta("¿Me queda la M?")!!

        val resultado = asistente.enviarPregunta(pregunta, emptyList(), prendaCodigo = "MV-101")

        assertTrue(resultado.isSuccess)
        assertEquals("¿Me queda la M?", repo.ultimoMensaje)
        assertEquals("MV-101", repo.ultimaPrenda)
    }

    @Test
    fun `paso 3 - si el asistente no responde, el error llega para ofrecer Reintentar`() = runTest {
        val asistente = AsistenteVirtual(RepositorioFalso(Result.failure(IllegalStateException("Sin conexión"))))
        val pregunta = asistente.prepararPregunta("Hola")!!

        val resultado = asistente.enviarPregunta(pregunta, emptyList(), prendaCodigo = null)

        assertTrue(resultado.isFailure)
        assertEquals("Sin conexión", resultado.exceptionOrNull()?.message)
    }

    @Test
    fun `paso 4 - la respuesta queda guardada cuando la pregunta y su respuesta son el último par`() {
        val asistente = AsistenteVirtual(RepositorioFalso())
        val pregunta = mensaje("¿Cuánto cuesta el envío?", esUsuario = true)
        val conversacion = listOf(pregunta, mensaje("S/ 10", esUsuario = false))

        assertTrue(asistente.yaQuedoGuardada(pregunta, conversacion))
    }

    @Test
    fun `paso 4 - no está guardada si falta la respuesta o es otra pregunta`() {
        val asistente = AsistenteVirtual(RepositorioFalso())
        val pregunta = mensaje("¿Cuánto cuesta el envío?", esUsuario = true)

        assertFalse(asistente.yaQuedoGuardada(pregunta, emptyList()))
        assertFalse(asistente.yaQuedoGuardada(pregunta, listOf(pregunta)))
        assertFalse(
            asistente.yaQuedoGuardada(
                pregunta,
                listOf(mensaje("Otra pregunta", esUsuario = true), mensaje("Otra respuesta", esUsuario = false)),
            ),
        )
    }
}
