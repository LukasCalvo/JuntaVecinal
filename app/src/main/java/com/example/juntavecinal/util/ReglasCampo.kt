package com.example.juntavecinal.util

/**
 * Regla de validación de un campo de formulario.
 *
 * La clase base define el algoritmo común (método plantilla): primero revisa si el
 * campo está vacío y, si no lo está, delega en [revisar], que cada subclase
 * sobrescribe con su propia regla. Así todos los campos se validan con la misma
 * llamada [validar], sin importar de qué tipo sean (polimorfismo).
 */
abstract class ReglaCampo(private val mensajeVacio: String) {

    /** Devuelve el mensaje de error o null si el valor es válido. */
    fun validar(valor: String): String? = if (estaVacio(valor)) mensajeVacio else revisar(valor)

    /** Por defecto, un campo vacío es uno en blanco. Algunas reglas lo redefinen. */
    protected open fun estaVacio(valor: String): Boolean = valor.isBlank()

    /** Regla propia del campo, que solo se aplica si el campo no está vacío. */
    protected abstract fun revisar(valor: String): String?
}

/** Texto con un largo mínimo y máximo (sin contar espacios al inicio y al final). */
open class ReglaTexto(
    mensajeVacio: String,
    private val minimo: Int,
    private val maximo: Int
) : ReglaCampo(mensajeVacio) {
    override fun revisar(valor: String): String? {
        val largo = valor.trim().length
        return when {
            largo < minimo -> "Debe tener al menos $minimo caracteres"
            largo > maximo -> "Máximo $maximo caracteres"
            else -> null
        }
    }
}

class ReglaNombre : ReglaTexto("Ingresa tu nombre completo", minimo = 3, maximo = 120)

class ReglaRut : ReglaCampo("Ingresa tu RUT") {
    override fun revisar(valor: String): String? =
        if (Rut.esValido(valor)) null else "RUT inválido (ej: 12.345.678-5)"
}

class ReglaTelefono(private val largo: Int) : ReglaCampo("Ingresa tu teléfono") {
    /** Un teléfono sin ningún dígito cuenta como vacío, aunque tenga otros caracteres. */
    override fun estaVacio(valor: String): Boolean = valor.none { it.isDigit() }

    override fun revisar(valor: String): String? =
        if (valor.count { it.isDigit() } < largo) "Debe tener $largo dígitos" else null
}

class ReglaPassword(private val minimo: Int, private val maximo: Int) : ReglaCampo("Crea una contraseña") {
    // La contraseña se mide tal cual: los espacios también cuentan.
    override fun revisar(valor: String): String? = when {
        valor.length < minimo -> "Debe tener al menos $minimo caracteres"
        valor.length > maximo -> "Máximo $maximo caracteres"
        else -> null
    }
}

/** Selección obligatoria de una lista (región, comuna): basta con que no esté vacía. */
class ReglaSeleccion(mensajeVacio: String) : ReglaCampo(mensajeVacio) {
    override fun revisar(valor: String): String? = null
}
