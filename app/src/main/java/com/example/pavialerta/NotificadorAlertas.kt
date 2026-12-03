package com.example.pavialerta

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.appcompat.app.AlertDialog
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * MODULO 5 - Sistema de notificaciones.
 *
 *  - Dentro de la app: alertas guardadas en la tabla `alertas` (las muestra el panel).
 *  - Notificación del sistema: al abrir la app, cada usuario recibe un aviso con las
 *    alertas de sus estudiantes que todavía no se le habían notificado.
 *  - Correo electrónico: abre la app de correo del dispositivo con destinatarios,
 *    asunto y resumen ya escritos (la BD es local, no hay servidor de correo propio).
 */
object NotificadorAlertas {

    private const val CANAL_ID = "alertas_academicas"
    private const val PREFS = "pavi_notificaciones"
    private const val MAX_LINEAS = 5

    // ---------- NOTIFICACIONES DEL SISTEMA ----------

    fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val canal = NotificationChannel(CANAL_ID, "Alertas académicas", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Avisos de riesgo académico, inasistencias y tareas atrasadas"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    /** Android 13+ pide permiso para mostrar notificaciones. */
    fun solicitarPermisoSiFalta(activity: Activity, lanzador: ActivityResultLauncher<String>) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            lanzador.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    /**
     * Publica una notificación con las alertas activas y sin leer que este usuario
     * aún no recibió. Devuelve cuántas se avisaron.
     */
    fun avisarNuevas(context: Context, usuario: Usuario, estados: List<EstadoEstudiante>): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val clave = "ultima_alerta_${usuario.id}"
        val ultima = prefs.getLong(clave, 0L)
        val pendientes = estados.flatMap { it.alertasActivas }
            .filter { !it.leida && it.id > ultima }
            .sortedBy { NivelRiesgo.desdeClave(it.nivel).orden }
        if (pendientes.isEmpty()) return 0

        crearCanal(context)
        val abrir = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val titulo = if (pendientes.size == 1) "1 alerta académica nueva" else "${pendientes.size} alertas académicas nuevas"
        val estilo = NotificationCompat.InboxStyle().setBigContentTitle(titulo)
        pendientes.take(MAX_LINEAS).forEach { estilo.addLine(it.mensaje) }
        if (pendientes.size > MAX_LINEAS) estilo.setSummaryText("y ${pendientes.size - MAX_LINEAS} más")

        val notificacion = NotificationCompat.Builder(context, CANAL_ID)
            .setSmallIcon(R.drawable.ic_alerta)
            .setColor(ContextCompat.getColor(context, R.color.riesgo_alto))
            .setContentTitle(titulo)
            .setContentText(pendientes.first().mensaje)
            .setStyle(estilo)
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()

        // Sin permiso no se marca nada como avisado: se notificará cuando lo conceda.
        // (Las alertas siguen visibles dentro de la app en todo caso.)
        val gestor = NotificationManagerCompat.from(context)
        if (!gestor.areNotificationsEnabled()) return 0
        try {
            gestor.notify(ID_BASE + (usuario.id % 1000).toInt(), notificacion)
        } catch (_: SecurityException) {
            return 0
        }
        prefs.edit().putLong(clave, pendientes.maxOf { it.id }).apply()
        return pendientes.size
    }

    private const val ID_BASE = 5000

    // ---------- AVISO TRAS REGISTRAR NOTAS / ASISTENCIA / TAREAS ----------

    /**
     * Lo llaman las pantallas del Módulo 2 después de guardar. Recalcula la situación
     * del estudiante y, si aparecieron alertas nuevas, ofrece avisar al representante.
     */
    fun trasRegistro(activity: Activity, estudianteId: Long) {
        val estado = PanelAcademico(activity).evaluar(estudianteId) ?: return
        if (estado.alertasNuevas.isEmpty() || activity.isFinishing) return
        AlertDialog.Builder(activity)
            .setTitle("⚠ Nueva alerta: ${estado.estudiante.nombreCompleto}")
            .setMessage(estado.alertasNuevas.joinToString("\n\n") { "• " + it.mensaje })
            .setPositiveButton("Avisar por correo") { _, _ -> correoARepresentantes(activity, estado) }
            .setNeutralButton("Ver seguimiento") { _, _ -> SeguimientoEstudianteActivity.abrir(activity, estudianteId) }
            .setNegativeButton("Cerrar", null)
            .show()
    }

    // ---------- CORREO ----------

    fun correoARepresentantes(activity: Activity, estado: EstadoEstudiante) {
        val repo = AcademicoRepository(activity)
        val destinatarios = repo.representantesDeEstudiante(estado.estudiante.id).map { it.email }
        if (destinatarios.isEmpty()) {
            activity.toast("El estudiante no tiene representantes vinculados con cuenta activa", largo = true)
            return
        }
        val firma = Sesion.usuarioActual(activity)?.let { "${it.nombreVisible}\n${it.email}" } ?: "PaviAlerta"
        abrirCorreo(
            activity,
            destinatarios,
            "PaviAlerta: situación académica de ${estado.estudiante.nombreCompleto}",
            AnalisisAcademico.textoCorreo(estado, AnalisisAcademico.recomendacionesRepresentante(estado), firma)
        )
    }

    fun correoADocentes(activity: Activity, panel: PanelAcademico, estado: EstadoEstudiante) {
        val destinatarios = panel.correosDocentes(estado)
        if (destinatarios.isEmpty()) {
            activity.toast("Las materias del estudiante aún no tienen docente asignado", largo = true)
            return
        }
        val remitente = Sesion.usuarioActual(activity)
        abrirCorreo(
            activity,
            destinatarios,
            "Consulta sobre ${estado.estudiante.nombreCompleto}",
            "Estimado/a docente:\n\nSoy representante de ${estado.estudiante.nombreCompleto} " +
                "(${estado.curso?.descripcion ?: "sin curso"}) y quisiera conversar sobre su rendimiento.\n\n" +
                "Atentamente,\n${remitente?.nombreVisible.orEmpty()}\n${remitente?.email.orEmpty()}"
        )
    }

    private fun abrirCorreo(activity: Activity, destinatarios: List<String>, asunto: String, cuerpo: String) {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_EMAIL, destinatarios.toTypedArray())
            putExtra(Intent.EXTRA_SUBJECT, asunto)
            putExtra(Intent.EXTRA_TEXT, cuerpo)
        }
        try {
            activity.startActivity(Intent.createChooser(intent, "Enviar correo con…"))
        } catch (_: ActivityNotFoundException) {
            activity.toast("No hay una aplicación de correo configurada en el dispositivo", largo = true)
        }
    }
}
