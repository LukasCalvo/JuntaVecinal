package com.example.juntavecinal.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.juntavecinal.data.remote.Api
import com.example.juntavecinal.data.remote.CambioPerfil
import com.example.juntavecinal.data.remote.DatosPerfil
import com.example.juntavecinal.data.remote.ErrorApi
import com.example.juntavecinal.model.Ubicaciones
import com.example.juntavecinal.model.repository.UsuarioRepository
import com.example.juntavecinal.util.Rut
import com.example.juntavecinal.util.Validaciones
import kotlinx.coroutines.launch

data class PerfilErrores(
    val nombre: String? = null,
    val telefono: String? = null,
    val region: String? = null,
    val comuna: String? = null,
    val passwordActual: String? = null,
    val passwordNueva: String? = null,
    val confirmacion: String? = null
)

data class EditarPerfilUiState(
    val cargando: Boolean = false,
    val rut: String = "",
    val nombre: String = "",
    val telefono: String = "",
    val region: String = "",
    val comuna: String = "",
    val filtroComuna: String = "",
    /** Si es false, los campos de contraseña no se validan ni se envían. */
    val cambiarPassword: Boolean = false,
    val passwordActual: String = "",
    val passwordNueva: String = "",
    val confirmacion: String = "",
    val errores: PerfilErrores = PerfilErrores(),
    val errorGeneral: String? = null,
    val guardando: Boolean = false,
    val mensajeExito: String? = null
)

/**
 * Edición del perfil del usuario con sesión abierta. Carga los datos desde
 * auth-service (GET auth/perfil) y guarda los cambios con PUT auth/perfil.
 */
