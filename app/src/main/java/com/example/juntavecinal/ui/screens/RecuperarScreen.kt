package com.example.juntavecinal.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.juntavecinal.ui.components.CampoFormateado
import com.example.juntavecinal.ui.components.CampoPassword
import com.example.juntavecinal.ui.components.iconoCampo
import com.example.juntavecinal.ui.components.rememberAccesoBackend
import com.example.juntavecinal.util.Rut
import com.example.juntavecinal.util.Validaciones
import com.example.juntavecinal.viewmodel.RecuperarViewModel

@Composable
fun RecuperarScreen(
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: RecuperarViewModel = viewModel()
) {
    val state = viewModel.uiState
    val enviar = rememberAccesoBackend(viewModel::recuperar, viewModel::informarError)
    val volver = {
        viewModel.reiniciar()
        onVolver()
    }

    // Al terminar, el formulario se reemplaza por un aviso de éxito con una transición.
    AnimatedContent(
        targetState = state.completado,
        transitionSpec = { (fadeIn(tween(300)) + scaleIn(tween(300), 0.9f)) togetherWith fadeOut(tween(200)) },
        label = "recuperacion",
        modifier = modifier.fillMaxSize()
    ) { completado ->
        if (completado) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp)
                        )
                        Text("Contraseña actualizada", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Ya puedes iniciar sesión con tu nueva contraseña. " +
                                    "Por seguridad se cerraron las sesiones abiertas en otros dispositivos.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Button(onClick = volver, modifier = Modifier.fillMaxWidth()) {
                            Text("Ir a iniciar sesión")
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Recuperar contraseña", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Confirma tu identidad con el RUT y el teléfono que registraste, y elige una contraseña nueva.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                CampoFormateado(
                    valor = state.rut,
                    onValorChange = viewModel::onRutChange,
                    formatear = Rut::formatear,
                    label = "RUT",
                    placeholder = "12.345.678-5",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardType = KeyboardType.Text,
                    isError = state.errores.rut != null,
                    supportingText = state.errores.rut,
                    leadingIcon = iconoCampo(
                        error = state.errores.rut,
                        valido = state.rut.isNotBlank() && state.errores.rut == null
                    )
                )

                CampoFormateado(
                    valor = state.telefono,
                    onValorChange = viewModel::onTelefonoChange,
                    formatear = viewModel::formatearTelefono,
                    label = "Teléfono registrado",
                    placeholder = "9 1234 1234",
                    modifier = Modifier.fillMaxWidth(),
                    prefix = "+56",
                    isError = state.errores.telefono != null,
                    supportingText = state.errores.telefono ?: "El mismo que usaste al registrarte",
                    leadingIcon = iconoCampo(
                        error = state.errores.telefono,
                        valido = state.errores.telefono == null &&
                                state.telefono.any { it.isDigit() }
                    )
                )

                CampoPassword(
                    valor = state.password,
                    onValorChange = viewModel::onPasswordChange,
                    label = "Nueva contraseña",
                    error = state.errores.password,
                    ayuda = "Mínimo ${Validaciones.PASSWORD_MINIMA} caracteres"
                )

                CampoPassword(
                    valor = state.confirmacion,
                    onValorChange = viewModel::onConfirmacionChange,
                    label = "Confirmar nueva contraseña",
                    error = state.errores.confirmacion
                )

                state.errorGeneral?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Button(
                    onClick = enviar,
                    enabled = !state.enviando,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (state.enviando) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Verificando...")
                    } else {
                        Text("Cambiar contraseña")
                    }
                }

                TextButton(onClick = volver, modifier = Modifier.fillMaxWidth()) {
                    Text("Volver a iniciar sesión")
                }
            }
        }
    }
}
