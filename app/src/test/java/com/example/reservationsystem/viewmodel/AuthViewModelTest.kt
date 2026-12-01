package com.example.reservationsystem.viewmodel

import com.example.reservationsystem.MainDispatcherRule
import com.example.reservationsystem.data.auth.AuthRepository
import com.example.reservationsystem.data.remote.ApiError
import com.example.reservationsystem.domain.auth.Rol
import com.example.reservationsystem.domain.auth.UsuarioSesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AuthViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val repositorio = mockk<AuthRepository>()
    private val usuario = UsuarioSesion("2", "Ana", "ana@demo.cl", Rol.VECINO)

    private lateinit var viewModel: AuthViewModel

    @Before
    fun preparar() {
        viewModel = AuthViewModel(repositorio)
    }

    @Test
    fun unCorreoInvalidoNoLlamaAlServidor() {
        viewModel.iniciarSesion("correo-malo", "Demo12345!")

        val estado = viewModel.uiState.value
        assertNotNull(estado.errores["correo"])
        assertNull(estado.usuario)
        coVerify(exactly = 0) { repositorio.iniciarSesion(any(), any()) }
    }

    @Test
    fun unLoginCorrectoGuardaLaSesion() {
        coEvery { repositorio.iniciarSesion("ana@demo.cl", "Demo12345!") } returns usuario

        viewModel.iniciarSesion("ana@demo.cl", "Demo12345!")

        val estado = viewModel.uiState.value
        assertEquals(usuario, estado.usuario)
        assertFalse(estado.cargando)
    }

    @Test
    fun losErroresPorCampoDelServidorSeAsignanALosCamposDeLaPantalla() {
        coEvery { repositorio.iniciarSesion(any(), any()) } throws ApiError(
            400,
            "Hay datos inválidos.",
            mapOf("email" to "Ingresa un correo válido.", "password" to "Ingresa tu contraseña.")
        )

        viewModel.iniciarSesion("ana@demo.cl", "Demo12345!")

        val estado = viewModel.uiState.value
        assertEquals("Hay datos inválidos.", estado.mensaje)
        assertEquals("Ingresa un correo válido.", estado.errores["correo"])
        assertEquals("Ingresa tu contraseña.", estado.errores["clave"])
        assertNull(estado.usuario)
    }

    @Test
    fun elRegistroExigeConfirmarLaContrasena() {
        viewModel.registrar("Ana", "ana@demo.cl", "Demo12345!", "otra-clave")

        assertTrue(viewModel.uiState.value.errores.containsKey("confirmacion"))
        coVerify(exactly = 0) { repositorio.registrar(any(), any(), any()) }
    }
}