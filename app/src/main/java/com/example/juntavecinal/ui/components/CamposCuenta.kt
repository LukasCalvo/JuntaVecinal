package com.example.juntavecinal.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp

/** Campo de contraseña con botón para mostrarla y el ícono de error/válido. */
@Composable
fun CampoPassword(
    valor: String,
    onValorChange: (String) -> Unit,
    label: String,
    error: String?,
    modifier: Modifier = Modifier,
    ayuda: String? = null
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = valor,
        onValueChange = onValorChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        isError = error != null,
        supportingText = (error ?: ayuda)?.let { texto -> { Text(texto) } },
        leadingIcon = iconoCampo(error = error, valido = error == null && valor.isNotEmpty()),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = if (visible) "Ocultar contraseña" else "Mostrar contraseña"
                )
            }
        }
    )
}

/**
 * Campo de solo lectura que abre una lista para elegir (región o comuna).
 * Si se pasa [onFiltroChange], la lista incluye un buscador.
 */
@Composable
fun SelectorOpciones(
    valor: String,
    label: String,
    opciones: List<String>,
    onElegir: (String) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    ayuda: String? = null,
    filtro: String = "",
    onFiltroChange: ((String) -> Unit)? = null
) {
    var abierto by remember { mutableStateOf(false) }
    Column(modifier) {
        OutlinedTextField(
            value = valor,
            onValueChange = {},
            label = { Text(label) },
            modifier = Modifier.fillMaxWidth(),
            readOnly = true,
            enabled = habilitado,
            isError = error != null,
            supportingText = (error ?: ayuda)?.let { texto -> { Text(texto) } },
            leadingIcon = iconoCampo(error = error, valido = error == null && valor.isNotBlank()),
            trailingIcon = {
                TextButton(onClick = { abierto = true }, enabled = habilitado) { Text("Elegir") }
            }
        )
        DropdownMenu(
            expanded = abierto,
            onDismissRequest = { abierto = false },
            modifier = Modifier.fillMaxWidth(0.9f)
        ) {
            if (onFiltroChange != null) {
                OutlinedTextField(
                    value = filtro,
                    onValueChange = onFiltroChange,
                    label = { Text("Buscar") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    singleLine = true
                )
            }
            if (opciones.isEmpty()) {
                DropdownMenuItem(text = { Text("Sin resultados") }, onClick = { })
            } else {
                opciones.forEach { opcion ->
                    DropdownMenuItem(
                        text = { Text(opcion) },
                        onClick = {
                            onElegir(opcion)
                            abierto = false
                        }
                    )
                }
            }
        }
    }
}
