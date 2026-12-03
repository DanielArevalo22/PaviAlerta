package com.example.pavialerta

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.text.SimpleDateFormat
import java.util.Date

class CalificacionActivity : AppCompatActivity() {

    private lateinit var dbHelper: DBHelper
    private lateinit var usuarioSesion: Usuario
    private lateinit var spEstudiante: Spinner
    private lateinit var etMateria: EditText
    private lateinit var etParcial: EditText
    private lateinit var spTipoEvaluacion: Spinner
    private lateinit var etFecha: EditText
    private lateinit var etCalificacion: EditText
    private lateinit var btnGuardar: Button
    private lateinit var btnEliminar: Button

    private var estudiantes: List<Registro> = emptyList()
    private var selectedEstudiante: Registro? = null
    private var calificacionId: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MODULO 1: control de acceso por rol
        usuarioSesion = Sesion.exigir(this, Permiso.REGISTRAR_CALIFICACIONES) ?: return
        setContentView(R.layout.activity_calificacion)

        dbHelper = DBHelper(this)

        spEstudiante = findViewById(R.id.spEstudiante)
        etMateria = findViewById(R.id.etMateria)
        etParcial = findViewById(R.id.etParcial)
        spTipoEvaluacion = findViewById(R.id.spTipoEvaluacion)
        etFecha = findViewById(R.id.etFecha)
        etCalificacion = findViewById(R.id.etCalificacion)
        btnGuardar = findViewById(R.id.btnGuardar)
        btnEliminar = findViewById(R.id.btnEliminar)

        configurarSpinnerEstudiantes()
        configurarSpinnerTipoEvaluacion()

        etFecha.setText(SimpleDateFormat("dd/MM/yyyy", java.util.Locale.getDefault()).format(Date()))

        btnGuardar.setOnClickListener {
            guardarCalificacion()
        }

        btnEliminar.setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Eliminar calificación")
                .setMessage("¿Está seguro de eliminar la calificación registrada?")
                .setPositiveButton("Eliminar") { _, _ ->
                    eliminarCalificacion()
                }
                .setNegativeButton("Cancelar", null)
                .show()
        }
    }

    // CONFIGURAR SPINNER DE ESTUDIANTES
    private fun configurarSpinnerEstudiantes() {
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
        spEstudiante.adapter = adapter

        spEstudiante.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: android.widget.AdapterView<*>, view: android.view.View?, position: Int, id: Long) {
                if (position < estudiantes.size) {
                    selectedEstudiante = estudiantes[position]
                }
            }

            override fun onNothingSelected(parent: android.widget.AdapterView<*>) {
            }
        }
    }

    // CONFIGURAR SPINNER DE TIPO DE EVALUACION
    private fun configurarSpinnerTipoEvaluacion() {
        val tipos = arrayOf(
            "Parcial",
            "Quiz",
            "Tarea",
            "Laboratorio"
        )

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            tipos
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spTipoEvaluacion.adapter = adapter
        spTipoEvaluacion.setSelection(0, false)
    }

    // REGISTRAR CALIFICACION
    private fun guardarCalificacion() {
        val estudiante = selectedEstudiante

        if (estudiante == null) {
            Toast.makeText(this, "Seleccione un estudiante", Toast.LENGTH_SHORT).show()
            return
        }

        val materia = etMateria.text.toString().trim()
        val parcial = etParcial.text.toString().trim().toIntOrNull()
        val tipoEvaluacion = spTipoEvaluacion.selectedItem.toString()
        val calificacion = etCalificacion.text.toString().trim().toDoubleOrNull()
        val fecha = etFecha.text.toString().trim()

        if (materia.isEmpty() || parcial == null || calificacion == null || fecha.isEmpty()) {
            Toast.makeText(this, "Complete todos los campos", Toast.LENGTH_SHORT).show()
            return
        }

        if (calificacion < 0 || calificacion > 5) {
            Toast.makeText(this, "La calificación debe estar entre 0 y 5", Toast.LENGTH_SHORT).show()
            return
        }

        val materiaId = dbHelper.getMateriaIdPorNombre(materia)

        val idInsertado = dbHelper.insertarCalificacion(
            estudiante.id,
            materiaId,
            parcial,
            tipoEvaluacion,
            calificacion,
            fecha
        )

        if (idInsertado > 0L) {
            calificacionId = idInsertado
            Toast.makeText(this, "Calificación registrada correctamente", Toast.LENGTH_LONG).show()
            // MODULO 5: recalcula alertas y ofrece avisar al representante
            NotificadorAlertas.trasRegistro(this, estudiante.id)
        } else {
            Toast.makeText(this, "No se pudo registrar la calificación", Toast.LENGTH_LONG).show()
        }
    }

    // ELIMINAR CALIFICACION
    private fun eliminarCalificacion() {
        if (calificacionId <= 0L) {
            Toast.makeText(this, "No hay calificaciones registradas para eliminar", Toast.LENGTH_SHORT).show()
            return
        }

        val filas = dbHelper.eliminarCalificacion(calificacionId)

        if (filas > 0) {
            calificacionId = 0L
            etMateria.text.clear()
            etParcial.text.clear()
            etFecha.text.clear()
            etCalificacion.text.clear()
            Toast.makeText(this, "Calificación eliminada correctamente", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "Error al eliminar la calificación", Toast.LENGTH_LONG).show()
        }
    }
}
