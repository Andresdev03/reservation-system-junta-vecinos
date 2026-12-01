package com.example.reservationsystem.data.auth

import com.example.reservationsystem.data.remote.ApiClient
import com.example.reservationsystem.data.remote.ApiError
import com.example.reservationsystem.data.remote.AuthApi
import com.example.reservationsystem.data.remote.AuthRespuesta
import com.example.reservationsystem.data.remote.LoginBody
import com.example.reservationsystem.data.remote.RecuperacionBody
import com.example.reservationsystem.data.remote.RegistroBody
import com.example.reservationsystem.data.remote.SessionStore
import com.example.reservationsystem.data.remote.aSesion
import com.example.reservationsystem.data.remote.llamarApi
import com.example.reservationsystem.domain.auth.UsuarioSesion

class RemoteAuthRepository(
    private val api: AuthApi = ApiClient.authApi
) : AuthRepository {

    override suspend fun iniciarSesion(correo: String, clave: String): UsuarioSesion {
        val respuesta = llamarApi { api.login(LoginBody(correo.trim(), clave)) }
        return abrirSesion(respuesta)
    }

    override suspend fun registrar(
        nombre: String,
        correo: String,
        clave: String
    ): UsuarioSesion {
        val respuesta = llamarApi {
            api.registro(RegistroBody(nombre.trim(), correo.trim(), null, clave))
        }
        return abrirSesion(respuesta)
    }

    override suspend fun solicitarRecuperacion(correo: String): String {
        val respuesta = llamarApi { api.recuperacion(RecuperacionBody(correo.trim())) }
        return respuesta.mensaje ?: "Solicitud registrada."
    }

    override suspend fun cerrarSesion() {
        try {
            llamarApi { api.logout() }
        } catch (e: ApiError) {
            // El token se descarta igualmente.
        } finally {
            SessionStore.cerrar()
        }
    }

    private fun abrirSesion(respuesta: AuthRespuesta): UsuarioSesion {
        SessionStore.iniciar(respuesta.accessToken)
        return respuesta.usuario.aSesion()
    }
}