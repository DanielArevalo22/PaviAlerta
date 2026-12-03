package com.example.pavialerta

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/**
 * MODULO 1 - Inicio de sesión contra la tabla "usuarios" (claves con hash).
 * Tras autenticar, cada rol entra a su propia vista de inicio.
 */
class LoginActivity : AppCompatActivity() {

    private lateinit var etEmail: EditText
    private lateinit var etClave: EditText
    private lateinit var chkMantenerSesion: CheckBox
    private lateinit var repo: AcademicoRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        repo = AcademicoRepository(this)

        etEmail = findViewById(R.id.editTextText)
        etClave = findViewById(R.id.editTextTextPassword)
        chkMantenerSesion = findViewById(R.id.chkMantenerSesion)

        // BOTON INICIAR SESION
        findViewById<Button>(R.id.button2).setOnClickListener { iniciarSesion() }

        // BOTON REGISTRARSE (CUENTA DE USUARIO, NO DE ESTUDIANTE)
        findViewById<Button>(R.id.button).setOnClickListener {
            startActivity(Intent(this, RegistroCuentaActivity::class.java))
        }

        // OLVIDÓ SU CONTRASEÑA
        findViewById<Button>(R.id.button3).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Recuperar contraseña")
                .setMessage(
                    "Por seguridad, la contraseña solo puede restablecerla el personal " +
                        "administrativo de la institución desde Gestión de usuarios."
                )
                .setPositiveButton("Entendido", null)
                .show()
        }

        intent.getStringExtra(EXTRA_EMAIL)?.let { etEmail.setText(it) }
    }

    private fun iniciarSesion() {
        val email = etEmail.text.toString().trim()
        val clave = etClave.text.toString()

        if (email.isEmpty() || clave.isEmpty()) {
            toast("Ingrese su correo y contraseña")
            return
        }

        when (val resultado = repo.autenticar(email, clave)) {
            is ResultadoLogin.Exito -> {
                val usuario = resultado.usuario
                Sesion.iniciar(this, usuario, chkMantenerSesion.isChecked)
                toast("Bienvenido/a, ${usuario.nombreVisible}")
                Sesion.abrirInicio(this, usuario)
            }
            ResultadoLogin.CuentaInactiva ->
                toast("Su cuenta está desactivada. Contacte al administrador.", largo = true)
            ResultadoLogin.CredencialesInvalidas -> {
                etClave.text.clear()
                toast("Correo o contraseña incorrectos")
            }
        }
    }

    companion object {
        const val EXTRA_EMAIL = "email"
    }
}
