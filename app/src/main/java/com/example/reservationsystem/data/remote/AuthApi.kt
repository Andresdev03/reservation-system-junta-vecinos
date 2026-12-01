package com.example.reservationsystem.data.remote

import com.example.reservationsystem.domain.auth.Permiso
import com.example.reservationsystem.domain.auth.Rol
import com.example.reservationsystem.domain.auth.UsuarioSesion
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApi {
    @POST("api/v1/auth/login")
    suspend fun login(@Body body: LoginBody): Response<AuthRespuesta>

    @POST("api/v1/auth/registro")
    suspend fun registro(@Body body: RegistroBody): Response<AuthRespuesta>

    @POST("api/v1/auth/recuperacion")
    suspend fun recuperacion(@Body body: RecuperacionBody): Response<MensajeRespuesta>

    @POST("api/v1/auth/logout")
    suspend fun logout(): Response<Unit>
}

data class LoginBody(val email: String, val password: String)

data class RegistroBody(
    val nombre: String,
    val email: String,
    val telefono: String?,
    val password: String
)

data class RecuperacionBody(val email: String)
data class MensajeRespuesta(val mensaje: String?)

data class UsuarioDto(
    val id: Long,
    val nombre: String,
    val email: String,
    val telefono: String?,
    val rol: String,
    val rolNombre: String?,
    val permisos: List<String>?,
    val activo: Boolean
)

data class AuthRespuesta(
    val accessToken: String,
    val tokenType: String?,
    val expiraEn: String?,
    val usuario: UsuarioDto
)

fun UsuarioDto.aSesion(): UsuarioSesion {
    val rolApp = runCatching { Rol.valueOf(rol) }.getOrDefault(Rol.VECINO)
    val permisosApp = permisos.orEmpty()
        .mapNotNull { runCatching { Permiso.valueOf(it) }.getOrNull() }
        .toSet()

    return UsuarioSesion(
        id = id.toString(),
        nombre = nombre,
        correo = email,
        rol = rolApp,
        permisos = permisosApp
    )
}