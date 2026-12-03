package com.example.pavialerta

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.github.mikephil.charting.charts.LineChart

/**
 * MODULO 5 - Seguimiento de un estudiante (vista del representante y detalle del docente).
 *  - Resumen académico, nivel de riesgo y alertas activas.
 *  - Rendimiento actual vs. proyectado por materia y gráfico de tendencia.
 *  - Recomendaciones según el rol (hogar para el representante, refuerzo para el docente).
 *  - Exportar reporte PDF y avisar por correo.
 * Solo se abre si el estudiante es visible para el usuario (regla del Módulo 1).
 */
class SeguimientoEstudianteActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_ESTUDIANTE_ID = "estudiante_id"

        fun abrir(context: Context, estudianteId: Long) {
            context.startActivity(
                Intent(context, SeguimientoEstudianteActivity::class.java).putExtra(EXTRA_ESTUDIANTE_ID, estudianteId)
            )
        }
    }

    private lateinit var usuario: Usuario
    private lateinit var panel: PanelAcademico
    private var estudianteId = 0L
    private var estado: EstadoEstudiante? = null

    private val guardarPdf = registerForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) exportarPdf(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usuario = Sesion.usuarioActual(this) ?: return Sesion.irAlLogin(this)
        estudianteId = intent.getLongExtra(EXTRA_ESTUDIANTE_ID, 0L)
        panel = PanelAcademico(this)
        if (panel.repo.estudiantesVisiblesPara(usuario).none { it.id == estudianteId }) {
            toast("No tiene acceso a la información de este estudiante", largo = true)
            finish()
            return
        }
        setContentView(R.layout.activity_seguimiento)
        configurarBarra("Seguimiento académico", colorDeRol(usuario.rolEnum))

        val colorRol = ContextCompat.getColorStateList(this, colorDeRol(usuario.rolEnum))
        findViewById<Button>(R.id.btnExportarPdf).apply {
            backgroundTintList = colorRol
            setOnClickListener {
                val e = estado?.estudiante ?: return@setOnClickListener
                guardarPdf.launch("reporte_${e.apellidos}_${e.nombres}.pdf".replace(Regex("\\s+"), "_"))
            }
        }
        findViewById<Button>(R.id.btnCorreo).apply {
            setTextColor(colorRol)
            text = if (usuario.rolEnum == Rol.REPRESENTANTE) "Escribir a los docentes" else "Notificar al representante por correo"
            setOnClickListener {
                val actual = estado ?: return@setOnClickListener
                if (usuario.rolEnum == Rol.REPRESENTANTE) {
                    NotificadorAlertas.correoADocentes(this@SeguimientoEstudianteActivity, panel, actual)
                } else {
                    NotificadorAlertas.correoARepresentantes(this@SeguimientoEstudianteActivity, actual)
                }
            }
        }
        // MODULO 2: historial del estudiante filtrado por periodo
        findViewById<Button>(R.id.btnHistorial).apply {
            setTextColor(colorRol)
            setOnClickListener { HistorialEstudianteActivity.abrir(this@SeguimientoEstudianteActivity, estudianteId) }
        }
        findViewById<Button>(R.id.btnMarcarLeidas).apply {
            setTextColor(colorRol)
            setOnClickListener {
                val n = panel.marcarLeidas(estudianteId)
                toast(if (n == 1) "1 alerta marcada como leída" else "$n alertas marcadas como leídas")
                cargar()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::panel.isInitialized && estudianteId > 0) cargar()
    }

    private fun cargar() {
        val e = panel.evaluar(estudianteId) ?: run {
            toast("El estudiante ya no existe")
            finish()
            return
        }
        estado = e
        mostrarCabecera(e)
        mostrarIndicadores(e)
        mostrarAlertas(e)
        mostrarMaterias(e)
        Graficos.mostrarTendencia(
            findViewById<LineChart>(R.id.graficoTendenciaEstudiante),
            e.materias.map { SerieTendencia(it.nombre, it.tendencia, it.proyectado) }
        )
        mostrarRecomendaciones(e)
        mostrarTareas(e)
    }

    private fun mostrarCabecera(e: EstadoEstudiante) {
        findViewById<TextView>(R.id.tvNombreEstudiante).text = e.estudiante.nombreCompleto
        val parentesco = if (usuario.rolEnum == Rol.REPRESENTANTE) {
            panel.repo.listarVinculos(representanteId = usuario.id, estudianteId = e.estudiante.id)
                .firstOrNull()?.parentesco?.let { " · $it" }.orEmpty()
        } else ""
        findViewById<TextView>(R.id.tvCursoEstudiante).text =
            "Cédula ${e.estudiante.cedula} · ${e.curso?.toString() ?: "Sin curso asignado"}$parentesco"
        findViewById<TextView>(R.id.tvNivelRiesgo).apply {
            text = e.nivel.etiqueta.uppercase()
            setBackgroundColor(ContextCompat.getColor(context, e.nivel.color))
        }
    }

    private fun mostrarIndicadores(e: EstadoEstudiante) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorIndicadores)
        contenedor.removeAllViews()
        val colorRol = colorDeRol(usuario.rolEnum)
        agregarIndicador(contenedor, e.promedioActual?.let { AnalisisAcademico.nota(it) } ?: "—", "Promedio actual", colorRol)
        agregarIndicador(
            contenedor, e.proyectado?.let { AnalisisAcademico.nota(it) } ?: "—", "Proyectado",
            if (e.nivel == NivelRiesgo.SIN_DATOS) colorRol else e.nivel.color
        )
        agregarIndicador(
            contenedor, e.inasistenciasSinJustificar.toString(), "Faltas sin justificar",
            if (e.inasistenciasSinJustificar >= AnalisisAcademico.INASISTENCIAS_MEDIO) R.color.riesgo_alto else colorRol
        )
        agregarIndicador(
            contenedor, e.tareasAtrasadas.toString(), "Tareas atrasadas",
            if (e.tareasAtrasadas > 0) R.color.riesgo_alto else colorRol
        )
    }

    private fun mostrarAlertas(e: EstadoEstudiante) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorAlertas)
        contenedor.removeAllViews()
        if (e.alertasActivas.isEmpty()) {
            agregarFilaPanel(contenedor, "Sin alertas activas", "No se detectan situaciones de riesgo en este momento.")
        }
        e.alertasActivas.forEach { alerta ->
            val nivel = NivelRiesgo.desdeClave(alerta.nivel)
            agregarFilaPanel(
                contenedor,
                (if (alerta.leida) "" else "● ") + nivel.etiqueta,
                "${alerta.mensaje}\n${alerta.fecha}" + if (alerta.leida) " · leída" else " · nueva",
                when (alerta.tipo) {
                    Alerta.TIPO_ASISTENCIA -> "ASISTENCIA"
                    Alerta.TIPO_TAREAS -> "TAREAS"
                    else -> "NOTAS"
                },
                nivel.color
            )
        }
        findViewById<Button>(R.id.btnMarcarLeidas).visibility = if (e.alertasSinLeer > 0) View.VISIBLE else View.GONE
    }

    private fun mostrarMaterias(e: EstadoEstudiante) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorMaterias)
        contenedor.removeAllViews()
        if (e.materias.isEmpty()) {
            agregarFilaPanel(contenedor, "Sin calificaciones", "Aún no hay notas registradas para este estudiante.")
            return
        }
        e.materias.forEach { m ->
            val docente = if (m.docenteNombre.isNotBlank()) " · ${m.docenteNombre}" else ""
            agregarFilaPanel(
                contenedor,
                m.nombre,
                "Actual ${AnalisisAcademico.nota(m.promedioActual)} → Proyectado ${AnalisisAcademico.nota(m.proyectado)}" +
                    " · ${m.totalNotas} nota(s)$docente",
                m.nivel.etiqueta.uppercase(),
                m.nivel.color
            ) { detalleMateria(m) }
        }
    }

    private fun detalleMateria(m: EstadoMateria) {
        val texto = buildString {
            appendLine("Promedio actual: ${AnalisisAcademico.nota(m.promedioActual)}")
            appendLine("Promedio proyectado: ${AnalisisAcademico.nota(m.proyectado)}")
            appendLine("Nivel: ${m.nivel.etiqueta}")
            appendLine()
            appendLine("Promedio por parcial:")
            m.tendencia.forEach { appendLine("  Parcial ${it.parcial}: ${AnalisisAcademico.nota(it.promedio)}") }
            m.parcialMasBajo?.let { appendLine("\nParcial más bajo: $it") }
            m.evaluacionMasBaja?.let { appendLine("Tipo de evaluación más bajo: $it") }
        }
        AlertDialog.Builder(this)
            .setTitle(m.nombre)
            .setMessage(texto.trim())
            .setPositiveButton("Cerrar", null)
            .show()
    }

    private fun mostrarRecomendaciones(e: EstadoEstudiante) {
        val esRepresentante = usuario.rolEnum == Rol.REPRESENTANTE
        findViewById<TextView>(R.id.tvTituloRecomendaciones).text =
            if (esRepresentante) "RECOMENDACIONES PARA EL ACOMPAÑAMIENTO EN CASA" else "ESTRATEGIAS DE REFUERZO"
        findViewById<TextView>(R.id.tvRecomendaciones).text =
            AnalisisAcademico.recomendacionesPara(usuario.rolEnum, e).joinToString("\n\n") { "• $it" }
    }

    private fun mostrarTareas(e: EstadoEstudiante) {
        val abiertas = e.tareas.filter { it.estado != DBHelper.ESTADO_TAREA_ENTREGADA }
            .sortedBy { if (it.estado == DBHelper.ESTADO_TAREA_ATRASADA) 0 else 1 }
        findViewById<TextView>(R.id.tvTareas).text = if (abiertas.isEmpty()) {
            "No hay tareas pendientes ni atrasadas."
        } else {
            abiertas.joinToString("\n") { "• ${it.descripcion} — ${it.estado} (entrega ${it.fechaEntrega})" }
        }
    }

    private fun exportarPdf(uri: Uri) {
        val actual = estado ?: return
        try {
            contentResolver.openOutputStream(uri)?.use { salida ->
                ReportePdf.generar(
                    this, salida, actual,
                    panel.repo.representantesDeEstudiante(actual.estudiante.id), usuario
                )
            } ?: throw IllegalStateException("No se pudo crear el archivo")
            AlertDialog.Builder(this)
                .setTitle("Reporte generado")
                .setMessage("El reporte PDF se guardó correctamente.")
                .setPositiveButton("Abrir") { _, _ -> abrirPdf(uri) }
                .setNegativeButton("Cerrar", null)
                .show()
        } catch (ex: Exception) {
            toast("No se pudo generar el PDF: ${ex.message}", largo = true)
        }
    }

    private fun abrirPdf(uri: Uri) {
        try {
            startActivity(
                Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            )
        } catch (_: ActivityNotFoundException) {
            toast("No hay una aplicación para abrir PDF. El archivo quedó guardado.", largo = true)
        }
    }
}
