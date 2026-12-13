package com.example.juntavecinal

import com.example.juntavecinal.data.remote.Registro
import com.example.juntavecinal.model.repository.UsuarioRepository
import com.example.juntavecinal.viewmodel.LoginUiState
import com.example.juntavecinal.viewmodel.LoginViewModel
import com.example.juntavecinal.viewmodel.RegisterViewModel
import com.example.juntavecinal.viewmodel.RegistroErrores
import com.example.juntavecinal.viewmodel.RegistroUiState
import com.example.juntavecinal.viewmodel.SessionManager
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class RegistroYLoginTest : PruebaConSesion() {
    private val api = AuthPrueba(vecino)
    private val usuarios = UsuarioRepository(api)
    private val registro = RegisterViewModel(usuarios)

    private fun completarRegistro() {
        registro.onNombreChange("Ana Soto")
        registro.onRutChange("123456785")
        registro.onTelefonoChange("912345678")
        registro.onRegionChange("Valparaíso")
        registro.onComunaChange("Concón")
        registro.onPasswordChange("Clave123")
        registro.onConfirmacionChange("Clave123")
    }

    // ---------- Registro ----------

    @Test
    fun registrarConElFormularioVacioMarcaTodosLosCampos() = runTest(dispatcher) {
        registro.registrar { fail("No debía registrar") }
        testScheduler.advanceUntilIdle()
        val errores = registro.uiState.errores
        assertEquals("Ingresa tu nombre completo", errores.nombre)
        assertEquals("Ingresa tu RUT", errores.rut)
        assertEquals("Ingresa tu teléfono", errores.telefono)
        assertEquals("Selecciona tu región", errores.region)
        assertEquals("Selecciona tu comuna", errores.comuna)
        assertEquals("Crea una contraseña", errores.password)
        assertEquals("Confirma tu contraseña", errores.confirmacion)
        assertTrue(api.registros.isEmpty())
    }

    @Test
    fun unRegistroValidoEnviaLosDatosEIniciaSesion() = runTest(dispatcher) {
        completarRegistro()
        var exito = false
        registro.registrar { exito = true }
        assertTrue(registro.uiState.enviando)
        testScheduler.advanceUntilIdle()
        assertTrue(exito)
        assertEquals(
            listOf(Registro("12.345.678-5", "Ana Soto", "9 1234 5678", "Valparaíso", "Concón", "Clave123")),
            api.registros
        )
        assertEquals(vecino, SessionManager.sesion.value)
        assertEquals(RegistroUiState(), registro.uiState)
    }

    @Test
    fun unRutYaRegistradoSeMarcaEnElCampoRut() = runTest(dispatcher) {
        api.error = errorHttp(400, "Ese RUT ya está registrado")
        completarRegistro()
        registro.registrar { fail("No debía registrar") }
        testScheduler.advanceUntilIdle()
        assertEquals("Ese RUT ya está registrado", registro.uiState.errores.rut)
        assertNull(registro.uiState.errorGeneral)
        assertFalse(registro.uiState.enviando)
        assertNull(SessionManager.sesion.value)
    }

    @Test
    fun unaCaidaDelServidorSeMuestraComoErrorGeneral() = runTest(dispatcher) {
        api.error = errorHttp(503, "Caído")
        completarRegistro()
        registro.registrar { fail("No debía registrar") }
        testScheduler.advanceUntilIdle()
        assertEquals("El servicio no está disponible en este momento.", registro.uiState.errorGeneral)
        assertEquals(RegistroErrores(), registro.uiState.errores)
    }

    @Test
    fun elFiltroDeComunasBuscaDentroDeLaRegionElegida() {
        assertTrue("Valparaíso" in registro.regionesDisponibles())
        registro.onRegionChange("Valparaíso")
        registro.onFiltroComunaChange("viña")
        assertEquals("viña", registro.uiState.filtroComuna)
        assertTrue(registro.comunasDisponibles().all { it.contains("Viña", ignoreCase = true) })
        assertTrue(registro.comunasDisponibles().isNotEmpty())
    }

    @Test
    fun losCamposDeRegistroSeValidanMientrasSeEscriben() {
        registro.onNombreChange("Al")
        registro.onRutChange("12.345.678-6")
        registro.onTelefonoChange("9123")
        registro.onPasswordChange("123")
        registro.onConfirmacionChange("1234")
        val errores = registro.uiState.errores
        assertEquals("Debe tener al menos 3 caracteres", errores.nombre)
        assertNotNull(errores.rut)
        assertEquals("Debe tener 9 dígitos", errores.telefono)
        assertEquals("Debe tener al menos 6 caracteres", errores.password)
        assertEquals("Las contraseñas no coinciden", errores.confirmacion)
        assertEquals("9 123", registro.uiState.telefono)
    }

    @Test
    fun informarErrorMuestraElMensajeEnElRegistro() {
        registro.informarError("Permite el acceso a la red local")
        assertEquals("Permite el acceso a la red local", registro.uiState.errorGeneral)
    }

    // ---------- Login ----------

    private fun loginCompleto(): LoginViewModel = LoginViewModel(usuarios).apply {
        onRutChange("123456785")
        onPasswordChange("Clave123")
    }

    @Test
    fun credencialesIncorrectasMuestranUnMensajeClaro() = runTest(dispatcher) {
        api.error = errorHttp(401, "Credenciales inválidas")
        val login = loginCompleto()
        login.login { fail("No debía entrar") }
        testScheduler.advanceUntilIdle()
        assertEquals("RUT o contraseña incorrectos", login.uiState.error)
        assertFalse(login.uiState.cargando)
        assertNull(SessionManager.sesion.value)
    }

    @Test
    fun sinConexionElLoginLoInforma() = runTest(dispatcher) {
        api.error = IOException("Sin red")
        val login = loginCompleto()
        login.login { fail("No debía entrar") }
        testScheduler.advanceUntilIdle()
        assertEquals("No se pudo conectar. Revisa la conexión e inténtalo de nuevo.", login.uiState.error)
    }

    @Test
    fun unLoginCorrectoLimpiaElFormulario() = runTest(dispatcher) {
        val login = loginCompleto()
        var entro = false
        login.login { entro = true }
        testScheduler.advanceUntilIdle()
        assertTrue(entro)
        assertEquals(LoginUiState(), login.uiState)
    }

    @Test
    fun elLoginExigeRutYContrasena() = runTest(dispatcher) {
        val login = LoginViewModel(usuarios)
        login.login { fail("No debía entrar") }
        assertNotNull(login.uiState.errores.rut)
        assertEquals("La contraseña no puede estar vacía", login.uiState.errores.password)
        assertEquals("Máximo 128 caracteres", login.errorDePassword("a".repeat(129)))
        login.informarError("Error de prueba")
        assertEquals("Error de prueba", login.uiState.error)
        assertTrue(api.logins.isEmpty())
    }
}
