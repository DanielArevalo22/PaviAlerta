package com.example.pavialerta

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/**
 * MODULO 2 - Ingreso de calificaciones por parcial, materia y tipo de evaluación.
 *  - La materia se elige de las del curso del estudiante (el docente, solo las que dicta).
 *  - Parcial y tipo de evaluación se eligen de listas; la fecha, con calendario (no futura).
 *  - Debajo se listan las calificaciones del estudiante; al tocar una se puede editar o eliminar.
 * MODULO 1 - Acceso por rol (REGISTRAR_CALIFICACIONES).
 * MODULO 5 - Tras guardar se recalculan las alertas y se ofrece avisar al representante.
 */
class CalificacionActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository
    private lateinit var usuario: Usuario

    private lateinit var spEstudiante: Spinner
    private lateinit var spMateria: Spinner
    private lateinit var spParcial: Spinner
    private lateinit var spTipoEvaluacion: Spinner
    private lateinit var btnFecha: Button
    private lateinit var etCalificacion: EditText
    private lateinit var btnGuardar: Button
    private lateinit var btnCancelarEdicion: Button

    private var estudiantes: List<Registro> = emptyList()
    private var materias: List<Materia> = emptyList()
    private var todasMaterias: Map<Long, Materia> = emptyMap()
    private var fecha = RegistroAcademico.hoy()
    private var editando: Calificacion? = null

    private val estudiante: Registro? get() = estudiantes.getOrNull(spEstudiante.selectedItemPosition)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MODULO 1: control de acceso por rol
        usuario = Sesion.exigir(this, Permiso.REGISTRAR_CALIFICACIONES) ?: return
        setContentView(R.layout.activity_calificacion)
        configurarBarra("Calificaciones", colorDeRol(usuario.rolEnum))
        repo = AcademicoRepository(this)
        todasMaterias = repo.listarMaterias().associateBy { it.id }

        spEstudiante = findViewById(R.id.spEstudiante)
        spMateria = findViewById(R.id.spMateria)
        spParcial = findViewById(R.id.spParcial)
        spTipoEvaluacion = findViewById(R.id.spTipoEvaluacion)
        btnFecha = findViewById(R.id.btnFecha)
        etCalificacion = findViewById(R.id.etCalificacion)
        btnGuardar = findViewById(R.id.btnGuardar)
        btnCancelarEdicion = findViewById(R.id.btnCancelarEdicion)

        spParcial.cargar(RegistroAcademico.PARCIALES.map { "Parcial $it" })
        spTipoEvaluacion.cargar(RegistroAcademico.TIPOS_EVALUACION)
        mostrarFecha()
        btnFecha.setOnClickListener { elegirFecha(fecha) { fecha = it; mostrarFecha() } }
        btnGuardar.setOnClickListener { guardar() }
        btnCancelarEdicion.setOnClickListener { cancelarEdicion() }

        estudiantes = spEstudiante.cargarEstudiantes(
            repo, repo.estudiantesVisiblesPara(usuario), intent.getLongExtra(EXTRA_ESTUDIANTE_ID, -1L)
        )
        spEstudiante.alSeleccionar { alCambiarEstudiante() }
        alCambiarEstudiante()
    }

    private fun mostrarFecha() {
        btnFecha.text = fecha
    }

    private fun alCambiarEstudiante() {
        cancelarEdicion()
        cargarMaterias()
        mostrarRegistros()
    }

    private fun cargarMaterias() {
        val e = estudiante
        materias = if (e == null) emptyList() else repo.materiasRegistrablesPara(usuario, e)
        spMateria.cargar(materias.map { "${it.nombre} (${it.codigo})" }.ifEmpty { listOf("Sin materias disponibles") })
        spMateria.isEnabled = materias.isNotEmpty()

        val aviso = when {
            e == null -> "No tiene estudiantes. Verifique que tenga materias asignadas en cursos con estudiantes."
            materias.isNotEmpty() -> null
            e.cursoId == null -> "El estudiante no tiene curso asignado. El personal administrativo debe matricularlo."
            usuario.rolEnum == Rol.DOCENTE -> "Usted no dicta materias en el curso de este estudiante."
            else -> "El curso del estudiante no tiene materias registradas."
        }
        findViewById<TextView>(R.id.tvAvisoMaterias).apply {
            text = aviso
            visibility = if (aviso == null) View.GONE else View.VISIBLE
        }
        btnGuardar.isEnabled = aviso == null
    }

    private fun guardar() {
        val e = estudiante ?: return toast("Seleccione un estudiante")
        val materia = materias.getOrNull(spMateria.selectedItemPosition)
        val parcial = RegistroAcademico.PARCIALES.getOrNull(spParcial.selectedItemPosition)
        val tipo = RegistroAcademico.TIPOS_EVALUACION.getOrElse(spTipoEvaluacion.selectedItemPosition) { "" }

        val nota = when (val r = RegistroAcademico.validarCalificacion(
            materia?.id, parcial, tipo, etCalificacion.text.toString(), fecha
        )) {
            is Resultado.Error -> return toast(r.mensaje, largo = true)
            is Resultado.Exito -> r.valor
        }
        materia ?: return
        parcial ?: return

        val anterior = editando
        val correcto = if (anterior != null) {
            repo.dbHelper.actualizarCalificacion(anterior.id, e.id, materia.id, parcial, tipo, nota, fecha) > 0
        } else {
            repo.dbHelper.insertarCalificacion(e.id, materia.id, parcial, tipo, nota, fecha) > 0
        }
        if (!correcto) return toast("No se pudo guardar la calificación", largo = true)

        toast(if (anterior != null) "Calificación actualizada" else "Calificación registrada")
        etCalificacion.text.clear()
        cancelarEdicion()
        mostrarRegistros()
        // MODULO 5: recalcula alertas y ofrece avisar al representante
        NotificadorAlertas.trasRegistro(this, e.id)
    }

    /** Calificaciones del estudiante (el docente ve solo las de sus materias). */
    private fun mostrarRegistros() {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorRegistros)
        contenedor.removeAllViews()
        val e = estudiante
        val resumen = findViewById<TextView>(R.id.tvResumenRegistros)
        if (e == null) {
            resumen.text = ""
            agregarFilaPanel(contenedor, "Sin estudiante seleccionado", "")
            return
        }
        findViewById<TextView>(R.id.tvTituloRegistros).text = "CALIFICACIONES DE ${e.nombres.uppercase()}"

        val propias = repo.dbHelper.listarCalificacionesPorEstudiante(e.id)
            .filter { usuario.rolEnum != Rol.DOCENTE || todasMaterias[it.materiaId]?.docenteId == usuario.id }
            .sortedWith(
                compareBy<Calificacion>({ nombreMateria(todasMaterias, it.materiaId) }, { it.parcial })
                    .thenByDescending { RegistroAcademico.claveDia(it.fecha) ?: 0 }
            )

        resumen.text = if (propias.isEmpty()) {
            ""
        } else {
            "${propias.size} calificación(es) · promedio ${AnalisisAcademico.nota(propias.map { it.calificacion }.average())}" +
                " · toque una para editarla o eliminarla"
        }
        if (propias.isEmpty()) {
            agregarFilaPanel(contenedor, "Sin calificaciones", "Aún no hay calificaciones registradas para este estudiante.")
            return
        }
        propias.forEach { c ->
            agregarFilaPanel(
                contenedor,
                "${nombreMateria(todasMaterias, c.materiaId)} · Parcial ${c.parcial}",
                "${c.tipoEvaluacion} · ${c.fecha}",
                AnalisisAcademico.nota(c.calificacion),
                colorDeNota(c.calificacion)
            ) { opciones(c) }
        }
    }

    private fun opciones(c: Calificacion) {
        if (!repo.puedeEditarMateria(usuario, c.materiaId)) {
            return toast("Solo el docente de la materia o el personal administrativo pueden modificarla")
        }
        AlertDialog.Builder(this)
            .setTitle("${nombreMateria(todasMaterias, c.materiaId)} · ${AnalisisAcademico.nota(c.calificacion)}")
            .setItems(arrayOf("Editar", "Eliminar")) { _, i -> if (i == 0) editar(c) else eliminar(c) }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun editar(c: Calificacion) {
        val indiceMateria = materias.indexOfFirst { it.id == c.materiaId }
        if (indiceMateria < 0) {
            return toast("La materia de esta calificación ya no pertenece al curso del estudiante; solo puede eliminarse", largo = true)
        }
        editando = c
        spMateria.setSelection(indiceMateria)
        RegistroAcademico.PARCIALES.indexOf(c.parcial).takeIf { it >= 0 }?.let { spParcial.setSelection(it) }
        RegistroAcademico.TIPOS_EVALUACION.indexOf(c.tipoEvaluacion).takeIf { it >= 0 }?.let { spTipoEvaluacion.setSelection(it) }
        fecha = c.fecha.takeIf { RegistroAcademico.claveDia(it) != null } ?: RegistroAcademico.hoy()
        mostrarFecha()
        etCalificacion.setText(AnalisisAcademico.nota(c.calificacion))
        findViewById<TextView>(R.id.tvTituloFormulario).text = "EDITAR CALIFICACIÓN"
        btnGuardar.text = "Actualizar calificación"
        btnCancelarEdicion.visibility = View.VISIBLE
        etCalificacion.requestFocus()
    }

    private fun cancelarEdicion() {
        editando = null
        findViewById<TextView>(R.id.tvTituloFormulario).text = "NUEVA CALIFICACIÓN"
        btnGuardar.text = "Guardar calificación"
        btnCancelarEdicion.visibility = View.GONE
    }

    private fun eliminar(c: Calificacion) {
        confirmar(
            "Eliminar calificación",
            "¿Eliminar la nota ${AnalisisAcademico.nota(c.calificacion)} de ${nombreMateria(todasMaterias, c.materiaId)} " +
                "(parcial ${c.parcial}, ${c.tipoEvaluacion})?",
            "Eliminar"
        ) {
            if (repo.dbHelper.eliminarCalificacion(c.id) > 0) {
                if (editando?.id == c.id) cancelarEdicion()
                toast("Calificación eliminada")
                // MODULO 5: la situación del estudiante cambia; se resincronizan sus alertas
                PanelAcademico(this).evaluar(c.estudianteId)
                mostrarRegistros()
            } else {
                toast("No se pudo eliminar la calificación")
            }
        }
    }
}
