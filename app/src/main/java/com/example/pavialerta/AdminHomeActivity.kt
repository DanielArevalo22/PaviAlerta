package com.example.pavialerta

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.GridLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.PieChart

/**
 * MODULO 1 - Vista de inicio del rol ADMINISTRATIVO.
 * MODULO 5 - Se presenta como dashboard institucional apenas se inicia sesión:
 *  - indicadores (usuarios, estudiantes, cursos, materias, vínculos, alertas activas),
 *  - avisos de configuración pendiente,
 *  - distribución de riesgo de todos los estudiantes y riesgo por curso,
 *  - estudiantes que requieren atención,
 *  - accesos rápidos a la gestión y al seguimiento académico.
 */
class AdminHomeActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository
    private lateinit var usuario: Usuario

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usuario = Sesion.exigir(this, Permiso.GESTIONAR_USUARIOS) ?: return
        setContentView(R.layout.activity_admin_home)
        configurarBarra("PaviAlerta", R.color.rol_administrador, conVolver = false)
        repo = AcademicoRepository(this)

        mostrarEncabezadoInicio(usuario, "Administrador · Panel institucional")
        mostrarAccesos()
        findViewById<Button>(R.id.btnVerDashboard).setOnClickListener { abrir(DashboardDocenteActivity::class.java) }
        agregarSeccionCuenta(findViewById(R.id.contenedorCuenta), repo, usuario)
    }

    override fun onResume() {
        super.onResume()
        if (!::repo.isInitialized) return
        // Se recalcula al volver de cualquier pantalla de gestión
        val estados = PanelAcademico(this).evaluarVarios(repo.listarEstudiantes())
        val resumen = repo.resumenInstitucional()
        mostrarIndicadores(resumen, estados)
        mostrarAvisos(resumen)
        mostrarGraficos(estados)
        mostrarRequierenAtencion(
            findViewById(R.id.contenedorAtencion), estados, MAX_ATENCION,
            if (estados.isEmpty()) "Aún no hay estudiantes registrados." else "Ningún estudiante presenta riesgo ni alertas activas."
        ) { abrir(DashboardDocenteActivity::class.java) }
    }

    private fun mostrarIndicadores(resumen: ResumenInstitucional, estados: List<EstadoEstudiante>) {
        val grid = findViewById<GridLayout>(R.id.gridKpi)
        grid.removeAllViews()
        val alertas = estados.sumOf { it.alertasActivas.size }
        agregarKpi(grid, R.drawable.ic_usuarios, "${resumen.usuarios}", "Usuarios", R.color.acento_indigo) {
            abrir(UsuariosActivity::class.java)
        }
        agregarKpi(grid, R.drawable.ic_estudiante, "${resumen.estudiantes}", "Estudiantes", R.color.acento_azul) {
            abrir(EstudiantesActivity::class.java)
        }
        agregarKpi(grid, R.drawable.ic_curso, "${resumen.cursos}", "Cursos", R.color.acento_verde) {
            abrir(CursosActivity::class.java)
        }
        agregarKpi(grid, R.drawable.ic_materia, "${resumen.materias}", "Materias", R.color.acento_morado) {
            abrir(MateriasActivity::class.java)
        }
        agregarKpi(grid, R.drawable.ic_vinculo, "${resumen.vinculos}", "Vínculos", R.color.acento_naranja) {
            abrir(VinculosActivity::class.java)
        }
        agregarKpi(
            grid, R.drawable.ic_alerta, "$alertas", "Alertas activas",
            if (alertas > 0) R.color.riesgo_alto else R.color.riesgo_bajo
        ) { abrir(DashboardDocenteActivity::class.java) }
    }

    private fun mostrarAvisos(resumen: ResumenInstitucional) {
        val avisos = mutableListOf<String>()
        if (usuario.email == DBHelper.ADMIN_EMAIL_INICIAL &&
            repo.autenticar(DBHelper.ADMIN_EMAIL_INICIAL, DBHelper.ADMIN_CLAVE_INICIAL) is ResultadoLogin.Exito
        ) {
            avisos += "Está usando la contraseña inicial. Cámbiela en \"Mi cuenta\"."
        }
        if (resumen.estudiantesSinCurso > 0) {
            avisos += "${resumen.estudiantesSinCurso} estudiante(s) sin curso asignado."
        }
        val sinDocente = repo.listarMaterias().count { it.docenteId == null }
        if (sinDocente > 0) avisos += "$sinDocente materia(s) sin docente asignado."
        if (resumen.estudiantes > 0 && resumen.vinculos == 0) avisos += "Ningún estudiante tiene representante vinculado."

        findViewById<TextView>(R.id.tvAvisoAdmin).text = avisos.joinToString("\n") { "• $it" }
        findViewById<View>(R.id.cardAvisos).visibility = if (avisos.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun mostrarGraficos(estados: List<EstadoEstudiante>) {
        Graficos.mostrarDistribucionRiesgo(
            findViewById<PieChart>(R.id.graficoDistribucion),
            estados.groupingBy { it.nivel }.eachCount()
        )
        Graficos.mostrarRiesgoPorCurso(findViewById<BarChart>(R.id.graficoCursos), Graficos.agruparPorCurso(estados))
    }

    private fun mostrarAccesos() {
        val gestion = findViewById<GridLayout>(R.id.gridGestion)
        agregarAcceso(gestion, R.drawable.ic_usuarios, "Usuarios y roles", R.color.acento_indigo) { abrir(UsuariosActivity::class.java) }
        agregarAcceso(gestion, R.drawable.ic_estudiante, "Estudiantes", R.color.acento_azul) { abrir(EstudiantesActivity::class.java) }
        agregarAcceso(gestion, R.drawable.ic_curso, "Cursos y matrículas", R.color.acento_verde) { abrir(CursosActivity::class.java) }
        agregarAcceso(gestion, R.drawable.ic_materia, "Materias y docentes", R.color.acento_morado) { abrir(MateriasActivity::class.java) }
        agregarAcceso(gestion, R.drawable.ic_vinculo, "Vínculos", R.color.acento_naranja) { abrir(VinculosActivity::class.java) }
        agregarAcceso(gestion, R.drawable.ic_importar, "Importación masiva", R.color.acento_rosa) { abrir(ImportacionActivity::class.java) }

        val academico = findViewById<GridLayout>(R.id.gridAcademico)
        agregarAcceso(academico, R.drawable.ic_dashboard, "Dashboard", R.color.acento_indigo) { abrir(DashboardDocenteActivity::class.java) }
        agregarAcceso(academico, R.drawable.ic_calificacion, "Calificaciones", R.color.acento_naranja) { abrir(CalificacionActivity::class.java) }
        agregarAcceso(academico, R.drawable.ic_asistencia, "Asistencia", R.color.acento_verde) { abrir(AsistenciaActivity::class.java) }
        agregarAcceso(academico, R.drawable.ic_tarea, "Tareas", R.color.acento_morado) { abrir(TareaActivity::class.java) }
        agregarAcceso(academico, R.drawable.ic_historial, "Historial", R.color.acento_azul) { abrir(HistorialEstudianteActivity::class.java) }
    }

    private fun abrir(destino: Class<*>) = startActivity(Intent(this, destino))

    private companion object {
        const val MAX_ATENCION = 5
    }
}
