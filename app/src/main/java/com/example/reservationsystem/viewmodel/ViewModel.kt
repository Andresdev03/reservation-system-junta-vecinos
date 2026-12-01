package com.example.reservationsystem.viewmodel

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.reservationsystem.data.local.entity.MovimientoEntity
import com.example.reservationsystem.data.local.entity.ReservaEntity
import com.example.reservationsystem.data.repository.AppRepository
import com.example.reservationsystem.domain.model.EstadoReserva
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.example.reservationsystem.ui.screens.movimientos.MovimientoFormState
import com.example.reservationsystem.ui.screens.movimientos.FiltroMovimiento
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import com.example.reservationsystem.ui.screens.reservas.ReservaFormState
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.LocalDateTime
import com.example.reservationsystem.domain.auth.Permiso
import com.example.reservationsystem.domain.auth.UsuarioSesion
import kotlinx.coroutines.CancellationException
import com.example.reservationsystem.domain.model.ResultadoOperacion
import com.example.reservationsystem.data.remote.ApiError
import com.example.reservationsystem.data.remote.DependenciaDto
import com.example.reservationsystem.data.repository.AccionReserva
import java.util.UUID
import com.example.reservationsystem.data.repository.ComprobanteParaSubir
import com.example.reservationsystem.data.repository.ComprobanteVista
import kotlinx.coroutines.flow.map

data class DashboardUiState(
    val movimientos: List<MovimientoEntity> = emptyList(),
    val reservas: List<ReservaEntity> = emptyList(),
    val totalIngresos: Double = 0.0,
    val totalGastos: Double = 0.0,
    val mensajeExito: String? = null,
    val movimientosFiltrados: List<MovimientoEntity> = emptyList()
) {
    val saldo: Double get() = totalIngresos - totalGastos
}

