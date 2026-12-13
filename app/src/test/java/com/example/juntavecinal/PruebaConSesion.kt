package com.example.juntavecinal

import com.example.juntavecinal.data.remote.Perfil
import com.example.juntavecinal.data.remote.Rol
import com.example.juntavecinal.data.remote.Sesion
import com.example.juntavecinal.viewmodel.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before

@OptIn(ExperimentalCoroutinesApi::class)
abstract class PruebaConSesion {
    protected val dispatcher = StandardTestDispatcher()
    protected val vecino = Sesion("token-ana", Perfil(7, "Ana", Rol.VECINO))

    @Before
    fun prepararSesion() {
        Dispatchers.setMain(dispatcher)
        SessionManager.cerrarSesion()
    }

    @After
    fun limpiarSesion() {
        SessionManager.cerrarSesion()
        Dispatchers.resetMain()
    }
}
