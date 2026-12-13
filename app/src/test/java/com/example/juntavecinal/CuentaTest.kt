package com.example.juntavecinal

import com.example.juntavecinal.data.remote.*
import com.example.juntavecinal.model.repository.UsuarioRepository
import com.example.juntavecinal.viewmodel.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class CuentaTest : PruebaConSesion() {
    private val api = AuthPrueba(vecino)
    private val usuarios = UsuarioRepository(api)
    private val registro = RegisterViewModel(usuarios)

    @Test
    fun unRutConDigitoIncorrectoImpideEnviarElLogin() = runTest(dispatcher) {
        val login = LoginViewModel(usuarios)
        login.onRutChange("12.345.678-6")
        login.onPasswordChange("Clave123")
        login.login { fail("Aceptó un RUT inválido") }
        testScheduler.advanceUntilIdle()
        assertNotNull(login.uiState.errores.rut)
        assertTrue(api.logins.isEmpty())
    }

    @Test
    fun dosToquesEnEntrarGeneranUnaSolaPeticion() = runTest(dispatcher) {
        val login = LoginViewModel(usuarios)
        login.onRutChange("123456785")
        login.onPasswordChange("Clave123")
        repeat(2) { login.login {} }
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(Credenciales("12.345.678-5", "Clave123")), api.logins)
        assertEquals(vecino, SessionManager.sesion.value)
    }

    @Test
    fun cambiarDeRegionObligaAElegirUnaComunaDeLaNuevaRegion() {
        registro.onRegionChange("Región Metropolitana")
        registro.onComunaChange("Cerrillos")
        registro.onRegionChange("Valparaíso")
        assertEquals("", registro.uiState.comuna)
        assertTrue("Viña del Mar" in registro.comunasDisponibles())
        assertFalse("Cerrillos" in registro.comunasDisponibles())
    }

    @Test
    fun editarLaClaveDespuesDeConfirmarlaAdvierteLaDiferencia() {
        registro.onPasswordChange("Primera123")
        registro.onConfirmacionChange("Primera123")
        assertNull(registro.uiState.errores.confirmacion)
        registro.onPasswordChange("Segunda123")
        assertEquals("Las contraseñas no coinciden", registro.uiState.errores.confirmacion)
    }

    @Test
    fun elRegistroExitosoIniciaSesionConLasCredencialesRecienCreadas() = runTest {
        val datos = Registro("12.345.678-5", "Ana Soto", "912345678", "Valparaíso", "Concón", "Clave123")
        val sesion = usuarios.registrar(datos)
        assertEquals(listOf(datos), api.registros)
        assertEquals(listOf(Credenciales(datos.rut, datos.password)), api.logins)
        assertEquals(vecino, sesion)
    }
}
