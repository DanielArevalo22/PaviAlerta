package com.example.pavialerta

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.PieChart

/**
 * MODULO 1 - Vista de inicio del rol DOCENTE: registro diario y SUS materias (no ve otras).
 * MODULO 5 - Panel de sus cursos apenas inicia sesión:
 *  - indicadores (materias, estudiantes, riesgo alto/medio, alertas, tareas atrasadas),
 *  - accesos al registro diario,
 *  - distribución de riesgo y riesgo por curso (según las materias que dicta),
 *  - estudiantes que requieren atención y estado de cada materia asignada.
 */
class DocenteHomeActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository
    private lateinit var usuario: Usuario

    // MODULO 5: permiso de notificaciones (Android 13+)
    private val pedirPermisoNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            if (concedido) cargar()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usuario = Sesion.exigir(this, Permiso.VER_DASHBOARD_DOCENTE) ?: return
        setContentView(R.layout.activity_docente_home)
        configurarBarra("PaviAlerta", R.color.rol_docente, conVolver = false)
        repo = AcademicoRepository(this)

        mostrarAcciones()
        findViewById<Button>(R.id.btnVerDashboard).setOnClickListener { abrir(DashboardDocenteActivity::class.java) }
        agregarSeccionCuenta(findViewById(R.id.contenedorCuenta), repo, usuario)
        NotificadorAlertas.solicitarPermisoSiFalta(this, pedirPermisoNotificaciones)
    }

    override fun onResume() {
        super.onResume()
        if (!::repo.isInitialized) return
        cargar()
    }

    private fun cargar() {
        val panel = PanelAcademico(this)
        val materias = repo.listarMaterias(docenteId = usuario.id)
        // El riesgo que ve el docente es el de sus propias materias
        val estados = panel.evaluarVarios(repo.estudiantesDeDocente(usuario.id)).map { panel.vistaPara(usuario, it) }

        mostrarEncabezadoInicio(
            usuario,
            "Docente · ${materias.size} materia(s) · ${estados.size} estudiante(s)"
        )
        mostrarIndicadores(materias, estados)
        Graficos.mostrarDistribucionRiesgo(findViewById<PieChart>(R.id.graficoDistribucion), estados.groupingBy { it.nivel }.eachCount())
        Graficos.mostrarRiesgoPorCurso(findViewById<BarChart>(R.id.graficoCursos), Graficos.agruparPorCurso(estados))
        mostrarRequierenAtencion(
            findViewById(R.id.contenedorAtencion), estados, MAX_ATENCION,
            if (estados.isEmpty()) "Aún no tiene estudiantes en sus cursos." else "Ninguno de sus estudiantes presenta riesgo ni alertas."
        ) { abrir(DashboardDocenteActivity::class.java) }
        mostrarMaterias(materias, estados)

        // MODULO 5: notificación del sistema con las alertas nuevas de sus estudiantes
        NotificadorAlertas.avisarNuevas(this, usuario, estados)
    }

    private fun mostrarIndicadores(materias: List<Materia>, estados: List<EstadoEstudiante>) {
        val grid = findViewById<GridLayout>(R.id.gridKpi)
        grid.removeAllViews()
        val alto = estados.count { it.nivel == NivelRiesgo.ALTO }
        val medio = estados.count { it.nivel == NivelRiesgo.MEDIO }
        val alertas = estados.sumOf { it.alertasActivas.size }
        val atrasadas = estados.sumOf { it.tareasAtrasadas }

        agregarKpi(grid, R.drawable.ic_materia, "${materias.size}", "Mis materias", R.color.acento_verde)
        agregarKpi(grid, R.drawable.ic_estudiante, "${estados.size}", "Estudiantes", R.color.acento_azul) {
            abrir(EstudiantesActivity::class.java)
        }
        agregarKpi(grid, R.drawable.ic_alerta, "$alertas", "Alertas activas", if (alertas > 0) R.color.riesgo_alto else R.color.riesgo_bajo) {
            abrir(DashboardDocenteActivity::class.java)
        }
        agregarKpi(grid, R.drawable.ic_dashboard, "$alto", "Riesgo alto", R.color.riesgo_alto) {
            abrir(DashboardDocenteActivity::class.java)
        }
        agregarKpi(grid, R.drawable.ic_dashboard, "$medio", "Riesgo medio", R.color.riesgo_medio) {
            abrir(DashboardDocenteActivity::class.java)
        }
        agregarKpi(grid, R.drawable.ic_tarea, "$atrasadas", "Tareas atrasadas", if (atrasadas > 0) R.color.riesgo_alto else R.color.acento_morado) {
            abrir(TareaActivity::class.java)
        }
    }

    private fun mostrarAcciones() {
        val grid = findViewById<GridLayout>(R.id.gridAcciones)
        agregarAcceso(grid, R.drawable.ic_calificacion, "Calificaciones", R.color.acento_naranja) { abrir(CalificacionActivity::class.java) }
        agregarAcceso(grid, R.drawable.ic_asistencia, "Asistencia", R.color.acento_verde) { abrir(AsistenciaActivity::class.java) }
        agregarAcceso(grid, R.drawable.ic_tarea, "Tareas", R.color.acento_morado) { abrir(TareaActivity::class.java) }
        agregarAcceso(grid, R.drawable.ic_dashboard, "Dashboard", R.color.rol_docente) { abrir(DashboardDocenteActivity::class.java) }
        agregarAcceso(grid, R.drawable.ic_estudiante, "Mis estudiantes", R.color.acento_azul) { abrir(EstudiantesActivity::class.java) }
        agregarAcceso(grid, R.drawable.ic_historial, "Historial", R.color.acento_indigo) { abrir(HistorialEstudianteActivity::class.java) }
    }

    private fun mostrarMaterias(materias: List<Materia>, estados: List<EstadoEstudiante>) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorMaterias)
        contenedor.removeAllViews()
        if (materias.isEmpty()) {
            agregarFilaPanel(
                contenedor, "Sin materias asignadas",
                "El personal administrativo debe asignarle materias en \"Materias y docentes\"."
            )
            return
        }
        materias.forEach { materia ->
            val delCurso = estados.filter { it.estudiante.cursoId == materia.cursoId }
            // Se compara por nombre: las notas se registran escribiendo el nombre de la materia
            val niveles = delCurso.map { e -> e.materias.firstOrNull { it.nombre == materia.nombre }?.nivel ?: NivelRiesgo.SIN_DATOS }
            val enRiesgo = niveles.count { it.enRiesgo }
            val (etiqueta, color) = when {
                delCurso.isEmpty() -> "SIN ESTUDIANTES" to R.color.riesgo_sin_datos
                niveles.all { it == NivelRiesgo.SIN_DATOS } -> "SIN NOTAS" to R.color.riesgo_sin_datos
                enRiesgo > 0 -> "$enRiesgo EN RIESGO" to (if (NivelRiesgo.ALTO in niveles) R.color.riesgo_alto else R.color.riesgo_medio)
                else -> "SIN RIESGO" to R.color.riesgo_bajo
            }
            agregarFilaPanel(
                contenedor,
                materia.nombre,
                "${materia.cursoCodigo} · ${materia.cursoDescripcion} · ${delCurso.size} estudiante(s)",
                etiqueta, color
            ) { mostrarEstudiantes(materia, delCurso) }
        }
    }

    /** Estudiantes del curso con su nivel en esta materia; al tocar uno se abre su seguimiento. */
    private fun mostrarEstudiantes(materia: Materia, delCurso: List<EstadoEstudiante>) {
        val ordenados = delCurso.sortedBy { e -> e.materias.firstOrNull { it.nombre == materia.nombre }?.nivel?.orden ?: 9 }
        val lineas = if (ordenados.isEmpty()) {
            arrayOf("No hay estudiantes matriculados en este curso.")
        } else {
            ordenados.map { e ->
                val m = e.materias.firstOrNull { it.nombre == materia.nombre }
                val detalle = m?.let { "${it.nivel.etiqueta} · proy. ${AnalisisAcademico.nota(it.proyectado)}" } ?: "Sin notas"
                "${e.estudiante.apellidos} ${e.estudiante.nombres}\n$detalle"
            }.toTypedArray()
        }
        AlertDialog.Builder(this)
            .setTitle("${materia.nombre} · ${materia.cursoCodigo}")
            .setItems(lineas) { _, i -> ordenados.getOrNull(i)?.let { SeguimientoEstudianteActivity.abrir(this, it.estudiante.id) } }
            .setPositiveButton("Cerrar", null)
            .show()
    }

    private fun abrir(destino: Class<*>) = startActivity(Intent(this, destino))

    private companion object {
        const val MAX_ATENCION = 5
    }
}
