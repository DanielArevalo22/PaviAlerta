package com.example.pavialerta

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.util.Locale

/**
 * MODULO 1 - Vista de inicio del rol REPRESENTANTE.
 * Solo muestra los estudiantes vinculados a su cuenta, con un resumen académico.
 * (El panel detallado con alertas y recomendaciones corresponde al Módulo 5.)
 */
class RepresentanteHomeActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository
    private lateinit var usuario: Usuario

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usuario = Sesion.exigir(this, Permiso.VER_REPRESENTADOS) ?: return
        setContentView(R.layout.activity_representante_home)
        configurarBarra("PaviAlerta · Representante", R.color.rol_representante, conVolver = false)
        repo = AcademicoRepository(this)

        findViewById<TextView>(R.id.tvBienvenida).text = "Hola, ${usuario.nombreVisible}"
        agregarSeccionCuenta(findViewById(R.id.contenedorCuenta), repo, usuario)
    }

    override fun onResume() {
        super.onResume()
        if (!::repo.isInitialized) return
        cargarRepresentados()
    }

    private fun cargarRepresentados() {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorRepresentados)
        contenedor.removeAllViews()
        val vinculos = repo.listarVinculos(representanteId = usuario.id)
        findViewById<TextView>(R.id.tvSinRepresentados).visibility =
            if (vinculos.isEmpty()) View.VISIBLE else View.GONE

        vinculos.forEach { vinculo ->
            val resumen = repo.resumenEstudiante(vinculo.estudianteId) ?: return@forEach
            val curso = resumen.curso?.descripcion ?: "Sin curso asignado"
            val promedio = resumen.promedioActual?.let { formato(it) } ?: "sin notas"
            val atencion = requiereAtencion(resumen)
            agregarOpcion(
                contenedor,
                (if (atencion) "⚠ " else "") + resumen.estudiante.nombreCompleto,
                "$curso · ${vinculo.parentesco}\nPromedio: $promedio · Inasistencias: ${resumen.inasistencias} · " +
                    "Tareas pendientes: ${resumen.tareasPendientes + resumen.tareasAtrasadas}",
                if (atencion) R.color.estado_inactivo else R.color.rol_representante
            ) { mostrarDetalle(resumen, vinculo.parentesco) }
        }
    }

    private fun requiereAtencion(r: ResumenEstudiante): Boolean =
        r.alertasActivas > 0 || r.tareasAtrasadas > 0 ||
            (r.promedioActual != null && r.promedioActual < ProyeccionAcademica.UMBRAL_RIESGO_MEDIO)

    private fun mostrarDetalle(r: ResumenEstudiante, parentesco: String) {
        val e = r.estudiante
        val materias = if (r.materias.isEmpty()) "  (sin materias registradas)"
        else r.materias.joinToString("\n") { "  • ${it.nombre}" + if (it.docenteNombre.isNotBlank()) " — ${it.docenteNombre}" else "" }

        val texto = buildString {
            appendLine("Cédula: ${e.cedula}")
            appendLine("Parentesco: $parentesco")
            appendLine("Curso: ${r.curso?.descripcion ?: "Sin curso asignado"}")
            appendLine()
            appendLine("Promedio actual: ${r.promedioActual?.let { formato(it) + " / " + formato(ProyeccionAcademica.ESCALA_NOTAS) } ?: "sin calificaciones"}")
            appendLine("Calificaciones registradas: ${r.totalCalificaciones}")
            appendLine("Inasistencias: ${r.inasistencias} (${r.inasistenciasJustificadas} justificadas)")
            appendLine("Tareas pendientes: ${r.tareasPendientes}")
            appendLine("Tareas atrasadas: ${r.tareasAtrasadas}")
            appendLine("Alertas activas: ${r.alertasActivas}")
            appendLine()
            appendLine("Materias:")
            append(materias)
        }
        AlertDialog.Builder(this)
            .setTitle(e.nombreCompleto)
            .setMessage(texto)
            .setPositiveButton("Cerrar", null)
            .show()
    }

    private fun formato(valor: Double) = String.format(Locale.getDefault(), "%.2f", valor)
}
