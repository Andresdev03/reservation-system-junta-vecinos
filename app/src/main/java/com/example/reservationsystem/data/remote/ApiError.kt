package com.example.reservationsystem.data.remote

import com.google.gson.Gson
import com.google.gson.JsonParseException
import retrofit2.Response
import java.io.IOException

class ApiError(
    val status: Int,
    mensaje: String,
    val campos: Map<String, String> = emptyMap()
) : Exception(mensaje)

private data class ErrorDto(
    val status: Int?,
    val mensaje: String?,
    val campos: Map<String, String>?
)

suspend fun <T> llamarApi(bloque: suspend () -> Response<T>): T {
    val respuesta = try {
        bloque()
    } catch (e: IOException) {
        throw ApiError(
            0,
            "No se pudo conectar con el servidor. Verifica que los servicios estén en ejecución."
        )
    } catch (e: JsonParseException) {
        throw ApiError(0, "El servidor envió una respuesta inesperada.")
    }

    if (respuesta.isSuccessful) {
        return respuesta.body()
            ?: throw ApiError(respuesta.code(), "El servidor envió una respuesta vacía.")
    }

    val cuerpo = try {
        respuesta.errorBody()?.string()
    } catch (e: IOException) {
        null
    }

    val dto = try {
        Gson().fromJson(cuerpo, ErrorDto::class.java)
    } catch (e: JsonParseException) {
        null
    }

    val mensaje = dto?.mensaje?.takeIf { it.isNotBlank() } ?: when (respuesta.code()) {
        401 -> "Tu sesión no es válida. Inicia sesión nuevamente."
        403 -> "Tu cuenta no tiene permisos para esta operación."
        404 -> "No se encontró el recurso solicitado."
        in 500..599 -> "El servidor no pudo completar la operación."
        else -> "No se pudo completar la operación."
    }

    throw ApiError(respuesta.code(), mensaje, dto?.campos.orEmpty())
}