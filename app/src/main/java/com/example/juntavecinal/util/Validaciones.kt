package com.example.juntavecinal.util

/**
 * Reglas de los formularios de cuenta (registro, recuperación y perfil).
 * Están fuera de los Composables y de los ViewModels para que todas las
 * pantallas validen igual y se puedan probar con JUnit.
 */
object Validaciones {
    const val PASSWORD_MINIMA = 6
    const val PASSWORD_MAXIMA = 128
    const val LARGO_TELEFONO = 9

    fun formatearTelefono(valor: String): String {
        val digitos = valor.filter { it.isDigit() }.take(LARGO_TELEFONO)
        val sb = StringBuilder()
        digitos.forEachIndexed { i, c ->
            if (i == 1 || i == 5) sb.append(' ')
            sb.append(c)
        }
        return sb.toString()
    }

    // Cada campo tiene su regla (ver ReglasCampo.kt); todas se usan igual con validar().
    val nombre: ReglaCampo = ReglaNombre()
    val rut: ReglaCampo = ReglaRut()
    val telefono: ReglaCampo = ReglaTelefono(LARGO_TELEFONO)
    val region: ReglaCampo = ReglaSeleccion("Selecciona tu región")
    val comuna: ReglaCampo = ReglaSeleccion("Selecciona tu comuna")
    val password: ReglaCampo = ReglaPassword(PASSWORD_MINIMA, PASSWORD_MAXIMA)

    fun errorDeNombre(nombre: String): String? = this.nombre.validar(nombre)
    fun errorDeRut(rut: String): String? = this.rut.validar(rut)
    fun errorDeTelefono(telefono: String): String? = this.telefono.validar(telefono)
    fun errorDeRegion(region: String): String? = this.region.validar(region)
    fun errorDeComuna(comuna: String): String? = this.comuna.validar(comuna)
    fun errorDePassword(password: String): String? = this.password.validar(password)

    fun errorDeConfirmacion(confirmacion: String, password: String): String? = when {
        confirmacion.isBlank() -> "Confirma tu contraseña"
        confirmacion != password -> "Las contraseñas no coinciden"
        else -> null
    }
}
