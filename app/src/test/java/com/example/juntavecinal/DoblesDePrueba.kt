package com.example.juntavecinal

import com.example.juntavecinal.data.remote.*
import com.example.juntavecinal.model.dao.ReservaDao
import com.example.juntavecinal.model.entity.ReservaCache
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import retrofit2.HttpException
import retrofit2.Response

/** Simula la respuesta de error que devuelve el backend: Retrofit la entrega como HttpException. */
internal fun errorHttp(codigo: Int, mensaje: String): HttpException {
    val cuerpo = """{"message":"$mensaje"}""".toResponseBody("application/json".toMediaType())
    return HttpException(Response.error<Any>(codigo, cuerpo))
}

internal class AuthPrueba(private val sesion: Sesion) : AuthApi {
    val registros = mutableListOf<Registro>()
    val logins = mutableListOf<Credenciales>()
    var error: Exception? = null

    override suspend fun registrar(datos: Registro) {
        registros.add(datos)
        error?.let { throw it }
    }

    override suspend fun login(datos: Credenciales): Acceso {
        logins.add(datos)
        error?.let { throw it }
        return Acceso(sesion.usuario.id, datos.rut, sesion.usuario.nombre, sesion.usuario.rol, sesion.token)
    }

    val recuperaciones = mutableListOf<RecuperacionClave>()
    val cambios = mutableListOf<CambioPerfil>()
    val autorizaciones = mutableListOf<String>()
    var perfilGuardado = DatosPerfil(
        sesion.usuario.id, "123456785", sesion.usuario.nombre, "912345678",
        "Región Metropolitana", "Santiago", sesion.usuario.rol
    )

    override suspend fun recuperar(datos: RecuperacionClave) {
        recuperaciones.add(datos)
        error?.let { throw it }
    }

    override suspend fun perfil(auth: String): DatosPerfil {
        autorizaciones.add(auth)
        error?.let { throw it }
        return perfilGuardado
    }

    override suspend fun actualizarPerfil(auth: String, datos: CambioPerfil): DatosPerfil {
        autorizaciones.add(auth)
        cambios.add(datos)
        error?.let { throw it }
        perfilGuardado = perfilGuardado.copy(
            nombre = datos.nombre, telefono = datos.telefono, region = datos.region, comuna = datos.comuna
        )
        return perfilGuardado
    }
}

internal class CachePrueba : ReservaDao {
    private val cuentas = mutableMapOf<Long, MutableStateFlow<List<ReservaCache>>>()
    private fun cuenta(id: Long) = cuentas.getOrPut(id) { MutableStateFlow(emptyList()) }
    fun guardadas(id: Long): List<ReservaCache> = cuenta(id).value
    override fun observar(cuentaId: Long): Flow<List<ReservaCache>> = cuenta(cuentaId)
    override suspend fun borrarCache(cuentaId: Long) { cuenta(cuentaId).value = emptyList() }
    override suspend fun guardar(reservas: List<ReservaCache>) {
        reservas.groupBy { it.cuentaId }.forEach { (id, nuevas) ->
            cuenta(id).value = (cuenta(id).value + nuevas).associateBy { it.reserva.id }.values.toList()
        }
    }
    override suspend fun marcarCancelada(cuentaId: Long, id: Long) {
        cuenta(cuentaId).value = cuenta(cuentaId).value.map {
            if (it.reserva.id == id) it.copy(reserva = it.reserva.copy(estado = "CANCELADA"))
            else it
        }
    }
}

internal class ReservasPrueba : ReservasApi {
    var lista = emptyList<ReservaMovil>()
    var error: Exception? = null
    var ultimoEditado: Long? = null
    var horario: HorarioReserva? = null
    val usuariosConsultados = mutableListOf<Long>()
    val solicitudes = mutableListOf<SolicitudReserva>()

    override suspend fun listar(auth: String, usuarioId: Long): List<ReservaMovil> {
        usuariosConsultados.add(usuarioId)
        error?.let { throw it }
        return lista
    }

    override suspend fun crear(auth: String, datos: SolicitudReserva): ReservaMovil {
        solicitudes.add(datos)
        error?.let { throw it }
        return ReservaMovil(20, datos.usuarioId, datos.nombre, datos.fecha, datos.horaInicioMin,
            datos.horaFinMin, datos.asistentes, datos.observaciones, datos.requiereProyector,
            datos.aceptaReglamento, "PENDIENTE")
    }

    override suspend fun detalle(auth: String, id: Long): DetalleReserva =
        DetalleReserva(2, "2026-11-24", "10:00", "11:00", "PENDIENTE")

    override suspend fun editar(auth: String, id: Long, datos: HorarioReserva): DetalleReserva {
        ultimoEditado = id
        horario = datos
        return DetalleReserva(datos.espacioId, datos.fecha, datos.horaInicio, datos.horaFin, "PENDIENTE")
    }

    override suspend fun cancelar(auth: String, id: Long) {
        error?.let { throw it }
    }
}

internal class FeriadosPrueba(private val datos: List<FeriadoRemoto>) : FeriadosApi {
    var consultas = 0
    var error: Exception? = null

    override suspend fun listar(): RespuestaFeriados {
        consultas++
        error?.let { throw it }
        return RespuestaFeriados(datos)
    }
}

internal class FinanzasPrueba : FinanzasApi {
    var lista = emptyList<Movimiento>()
    var periodo: Pair<String, String>? = null
    val paginas = mutableListOf<Int>()
    var error: Exception? = null
    var consultasDeCuotas = 0
    var datosMovimiento: DatosMovimiento? = null
    var datosPago: DatosPago? = null

    override suspend fun resumen(auth: String, desde: String, hasta: String): Resumen {
        periodo = desde to hasta
        return Resumen(BigDecimal.TEN, BigDecimal.ONE, BigDecimal("9"))
    }

    override suspend fun movimientos(auth: String, desde: String, hasta: String, pagina: Int): Pagina<Movimiento> {
        assertEquals(periodo, desde to hasta)
        paginas.add(pagina)
        return Pagina(lista.drop(pagina).take(1), lista.size)
    }

    override suspend fun cuotasPendientes(auth: String, pagina: Int): Pagina<CuotaPendiente> {
        consultasDeCuotas++
        assertEquals(0, pagina)
        return Pagina(listOf(CuotaPendiente(3, 7, "Cuota mensual", BigDecimal("3000"))), 1)
    }

    override suspend fun crear(auth: String, datos: DatosMovimiento) {
        error?.let { throw it }
        datosMovimiento = datos
    }

    override suspend fun registrarPago(auth: String, datos: DatosPago) {
        datosPago = datos
    }
}
