package pe.modaviva.app.ui.probador.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import pe.modaviva.app.domain.model.RecomendacionTalla
import pe.modaviva.app.ui.component.MvImageGalleryDialog
import pe.modaviva.app.ui.components.MvPrimaryButton
import androidx.compose.ui.res.stringResource
import pe.modaviva.app.R
import pe.modaviva.app.ui.probador.PruebaVirtualUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PruebaVirtualSheet(
    estado: PruebaVirtualUiState,
    prendaNombre: String,
    tallaSeleccionada: String?,
    recomendacion: RecomendacionTalla = RecomendacionTalla.SinDatosSuficientes,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onRegenerate: () -> Unit,
    onAddToCartClick: () -> Unit,
    onGuardar: () -> Unit = {},
    onDescartar: () -> Unit = {},
) {
    if (estado is PruebaVirtualUiState.Inactivo) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Checkroom,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Probador Virtual IA",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = prendaNombre,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            when (estado) {
                PruebaVirtualUiState.Inactivo -> Unit

                PruebaVirtualUiState.Cargando -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(24.dp),
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Ajustando la prenda a tu cuerpo…",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center,
                            )
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(0.8f))
                            Text(
                                text = "Suele tomar menos de 30 segundos. Si pasa de 60, se cancela sin descontar tu prueba.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                is PruebaVirtualUiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = "No pudimos generar tu prueba",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Text(
                                text = estado.mensaje,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Cerrar")
                        }
                        MvPrimaryButton(
                            text = "Reintentar",
                            onClick = onRetry,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                is PruebaVirtualUiState.Exito -> {
                    val resultado = estado.resultado
                    var mostrarOriginal by remember(resultado.resultadoUrl) { mutableStateOf(false) }
                    var mostrarZoom by remember(resultado.resultadoUrl) { mutableStateOf(false) }
                    val tieneOriginal = resultado.fotoOriginalUrl.isNotBlank()

                    if (mostrarZoom) {
                        val fotosZoom = remember(resultado.resultadoUrl, resultado.fotoOriginalUrl) {
                            listOfNotNull(
                                resultado.resultadoUrl.takeIf { it.isNotBlank() },
                                resultado.fotoOriginalUrl.takeIf { it.isNotBlank() },
                            )
                        }
                        MvImageGalleryDialog(
                            fotos = fotosZoom,
                            initialPage = if (mostrarOriginal && fotosZoom.size > 1) 1 else 0,
                            onDismiss = { mostrarZoom = false },
                        )
                    }

                    if (tieneOriginal) {
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = !mostrarOriginal,
                                onClick = { mostrarOriginal = false },
                                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            ) {
                                Text("Con prenda")
                            }
                            SegmentedButton(
                                selected = mostrarOriginal,
                                onClick = { mostrarOriginal = true },
                                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            ) {
                                Text("Tu foto original")
                            }
                        }
                    }

                    val imageToShow = if (mostrarOriginal && tieneOriginal) {
                        resultado.fotoOriginalUrl
                    } else {
                        resultado.resultadoUrl
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.84f)
                            .aspectRatio(3f / 4f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClickLabel = stringResource(R.string.cd_action_enlarge_image)) { mostrarZoom = true },
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(imageToShow)
                                .crossfade(true)
                                .build(),
                            contentDescription = stringResource(R.string.cd_tryon_result),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )

                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ZoomIn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp),
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(10.dp),
                        ) {
                            Text(
                                text = when {
                                    mostrarOriginal -> "Fotografía original registrada"
                                    resultado.cached -> "Guardado en tu historial · Sin consumo"
                                    resultado.isMock -> "Vista de demostración gratuita"
                                    else -> "Generado con IA · Genlook"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }

                    // HU-12 CA-02: talla y color con los que se generó.
                    val detalle = listOfNotNull(
                        resultado.talla.takeIf { it.isNotBlank() }?.let { "Talla $it" },
                        resultado.color.takeIf { it.isNotBlank() }?.let { "Color $it" },
                    ).joinToString(" · ")
                    if (detalle.isNotEmpty()) {
                        Text(
                            text = detalle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    // HU-12 CA-03: tiempo de espera de esta generación (meta: menos de 30 s).
                    if (!resultado.cached) {
                        estado.segundosEspera?.let { seg ->
                            Text(
                                text = "Generada en ${String.format(java.util.Locale.US, "%.1f", seg)} s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // HU-15 CA-02: talla recomendada para esta prenda junto al resultado.
                    RecomendacionEnResultado(recomendacion)

                    // HU-12 CA-05: leyenda obligatoria y siempre visible en el resultado.
                    Text(
                        text = "Simulación referencial generada por IA",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    resultado.restantesHoy?.let { restantes ->
                        Text(
                            text = "Te quedan $restantes de ${resultado.limiteDiario ?: restantes} pruebas virtuales hoy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    MvPrimaryButton(
                        text = if (tallaSeleccionada != null) {
                            "Agregar talla $tallaSeleccionada al carrito"
                        } else {
                            "Elegir talla y comprar"
                        },
                        onClick = onAddToCartClick,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // HU-12 CA-06: Guardar o Descartar el resultado.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = onGuardar,
                            enabled = !resultado.guardada && !estado.accionEnCurso,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = if (resultado.guardada) Icons.Outlined.CheckCircle else Icons.Outlined.BookmarkAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (resultado.guardada) "Guardada" else "Guardar")
                        }
                        OutlinedButton(
                            onClick = onDescartar,
                            enabled = !estado.accionEnCurso,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Descartar")
                        }
                    }
                    if (estado.accionEnCurso) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    TextButton(onClick = onRegenerate, enabled = !estado.accionEnCurso) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generar otra vez (usa 1 prueba del día)")
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun RecomendacionEnResultado(recomendacion: RecomendacionTalla) {
    val texto = when (recomendacion) {
        is RecomendacionTalla.TallaExacta -> "Talla recomendada para ti: ${recomendacion.talla}"
        is RecomendacionTalla.EntreDosTallas ->
            "Talla recomendada para ti: entre ${recomendacion.tallaMenor} y ${recomendacion.tallaMayor}"
        else -> return
    }
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Straighten,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = texto,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            Text(
                text = "Recomendación aproximada, no garantiza el ajuste exacto.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}
