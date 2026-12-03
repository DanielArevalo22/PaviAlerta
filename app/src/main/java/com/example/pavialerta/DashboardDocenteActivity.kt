package com.example.pavialerta

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart

/**
 * MODULO 5 - Dashboard del docente.
 *  - Filtro por curso (docente: los cursos donde dicta; administrativo: todos).
 *  - Indicadores y gráfico de barras con estudiantes por nivel de riesgo en cada curso.
 *  - Gráfico de tendencia: promedio del curso por parcial en cada materia + proyección.
 *  - Lista de estudiantes en riesgo; al tocar uno se abre su seguimiento.
 * El docente ve el riesgo de sus propias materias; el administrativo, el de todas.
 */
class DashboardDocenteActivity : AppCompatActivity() {

    private lateinit var usuario: Usuario
    private lateinit var spCurso: Spinner
    private lateinit var spNivel: Spinner
    private lateinit var graficoRiesgo: BarChart
    private lateinit var graficoTendencia: LineChart

    private var cursos: List<Curso> = emptyList()
    private var estados: List<EstadoEstudiante> = emptyList()

    private val opcionesNivel = listOf("En riesgo (alto y medio)", "Solo riesgo alto", "Todos los estudiantes")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MODULO 1: control de acceso por rol
        usuario = Sesion.exigir(this, Permiso.VER_DASHBOARD_DOCENTE) ?: return
        setContentView(R.layout.activity_dashboard_docente)
        configurarBarra("Dashboard docente", colorDeRol(usuario.rolEnum))

        spCurso = findViewById(R.id.spCursoDashboard)
        spNivel = findViewById(R.id.spNivelDashboard)
        graficoRiesgo = findViewById(R.id.graficoRiesgo)
        graficoTendencia = findViewById(R.id.graficoTendencia)

        cursos = PanelAcademico(this).cursosDe(usuario)
        val todos = if (usuario.rolEnum == Rol.DOCENTE) "Todos mis cursos" else "Todos los cursos"
        spCurso.cargar(listOf(todos) + cursos.map { it.toString() })
        spCurso.alSeleccionar { mostrar() }
        spNivel.cargar(opcionesNivel)
        spNivel.alSeleccionar { mostrarLista() }
    }

    override fun onResume() {
        super.onResume()
        if (!::graficoRiesgo.isInitialized) return
        // Se recalcula al volver (p. ej. después de registrar notas o ver un seguimiento)
        val panel = PanelAcademico(this)
        estados = panel.evaluarVarios(panel.repo.estudiantesVisiblesPara(usuario)).map { panel.vistaPara(usuario, it) }
        mostrar()
    }

    private val cursoSeleccionado: Curso?
        get() = spCurso.selectedItemPosition.let { if (it in 1..cursos.size) cursos[it - 1] else null }

    private fun filtrados(): List<EstadoEstudiante> {
        val curso = cursoSeleccionado ?: return estados
        return estados.filter { it.estudiante.cursoId == curso.id }
    }

    private fun mostrar() {
        val lista = filtrados()
        mostrarIndicadores(lista)
        mostrarGraficoRiesgo(lista)
        Graficos.mostrarTendencia(graficoTendencia, AnalisisAcademico.tendenciaPorMateria(lista.flatMap { it.materias }))
        mostrarLista()
    }

    private fun mostrarIndicadores(lista: List<EstadoEstudiante>) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorIndicadores)
        contenedor.removeAllViews()
        agregarIndicador(contenedor, lista.size.toString(), "Estudiantes", colorDeRol(usuario.rolEnum))
        listOf(NivelRiesgo.ALTO, NivelRiesgo.MEDIO, NivelRiesgo.BAJO).forEach { nivel ->
            agregarIndicador(contenedor, lista.count { it.nivel == nivel }.toString(), nivel.etiqueta, nivel.color)
        }
    }

    private fun mostrarGraficoRiesgo(lista: List<EstadoEstudiante>) {
        Graficos.mostrarRiesgoPorCurso(graficoRiesgo, Graficos.agruparPorCurso(lista))
    }

    private fun mostrarLista() {
        if (!::graficoRiesgo.isInitialized) return
        val contenedor = findViewById<LinearLayout>(R.id.contenedorEstudiantes)
        contenedor.removeAllViews()
        val visibles = filtrados().filter {
            when (spNivel.selectedItemPosition) {
                0 -> it.nivel.enRiesgo
                1 -> it.nivel == NivelRiesgo.ALTO
                else -> true
            }
        }.sortedWith(compareBy({ it.nivel.orden }, { it.proyectado ?: Double.MAX_VALUE }, { it.estudiante.apellidos }))

        visibles.forEach { estado ->
            agregarFilaPanel(
                contenedor,
                estado.estudiante.nombreCompleto,
                describir(estado),
                estado.nivel.etiqueta.uppercase(),
                estado.nivel.color
            ) { SeguimientoEstudianteActivity.abrir(this, estado.estudiante.id) }
        }

        findViewById<TextView>(R.id.tvSinEstudiantes).apply {
            text = if (estados.isEmpty()) {
                "No tiene estudiantes. Verifique que tenga materias asignadas y estudiantes matriculados en esos cursos."
            } else {
                "No hay estudiantes en esta categoría."
            }
            visibility = if (visibles.isEmpty()) View.VISIBLE else View.GONE
        }
        contenedor.visibility = if (visibles.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun describir(estado: EstadoEstudiante): String {
        val curso = estado.curso?.codigo ?: "Sin curso"
        val materias = if (estado.materiasEnRiesgo.isEmpty()) {
            estado.proyectado?.let { "Proyección ${AnalisisAcademico.nota(it)}" } ?: "Sin calificaciones"
        } else {
            estado.materiasEnRiesgo.joinToString(", ") { "${it.nombre} ${AnalisisAcademico.nota(it.proyectado)}" }
        }
        val extras = buildList {
            if (estado.inasistenciasSinJustificar > 0) add("Faltas: ${estado.inasistenciasSinJustificar}")
            if (estado.tareasAtrasadas > 0) add("Tareas atrasadas: ${estado.tareasAtrasadas}")
        }
        return (listOf(curso, materias) + extras).joinToString(" · ")
    }
}
