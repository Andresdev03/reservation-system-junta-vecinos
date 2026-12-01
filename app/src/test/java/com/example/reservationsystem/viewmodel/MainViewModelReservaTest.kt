package com.example.reservationsystem.viewmodel

import com.example.reservationsystem.MainDispatcherRule
import com.example.reservationsystem.assertLanza
import com.example.reservationsystem.data.remote.ApiError
import com.example.reservationsystem.data.repository.AppRepository
import com.example.reservationsystem.domain.auth.Rol
import com.example.reservationsystem.domain.auth.UsuarioSesion
import com.example.reservationsystem.ui.screens.reservas.ReservaFormState
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class MainViewModelReservaTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private val repositorio = mockk<AppRepository>(relaxed = true)
    private val vecino = UsuarioSesion("5", "Vecino", "v@demo.cl", Rol.VECINO)
    private val admin = UsuarioSesion("1", "Admin", "a@demo.cl", Rol.ADMIN)

    private lateinit var viewModel: MainViewModel

    @Before
    fun preparar() {
        every { repositorio.getMovimientos() } returns flowOf(emptyList())
        every { repositorio.getReservas() } returns flowOf(emptyList())
        viewModel = MainViewModel(repositorio)
    }

    private fun formValido() = ReservaFormState(
        solicitante = "Vecino",
        dependenciaId = 3L,
        dependenciaNombre = "Sede social",
        fecha = LocalDate.now().plusDays(1).toString(),
        horaInicio = "15:00",
        horaFin = "18:00",
        motivo = "Cumpleaños"
    )

    private fun noSeLlamoACrear() {
        coVerify(exactly = 0) {
            repositorio.crearReserva(any(), any(), any(), any(), any(), any(), any())
        }
    }

    @Test
    fun sinDependenciaNiMotivoMarcaErroresYNoLlamaAlServidor() = runTest {
        val form = formValido().copy(dependenciaId = null, motivo = "  ")

        val resultado = viewModel.guardarReserva(form, vecino)

        assertNotNull(resultado.dependenciaError)
        assertNotNull(resultado.motivoError)
        assertTrue(resultado.tieneErrores)
        noSeLlamoACrear()
    }

    @Test
    fun unaFechaPasadaEsInvalida() = runTest {
        val form = formValido().copy(fecha = LocalDate.now().minusDays(1).toString())

        val resultado = viewModel.guardarReserva(form, vecino)

        assertNotNull(resultado.fechaError)
        noSeLlamoACrear()
    }

    @Test
    fun elHorarioDebeEstarEntreLas0800YLas2300() = runTest {
        val form = formValido().copy(horaInicio = "07:00", horaFin = "23:30")

        val resultado = viewModel.guardarReserva(form, vecino)

        assertNotNull(resultado.horaInicioError)
        assertNotNull(resultado.horaFinError)
        noSeLlamoACrear()
    }

    @Test
    fun laHoraDeFinDebeSerPosteriorALaDeInicio() = runTest {
        val form = formValido().copy(horaInicio = "15:00", horaFin = "15:00")

        val resultado = viewModel.guardarReserva(form, vecino)

        assertNotNull(resultado.horaFinError)
        noSeLlamoACrear()
    }

    @Test
    fun unaReservaValidaSeEnviaYReiniciaElFormulario() = runTest {
        val form = formValido()

        val resultado = viewModel.guardarReserva(form, vecino)

        assertFalse(resultado.tieneErrores)
        assertEquals("", resultado.fecha)
        coVerify {
            repositorio.crearReserva(
                vecino, 3L, form.fecha, "15:00", "18:00", "Cumpleaños", form.claveIdempotencia
            )
        }
        assertEquals("Reserva creada correctamente", viewModel.mensajeExito.value)
    }

    @Test
    fun unConflictoDeHorarioSeMuestraEnElFormularioYCambiaLaClave() = runTest {
        val form = formValido()
        coEvery {
            repositorio.crearReserva(any(), any(), any(), any(), any(), any(), any())
        } throws ApiError(409, "El horario se solapa con una reserva existente")

        val resultado = viewModel.guardarReserva(form, vecino)

        assertEquals("El horario se solapa con una reserva existente", resultado.duplicidadError)
        assertNotEquals(form.claveIdempotencia, resultado.claveIdempotencia)
        assertEquals("Cumpleaños", resultado.motivo)
    }

    @Test
    fun unErrorDeRedSePropagaParaMostrarElMensaje() = runTest {
        coEvery {
            repositorio.crearReserva(any(), any(), any(), any(), any(), any(), any())
        } throws ApiError(0, "No se pudo conectar con el servidor.")

        val error = assertLanza<ApiError> {
            viewModel.guardarReserva(formValido(), vecino)
        }

        assertEquals(0, error.status)
        assertNull(viewModel.mensajeExito.value)
    }

    @Test
    fun unaCuentaSinPermisoNoPuedeSolicitarReservas() = runTest {
        assertLanza<IllegalArgumentException> {
            viewModel.guardarReserva(formValido(), admin)
        }

        noSeLlamoACrear()
    }
}