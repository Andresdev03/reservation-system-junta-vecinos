package com.example.reservationsystem.ui.screens.reservas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reservationsystem.domain.model.EstadoReserva
import com.example.reservationsystem.viewmodel.MisReservasViewModel

private fun etiquetaEstado(estado: EstadoReserva): String = when (estado) {
    EstadoReserva.PENDIENTE -> "Pendiente"
    EstadoReserva.CONFIRMADA -> "Confirmada"
    EstadoReserva.RECHAZADA -> "Rechazada"
    EstadoReserva.AJUSTE_SOLICITADO -> "Ajuste solicitado"
    EstadoReserva.CANCELADA -> "Cancelada"
}

@Composable
fun MisReservasScreen(
    viewModel: MisReservasViewModel,
    onNuevaReserva: () -> Unit,
    onVolver: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var reservaACancelar by remember {
        mutableStateOf<Int?>(null)
    }

    LaunchedEffect(state.mensaje) {
        state.mensaje?.let { mensaje ->
            snackbarHostState.showSnackbar(mensaje)
            viewModel.mensajeMostrado()
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(snackbarHostState)
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Mis reservas",
                style = MaterialTheme.typography.headlineSmall
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onVolver,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Volver")
                }

                Button(
                    onClick = onNuevaReserva,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Nueva")
                }
            }

            if (state.cargando) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            when {
                state.error != null -> {
                    Text(
                        text = state.error.orEmpty(),
                        color = MaterialTheme.colorScheme.error
                    )

                    Button(onClick = viewModel::cargar) {
                        Text("Reintentar")
                    }
                }

                state.reservas.isEmpty() && !state.cargando -> {
                    Text("Todavía no tienes reservas.")
                    Text("Puedes crear una solicitud con el botón Nueva.")
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 16.dp)
                    ) {
                        items(
                            items = state.reservas,
                            key = { it.id }
                        ) { reserva ->
                            Card(
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = reserva.fecha,
                                        style = MaterialTheme.typography.titleMedium
                                    )

                                    reserva.dependenciaNombre?.let {
                                        Text(it)
                                    }

                                    Text("${reserva.horaInicio} a ${reserva.horaFin}")

                                    reserva.motivo?.let {
                                        Text("Motivo: $it")
                                    }

                                    Text("Estado: ${etiquetaEstado(reserva.estado)}")

                                    reserva.observacion?.let {
                                        Text(
                                            text = "Observación de la directiva: $it",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }

                                    if (reserva.estado == EstadoReserva.CONFIRMADA) {
                                        reserva.instruccionesPago?.let {
                                            Text(
                                                text = "Pago: $it",
                                                style = MaterialTheme.typography.bodyMedium
                                            )
                                        }
                                    }

                                    if (
                                        reserva.estado == EstadoReserva.PENDIENTE ||
                                        reserva.estado == EstadoReserva.AJUSTE_SOLICITADO
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                reservaACancelar = reserva.id
                                            },
                                            enabled = state.cancelandoId == null,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                if (state.cancelandoId == reserva.id) {
                                                    "Cancelando…"
                                                } else {
                                                    "Cancelar solicitud"
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    reservaACancelar?.let { reservaId ->
        AlertDialog(
            onDismissRequest = {
                reservaACancelar = null
            },
            title = {
                Text("Cancelar solicitud")
            },
            text = {
                Text(
                    "La solicitud quedará cancelada y el horario " +
                            "volverá a estar disponible."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        reservaACancelar = null
                        viewModel.cancelar(reservaId)
                    }
                ) {
                    Text("Cancelar solicitud")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        reservaACancelar = null
                    }
                ) {
                    Text("Conservar")
                }
            }
        )
    }
}