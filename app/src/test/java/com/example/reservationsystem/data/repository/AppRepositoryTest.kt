package com.example.reservationsystem.data.repository

import com.example.reservationsystem.assertLanza
import com.example.reservationsystem.data.local.dao.MovimientoDao
import com.example.reservationsystem.data.local.dao.ReservaDao
import com.example.reservationsystem.data.local.entity.MovimientoEntity
import com.example.reservationsystem.data.remote.AnulacionBody
import com.example.reservationsystem.data.remote.FinanzasApi
import com.example.reservationsystem.data.remote.MovimientoDto
import com.example.reservationsystem.data.remote.ObservacionBody
import com.example.reservationsystem.data.remote.ReservaBody
import com.example.reservationsystem.data.remote.ReservaDto
import com.example.reservationsystem.data.remote.ReservasApi
import com.example.reservationsystem.domain.auth.Rol
import com.example.reservationsystem.domain.auth.UsuarioSesion
import com.example.reservationsystem.domain.model.EstadoReserva
import com.example.reservationsystem.domain.model.TipoMovimiento
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.Response

class AppRepositoryTest {

    private val movimientoDao = mockk<MovimientoDao>(relaxed = true)
    private val reservaDao = mockk<ReservaDao>(relaxed = true)
    private val reservasApi = mockk<ReservasApi>()
    private val finanzasApi = mockk<FinanzasApi>()

    private val repositorio = AppRepository(
        movimientoDao = movimientoDao,
        reservaDao = reservaDao,
        reservasApi = reservasApi,
        finanzasApi = finanzasApi
    )

    private val vecino = UsuarioSesion("5", "Vecino", "v@demo.cl", Rol.VECINO)
    private val directiva = UsuarioSesion("6", "Directiva", "d@demo.cl", Rol.DIRECTIVA)
    private val tesoreria = UsuarioSesion("7", "Tesorería", "t@demo.cl", Rol.TESORERIA)
    private val admin = UsuarioSesion("1", "Admin", "a@demo.cl", Rol.ADMIN)

    private fun reservaDto(estado: String = "PENDIENTE") = ReservaDto(
        id = 10,
        usuarioId = 5,
        solicitanteNombre = "Vecino",
        dependenciaId = 3,
        dependenciaNombre = "Sede social",
        fecha = "2026-12-10",
        horaInicio = "15:00",
        horaFin = "18:00",
        motivo = "Cumpleaños",
        estado = estado,
        observacion = null,
        instruccionesPago = null,
        fechaCreacion = null,
        fechaActualizacion = null
    )

    private fun movimientoDto(
        tipo: String = "INGRESO",
        estado: String = "VIGENTE",
        motivoAnulacion: String? = null
    ) = MovimientoDto(
        id = 4,
        tipo = tipo,
        categoriaId = 9,
        categoriaNombre = "Arriendos",
        reservaId = 3,
        descripcion = "Arriendo sede",
        monto = 50000.0,
        fechaMovimiento = "2026-12-01",
        estado = estado,
        motivoAnulacion = motivoAnulacion,
        usuarioRegistroId = 7,
        fechaCreacion = null,
        fechaActualizacion = null
    )

    private val movimientoExistente = MovimientoEntity(
        id = 4,
        descripcion = "Arriendo sede",
        monto = 50000.0,
        tipo = TipoMovimiento.INGRESO,
        fecha = "2026-12-01",
        categoriaId = 9L,
        reservaId = 3L
    )

    // ---------------- Reservas ----------------

    @Test
    fun crearReservaEnviaLaClaveYElCuerpoYGuardaEnCache() = runTest {
        coEvery { reservasApi.crear(any(), any()) } returns Response.success(reservaDto())

        repositorio.crearReserva(
            usuario = vecino,
            dependenciaId = 3L,
            fecha = " 2026-12-10 ",
            horaInicio = "15:00",
            horaFin = "18:00",
            motivo = " Cumpleaños ",
            claveIdempotencia = "clave-1"
        )

        coVerify {
            reservasApi.crear(
                "clave-1",
                ReservaBody(3L, "2026-12-10", "15:00", "18:00", "Cumpleaños")
            )
        }
        coVerify {
            reservaDao.upsert(
                match {
                    it.id == 10 &&
                            it.estado == EstadoReserva.PENDIENTE &&
                            it.solicitanteId == "5"
                }
            )
        }
    }

    @Test
    fun unUsuarioSinPermisoNoLlegaAlServidorAlCrearReserva() = runTest {
        assertLanza<IllegalArgumentException> {
            repositorio.crearReserva(admin, 3L, "2026-12-10", "15:00", "18:00", "x", "k")
        }

        coVerify(exactly = 0) { reservasApi.crear(any(), any()) }
    }

