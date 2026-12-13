package com.example.juntavecinal.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.juntavecinal.ui.components.CampoFormateado
import com.example.juntavecinal.ui.components.CampoPassword
import com.example.juntavecinal.ui.components.SelectorOpciones
import com.example.juntavecinal.ui.components.iconoCampo
import com.example.juntavecinal.util.Validaciones
import com.example.juntavecinal.viewmodel.EditarPerfilViewModel

@Composable
fun EditarPerfilScreen(
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EditarPerfilViewModel = viewModel()
) {
    val state = viewModel.uiState

    // Cada vez que se abre la pantalla se traen los datos actuales desde auth-service.
    LaunchedEffect(Unit) { viewModel.cargar() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVolver) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver al perfil")
            }
            Text("Editar perfil", style = MaterialTheme.typography.headlineMedium)
        }

        if (state.cargando) {
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            FormularioPerfil(viewModel)
        }
    }
}

@Composable
private fun FormularioPerfil(viewModel: EditarPerfilViewModel) {
    val state = viewModel.uiState
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = state.rut,
            onValueChange = {},
            label = { Text("RUT") },
            modifier = Modifier.fillMaxWidth(),
            enabled = false,
            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
            supportingText = { Text("El RUT identifica tu cuenta y no se puede cambiar") }
        )

        OutlinedTextField(
            value = state.nombre,
            onValueChange = viewModel::onNombreChange,
            label = { Text("Nombre completo") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            isError = state.errores.nombre != null,
            supportingText = state.errores.nombre?.let { mensaje -> { Text(mensaje) } },
            leadingIcon = iconoCampo(
                error = state.errores.nombre,
                valido = state.nombre.isNotBlank() && state.errores.nombre == null
            )
        )

        CampoFormateado(
            valor = state.telefono,
            onValorChange = viewModel::onTelefonoChange,
            formatear = viewModel::formatearTelefono,
            label = "Teléfono",
            placeholder = "9 1234 1234",
            modifier = Modifier.fillMaxWidth(),
            prefix = "+56",
            isError = state.errores.telefono != null,
            supportingText = state.errores.telefono ?: "Se usa para recuperar tu contraseña",
            leadingIcon = iconoCampo(
                error = state.errores.telefono,
                valido = state.errores.telefono == null && state.telefono.any { it.isDigit() }
            )
        )

        SelectorOpciones(
            valor = state.region,
            label = "Región",
            opciones = viewModel.regionesDisponibles(),
            onElegir = viewModel::onRegionChange,
            error = state.errores.region
        )

        SelectorOpciones(
            valor = state.comuna,
            label = "Comuna",
            opciones = viewModel.comunasDisponibles(),
            onElegir = viewModel::onComunaChange,
            error = state.errores.comuna,
            habilitado = state.region.isNotBlank(),
            ayuda = if (state.region.isBlank()) "Primero elige una región" else null,
            filtro = state.filtroComuna,
            onFiltroChange = viewModel::onFiltroComunaChange
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Cambiar contraseña", style = MaterialTheme.typography.titleMedium)
            Switch(checked = state.cambiarPassword, onCheckedChange = viewModel::onCambiarPasswordChange)
        }

        // Los campos de contraseña aparecen/desaparecen con animación según el switch.
        AnimatedVisibility(
            visible = state.cambiarPassword,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CampoPassword(
                    valor = state.passwordActual,
                    onValorChange = viewModel::onPasswordActualChange,
                    label = "Contraseña actual",
                    error = state.errores.passwordActual
                )
                CampoPassword(
                    valor = state.passwordNueva,
                    onValorChange = viewModel::onPasswordNuevaChange,
                    label = "Nueva contraseña",
                    error = state.errores.passwordNueva,
                    ayuda = "Mínimo ${Validaciones.PASSWORD_MINIMA} caracteres"
                )
                CampoPassword(
                    valor = state.confirmacion,
                    onValorChange = viewModel::onConfirmacionChange,
                    label = "Confirmar nueva contraseña",
                    error = state.errores.confirmacion
                )
            }
        }

        state.errorGeneral?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        AnimatedVisibility(visible = state.mensajeExito != null, enter = fadeIn(), exit = fadeOut()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text(state.mensajeExito.orEmpty(), color = MaterialTheme.colorScheme.primary)
            }
        }

        Button(
            onClick = viewModel::guardar,
            enabled = !state.guardando,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (state.guardando) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(Modifier.width(8.dp))
                Text("Guardando...")
            } else {
                Text("Guardar cambios")
            }
        }
    }
}
