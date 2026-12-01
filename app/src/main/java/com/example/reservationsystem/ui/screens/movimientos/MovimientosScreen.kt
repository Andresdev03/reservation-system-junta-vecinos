package com.example.reservationsystem.ui.screens.movimientos

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.reservationsystem.R
import com.example.reservationsystem.data.local.entity.MovimientoEntity
import com.example.reservationsystem.domain.auth.Permiso
import com.example.reservationsystem.domain.auth.UsuarioSesion
import com.example.reservationsystem.domain.model.ResultadoOperacion
import com.example.reservationsystem.domain.model.TipoMovimiento
import com.example.reservationsystem.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@Composable
fun MovimientosScreen(
    viewModel: MainViewModel,
    usuario: UsuarioSesion,
    onAgregarMovimiento: () -> Unit,
    onEditarMovimiento: (Int) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filtroSeleccionado by viewModel.filtroSeleccionado.collectAsState()
    val actualizando by viewModel.actualizandoMovimientos.collectAsStateWithLifecycle()
    val mensajeExitoMovimiento by viewModel.mensajeExitoMovimiento.collectAsStateWithLifecycle()

    val hayMovimientos = state.movimientos.isNotEmpty()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var movimientoAAnular by remember { mutableStateOf<MovimientoEntity?>(null) }
    var comprobanteDe by remember { mutableStateOf<Int?>(null) }
    var anulando by remember { mutableStateOf(false) }

    val puedeGestionar = usuario.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS)

    LaunchedEffect(usuario.id) {
        viewModel.refrescarMovimientos(usuario)
        viewModel.refrescarResumen()
    }

    LaunchedEffect(mensajeExitoMovimiento) {
        mensajeExitoMovimiento?.let { mensaje ->
            snackbarHostState.showSnackbar(mensaje)
            viewModel.mensajeExitoMovimientoMostrado()
        }
    }

    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        },
        floatingActionButton = {
            if (puedeGestionar) {
                FloatingActionButton(onClick = onAgregarMovimiento) {
                    Text("+")
                }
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
                    text = "Movimientos registrados",
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f)
                )

                TextButton(
                    onClick = {
                        viewModel.refrescarMovimientos(usuario)
                        viewModel.refrescarResumen()
                    },
                    enabled = !actualizando
                ) {
                    Text(if (actualizando) "Actualizando…" else "Actualizar")
                }
            }

            if (actualizando) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            AnimatedVisibility(
                visible = !hayMovimientos && !actualizando,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                EmptyMovimientosState(
                    onAgregarMovimiento = onAgregarMovimiento,
                    puedeGestionar = puedeGestionar
                )
            }

            AnimatedVisibility(
                visible = hayMovimientos,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ResumenMovimientosCard(
                        ingresos = state.totalIngresos,
                        gastos = state.totalGastos,
                        saldo = state.saldo,
                        cantidadMovimientos = state.movimientos.size
                    )

                    Row {
                        FilterChip(
                            selected = filtroSeleccionado == FiltroMovimiento.TODOS,
                            onClick = { viewModel.cambiarFiltroMovimiento(FiltroMovimiento.TODOS) },
                            label = { Text("Todos") }
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        FilterChip(
                            selected = filtroSeleccionado == FiltroMovimiento.INGRESOS,
                            onClick = { viewModel.cambiarFiltroMovimiento(FiltroMovimiento.INGRESOS) },
                            label = { Text("Ingresos") }
                        )

                        Spacer(modifier = Modifier.width(8.dp))

                        FilterChip(
                            selected = filtroSeleccionado == FiltroMovimiento.GASTOS,
                            onClick = { viewModel.cambiarFiltroMovimiento(FiltroMovimiento.GASTOS) },
                            label = { Text("Gastos") }
                        )
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (state.movimientosFiltrados.isEmpty()) {
                            item {
                                Text("No hay movimientos para este filtro.")
                            }
                        }

                        items(
                            items = state.movimientosFiltrados,
                            key = { it.id }
                        ) { movimiento ->
                            MovimientoItem(
                                movimiento = movimiento,
                                puedeGestionar = puedeGestionar,
                                accionesHabilitadas = !anulando,
                                onEditarClick = { onEditarMovimiento(movimiento.id) },
                                onAnularClick = { movimientoAAnular = movimiento },
                                onVerComprobanteClick = { comprobanteDe = movimiento.id }
                            )
                        }
                    }
                }
            }
        }
    }

    movimientoAAnular?.let { movimiento ->
        AnularMovimientoDialog(
            movimiento = movimiento,
            onDismiss = { movimientoAAnular = null },
            onConfirm = { motivo ->
                if (!anulando && puedeGestionar) {
                    anulando = true
                    movimientoAAnular = null

                    scope.launch {
                        try {
                            when (
                                val resultado = viewModel.anularMovimiento(
                                    movimiento = movimiento,
                                    usuario = usuario,
                                    motivo = motivo
                                )
                            ) {
                                is ResultadoOperacion.Exito -> Unit

                                is ResultadoOperacion.Error ->
                                    snackbarHostState.showSnackbar(resultado.mensaje)

                                is ResultadoOperacion.Validacion ->
                                    snackbarHostState.showSnackbar(
                                        "No se pudo completar la anulación."
                                    )
                            }
                        } finally {
                            anulando = false
                        }
                    }
                }
            }
        )
    }

    comprobanteDe?.let { movimientoId ->
        ComprobanteDialog(
            movimientoId = movimientoId,
            usuario = usuario,
            viewModel = viewModel,
            onDismiss = { comprobanteDe = null }
        )
    }
}

