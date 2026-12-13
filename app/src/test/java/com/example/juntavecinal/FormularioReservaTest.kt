package com.example.juntavecinal

import com.example.juntavecinal.data.remote.FeriadoRemoto
import com.example.juntavecinal.model.repository.FeriadosRepository
import com.example.juntavecinal.model.repository.ReservaRepository
import com.example.juntavecinal.util.Fechas
import com.example.juntavecinal.viewmodel.ReservaFormViewModel
import com.example.juntavecinal.viewmodel.SessionManager
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class FormularioReservaTest : PruebaConSesion() {
    private val fecha = Fechas.hoy().plusDays(2)
    private val otroDia = if (fecha.dayOfYear == 1) fecha.plusDays(1) else fecha.minusDays(1)
    private val api = ReservasPrueba()
    private val feriados = FeriadosPrueba(listOf(FeriadoRemoto(otroDia.toString(), "Festivo", "Nacional")))
    private val vm = ReservaFormViewModel(ReservaRepository(CachePrueba(), api), FeriadosRepository(feriados))

    private fun completarFormulario(dia: LocalDate = fecha) {
        SessionManager.iniciarSesion(vecino)
        vm.actualizarNombre("Asamblea")
        vm.actualizarFechaTexto(Fechas.formatearFecha(dia))
        vm.actualizarHoraInicioTexto("0930")
        vm.actualizarHoraFinTexto("1100")
        vm.actualizarAsistentes("50")
        vm.actualizarAceptaReglamento(true)
    }

    @Test
    fun moverElInicioHastaLaHoraDeTerminoInvalidaElHorario() {
        vm.actualizarHoraInicioTexto("1000")
        vm.actualizarHoraFinTexto("1100")
        assertNull(vm.errores.value.horaFin)
        vm.actualizarHoraInicioTexto("1100")
        assertEquals("Debe ser posterior a la hora de inicio", vm.errores.value.horaFin)
    }

    @Test
    fun corregirElAforoDe51A50HabilitaElFormulario() {
        completarFormulario()
        vm.actualizarAsistentes("51")
        assertFalse(vm.validarFormulario())
        assertNotNull(vm.errores.value.asistentes)
        vm.actualizarAsistentes("50")
        assertTrue(vm.validarFormulario())
    }

    @Test
    fun sinAceptarElReglamentoNoSeSolicitaElSalon() = runTest(dispatcher) {
        completarFormulario()
        vm.actualizarAceptaReglamento(false)
        vm.guardar()
        testScheduler.advanceUntilIdle()
        assertNotNull(vm.errores.value.aceptaReglamento)
        assertTrue(api.solicitudes.isEmpty())
    }

    @Test
    fun unFeriadoEscritoAManoTambienBloqueaElEnvio() = runTest(dispatcher) {
        completarFormulario(otroDia)
        vm.guardar()
        testScheduler.advanceUntilIdle()
        assertTrue(vm.errores.value.fecha.orEmpty().contains("Festivo"))
        assertTrue(api.solicitudes.isEmpty())
    }

    @Test
    fun alReservarSeEnvianElVecinoYElHorarioElegidos() = runTest(dispatcher) {
        completarFormulario()
        vm.guardar()
        testScheduler.advanceUntilIdle()
        val enviada = api.solicitudes.single()
        assertEquals(vecino.usuario.id, enviada.usuarioId)
        assertEquals(Fechas.fechaPicker(fecha), enviada.fecha)
        assertEquals(570 to 660, enviada.horaInicioMin to enviada.horaFinMin)
    }
}
