package pe.modaviva.app.ui.format

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ZONA_LIMA: ZoneId = ZoneId.of("America/Lima")
private val FECHA_HORA: DateTimeFormatter = DateTimeFormatter
    .ofPattern("d MMM yyyy, HH:mm", Locale.forLanguageTag("es-PE"))
    .withZone(ZONA_LIMA)

/** "2 dic 2026, 08:26": fecha y hora de pedidos en español, hora de Lima y reloj de 24 horas. */
fun formatearFechaHora(epochMillis: Long): String =
    FECHA_HORA.format(Instant.ofEpochMilli(epochMillis)).replace(".", "")
