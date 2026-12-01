package com.example.reservationsystem.ui.screens.reservas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reservationsystem.data.local.entity.ReservaEntity
import com.example.reservationsystem.domain.auth.UsuarioSesion
import com.example.reservationsystem.domain.model.EstadoReserva
import com.example.reservationsystem.viewmodel.MainViewModel

private enum class TipoObservacion { RECHAZAR, AJUSTE }

private data class ObservacionPendiente(
    val reserva: ReservaEntity,
    val tipo: TipoObservacion
)

@Composable
fun ReservasScreen(
    viewModel: MainViewModel,
    usuario: UsuarioSesion,
    onAgregarReserva: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val actualizando by viewModel.actualizandoReservas.collectAsStateWithLifecycle()
    val mensajeExitoReserva by viewModel.mensajeExitoReserva.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var observacionPendiente by remember {
        mutableStateOf<ObservacionPendiente?>(null)
    }

    val hayReservas = state.reservas.isNotEmpty()

    LaunchedEffect(usuario.id) {
        viewModel.refrescarReservas(usuario)
    }

    LaunchedEffect(mensajeExitoReserva) {
        mensajeExitoReserva?.let { mensaje ->
            snackbarHostState.showSnackbar(mensaje)
            viewModel.mensajeExitoReservaMostrado()
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAgregarReserva) {
                Text("+")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Reservas registradas",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )

                TextButton(
                    onClick = { viewModel.refrescarReservas(usuario) },
                    enabled = !actualizando
                ) {
                    Text(if (actualizando) "Actualizando…" else "Actualizar")
                }
            }

            if (actualizando) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (!hayReservas && !actualizando) {
                EmptyReservasState(onAgregarReserva = onAgregarReserva)
            }

            if (hayReservas) {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.reservas, key = { it.id }) { reserva ->
                        ReservaItem(
                            reserva = reserva,
                            onConfirmar = {
                                viewModel.confirmarReserva(reserva, usuario)
                            },
                            onRechazar = {
                                observacionPendiente = ObservacionPendiente(
                                    reserva,
                                    TipoObservacion.RECHAZAR
                                )
                            },
                            onAjuste = {
                                observacionPendiente = ObservacionPendiente(
                                    reserva,
                                    TipoObservacion.AJUSTE
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    observacionPendiente?.let { pendiente ->
        ObservacionDialog(
            pendiente = pendiente,
            onDismiss = { observacionPendiente = null },
            onConfirm = { observacion ->
                when (pendiente.tipo) {
                    TipoObservacion.RECHAZAR ->
                        viewModel.rechazarReserva(pendiente.reserva, usuario, observacion)

                    TipoObservacion.AJUSTE ->
                        viewModel.solicitarAjusteReserva(pendiente.reserva, usuario, observacion)
                }
                observacionPendiente = null
            }
        )
    }
}

@Composable
private fun EmptyReservasState(
    onAgregarReserva: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "No hay reservas registradas",
                    style = MaterialTheme.typography.headlineSmall
                )

                Text(
                    text = "Registra una nueva solicitud de arriendo para comenzar el control de disponibilidad.",
                    style = MaterialTheme.typography.bodyMedium
                )

                Button(onClick = onAgregarReserva) {
                    Text("Agregar primera reserva")
                }
            }
        }
    }
}

@Composable
private fun ReservaItem(
    reserva: ReservaEntity,
    onConfirmar: () -> Unit,
    onRechazar: () -> Unit,
    onAjuste: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = reserva.solicitante,
                style = MaterialTheme.typography.titleMedium
            )

            reserva.dependenciaNombre?.let { Text(it) }

            Text("Fecha: ${reserva.fecha}")
            Text("Hora inicio: ${reserva.horaInicio}")
            Text("Hora fin: ${reserva.horaFin}")

            reserva.motivo?.let { Text("Motivo: $it") }

            Text(
                text = "Estado: ${reserva.estado}",
                color = when (reserva.estado) {
                    EstadoReserva.PENDIENTE,
                    EstadoReserva.AJUSTE_SOLICITADO ->
                        MaterialTheme.colorScheme.tertiary

                    EstadoReserva.CONFIRMADA ->
                        MaterialTheme.colorScheme.primary

                    EstadoReserva.RECHAZADA ->
                        MaterialTheme.colorScheme.error

                    EstadoReserva.CANCELADA ->
                        MaterialTheme.colorScheme.onSurfaceVariant
                }
            )

            reserva.observacion?.let { Text("Observación: $it") }

            if (reserva.estado == EstadoReserva.PENDIENTE) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = onConfirmar) {
                        Text("Confirmar")
                    }

                    OutlinedButton(onClick = onAjuste) {
                        Text("Ajuste")
                    }

                    OutlinedButton(
                        onClick = onRechazar
                    ) {
                        Text("Rechazar")
                    }
                }
            }
        }
    }
}

@Composable
private fun ObservacionDialog(
    pendiente: ObservacionPendiente,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var texto by remember { mutableStateOf("") }

    val titulo = if (pendiente.tipo == TipoObservacion.RECHAZAR) {
        "Rechazar solicitud"
    } else {
        "Solicitar ajuste"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titulo) },
        text = {
            OutlinedTextField(
                value = texto,
                onValueChange = { if (it.length <= 500) texto = it },
                label = { Text("Observación para el vecino") },
                supportingText = { Text("${texto.length}/500") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(texto.trim()) },
                enabled = texto.isNotBlank()
            ) {
                Text("Enviar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}