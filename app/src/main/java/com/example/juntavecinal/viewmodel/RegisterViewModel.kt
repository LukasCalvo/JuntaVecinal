package com.example.juntavecinal.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.juntavecinal.data.remote.Api
import com.example.juntavecinal.data.remote.ErrorApi
import com.example.juntavecinal.data.remote.Registro
import com.example.juntavecinal.data.remote.peticion
import com.example.juntavecinal.model.Ubicaciones
import com.example.juntavecinal.model.repository.UsuarioRepository
import com.example.juntavecinal.util.Rut
import com.example.juntavecinal.util.Validaciones
import kotlinx.coroutines.launch

data class RegistroErrores(
    val nombre: String? = null,
    val rut: String? = null,
    val telefono: String? = null,
    val region: String? = null,
    val comuna: String? = null,
    val password: String? = null,
    val confirmacion: String? = null
)

data class RegistroUiState(
    val nombre: String = "",
    val rut: String = "",
    val telefono: String = "",
    val region: String = "",
    val comuna: String = "",
    val filtroComuna: String = "",
    val password: String = "",
    val confirmacion: String = "",
    val errores: RegistroErrores = RegistroErrores(),
    val errorGeneral: String? = null,
    val enviando: Boolean = false
)

class RegisterViewModel(
    private val repository: UsuarioRepository = UsuarioRepository(Api.auth)
) : FormularioViewModel<RegistroUiState>(RegistroUiState()) {

    companion object {
        const val PASSWORD_MINIMA = Validaciones.PASSWORD_MINIMA
        const val LARGO_TELEFONO = Validaciones.LARGO_TELEFONO
    }

    private val ubicaciones = Ubicaciones()


    fun onNombreChange(valor: String) {
        uiState = uiState.copy(
            nombre = valor,
            errores = uiState.errores.copy(nombre = errorDeNombre(valor))
        )
    }

    fun onRutChange(valor: String) {
        val formateado = Rut.formatear(valor)
        uiState = uiState.copy(
            rut = formateado,
            errores = uiState.errores.copy(rut = errorDeRut(formateado))
        )
    }

    fun onTelefonoChange(valor: String) {
        val formateado = formatearTelefono(valor)
        uiState = uiState.copy(
            telefono = formateado,
            errores = uiState.errores.copy(telefono = errorDeTelefono(formateado))
        )
    }

    fun onRegionChange(region: String) {
        uiState = uiState.copy(
            region = region,
            comuna = "",
            filtroComuna = "",
            errores = uiState.errores.copy(region = errorDeRegion(region), comuna = null)
        )
    }

    fun onFiltroComunaChange(valor: String) {
        uiState = uiState.copy(filtroComuna = valor)
    }

    fun onComunaChange(comuna: String) {
        uiState = uiState.copy(
            comuna = comuna,
            filtroComuna = comuna,
            errores = uiState.errores.copy(comuna = errorDeComuna(comuna))
        )
    }

    fun onPasswordChange(valor: String) {
        val errorConfirmacion =
            if (uiState.confirmacion.isNotEmpty() && uiState.confirmacion != valor) {
                "Las contraseñas no coinciden"
            } else {
                null
            }
        uiState = uiState.copy(
            password = valor,
            errores = uiState.errores.copy(
                password = errorDePassword(valor),
                confirmacion = errorConfirmacion
            )
        )
    }

    fun onConfirmacionChange(valor: String) {
        uiState = uiState.copy(
            confirmacion = valor,
            errores = uiState.errores.copy(
                confirmacion = errorDeConfirmacion(valor, uiState.password)
            )
        )
    }

    fun comunasDisponibles(): List<String> =
        ubicaciones.obtenerComunas(uiState.region, uiState.filtroComuna)

    fun regionesDisponibles(): List<String> = ubicaciones.obtenerRegiones()

    // Las reglas viven en Validaciones para compartirlas con recuperación y perfil.
    fun formatearTelefono(valor: String): String = Validaciones.formatearTelefono(valor)
    fun errorDeNombre(nombre: String): String? = Validaciones.errorDeNombre(nombre)
    fun errorDeRut(rut: String): String? = Validaciones.errorDeRut(rut)
    fun errorDeTelefono(telefono: String): String? = Validaciones.errorDeTelefono(telefono)
    fun errorDeRegion(region: String): String? = Validaciones.errorDeRegion(region)
    fun errorDeComuna(comuna: String): String? = Validaciones.errorDeComuna(comuna)
    fun errorDePassword(password: String): String? = Validaciones.errorDePassword(password)
    fun errorDeConfirmacion(confirmacion: String, password: String): String? =
        Validaciones.errorDeConfirmacion(confirmacion, password)

    private fun calcularErrores(): RegistroErrores {
        return RegistroErrores(
            nombre = errorDeNombre(uiState.nombre),
            rut = errorDeRut(uiState.rut),
            telefono = errorDeTelefono(uiState.telefono),
            region = errorDeRegion(uiState.region),
            comuna = errorDeComuna(uiState.comuna),
            password = errorDePassword(uiState.password),
            confirmacion = errorDeConfirmacion(uiState.confirmacion, uiState.password)
        )
    }

    fun registrar(onExito: () -> Unit) {
        if (uiState.enviando) return
        val errores = calcularErrores()
        if (errores != RegistroErrores()) {
            uiState = uiState.copy(errores = errores, errorGeneral = null)
            return
        }

        val datos = Registro(uiState.rut, uiState.nombre.trim(), uiState.telefono,
            uiState.region, uiState.comuna, uiState.password)
        uiState = uiState.copy(enviando = true, errorGeneral = null)
        viewModelScope.launch {
            peticion { repository.registrar(datos) }.onSuccess { sesion ->
                SessionManager.iniciarSesion(sesion)
                uiState = RegistroUiState()
                onExito()
            }.onFailure { error ->
                uiState = if (error is ErrorApi.DatosRechazados && error.codigo == 400 && error.message == "Ese RUT ya está registrado") {
                    uiState.copy(enviando = false, errores = errores.copy(rut = "Ese RUT ya está registrado"))
                } else {
                    uiState.copy(enviando = false, errorGeneral = error.message)
                }
            }
        }
    }

    override fun conErrorGeneral(estado: RegistroUiState, mensaje: String) =
        estado.copy(errorGeneral = mensaje)
}