class EditarPerfilViewModel(
    private val repository: UsuarioRepository = UsuarioRepository(Api.auth)
) : FormularioViewModel<EditarPerfilUiState>(EditarPerfilUiState()) {

    private val ubicaciones = Ubicaciones()


    fun cargar() {
        val sesion = SessionManager.sesion.value ?: return
        if (uiState.cargando) return
        uiState = EditarPerfilUiState(cargando = true)
        viewModelScope.launch {
            SessionManager.solicitar(sesion) { repository.obtenerPerfil(sesion) }
                .onSuccess { uiState = desdePerfil(it) }
                .onFailure { error ->
                    uiState = uiState.copy(cargando = false, errorGeneral = error.message)
                }
        }
    }

    private fun desdePerfil(perfil: DatosPerfil, mensaje: String? = null) = EditarPerfilUiState(
        rut = perfil.rut?.let(Rut::formatear).orEmpty(),
        nombre = perfil.nombre.orEmpty(),
        telefono = Validaciones.formatearTelefono(perfil.telefono.orEmpty()),
        region = perfil.region.orEmpty(),
        comuna = perfil.comuna.orEmpty(),
        filtroComuna = perfil.comuna.orEmpty(),
        mensajeExito = mensaje
    )

    fun onNombreChange(valor: String) {
        uiState = uiState.copy(
            nombre = valor,
            errores = uiState.errores.copy(nombre = Validaciones.errorDeNombre(valor)),
            mensajeExito = null
        )
    }

    fun onTelefonoChange(valor: String) {
        val formateado = Validaciones.formatearTelefono(valor)
        uiState = uiState.copy(
            telefono = formateado,
            errores = uiState.errores.copy(telefono = Validaciones.errorDeTelefono(formateado)),
            mensajeExito = null
        )
    }

    fun onRegionChange(region: String) {
        uiState = uiState.copy(
            region = region,
            comuna = "",
            filtroComuna = "",
            errores = uiState.errores.copy(region = Validaciones.errorDeRegion(region), comuna = null),
            mensajeExito = null
        )
    }

    fun onFiltroComunaChange(valor: String) {
        uiState = uiState.copy(filtroComuna = valor)
    }

    fun onComunaChange(comuna: String) {
        uiState = uiState.copy(
            comuna = comuna,
            filtroComuna = comuna,
            errores = uiState.errores.copy(comuna = Validaciones.errorDeComuna(comuna)),
            mensajeExito = null
        )
    }

    fun onCambiarPasswordChange(activo: Boolean) {
        uiState = uiState.copy(
            cambiarPassword = activo,
            passwordActual = "",
            passwordNueva = "",
            confirmacion = "",
            errores = uiState.errores.copy(passwordActual = null, passwordNueva = null, confirmacion = null),
            mensajeExito = null
        )
    }

    fun onPasswordActualChange(valor: String) {
        uiState = uiState.copy(
            passwordActual = valor,
            errores = uiState.errores.copy(passwordActual = errorDePasswordActual(valor))
        )
    }

    fun onPasswordNuevaChange(valor: String) {
        val confirmacion = uiState.confirmacion
        uiState = uiState.copy(
            passwordNueva = valor,
            errores = uiState.errores.copy(
                passwordNueva = errorDePasswordNueva(valor, uiState.passwordActual),
                confirmacion = if (confirmacion.isNotEmpty() && confirmacion != valor) {
                    "Las contraseñas no coinciden"
                } else {
                    null
                }
            )
        )
    }

    fun onConfirmacionChange(valor: String) {
        uiState = uiState.copy(
            confirmacion = valor,
            errores = uiState.errores.copy(
                confirmacion = Validaciones.errorDeConfirmacion(valor, uiState.passwordNueva)
            )
        )
    }

    fun regionesDisponibles(): List<String> = ubicaciones.obtenerRegiones()

    fun comunasDisponibles(): List<String> =
        ubicaciones.obtenerComunas(uiState.region, uiState.filtroComuna)

    fun formatearTelefono(valor: String): String = Validaciones.formatearTelefono(valor)

    fun errorDePasswordActual(valor: String): String? =
        if (valor.isBlank()) "Ingresa tu contraseña actual" else null

    fun errorDePasswordNueva(nueva: String, actual: String): String? =
        Validaciones.errorDePassword(nueva)
            ?: if (nueva == actual) "Debe ser distinta de la actual" else null

    private fun calcularErrores(): PerfilErrores {
        val estado = uiState
        val base = PerfilErrores(
            nombre = Validaciones.errorDeNombre(estado.nombre),
            telefono = Validaciones.errorDeTelefono(estado.telefono),
            region = Validaciones.errorDeRegion(estado.region),
            comuna = Validaciones.errorDeComuna(estado.comuna)
        )
        if (!estado.cambiarPassword) return base
        return base.copy(
            passwordActual = errorDePasswordActual(estado.passwordActual),
            passwordNueva = errorDePasswordNueva(estado.passwordNueva, estado.passwordActual),
            confirmacion = Validaciones.errorDeConfirmacion(estado.confirmacion, estado.passwordNueva)
        )
    }

    fun guardar() {
        val sesion = SessionManager.sesion.value ?: return
        if (uiState.guardando || uiState.cargando) return
        val errores = calcularErrores()
        if (errores != PerfilErrores()) {
            uiState = uiState.copy(errores = errores, errorGeneral = null, mensajeExito = null)
            return
        }

        val estado = uiState
        val cambios = CambioPerfil(
            nombre = estado.nombre.trim(),
            telefono = estado.telefono,
            region = estado.region,
            comuna = estado.comuna,
            passwordActual = estado.passwordActual.takeIf { estado.cambiarPassword },
            passwordNueva = estado.passwordNueva.takeIf { estado.cambiarPassword }
        )
        uiState = estado.copy(guardando = true, errorGeneral = null, mensajeExito = null)
        viewModelScope.launch {
            SessionManager.solicitar(sesion) { repository.actualizarPerfil(sesion, cambios) }
                .onSuccess { perfil ->
                    perfil.nombre?.takeIf { it.isNotBlank() }?.let(SessionManager::actualizarNombre)
                    uiState = desdePerfil(perfil, mensaje = "Perfil actualizado")
                }
                .onFailure { error ->
                    val mensaje = error.message
                    uiState = if (error is ErrorApi.DatosRechazados && error.codigo == 400 &&
                        mensaje == "La contraseña actual no es correcta"
                    ) {
                        uiState.copy(
                            guardando = false,
                            errores = uiState.errores.copy(passwordActual = mensaje)
                        )
                    } else {
                        uiState.copy(guardando = false, errorGeneral = mensaje)
                    }
                }
        }
    }

    override fun conErrorGeneral(estado: EditarPerfilUiState, mensaje: String) =
        estado.copy(errorGeneral = mensaje)
}
