package com.example.juntavecinal

import com.example.juntavecinal.model.entity.Reserva
import com.example.juntavecinal.model.entity.ReservaCache
import com.example.juntavecinal.model.repository.FeriadosRepository
import com.example.juntavecinal.model.repository.ReservaRepository
import com.example.juntavecinal.viewmodel.HomeViewModel
import java.io.IOException
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class ReservasDelVecinoTest : PruebaConSesion() {
    private val api = ReservasPrueba()
    private val cache = CachePrueba()
    private val repo = ReservaRepository(cache, api)
    private val inicio = HomeViewModel(FeriadosRepository(FeriadosPrueba(emptyList())))
    private val ahora = LocalDateTime.parse("2026-11-24T11:00")
    private val taller = Reserva(23, vecino.usuario.id, "Taller", "2026-11-24", "10:30", "12:00",
        8, "Con mesas", true, true, "CONFIRMADA")

    @Test
    fun inicioMuestraSoloLasReservasDeLaCuentaActiva() {
        val ajena = taller.copy(id = 24, usuarioId = 99)
        val visibles = inicio.proximas(listOf(ajena, taller), vecino.usuario.id, ahora)
        assertEquals(listOf(taller), visibles)
    }

    @Test
    fun inicioRetiraLaReservaJustoCuandoTermina() {
        val terminada = taller.copy(horaFin = "11:00")
        val enCurso = taller.copy(id = 24, horaFin = "11:01")
        val visibles = inicio.proximas(listOf(terminada, enCurso), vecino.usuario.id, ahora)
        assertEquals(listOf(enCurso), visibles)
    }

    @Test
    fun actualizarUnaCuentaVaciaConservaLasReservasDeLaOtraCuenta() = runTest {
        val ajena = taller.copy(id = 24, usuarioId = 99)
        cache.guardar(listOf(ReservaCache(7, taller), ReservaCache(99, ajena)))
        repo.actualizar(vecino)
        assertTrue(repo.observar(7).first().isEmpty())
        assertEquals(listOf(ajena), repo.observar(99).first())
    }

    @Test
    fun reprogramarConservaLosDetallesDeLaActividadEnLaLista() = runTest {
        repo.editar(vecino, taller, "2026-11-26", "15:00", "16:00")
        val esperada = taller.copy(fecha = "2026-11-26", horaInicio = "15:00",
            horaFin = "16:00", estado = "PENDIENTE")
        assertEquals(taller.id, api.ultimoEditado)
        assertEquals(listOf(esperada), repo.observar(vecino.usuario.id).first())
    }

    @Test
    fun unaCancelacionRechazadaPorElServidorConservaLaReservaConfirmada() = runTest {
        cache.guardar(listOf(ReservaCache(vecino.usuario.id, taller)))
        api.error = IOException("Sin conexión")
        val resultado = runCatching { repo.cancelar(vecino, taller.id) }
        assertTrue(resultado.exceptionOrNull() is IOException)
        assertEquals(listOf(taller), repo.observar(vecino.usuario.id).first())
    }
}
