package com.example.reservationsystem.data.repository

import com.example.reservationsystem.data.local.dao.MovimientoDao
import com.example.reservationsystem.data.local.dao.ReservaDao
import com.example.reservationsystem.data.local.entity.MovimientoEntity
import com.example.reservationsystem.data.remote.ApiClient
import com.example.reservationsystem.data.remote.DependenciaDto
import com.example.reservationsystem.data.remote.ObservacionBody
import com.example.reservationsystem.data.remote.ReservaBody
import com.example.reservationsystem.data.remote.ReservasApi
import com.example.reservationsystem.data.remote.aEntity
import com.example.reservationsystem.data.remote.llamarApi
import com.example.reservationsystem.domain.auth.Permiso
import com.example.reservationsystem.domain.auth.UsuarioSesion

enum class AccionReserva {
    CONFIRMAR,
    RECHAZAR,
    SOLICITAR_AJUSTE
}

class AppRepository(
    private val movimientoDao: MovimientoDao,
    private val reservaDao: ReservaDao,
    private val reservasApi: ReservasApi = ApiClient.reservasApi
) {
    // ---------------- Movimientos (sin cambios; se conectan en el bloque 3) ----------------

    fun getMovimientos() = movimientoDao.getAllMovimientos()
    fun getTotalIngresos() = movimientoDao.getTotalIngresos()
    fun getTotalGastos() = movimientoDao.getTotalGastos()

    suspend fun insertMovimiento(
        movimiento: MovimientoEntity,
        usuario: UsuarioSesion
    ) {
        require(usuario.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS)) {
            "Tu cuenta no puede modificar movimientos."
        }

        movimientoDao.insertMovimiento(movimiento)
    }

    suspend fun updateMovimiento(
        movimiento: MovimientoEntity,
        usuario: UsuarioSesion
    ) {
        require(usuario.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS)) {
            "Tu cuenta no puede modificar movimientos."
        }

        val actualizados = movimientoDao.updateMovimiento(movimiento)

        check(actualizados == 1) {
            "El movimiento ya no existe o no pudo actualizarse."
        }
    }

    suspend fun deleteMovimiento(
        movimiento: MovimientoEntity,
        usuario: UsuarioSesion
    ) {
        require(usuario.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS)) {
            "Tu cuenta no puede modificar movimientos."
        }

        val eliminados = movimientoDao.deleteMovimiento(movimiento)

        check(eliminados == 1) {
            "El movimiento ya no existe o no pudo eliminarse."
        }
    }

    suspend fun getMovimientoById(id: Int): MovimientoEntity? {
        return movimientoDao.getMovimientoById(id)
    }

    // ---------------- Reservas (servidor como fuente de verdad, Room como caché) ----------------

    fun getReservas() = reservaDao.getAllReservas()

    fun getMisReservas(usuario: UsuarioSesion) =
        reservaDao.getReservasPorUsuario(usuario.id)

    suspend fun limpiarReservasLocales() {
        reservaDao.borrarTodas()
    }

    suspend fun obtenerDependencias(): List<DependenciaDto> {
        return llamarApi { reservasApi.dependencias() }
    }

    suspend fun refrescarMisReservas(usuario: UsuarioSesion) {
        val reservas = llamarApi { reservasApi.mias() }
        reservaDao.reemplazarDeUsuario(
            usuarioId = usuario.id,
            reservas = reservas.map { it.aEntity() }
        )
    }

    suspend fun refrescarTodasLasReservas(usuario: UsuarioSesion) {
        require(usuario.tienePermiso(Permiso.GESTIONAR_RESERVAS)) {
            "Tu cuenta no puede administrar reservas."
        }

        val reservas = llamarApi { reservasApi.todas() }
        reservaDao.reemplazarTodas(reservas.map { it.aEntity() })
    }

    suspend fun crearReserva(
        usuario: UsuarioSesion,
        dependenciaId: Long,
        fecha: String,
        horaInicio: String,
        horaFin: String,
        motivo: String,
        claveIdempotencia: String
    ) {
        require(usuario.tienePermiso(Permiso.SOLICITAR_RESERVA)) {
            "Tu cuenta no puede solicitar reservas."
        }

        val creada = llamarApi {
            reservasApi.crear(
                clave = claveIdempotencia,
                body = ReservaBody(
                    dependenciaId = dependenciaId,
                    fecha = fecha.trim(),
                    horaInicio = horaInicio.trim(),
                    horaFin = horaFin.trim(),
                    motivo = motivo.trim()
                )
            )
        }

        reservaDao.upsert(creada.aEntity())
    }

    suspend fun cancelarMiReserva(
        usuario: UsuarioSesion,
        reservaId: Int
    ) {
        require(usuario.id.isNotBlank()) {
            "No se pudo identificar al usuario."
        }

        val cancelada = llamarApi {
            reservasApi.cancelar(reservaId.toLong(), ObservacionBody(null))
        }

        reservaDao.upsert(cancelada.aEntity())
    }

    suspend fun resolverSolicitud(
        reservaId: Int,
        accion: AccionReserva,
        observacion: String?,
        usuario: UsuarioSesion
    ) {
        require(usuario.tienePermiso(Permiso.GESTIONAR_RESERVAS)) {
            "Tu cuenta no puede administrar reservas."
        }

        val id = reservaId.toLong()
        val cuerpo = ObservacionBody(
            observacion?.trim()?.takeIf { it.isNotEmpty() }
        )

        val actualizada = llamarApi {
            when (accion) {
                AccionReserva.CONFIRMAR -> reservasApi.confirmar(id, cuerpo)
                AccionReserva.RECHAZAR -> reservasApi.rechazar(id, cuerpo)
                AccionReserva.SOLICITAR_AJUSTE -> reservasApi.solicitarAjuste(id, cuerpo)
            }
        }

        reservaDao.upsert(actualizada.aEntity())
    }
}