@Composable
private fun EmptyMovimientosState(
    puedeGestionar: Boolean,
    onAgregarMovimiento: () -> Unit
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
                    text = "No hay movimientos registrados",
                    style = MaterialTheme.typography.headlineSmall
                )

                Text(
                    text = "Agrega un ingreso o gasto para comenzar a llevar el control financiero.",
                    style = MaterialTheme.typography.bodyMedium
                )

                if (puedeGestionar) {
                    Button(onClick = onAgregarMovimiento) {
                        Text("Agregar primer movimiento")
                    }
                }
            }
        }
    }
}

@Composable
private fun ResumenMovimientosCard(
    ingresos: Double,
    gastos: Double,
    saldo: Double,
    cantidadMovimientos: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Resumen financiero",
                style = MaterialTheme.typography.titleLarge
            )

            Text(
                text = "Ingresos: $$ingresos",
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "Gastos: $$gastos",
                color = MaterialTheme.colorScheme.error
            )

            Text(
                text = "Saldo actual: $$saldo",
                style = MaterialTheme.typography.titleMedium
            )

            Text(text = "Movimientos registrados: $cantidadMovimientos")
        }
    }
}

@Composable
private fun MovimientoItem(
    movimiento: MovimientoEntity,
    puedeGestionar: Boolean,
    accionesHabilitadas: Boolean,
    onEditarClick: () -> Unit,
    onAnularClick: () -> Unit,
    onVerComprobanteClick: () -> Unit
) {
    val anulado = movimiento.estado == "ANULADO"

    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = movimiento.descripcion,
                    style = MaterialTheme.typography.titleMedium
                )

                Text(text = "Monto: $${movimiento.monto}")
                Text(text = "Fecha: ${movimiento.fecha}")

                movimiento.categoriaNombre?.let {
                    Text(text = "Categoría: $it")
                }

                Text(
                    text = "Tipo: ${movimiento.tipo}",
                    color = if (movimiento.tipo == TipoMovimiento.INGRESO) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.error
                    }
                )

                if (anulado) {
                    Text(
                        text = "ANULADO" + (movimiento.motivoAnulacion?.let { ": $it" } ?: ""),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                TextButton(
                    onClick = onVerComprobanteClick,
                    enabled = accionesHabilitadas
                ) {
                    Text("Ver comprobante")
                }
            }

            if (puedeGestionar && !anulado) {
                Column {
                    IconButton(
                        onClick = onEditarClick,
                        enabled = accionesHabilitadas
                    ) {
                        Icon(
                            painter = painterResource(
                                id = R.drawable.edit_24dp_e3e3e3_fill0_wght400_grad0_opsz24
                            ),
                            contentDescription = "Editar movimiento"
                        )
                    }

                    TextButton(
                        onClick = onAnularClick,
                        enabled = accionesHabilitadas
                    ) {
                        Text("Anular")
                    }
                }
            }
        }
    }
}

@Composable
private fun AnularMovimientoDialog(
    movimiento: MovimientoEntity,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var motivo by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Anular movimiento") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "El movimiento \"${movimiento.descripcion}\" quedará anulado " +
                            "y se conservará como respaldo. Indica el motivo."
                )

                OutlinedTextField(
                    value = motivo,
                    onValueChange = { if (it.length <= 255) motivo = it },
                    label = { Text("Motivo de la anulación") },
                    supportingText = { Text("${motivo.length}/255") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(motivo.trim()) },
                enabled = motivo.isNotBlank()
            ) {
                Text("Anular")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}