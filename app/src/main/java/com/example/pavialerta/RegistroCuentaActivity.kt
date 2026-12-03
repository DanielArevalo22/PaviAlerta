package com.example.pavialerta

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

/**
 * MODULO 1 - Registro de cuentas con rol.
 *
 * Una persona puede crear su cuenta como Docente o Representante.
 * Las cuentas administrativas solo las crea un administrador (Gestión de usuarios),
 * para que nadie pueda otorgarse permisos de administración por su cuenta.
 */
class RegistroCuentaActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registro_cuenta)
        configurarBarra("Crear cuenta", R.color.border)

        repo = AcademicoRepository(this)

        val rgRol = findViewById<RadioGroup>(R.id.rgRolCuenta)
        val tvDescripcionRol = findViewById<TextView>(R.id.tvDescripcionRol)
        val etNombre = findViewById<EditText>(R.id.etNombreCuenta)
        val etCedula = findViewById<EditText>(R.id.etCedulaCuenta)
        val etEmail = findViewById<EditText>(R.id.etEmailCuenta)
        val etClave = findViewById<EditText>(R.id.etClaveCuenta)
        val etConfirmar = findViewById<EditText>(R.id.etConfirmarCuenta)

        fun rolElegido() = if (rgRol.checkedRadioButtonId == R.id.rbDocente) Rol.DOCENTE else Rol.REPRESENTANTE

        fun describirRol() {
            tvDescripcionRol.text = when (rolElegido()) {
                Rol.DOCENTE -> "Registra calificaciones, asistencia y tareas de las materias que la institución le asigne."
                else -> "Consulta la situación académica de los estudiantes que la institución vincule a su cuenta."
            }
        }
        rgRol.setOnCheckedChangeListener { _, _ -> describirRol() }
        describirRol()

        findViewById<Button>(R.id.btnYaTengoCuenta).setOnClickListener { finish() }

        findViewById<Button>(R.id.btnCrearCuenta).setOnClickListener {
            val cedula = etCedula.text.toString().trim()
            val clave = etClave.text.toString()
            when {
                !Validaciones.esCedulaValida(cedula) -> {
                    etCedula.error = "Ingrese 10 números"
                    return@setOnClickListener
                }
                clave != etConfirmar.text.toString() -> {
                    etConfirmar.error = "Las contraseñas no coinciden"
                    return@setOnClickListener
                }
            }
            val email = etEmail.text.toString().trim()
            manejar(repo.registrarUsuario(email, clave, rolElegido(), etNombre.text.toString(), cedula)) {
                toast("Cuenta creada. Ya puede iniciar sesión.", largo = true)
                startActivity(
                    Intent(this, LoginActivity::class.java)
                        .putExtra(LoginActivity.EXTRA_EMAIL, Validaciones.normalizarEmail(email))
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
                finish()
            }
        }
    }
}
