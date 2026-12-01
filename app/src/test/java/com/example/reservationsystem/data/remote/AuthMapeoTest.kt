package com.example.reservationsystem.data.remote

import com.example.reservationsystem.domain.auth.Permiso
import com.example.reservationsystem.domain.auth.Rol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthMapeoTest {

    private fun dto(rol: String, permisos: List<String>?) = UsuarioDto(
        id = 2L,
        nombre = "Ana",
        email = "ana@demo.cl",
        telefono = null,
        rol = rol,
        rolNombre = null,
        permisos = permisos,
        activo = true
    )

    @Test
    fun elIdNumericoDelServidorSeConvierteATexto() {
        val sesion = dto("VECINO", listOf("VER_INICIO")).aSesion()

        assertEquals("2", sesion.id)
        assertEquals("ana@demo.cl", sesion.correo)
        assertEquals(Rol.VECINO, sesion.rol)
    }

    @Test
    fun usaLosPermisosDelServidorEIgnoraLosQueLaAppNoConoce() {
        val sesion = dto(
            "TESORERIA",
            listOf("VER_INICIO", "GESTIONAR_MOVIMIENTOS", "VER_CALENDARIO")
        ).aSesion()

        assertEquals(
            setOf(Permiso.VER_INICIO, Permiso.GESTIONAR_MOVIMIENTOS),
            sesion.permisos
        )
        assertTrue(sesion.tienePermiso(Permiso.GESTIONAR_MOVIMIENTOS))
    }

    @Test
    fun unRolDesconocidoSeTrataComoVecino() {
        val sesion = dto("SUPERUSUARIO", listOf("VER_INICIO")).aSesion()

        assertEquals(Rol.VECINO, sesion.rol)
    }

    @Test
    fun sinPermisosDelServidorNoSeOtorgaNinguno() {
        val sesion = dto("DIRECTIVA", null).aSesion()

        assertTrue(sesion.permisos.isEmpty())
        assertFalse(sesion.tienePermiso(Permiso.GESTIONAR_RESERVAS))
    }
}