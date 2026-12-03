package com.example.pavialerta

import android.view.LayoutInflater
import android.widget.EditText
import androidx.appcompat.app.AlertDialog

/**
 * MODULO 1 - Cursos y matrículas (solo administrador).
 * CRUD de cursos y matrícula de estudiantes en cada curso.
 */
class CursosActivity : ListaGestionActivity<Curso>() {

    override val permiso = Permiso.GESTIONAR_CURSOS
    override val titulo = "Cursos y matrículas"
    override val textoAgregar = "Nuevo curso"
    override val textoVacio = "No hay cursos registrados. Cree uno o impórtelos desde Excel/CSV."

    private var estudiantesPorCurso: Map<Long, Int> = emptyMap()
    private var materiasPorCurso: Map<Long, Int> = emptyMap()

    override fun cargarItems(): List<Curso> {
        estudiantesPorCurso = repo.contarEstudiantesPorCurso()
        materiasPorCurso = repo.listarMaterias().groupingBy { it.cursoId }.eachCount()
        return repo.listarCursos()
    }

    override fun textoBusqueda(item: Curso) = "${item.codigo} ${item.nombre} ${item.paralelo} ${item.periodo}"

    override fun describir(item: Curso) = DosLineasAdapter.Fila(
        titulo = "${item.codigo} · ${item.nombre} ${item.paralelo}".trim(),
        subtitulo = "Periodo ${item.periodo.ifBlank { "—" }} · ${materiasPorCurso[item.id] ?: 0} materia(s)",
        etiqueta = "${estudiantesPorCurso[item.id] ?: 0} est.",
        color = R.color.rol_administrador
    )

    override fun alAgregar() = mostrarFormulario(null)

    override fun alTocar(item: Curso) {
        opciones(
            item.toString(),
            "Matricular / retirar estudiantes" to { matricular(item) },
            "Ver estudiantes matriculados" to { verEstudiantes(item) },
            "Editar curso" to { mostrarFormulario(item) },
            "Eliminar curso" to { eliminar(item) }
        )
    }

    private fun mostrarFormulario(existente: Curso?) {
        val vista = LayoutInflater.from(this).inflate(R.layout.dialog_curso, null)
        val etCodigo = vista.findViewById<EditText>(R.id.etCodigoCurso)
        val etNombre = vista.findViewById<EditText>(R.id.etNombreCurso)
        val etParalelo = vista.findViewById<EditText>(R.id.etParaleloCurso)
        val etPeriodo = vista.findViewById<EditText>(R.id.etPeriodoCurso)
        existente?.let {
            etCodigo.setText(it.codigo)
            etNombre.setText(it.nombre)
            etParalelo.setText(it.paralelo)
            etPeriodo.setText(it.periodo)
        }
        dialogoFormulario(if (existente == null) "Nuevo curso" else "Editar curso", vista) {
            val curso = Curso(
                id = existente?.id ?: 0,
                codigo = etCodigo.text.toString(),
                nombre = etNombre.text.toString(),
                paralelo = etParalelo.text.toString(),
                periodo = etPeriodo.text.toString()
            )
            when (val r = repo.guardarCurso(curso)) {
                is Resultado.Exito -> { toast("Curso guardado"); recargar(); true }
                is Resultado.Error -> { toast(r.mensaje, largo = true); false }
            }
        }
    }

    /** Lista los estudiantes sin curso + los de este curso; los marcados quedan matriculados aquí. */
    private fun matricular(curso: Curso) {
        val delCurso = repo.estudiantesDeCurso(curso.id)
        val candidatos = delCurso + repo.estudiantesSinCurso()
        if (candidatos.isEmpty()) {
            toast("No hay estudiantes sin curso para matricular", largo = true)
            return
        }
        val etiquetas = candidatos.map { "${it.apellidos} ${it.nombres} · ${it.cedula}" }.toTypedArray()
        val marcados = BooleanArray(candidatos.size) { it < delCurso.size }
        AlertDialog.Builder(this)
            .setTitle("Matrícula · ${curso.codigo}")
            .setMultiChoiceItems(etiquetas, marcados) { _, indice, marcado -> marcados[indice] = marcado }
            .setPositiveButton("Guardar") { _, _ ->
                repo.enTransaccion {
                    candidatos.forEachIndexed { i, estudiante ->
                        val estabaAqui = estudiante.cursoId == curso.id
                        if (marcados[i] && !estabaAqui) repo.asignarCurso(estudiante.id, curso.id)
                        if (!marcados[i] && estabaAqui) repo.asignarCurso(estudiante.id, null)
                    }
                }
                toast("Matrícula actualizada: ${marcados.count { it }} estudiante(s) en ${curso.codigo}")
                recargar()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun verEstudiantes(curso: Curso) {
        val estudiantes = repo.estudiantesDeCurso(curso.id)
        AlertDialog.Builder(this)
            .setTitle("${curso.codigo} (${estudiantes.size})")
            .setItems(
                if (estudiantes.isEmpty()) arrayOf("Sin estudiantes matriculados")
                else estudiantes.map { "${it.apellidos} ${it.nombres} · ${it.cedula}" }.toTypedArray(),
                null
            )
            .setPositiveButton("Cerrar", null)
            .show()
    }

    private fun eliminar(curso: Curso) {
        confirmar(
            "Eliminar curso",
            "¿Eliminar ${curso.codigo}? Sus estudiantes quedarán sin curso asignado.",
            "Eliminar"
        ) {
            manejar(repo.eliminarCurso(curso.id)) {
                toast("Curso eliminado")
                recargar()
            }
        }
    }
}
