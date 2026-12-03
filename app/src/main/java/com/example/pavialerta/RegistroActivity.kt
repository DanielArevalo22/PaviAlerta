
package com.example.pavialerta

import android.annotation.SuppressLint
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

class RegistroActivity : AppCompatActivity(),
    FechaSeleccionadaListener {

    private lateinit var etCedula: EditText
    private lateinit var etNombres: EditText
    private lateinit var etApellidos: EditText
    private lateinit var etEdad: EditText

    private lateinit var spNacionalidad: Spinner
    private lateinit var spGenero: Spinner

    private lateinit var rgEstadoCivil: RadioGroup

    private lateinit var tvFechaNacimiento: TextView
    private lateinit var ratingIngles: RatingBar

    private var fechaNacimiento: String? = null

    private lateinit var dbHelper: DBHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MODULO 1: control de acceso por rol
        Sesion.exigir(this, Permiso.GESTIONAR_ESTUDIANTES) ?: return
        setContentView(R.layout.activity_registro)

        dbHelper = DBHelper(this)

        // REFERENCIAS DE LOS EDITTEXT
        etCedula = findViewById(R.id.etCedula)
        etNombres = findViewById(R.id.etNombres)
        etApellidos = findViewById(R.id.etApellidos)
        etEdad = findViewById(R.id.etEdad)

        // REFERENCIAS DE LOS SPINNER
        spNacionalidad = findViewById(R.id.spNacionalidad)
        spGenero = findViewById(R.id.spGenero)

        // ESTADO CIVIL
        rgEstadoCivil = findViewById(R.id.rgEstadoCivil)

        // FECHA Y RATINGBAR
        tvFechaNacimiento = findViewById(R.id.tvFechaNacimiento)
        ratingIngles = findViewById(R.id.ratingIngles)

        // BOTONES
        val btnFecha = findViewById<Button>(R.id.btnFechaNacimiento)
        val btnRegistrar = findViewById<Button>(R.id.btnRegistrar)
        val btnConsultar = findViewById<Button>(R.id.btnConsultar)
        val btnBorrar = findViewById<Button>(R.id.btnBorrar)
        val btnCancelar = findViewById<Button>(R.id.btnCancelar)

        configurarSpinners()

        // SELECCIONAR FECHA
        btnFecha.setOnClickListener {
            FechaPickerFragment().show(
                supportFragmentManager,
                "FechaPicker"
            )
        }

        // BOTON REGISTRAR
        btnRegistrar.setOnClickListener {
            registrarUsuario()
        }

        // BOTON CONSULTAR REGISTROS GUARDADOS
        btnConsultar.setOnClickListener {
            consultarRegistros()
        }

        // BOTON BORRAR
        btnBorrar.setOnClickListener {
            borrarFormulario()
        }

        // BOTON CANCELAR
        btnCancelar.setOnClickListener {
            finish()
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

    // REGISTRAR USUARIO
    private fun registrarUsuario() {

        val cedula = etCedula.text.toString().trim()
        val nombres = etNombres.text.toString().trim()
        val apellidos = etApellidos.text.toString().trim()
        val edadTexto = etEdad.text.toString().trim()

        // VALIDAR CAMPOS VACIOS
        if (cedula.isEmpty() || nombres.isEmpty() ||
            apellidos.isEmpty() || edadTexto.isEmpty()
        ) {
            Toast.makeText(
                this,
                "Complete todos los campos",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // VALIDAR CEDULA
        if (!cedula.matches(Regex("[0-9]{10}"))) {
            etCedula.error = "Ingrese 10 números"
            return
        }

        // VALIDAR NOMBRES Y APELLIDOS
        val patronTexto = Regex("[\\p{L}][\\p{L} '-]*")

        if (!nombres.matches(patronTexto)) {
            etNombres.error = "Ingrese solamente letras"
            return
        }

        if (!apellidos.matches(patronTexto)) {
            etApellidos.error = "Ingrese solamente letras"
            return
        }

        // VALIDAR EDAD
        val edad = edadTexto.toIntOrNull()

        if (edad == null || edad !in 1..120) {
            etEdad.error = "Ingrese una edad válida"
            return
        }

        // VALIDAR NACIONALIDAD Y GENERO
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

        // VALIDAR ESTADO CIVIL
        val idRadio = rgEstadoCivil.checkedRadioButtonId

        if (idRadio == -1) {
            Toast.makeText(
                this,
                "Seleccione estado civil",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val estadoCivil = findViewById<RadioButton>(
            idRadio
        ).text.toString()

        // VALIDAR FECHA
        if (fechaNacimiento == null) {
            Toast.makeText(
                this,
                "Seleccione fecha de nacimiento",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // OBTENER DATOS
        val nacionalidad = spNacionalidad.selectedItem.toString()
        val genero = spGenero.selectedItem.toString()
        val nivelIngles = ratingIngles.rating

        // GUARDAR LOS DATOS EN LA BASE DE DATOS SQLITE
        val idInsertado = try {
            dbHelper.insertarEstudiante(
                cedula, nombres, apellidos, edad,
                nacionalidad, genero, estadoCivil,
                fechaNacimiento ?: "", nivelIngles
            )
        } catch (e: android.database.sqlite.SQLiteConstraintException) {
            -1L
        }

        if (idInsertado > 0) {
            Toast.makeText(
                this,
                "Los datos han sido guardados correctamente",
                Toast.LENGTH_LONG
            ).show()
        } else if (idInsertado == -1L) {
            Toast.makeText(
                this,
                "La cédula ya se encuentra registrada",
                Toast.LENGTH_LONG
            ).show()
        } else {
            Toast.makeText(
                this,
                "No se pudo guardar la información",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // CONSULTAR LOS ESTUDIANTES GUARDADOS EN LA BASE DE DATOS SQLITE
    private fun consultarRegistros() {

        val estudiantes = dbHelper.listarEstudiantes()

        if (estudiantes.isEmpty()) {
            mostrarDialogo(
                "Consultar registros",
                "No existen registros guardados en la base de datos."
            )
            return
        }

        val texto = StringBuilder()

        estudiantes.forEachIndexed { indice, registro ->

            texto.append("Registro ${indice + 1}\n")
            texto.append("Cédula: ${registro.cedula}\n")
            texto.append("Nombres: ${registro.nombres}\n")
            texto.append("Apellidos: ${registro.apellidos}\n")
            texto.append("Edad: ${registro.edad}\n")
            texto.append("Nacionalidad: ${registro.nacionalidad}\n")
            texto.append("Género: ${registro.genero}\n")
            texto.append("Estado civil: ${registro.estadoCivil}\n")
            texto.append("Fecha de nacimiento: ${registro.fechaNacimiento}\n")
            texto.append("Nivel de inglés: ${registro.nivelIngles} / 5\n")
            texto.append("────────────────────────\n")
        }

        mostrarDialogo("Registros guardados", texto.toString().trim())
    }

    // MOSTRAR LOS DATOS EN UNA VENTANA MODAL (ALERTDIALOG)
    // NO SE UTILIZA TOAST PARA MOSTRAR LOS DATOS RECUPERADOS
    private fun mostrarDialogo(titulo: String, mensaje: String) {
        AlertDialog.Builder(this)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setPositiveButton("Cerrar", null)
            .show()
    }

    // BORRAR FORMULARIO
    @SuppressLint("SetTextI18n")
    private fun borrarFormulario() {

        etCedula.text.clear()
        etNombres.text.clear()
        etApellidos.text.clear()
        etEdad.text.clear()

        spNacionalidad.setSelection(0)
        spGenero.setSelection(0)

        rgEstadoCivil.clearCheck()

        fechaNacimiento = null
        tvFechaNacimiento.text = "No seleccionada"

        ratingIngles.rating = 0f

        Toast.makeText(
            this,
            "Formulario limpiado correctamente",
            Toast.LENGTH_SHORT
        ).show()
    }
}
