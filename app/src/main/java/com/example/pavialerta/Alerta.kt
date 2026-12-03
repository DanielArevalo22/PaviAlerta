package com.example.pavialerta

/**
 * Modelo de datos que representa una alerta de riesgo académico
 * generada a partir de la proyección del rendimiento del estudiante.
 */
data class Alerta(
    val id: Long = 0,
    val estudianteId: Long = 0,
    val materiaId: Long = 0,
    val nivel: String = "",
    val promedioProyectado: Double = 0.0,
    val mensaje: String = "",
    val fecha: String = "",
    val leida: Boolean = false
)
