package com.example.pavialerta

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity

/**
 * Punto de entrada de la aplicación (LAUNCHER).
 *
 * MODULO 1: ya no muestra un menú único para todos. Enruta a la vista de
 * inicio de cada rol (Administrador, Docente o Representante) si hay una
 * sesión válida, o al login en caso contrario.
 */
class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val usuario = Sesion.usuarioActual(this)
        if (usuario == null) {
            Sesion.irAlLogin(this)
        } else {
            Sesion.abrirInicio(this, usuario)
        }
    }
}
