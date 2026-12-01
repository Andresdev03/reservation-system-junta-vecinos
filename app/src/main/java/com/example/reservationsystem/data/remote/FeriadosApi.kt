package com.example.reservationsystem.data.remote

import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Path

interface FeriadosApi {
    @GET("holidays/{anio}.json")
    suspend fun feriados(@Path("anio") anio: Int): Response<FeriadosRespuesta>
}

data class FeriadosRespuesta(
    val status: String?,
    val data: List<FeriadoDto>?
)

data class FeriadoDto(
    val date: String?,
    val title: String?,
    val type: String?,
    val inalienable: Boolean?
)