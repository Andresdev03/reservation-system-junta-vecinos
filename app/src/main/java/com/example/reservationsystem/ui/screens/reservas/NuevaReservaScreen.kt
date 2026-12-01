package com.example.reservationsystem.ui.screens.reservas

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.RequiresApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.reservationsystem.domain.auth.UsuarioSesion
import com.example.reservationsystem.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import com.example.reservationsystem.data.repository.FeriadosRepository
import com.example.reservationsystem.data.remote.ApiError
import com.example.reservationsystem.data.remote.DependenciaDto

@RequiresApi(Build.VERSION_CODES.O)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuevaReservaScreen(
    viewModel: MainViewModel,
    usuario: UsuarioSesion,
    onVolver: () -> Unit
) {
    var form by remember(usuario.id) {
        mutableStateOf(
            ReservaFormState().copy(
                solicitante = usuario.nombre
            )
        )
    }

    var guardando by remember { mutableStateOf(false) }
    var errorGuardado by remember { mutableStateOf<String?>(null) }

    var dependencias by remember { mutableStateOf<List<DependenciaDto>>(emptyList()) }
    var cargandoDependencias by remember { mutableStateOf(true) }
    var errorDependencias by remember { mutableStateOf<String?>(null) }
    var menuDependencias by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cargandoDependencias = true
        errorDependencias = null

        try {
            dependencias = viewModel.cargarDependencias()

            if (dependencias.size == 1 && form.dependenciaId == null) {
                val unica = dependencias.first()
                form = form.copy(
                    dependenciaId = unica.id,
                    dependenciaNombre = unica.nombre
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorDependencias =
                e.message ?: "No se pudieron cargar las dependencias."
        } finally {
            cargandoDependencias = false
        }
    }

    var mostrarDatePicker by remember { mutableStateOf(false) }
    var mostrarTimePickerInicio by remember { mutableStateOf(false) }
    var mostrarTimePickerFin by remember { mutableStateOf(false) }

    val feriados = remember { FeriadosRepository() }
    var avisoFeriado by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(form.fecha) {
        avisoFeriado = if (form.fecha.isBlank()) null
        else feriados.nombreDeFeriado(form.fecha)
    }

    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val datePickerState = rememberDatePickerState()
    val timePickerInicioState = rememberTimePickerState(
        is24Hour = true
    )
    val timePickerFinState = rememberTimePickerState(
        is24Hour = true
    )

    val formatoFecha = remember {
        DateTimeFormatter.ISO_LOCAL_DATE
    }

    val formatoHora = remember {
        DateTimeFormatter.ofPattern("HH:mm")
    }

    // Evita abandonar el formulario durante una escritura en curso.
    BackHandler(enabled = guardando) { }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Nueva reserva",
                    style = MaterialTheme.typography.headlineSmall
                )

                Text(
                    text = "La solicitud se realizará con los datos de tu perfil.",
                    style = MaterialTheme.typography.bodyMedium
                )

                OutlinedTextField(
                    value = usuario.nombre,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Solicitante") },
                    supportingText = {
                        Text("Este dato pertenece a tu cuenta.")
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Horario de atención: 08:00 a 23:00.",
                    style = MaterialTheme.typography.bodySmall
                )

                Box {
                    CampoSeleccionReserva(
                        valor = form.dependenciaNombre,
                        etiqueta = "Dependencia",
                        placeholder = if (cargandoDependencias) {
                            "Cargando…"
                        } else {
                            "Selecciona una dependencia"
                        },
                        error = form.dependenciaError ?: errorDependencias,
                        habilitado = !guardando && !cargandoDependencias,
                        onElegir = { menuDependencias = true }
                    )

                    DropdownMenu(
                        expanded = menuDependencias,
                        onDismissRequest = { menuDependencias = false }
                    ) {
                        dependencias.forEach { dependencia ->
                            DropdownMenuItem(
                                text = { Text(dependencia.nombre) },
                                onClick = {
                                    form = form.copy(
                                        dependenciaId = dependencia.id,
                                        dependenciaNombre = dependencia.nombre,
                                        dependenciaError = null,
                                        duplicidadError = null
                                    )
                                    menuDependencias = false
                                }
                            )
                        }
                    }
                }

                CampoSeleccionReserva(
                    valor = form.fecha,
                    etiqueta = "Fecha",
                    placeholder = "Selecciona una fecha",
                    error = form.fechaError,
                    habilitado = !guardando,
                    onElegir = {
                        mostrarDatePicker = true
                    }
                )

                avisoFeriado?.let { nombre ->
                    Text(
                        text = "Aviso: el ${form.fecha} es feriado ($nombre).",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                CampoSeleccionReserva(
                    valor = form.horaInicio,
                    etiqueta = "Hora de inicio",
                    placeholder = "Selecciona una hora",
                    error = form.horaInicioError,
                    habilitado = !guardando,
                    onElegir = {
                        mostrarTimePickerInicio = true
                    }
                )

                CampoSeleccionReserva(
                    valor = form.horaFin,
                    etiqueta = "Hora de fin",
                    placeholder = "Selecciona una hora",
                    error = form.horaFinError ?: form.duplicidadError,
                    habilitado = !guardando,
                    onElegir = {
                        mostrarTimePickerFin = true
                    }
                )

                OutlinedTextField(
                    value = form.motivo,
                    onValueChange = {
                        if (it.length <= 300) {
                            form = form.copy(motivo = it, motivoError = null)
                        }
                    },
                    label = { Text("Motivo de la solicitud") },
                    isError = form.motivoError != null,
                    supportingText = {
                        Text(form.motivoError ?: "${form.motivo.length}/300")
                    },
                    enabled = !guardando,
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                form.solicitanteError?.let { mensaje ->
                    Text(
                        text = mensaje,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                errorGuardado?.let { mensaje ->
                    Text(
                        text = mensaje,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            if (guardando) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onVolver,
                    enabled = !guardando,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }

                Button(
                    onClick = {
                        if (!guardando) {
                            guardando = true
                            errorGuardado = null

                            // El nombre no depende de un campo editable.
                            val formularioAEnviar = form.copy(
                                solicitante = usuario.nombre,
                                solicitanteError = null
                            )

                            scope.launch {
                                var completado = false

                                try {
                                    val resultado = viewModel.guardarReserva(
                                        form = formularioAEnviar,
                                        usuario = usuario
                                    )

                                    form = resultado

                                } catch (e: ApiError) {
                                    errorGuardado = e.message
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    errorGuardado =
                                        "No se pudo completar el guardado. " +
                                                "Tus datos siguen en el formulario."
                                } finally {
                                    guardando = false
                                }

                                if (completado) {
                                    onVolver()
                                }
                            }
                        }
                    },
                    enabled = !guardando,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (guardando) "Guardando…" else "Guardar"
                    )
                }
            }
        }
    }

    if (mostrarDatePicker) {
        DatePickerDialog(
            onDismissRequest = {
                mostrarDatePicker = false
            },
            confirmButton = {
                TextButton(
                    enabled = datePickerState.selectedDateMillis != null,
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val fecha = Instant
                                .ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .format(formatoFecha)

                            form = form.copy(
                                fecha = fecha,
                                fechaError = null,
                                duplicidadError = null
                            )

                            errorGuardado = null
                        }

                        mostrarDatePicker = false
                    }
                ) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        mostrarDatePicker = false
                    }
                ) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (mostrarTimePickerInicio) {
        TimePickerDialogSimple(
            titulo = "Hora de inicio",
            onDismiss = {
                mostrarTimePickerInicio = false
            },
            onConfirm = {
                val hora = LocalTime.of(
                    timePickerInicioState.hour,
                    timePickerInicioState.minute
                ).format(formatoHora)

                form = form.copy(
                    horaInicio = hora,
                    horaInicioError = null,
                    duplicidadError = null
                )

                errorGuardado = null
                mostrarTimePickerInicio = false
            }
        ) {
            TimePicker(state = timePickerInicioState)
        }
    }

    if (mostrarTimePickerFin) {
        TimePickerDialogSimple(
            titulo = "Hora de fin",
            onDismiss = {
                mostrarTimePickerFin = false
            },
            onConfirm = {
                val hora = LocalTime.of(
                    timePickerFinState.hour,
                    timePickerFinState.minute
                ).format(formatoHora)

                form = form.copy(
                    horaFin = hora,
                    horaFinError = null,
                    duplicidadError = null
                )

                errorGuardado = null
                mostrarTimePickerFin = false
            }
        ) {
            TimePicker(state = timePickerFinState)
        }
    }
}

@Composable
private fun CampoSeleccionReserva(
    valor: String,
    etiqueta: String,
    placeholder: String,
    error: String?,
    habilitado: Boolean,
    onElegir: () -> Unit
) {
    OutlinedTextField(
        value = valor,
        onValueChange = {},
        readOnly = true,
        enabled = habilitado,
        label = { Text(etiqueta) },
        placeholder = { Text(placeholder) },
        isError = error != null,
        supportingText = {
            error?.let { Text(it) }
        },
        trailingIcon = {
            TextButton(
                onClick = onElegir,
                enabled = habilitado
            ) {
                Text("Elegir")
            }
        },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun TimePickerDialogSimple(
    titulo: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    content: @Composable () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(titulo)
        },
        text = {
            content()
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Aceptar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}