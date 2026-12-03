package com.example.pavialerta

/**
 * Modelo de datos que representa una calificación registrada
 * para un estudiante en una materia y un parcial determinado.
 */
data class Calificacion(
    val id: Long = 0,
    val estudianteId: Long = 0,
    val materiaId: Long = 0,
    val parcial: Int = 0,
    val tipoEvaluacion: String = "",
    val calificacion: Double = 0.0,
    val fecha: String = ""
)
