package com.example.pavialerta

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Date

/**
 * MODULO 2 - Consulta de historial por estudiante filtrado por periodo.
 *  - Periodo: todo el año lectivo, este mes, últimos 30/90 días o un rango de fechas.
 *  - Parcial: filtra las calificaciones (la asistencia y las tareas no tienen parcial).
 *  - Muestra promedio, % de asistencia, faltas y tareas, y el detalle de cada registro.
 * Cada rol ve solo sus estudiantes; el docente, además, solo las notas y tareas de sus materias.
 */
class HistorialEstudianteActivity : AppCompatActivity() {

    companion object {
        fun abrir(context: Context, estudianteId: Long = -1L) {
            context.startActivity(
                Intent(context, HistorialEstudianteActivity::class.java).putExtra(EXTRA_ESTUDIANTE_ID, estudianteId)
            )
        }
    }

    private lateinit var repo: AcademicoRepository
    private lateinit var usuario: Usuario
    private lateinit var spEstudiante: Spinner
    private lateinit var spPeriodo: Spinner
    private lateinit var spParcial: Spinner
    private lateinit var btnDesde: Button
    private lateinit var btnHasta: Button

    private var estudiantes: List<Registro> = emptyList()
    private var materias: Map<Long, Materia> = emptyMap()
    private var desde = RegistroAcademico.formatearFecha(RegistroAcademico.sumarDias(Date(), -30))
    private var hasta = RegistroAcademico.hoy()

    private val periodos = RegistroAcademico.Periodo.values().toList()
    private val estudiante: Registro? get() = estudiantes.getOrNull(spEstudiante.selectedItemPosition)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usuario = Sesion.exigir(this, Permiso.CONSULTAR_HISTORIAL) ?: return
        setContentView(R.layout.activity_historial)
        configurarBarra("Historial académico", colorDeRol(usuario.rolEnum))
        repo = AcademicoRepository(this)
        materias = repo.listarMaterias().associateBy { it.id }

        spEstudiante = findViewById(R.id.spEstudiante)
        spPeriodo = findViewById(R.id.spPeriodo)
        spParcial = findViewById(R.id.spParcial)
        btnDesde = findViewById(R.id.btnDesde)
        btnHasta = findViewById(R.id.btnHasta)

        spPeriodo.cargar(periodos.map { it.etiqueta })
        spParcial.cargar(listOf("Todos los parciales") + RegistroAcademico.PARCIALES.map { "Parcial $it" })
        btnDesde.text = desde
        btnHasta.text = hasta
        btnDesde.setOnClickListener { elegirFecha(desde) { desde = it; btnDesde.text = it; mostrar() } }
        btnHasta.setOnClickListener { elegirFecha(hasta) { hasta = it; btnHasta.text = it; mostrar() } }
        findViewById<Button>(R.id.btnSeguimiento).setOnClickListener {
            estudiante?.let { SeguimientoEstudianteActivity.abrir(this, it.id) }
        }

