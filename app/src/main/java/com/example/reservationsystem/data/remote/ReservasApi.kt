package com.example.reservationsystem.data.remote

import com.example.reservationsystem.data.local.entity.ReservaEntity
import com.example.reservationsystem.domain.model.EstadoReserva
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ReservasApi {

    @GET("api/v1/dependencias")
    suspend fun dependencias(): Response<List<DependenciaDto>>

    @POST("api/v1/reservas")
    suspend fun crear(
        @Header("Idempotency-Key") clave: String,
        @Body body: ReservaBody
    ): Response<ReservaDto>

    @GET("api/v1/reservas/mias")
    suspend fun mias(): Response<List<ReservaDto>>

    @GET("api/v1/reservas")
    suspend fun todas(): Response<List<ReservaDto>>

    @PATCH("api/v1/reservas/{id}/cancelacion")
    suspend fun cancelar(
        @Path("id") id: Long,
        @Body body: ObservacionBody
    ): Response<ReservaDto>

    @PATCH("api/v1/reservas/{id}/confirmacion")
    suspend fun confirmar(
        @Path("id") id: Long,
        @Body body: ObservacionBody
    ): Response<ReservaDto>

    @PATCH("api/v1/reservas/{id}/rechazo")
    suspend fun rechazar(
        @Path("id") id: Long,
        @Body body: ObservacionBody
    ): Response<ReservaDto>

    @PATCH("api/v1/reservas/{id}/ajuste")
    suspend fun solicitarAjuste(
        @Path("id") id: Long,
        @Body body: ObservacionBody
    ): Response<ReservaDto>
}

data class DependenciaDto(
    val id: Long,
    val nombre: String,
    val descripcion: String?,
    val ubicacion: String?,
    val capacidadReferencial: Int?,
    val activa: Boolean
)

data class ReservaBody(
    val dependenciaId: Long,
    val fecha: String,
    val horaInicio: String,
    val horaFin: String,
    val motivo: String
)

data class ObservacionBody(val observacion: String?)

data class ReservaDto(
    val id: Long,
    val usuarioId: Long,
    val solicitanteNombre: String?,
    val dependenciaId: Long?,
    val dependenciaNombre: String?,
    val fecha: String,
    val horaInicio: String,
    val horaFin: String,
    val motivo: String?,
    val estado: String,
    val observacion: String?,
    val instruccionesPago: String?,
    val fechaCreacion: String?,
    val fechaActualizacion: String?
)

fun ReservaDto.aEntity(): ReservaEntity = ReservaEntity(
    id = id.toInt(),
    solicitante = solicitanteNombre ?: "Sin nombre",
    fecha = fecha,
    horaInicio = horaInicio.take(5),
    horaFin = horaFin.take(5),
    // Un estado desconocido se muestra como CANCELADA para no ofrecer acciones.
    estado = runCatching { EstadoReserva.valueOf(estado) }
        .getOrDefault(EstadoReserva.CANCELADA),
    solicitanteId = usuarioId.toString(),
    dependenciaId = dependenciaId,
    dependenciaNombre = dependenciaNombre,
    motivo = motivo,
    observacion = observacion,
    instruccionesPago = instruccionesPago
)