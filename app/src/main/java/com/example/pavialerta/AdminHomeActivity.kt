package com.example.pavialerta

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * MODULO 1 - Vista de inicio del rol ADMINISTRATIVO.
 * Resumen institucional + acceso a toda la gestión de usuarios y datos académicos.
 */
class AdminHomeActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository
    private lateinit var usuario: Usuario

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usuario = Sesion.exigir(this, Permiso.GESTIONAR_USUARIOS) ?: return
        setContentView(R.layout.activity_admin_home)
        configurarBarra("PaviAlerta · Administración", R.color.rol_administrador, conVolver = false)
        repo = AcademicoRepository(this)

        findViewById<TextView>(R.id.tvBienvenida).text = "Hola, ${usuario.nombreVisible}"

        val color = R.color.rol_administrador
        val gestion = findViewById<LinearLayout>(R.id.contenedorGestion)
        agregarOpcion(gestion, "Usuarios y roles", "Crear cuentas, asignar roles, activar o desactivar acceso", color) {
            abrir(UsuariosActivity::class.java)
        }
        agregarOpcion(gestion, "Estudiantes", "Registrar, actualizar y consultar estudiantes", color) {
            abrir(EstudiantesActivity::class.java)
        }
        agregarOpcion(gestion, "Cursos y matrículas", "Cursos por periodo y estudiantes matriculados", color) {
            abrir(CursosActivity::class.java)
        }
        agregarOpcion(gestion, "Materias y docentes", "Materias de cada curso y docente responsable", color) {
            abrir(MateriasActivity::class.java)
        }
        agregarOpcion(gestion, "Vínculos representante-estudiante", "Quién representa a cada estudiante", color) {
            abrir(VinculosActivity::class.java)
        }
        agregarOpcion(gestion, "Importación masiva", "Cargar datos desde Excel (.xlsx) o CSV", color) {
            abrir(ImportacionActivity::class.java)
        }

        val academico = findViewById<LinearLayout>(R.id.contenedorAcademico)
        agregarOpcion(academico, "Dashboard docente", "Estudiantes en riesgo y tendencia de notas", color) {
            abrir(DashboardDocenteActivity::class.java)
        }
        agregarOpcion(academico, "Calificaciones", "Registro por parcial, materia y tipo de evaluación", color) {
            abrir(CalificacionActivity::class.java)
        }
        agregarOpcion(academico, "Asistencia", "Asistencias e inasistencias justificadas", color) {
            abrir(AsistenciaActivity::class.java)
        }
        agregarOpcion(academico, "Tareas", "Entregadas, pendientes y atrasadas", color) {
            abrir(TareaActivity::class.java)
        }

        agregarSeccionCuenta(findViewById(R.id.contenedorCuenta), repo, usuario)
    }

    override fun onResume() {
        super.onResume()
        if (!::repo.isInitialized) return
        cargarResumen()
    }

    private fun cargarResumen() {
        val resumen = repo.resumenInstitucional()
        val grid = findViewById<GridLayout>(R.id.gridEstadisticas)
        grid.removeAllViews()
        listOf(
            resumen.usuarios to "Usuarios",
            resumen.estudiantes to "Estudiantes",
            resumen.cursos to "Cursos",
            resumen.materias to "Materias",
            resumen.vinculos to "Vínculos",
            resumen.estudiantesSinCurso to "Sin curso"
        ).forEach { (valor, etiqueta) ->
            val tarjeta = LayoutInflater.from(this).inflate(R.layout.item_estadistica, grid, false)
            tarjeta.findViewById<TextView>(R.id.tvEstadisticaValor).text = valor.toString()
            tarjeta.findViewById<TextView>(R.id.tvEstadisticaEtiqueta).text = etiqueta
            tarjeta.layoutParams = GridLayout.LayoutParams().apply {
                width = 0
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(6, 6, 6, 6)
            }
            grid.addView(tarjeta)
        }

        val avisos = mutableListOf<String>()
        if (usuario.email == DBHelper.ADMIN_EMAIL_INICIAL &&
            repo.autenticar(DBHelper.ADMIN_EMAIL_INICIAL, DBHelper.ADMIN_CLAVE_INICIAL) is ResultadoLogin.Exito
        ) {
            avisos += "⚠ Está usando la contraseña inicial. Cámbiela en \"Mi cuenta\"."
        }
        if (resumen.estudiantesSinCurso > 0) {
            avisos += "• ${resumen.estudiantesSinCurso} estudiante(s) sin curso asignado (Cursos y matrículas)."
        }
        val sinDocente = repo.listarMaterias().count { it.docenteId == null }
        if (sinDocente > 0) avisos += "• $sinDocente materia(s) sin docente asignado."

        findViewById<TextView>(R.id.tvAvisoAdmin).apply {
            text = avisos.joinToString("\n")
            visibility = if (avisos.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    private fun abrir(destino: Class<*>) = startActivity(Intent(this, destino))
}
