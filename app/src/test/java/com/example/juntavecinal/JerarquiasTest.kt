package com.example.juntavecinal

import com.example.juntavecinal.data.remote.ErrorApi
import com.example.juntavecinal.data.remote.peticion
import com.example.juntavecinal.model.repository.UsuarioRepository
import com.example.juntavecinal.util.*
import com.example.juntavecinal.viewmodel.*
import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

/** Pruebas de las jerarquías de clases: errores de la API, reglas de validación y formularios. */
class JerarquiasTest {

    // ---------- ErrorApi (clase sellada) ----------

    @Test
    fun cadaCodigoHttpCreaSuPropioTipoDeError() {
        assertTrue(ErrorApi.desdeHttp(401, null) is ErrorApi.SesionVencida)
        assertTrue(ErrorApi.desdeHttp(403, null) is ErrorApi.SinPermiso)
        assertTrue(ErrorApi.desdeHttp(404, null) is ErrorApi.NoEncontrado)
        assertTrue(ErrorApi.desdeHttp(409, null) is ErrorApi.Conflicto)
        assertTrue(ErrorApi.desdeHttp(503, null) is ErrorApi.ServicioNoDisponible)
        assertTrue(ErrorApi.desdeHttp(400, null) is ErrorApi.DatosRechazados)
        assertEquals(503, ErrorApi.desdeHttp(503, null).codigo)
    }

    @Test
    fun soloLaSesionVencidaCierraLaSesion() {
        val errores: List<ErrorApi> = listOf(
            ErrorApi.SesionVencida(), ErrorApi.SinPermiso(), ErrorApi.NoEncontrado(null),
            ErrorApi.Conflicto(null), ErrorApi.ServicioNoDisponible(500),
            ErrorApi.DatosRechazados(400, null), ErrorApi.SinConexion(), ErrorApi.RespuestaInvalida()
        )
        assertEquals(listOf(true, false, false, false, false, false, false, false), errores.map { it.cierraSesion })
    }

    @Test
    fun elDetalleDelServidorSeUsaCuandoElTipoLoPermite() {
        assertEquals("No existe la reserva", ErrorApi.desdeHttp(404, "No existe la reserva").message)
        assertEquals("El registro ya no está disponible.", ErrorApi.desdeHttp(404, null).message)
        assertEquals("Horario ocupado", ErrorApi.desdeHttp(409, "Horario ocupado").message)
        assertEquals("Revisa los datos e inténtalo de nuevo.", ErrorApi.desdeHttp(422, null).message)
        // 401, 403 y 5xx usan siempre su mensaje propio, aunque el servidor mande otro.
        assertEquals("Tu sesión venció. Vuelve a iniciar sesión.", ErrorApi.desdeHttp(401, "jwt expired").message)
        assertEquals("Tu cuenta no tiene permiso para esta acción.", ErrorApi.desdeHttp(403, "denied").message)
        assertEquals("El servicio no está disponible en este momento.", ErrorApi.desdeHttp(500, "NPE").message)
    }

    @Test
    fun peticionConvierteLasExcepcionesEnErroresDeLaApi() = runTest {
        assertEquals(5, peticion { 5 }.getOrNull())
        assertTrue(peticion<Unit> { throw errorHttp(409, "Ocupado") }.exceptionOrNull() is ErrorApi.Conflicto)
        assertTrue(peticion<Unit> { throw IOException() }.exceptionOrNull() is ErrorApi.SinConexion)
        assertTrue(peticion<Unit> { throw JsonParseException("x") }.exceptionOrNull() is ErrorApi.RespuestaInvalida)
    }

    // ---------- ReglaCampo (clase abstracta) ----------

    @Test
    fun todasLasReglasSeUsanIgualConValidar() {
        val reglas: Map<ReglaCampo, String> = mapOf(
            ReglaNombre() to "Ingresa tu nombre completo",
            ReglaRut() to "Ingresa tu RUT",
            ReglaTelefono(9) to "Ingresa tu teléfono",
            ReglaPassword(6, 128) to "Crea una contraseña",
            ReglaSeleccion("Selecciona tu región") to "Selecciona tu región"
        )
        reglas.forEach { (regla, mensajeVacio) -> assertEquals(mensajeVacio, regla.validar("   ")) }
    }

    @Test
    fun cadaReglaAplicaSuPropiaRevision() {
        assertEquals("Debe tener al menos 3 caracteres", ReglaNombre().validar(" Al "))
        assertNull(ReglaNombre().validar("Ana"))
        assertEquals("RUT inválido (ej: 12.345.678-5)", ReglaRut().validar("12.345.678-6"))
        assertNull(ReglaRut().validar("12.345.678-5"))
        assertEquals("Debe tener 9 dígitos", ReglaTelefono(9).validar("9 1234"))
        assertNull(ReglaTelefono(9).validar("9 1234 5678"))
        assertEquals("Máximo 10 caracteres", ReglaPassword(6, 10).validar("a".repeat(11)))
        assertNull(ReglaSeleccion("x").validar("Santiago"))
        assertEquals("Máximo 5 caracteres", ReglaTexto("vacío", 1, 5).validar("abcdef"))
    }

    @Test
    fun unTelefonoSinDigitosCuentaComoVacio() {
        assertEquals("Ingresa tu teléfono", ReglaTelefono(9).validar("abc"))
    }

    // ---------- FormularioViewModel (clase base) ----------

    @Test
    fun informarErrorPoneElMensajeEnElCampoDeCadaFormulario() {
        val usuarios = UsuarioRepository(AuthPrueba(com.example.juntavecinal.data.remote.Sesion(
            "t", com.example.juntavecinal.data.remote.Perfil(1, "Ana", com.example.juntavecinal.data.remote.Rol.VECINO))))
        val formularios: List<FormularioViewModel<*>> = listOf(
            LoginViewModel(usuarios), RegisterViewModel(usuarios),
            RecuperarViewModel(usuarios), EditarPerfilViewModel(usuarios)
        )
        formularios.forEach { it.informarError("Sin acceso a la red") }

        assertEquals("Sin acceso a la red", (formularios[0] as LoginViewModel).uiState.error)
        assertEquals("Sin acceso a la red", (formularios[1] as RegisterViewModel).uiState.errorGeneral)
        assertEquals("Sin acceso a la red", (formularios[2] as RecuperarViewModel).uiState.errorGeneral)
        assertEquals("Sin acceso a la red", (formularios[3] as EditarPerfilViewModel).uiState.errorGeneral)
    }
}
