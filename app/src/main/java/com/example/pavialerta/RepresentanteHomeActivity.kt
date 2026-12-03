package com.example.pavialerta

import android.os.Bundle
import android.view.View
import android.widget.GridLayout
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

/**
 * MODULO 1 - Vista de inicio del rol REPRESENTANTE: solo sus estudiantes vinculados.
 * MODULO 5 - Panel familiar apenas inicia sesión:
 *  - indicadores (representados, alertas activas, tareas por entregar),
 *  - una tarjeta por representado con nivel de riesgo, promedio, proyección, faltas y alertas
 *    (al tocarla se abre el seguimiento con recomendaciones y reporte PDF),
 *  - consejos para acompañar en casa,
 *  - notificación del sistema con las alertas nuevas.
 */
class RepresentanteHomeActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository
    private lateinit var usuario: Usuario

    private val pedirPermisoNotificaciones =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { concedido ->
            if (concedido) cargar()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usuario = Sesion.exigir(this, Permiso.VER_REPRESENTADOS) ?: return
        setContentView(R.layout.activity_representante_home)
        configurarBarra("PaviAlerta", R.color.rol_representante, conVolver = false)
        repo = AcademicoRepository(this)

        agregarSeccionCuenta(findViewById(R.id.contenedorCuenta), repo, usuario)
        NotificadorAlertas.solicitarPermisoSiFalta(this, pedirPermisoNotificaciones)
    }

    override fun onResume() {
        super.onResume()
        if (!::repo.isInitialized) return
        cargar()
    }

    private fun cargar() {
        val vinculos = repo.listarVinculos(representanteId = usuario.id)
        val panel = PanelAcademico(this)
        val estados = vinculos.mapNotNull { v -> panel.evaluar(v.estudianteId)?.let { v to it } }
            // Primero quienes más atención necesitan
            .sortedWith(compareBy({ it.second.nivel.orden }, { -it.second.alertasActivas.size }))

        mostrarEncabezadoInicio(
            usuario,
            "Representante · " + if (estados.size == 1) "1 representado" else "${estados.size} representados"
        )
        mostrarIndicadores(estados.map { it.second })
        mostrarRepresentados(estados)
        mostrarConsejos(estados.map { it.second })

        NotificadorAlertas.avisarNuevas(this, usuario, estados.map { it.second })
    }

    private fun mostrarIndicadores(estados: List<EstadoEstudiante>) {
        val grid = findViewById<GridLayout>(R.id.gridKpi)
        grid.removeAllViews()
        val alertas = estados.sumOf { it.alertasActivas.size }
        val nuevas = estados.sumOf { it.alertasSinLeer }
        val tareas = estados.sumOf { it.tareasPendientes + it.tareasAtrasadas }
        agregarKpi(grid, R.drawable.ic_estudiante, "${estados.size}", "Representados", R.color.rol_representante)
        agregarKpi(
            grid, R.drawable.ic_alerta, "$alertas", if (nuevas > 0) "Alertas ($nuevas nuevas)" else "Alertas activas",
            if (alertas > 0) R.color.riesgo_alto else R.color.riesgo_bajo
        )
        agregarKpi(grid, R.drawable.ic_tarea, "$tareas", "Tareas por entregar", if (tareas > 0) R.color.riesgo_medio else R.color.acento_morado)
    }

    private fun mostrarRepresentados(estados: List<Pair<VinculoRepresentante, EstadoEstudiante>>) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorRepresentados)
        contenedor.removeAllViews()
        findViewById<View>(R.id.cardSinRepresentados).visibility = if (estados.isEmpty()) View.VISIBLE else View.GONE
        estados.forEach { (vinculo, estado) ->
            agregarTarjetaRepresentado(contenedor, estado, vinculo.parentesco) {
                SeguimientoEstudianteActivity.abrir(this, estado.estudiante.id)
            }
        }
    }

    /** La recomendación principal de cada representado (la lista completa está en su seguimiento). */
    private fun mostrarConsejos(estados: List<EstadoEstudiante>) {
        val contenedor = findViewById<LinearLayout>(R.id.contenedorConsejos)
        contenedor.removeAllViews()
        val visible = if (estados.isEmpty()) View.GONE else View.VISIBLE
        findViewById<View>(R.id.tvTituloConsejos).visibility = visible
        findViewById<View>(R.id.cardConsejos).visibility = visible

        estados.forEach { e ->
            val consejo = AnalisisAcademico.recomendacionesRepresentante(e).first()
            agregarFilaPanel(
                contenedor,
                e.estudiante.nombres,
                consejo,
                if (e.nivel.enRiesgo) "PRIORIDAD" else "",
                e.nivel.color
            ) { SeguimientoEstudianteActivity.abrir(this, e.estudiante.id) }
        }
    }
}
