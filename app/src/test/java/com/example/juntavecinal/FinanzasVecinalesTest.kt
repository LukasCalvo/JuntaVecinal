package com.example.juntavecinal

import com.example.juntavecinal.data.remote.*
import com.example.juntavecinal.model.repository.FinanzasRepository
import com.example.juntavecinal.viewmodel.*
import java.math.BigDecimal
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class FinanzasVecinalesTest : PruebaConSesion() {
    private val api = FinanzasPrueba()
    private val repo = FinanzasRepository(api)
    private val vm = FinanzasViewModel(repo)
    private val tesorera = Sesion("token-tesoreria", Perfil(5, "Luz", Rol.TESORERO))

    @Test
    fun elReporteDeFebreroBisiestoIncluyeElDia29() = runTest {
        repo.consultar(tesorera, YearMonth.of(2028, 2))
        assertEquals("2028-02-01" to "2028-02-29", api.periodo)
    }

    @Test
    fun elListadoIncluyeLosMovimientosDeLaUltimaPagina() = runTest {
        val cuota = Movimiento(11, TipoMovimiento.INGRESO, "Cuotas", "Abril", BigDecimal.TEN, "2026-04-01")
        api.lista = listOf(cuota, cuota.copy(id = 12), cuota.copy(id = 13))
        val datos = repo.consultar(tesorera, YearMonth.of(2026, 4))
        assertEquals(listOf(11L, 12L, 13L), datos.movimientos.map { it.id })
    }

    @Test
    fun secretariaConsultaElResumenSinSolicitarCuotasParaCobro() = runTest {
        val secretaria = Sesion("token-secretaria", Perfil(9, "Paz", Rol.SECRETARIO))
        val datos = repo.consultar(secretaria, YearMonth.of(2026, 4))
        assertEquals(BigDecimal("9"), datos.resumen.saldo)
        assertEquals(0, api.consultasDeCuotas)
    }

    @Test
    fun unEgresoConComaDecimalConservaSuValorAlEnviarse() = runTest(dispatcher) {
        SessionManager.iniciarSesion(tesorera)
        val gasto = FormularioMovimiento(TipoMovimiento.EGRESO, "Servicios", "Agua", "15,25", "2025-01-15")
        vm.guardarMovimiento(gasto) {}
        testScheduler.advanceUntilIdle()
        assertEquals(DatosMovimiento(TipoMovimiento.EGRESO, "Servicios", "Agua",
            BigDecimal("15.25"), "2025-01-15"), api.datosMovimiento)
    }

    @Test
    fun pagarElSaldoExactoEnviaElIdDeLaCuotaYElMontoCompleto() = runTest(dispatcher) {
        SessionManager.iniciarSesion(tesorera)
        vm.actualizar()
        testScheduler.advanceUntilIdle()
        vm.registrarPago(FormularioPago(3, "3000", "Transferencia")) {}
        testScheduler.advanceUntilIdle()
        assertEquals(DatosPago(3, BigDecimal("3000"), "Transferencia"), api.datosPago)
    }
}
