package com.example.reservationsystem.viewmodel

import com.example.reservationsystem.MainDispatcherRule
import com.example.reservationsystem.data.local.entity.MovimientoEntity
import com.example.reservationsystem.data.remote.ApiError
import com.example.reservationsystem.data.remote.ResumenDto
import com.example.reservationsystem.data.repository.AppRepository
import com.example.reservationsystem.data.repository.ComprobanteParaSubir
import com.example.reservationsystem.domain.auth.Rol
import com.example.reservationsystem.domain.auth.UsuarioSesion
import com.example.reservationsystem.domain.model.ResultadoOperacion
import com.example.reservationsystem.domain.model.TipoMovimiento
import com.example.reservationsystem.ui.screens.movimientos.MovimientoFormState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class MainViewModelMovimientoTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val repositorio = mockk<AppRepository>(relaxed = true)
    private val tesoreria = UsuarioSesion("7", "Tesorería", "t@demo.cl", Rol.TESORERIA)
    private val directiva = UsuarioSesion("6", "Directiva", "d@demo.cl", Rol.DIRECTIVA)

    private lateinit var viewModel: MainViewModel

    @Before
    fun preparar() {
        every { repositorio.getMovimientos() } returns flowOf(emptyList())
        every { repositorio.getReservas() } returns flowOf(emptyList())
        coEvery { repositorio.obtenerResumen() } returns
                ResumenDto(null, null, 50000.0, 0.0, 50000.0, emptyList())

        viewModel = MainViewModel(repositorio)
    }

    private fun formValido() = MovimientoFormState(
        descripcion = "Arriendo sede",
        monto = "50000",
        fecha = LocalDate.now().toString(),
        tipo = TipoMovimiento.INGRESO
    )

    private fun <T> ResultadoOperacion<T>.formularioOFalla(): T = when (this) {
        is ResultadoOperacion.Validacion -> formulario
        else -> throw AssertionError("Se esperaba Validacion pero fue $this")
    }

    private fun noSeLlamoAGuardar() {
        coVerify(exactly = 0) {
            repositorio.guardarMovimiento(any(), any(), any(), any(), any(), any(), any())
        }
    }

    @Test
    fun unaCuentaSinPermisoRecibeUnError() = runTest {
        val resultado = viewModel.guardarMovimiento(formValido(), directiva)

        assertTrue(resultado is ResultadoOperacion.Error)
        noSeLlamoAGuardar()
    }

    @Test
    fun datosInvalidosDevuelvenValidacionPorCampo() = runTest {
        val form = formValido().copy(descripcion = "", monto = "abc", fecha = "2026-13-45")

        val formulario = viewModel.guardarMovimiento(form, tesoreria).formularioOFalla()

        assertNotNull(formulario.descripcionError)
        assertNotNull(formulario.montoError)
        assertNotNull(formulario.fechaError)
        noSeLlamoAGuardar()
    }

    @Test
    fun montoCeroYFechaFuturaSonInvalidos() = runTest {
        val form = formValido().copy(
            monto = "0",
            fecha = LocalDate.now().plusDays(1).toString()
        )

        val formulario = viewModel.guardarMovimiento(form, tesoreria).formularioOFalla()

        assertNotNull(formulario.montoError)
        assertEquals("La fecha no puede ser futura.", formulario.fechaError)
        noSeLlamoAGuardar()
    }

    @Test
    fun unMovimientoValidoSeGuardaYAvisaAlUsuario() = runTest {
        coEvery {
            repositorio.guardarMovimiento(any(), any(), any(), any(), any(), any(), any())
        } returns 7
        val form = formValido()

        val resultado = viewModel.guardarMovimiento(form, tesoreria)

        assertTrue(resultado is ResultadoOperacion.Exito)
        coVerify {
            repositorio.guardarMovimiento(
                tesoreria, null, TipoMovimiento.INGRESO, "Arriendo sede",
                50000.0, form.fecha, form.claveIdempotencia
            )
        }
        coVerify(exactly = 0) {
            repositorio.adjuntarComprobante(any(), any(), any(), any())
        }
        assertEquals("Movimiento guardado correctamente.", viewModel.mensajeExitoMovimiento.value)
    }

    @Test
    fun elComprobanteSeSubeConElIdDelMovimientoCreado() = runTest {
        coEvery {
            repositorio.guardarMovimiento(any(), any(), any(), any(), any(), any(), any())
        } returns 7
        val foto = ComprobanteParaSubir(byteArrayOf(1, 2, 3), "foto.jpg")

        val resultado = viewModel.guardarMovimiento(formValido(), tesoreria, foto)

        assertTrue(resultado is ResultadoOperacion.Exito)
        coVerify { repositorio.adjuntarComprobante(tesoreria, 7, any(), "foto.jpg") }
    }

    @Test
    fun siFallaLaSubidaSeAvisaYNoSeMuestraElExito() = runTest {
        coEvery {
            repositorio.guardarMovimiento(any(), any(), any(), any(), any(), any(), any())
        } returns 7
        coEvery {
            repositorio.adjuntarComprobante(any(), any(), any(), any())
        } throws ApiError(500, "Servidor caído")
        val foto = ComprobanteParaSubir(byteArrayOf(1), "foto.jpg")

        val resultado = viewModel.guardarMovimiento(formValido(), tesoreria, foto)

        assertTrue(resultado is ResultadoOperacion.Error)
        assertTrue(
            (resultado as ResultadoOperacion.Error).mensaje.contains("comprobante no se pudo subir")
        )
        assertNull(viewModel.mensajeExitoMovimiento.value)
    }

    @Test
    fun anularLlamaAlRepositorioSoloConPermiso() = runTest {
        val movimiento = MovimientoEntity(
            id = 4,
            descripcion = "Compra",
            monto = 1000.0,
            tipo = TipoMovimiento.GASTO,
            fecha = "2026-12-01"
        )

        val sinPermiso = viewModel.anularMovimiento(movimiento, directiva, "Duplicado")
        assertTrue(sinPermiso is ResultadoOperacion.Error)
        coVerify(exactly = 0) { repositorio.anularMovimiento(any(), any(), any()) }

        val conPermiso = viewModel.anularMovimiento(movimiento, tesoreria, "Duplicado")
        assertTrue(conPermiso is ResultadoOperacion.Exito)
        coVerify { repositorio.anularMovimiento(tesoreria, 4, "Duplicado") }
        assertEquals("Movimiento anulado correctamente.", viewModel.mensajeExitoMovimiento.value)
    }
}