        estudiantes = spEstudiante.cargarEstudiantes(
            repo, repo.estudiantesVisiblesPara(usuario), intent.getLongExtra(EXTRA_ESTUDIANTE_ID, -1L)
        )
        spEstudiante.alSeleccionar { mostrar() }
        spPeriodo.alSeleccionar { mostrar() }
        spParcial.alSeleccionar { mostrar() }
        mostrar()
    }

    override fun onResume() {
        super.onResume()
        if (::repo.isInitialized) mostrar()
    }

    private fun filtro(): RegistroAcademico.FiltroHistorial {
        val periodo = periodos.getOrElse(spPeriodo.selectedItemPosition) { RegistroAcademico.Periodo.TODO }
        val (inicio, fin) = if (periodo == RegistroAcademico.Periodo.PERSONALIZADO) {
            RegistroAcademico.claveDia(desde) to RegistroAcademico.claveDia(hasta)
        } else {
            RegistroAcademico.rangoDe(periodo)
        }
        val parcial = RegistroAcademico.PARCIALES.getOrNull(spParcial.selectedItemPosition - 1)
        return RegistroAcademico.FiltroHistorial(desde = inicio, hasta = fin, parcial = parcial)
    }

    private fun mostrar() {
        val personalizado = periodos.getOrNull(spPeriodo.selectedItemPosition) == RegistroAcademico.Periodo.PERSONALIZADO
        findViewById<View>(R.id.filaRango).visibility = if (personalizado) View.VISIBLE else View.GONE

        val e = estudiante
        findViewById<Button>(R.id.btnSeguimiento).visibility = if (e == null) View.GONE else View.VISIBLE
        if (e == null) {
            mostrarVacio("No tiene estudiantes para consultar.")
            return
        }
        val f = filtro()
        if (f.desde != null && f.hasta != null && f.desde > f.hasta) {
            mostrarVacio("La fecha \"desde\" es posterior a la fecha \"hasta\".")
            return
        }
        val h = repo.historial(usuario, e.id, f)

        findViewById<TextView>(R.id.tvRango).text = buildString {
            append(RegistroAcademico.describirRango(f.desde, f.hasta))
            f.parcial?.let { append(" · Parcial $it") }
            append("\n${h.calificaciones.size} calificación(es) · ${h.diasRegistrados} día(s) de asistencia · ${h.tareas.size} tarea(s)")
            if (usuario.rolEnum == Rol.DOCENTE) append("\nSe muestran las notas y tareas de sus materias.")
        }
        mostrarIndicadores(h)

        findViewById<TextView>(R.id.tvSinDatos).apply {
            text = "No hay registros de ${e.nombres} en este periodo."
            visibility = if (h.estaVacio) View.VISIBLE else View.GONE
        }
        mostrarSecciones(!h.estaVacio)
        if (h.estaVacio) return
        mostrarCalificaciones(h)
        mostrarAsistencias(h)
        mostrarTareas(h)
    }

    private fun mostrarVacio(mensaje: String) {
        findViewById<LinearLayout>(R.id.contenedorIndicadores).removeAllViews()
        findViewById<TextView>(R.id.tvRango).text = ""
        findViewById<TextView>(R.id.tvSinDatos).apply {
            text = mensaje
            visibility = View.VISIBLE
        }
        mostrarSecciones(false)
    }

    private fun mostrarSecciones(visibles: Boolean) {
        val v = if (visibles) View.VISIBLE else View.GONE
        listOf(
            R.id.tvTituloCalificaciones, R.id.contenedorCalificaciones,
            R.id.tvTituloAsistencia, R.id.contenedorAsistencias,
            R.id.tvTituloTareas, R.id.contenedorTareas
        ).forEach { findViewById<View>(it).visibility = v }
    }

    private fun mostrarIndicadores(h: RegistroAcademico.Historial) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorIndicadores)
        contenedor.removeAllViews()
        agregarIndicador(contenedor, h.promedio?.let { AnalisisAcademico.nota(it) } ?: "—", "Promedio", colorDeNota(h.promedio))
        agregarIndicador(
            contenedor, h.porcentajeAsistencia?.let { "${it.toInt()}%" } ?: "—", "Asistencia",
            colorDeRol(usuario.rolEnum)
        )
        agregarIndicador(contenedor, "${h.inasistenciasSinJustificar}", "Faltas sin justificar", R.color.riesgo_alto)
        agregarIndicador(
            contenedor, "${h.tareasCon(DBHelper.ESTADO_TAREA_ATRASADA)}", "Tareas atrasadas",
            if (h.tareasCon(DBHelper.ESTADO_TAREA_ATRASADA) > 0) R.color.riesgo_alto else R.color.riesgo_bajo
        )
    }

    /** Una fila por materia: promedio en el periodo y el detalle de cada nota. */
    private fun mostrarCalificaciones(h: RegistroAcademico.Historial) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorCalificaciones)
        contenedor.removeAllViews()
        if (h.calificaciones.isEmpty()) {
            agregarFilaPanel(contenedor, "Sin calificaciones", "No hay calificaciones en este periodo.")
            return
        }
        h.calificaciones.groupBy { nombreMateria(materias, it.materiaId) }.toSortedMap().forEach { (materia, notas) ->
            val promedio = notas.map { it.calificacion }.average()
            val detalle = notas.joinToString("\n") {
                "P${it.parcial} · ${it.tipoEvaluacion} · ${it.fecha}: ${AnalisisAcademico.nota(it.calificacion)}"
            }
            agregarFilaPanel(contenedor, materia, detalle, AnalisisAcademico.nota(promedio), colorDeNota(promedio))
        }
    }

    private fun mostrarAsistencias(h: RegistroAcademico.Historial) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorAsistencias)
        contenedor.removeAllViews()
        val faltas = h.asistencias.filter { !it.presente }
        findViewById<TextView>(R.id.tvTituloAsistencia).text =
            "INASISTENCIAS (${h.inasistencias} DE ${h.diasRegistrados} DÍAS REGISTRADOS)"
        if (faltas.isEmpty()) {
            agregarFilaPanel(
                contenedor, "Sin inasistencias",
                if (h.diasRegistrados == 0) "No se registró asistencia en este periodo."
                else "Asistió los ${h.diasRegistrados} día(s) registrados."
            )
            return
        }
        faltas.forEach { a ->
            agregarFilaPanel(
                contenedor, a.fecha,
                if (a.justificada) getString(R.string.ausente_justificado) else getString(R.string.ausente_no_justificado),
                if (a.justificada) "JUSTIFICADA" else "SIN JUSTIFICAR",
                if (a.justificada) R.color.riesgo_medio else R.color.riesgo_alto
            )
        }
    }

    private fun mostrarTareas(h: RegistroAcademico.Historial) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorTareas)
        contenedor.removeAllViews()
        findViewById<TextView>(R.id.tvTituloTareas).text =
            "TAREAS (${h.tareasCon(DBHelper.ESTADO_TAREA_ENTREGADA)} ENTREGADAS · " +
                "${h.tareasCon(DBHelper.ESTADO_TAREA_PENDIENTE)} PENDIENTES · ${h.tareasCon(DBHelper.ESTADO_TAREA_ATRASADA)} ATRASADAS)"
        if (h.tareas.isEmpty()) {
            agregarFilaPanel(contenedor, "Sin tareas", "No hay tareas con entrega en este periodo.")
            return
        }
        h.tareas.forEach { t ->
            val nota = t.calificacion?.let { " · nota ${AnalisisAcademico.nota(it)}" } ?: ""
            agregarFilaPanel(
                contenedor, t.descripcion,
                "${nombreMateria(materias, t.materiaId)} · entrega ${t.fechaEntrega}$nota",
                t.estado.uppercase(), colorDeEstadoTarea(t.estado)
            )
        }
    }
}
