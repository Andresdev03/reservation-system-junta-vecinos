package com.example.reservationsystem.data.remote

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object SessionStore {
    @Volatile
    var token: String? = null
        private set

    private val _sesionExpirada = MutableStateFlow(false)
    val sesionExpirada: StateFlow<Boolean> = _sesionExpirada.asStateFlow()

    fun iniciar(nuevoToken: String) {
        token = nuevoToken
        _sesionExpirada.value = false
    }

    fun cerrar() {
        token = null
    }

    fun expirar() {
        if (token != null) {
            token = null
            _sesionExpirada.value = true
        }
    }

    fun expiracionAtendida() {
        _sesionExpirada.value = false
    }
}