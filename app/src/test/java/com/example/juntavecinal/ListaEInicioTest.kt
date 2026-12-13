package com.example.juntavecinal

import com.example.juntavecinal.data.remote.FeriadoRemoto
import com.example.juntavecinal.data.remote.ReservaMovil
import com.example.juntavecinal.model.entity.Reserva
import com.example.juntavecinal.model.repository.CalendarioFeriados
import com.example.juntavecinal.model.repository.FeriadosRepository
import com.example.juntavecinal.model.repository.ReservaRepository
import com.example.juntavecinal.util.Fechas
import com.example.juntavecinal.viewmodel.EstadoFeriadosInicio
import com.example.juntavecinal.viewmodel.EstadoReservas
import com.example.juntavecinal.viewmodel.HomeViewModel
import com.example.juntavecinal.viewmodel.ReservaListViewModel
import com.example.juntavecinal.viewmodel.SessionManager
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class ListaEInicioTest : PruebaConSesion() {
    private val api = ReservasPrueba()
    private val cache = CachePrueba()
    // Se crea dentro de cada prueba (después de reemplazar Dispatchers.Main), porque
    // la lista empieza a observar la sesión apenas se construye el ViewModel.
    private val lista by lazy { ReservaListViewModel(ReservaRepository(cache, api)) }
    private val manana = Fechas.hoy().plusDays(1)

    private val asamblea = ReservaMovil(
        30, vecino.usuario.id, "Asamblea", Fechas.fechaPicker(manana), 600, 690,
        20, null, false, true, "PENDIENTE"
    )

    // ---------- Lista de reservas ----------

    @Test
    fun actualizarMuestraLasReservasDelServidorEnLaLista() = runTest(dispatcher) {
        SessionManager.iniciarSesion(vecino)
        api.lista = listOf(asamblea)
        backgroundScope.launch { lista.reservas.collect {} }
        lista.actualizar()
        testScheduler.advanceUntilIdle()
        val reserva = lista.reservas.value.single()
        assertEquals("Asamblea", reserva.nombre)
        assertEquals(manana.toString(), reserva.fecha)
        assertEquals("10:00" to "11:30", reserva.horaInicio to reserva.horaFin)
        assertEquals(EstadoReservas(), lista.estado.value)
        assertEquals(listOf(vecino.usuario.id), api.usuariosConsultados)
    }

    @Test
    fun cancelarDejaLaReservaComoCanceladaEnLaLista() = runTest(dispatcher) {
        SessionManager.iniciarSesion(vecino)
        api.lista = listOf(asamblea)
        backgroundScope.launch { lista.reservas.collect {} }
        lista.actualizar()
        testScheduler.advanceUntilIdle()
        lista.cancelar(lista.reservas.value.single())
        testScheduler.advanceUntilIdle()
        assertEquals("CANCELADA", lista.reservas.value.single().estado)
        assertEquals("Cancelada", lista.reservas.value.single().estadoVisible)
    }

    @Test
    fun sinConexionSeMuestraElErrorYTerminaLaCarga() = runTest(dispatcher) {
        SessionManager.iniciarSesion(vecino)
        api.error = IOException("Sin red")
        lista.actualizar()
        assertTrue(lista.estado.value.cargando)
        testScheduler.advanceUntilIdle()
        assertFalse(lista.estado.value.cargando)
        assertEquals("No se pudo conectar. Revisa la conexión e inténtalo de nuevo.", lista.estado.value.error)
    }

    @Test
    fun unaSesionVencidaAlActualizarCierraLaSesion() = runTest(dispatcher) {
        SessionManager.iniciarSesion(vecino)
        api.error = errorHttp(401, "Token vencido")
        lista.actualizar()
        testScheduler.advanceUntilIdle()
        assertNull(SessionManager.sesion.value)
        assertEquals("Tu sesión venció. Vuelve a iniciar sesión.", lista.estado.value.error)
    }

    @Test
    fun sinSesionNoSeConsultaAlServidor() = runTest(dispatcher) {
        backgroundScope.launch { lista.reservas.collect {} }
        lista.actualizar()
        testScheduler.advanceUntilIdle()
        assertTrue(api.usuariosConsultados.isEmpty())
        assertTrue(lista.reservas.value.isEmpty())
    }

    @Test
    fun soloElDuenoPuedeModificarUnaReservaActiva() {
        val propia = Reserva(1, vecino.usuario.id, "Taller", "2026-12-20", "10:00", "11:00",
            5, null, false, true, "CONFIRMADA")
        assertTrue(propia.modificablePor(vecino.usuario))
        assertFalse(propia.copy(usuarioId = 99).modificablePor(vecino.usuario))
        assertFalse(propia.copy(estado = "CANCELADA").modificablePor(vecino.usuario))
        assertEquals("Confirmada", propia.estadoVisible)
        assertEquals("Pendiente", propia.copy(estado = "PENDIENTE").estadoVisible)
        assertEquals("OTRO", propia.copy(estado = "OTRO").estadoVisible)
    }

    // ---------- Inicio y feriados ----------

    @Test
    fun inicioMuestraElProximoFeriadoNacional() = runTest(dispatcher) {
        val pasado = Fechas.hoy().minusDays(3)
        val proximo = Fechas.hoy().plusDays(5)
        val feriados = FeriadosPrueba(listOf(
            FeriadoRemoto(pasado.toString(), "Ya pasó", "Nacional"),
            FeriadoRemoto(proximo.toString(), "Fiestas Patrias", "Nacional"),
            FeriadoRemoto(Fechas.hoy().plusDays(1).toString(), "Solo regional", "Regional")
        ))
        val inicio = HomeViewModel(FeriadosRepository(feriados))
        inicio.consultarFeriados()
        assertTrue(inicio.feriados.value.cargando)
        testScheduler.advanceUntilIdle()
        assertEquals(EstadoFeriadosInicio(fecha = proximo, nombre = "Fiestas Patrias"), inicio.feriados.value)
    }

    @Test
    fun siLaApiDeFeriadosFallaElInicioQuedaSinFeriado() = runTest(dispatcher) {
        val feriados = FeriadosPrueba(emptyList()).apply { error = IOException("Sin red") }
        val inicio = HomeViewModel(FeriadosRepository(feriados))
        inicio.consultarFeriados()
        testScheduler.advanceUntilIdle()
        assertEquals(EstadoFeriadosInicio(), inicio.feriados.value)
    }

    @Test
    fun losFeriadosSeConsultanUnaSolaVez() = runTest(dispatcher) {
        val feriados = FeriadosPrueba(listOf(FeriadoRemoto(manana.toString(), "Feriado", "Nacional")))
        val repo = FeriadosRepository(feriados)
        repo.obtener()
        repo.obtener()
        assertEquals(1, feriados.consultas)
    }

    @Test
    fun unaRespuestaDeFeriadosIncompletaSeInformaComoError() = runTest(dispatcher) {
        val sinNombre = FeriadosRepository(FeriadosPrueba(listOf(FeriadoRemoto(manana.toString(), "", "Nacional"))))
        val sinFecha = FeriadosRepository(FeriadosPrueba(listOf(FeriadoRemoto("no-es-fecha", "X", "Nacional"))))
        val sinNacionales = FeriadosRepository(FeriadosPrueba(listOf(FeriadoRemoto(manana.toString(), "X", "Regional"))))
        assertTrue(sinNombre.obtener().isFailure)
        assertTrue(sinFecha.obtener().isFailure)
        assertTrue(sinNacionales.obtener().isFailure)
    }

    @Test
    fun elCalendarioSoloPermiteDiasNoFeriadosDeLosAniosQueCubre() {
        val dieciocho = LocalDate.of(2026, 9, 18)
        val calendario = CalendarioFeriados(mapOf(dieciocho to "Independencia"))
        assertTrue(calendario.cubre(2026))
        assertFalse(calendario.cubre(2027))
        assertFalse(calendario.permite(dieciocho))
        assertTrue(calendario.permite(LocalDate.of(2026, 9, 17)))
        assertFalse(calendario.permite(LocalDate.of(2027, 3, 1)))
        assertEquals(dieciocho, calendario.proximo(LocalDate.of(2026, 1, 1))?.key)
        assertNull(calendario.proximo(LocalDate.of(2026, 9, 19)))
    }
}
