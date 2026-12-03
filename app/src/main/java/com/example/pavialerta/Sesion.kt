package com.example.pavialerta

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * MODULO 1 - Gestión de la sesión y control de acceso por permisos.
 *
 * La sesión (id de usuario) siempre se guarda al iniciar sesión, para que
 * todas las pantallas conozcan el rol. "Mantener sesión" solo decide si la
 * sesión sobrevive a cerrar la aplicación.
 *
 * El rol NO se lee de las preferencias: se vuelve a leer de la base de datos,
 * así un usuario desactivado o con rol cambiado pierde el acceso de inmediato.
 */
object Sesion {

    private const val PREFS = "pavi_alerta"
    private const val KEY_USUARIO_ID = "usuario_id"
    private const val KEY_RECORDAR = "recordar"

    /** Se pierde al cerrar el proceso: indica que la sesión se abrió en esta ejecución. */
    private var abiertaEnEsteProceso = false

    fun iniciar(context: Context, usuario: Usuario, recordar: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .clear()
            .putLong(KEY_USUARIO_ID, usuario.id)
            .putBoolean(KEY_RECORDAR, recordar)
            .apply()
        abiertaEnEsteProceso = true
    }

    fun cerrar(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        abiertaEnEsteProceso = false
    }

    /** Usuario autenticado y activo, o null si no hay sesión válida. */
    fun usuarioActual(context: Context): Usuario? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val id = prefs.getLong(KEY_USUARIO_ID, -1L)
        if (id <= 0) return null
        if (!abiertaEnEsteProceso && !prefs.getBoolean(KEY_RECORDAR, false)) return null

        val usuario = AcademicoRepository(context).obtenerUsuario(id)
        if (usuario == null || !usuario.activo || usuario.rolEnum == null) {
            cerrar(context)
            return null
        }
        abiertaEnEsteProceso = true
        return usuario
    }

    fun tienePermiso(context: Context, permiso: Permiso): Boolean =
        usuarioActual(context)?.rolEnum?.tiene(permiso) == true

    /**
     * Guarda de acceso para el onCreate de cada pantalla protegida.
     * Si no hay sesión envía al login; si el rol no tiene el permiso, cierra la pantalla.
     * Uso: `val usuario = Sesion.exigir(this, Permiso.X) ?: return`
     */
    fun exigir(activity: Activity, permiso: Permiso): Usuario? {
        val usuario = usuarioActual(activity)
        if (usuario == null) {
            irAlLogin(activity)
            return null
        }
        if (usuario.rolEnum?.tiene(permiso) != true) {
            Toast.makeText(activity, "Su rol no tiene acceso a esta sección", Toast.LENGTH_LONG).show()
            activity.finish()
            return null
        }
        return usuario
    }

    fun irAlLogin(activity: Activity) {
        activity.startActivity(
            Intent(activity, LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        activity.finish()
    }

    /** Pantalla de inicio que corresponde a cada rol (vista diferenciada). */
    fun pantallaDeInicio(rol: Rol): Class<out Activity> = when (rol) {
        Rol.ADMINISTRADOR -> AdminHomeActivity::class.java
        Rol.DOCENTE -> DocenteHomeActivity::class.java
        Rol.REPRESENTANTE -> RepresentanteHomeActivity::class.java
    }

    fun abrirInicio(activity: Activity, usuario: Usuario) {
        val rol = usuario.rolEnum ?: return irAlLogin(activity)
        activity.startActivity(
            Intent(activity, pantallaDeInicio(rol))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        activity.finish()
    }
}
