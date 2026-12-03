package com.example.pavialerta

import android.view.LayoutInflater
import android.widget.EditText
import android.widget.Spinner

/**
 * MODULO 1 - Materias y asignación docente (solo administrador).
 * Cada materia pertenece a un curso y tiene (opcionalmente) un docente responsable,
 * que determina qué estudiantes ve ese docente.
 */
class MateriasActivity : ListaGestionActivity<Materia>() {

    override val permiso = Permiso.GESTIONAR_MATERIAS
    override val titulo = "Materias y docentes"
    override val textoAgregar = "Nueva materia"
    override val textoVacio = "No hay materias para mostrar."

    private var cursos: List<Curso> = emptyList()

    override fun cargarItems(): List<Materia> {
        cursos = repo.listarCursos()
        mostrarFiltro("Filtrar por curso", listOf("Todos los cursos") + cursos.map { it.toString() })
        return repo.listarMaterias()
    }

    override fun pasaFiltro(item: Materia, posicionFiltro: Int) =
        posicionFiltro == 0 || item.cursoId == cursos.getOrNull(posicionFiltro - 1)?.id

    override fun textoBusqueda(item: Materia) = "${item.codigo} ${item.nombre} ${item.docenteNombre} ${item.cursoCodigo}"

    override fun describir(item: Materia) = DosLineasAdapter.Fila(
        titulo = "${item.nombre} · ${item.cursoCodigo}",
        subtitulo = "${item.codigo} · Docente: ${item.docenteNombre.ifBlank { "sin asignar" }}",
        etiqueta = if (item.docenteId == null) "SIN DOCENTE" else "",
        color = R.color.estado_inactivo
    )

    override fun alAgregar() = mostrarFormulario(null)

    override fun alTocar(item: Materia) {
        opciones(
            item.toString(),
            "Editar / asignar docente" to { mostrarFormulario(item) },
            "Eliminar materia" to {
                confirmar("Eliminar materia", "¿Eliminar ${item.nombre} de ${item.cursoCodigo}?", "Eliminar") {
                    manejar(repo.eliminarMateria(item.id)) {
                        toast("Materia eliminada")
                        recargar()
                    }
                }
            }
        )
    }

    private fun mostrarFormulario(existente: Materia?) {
        if (cursos.isEmpty()) {
            toast("Primero registre al menos un curso", largo = true)
            return
        }
        val docentes = repo.listarUsuarios(Rol.DOCENTE, soloActivos = true)
        val vista = LayoutInflater.from(this).inflate(R.layout.dialog_materia, null)
        val etCodigo = vista.findViewById<EditText>(R.id.etCodigoMateria)
        val etNombre = vista.findViewById<EditText>(R.id.etNombreMateria)
        val spCurso = vista.findViewById<Spinner>(R.id.spCursoMateria)
        val spDocente = vista.findViewById<Spinner>(R.id.spDocenteMateria)

        // Preselecciona el curso del filtro activo al crear
        val cursoInicial = existente?.cursoId ?: cursos.getOrNull(spFiltro.selectedItemPosition - 1)?.id
        spCurso.cargar(cursos.map { it.toString() }, cursos.indexOfFirst { it.id == cursoInicial }.coerceAtLeast(0))
        spDocente.cargar(
            listOf("Sin docente asignado") + docentes.map { "${it.nombreVisible} (${it.email})" },
            docentes.indexOfFirst { it.id == existente?.docenteId } + 1
        )
        existente?.let {
            etCodigo.setText(it.codigo)
            etNombre.setText(it.nombre)
        }

        dialogoFormulario(if (existente == null) "Nueva materia" else "Editar materia", vista) {
            val materia = Materia(
                id = existente?.id ?: 0,
                codigo = etCodigo.text.toString(),
                nombre = etNombre.text.toString(),
                cursoId = cursos[spCurso.selectedItemPosition].id,
                docenteId = docentes.getOrNull(spDocente.selectedItemPosition - 1)?.id
            )
            when (val r = repo.guardarMateria(materia)) {
                is Resultado.Exito -> { toast("Materia guardada"); recargar(); true }
                is Resultado.Error -> { toast(r.mensaje, largo = true); false }
            }
        }
    }
}
