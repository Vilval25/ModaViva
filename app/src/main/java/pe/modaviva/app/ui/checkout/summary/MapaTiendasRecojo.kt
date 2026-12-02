package pe.modaviva.app.ui.checkout.summary

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import pe.modaviva.app.BuildConfig
import pe.modaviva.app.domain.usecase.TiendaCartConDistancia
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput

/**
 * HU-20 CA-08: mapa con las tiendas que tienen stock de todo el carrito. Tocar
 * un marcador elige esa tienda, igual que tocar su tarjeta en la lista de abajo.
 * Sin API key de Maps (BuildConfig.MAPA_HABILITADO) no se muestra y la lista
 * sigue funcionando.
 *
 * El mapa está dentro de una lista con scroll: [onTocandoMapa] avisa cuándo hay
 * un dedo encima para que la lista no se desplace y el gesto mueva el mapa.
 */
@Composable
fun MapaTiendasRecojo(
    tiendas: List<TiendaCartConDistancia>,
    seleccionada: TiendaCartConDistancia?,
    onTiendaElegida: (TiendaCartConDistancia) -> Unit,
    onTocandoMapa: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!BuildConfig.MAPA_HABILITADO) return
    val conUbicacion = tiendas.filter { it.tienda.lat != null && it.tienda.lng != null }
    if (conUbicacion.isEmpty()) return

    val camara = rememberCameraPositionState()
    var mapaListo by remember { mutableStateOf(false) }

    // Encuadra todas las tiendas cuando el mapa ya tiene tamaño (antes, newLatLngBounds falla).
    LaunchedEffect(mapaListo, conUbicacion.map { it.tienda.id }) {
        if (!mapaListo) return@LaunchedEffect
        val puntos = conUbicacion.map { LatLng(it.tienda.lat!!, it.tienda.lng!!) }
        val actualizacion = if (puntos.size == 1) {
            CameraUpdateFactory.newLatLngZoom(puntos.first(), 14f)
        } else {
            CameraUpdateFactory.newLatLngBounds(
                LatLngBounds.builder().apply { puntos.forEach(::include) }.build(),
                120,
            )
        }
        camara.move(actualizacion)
    }

    GoogleMap(
        modifier = modifier
            .padding(bottom = 12.dp)
            .fillMaxWidth()
            .height(320.dp)
            .clip(RoundedCornerShape(8.dp))
            .pointerInput(Unit) {
                // Solo observa (no consume): el mapa sigue recibiendo el gesto.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    onTocandoMapa(true)
                    do {
                        val evento = awaitPointerEvent(PointerEventPass.Initial)
                    } while (evento.changes.any { it.pressed })
                    onTocandoMapa(false)
                }
            }
            .semantics { contentDescription = "Mapa de las tiendas con stock para recoger tu pedido" },
        cameraPositionState = camara,
        uiSettings = MapUiSettings(
            zoomControlsEnabled = true,
            rotationGesturesEnabled = false,
            tiltGesturesEnabled = false,
            mapToolbarEnabled = false,
        ),
        onMapLoaded = { mapaListo = true },
    ) {
        conUbicacion.forEach { tiendaCart ->
            val tienda = tiendaCart.tienda
            val elegida = tienda.id == seleccionada?.tienda?.id
            Marker(
                state = remember(tienda.id) { MarkerState(LatLng(tienda.lat!!, tienda.lng!!)) },
                title = tienda.nombre,
                snippet = tiendaCart.distanciaKm?.let { "%.1f km · %s".format(it, tiendaCart.plazoRecojoTexto) }
                    ?: tiendaCart.plazoRecojoTexto,
                icon = BitmapDescriptorFactory.defaultMarker(
                    if (elegida) BitmapDescriptorFactory.HUE_RED else BitmapDescriptorFactory.HUE_AZURE,
                ),
                zIndex = if (elegida) 1f else 0f,
                onClick = {
                    onTiendaElegida(tiendaCart)
                    false // deja que el mapa muestre el nombre de la tienda
                },
            )
        }
    }
}
