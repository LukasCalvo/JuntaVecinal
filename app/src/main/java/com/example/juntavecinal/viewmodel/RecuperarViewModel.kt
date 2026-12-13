package com.example.juntavecinal.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.juntavecinal.data.remote.Api
import com.example.juntavecinal.data.remote.ErrorApi
import com.example.juntavecinal.data.remote.peticion
import com.example.juntavecinal.model.repository.UsuarioRepository
import com.example.juntavecinal.util.Rut
import com.example.juntavecinal.util.Validaciones
import kotlinx.coroutines.launch

data class RecuperarErrores(
    val rut: String? = null,
    val telefono: String? = null,
    val password: String? = null,
    val confirmacion: String? = null
)

data class RecuperarUiState(
    val rut: String = "",
    val telefono: String = "",
    val password: String = "",
    val confirmacion: String = "",
    val errores: RecuperarErrores = RecuperarErrores(),
    val errorGeneral: String? = null,
    val enviando: Boolean = false,
    /** true cuando el backend confirmó el cambio: la pantalla muestra el aviso de éxito. */
    val completado: Boolean = false
)

/**
 * Recuperación de contraseña sin correo: el vecino confirma su identidad con el RUT
 * y el teléfono que usó al registrarse, y elige una contraseña nueva.
 */
class RecuperarViewModel(
    private val repository: UsuarioRepository = UsuarioRepository(Api.auth)
) : FormularioViewModel<RecuperarUiState>(RecuperarUiState()) {


    fun onRutChange(valor: String) {
        val formateado = Rut.formatear(valor)
        uiState = uiState.copy(
            rut = formateado,
            errores = uiState.errores.copy(rut = Validaciones.errorDeRut(formateado)),
            errorGeneral = null
        )
    }

    fun onTelefonoChange(valor: String) {
        val formateado = Validaciones.formatearTelefono(valor)
        uiState = uiState.copy(
            telefono = formateado,
            errores = uiState.errores.copy(telefono = Validaciones.errorDeTelefono(formateado)),
            errorGeneral = null
        )
    }

    fun onPasswordChange(valor: String) {
        val confirmacion = uiState.confirmacion
        uiState = uiState.copy(
            password = valor,
            errores = uiState.errores.copy(
                password = Validaciones.errorDePassword(valor),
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
                confirmacion = Validaciones.errorDeConfirmacion(valor, uiState.password)
            )
        )
    }

    fun formatearTelefono(valor: String): String = Validaciones.formatearTelefono(valor)

    private fun calcularErrores() = RecuperarErrores(
        rut = Validaciones.errorDeRut(uiState.rut),
        telefono = Validaciones.errorDeTelefono(uiState.telefono),
        password = Validaciones.errorDePassword(uiState.password),
        confirmacion = Validaciones.errorDeConfirmacion(uiState.confirmacion, uiState.password)
    )

    fun recuperar() {
        if (uiState.enviando) return
        val errores = calcularErrores()
        if (errores != RecuperarErrores()) {
            uiState = uiState.copy(errores = errores, errorGeneral = null)
            return
        }

        val datos = uiState
        uiState = uiState.copy(enviando = true, errorGeneral = null)
        viewModelScope.launch {
            peticion {
                repository.recuperarPassword(datos.rut, datos.telefono, datos.password)
            }.onSuccess {
                uiState = RecuperarUiState(rut = datos.rut, completado = true)
            }.onFailure { error ->
                uiState = uiState.copy(
                    enviando = false,
                    errorGeneral = if (error is ErrorApi.DatosRechazados && error.codigo == 400) {
                        "El RUT y el teléfono no coinciden con ninguna cuenta"
                    } else {
                        error.message
                    }
                )
            }
        }
    }

    override fun conErrorGeneral(estado: RecuperarUiState, mensaje: String) =
        estado.copy(errorGeneral = mensaje)

    /** Deja el formulario limpio para la próxima vez que se abra. */
    fun reiniciar() {
        uiState = RecuperarUiState()
    }
}
