package com.example.pavialerta

/**
 * Modelo de datos que representa una alerta de riesgo académico
 * generada a partir de la proyección del rendimiento del estudiante.
 *
 * MODULO 5:
 *  - [tipo]: riesgo (por materia), asistencia o tareas.
 *  - [leida]: alguien ya la revisó (deja de contarse como "nueva").
 *  - [resuelta]: la situación ya se superó (deja de estar activa).
 */
data class Alerta(
    val id: Long = 0,
    val estudianteId: Long = 0,
    val materiaId: Long = 0,
    val nivel: String = "",
    val promedioProyectado: Double = 0.0,
    val mensaje: String = "",
    val fecha: String = "",
    val leida: Boolean = false,
    val tipo: String = TIPO_RIESGO,
    val resuelta: Boolean = false
) {
    companion object {
        const val TIPO_RIESGO = "riesgo"
        const val TIPO_ASISTENCIA = "asistencia"
        const val TIPO_TAREAS = "tareas"
    }
}