    @Test
    fun refrescarMisReservasReemplazaSoloLasDelUsuario() = runTest {
        coEvery { reservasApi.mias() } returns Response.success(listOf(reservaDto()))

        repositorio.refrescarMisReservas(vecino)

        coVerify {
            reservaDao.reemplazarDeUsuario(
                "5",
                match { it.size == 1 && it[0].id == 10 }
            )
        }
    }

    @Test
    fun soloLaDirectivaPuedeResolverSolicitudes() = runTest {
        assertLanza<IllegalArgumentException> {
            repositorio.resolverSolicitud(10, AccionReserva.CONFIRMAR, null, vecino)
        }
        assertLanza<IllegalArgumentException> {
            repositorio.resolverSolicitud(10, AccionReserva.CONFIRMAR, null, tesoreria)
        }

        coVerify(exactly = 0) { reservasApi.confirmar(any(), any()) }
    }

    @Test
    fun confirmarActualizaElEstadoEnLaCache() = runTest {
        coEvery { reservasApi.confirmar(10L, any()) } returns
                Response.success(reservaDto(estado = "CONFIRMADA"))

        repositorio.resolverSolicitud(10, AccionReserva.CONFIRMAR, null, directiva)

        coVerify { reservasApi.confirmar(10L, ObservacionBody(null)) }
        coVerify { reservaDao.upsert(match { it.estado == EstadoReserva.CONFIRMADA }) }
    }

    @Test
    fun rechazarEnviaLaObservacionSinEspacios() = runTest {
        coEvery { reservasApi.rechazar(10L, any()) } returns
                Response.success(reservaDto(estado = "RECHAZADA"))

        repositorio.resolverSolicitud(
            10,
            AccionReserva.RECHAZAR,
            "  Sin cupo  ",
            directiva
        )

        coVerify { reservasApi.rechazar(10L, ObservacionBody("Sin cupo")) }
    }

    // ---------------- Movimientos ----------------

    @Test
    fun crearMovimientoUsaPostConLaClaveYDevuelveElIdDelServidor() = runTest {
        coEvery { finanzasApi.crearMovimiento("clave-m", any()) } returns
                Response.success(movimientoDto())

        val id = repositorio.guardarMovimiento(
            usuario = tesoreria,
            id = null,
            tipo = TipoMovimiento.INGRESO,
            descripcion = " Arriendo sede ",
            monto = 50000.0,
            fecha = "2026-12-01",
            claveIdempotencia = "clave-m"
        )

        assertEquals(4, id)
        coVerify {
            finanzasApi.crearMovimiento(
                "clave-m",
                match { it.descripcion == "Arriendo sede" && it.categoriaId == null }
            )
        }
    }

    @Test
    fun alEditarSeConservanCategoriaYReservaSiElTipoNoCambia() = runTest {
        coEvery { movimientoDao.getMovimientoById(4) } returns movimientoExistente
        coEvery { finanzasApi.actualizarMovimiento(4L, any()) } returns
                Response.success(movimientoDto())

        repositorio.guardarMovimiento(
            tesoreria, 4, TipoMovimiento.INGRESO, "Arriendo", 60000.0, "2026-12-01", "k"
        )

        coVerify {
            finanzasApi.actualizarMovimiento(
                4L,
                match { it.categoriaId == 9L && it.reservaId == 3L }
            )
        }
    }

    @Test
    fun alCambiarElTipoSeDescartaLaCategoriaPeroNoLaReserva() = runTest {
        coEvery { movimientoDao.getMovimientoById(4) } returns movimientoExistente
        coEvery { finanzasApi.actualizarMovimiento(4L, any()) } returns
                Response.success(movimientoDto(tipo = "GASTO"))

        repositorio.guardarMovimiento(
            tesoreria, 4, TipoMovimiento.GASTO, "Arriendo", 60000.0, "2026-12-01", "k"
        )

        coVerify {
            finanzasApi.actualizarMovimiento(
                4L,
                match { it.categoriaId == null && it.reservaId == 3L }
            )
        }
    }

    @Test
    fun anularRequierePermisoYGuardaElEstadoAnulado() = runTest {
        assertLanza<IllegalArgumentException> {
            repositorio.anularMovimiento(directiva, 4, "Duplicado")
        }
        coVerify(exactly = 0) { finanzasApi.anularMovimiento(any(), any()) }

        coEvery { finanzasApi.anularMovimiento(4L, any()) } returns
                Response.success(movimientoDto(estado = "ANULADO", motivoAnulacion = "Duplicado"))

        repositorio.anularMovimiento(tesoreria, 4, "  Duplicado ")

        coVerify { finanzasApi.anularMovimiento(4L, AnulacionBody("Duplicado")) }
        coVerify {
            movimientoDao.upsert(
                match { it.estado == "ANULADO" && it.motivoAnulacion == "Duplicado" }
            )
        }
    }
}