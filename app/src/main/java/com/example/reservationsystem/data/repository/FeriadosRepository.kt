package com.example.reservationsystem.data.repository

import com.example.reservationsystem.data.remote.ApiClient
import com.example.reservationsystem.data.remote.ApiError
import com.example.reservationsystem.data.remote.FeriadosApi
import com.example.reservationsystem.data.remote.llamarApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class FeriadosRepository(
    private val api: FeriadosApi = ApiClient.feriadosApi
) {
    private val cache = mutableMapOf<Int, Map<String, String>>()
    private val mutex = Mutex()

    /** Devuelve el nombre del feriado para "yyyy-MM-dd", o null si no lo es o no se pudo consultar. */
    suspend fun nombreDeFeriado(fecha: String): String? {
        val anio = fecha.take(4).toIntOrNull() ?: return null

        val mapa = mutex.withLock {
            cache[anio] ?: cargar(anio)?.also { cache[anio] = it }
        } ?: return null

        return mapa[fecha]
    }

    private suspend fun cargar(anio: Int): Map<String, String>? {
        return try {
            llamarApi { api.feriados(anio) }
                .data.orEmpty()
                .mapNotNull { f ->
                    val fecha = f.date
                    val titulo = f.title
                    if (fecha != null && titulo != null) fecha to titulo else null
                }
                .toMap()
        } catch (e: CancellationException) {
            throw e
        } catch (e: ApiError) {
            null
        }
    }
}