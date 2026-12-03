package com.example.pavialerta

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/**
 * MODULO 2 - Control de asistencia e inasistencias (justificadas / no justificadas).
 *  - Un solo registro por estudiante y día: si ya existe, se corrige en lugar de duplicarse.
 *  - Resumen de días, asistencia y faltas; al tocar un día se corrige o se justifica la falta.
 * MODULO 1 - Acceso por rol (REGISTRAR_ASISTENCIA).
 * MODULO 5 - Tras guardar se recalculan las alertas y se ofrece avisar al representante.
 */
class AsistenciaActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository
    private lateinit var usuario: Usuario

    private lateinit var spEstudiante: Spinner
    private lateinit var btnFecha: Button
    private lateinit var btnGuardar: Button
    private lateinit var rbPresente: RadioButton
    private lateinit var rbAusenteJustificado: RadioButton
    private lateinit var rbAusenteNoJustificado: RadioButton

    private var estudiantes: List<Registro> = emptyList()
    private var fecha = RegistroAcademico.hoy()

    private val estudiante: Registro? get() = estudiantes.getOrNull(spEstudiante.selectedItemPosition)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MODULO 1: control de acceso por rol
        usuario = Sesion.exigir(this, Permiso.REGISTRAR_ASISTENCIA) ?: return
        setContentView(R.layout.activity_asistencia)
        configurarBarra("Asistencia", colorDeRol(usuario.rolEnum))
        repo = AcademicoRepository(this)

        spEstudiante = findViewById(R.id.spEstudiante)
        btnFecha = findViewById(R.id.btnFecha)
        btnGuardar = findViewById(R.id.btnGuardar)
        rbPresente = findViewById(R.id.rbPresente)
        rbAusenteJustificado = findViewById(R.id.rbAusenteJustificado)
        rbAusenteNoJustificado = findViewById(R.id.rbAusenteNoJustificado)

        btnFecha.text = fecha
        btnFecha.setOnClickListener {
            elegirFecha(fecha) {
                fecha = it
                btnFecha.text = it
                mostrarRegistroDelDia()
            }
        }
        btnGuardar.setOnClickListener { guardar() }

        estudiantes = spEstudiante.cargarEstudiantes(
            repo, repo.estudiantesVisiblesPara(usuario), intent.getLongExtra(EXTRA_ESTUDIANTE_ID, -1L)
        )
        btnGuardar.isEnabled = estudiantes.isNotEmpty()
        spEstudiante.alSeleccionar { actualizar() }
        actualizar()
    }

    private fun actualizar() {
        mostrarRegistroDelDia()
        mostrarRegistros()
    }

    /** Si el día ya tiene registro, se muestra y se preselecciona para corregirlo. */
    private fun mostrarRegistroDelDia() {
        val e = estudiante
        val existente = e?.let { repo.dbHelper.buscarAsistencia(it.id, fecha) }
        val aviso = findViewById<TextView>(R.id.tvAvisoExistente)
        if (existente == null) {
            aviso.visibility = View.GONE
            btnGuardar.text = getString(R.string.guardar_asistencia)
            return
        }
        when {
            existente.presente -> rbPresente.isChecked = true
            existente.justificada -> rbAusenteJustificado.isChecked = true
            else -> rbAusenteNoJustificado.isChecked = true
        }
        aviso.text = "El $fecha ya está registrado como \"${describir(existente)}\". Al guardar se corregirá ese registro."
        aviso.visibility = View.VISIBLE
        btnGuardar.text = "Actualizar asistencia"
    }

    private fun guardar() {
        val e = estudiante ?: return toast("Seleccione un estudiante")
        val presente = rbPresente.isChecked
        val justificada = rbAusenteJustificado.isChecked
        if (!presente && !justificada && !rbAusenteNoJustificado.isChecked) {
            return toast("Seleccione la condición de asistencia")
        }
        manejar(repo.registrarAsistencia(e.id, fecha, presente, justificada)) { creada ->
            toast(if (creada) "Asistencia registrada" else "Asistencia del $fecha corregida")
            actualizar()
            // MODULO 5: recalcula alertas y ofrece avisar al representante
            NotificadorAlertas.trasRegistro(this, e.id)
        }
    }

    private fun mostrarRegistros() {
        val indicadores = findViewById<LinearLayout>(R.id.contenedorIndicadores)
        val contenedor = findViewById<LinearLayout>(R.id.contenedorRegistros)
        indicadores.removeAllViews()
        contenedor.removeAllViews()
        val e = estudiante ?: return agregarFilaPanel(contenedor, "Sin estudiante seleccionado", "")

        val historial = RegistroAcademico.filtrarHistorial(
            emptyList(), repo.dbHelper.listarAsistenciasPorEstudiante(e.id), emptyList(),
            RegistroAcademico.FiltroHistorial()
        )
        agregarIndicador(indicadores, "${historial.diasRegistrados}", "Días", colorDeRol(usuario.rolEnum))
        agregarIndicador(
            indicadores,
            historial.porcentajeAsistencia?.let { "${it.toInt()}%" } ?: "—",
            "Asistencia",
            R.color.riesgo_bajo
        )
        agregarIndicador(indicadores, "${historial.inasistenciasJustificadas}", "Justificadas", R.color.riesgo_medio)
        agregarIndicador(indicadores, "${historial.inasistenciasSinJustificar}", "Sin justificar", R.color.riesgo_alto)

        if (historial.asistencias.isEmpty()) {
            agregarFilaPanel(contenedor, "Sin registros", "Aún no se ha registrado la asistencia de este estudiante.")
            return
        }
        historial.asistencias.forEach { a ->
            val (etiqueta, color) = when {
                a.presente -> "PRESENTE" to R.color.riesgo_bajo
                a.justificada -> "JUSTIFICADA" to R.color.riesgo_medio
                else -> "SIN JUSTIFICAR" to R.color.riesgo_alto
            }
            agregarFilaPanel(contenedor, a.fecha, describir(a), etiqueta, color) { opciones(a) }
        }
    }

    private fun describir(a: Asistencia) = when {
        a.presente -> getString(R.string.presente)
        a.justificada -> getString(R.string.ausente_justificado)
        else -> getString(R.string.ausente_no_justificado)
    }

    private fun opciones(a: Asistencia) {
        val opciones = arrayOf(
            getString(R.string.presente),
            getString(R.string.ausente_justificado),
            getString(R.string.ausente_no_justificado),
            "Eliminar registro"
        )
        AlertDialog.Builder(this)
            .setTitle("Asistencia del ${a.fecha}")
            .setItems(opciones) { _, i ->
                when (i) {
                    0 -> corregir(a, presente = true, justificada = false)
                    1 -> corregir(a, presente = false, justificada = true)
                    2 -> corregir(a, presente = false, justificada = false)
                    else -> confirmar("Eliminar registro", "¿Eliminar la asistencia del ${a.fecha}?", "Eliminar") {
                        repo.dbHelper.eliminarAsistencia(a.id)
                        toast("Registro eliminado")
                        PanelAcademico(this).evaluar(a.estudianteId)
                        actualizar()
                    }
                }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun corregir(a: Asistencia, presente: Boolean, justificada: Boolean) {
        repo.dbHelper.actualizarAsistencia(a.id, presente, justificada)
        toast("Asistencia del ${a.fecha} actualizada")
        actualizar()
        NotificadorAlertas.trasRegistro(this, a.estudianteId)
    }
}
