package com.example.reservationsystem.data.remote

import com.example.reservationsystem.data.local.entity.MovimientoEntity
import com.example.reservationsystem.domain.model.TipoMovimiento
import okhttp3.MultipartBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Streaming

interface FinanzasApi {

    @GET("api/v1/finanzas/resumen")
    suspend fun resumen(): Response<ResumenDto>

    @GET("api/v1/movimientos")
    suspend fun movimientos(): Response<List<MovimientoDto>>

    @POST("api/v1/movimientos")
    suspend fun crearMovimiento(
        @Header("Idempotency-Key") clave: String,
        @Body body: MovimientoBody
    ): Response<MovimientoDto>

    @PUT("api/v1/movimientos/{id}")
    suspend fun actualizarMovimiento(
        @Path("id") id: Long,
        @Body body: MovimientoBody
    ): Response<MovimientoDto>

    @PATCH("api/v1/movimientos/{id}/anulacion")
    suspend fun anularMovimiento(
        @Path("id") id: Long,
        @Body body: AnulacionBody
    ): Response<MovimientoDto>

    @Multipart
    @POST("api/v1/movimientos/{id}/comprobantes")
    suspend fun adjuntarComprobante(
        @Path("id") id: Long,
        @Part archivo: MultipartBody.Part
    ): Response<ComprobanteDto>

    @GET("api/v1/movimientos/{id}/comprobantes")
    suspend fun comprobantes(@Path("id") id: Long): Response<List<ComprobanteDto>>

    @Streaming
    @GET("api/v1/comprobantes/{id}/archivo")
    suspend fun archivoComprobante(@Path("id") id: Long): Response<ResponseBody>
}

data class MovimientoBody(
    val tipo: String,
    val categoriaId: Long?,
    val reservaId: Long?,
    val descripcion: String,
    val monto: Double,
    val fechaMovimiento: String
)

data class AnulacionBody(val motivo: String)

data class MovimientoDto(
    val id: Long,
    val tipo: String,
    val categoriaId: Long?,
    val categoriaNombre: String?,
    val reservaId: Long?,
    val descripcion: String,
    val monto: Double,
    val fechaMovimiento: String,
    val estado: String,
    val motivoAnulacion: String?,
    val usuarioRegistroId: Long?,
    val fechaCreacion: String?,
    val fechaActualizacion: String?
)

data class TotalCategoriaDto(
    val tipo: String?,
    val categoriaId: Long?,
    val categoria: String?,
    val total: Double?,
    val cantidad: Long?
)

data class ResumenDto(
    val desde: String?,
    val hasta: String?,
    val totalIngresos: Double,
    val totalGastos: Double,
    val saldo: Double,
    val porCategoria: List<TotalCategoriaDto>?
)

data class ComprobanteDto(
    val id: Long,
    val movimientoId: Long,
    val nombreOriginal: String?,
    val tipoContenido: String?,
    val tamanoBytes: Long?,
    val fechaCarga: String?
)

fun MovimientoDto.aEntity(): MovimientoEntity = MovimientoEntity(
    id = id.toInt(),
    descripcion = descripcion,
    monto = monto,
    tipo = TipoMovimiento.valueOf(tipo),
    fecha = fechaMovimiento,
    estado = estado,
    categoriaId = categoriaId,
    categoriaNombre = categoriaNombre,
    reservaId = reservaId,
    motivoAnulacion = motivoAnulacion
)