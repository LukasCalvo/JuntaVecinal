package com.example.juntavecinal.viewmodel

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/**
 * Base de los ViewModels de formularios de cuenta (login, registro, recuperación y perfil).
 *
 * Guarda el estado de la pantalla, que Compose observa, y ofrece [informarError] para
 * mostrar un mensaje general. Cada subclase define su propio tipo de estado [S] y
 * sobrescribe [conErrorGeneral] para indicar en qué campo de ese estado va el mensaje.
 */
abstract class FormularioViewModel<S>(estadoInicial: S) : ViewModel() {

    var uiState by mutableStateOf(estadoInicial)
        protected set

    /** Muestra un mensaje general en el formulario (por ejemplo, permiso de red denegado). */
    fun informarError(mensaje: String) {
        uiState = conErrorGeneral(uiState, mensaje)
    }

    /** Devuelve una copia del estado con el mensaje general indicado. */
    protected abstract fun conErrorGeneral(estado: S, mensaje: String): S
}