data class ResumenUi(
    val totalIngresos: Double = 0.0,
    val totalGastos: Double = 0.0
)
class MainViewModel(
    private val repository: AppRepository,
    private val filtroMovimiento: MutableStateFlow<FiltroMovimiento> = MutableStateFlow(FiltroMovimiento.TODOS),
    private  val _mensajeExito: MutableStateFlow<String?> = MutableStateFlow<String?>(null),
    private val _mensajeExitoMovimiento: MutableStateFlow<String?> = MutableStateFlow<String?>(null),
    private val _mensajeExitoReserva: MutableStateFlow<String?> = MutableStateFlow<String?>(null),
    val mensajeExitoMovimiento: StateFlow<String?> = _mensajeExitoMovimiento,
    val filtroSeleccionado: MutableStateFlow<FiltroMovimiento> = filtroMovimiento,
    val mensajeExito: StateFlow<String?> = _mensajeExito,
    val mensajeExitoReserva: StateFlow<String?> = _mensajeExitoReserva
) : ViewModel() {

    private val _resumen = MutableStateFlow(ResumenUi())

    val uiState = combine(
        repository.getMovimientos(),
        repository.getReservas(),
        _resumen.map { it.totalIngresos },
        _resumen.map { it.totalGastos },
        filtroMovimiento
    ) { movimientos, reservas, ingresos, gastos, filtroActual ->

        val movimientosFiltrados = when (filtroActual) {
            FiltroMovimiento.TODOS -> movimientos
            FiltroMovimiento.INGRESOS -> movimientos.filter { it.tipo.name == "INGRESO" }
            FiltroMovimiento.GASTOS -> movimientos.filter { it.tipo.name == "GASTO" }
        }

        DashboardUiState(
            movimientos = movimientos,
            reservas = reservas,
            totalIngresos = ingresos,
            totalGastos = gastos,
            movimientosFiltrados = movimientosFiltrados
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState()
    )

    private val _actualizandoReservas = MutableStateFlow(false)
    val actualizandoReservas: StateFlow<Boolean> = _actualizandoReservas

    @RequiresApi(Build.VERSION_CODES.O)
    private fun validarHora(hora: String): LocalTime? {
        val formatter = DateTimeFormatter.ofPattern("HH:mm")

        return try {
            LocalTime.parse(hora.trim(), formatter)
        } catch (e: Exception) {
            null
        }
    }

    fun mensajeExitoMostrado() {
        _mensajeExito.value = null
    }

    fun mensajeExitoReservaMostrado() {
        _mensajeExitoReserva.value = null
    }

    fun mensajeExitoMovimientoMostrado() {
        _mensajeExitoMovimiento.value = null
    }

    fun limpiarEstadoTemporal() {
        filtroMovimiento.value = FiltroMovimiento.TODOS
        _mensajeExito.value = null
        _mensajeExitoMovimiento.value = null
        _mensajeExitoReserva.value = null
    }

    private val _actualizandoMovimientos = MutableStateFlow(false)
    val actualizandoMovimientos: StateFlow<Boolean> = _actualizandoMovimientos

    fun limpiarDatosLocales() {
        viewModelScope.launch {
            repository.limpiarReservasLocales()
            repository.limpiarMovimientosLocales()
            _resumen.value = ResumenUi()
        }
    }

    fun refrescarResumen() {
        viewModelScope.launch {
            actualizarResumen()
        }
    }

    private suspend fun actualizarResumen() {
        try {
            val resumen = repository.obtenerResumen()
            _resumen.value = ResumenUi(
                totalIngresos = resumen.totalIngresos,
                totalGastos = resumen.totalGastos
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Se conserva el último valor conocido.
        }
    }

    fun refrescarMovimientos(
        usuario: UsuarioSesion,
        silencioso: Boolean = false
    ) {
        if (_actualizandoMovimientos.value) return
        _actualizandoMovimientos.value = true

        viewModelScope.launch {
            try {
                repository.refrescarMovimientos(usuario)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!silencioso) {
                    _mensajeExitoMovimiento.value =
                        e.message ?: "No se pudieron actualizar los movimientos."
                }
            } finally {
                _actualizandoMovimientos.value = false
            }
        }
    }

    fun refrescarReservasInicio(usuario: UsuarioSesion) {
        viewModelScope.launch {
            try {
                when {
                    usuario.tienePermiso(Permiso.GESTIONAR_RESERVAS) ->
                        repository.refrescarTodasLasReservas(usuario)

                    usuario.tienePermiso(Permiso.SOLICITAR_RESERVA) ->
                        repository.refrescarMisReservas(usuario)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Inicio no muestra errores: la pantalla de reservas sí lo hace.
            }
        }
    }

    suspend fun cargarComprobante(
        movimientoId: Int,
        usuario: UsuarioSesion
    ): ComprobanteVista? {
        return repository.obtenerComprobante(usuario, movimientoId)
    }

    fun refrescarReservas(usuario: UsuarioSesion) {
        if (_actualizandoReservas.value) return
        _actualizandoReservas.value = true

        viewModelScope.launch {
            try {
                repository.refrescarTodasLasReservas(usuario)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _mensajeExitoReserva.value =
                    e.message ?: "No se pudieron actualizar las reservas."
            } finally {
                _actualizandoReservas.value = false
            }
        }
    }

    suspend fun cargarDependencias(): List<DependenciaDto> {
        return repository.obtenerDependencias()
    }

    suspend fun obtenerFormularioMovimientoPorId(
        id: Int,
        usuario: UsuarioSesion
    ): MovimientoFormState? {
        require(usuario.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS)) {
            "Tu cuenta no puede editar movimientos."
        }

        val movimiento = repository.getMovimientoById(id) ?: return null

        return MovimientoFormState(
            id = movimiento.id,
            descripcion = movimiento.descripcion,
            monto = movimiento.monto.toString(),
            fecha = movimiento.fecha,
            tipo = movimiento.tipo,
            rutaComprobante = movimiento.rutaComprobante
        )
    }
    fun cambiarFiltroMovimiento(nuevoFiltro: FiltroMovimiento) {
        filtroMovimiento.update { nuevoFiltro }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    suspend fun guardarReserva(
        form: ReservaFormState,
        usuario: UsuarioSesion
    ): ReservaFormState {
        require(usuario.tienePermiso(Permiso.SOLICITAR_RESERVA)) {
            "Tu cuenta no puede solicitar reservas."
        }

        val apertura = LocalTime.of(8, 0)
        val cierre = LocalTime.of(23, 0)
        val formatoHora = DateTimeFormatter.ofPattern("HH:mm")
        val ahora = LocalDateTime.now()

        val fecha = runCatching { LocalDate.parse(form.fecha.trim()) }.getOrNull()
        val inicio = runCatching {
            LocalTime.parse(form.horaInicio.trim(), formatoHora)
        }.getOrNull()
        val fin = runCatching {
            LocalTime.parse(form.horaFin.trim(), formatoHora)
        }.getOrNull()
        val dependenciaId = form.dependenciaId

        val dependenciaError =
            if (dependenciaId == null) "Selecciona una dependencia." else null

        val motivoError = when {
            form.motivo.isBlank() -> "Indica el motivo de la solicitud."
            form.motivo.trim().length > 300 -> "Máximo 300 caracteres."
            else -> null
        }

        val fechaError = when {
            form.fecha.isBlank() -> "La fecha es obligatoria"
            fecha == null -> "Fecha inválida"
            fecha.isBefore(ahora.toLocalDate()) ->
                "No puedes crear una reserva en una fecha pasada"
            else -> null
        }

        val horaInicioError = when {
            form.horaInicio.isBlank() -> "La hora de inicio es obligatoria"
            inicio == null -> "Usa formato HH:mm"
            inicio.isBefore(apertura) -> "Atendemos desde las 08:00"
            else -> null
        }

        val horaFinError = when {
            form.horaFin.isBlank() -> "La hora de fin es obligatoria"
            fin == null -> "Usa formato HH:mm"
            fin.isAfter(cierre) -> "Atendemos hasta las 23:00"
            inicio != null && !fin.isAfter(inicio) ->
                "La hora de fin debe ser posterior a la hora de inicio"
            fecha != null && LocalDateTime.of(fecha, fin).isBefore(ahora) ->
                "No puedes crear una reserva cuyo horario ya finalizó"
            else -> null
        }

        if (dependenciaError != null || motivoError != null || fechaError != null ||
            horaInicioError != null || horaFinError != null
        ) {
            return form.copy(
                solicitanteError = null,
                dependenciaError = dependenciaError,
                fechaError = fechaError,
                horaInicioError = horaInicioError,
                horaFinError = horaFinError,
                motivoError = motivoError,
                duplicidadError = null
            )
        }

        try {
            repository.crearReserva(
                usuario = usuario,
                dependenciaId = requireNotNull(dependenciaId),
                fecha = form.fecha,
                horaInicio = form.horaInicio,
                horaFin = form.horaFin,
                motivo = form.motivo,
                claveIdempotencia = form.claveIdempotencia
            )
        } catch (e: ApiError) {
            // Tras un rechazo del servidor se usa una clave nueva para el próximo intento.
            val claveNueva = UUID.randomUUID().toString()

            if (e.status == 409) {
                return form.copy(
                    claveIdempotencia = claveNueva,
                    duplicidadError = e.message ?: "El horario no está disponible."
                )
            }

            if (e.campos.isNotEmpty()) {
                return form.copy(
                    claveIdempotencia = claveNueva,
                    dependenciaError = e.campos["dependenciaId"],
                    fechaError = e.campos["fecha"],
                    horaInicioError = e.campos["horaInicio"],
                    horaFinError = e.campos["horaFin"],
                    motivoError = e.campos["motivo"],
                    duplicidadError = null
                )
            }

            // Errores de red o del servidor: se muestra el mensaje y se conserva la clave.
            throw e
        }

        _mensajeExito.value = "Reserva creada correctamente"

        return ReservaFormState()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    suspend fun guardarMovimiento(
        form: MovimientoFormState,
        usuario: UsuarioSesion,
        comprobante: ComprobanteParaSubir? = null
    ): ResultadoOperacion<MovimientoFormState> {
        if (!usuario.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS)) {
            return ResultadoOperacion.Error(
                "Tu cuenta no tiene permisos para guardar movimientos."
            )
        }

        val monto = form.monto.trim().toDoubleOrNull()

        val descripcionError = when {
            form.descripcion.isBlank() -> "La descripción es obligatoria."
            form.descripcion.trim().length > 255 -> "Máximo 255 caracteres."
            else -> null
        }

        val montoError = when {
            form.monto.isBlank() ->
                "El monto es obligatorio."

            monto == null || !monto.isFinite() ->
                "Ingresa un monto válido."

            monto <= 0.0 ->
                "El monto debe ser mayor que cero."

            else -> null
        }

        val fechaError = when {
            form.fecha.isBlank() -> "La fecha es obligatoria."

            else -> {
                try {
                    val fecha = LocalDate.parse(
                        form.fecha.trim(),
                        DateTimeFormatter.ISO_LOCAL_DATE
                    )

                    if (fecha.isAfter(LocalDate.now())) {
                        "La fecha no puede ser futura."
                    } else {
                        null
                    }
                } catch (e: java.time.format.DateTimeParseException) {
                    "Usa una fecha válida con formato yyyy-MM-dd."
                }
            }
        }

        val formularioValidado = form.copy(
            descripcionError = descripcionError,
            montoError = montoError,
            fechaError = fechaError
        )

        if (
            descripcionError != null ||
            montoError != null ||
            fechaError != null
        ) {
            return ResultadoOperacion.Validacion(formularioValidado)
        }

        return try {
            val movimientoId = repository.guardarMovimiento(
                usuario = usuario,
                id = form.id,
                tipo = form.tipo,
                descripcion = form.descripcion,
                monto = requireNotNull(monto),
                fecha = form.fecha,
                claveIdempotencia = form.claveIdempotencia
            )

            if (comprobante != null) {
                try {
                    repository.adjuntarComprobante(
                        usuario = usuario,
                        movimientoId = movimientoId,
                        bytes = comprobante.bytes,
                        nombre = comprobante.nombre
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return ResultadoOperacion.Error(
                        "El movimiento se guardó, pero el comprobante no se pudo subir: " +
                                "${e.message ?: "error desconocido"}. " +
                                "Pulsa Guardar para reintentar."
                    )
                }
            }

            actualizarResumen()

            _mensajeExitoMovimiento.value = if (form.esEdicion) {
                "Movimiento actualizado correctamente."
            } else {
                "Movimiento guardado correctamente."
            }

            ResultadoOperacion.Exito(formularioValidado)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            ResultadoOperacion.Error(
                e.message ?: "No se pudo guardar el movimiento."
            )
        } catch (e: Exception) {
            ResultadoOperacion.Error(
                "No se pudo guardar el movimiento. " +
                        "Tus datos siguen en el formulario."
            )
        }
    }

    fun limpiarErroresMovimiento(form: MovimientoFormState): MovimientoFormState {
        return form.copy(
            descripcionError = null,
            montoError = null,
            fechaError = null
        )
    }

    fun confirmarReserva(
        reserva: ReservaEntity,
        usuario: UsuarioSesion
    ) {
        resolverSolicitud(reserva.id, AccionReserva.CONFIRMAR, null, usuario)
    }

    fun rechazarReserva(
        reserva: ReservaEntity,
        usuario: UsuarioSesion,
        observacion: String
    ) {
        resolverSolicitud(reserva.id, AccionReserva.RECHAZAR, observacion, usuario)
    }

    fun solicitarAjusteReserva(
        reserva: ReservaEntity,
        usuario: UsuarioSesion,
        observacion: String
    ) {
        resolverSolicitud(
            reserva.id,
            AccionReserva.SOLICITAR_AJUSTE,
            observacion,
            usuario
        )
    }

    private fun resolverSolicitud(
        reservaId: Int,
        accion: AccionReserva,
        observacion: String?,
        usuario: UsuarioSesion
    ) {
        viewModelScope.launch {
            try {
                repository.resolverSolicitud(
                    reservaId = reservaId,
                    accion = accion,
                    observacion = observacion,
                    usuario = usuario
                )

                _mensajeExitoReserva.value = when (accion) {
                    AccionReserva.CONFIRMAR -> "Reserva confirmada correctamente"
                    AccionReserva.RECHAZAR -> "Reserva rechazada correctamente"
                    AccionReserva.SOLICITAR_AJUSTE -> "Se solicitó un ajuste al vecino"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _mensajeExitoReserva.value =
                    e.message ?: "No se pudo actualizar la solicitud."
            }
        }
    }

    // Deletes
    suspend fun anularMovimiento(
        movimiento: MovimientoEntity,
        usuario: UsuarioSesion,
        motivo: String
    ): ResultadoOperacion<Unit> {
        if (!usuario.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS)) {
            return ResultadoOperacion.Error(
                "Tu cuenta no tiene permisos para anular movimientos."
            )
        }

        return try {
            repository.anularMovimiento(
                usuario = usuario,
                movimientoId = movimiento.id,
                motivo = motivo
            )

            actualizarResumen()

            _mensajeExitoMovimiento.value = "Movimiento anulado correctamente."

            ResultadoOperacion.Exito(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            ResultadoOperacion.Error(
                e.message ?: "No se pudo anular el movimiento."
            )
        } catch (e: Exception) {
            ResultadoOperacion.Error(
                "No se pudo anular el movimiento. Actualiza la lista e inténtalo nuevamente."
            )
        }
    }

    fun crearMisReservasFactory(
        usuario: UsuarioSesion
    ): ViewModelProvider.Factory {
        return MisReservasViewModelFactory(
            repository = repository,
            usuario = usuario
        )
    }
}

class MainViewModelFactory(
    private val repository: AppRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return MainViewModel(repository) as T
    }
}