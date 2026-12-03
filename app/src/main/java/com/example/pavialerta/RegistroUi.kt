package com.example.pavialerta

import android.app.Activity
import android.app.DatePickerDialog
import android.widget.Spinner
import androidx.annotation.ColorRes
import java.util.Calendar

/**
 * MODULO 2 - Piezas de interfaz compartidas por las pantallas de registro e historial.
 */

/** Extra opcional para abrir una pantalla con un estudiante ya seleccionado. */
const val EXTRA_ESTUDIANTE_ID = "estudiante_id"

/** Calendario para elegir una fecha dd/MM/yyyy; por defecto no permite fechas futuras. */
fun Activity.elegirFecha(actual: String, permitirFuturo: Boolean = false, alElegir: (String) -> Unit) {
    val c = Calendar.getInstance()
    RegistroAcademico.parsearFecha(actual)?.let { c.time = it }
    DatePickerDialog(
        this,
        { _, anio, mes, dia -> alElegir(RegistroAcademico.formatearFecha(dia, mes + 1, anio)) },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)
    ).apply {
        if (!permitirFuturo) datePicker.maxDate = System.currentTimeMillis()
    }.show()
}

/**
 * Carga los estudiantes como "Apellidos Nombres · CURSO" y selecciona [seleccionId] si está.
 * Devuelve la lista en el mismo orden que el Spinner.
 */
fun Spinner.cargarEstudiantes(repo: AcademicoRepository, estudiantes: List<Registro>, seleccionId: Long = -1L): List<Registro> {
    val cursos = repo.listarCursos().associateBy { it.id }
    val ordenados = estudiantes.sortedWith(compareBy({ it.apellidos.lowercase() }, { it.nombres.lowercase() }))
    val textos = if (ordenados.isEmpty()) {
        listOf("No tiene estudiantes asignados")
    } else {
        ordenados.map { e -> "${e.apellidos} ${e.nombres} · ${e.cursoId?.let { cursos[it]?.codigo } ?: "Sin curso"}" }
    }
    cargar(textos, ordenados.indexOfFirst { it.id == seleccionId }.coerceAtLeast(0))
    isEnabled = ordenados.isNotEmpty()
    return ordenados
}

/** Color de una nota según los umbrales de riesgo. */
@ColorRes
fun colorDeNota(nota: Double?): Int = when {
    nota == null -> R.color.riesgo_sin_datos
    nota < ProyeccionAcademica.UMBRAL_RIESGO_ALTO -> R.color.riesgo_alto
    nota < ProyeccionAcademica.UMBRAL_RIESGO_MEDIO -> R.color.riesgo_medio
    else -> R.color.riesgo_bajo
}

@ColorRes
fun colorDeEstadoTarea(estado: String): Int = when (estado) {
    DBHelper.ESTADO_TAREA_ENTREGADA -> R.color.riesgo_bajo
    DBHelper.ESTADO_TAREA_ATRASADA -> R.color.riesgo_alto
    else -> R.color.riesgo_medio
}

/** Nombre legible de una materia por id ("Materia no registrada" si no existe). */
fun nombreMateria(materias: Map<Long, Materia>, id: Long): String = materias[id]?.nombre ?: "Materia no registrada"
