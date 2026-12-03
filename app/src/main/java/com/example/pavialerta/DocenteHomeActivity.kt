package com.example.pavialerta

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/**
 * MODULO 1 - Vista de inicio del rol DOCENTE.
 * Acceso al registro diario y listado de SUS materias asignadas (no ve otras).
 */
class DocenteHomeActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository
    private lateinit var usuario: Usuario

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usuario = Sesion.exigir(this, Permiso.VER_DASHBOARD_DOCENTE) ?: return
        setContentView(R.layout.activity_docente_home)
        configurarBarra("PaviAlerta · Docente", R.color.rol_docente, conVolver = false)
        repo = AcademicoRepository(this)

        findViewById<TextView>(R.id.tvBienvenida).text = "Hola, ${usuario.nombreVisible}"

        val color = R.color.rol_docente
        val acciones = findViewById<LinearLayout>(R.id.contenedorAcciones)
        agregarOpcion(acciones, "Calificaciones", "Ingresar notas por parcial y tipo de evaluación", color) {
            abrir(CalificacionActivity::class.java)
        }
        agregarOpcion(acciones, "Asistencia", "Registrar asistencias e inasistencias", color) {
            abrir(AsistenciaActivity::class.java)
        }
        agregarOpcion(acciones, "Tareas", "Asignar y dar seguimiento a tareas", color) {
            abrir(TareaActivity::class.java)
        }
        agregarOpcion(acciones, "Dashboard docente", "Estudiantes en riesgo y tendencia de notas", color) {
            abrir(DashboardDocenteActivity::class.java)
        }
        agregarOpcion(acciones, "Mis estudiantes", "Estudiantes de los cursos donde dicta clases", color) {
            abrir(EstudiantesActivity::class.java)
        }

        agregarSeccionCuenta(findViewById(R.id.contenedorCuenta), repo, usuario)
    }

    override fun onResume() {
        super.onResume()
        if (!::repo.isInitialized) return
        cargarMaterias()
    }

    private fun cargarMaterias() {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorMaterias)
        contenedor.removeAllViews()
        val materias = repo.listarMaterias(docenteId = usuario.id)
        val estudiantesPorCurso = repo.contarEstudiantesPorCurso()

        if (materias.isEmpty()) {
            agregarFila(
                contenedor,
                "Sin materias asignadas",
                "El personal administrativo debe asignarle materias en \"Materias y docentes\".",
                ""
            )
            return
        }
        materias.forEach { materia ->
            val total = estudiantesPorCurso[materia.cursoId] ?: 0
            agregarFila(contenedor, materia.nombre, "${materia.cursoCodigo} · ${materia.cursoDescripcion}", "$total est.") {
                mostrarEstudiantes(materia)
            }
        }
    }

    private fun agregarFila(
        contenedor: LinearLayout,
        titulo: String,
        subtitulo: String,
        etiqueta: String,
        accion: (() -> Unit)? = null
    ) {
        val fila = LayoutInflater.from(this).inflate(R.layout.item_lista_dos_lineas, contenedor, false)
        fila.findViewById<TextView>(R.id.tvItemTitulo).text = titulo
        fila.findViewById<TextView>(R.id.tvItemSubtitulo).text = subtitulo
        fila.findViewById<TextView>(R.id.tvItemEtiqueta).apply {
            text = etiqueta
            visibility = if (etiqueta.isEmpty()) android.view.View.GONE else android.view.View.VISIBLE
            setTextColor(getColor(R.color.rol_docente))
        }
        if (accion != null) fila.setOnClickListener { accion() }
        contenedor.addView(fila)
    }

    private fun mostrarEstudiantes(materia: Materia) {
        val estudiantes = repo.estudiantesDeCurso(materia.cursoId)
        val lineas = if (estudiantes.isEmpty()) {
            arrayOf("No hay estudiantes matriculados en este curso.")
        } else {
            estudiantes.map { "${it.apellidos} ${it.nombres}  ·  ${it.cedula}" }.toTypedArray()
        }
        AlertDialog.Builder(this)
            .setTitle("${materia.nombre} · ${materia.cursoCodigo} (${estudiantes.size})")
            .setItems(lineas, null)
            .setPositiveButton("Cerrar", null)
            .show()
    }

    private fun abrir(destino: Class<*>) = startActivity(Intent(this, destino))
}
