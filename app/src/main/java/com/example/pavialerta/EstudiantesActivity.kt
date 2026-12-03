package com.example.pavialerta

import android.content.Intent
import androidx.appcompat.app.AlertDialog

/**
 * MODULO 1 - Estudiantes.
 *  - Administrador: ve todos, los registra (RegistroActivity), edita/elimina
 *    (ConsultaActivity) y cambia su curso.
 *  - Docente: solo consulta los estudiantes de los cursos donde dicta clases.
 */
class EstudiantesActivity : ListaGestionActivity<Registro>() {

    override val permiso = Permiso.CONSULTAR_ESTUDIANTES
    override val titulo get() = if (esGestor) "Estudiantes" else "Mis estudiantes"
    override val textoAgregar = "Nuevo estudiante"
    override val textoVacio get() = if (esGestor) "No hay estudiantes registrados."
    else "No hay estudiantes en los cursos donde tiene materias asignadas."

    private val esGestor get() = usuario.rolEnum?.tiene(Permiso.GESTIONAR_ESTUDIANTES) == true
    private var cursos: Map<Long, Curso> = emptyMap()
    private var opcionesCurso: List<Curso?> = emptyList()

    override fun puedeAgregar() = esGestor

    override fun cargarItems(): List<Registro> {
        cursos = repo.listarCursos().associateBy { it.id }
        val estudiantes = repo.estudiantesVisiblesPara(usuario)
        // Filtro por curso: "Todos", "Sin curso" (solo gestor) y los cursos presentes
        val presentes = estudiantes.mapNotNull { it.cursoId }.distinct().mapNotNull { cursos[it] }
            .sortedBy { it.codigo }
        opcionesCurso = presentes
        mostrarFiltro(
            "Filtrar por curso",
            listOf("Todos los cursos") + (if (esGestor) listOf("Sin curso asignado") else emptyList()) +
                presentes.map { it.toString() }
        )
        return estudiantes
    }

    override fun pasaFiltro(item: Registro, posicionFiltro: Int): Boolean {
        if (posicionFiltro == 0) return true
        if (esGestor && posicionFiltro == 1) return item.cursoId == null
        val indice = posicionFiltro - if (esGestor) 2 else 1
        return item.cursoId != null && item.cursoId == opcionesCurso.getOrNull(indice)?.id
    }

    override fun textoBusqueda(item: Registro) = "${item.cedula} ${item.nombres} ${item.apellidos}"

    override fun describir(item: Registro) = DosLineasAdapter.Fila(
        titulo = "${item.apellidos} ${item.nombres}",
        subtitulo = "C.I. ${item.cedula} · ${item.cursoId?.let { cursos[it]?.descripcion } ?: "Sin curso"}",
        etiqueta = item.cursoId?.let { cursos[it]?.codigo } ?: "SIN CURSO",
        color = if (item.cursoId == null) R.color.estado_inactivo else colorDeRol(usuario.rolEnum)
    )

    override fun alAgregar() {
        startActivity(Intent(this, RegistroActivity::class.java))
    }

    override fun alTocar(item: Registro) {
        if (!esGestor) {
            mostrarFicha(item)
            return
        }
        opciones(
            item.nombreCompleto,
            "Ver ficha" to { mostrarFicha(item) },
            "Editar o eliminar datos" to {
                startActivity(
                    Intent(this, ConsultaActivity::class.java)
                        .putExtra(ConsultaActivity.EXTRA_CEDULA, item.cedula)
                )
            },
            "Cambiar curso" to { cambiarCurso(item) }
        )
    }

    private fun cambiarCurso(item: Registro) {
        val lista = repo.listarCursos()
        if (lista.isEmpty()) {
            toast("Primero registre cursos en \"Cursos y matrículas\"")
            return
        }
        val etiquetas = (listOf("Sin curso") + lista.map { it.toString() }).toTypedArray()
        val actual = lista.indexOfFirst { it.id == item.cursoId } + 1
        AlertDialog.Builder(this)
            .setTitle("Curso de ${item.nombreCompleto}")
            .setSingleChoiceItems(etiquetas, actual) { dialogo, indice ->
                repo.asignarCurso(item.id, if (indice == 0) null else lista[indice - 1].id)
                toast("Curso actualizado")
                dialogo.dismiss()
                recargar()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun mostrarFicha(item: Registro) {
        val curso = item.cursoId?.let { cursos[it] }
        val representantes = repo.listarVinculos(estudianteId = item.id)
        val materias = repo.materiasDeEstudiante(item.id)
        val texto = buildString {
            appendLine("Cédula: ${item.cedula}")
            appendLine("Edad: ${item.edad}")
            appendLine("Fecha de nacimiento: ${item.fechaNacimiento}")
            appendLine("Curso: ${curso?.descripcion ?: "Sin curso asignado"}")
            appendLine()
            appendLine("Representantes:")
            if (representantes.isEmpty()) appendLine("  (sin representantes vinculados)")
            representantes.forEach { appendLine("  • ${it.representanteNombre.ifBlank { it.representanteEmail }} (${it.parentesco})") }
            appendLine()
            appendLine("Materias:")
            if (materias.isEmpty()) append("  (sin materias)")
            append(materias.joinToString("\n") { "  • ${it.nombre}" })
        }
        AlertDialog.Builder(this)
            .setTitle(item.nombreCompleto)
            .setMessage(texto)
            .setPositiveButton("Cerrar", null)
            .show()
    }
}
