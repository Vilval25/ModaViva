package pe.modaviva.app.ui.checkout.payment

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import pe.modaviva.app.domain.model.TipoMedioPago
import pe.modaviva.app.ui.checkout.rejected.PaymentRejectedScreen
import pe.modaviva.app.ui.format.formatearSoles
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import pe.modaviva.app.R
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.text.input.PasswordVisualTransformation

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutPaymentScreen(
    onBack: () -> Unit,
    onPaymentSuccess: (String) -> Unit,
    viewModel: CheckoutPaymentViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.pedidoConfirmadoId) {
        state.pedidoConfirmadoId?.let { id ->
            onPaymentSuccess(id)
        }
    }

    state.rechazoMotivo?.let { motivo ->
        PaymentRejectedScreen(
            motivo = motivo,
            medioIntentado = state.rechazoMedio.orEmpty(),
            total = state.total,
            onIntentarOtroMedio = viewModel::intentarConOtroMedio,
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Medio de pago",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = "Paso 3 de 3: Confirmación y pago",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_checkout_back_delivery),
                        )
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                ) {
                    if (state.errorPago != null) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                            ),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = state.errorPago.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Total a pagar:",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = formatearSoles(state.total),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Button(
                        onClick = viewModel::procesarPago,
                        enabled = !state.procesandoPago,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        if (state.procesandoPago) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Procesando pago seguro...")
                        } else {
                            Text(
                                text = "Pagar ${formatearSoles(state.total)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Selecciona cómo deseas pagar",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            // Selector de los 4 medios de pago (HU-21 CA-01)
            TipoMedioPago.entries.forEach { medio ->
                val esElegido = state.medioSeleccionado == medio
                val icon = when (medio) {
                    TipoMedioPago.TARJETA_CREDITO, TipoMedioPago.TARJETA_DEBITO -> Icons.Default.CreditCard
                    TipoMedioPago.BILLETERA_ELECTRONICA -> Icons.Default.PhoneAndroid
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = esElegido, role = Role.RadioButton) { viewModel.onMedioPagoChanged(medio) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (esElegido) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (esElegido) 2.dp else 1.dp,
                        color = if (esElegido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (esElegido) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = medio.titulo,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (esElegido) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = medio.descripcion,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (esElegido) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Opciones de Tarjeta (Guardadas o Nueva) si eligió crédito o débito (HU-21 CA-02, CA-03)
            if (state.medioSeleccionado.esTarjeta) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                if (state.tarjetasGuardadas.isNotEmpty() && !state.usarNuevaTarjeta) {
                    Text(
                        text = "Mis tarjetas guardadas",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.tarjetasGuardadas.forEach { tarjeta ->
                            val elegida = state.tarjetaSeleccionadaId == tarjeta.id
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectable(selected = elegida, role = Role.RadioButton) { viewModel.onSeleccionarTarjetaGuardada(tarjeta.id) },
                                shape = RoundedCornerShape(8.dp),
                                color = if (elegida) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    width = if (elegida) 2.dp else 1.dp,
                                    color = if (elegida) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = if (elegida) Icons.Filled.CheckCircle else Icons.Default.CreditCard,
                                        contentDescription = null,
                                        tint = if (elegida) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = tarjeta.etiquetaResumen,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "Vence: ${tarjeta.vencimiento} • ${tarjeta.titular}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { viewModel.onActivarNuevaTarjeta(true) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Usar otra tarjeta")
                        }
                    }
                } else {
                    // Formulario de Nueva Tarjeta Sandbox
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Datos de la tarjeta (Modo Sandbox)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        if (state.tarjetasGuardadas.isNotEmpty()) {
                            Text(
                                text = "Volver a guardadas",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { viewModel.onActivarNuevaTarjeta(false) },
                            )
                        }
                    }

                    OutlinedTextField(
                        value = state.numeroTarjeta,
                        onValueChange = viewModel::onNumeroTarjetaChanged,
                        label = { Text("Número de tarjeta") },
                        placeholder = { Text("4111 1111 1111 1111") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = state.vencimiento,
                            onValueChange = viewModel::onVencimientoChanged,
                            label = { Text("MM/AA") },
                            placeholder = { Text("12/28") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = state.cvv,
                            onValueChange = viewModel::onCvvChanged,
                            label = { Text("CVV") },
                            placeholder = { Text("123") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedTextField(
                        value = state.titular,
                        onValueChange = viewModel::onTitularChanged,
                        label = { Text("Titular de la tarjeta") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.onGuardarTarjetaToggle(!state.guardarTarjetaParaProximas) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = state.guardarTarjetaParaProximas,
                            onCheckedChange = viewModel::onGuardarTarjetaToggle,
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Guardar tarjeta para futuras compras",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            // Billetera Yape / Plin: celular y código de aprobación, respuesta inmediata (HU-21 CA-11)
            if (state.medioSeleccionado == TipoMedioPago.BILLETERA_ELECTRONICA) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Datos de tu billetera (Modo Sandbox)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Abre Yape o Plin, genera tu código de aprobación y escríbelo aquí. El pago se confirma al momento.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = state.celularBilletera,
                    onValueChange = viewModel::onCelularBilleteraChanged,
                    label = { Text("Número de celular") },
                    placeholder = { Text("987654321") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.codigoBilletera,
                    onValueChange = viewModel::onCodigoBilleteraChanged,
                    label = { Text("Código de aprobación") },
                    placeholder = { Text("6 dígitos") },
                    singleLine = true,
                    // Numérico normal: como contraseña, los gestores de claves ofrecían guardarlo.
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

