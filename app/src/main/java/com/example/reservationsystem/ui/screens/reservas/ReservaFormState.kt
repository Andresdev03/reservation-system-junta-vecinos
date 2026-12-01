package com.example.reservationsystem.ui.screens.reservas

import java.util.UUID

data class ReservaFormState(
    val solicitante: String = "",
    val dependenciaId: Long? = null,
    val dependenciaNombre: String = "",
    val fecha: String = "",
    val horaInicio: String = "",
    val horaFin: String = "",
    val motivo: String = "",
    val claveIdempotencia: String = UUID.randomUUID().toString(),
    val solicitanteError: String? = null,
    val dependenciaError: String? = null,
    val fechaError: String? = null,
    val horaInicioError: String? = null,
    val horaFinError: String? = null,
    val motivoError: String? = null,
    val duplicidadError: String? = null
) {
    val tieneErrores: Boolean
        get() = solicitanteError != null ||
                dependenciaError != null ||
                fechaError != null ||
                horaInicioError != null ||
                horaFinError != null ||
                motivoError != null ||
                duplicidadError != null
}