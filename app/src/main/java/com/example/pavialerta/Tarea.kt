package com.example.pavialerta

/**
 * Modelo de datos que representa una tarea asignada a un estudiante.
 */
data class Tarea(
    val id: Long = 0,
    val estudianteId: Long = 0,
    val materiaId: Long = 0,
    val descripcion: String = "",
    val estado: String = "",
    val fechaEntrega: String = "",
    val calificacion: Double? = null
)
