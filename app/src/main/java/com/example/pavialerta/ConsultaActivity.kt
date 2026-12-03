package com.example.pavialerta

import android.annotation.SuppressLint
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class ConsultaActivity : AppCompatActivity(),
    FechaSeleccionadaListener {

    private lateinit var etBuscarCedula: EditText
    private lateinit var etCedula: EditText
    private lateinit var etNombres: EditText
    private lateinit var etApellidos: EditText
    private lateinit var etEdad: EditText

    private lateinit var spNacionalidad: Spinner
    private lateinit var spGenero: Spinner

    private lateinit var rgEstadoCivil: RadioGroup

    private lateinit var tvFechaNacimiento: TextView
    private lateinit var ratingIngles: RatingBar

    private lateinit var dbHelper: DBHelper

    private var fechaNacimiento: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MODULO 1: control de acceso por rol
        Sesion.exigir(this, Permiso.GESTIONAR_ESTUDIANTES) ?: return
        setContentView(R.layout.activity_consulta)

        dbHelper = DBHelper(this)

        // REFERENCIAS
        etBuscarCedula = findViewById(R.id.etBuscarCedula)
        etCedula = findViewById(R.id.etCedula)
        etNombres = findViewById(R.id.etNombres)
        etApellidos = findViewById(R.id.etApellidos)
        etEdad = findViewById(R.id.etEdad)

        spNacionalidad = findViewById(R.id.spNacionalidad)
        spGenero = findViewById(R.id.spGenero)

        rgEstadoCivil = findViewById(R.id.rgEstadoCivil)

        tvFechaNacimiento = findViewById(R.id.tvFechaNacimiento)
        ratingIngles = findViewById(R.id.ratingIngles)

        val btnFecha = findViewById<Button>(R.id.btnFechaNacimiento)
        val btnBuscar = findViewById<Button>(R.id.btnBuscar)
        val btnActualizar = findViewById<Button>(R.id.btnActualizar)
        val btnEliminar = findViewById<Button>(R.id.btnEliminar)
        val btnCancelar = findViewById<Button>(R.id.btnCancelar)

        configurarSpinners()

        btnFecha.setOnClickListener {
            FechaPickerFragment().show(
                supportFragmentManager,
                "FechaPicker"
            )
        }

        btnBuscar.setOnClickListener { buscar() }
        btnActualizar.setOnClickListener { actualizar() }
        btnEliminar.setOnClickListener { confirmarEliminar() }
        btnCancelar.setOnClickListener { finish() }

        // MODULO 1: si se abre desde "Estudiantes", se busca directamente la cédula recibida
        intent.getStringExtra(EXTRA_CEDULA)?.let {
            etBuscarCedula.setText(it)
            buscar()
        }
    }

    // CONFIGURAR SPINNERS
    private fun configurarSpinners() {

        val nacionalidades = arrayOf(
            "Seleccione nacionalidad",
            "Ecuatoriana",
            "Colombiana",
            "Peruana",
            "Venezolana",
            "Argentina",
            "Chilena",
            "Otra"
        )

        val adapterNacionalidad = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            nacionalidades
        )
        adapterNacionalidad.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )
        spNacionalidad.adapter = adapterNacionalidad

        val generos = arrayOf(
            "Seleccione género",
            "Masculino",
            "Femenino",
            "Otro",
            "Prefiero no decirlo"
        )

        val adapterGenero = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            generos
        )
        adapterGenero.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )
        spGenero.adapter = adapterGenero
    }

    // RECIBIR FECHA DEL CALENDARIO
    override fun onFechaSeleccionada(
        dia: Int,
        mes: Int,
        anio: Int
    ) {
        fechaNacimiento = String.format(
            Locale.getDefault(),
            "%02d/%02d/%04d",
            dia,
            mes,
            anio
        )

        tvFechaNacimiento.text = fechaNacimiento
    }

    // BUSCAR REGISTRO POR CEDULA
    private fun buscar() {
        val cedulaBuscada = etBuscarCedula.text.toString().trim()

        if (cedulaBuscada.isEmpty()) {
            Toast.makeText(
                this,
                "Ingrese una cédula",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val registro = dbHelper.consultarEstudiantePorCedula(cedulaBuscada)

        if (registro == null) {
            Toast.makeText(
                this,
                "No se encontró el registro",
                Toast.LENGTH_SHORT
            ).show()
            limpiarCampos()
            return
        }

        // LLENAR LOS CAMPOS CON LOS DATOS RECUPERADOS
        etCedula.setText(registro.cedula)
        etCedula.isEnabled = false

        etNombres.setText(registro.nombres)
        etApellidos.setText(registro.apellidos)
        etEdad.setText(registro.edad.toString())

        setSpinnerSelection(spNacionalidad, registro.nacionalidad)
        setSpinnerSelection(spGenero, registro.genero)

        selectRadioByLabel(rgEstadoCivil, registro.estadoCivil)

        fechaNacimiento = registro.fechaNacimiento
        tvFechaNacimiento.text = registro.fechaNacimiento

        ratingIngles.rating = registro.nivelIngles

        Toast.makeText(
            this,
            "Registro encontrado",
            Toast.LENGTH_SHORT
        ).show()
    }

    // ACTUALIZAR REGISTRO
    private fun actualizar() {
        val cedula = etCedula.text.toString().trim()

        if (cedula.isEmpty()) {
            Toast.makeText(
                this,
                "Busque un registro primero",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val nombres = etNombres.text.toString().trim()
        val apellidos = etApellidos.text.toString().trim()
        val edadTexto = etEdad.text.toString().trim()

        if (nombres.isEmpty() || apellidos.isEmpty() || edadTexto.isEmpty()) {
            Toast.makeText(
                this,
                "Complete todos los campos",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val patronTexto = Regex("[\\p{L}][\\p{L} '-]*")

        if (!nombres.matches(patronTexto)) {
            etNombres.error = "Ingrese solamente letras"
            return
        }

        if (!apellidos.matches(patronTexto)) {
            etApellidos.error = "Ingrese solamente letras"
            return
        }

        val edad = edadTexto.toIntOrNull()

        if (edad == null || edad !in 1..120) {
            etEdad.error = "Ingrese una edad válida"
            return
        }

        if (spNacionalidad.selectedItemPosition == 0 ||
            spGenero.selectedItemPosition == 0
        ) {
            Toast.makeText(
                this,
                "Seleccione nacionalidad y género",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val idRadio = rgEstadoCivil.checkedRadioButtonId

        if (idRadio == -1) {
            Toast.makeText(
                this,
                "Seleccione estado civil",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val estadoCivil = findViewById<RadioButton>(idRadio).text.toString()

        if (fechaNacimiento == null) {
            Toast.makeText(
                this,
                "Seleccione fecha de nacimiento",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val nacionalidad = spNacionalidad.selectedItem.toString()
        val genero = spGenero.selectedItem.toString()
        val nivelIngles = ratingIngles.rating

        val filas = dbHelper.actualizarEstudiante(
            cedula, nombres, apellidos, edad,
            nacionalidad, genero, estadoCivil,
            fechaNacimiento ?: "", nivelIngles
        )

        if (filas > 0) {
            Toast.makeText(
                this,
                "Registro actualizado correctamente",
                Toast.LENGTH_LONG
            ).show()
        } else {
            Toast.makeText(
                this,
                "Error al actualizar el registro",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // CONFIRMAR Y ELIMINAR REGISTRO
    private fun confirmarEliminar() {
        val cedula = etCedula.text.toString().trim()

        if (cedula.isEmpty()) {
            Toast.makeText(
                this,
                "Busque un registro primero",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Eliminar registro")
            .setMessage("¿Está seguro de eliminar el registro de la cédula $cedula?")
            .setPositiveButton("Eliminar") { _, _ ->
                eliminar()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun eliminar() {
        val cedula = etCedula.text.toString().trim()

        val filas = dbHelper.eliminarEstudiante(cedula)

        if (filas > 0) {
            Toast.makeText(
                this,
                "Registro eliminado",
                Toast.LENGTH_LONG
            ).show()
            limpiarCampos()
        } else {
            Toast.makeText(
                this,
                "Error al eliminar el registro",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // LIMPIAR CAMPOS
    @SuppressLint("SetTextI18n")
    private fun limpiarCampos() {
        etCedula.setText("")
        etCedula.isEnabled = true
        etNombres.setText("")
        etApellidos.setText("")
        etEdad.setText("")

        spNacionalidad.setSelection(0)
        spGenero.setSelection(0)

        rgEstadoCivil.clearCheck()

        fechaNacimiento = null
        tvFechaNacimiento.text = "No seleccionada"

        ratingIngles.rating = 0f

        etBuscarCedula.setText("")
    }

    // SELECCIONAR ITEM DEL SPINNER POR SU VALOR
    private fun setSpinnerSelection(spinner: Spinner, value: String) {
        val adapter = spinner.adapter

        for (i in 0 until adapter.count) {
            if (adapter.getItem(i).toString() == value) {
                spinner.setSelection(i)
                return
            }
        }
    }

    // SELECCIONAR RADIOBUTTON POR SU TEXTO
    private fun selectRadioByLabel(group: RadioGroup, label: String) {
        for (i in 0 until group.childCount) {
            val rb = group.getChildAt(i) as? RadioButton

            if (rb != null && rb.text.toString() == label) {
                rb.isChecked = true
                return
            }
        }
    }

    companion object {
        const val EXTRA_CEDULA = "cedula"
    }
}
