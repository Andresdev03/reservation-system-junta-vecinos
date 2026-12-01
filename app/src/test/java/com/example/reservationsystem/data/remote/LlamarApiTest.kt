package com.example.reservationsystem.data.remote

import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class LlamarApiTest {

    private fun json(texto: String): ResponseBody =
        texto.toResponseBody("application/json".toMediaType())

    private suspend fun <T> capturarError(
        bloque: suspend () -> Response<T>
    ): ApiError {
        try {
            llamarApi(bloque)
        } catch (e: ApiError) {
            return e
        }

        throw AssertionError("Se esperaba un ApiError")
    }

    @Test
    fun respuestaExitosaDevuelveElCuerpo() = runTest {
        val resultado = llamarApi { Response.success("ok") }

        assertEquals("ok", resultado)
    }

    @Test
    fun errorDelServidorConservaMensajeEstadoYCampos() = runTest {
        val error = capturarError<String> {
            Response.error(
                409,
                json(
                    """{"status":409,"mensaje":"El horario se solapa","campos":{"fecha":"Fecha inválida"}}"""
                )
            )
        }

        assertEquals(409, error.status)
        assertEquals("El horario se solapa", error.message)
        assertEquals("Fecha inválida", error.campos["fecha"])
    }

    @Test
    fun errorSinCuerpoUsaUnMensajeSegunElCodigo() = runTest {
        val sesion = capturarError<String> { Response.error(401, json("")) }
        val permisos = capturarError<String> { Response.error(403, json("")) }
        val servidor = capturarError<String> { Response.error(500, json("")) }

        assertTrue(sesion.message!!.contains("sesión"))
        assertTrue(permisos.message!!.contains("permisos"))
        assertTrue(servidor.message!!.contains("servidor"))
    }

    @Test
    fun errorDeRedSeTraduceAUnMensajeAmigable() = runTest {
        val error = capturarError<String> { throw IOException("sin red") }

        assertEquals(0, error.status)
        assertTrue(error.message!!.startsWith("No se pudo conectar"))
    }

    @Test
    fun respuestaExitosaSinCuerpoSeTrataComoError() = runTest {
        val error = capturarError<String?> { Response.success(null) }

        assertEquals(200, error.status)
    }
}