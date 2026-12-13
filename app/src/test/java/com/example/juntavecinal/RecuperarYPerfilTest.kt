package com.example.juntavecinal

import com.example.juntavecinal.data.remote.*
import com.example.juntavecinal.model.repository.UsuarioRepository
import com.example.juntavecinal.util.Validaciones
import com.example.juntavecinal.viewmodel.*
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class RecuperarYPerfilTest : PruebaConSesion() {
    private val api = AuthPrueba(vecino)
    private val usuarios = UsuarioRepository(api)

    private fun recuperacionCompleta(vm: RecuperarViewModel) {
        vm.onRutChange("123456785")
        vm.onTelefonoChange("912345678")
        vm.onPasswordChange("Nueva123")
        vm.onConfirmacionChange("Nueva123")
    }

    // ---------- Recuperación de contraseña ----------

    @Test
    fun recuperarConDatosInvalidosNoLlamaAlBackend() = runTest(dispatcher) {
        val vm = RecuperarViewModel(usuarios)
        vm.onRutChange("12.345.678-6")
        vm.onTelefonoChange("9123")
        vm.onPasswordChange("123")
        vm.recuperar()
        testScheduler.advanceUntilIdle()
        assertNotNull(vm.uiState.errores.rut)
        assertEquals("Debe tener 9 dígitos", vm.uiState.errores.telefono)
        assertNotNull(vm.uiState.errores.password)
        assertEquals("Confirma tu contraseña", vm.uiState.errores.confirmacion)
        assertTrue(api.recuperaciones.isEmpty())
    }

    @Test
    fun recuperarEnviaRutTelefonoYClaveYMarcaCompletado() = runTest(dispatcher) {
        val vm = RecuperarViewModel(usuarios)
        recuperacionCompleta(vm)
        vm.recuperar()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf(RecuperacionClave("12.345.678-5", "9 1234 5678", "Nueva123")), api.recuperaciones)
        assertTrue(vm.uiState.completado)
        assertEquals("", vm.uiState.password)
        // La recuperación no inicia sesión: el vecino debe entrar con su nueva clave.
        assertNull(SessionManager.sesion.value)
    }

    @Test
    fun recuperarConTelefonoQueNoCoincideMuestraElError() = runTest(dispatcher) {
        api.error = errorHttp(400, "El RUT y el teléfono no coinciden con ninguna cuenta")
        val vm = RecuperarViewModel(usuarios)
        recuperacionCompleta(vm)
        vm.recuperar()
        testScheduler.advanceUntilIdle()
        assertFalse(vm.uiState.completado)
        assertFalse(vm.uiState.enviando)
        assertEquals("El RUT y el teléfono no coinciden con ninguna cuenta", vm.uiState.errorGeneral)
    }

    @Test
    fun cambiarLaClaveDespuesDeConfirmarlaAdvierteLaDiferencia() {
        val vm = RecuperarViewModel(usuarios)
        vm.onPasswordChange("Primera123")
        vm.onConfirmacionChange("Primera123")
        assertNull(vm.uiState.errores.confirmacion)
        vm.onPasswordChange("Segunda123")
        assertEquals("Las contraseñas no coinciden", vm.uiState.errores.confirmacion)
    }

    @Test
    fun reiniciarDejaElFormularioVacio() = runTest(dispatcher) {
        val vm = RecuperarViewModel(usuarios)
        recuperacionCompleta(vm)
        vm.reiniciar()
        assertEquals(RecuperarUiState(), vm.uiState)
    }

    // ---------- Edición de perfil ----------

    private fun perfilCargado(): EditarPerfilViewModel {
        SessionManager.iniciarSesion(vecino)
        val vm = EditarPerfilViewModel(usuarios)
        vm.cargar()
        dispatcher.scheduler.advanceUntilIdle()
        return vm
    }

    @Test
    fun cargarElPerfilUsaElTokenYFormateaLosDatos() = runTest(dispatcher) {
        val vm = perfilCargado()
        assertEquals(listOf(vecino.autorizacion), api.autorizaciones)
        assertEquals("12.345.678-5", vm.uiState.rut)
        assertEquals("9 1234 5678", vm.uiState.telefono)
        assertEquals("Santiago", vm.uiState.comuna)
        assertFalse(vm.uiState.cargando)
    }

    @Test
    fun guardarActualizaElNombreDeLaSesionAbierta() = runTest(dispatcher) {
        val vm = perfilCargado()
        vm.onNombreChange("Ana María Soto")
        vm.onRegionChange("Valparaíso")
        vm.onComunaChange("Concón")
        vm.guardar()
        testScheduler.advanceUntilIdle()
        val enviado = api.cambios.single()
        assertEquals("Ana María Soto", enviado.nombre)
        assertEquals("Concón", enviado.comuna)
        assertNull(enviado.passwordNueva)
        assertEquals("Ana María Soto", SessionManager.sesion.value?.usuario?.nombre)
        assertEquals("Perfil actualizado", vm.uiState.mensajeExito)
    }

    @Test
    fun cambiarDeRegionSinElegirComunaImpideGuardar() = runTest(dispatcher) {
        val vm = perfilCargado()
        vm.onRegionChange("Valparaíso")
        vm.guardar()
        testScheduler.advanceUntilIdle()
        assertEquals("Selecciona tu comuna", vm.uiState.errores.comuna)
        assertTrue(api.cambios.isEmpty())
    }

    @Test
    fun cambiarLaClaveExigeLaActualYQueLaNuevaSeaDistinta() = runTest(dispatcher) {
        val vm = perfilCargado()
        vm.onCambiarPasswordChange(true)
        vm.onPasswordNuevaChange("Clave123")
        vm.onConfirmacionChange("Clave123")
        vm.guardar()
        testScheduler.advanceUntilIdle()
        assertEquals("Ingresa tu contraseña actual", vm.uiState.errores.passwordActual)
        assertTrue(api.cambios.isEmpty())

        vm.onPasswordActualChange("Clave123")
        vm.onPasswordNuevaChange("Clave123")
        assertEquals("Debe ser distinta de la actual", vm.uiState.errores.passwordNueva)
    }

    @Test
    fun cambiarLaClaveEnviaLaActualYLaNueva() = runTest(dispatcher) {
        val vm = perfilCargado()
        vm.onCambiarPasswordChange(true)
        vm.onPasswordActualChange("Vieja123")
        vm.onPasswordNuevaChange("Nueva456")
        vm.onConfirmacionChange("Nueva456")
        vm.guardar()
        testScheduler.advanceUntilIdle()
        val enviado = api.cambios.single()
        assertEquals("Vieja123", enviado.passwordActual)
        assertEquals("Nueva456", enviado.passwordNueva)
        assertFalse(vm.uiState.cambiarPassword)
    }

    @Test
    fun unaClaveActualIncorrectaSeMarcaEnSuCampo() = runTest(dispatcher) {
        val vm = perfilCargado()
        api.error = errorHttp(400, "La contraseña actual no es correcta")
        vm.onCambiarPasswordChange(true)
        vm.onPasswordActualChange("Mala123")
        vm.onPasswordNuevaChange("Nueva456")
        vm.onConfirmacionChange("Nueva456")
        vm.guardar()
        testScheduler.advanceUntilIdle()
        assertEquals("La contraseña actual no es correcta", vm.uiState.errores.passwordActual)
        assertNull(vm.uiState.errorGeneral)
        assertFalse(vm.uiState.guardando)
    }

    @Test
    fun desactivarElCambioDeClaveLimpiaEsosCampos() = runTest(dispatcher) {
        val vm = perfilCargado()
        vm.onCambiarPasswordChange(true)
        vm.onPasswordActualChange("x")
        vm.onCambiarPasswordChange(false)
        assertEquals("", vm.uiState.passwordActual)
        assertNull(vm.uiState.errores.passwordActual)
    }

    @Test
    fun unaSesionVencidaAlGuardarCierraLaSesion() = runTest(dispatcher) {
        val vm = perfilCargado()
        api.error = errorHttp(401, "Tu sesión venció. Vuelve a iniciar sesión.")
        vm.onNombreChange("Ana Soto")
        vm.guardar()
        testScheduler.advanceUntilIdle()
        assertNull(SessionManager.sesion.value)
    }

    @Test
    fun validacionesCompartidasFormateanElTelefono() {
        assertEquals("9 1234 5678", Validaciones.formatearTelefono("912-345-678"))
        assertEquals("Ingresa tu teléfono", Validaciones.errorDeTelefono(""))
        assertNull(Validaciones.errorDeNombre("Ana"))
    }
}
