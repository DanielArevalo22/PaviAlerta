package com.example.pavialerta

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class DashboardDocenteActivity : AppCompatActivity() {

    private lateinit var dbHelper: DBHelper
    private lateinit var usuarioSesion: Usuario
    private lateinit var spEstudianteDashboard: Spinner
    private lateinit var tvGrafico: TrendLineView
    private lateinit var lvEstudiantesRiesgo: ListView
    private lateinit var tvTituloDashboard: TextView

    private var estudiantes = listOf<Registro>()
    private var selectedEstudiante: Registro? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MODULO 1: control de acceso por rol
        usuarioSesion = Sesion.exigir(this, Permiso.VER_DASHBOARD_DOCENTE) ?: return
        setContentView(R.layout.activity_dashboard_docente)

        dbHelper = DBHelper(this)
        spEstudianteDashboard = findViewById(R.id.spEstudianteDashboard)
        tvGrafico = findViewById(R.id.tvGrafico)
        lvEstudiantesRiesgo = findViewById(R.id.lvEstudiantesRiesgo)
        tvTituloDashboard = findViewById(R.id.tvTituloDashboard)

        cargarEstudiantes()
        cargarEstudiantesEnRiesgo()
        cargarGrafico(selectedEstudiante)
    }

    // CARGAR LISTA DE ESTUDIANTES
    private fun cargarEstudiantes() {
        estudiantes = AcademicoRepository(this).estudiantesVisiblesPara(usuarioSesion)

        val nombres = mutableListOf<String>()
        estudiantes.forEach { estudiante ->
            nombres.add("${estudiante.cedula} - ${estudiante.nombres} ${estudiante.apellidos}")
        }

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            nombres
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spEstudianteDashboard.adapter = adapter

        spEstudianteDashboard.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>, view: android.view.View?, position: Int, id: Long) {
                if (position < estudiantes.size) {
                    selectedEstudiante = estudiantes[position]
                    cargarGrafico(selectedEstudiante)
                }
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>) {
            }
        }
    }

    // CARGAR ESTUDIANTES EN RIESGO
    private fun cargarEstudiantesEnRiesgo() {
        val estudiantes = AcademicoRepository(this).estudiantesVisiblesPara(usuarioSesion)
        val calificaciones = dbHelper.listarCalificaciones()

        val items = mutableListOf<String>()

        estudiantes.forEach { estudiante ->
            val califs = calificaciones.filter { it.estudianteId == estudiante.id }
            val proyectado = ProyeccionAcademica.proyectarPromedioFinal(califs)
            val riesgo = ProyeccionAcademica.clasificarRiesgo(proyectado)

            if (riesgo == "alto") {
                val materias = califs.map { it.materiaId }.distinct()
                items.add(
                    "Cédula: ${estudiante.cedula} | " +
                        "${estudiante.nombres} ${estudiante.apellidos} | " +
                        "Materia(s): $materias | " +
                        "Proyección: ${"%.2f".format(proyectado)}"
                )
            }
        }

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_1,
            items
        )
        lvEstudiantesRiesgo.adapter = adapter

        if (items.isEmpty()) {
            Toast.makeText(
                this,
                "No se encontraron estudiantes en riesgo",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    // CARGAR GRAFICO DE TENDENCIA DEL ESTUDIANTE SELECCIONADO
    private fun cargarGrafico(estudiante: Registro?) {
        if (estudiante == null) {
            return
        }

        val califs = dbHelper.listarCalificacionesPorEstudiante(estudiante.id)
        val proyectado = ProyeccionAcademica.proyectarPromedioFinal(califs)
        tvGrafico.setData(califs, proyectado)
    }
}
