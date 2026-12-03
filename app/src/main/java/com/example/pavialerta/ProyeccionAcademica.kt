package com.example.pavialerta

import java.text.SimpleDateFormat
import java.util.Date

/**
 * Motor de proyección del rendimiento académico y clasificación de riesgo.
 *
 * Recibe las calificaciones registradas (por materia, parcial y tipo de evaluación)
 * y calcula:
 *  - El promedio final proyectado del estudiante.
 *  - El promedio actual.
 *  - Las materias que requieren refuerzo (riesgo alto).
 *  - Recomendaciones personalizadas para el docente y el representante.
 */
object ProyeccionAcademica {

    const val ESCALA_NOTAS = 5.0
    const val UMBRAL_RIESGO_ALTO = 3.0
    const val UMBRAL_RIESGO_MEDIO = 3.5

    // ---------- PROYECCIÓN ----------

    fun proyectarPromedioFinal(calificaciones: List<Calificacion>): Double {
        if (calificaciones.isEmpty()) {
            return 0.0
        }

        val proyeccionesPorMateria = calificaciones
            .groupBy { it.materiaId }
            .values
            .map { materiasCalificaciones -> proyectarMateria(materiasCalificaciones) }

        if (proyeccionesPorMateria.isEmpty()) {
            return 0.0
        }

        return proyeccionesPorMateria.sum() / proyeccionesPorMateria.size
    }

    fun proyectarMateria(calificaciones: List<Calificacion>): Double {
        val promediosPorParcial = calificaciones
            .groupBy { it.parcial }
            .map { parcial -> parcial.key to promedio(parcial.value.map { it.calificacion }) }
            .sortedBy { it.first }

        if (promediosPorParcial.isEmpty()) {
            return 0.0
        }

        val ultimo = promediosPorParcial.last()

        // Con un solo parcial no hay tendencia: la proyección es ese mismo promedio.
        // (Antes se leía el penúltimo antes de comprobar el tamaño y fallaba con un solo parcial.)
        val pendiente = if (promediosPorParcial.size > 1) {
            val penultimo = promediosPorParcial[promediosPorParcial.size - 2]
            (ultimo.second - penultimo.second) / (ultimo.first - penultimo.first).toDouble()
        } else {
            0.0
        }

        val proximaEvaluacion = ultimo.first + 1
        val proyectado = (ultimo.second + pendiente * (proximaEvaluacion - ultimo.first))
            .coerceIn(0.0, ESCALA_NOTAS)

        return proyectado
    }

    private fun promedio(calificaciones: List<Double>): Double {
        if (calificaciones.isEmpty()) {
            return 0.0
        }
        return calificaciones.sum() / calificaciones.size
    }

    // ---------- ANÁLISIS COMPARATIVO ----------

    fun promedioActual(calificaciones: List<Calificacion>): Double {
        if (calificaciones.isEmpty()) {
            return 0.0
        }
        return calificaciones.map { it.calificacion }.sum() / calificaciones.size
    }

    // ---------- CLASIFICACIÓN DE RIESGO ----------

    fun clasificarRiesgo(promedioProyectado: Double): String {
        return when {
            promedioProyectado < UMBRAL_RIESGO_ALTO -> "alto"
            promedioProyectado < UMBRAL_RIESGO_MEDIO -> "medio"
            else -> "bajo"
        }
    }

    fun materiasEnRiesgo(calificaciones: List<Calificacion>): List<Calificacion> {
        val porMateria = calificaciones.groupBy { it.materiaId }
        val enRiesgo = mutableListOf<Calificacion>()

        porMateria.forEach { _, materiasCalificaciones ->
            val proyectado = proyectarMateria(materiasCalificaciones)
            if (proyectado < UMBRAL_RIESGO_ALTO) {
                enRiesgo.addAll(materiasCalificaciones)
            }
        }

        return enRiesgo.distinctBy { it.materiaId }
    }

    // ---------- RECOMENDACIONES ----------

    fun generarRecomendaciones(
        calificaciones: List<Calificacion>
    ): List<String> {
        val recomendaciones = mutableListOf<String>()
        val materias = materiasEnRiesgo(calificaciones)

        materias.forEach { materia ->
            val materiasCalificaciones = calificaciones.filter { it.materiaId == materia.materiaId }
            val proyectado = proyectarMateria(materiasCalificaciones)
            val actual = promedioActual(materiasCalificaciones)

            recomendaciones.add(
                "Docente: Reforzar la materia ${materia.materiaId} " +
                    "con estrategias de apoyo, ya que el proyectado es ${"%.2f".format(proyectado)} " +
                    "y el rendimiento actual es ${"%.2f".format(actual)}."
            )

            recomendaciones.add(
                "Representante: Acompañar en casa al estudiante, " +
                    "ya que la proyección indica riesgo de bajo rendimiento " +
                    "en la materia ${materia.materiaId}."
            )
        }

        return recomendaciones
    }

    // ---------- ALERTAS ----------

    fun generarAlertas(calificaciones: List<Calificacion>): List<Alerta> {
        val alertas = mutableListOf<Alerta>()
        val materias = materiasEnRiesgo(calificaciones)
        val fecha = SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(Date())

        materias.forEach { materia ->
            val materiasCalificaciones = calificaciones.filter { it.materiaId == materia.materiaId }
            val proyectado = proyectarMateria(materiasCalificaciones)
            val riesgo = clasificarRiesgo(proyectado)
            val estudianteId = materiasCalificaciones.firstOrNull()?.estudianteId ?: 0L

            alertas.add(
                Alerta(
                    estudianteId = estudianteId,
                    materiaId = materia.materiaId,
                    nivel = riesgo,
                    promedioProyectado = proyectado,
                    mensaje = "El estudiante ${estudianteId} presenta proyección de riesgo " +
                        "(${riesgo}) en la materia ${materia.materiaId} " +
                        "con promedio proyectado ${"%.2f".format(proyectado)}.",
                    fecha = fecha,
                    leida = false
                )
            )
        }

        return alertas
    }
}
