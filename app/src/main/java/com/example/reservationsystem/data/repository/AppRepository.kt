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
import com.example.reservationsystem.data.remote.AnulacionBody
import com.example.reservationsystem.data.remote.FinanzasApi
import com.example.reservationsystem.data.remote.MovimientoBody
import com.example.reservationsystem.data.remote.ResumenDto
import com.example.reservationsystem.domain.model.TipoMovimiento
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

enum class AccionReserva {
    CONFIRMAR,
    RECHAZAR,
    SOLICITAR_AJUSTE
}

class ComprobanteParaSubir(
    val bytes: ByteArray,
    val nombre: String
)

class ComprobanteVista(
    val tipoContenido: String,
    val bytes: ByteArray
)

class AppRepository(
    private val movimientoDao: MovimientoDao,
    private val reservaDao: ReservaDao,
    private val reservasApi: ReservasApi = ApiClient.reservasApi,
    private val finanzasApi: FinanzasApi = ApiClient.finanzasApi
) {
    // ---------------- Movimientos (servidor como fuente de verdad, Room como caché) ----------------

    fun getMovimientos() = movimientoDao.getAllMovimientos()

    suspend fun getMovimientoById(id: Int): MovimientoEntity? {
        return movimientoDao.getMovimientoById(id)
    }

    suspend fun limpiarMovimientosLocales() {
        movimientoDao.borrarTodos()
    }

    suspend fun obtenerResumen(): ResumenDto {
        return llamarApi { finanzasApi.resumen() }
    }

    suspend fun refrescarMovimientos(usuario: UsuarioSesion) {
        require(usuario.tienePermiso(Permiso.VER_MOVIMIENTOS)) {
            "Tu cuenta no puede ver movimientos."
        }

        val movimientos = llamarApi { finanzasApi.movimientos() }
        movimientoDao.reemplazarTodos(movimientos.map { it.aEntity() })
    }

    /** Crea o actualiza (según [id]) y devuelve el id del movimiento en el servidor. */
    suspend fun guardarMovimiento(
        usuario: UsuarioSesion,
        id: Int?,
        tipo: TipoMovimiento,
        descripcion: String,
        monto: Double,
        fecha: String,
        claveIdempotencia: String
    ): Int {
        require(usuario.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS)) {
            "Tu cuenta no puede modificar movimientos."
        }

        val existente = id?.let { movimientoDao.getMovimientoById(it) }

        val cuerpo = MovimientoBody(
            tipo = tipo.name,
            // Si cambia el tipo, la categoría anterior ya no corresponde.
            categoriaId = existente?.takeIf { it.tipo == tipo }?.categoriaId,
            reservaId = existente?.reservaId,
            descripcion = descripcion.trim(),
            monto = monto,
            fechaMovimiento = fecha.trim()
        )

        val respuesta = if (id == null) {
            llamarApi { finanzasApi.crearMovimiento(claveIdempotencia, cuerpo) }
        } else {
            llamarApi { finanzasApi.actualizarMovimiento(id.toLong(), cuerpo) }
        }

        movimientoDao.upsert(respuesta.aEntity())
        return respuesta.id.toInt()
    }

    suspend fun anularMovimiento(
        usuario: UsuarioSesion,
        movimientoId: Int,
        motivo: String
    ) {
        require(usuario.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS)) {
            "Tu cuenta no puede modificar movimientos."
        }

        val anulado = llamarApi {
            finanzasApi.anularMovimiento(
                movimientoId.toLong(),
                AnulacionBody(motivo.trim())
            )
        }

        movimientoDao.upsert(anulado.aEntity())
    }

    suspend fun adjuntarComprobante(
        usuario: UsuarioSesion,
        movimientoId: Int,
        bytes: ByteArray,
        nombre: String
    ) {
        require(usuario.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS)) {
            "Tu cuenta no puede adjuntar comprobantes."
        }

        val parte = MultipartBody.Part.createFormData(
            "archivo",
            nombre,
            bytes.toRequestBody("image/jpeg".toMediaType())
        )

        llamarApi { finanzasApi.adjuntarComprobante(movimientoId.toLong(), parte) }
    }

    /** Descarga el comprobante más reciente del movimiento, o null si no tiene. */
    suspend fun obtenerComprobante(
        usuario: UsuarioSesion,
        movimientoId: Int
    ): ComprobanteVista? {
        require(usuario.tienePermiso(Permiso.VER_MOVIMIENTOS)) {
            "Tu cuenta no puede ver comprobantes."
        }

        val lista = llamarApi { finanzasApi.comprobantes(movimientoId.toLong()) }
        val ultimo = lista.lastOrNull() ?: return null

        val cuerpo = llamarApi { finanzasApi.archivoComprobante(ultimo.id) }
        val bytes = withContext(Dispatchers.IO) {
            cuerpo.use { it.bytes() }
        }

        return ComprobanteVista(
            tipoContenido = ultimo.tipoContenido.orEmpty(),
            bytes = bytes
        )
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