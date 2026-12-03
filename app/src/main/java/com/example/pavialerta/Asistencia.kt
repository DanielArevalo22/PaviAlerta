package com.example.pavialerta

/**
 * Modelo de datos que representa la asistencia (presente / ausente)
 * de un estudiante en una fecha determinada, con indicacion de
 * si la ausencia fue justificada.
 */
data class Asistencia(
    val id: Long = 0,
    val estudianteId: Long = 0,
    val fecha: String = "",
    val presente: Boolean = true,
    val justificada: Boolean = false
)
