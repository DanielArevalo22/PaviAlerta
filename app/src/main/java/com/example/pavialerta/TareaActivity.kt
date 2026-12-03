package com.example.pavialerta

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class TareaActivity : AppCompatActivity() {

    private lateinit var dbHelper: DBHelper
    private lateinit var usuarioSesion: Usuario
    private lateinit var spEstudiante: Spinner
    private lateinit var etMateria: EditText
    private lateinit var etDescripcion: EditText
    private lateinit var spEstado: Spinner
    private lateinit var etFechaEntrega: EditText
    private lateinit var etCalificacion: EditText
    private lateinit var btnGuardar: Button
    private lateinit var btnEliminar: Button

    private var estudiantes: List<Registro> = emptyList()
    private var selectedEstudiante: Registro? = null
    private var tareaId: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MODULO 1: control de acceso por rol
        usuarioSesion = Sesion.exigir(this, Permiso.REGISTRAR_TAREAS) ?: return
        setContentView(R.layout.activity_tarea)

        dbHelper = DBHelper(this)

        spEstudiante = findViewById(R.id.spEstudiante)
        etMateria = findViewById(R.id.etMateria)
        etDescripcion = findViewById(R.id.etDescripcion)
        spEstado = findViewById(R.id.spEstado)
        etFechaEntrega = findViewById(R.id.etFechaEntrega)
        etCalificacion = findViewById(R.id.etCalificacion)
        btnGuardar = findViewById(R.id.btnGuardar)
        btnEliminar = findViewById(R.id.btnEliminar)

        configurarSpinnerEstudiantes()
        configurarSpinnerEstados()

        btnGuardar.setOnClickListener {
            guardarTarea()
        }

        btnEliminar.setOnClickListener {
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Eliminar tarea")
                .setMessage("¿Está seguro de eliminar la tarea registrada?")
                .setPositiveButton("Eliminar") { _, _ ->
                    eliminarTarea()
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

    // CONFIGURAR SPINNER DE ESTADOS DE LA TAREA
    private fun configurarSpinnerEstados() {
        val estados = arrayOf(
            DBHelper.ESTADO_TAREA_PENDIENTE,
            DBHelper.ESTADO_TAREA_ENTREGADA,
            DBHelper.ESTADO_TAREA_ATRASADA
        )

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            estados
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spEstado.adapter = adapter
        spEstado.setSelection(0, false)
    }

    // GUARDAR TAREA
    private fun guardarTarea() {
        val estudiante = selectedEstudiante

        if (estudiante == null) {
            Toast.makeText(this, "Seleccione un estudiante", Toast.LENGTH_SHORT).show()
            return
        }

        val materia = etMateria.text.toString().trim()
        val descripcion = etDescripcion.text.toString().trim()
        val estado = spEstado.selectedItem.toString()
        val fechaEntrega = etFechaEntrega.text.toString().trim()
        val calificacion = etCalificacion.text.toString().trim().toDoubleOrNull()

        if (materia.isEmpty() || descripcion.isEmpty() || fechaEntrega.isEmpty()) {
            Toast.makeText(this, "Complete todos los campos", Toast.LENGTH_SHORT).show()
            return
        }

        val estadoValido = listOf(
            DBHelper.ESTADO_TAREA_ENTREGADA,
            DBHelper.ESTADO_TAREA_PENDIENTE,
            DBHelper.ESTADO_TAREA_ATRASADA
        ).contains(estado)

        if (!estadoValido) {
            Toast.makeText(this, "Seleccione un estado válido", Toast.LENGTH_SHORT).show()
            return
        }

        val materiaId = dbHelper.getMateriaIdPorNombre(materia)

        val idInsertado = dbHelper.insertarTarea(
            estudiante.id,
            materiaId,
            descripcion,
            estado,
            fechaEntrega,
            calificacion
        )

        if (idInsertado > 0L) {
            tareaId = idInsertado
            Toast.makeText(this, "Tarea registrada correctamente", Toast.LENGTH_LONG).show()
            // MODULO 5: recalcula alertas y ofrece avisar al representante
            NotificadorAlertas.trasRegistro(this, estudiante.id)
        } else {
            Toast.makeText(this, "No se pudo registrar la tarea", Toast.LENGTH_LONG).show()
        }
    }

    // ELIMINAR TAREA
    private fun eliminarTarea() {
        if (tareaId <= 0L) {
            Toast.makeText(this, "No hay tareas registradas para eliminar", Toast.LENGTH_SHORT).show()
            return
        }

        val filas = dbHelper.eliminarTarea(tareaId)

        if (filas > 0) {
            tareaId = 0L
            Toast.makeText(this, "Tarea eliminada correctamente", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, "Error al eliminar la tarea", Toast.LENGTH_LONG).show()
        }
    }
}
