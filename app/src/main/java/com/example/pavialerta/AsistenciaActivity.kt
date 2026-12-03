package com.example.pavialerta

import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.RadioGroup
import android.widget.RatingBar
import android.widget.RadioButton
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class AsistenciaActivity : AppCompatActivity(),
    FechaSeleccionadaListener {

    private lateinit var dbHelper: DBHelper
    private lateinit var usuarioSesion: Usuario
    private lateinit var btnFecha: Button
    private lateinit var tvFecha: TextView
    private lateinit var spEstudiante: Spinner
    private lateinit var rgAsistencia: RadioGroup
    private lateinit var btnGuardar: Button

    private lateinit var rbPresente: RadioButton
    private lateinit var rbAusenteJustificado: RadioButton
    private lateinit var rbAusenteNoJustificado: RadioButton

    private var estudiantes: List<Registro> = emptyList()
    private var selectedEstudiante: Registro? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MODULO 1: control de acceso por rol
        usuarioSesion = Sesion.exigir(this, Permiso.REGISTRAR_ASISTENCIA) ?: return
        setContentView(R.layout.activity_asistencia)

        dbHelper = DBHelper(this)

        btnFecha = findViewById(R.id.btnFecha)
        tvFecha = findViewById(R.id.tvFecha)
        spEstudiante = findViewById(R.id.spEstudiante)
        rgAsistencia = findViewById(R.id.rgAsistencia)
        btnGuardar = findViewById(R.id.btnGuardar)

        rbPresente = findViewById(R.id.rbPresente)
        rbAusenteJustificado = findViewById(R.id.rbAusenteJustificado)
        rbAusenteNoJustificado = findViewById(R.id.rbAusenteNoJustificado)

        configurarSpinnerEstudiantes()

        btnFecha.setOnClickListener {
            FechaPickerFragment().show(
                supportFragmentManager,
                "FechaPicker"
            )
        }

        btnGuardar.setOnClickListener {
            guardarAsistencia()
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

    // RECIBIR FECHA DEL CALENDARIO
    override fun onFechaSeleccionada(
        dia: Int,
        mes: Int,
        anio: Int
    ) {
        val fecha = String.format(
            Locale.getDefault(),
            "%02d/%02d/%04d",
            dia,
            mes,
            anio
        )

        tvFecha.text = fecha
    }

    // GUARDAR ASISTENCIA
    private fun guardarAsistencia() {
        val estudiante = selectedEstudiante

        if (estudiante == null) {
            Toast.makeText(this, "Seleccione un estudiante", Toast.LENGTH_SHORT).show()
            return
        }

        val fecha = tvFecha.text.toString().trim()

        if (fecha.isEmpty()) {
            Toast.makeText(this, "Seleccione la fecha", Toast.LENGTH_SHORT).show()
            return
        }

        val idRadio = rgAsistencia.checkedRadioButtonId

        if (idRadio == -1) {
            Toast.makeText(this, "Seleccione la condición de asistencia", Toast.LENGTH_SHORT).show()
            return
        }

        val presente: Boolean
        val justificada: Boolean

        if (rbPresente.isChecked) {
            presente = true
            justificada = false
        } else if (rbAusenteJustificado.isChecked) {
            presente = false
            justificada = true
        } else {
            presente = false
            justificada = false
        }

        val idInsertado = dbHelper.insertarAsistencia(
            estudiante.id,
            fecha,
            presente,
            justificada
        )

        if (idInsertado > 0L) {
            Toast.makeText(this, "Asistencia registrada correctamente", Toast.LENGTH_LONG).show()
            // MODULO 5: recalcula alertas y ofrece avisar al representante
            NotificadorAlertas.trasRegistro(this, estudiante.id)
        } else {
            Toast.makeText(this, "No se pudo registrar la asistencia", Toast.LENGTH_LONG).show()
        }
    }
}
