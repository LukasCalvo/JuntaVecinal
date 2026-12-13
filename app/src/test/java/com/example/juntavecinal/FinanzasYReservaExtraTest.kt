package com.example.juntavecinal

import com.example.juntavecinal.data.remote.*
import com.example.juntavecinal.model.entity.Reserva
import com.example.juntavecinal.model.repository.FeriadosRepository
import com.example.juntavecinal.model.repository.FinanzasRepository
import com.example.juntavecinal.model.repository.ReservaRepository
import com.example.juntavecinal.util.Fechas
import com.example.juntavecinal.viewmodel.*
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class FinanzasYReservaExtraTest : PruebaConSesion() {

    // ---------- Finanzas ----------

    private val finanzasApi = FinanzasPrueba()
    private val finanzas = FinanzasViewModel(FinanzasRepository(finanzasApi))
    private val tesorera = Sesion("token-tesoreria", Perfil(5, "Luz", Rol.TESORERO))
    private val errorMovimiento = "Indica una categoría, una descripción, una fecha y un monto válido."
    private val errorPago =
        "Selecciona una cuota, indica el medio de pago e ingresa un monto que no supere el saldo pendiente."

    @Test
    fun cambiarDeMesConsultaElNuevoPeriodo() = runTest(dispatcher) {
        SessionManager.iniciarSesion(tesorera)
        val mes = finanzas.estado.value.mes
        finanzas.cambiarMes(-1)
        testScheduler.advanceUntilIdle()
        val anterior = mes.minusMonths(1)
        assertEquals(anterior, finanzas.estado.value.mes)
        assertEquals(anterior.atDay(1).toString() to anterior.atEndOfMonth().toString(), finanzasApi.periodo)
        assertNotNull(finanzas.estado.value.datos)
        assertFalse(finanzas.estado.value.cargando)
    }

    @Test
    fun unMovimientoIncompletoNoSeEnvia() = runTest(dispatcher) {
        SessionManager.iniciarSesion(tesorera)
        finanzas.guardarMovimiento(FormularioMovimiento(categoria = "", descripcion = "Luz", monto = "100")) {
            fail("No debía guardar")
        }
        assertEquals(errorMovimiento, finanzas.estado.value.error)
        finanzas.limpiarError()
        assertNull(finanzas.estado.value.error)
        assertNull(finanzasApi.datosMovimiento)
    }

    @Test
    fun montosYFechasInvalidosSeRechazan() = runTest(dispatcher) {
        SessionManager.iniciarSesion(tesorera)
        val base = FormularioMovimiento(categoria = "Luz", descripcion = "Boleta", monto = "100", fecha = "2025-01-10")
        val invalidos = listOf(
            base.copy(monto = "0"),
            base.copy(monto = "10.555"),
            base.copy(monto = "abc"),
            base.copy(fecha = Fechas.hoy().plusDays(1).toString()),
            base.copy(fecha = "10/01/2025")
        )
        invalidos.forEach { form ->
            finanzas.limpiarError()
            finanzas.guardarMovimiento(form) { fail("No debía guardar $form") }
            assertEquals(errorMovimiento, finanzas.estado.value.error)
        }
        assertNull(finanzasApi.datosMovimiento)
    }

    @Test
    fun guardarUnMovimientoAvisaYRecargaElResumen() = runTest(dispatcher) {
        SessionManager.iniciarSesion(tesorera)
        var avisado = false
        finanzas.guardarMovimiento(FormularioMovimiento(TipoMovimiento.INGRESO, "Cuotas", "Abril", "5000", "2025-04-01")) {
            avisado = true
        }
        testScheduler.advanceUntilIdle()
        assertTrue(avisado)
        assertNotNull(finanzas.estado.value.datos)
        assertEquals("Ingreso", TipoMovimiento.INGRESO.etiqueta)
    }

    @Test
    fun unErrorDelServidorAlGuardarSeMuestra() = runTest(dispatcher) {
        SessionManager.iniciarSesion(tesorera)
        finanzasApi.error = errorHttp(403, "Prohibido")
        finanzas.guardarMovimiento(FormularioMovimiento(categoria = "Luz", descripcion = "Boleta", monto = "100", fecha = "2025-01-10")) {
            fail("No debía avisar")
        }
        testScheduler.advanceUntilIdle()
        assertEquals("Tu cuenta no tiene permiso para esta acción.", finanzas.estado.value.error)
        assertFalse(finanzas.estado.value.cargando)
    }

    @Test
    fun unPagoMayorAlSaldoOSinMedioNoSeEnvia() = runTest(dispatcher) {
        SessionManager.iniciarSesion(tesorera)
        finanzas.actualizar()
        testScheduler.advanceUntilIdle()
        listOf(
            FormularioPago(3, "3001", "Efectivo"),
            FormularioPago(3, "1000", ""),
            FormularioPago(99, "1000", "Efectivo"),
            FormularioPago(null, "1000", "Efectivo")
        ).forEach { form ->
            finanzas.registrarPago(form) { fail("No debía pagar $form") }
            assertEquals(errorPago, finanzas.estado.value.error)
        }
        assertNull(finanzasApi.datosPago)
    }

    @Test
    fun sinSesionFinanzasNoConsulta() = runTest(dispatcher) {
        finanzas.actualizar()
        testScheduler.advanceUntilIdle()
        assertNull(finanzasApi.periodo)
        assertFalse(finanzas.estado.value.cargando)
        assertEquals(YearMonth.from(Fechas.hoy()), finanzas.estado.value.mes)
    }

    @Test
    fun losPermisosDeFinanzasDependenDelRol() {
        assertFalse(Rol.VECINO.consultaFinanzas)
        assertTrue(Rol.SECRETARIO.consultaFinanzas)
        assertFalse(Rol.SECRETARIO.gestionaFinanzas)
        assertTrue(Rol.TESORERO.gestionaFinanzas)
        assertTrue(Rol.DIRECTIVA.gestionaFinanzas)
    }

    // ---------- Formulario de reservas ----------

    private val fecha = Fechas.hoy().plusDays(2)
    private val reservasApi = ReservasPrueba()
    // Un feriado del mismo año que la reserva (y distinto de ese día), para que el calendario cubra ese año.
    private val feriadoDelAnio = LocalDate.of(fecha.year, 1, if (fecha.dayOfYear == 1) 2 else 1)
    private val feriados = FeriadosPrueba(listOf(FeriadoRemoto(feriadoDelAnio.toString(), "Festivo", "Nacional")))
    private val formulario = ReservaFormViewModel(ReservaRepository(CachePrueba(), reservasApi), FeriadosRepository(feriados))

    private fun completarFormulario(dia: LocalDate = fecha) {
        SessionManager.iniciarSesion(vecino)
        formulario.actualizarNombre("Asamblea")
        formulario.actualizarFechaTexto(Fechas.formatearFecha(dia))
        formulario.actualizarHoraInicioTexto("0930")
        formulario.actualizarHoraFinTexto("1100")
        formulario.actualizarAsistentes("20")
        formulario.actualizarObservaciones("Con sillas")
        formulario.actualizarRequiereProyector(true)
        formulario.actualizarAceptaReglamento(true)
    }

    @Test
    fun crearUnaReservaMarcaElGuardadoYLimpiaElFormulario() = runTest(dispatcher) {
        completarFormulario()
        formulario.guardar()
        testScheduler.advanceUntilIdle()
        assertTrue(formulario.guardado.value)
        assertFalse(formulario.guardando.value)
        assertEquals("", formulario.formulario.value.nombre)
        val enviada = reservasApi.solicitudes.single()
        assertTrue(enviada.requiereProyector)
        assertEquals("Con sillas", enviada.observaciones)

        formulario.mostrarAvisoExito()
        assertTrue(formulario.mostrarExito.value)
        formulario.ocultarAvisoExito()
        assertFalse(formulario.mostrarExito.value)
        formulario.consumirGuardado()
        assertFalse(formulario.guardado.value)
    }

    @Test
    fun editarUnaReservaCargaSusDatosYEnviaElNuevoHorario() = runTest(dispatcher) {
        SessionManager.iniciarSesion(vecino)
        val original = Reserva(40, vecino.usuario.id, "Taller", fecha.toString(), "10:00:00", "11:00:00",
            10, null, false, true, "PENDIENTE")
        formulario.preparar(original)
        testScheduler.advanceUntilIdle()
        assertEquals(Fechas.formatearFecha(fecha), formulario.formulario.value.fechaTexto)
        assertEquals("10:00", formulario.formulario.value.horaInicioTexto)
        assertNotNull(formulario.calendario.value)
        assertFalse(formulario.consultandoFeriados.value)

        formulario.actualizarHoraFinTexto("1230")
        formulario.guardar()
        testScheduler.advanceUntilIdle()
        assertEquals(40L, reservasApi.ultimoEditado)
        assertEquals(HorarioReserva(vecino.usuario.id, 2, fecha.toString(), "10:00", "12:30"), reservasApi.horario)
        assertTrue(formulario.guardado.value)
    }

    @Test
    fun siNoCarganLosFeriadosNoSeGuardaLaReserva() = runTest(dispatcher) {
        feriados.error = IOException("Sin red")
        completarFormulario()
        formulario.guardar()
        testScheduler.advanceUntilIdle()
        assertEquals(
            "No pudimos consultar los feriados. Vuelve a intentar para guardar la reserva.",
            formulario.mensajeGeneral.value
        )
        assertTrue(reservasApi.solicitudes.isEmpty())
        assertFalse(formulario.guardando.value)
    }

    @Test
    fun unaFechaFueraDelCalendarioDeFeriadosSeRechaza() = runTest(dispatcher) {
        val lejana = fecha.plusYears(3)
        completarFormulario(lejana)
        formulario.guardar()
        testScheduler.advanceUntilIdle()
        assertEquals("El calendario de feriados no cubre el año ${lejana.year}.", formulario.errores.value.fecha)
        assertTrue(reservasApi.solicitudes.isEmpty())
    }

    @Test
    fun unChoqueDeHorarioDelServidorSeMuestra() = runTest(dispatcher) {
        reservasApi.error = errorHttp(409, "El salón ya está reservado en ese horario")
        completarFormulario()
        formulario.guardar()
        testScheduler.advanceUntilIdle()
        assertEquals("El salón ya está reservado en ese horario", formulario.mensajeGeneral.value)
        assertFalse(formulario.guardado.value)
    }

    @Test
    fun sinSesionNoSeGuardaLaReserva() = runTest(dispatcher) {
        completarFormulario()
        SessionManager.cerrarSesion()
        formulario.guardar()
        testScheduler.advanceUntilIdle()
        assertEquals("Tu sesión expiró. Vuelve a iniciar sesión.", formulario.mensajeGeneral.value)
        assertTrue(reservasApi.solicitudes.isEmpty())
    }

    @Test
    fun losCamposDelFormularioSeValidanUnoAUno() {
        formulario.actualizarNombre("Al")
        assertEquals("Debe tener al menos 3 caracteres", formulario.errores.value.nombre)
        formulario.actualizarNombre("")
        assertEquals("El nombre es obligatorio", formulario.errores.value.nombre)
        formulario.actualizarNombre("x".repeat(121))
        assertEquals("Máximo 120 caracteres", formulario.errores.value.nombre)

        formulario.actualizarFechaTexto(Fechas.formatearFecha(Fechas.hoy().minusDays(1)))
        assertEquals("La fecha no puede ser anterior a hoy", formulario.errores.value.fecha)
        formulario.actualizarFechaTexto("31022026")
        assertEquals("Fecha inválida (usa DD/MM/AAAA)", formulario.errores.value.fecha)
        formulario.actualizarFechaTexto("")
        assertEquals("Debes indicar la fecha", formulario.errores.value.fecha)

        formulario.actualizarHoraInicioTexto("2500")
        assertEquals("Hora inválida (usa HH:MM)", formulario.errores.value.horaInicio)
        formulario.actualizarHoraInicioTexto("")
        assertEquals("Indica la hora de inicio", formulario.errores.value.horaInicio)
        formulario.actualizarHoraFinTexto("9960")
        assertEquals("Hora inválida (usa HH:MM)", formulario.errores.value.horaFin)
        formulario.actualizarHoraFinTexto("")
        assertEquals("Indica la hora de término", formulario.errores.value.horaFin)

        formulario.actualizarAsistentes("abc")
        assertEquals("", formulario.formulario.value.asistentes)
        formulario.actualizarAsistentes("0")
        assertEquals("Debe estar entre 1 y 50", formulario.errores.value.asistentes)
        formulario.actualizarAsistentes("")
        assertEquals("Indica la cantidad de asistentes", formulario.errores.value.asistentes)

        formulario.actualizarObservaciones("x".repeat(201))
        assertEquals("Máximo 200 caracteres", formulario.errores.value.observaciones)
        formulario.actualizarAceptaReglamento(false)
        assertEquals("Debes aceptar el reglamento de uso", formulario.errores.value.aceptaReglamento)
    }

    @Test
    fun alGuardarUnaHoraIncompletaSeMarcaComoInvalida() {
        completarFormulario()
        formulario.actualizarHoraInicioTexto("9")
        formulario.actualizarFechaTexto("1203")
        assertNull(formulario.errores.value.horaInicio)
        assertNull(formulario.errores.value.fecha)
        assertFalse(formulario.validarFormulario())
        assertEquals("Hora inválida (usa HH:MM)", formulario.errores.value.horaInicio)
        assertEquals("Fecha inválida (usa DD/MM/AAAA)", formulario.errores.value.fecha)
    }

    @Test
    fun lasConversionesDeFechaYHoraSonReversibles() {
        val texto = Fechas.formatearFecha(fecha)
        val millis = formulario.textoAFecha(texto)
        assertEquals(texto, formulario.fechaATexto(millis))
        assertEquals("", formulario.fechaATexto(null))
        assertNull(formulario.textoAFecha("99/99/9999"))
        assertEquals(Fechas.fechaPicker(Fechas.hoy()), formulario.inicioDeHoy())
        assertEquals(570, formulario.textoAMinutos("09:30"))
        assertNull(formulario.textoAMinutos("9:30"))
        assertEquals("12/03/2026", formulario.formatearFechaEntrada("12-03-2026x"))
        assertEquals("09:3", formulario.formatearHoraEntrada("093"))
        assertEquals("09", formulario.formatearHoraEntrada("09"))
    }

    @Test
    fun utilidadesDeFechas() {
        assertEquals(LocalDate.of(2026, 3, 5), Fechas.leerFecha("05/03/2026"))
        assertNull(Fechas.leerFecha("2026-03-05"))
        assertNull(Fechas.leerIso("05/03/2026"))
        assertEquals("05/03/2026", Fechas.formatearFecha("2026-03-05"))
        assertEquals("10:30", Fechas.formatearHora("10:30:00"))
        val dia = LocalDate.of(1969, 12, 31)
        assertEquals(dia, Fechas.desdePicker(Fechas.fechaPicker(dia)))
    }
}
