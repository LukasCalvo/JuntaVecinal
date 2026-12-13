package com.example.juntavecinal.data.remote

import com.google.gson.JsonParseException
import com.google.gson.JsonParser
import java.io.IOException
import retrofit2.HttpException

/**
 * Errores que puede devolver una petición al backend o a la API externa.
 *
 * Es una jerarquía sellada: cada tipo de error es una subclase con su propio
 * mensaje para el usuario, y los ViewModels pueden preguntar por el tipo
 * (`is ErrorApi.SesionVencida`) o por sus propiedades sin conocer el código HTTP.
 */
sealed class ErrorApi(val codigo: Int, mensaje: String) : Exception(mensaje) {

    /** Si es true, la sesión guardada ya no sirve y hay que volver al login. */
    open val cierraSesion: Boolean = false

    /** 401: el token venció o no es válido. */
    class SesionVencida : ErrorApi(401, "Tu sesión venció. Vuelve a iniciar sesión.") {
        override val cierraSesion = true
    }

    /** 403: el rol de la cuenta no permite la acción. */
    class SinPermiso : ErrorApi(403, "Tu cuenta no tiene permiso para esta acción.")

    /** 404: el registro pedido no existe. */
    class NoEncontrado(detalle: String?) : ErrorApi(404, detalle ?: "El registro ya no está disponible.")

    /** 409: choca con otro registro, por ejemplo una reserva en el mismo horario. */
    class Conflicto(detalle: String?) :
        ErrorApi(409, detalle ?: "La operación entra en conflicto con un registro existente.")

    /** 5xx: el servicio está caído o falló internamente. */
    class ServicioNoDisponible(codigo: Int) : ErrorApi(codigo, "El servicio no está disponible en este momento.")

    /** Otros 4xx (por ejemplo 400): el servidor rechazó los datos enviados. */
    class DatosRechazados(codigo: Int, detalle: String?) :
        ErrorApi(codigo, detalle ?: "Revisa los datos e inténtalo de nuevo.")

    /** No hubo respuesta: sin internet o el backend está apagado. */
    class SinConexion : ErrorApi(0, "No se pudo conectar. Revisa la conexión e inténtalo de nuevo.")

    /** Hubo respuesta, pero no se pudo leer. */
    class RespuestaInvalida : ErrorApi(0, "El servicio devolvió una respuesta inválida.")

    companion object {
        /** Crea la subclase que corresponde a un código HTTP. */
        fun desdeHttp(codigo: Int, detalle: String?): ErrorApi = when (codigo) {
            401 -> SesionVencida()
            403 -> SinPermiso()
            404 -> NoEncontrado(detalle)
            409 -> Conflicto(detalle)
            in 500..599 -> ServicioNoDisponible(codigo)
            else -> DatosRechazados(codigo, detalle)
        }
    }
}

internal suspend fun <T> peticion(accion: suspend () -> T): Result<T> = try {
    Result.success(accion())
} catch (error: HttpException) {
    val detalle = runCatching {
        error.response()?.errorBody()?.use { cuerpo ->
            val json = JsonParser.parseString(cuerpo.string()).asJsonObject
            sequenceOf("message", "detail").mapNotNull { campo ->
                json.get(campo)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf(String::isNotBlank)
            }.firstOrNull()
        }
    }.getOrNull()
    Result.failure(ErrorApi.desdeHttp(error.code(), detalle))
} catch (_: IOException) {
    Result.failure(ErrorApi.SinConexion())
} catch (_: JsonParseException) {
    Result.failure(ErrorApi.RespuestaInvalida())
}
