package com.example.pavialerta

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.util.Date

/**
 * MODULO 2 - Asignación y seguimiento de tareas con estados entregada / pendiente / atrasada.
 *  - La materia se elige de las del curso del estudiante (el docente, solo las que dicta).
 *  - Una tarea pendiente cuya fecha de entrega ya pasó se marca automáticamente como atrasada.
 *  - En la lista se cambia el estado (p. ej. marcar como entregada y calificarla), se edita o se elimina.
 * MODULO 1 - Acceso por rol (REGISTRAR_TAREAS).
 * MODULO 5 - Tras guardar se recalculan las alertas y se ofrece avisar al representante.
 */
class TareaActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository
    private lateinit var usuario: Usuario

    private lateinit var spEstudiante: Spinner
    private lateinit var spMateria: Spinner
    private lateinit var etDescripcion: EditText
    private lateinit var btnFechaEntrega: Button
    private lateinit var spEstado: Spinner
    private lateinit var etCalificacion: EditText
    private lateinit var btnGuardar: Button
    private lateinit var btnCancelarEdicion: Button
    private lateinit var spFiltroEstado: Spinner

    private var estudiantes: List<Registro> = emptyList()
    private var materias: List<Materia> = emptyList()
    private var todasMaterias: Map<Long, Materia> = emptyMap()
    private var fechaEntrega = RegistroAcademico.formatearFecha(RegistroAcademico.sumarDias(Date(), 7))
    private var editando: Tarea? = null

    private val estados = RegistroAcademico.ESTADOS_TAREA
    private val filtros = listOf("Todas las tareas", "Pendientes", "Atrasadas", "Entregadas")

    private val estudiante: Registro? get() = estudiantes.getOrNull(spEstudiante.selectedItemPosition)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MODULO 1: control de acceso por rol
        usuario = Sesion.exigir(this, Permiso.REGISTRAR_TAREAS) ?: return
        setContentView(R.layout.activity_tarea)
        configurarBarra("Tareas", colorDeRol(usuario.rolEnum))
        repo = AcademicoRepository(this)
        todasMaterias = repo.listarMaterias().associateBy { it.id }

        spEstudiante = findViewById(R.id.spEstudiante)
        spMateria = findViewById(R.id.spMateria)
        etDescripcion = findViewById(R.id.etDescripcion)
        btnFechaEntrega = findViewById(R.id.btnFechaEntrega)
        spEstado = findViewById(R.id.spEstado)
        etCalificacion = findViewById(R.id.etCalificacion)
        btnGuardar = findViewById(R.id.btnGuardar)
        btnCancelarEdicion = findViewById(R.id.btnCancelarEdicion)
        spFiltroEstado = findViewById(R.id.spFiltroEstado)

        spEstado.cargar(estados.map { RegistroAcademico.etiquetaEstado(it) })
        spEstado.alSeleccionar { actualizarCampoCalificacion() }
        spFiltroEstado.cargar(filtros)
        spFiltroEstado.alSeleccionar { mostrarRegistros() }
        btnFechaEntrega.text = fechaEntrega
        btnFechaEntrega.setOnClickListener {
            // La fecha de entrega puede ser futura
            elegirFecha(fechaEntrega, permitirFuturo = true) { fechaEntrega = it; btnFechaEntrega.text = it }
        }
        btnGuardar.setOnClickListener { guardar() }
        btnCancelarEdicion.setOnClickListener { limpiarFormulario() }

        estudiantes = spEstudiante.cargarEstudiantes(
            repo, repo.estudiantesVisiblesPara(usuario), intent.getLongExtra(EXTRA_ESTUDIANTE_ID, -1L)
        )
        spEstudiante.alSeleccionar { alCambiarEstudiante() }
        alCambiarEstudiante()
    }

    private val estadoSeleccionado: String get() = estados.getOrElse(spEstado.selectedItemPosition) { estados.first() }

    /** Solo una tarea entregada se califica. */
    private fun actualizarCampoCalificacion() {
        val entregada = estadoSeleccionado == DBHelper.ESTADO_TAREA_ENTREGADA
        etCalificacion.isEnabled = entregada
        if (!entregada) etCalificacion.text.clear()
        etCalificacion.hint = if (entregada) "Ej.: 4.5" else "Disponible al marcarla como entregada"
    }

    private fun alCambiarEstudiante() {
        limpiarFormulario()
        cargarMaterias()
        estudiante?.let { repo.actualizarTareasVencidas(it.id) }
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
        val descripcion = etDescripcion.text.toString().trim()
        val estado = estadoSeleccionado

        val calificacion = when (val r = RegistroAcademico.validarTarea(
            materia?.id, descripcion, estado, fechaEntrega, etCalificacion.text.toString()
        )) {
            is Resultado.Error -> return toast(r.mensaje, largo = true)
            is Resultado.Exito -> r.valor
        }
        materia ?: return

        val anterior = editando
        val correcto = if (anterior != null) {
            repo.dbHelper.actualizarTarea(anterior.id, materia.id, descripcion, estado, fechaEntrega, calificacion) > 0
        } else {
            repo.dbHelper.insertarTarea(e.id, materia.id, descripcion, estado, fechaEntrega, calificacion) > 0
        }
        if (!correcto) return toast("No se pudo guardar la tarea", largo = true)

        val vencidas = repo.actualizarTareasVencidas(e.id)
        toast(
            when {
                vencidas > 0 -> "Tarea guardada. Su fecha de entrega ya pasó, así que quedó como atrasada."
                anterior != null -> "Tarea actualizada"
                else -> "Tarea asignada"
            },
            largo = vencidas > 0
        )
        limpiarFormulario()
        mostrarRegistros()
        // MODULO 5: recalcula alertas y ofrece avisar al representante
        NotificadorAlertas.trasRegistro(this, e.id)
    }

    private fun mostrarRegistros() {
        if (!::spFiltroEstado.isInitialized) return
        val indicadores = findViewById<LinearLayout>(R.id.contenedorIndicadores)
        val contenedor = findViewById<LinearLayout>(R.id.contenedorRegistros)
        indicadores.removeAllViews()
        contenedor.removeAllViews()
        val e = estudiante ?: return agregarFilaPanel(contenedor, "Sin estudiante seleccionado", "")

        // El docente ve solo las tareas de sus materias
        val tareas = repo.dbHelper.listarTareasPorEstudiante(e.id)
            .filter { usuario.rolEnum != Rol.DOCENTE || todasMaterias[it.materiaId]?.docenteId == usuario.id }
        agregarIndicador(indicadores, "${tareas.count { it.estado == DBHelper.ESTADO_TAREA_PENDIENTE }}", "Pendientes", R.color.riesgo_medio)
        agregarIndicador(indicadores, "${tareas.count { it.estado == DBHelper.ESTADO_TAREA_ATRASADA }}", "Atrasadas", R.color.riesgo_alto)
        agregarIndicador(indicadores, "${tareas.count { it.estado == DBHelper.ESTADO_TAREA_ENTREGADA }}", "Entregadas", R.color.riesgo_bajo)

        val visibles = tareas.filter {
            when (spFiltroEstado.selectedItemPosition) {
                1 -> it.estado == DBHelper.ESTADO_TAREA_PENDIENTE
                2 -> it.estado == DBHelper.ESTADO_TAREA_ATRASADA
                3 -> it.estado == DBHelper.ESTADO_TAREA_ENTREGADA
                else -> true
            }
        }.sortedWith(
            // Primero lo que requiere acción: atrasadas, pendientes y luego entregadas
            compareBy<Tarea> { listOf(DBHelper.ESTADO_TAREA_ATRASADA, DBHelper.ESTADO_TAREA_PENDIENTE).indexOf(it.estado).let { i -> if (i < 0) 9 else i } }
                .thenBy { RegistroAcademico.claveDia(it.fechaEntrega) ?: 0 }
        )

        if (visibles.isEmpty()) {
            agregarFilaPanel(
                contenedor, "Sin tareas",
                if (tareas.isEmpty()) "Aún no hay tareas asignadas a este estudiante." else "No hay tareas en esta categoría."
            )
            return
        }
        visibles.forEach { t ->
            val nota = t.calificacion?.let { " · nota ${AnalisisAcademico.nota(it)}" } ?: ""
            agregarFilaPanel(
                contenedor,
                t.descripcion,
                "${nombreMateria(todasMaterias, t.materiaId)} · entrega ${t.fechaEntrega}$nota",
                t.estado.uppercase(),
                colorDeEstadoTarea(t.estado)
            ) { opciones(t) }
        }
    }

    private fun opciones(t: Tarea) {
        if (!repo.puedeEditarMateria(usuario, t.materiaId)) {
            return toast("Solo el docente de la materia o el personal administrativo pueden modificarla")
        }
        val acciones = mutableListOf<Pair<String, () -> Unit>>()
        if (t.estado != DBHelper.ESTADO_TAREA_ENTREGADA) acciones += "Marcar como entregada" to { marcarEntregada(t) }
        if (t.estado != DBHelper.ESTADO_TAREA_PENDIENTE) acciones += "Marcar como pendiente" to { cambiarEstado(t, DBHelper.ESTADO_TAREA_PENDIENTE, null) }
        if (t.estado != DBHelper.ESTADO_TAREA_ATRASADA) acciones += "Marcar como atrasada" to { cambiarEstado(t, DBHelper.ESTADO_TAREA_ATRASADA, null) }
        acciones += "Editar" to { editar(t) }
        acciones += "Eliminar" to { eliminar(t) }

        AlertDialog.Builder(this)
            .setTitle(t.descripcion)
            .setItems(acciones.map { it.first }.toTypedArray()) { _, i -> acciones[i].second() }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    /** Pide la calificación (opcional) al marcarla como entregada. */
    private fun marcarEntregada(t: Tarea) {
        val campo = EditText(this).apply {
            hint = "Calificación (opcional, 0 a 5)"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            t.calificacion?.let { setText(AnalisisAcademico.nota(it)) }
        }
        val margen = (20 * resources.displayMetrics.density).toInt()
        val marco = LinearLayout(this).apply {
            setPadding(margen, margen / 2, margen, 0)
            addView(campo, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        dialogoFormulario("Tarea entregada", marco, "Guardar") {
            val texto = campo.text.toString()
            if (texto.isBlank()) {
                cambiarEstado(t, DBHelper.ESTADO_TAREA_ENTREGADA, null)
                return@dialogoFormulario true
            }
            when (val r = RegistroAcademico.validarNota(texto)) {
                is Resultado.Error -> { campo.error = r.mensaje; false }
                is Resultado.Exito -> { cambiarEstado(t, DBHelper.ESTADO_TAREA_ENTREGADA, r.valor); true }
            }
        }
    }

    private fun cambiarEstado(t: Tarea, estado: String, calificacion: Double?) {
        repo.dbHelper.actualizarEstadoTarea(t.id, estado, calificacion)
        val vencidas = repo.actualizarTareasVencidas(t.estudianteId)
        toast(
            if (vencidas > 0) "La fecha de entrega ya pasó: la tarea sigue como atrasada. Edítela para darle una nueva fecha."
            else "Tarea marcada como ${estado}",
            largo = vencidas > 0
        )
        mostrarRegistros()
        NotificadorAlertas.trasRegistro(this, t.estudianteId)
    }

    private fun editar(t: Tarea) {
        val indiceMateria = materias.indexOfFirst { it.id == t.materiaId }
        if (indiceMateria < 0) {
            return toast("La materia de esta tarea ya no pertenece al curso del estudiante; solo puede eliminarse", largo = true)
        }
        editando = t
        spMateria.setSelection(indiceMateria)
        etDescripcion.setText(t.descripcion)
        fechaEntrega = t.fechaEntrega.takeIf { RegistroAcademico.claveDia(it) != null } ?: fechaEntrega
        btnFechaEntrega.text = fechaEntrega
        spEstado.setSelection(estados.indexOf(t.estado).coerceAtLeast(0))
        // La calificación se coloca después de que el cambio de estado habilite el campo
        etCalificacion.post {
            etCalificacion.isEnabled = t.estado == DBHelper.ESTADO_TAREA_ENTREGADA
            t.calificacion?.let { etCalificacion.setText(AnalisisAcademico.nota(it)) }
        }
        findViewById<TextView>(R.id.tvTituloFormulario).text = "EDITAR TAREA"
        btnGuardar.text = "Actualizar tarea"
        btnCancelarEdicion.visibility = View.VISIBLE
        etDescripcion.requestFocus()
    }

    private fun limpiarFormulario() {
        editando = null
        etDescripcion.text.clear()
        etCalificacion.text.clear()
        spEstado.setSelection(0)
        actualizarCampoCalificacion()
        findViewById<TextView>(R.id.tvTituloFormulario).text = "ASIGNAR TAREA"
        btnGuardar.text = getString(R.string.guardar_tarea)
        btnCancelarEdicion.visibility = View.GONE
    }

    private fun eliminar(t: Tarea) {
        confirmar("Eliminar tarea", "¿Eliminar la tarea \"${t.descripcion}\"?", "Eliminar") {
            if (repo.dbHelper.eliminarTarea(t.id) > 0) {
                if (editando?.id == t.id) limpiarFormulario()
                toast("Tarea eliminada")
                PanelAcademico(this).evaluar(t.estudianteId)
                mostrarRegistros()
            } else {
                toast("No se pudo eliminar la tarea")
            }
        }
    }
}
