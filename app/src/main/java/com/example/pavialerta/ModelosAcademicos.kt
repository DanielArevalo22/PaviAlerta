package com.example.pavialerta

/**
 * MODULO 1 - Modelos de la estructura académica:
 * cursos, materias y vínculos representante-estudiante.
 */

data class Curso(
    val id: Long = 0,
    val codigo: String,
    val nombre: String,
    val paralelo: String = "",
    val periodo: String = ""
) {
    val descripcion: String
        get() = listOf(nombre, paralelo).filter { it.isNotBlank() }.joinToString(" ") +
            if (periodo.isNotBlank()) " ($periodo)" else ""

    override fun toString(): String = "$codigo - $descripcion"
}

data class Materia(
    val id: Long = 0,
    val codigo: String,
    val nombre: String,
    val cursoId: Long,
    val docenteId: Long? = null,
    // Campos de solo lectura obtenidos por JOIN
    val cursoCodigo: String = "",
    val cursoDescripcion: String = "",
    val docenteNombre: String = ""
) {
    override fun toString(): String = "$codigo - $nombre"
}

data class VinculoRepresentante(
    val id: Long = 0,
    val representanteId: Long,
    val estudianteId: Long,
    val parentesco: String,
    // Campos de solo lectura obtenidos por JOIN
    val representanteNombre: String = "",
    val representanteEmail: String = "",
    val estudianteCedula: String = "",
    val estudianteNombre: String = ""
)

/** Conteos para el panel del administrador. */
data class ResumenInstitucional(
    val usuarios: Int,
    val estudiantes: Int,
    val cursos: Int,
    val materias: Int,
    val vinculos: Int,
    val estudiantesSinCurso: Int
)

/** Resumen académico rápido de un estudiante (vista del representante). */
data class ResumenEstudiante(
    val estudiante: Registro,
    val curso: Curso?,
    val materias: List<Materia>,
    val promedioActual: Double?,
    val totalCalificaciones: Int,
    val inasistencias: Int,
    val inasistenciasJustificadas: Int,
    val tareasPendientes: Int,
    val tareasAtrasadas: Int,
    val alertasActivas: Int
)

object Parentescos {
    val LISTA = listOf("Madre", "Padre", "Tutor legal", "Abuelo/a", "Tío/a", "Hermano/a", "Otro")
}
