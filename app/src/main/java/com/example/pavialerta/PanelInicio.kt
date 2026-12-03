package com.example.pavialerta

import android.app.Activity
import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Piezas comunes de las pantallas de inicio de los tres roles:
 * encabezado con degradado del rol, indicadores con icono, accesos rápidos en
 * cuadrícula y tarjeta de representado. Cada rol solo cambia color y contenido.
 */

@DrawableRes
fun fondoEncabezadoDe(rol: Rol?): Int = when (rol) {
    Rol.DOCENTE -> R.drawable.fondo_encabezado_docente
    Rol.REPRESENTANTE -> R.drawable.fondo_encabezado_representante
    else -> R.drawable.fondo_encabezado_admin
}

fun iniciales(nombre: String): String =
    nombre.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

/** Rellena el encabezado incluido con include_encabezado_inicio. */
fun Activity.mostrarEncabezadoInicio(usuario: Usuario, subtitulo: String) {
    val nombre = usuario.nombre.ifBlank { usuario.rolEnum?.etiqueta ?: usuario.email }
    findViewById<View>(R.id.encabezadoInicio).setBackgroundResource(fondoEncabezadoDe(usuario.rolEnum))
    findViewById<TextView>(R.id.tvBienvenida).text = "Hola, ${nombre.substringBefore(' ')}"
    findViewById<TextView>(R.id.tvAvatar).text = iniciales(nombre)
    val fecha = SimpleDateFormat("EEEE, d 'de' MMMM 'de' yyyy", Locale("es", "EC")).format(Date())
    findViewById<TextView>(R.id.tvFecha).text = fecha.replaceFirstChar { it.uppercase() }
    findViewById<TextView>(R.id.tvSubtitulo).text = subtitulo
}

/** Indicador con icono en círculo de color, valor y etiqueta. */
fun Activity.agregarKpi(
    grid: GridLayout,
    @DrawableRes icono: Int,
    valor: String,
    etiqueta: String,
    @ColorRes color: Int,
    accion: (() -> Unit)? = null
) {
    val vista = LayoutInflater.from(this).inflate(R.layout.item_kpi, grid, false)
    val c = ContextCompat.getColor(this, color)
    vista.findViewById<ImageView>(R.id.ivKpiIcono).apply {
        setImageResource(icono)
        imageTintList = ColorStateList.valueOf(c)
    }
    ViewCompat.setBackgroundTintList(
        vista.findViewById(R.id.vKpiFondo), ColorStateList.valueOf(ColorUtils.setAlphaComponent(c, 0x26))
    )
    vista.findViewById<TextView>(R.id.tvKpiValor).text = valor
    vista.findViewById<TextView>(R.id.tvKpiEtiqueta).text = etiqueta
    if (accion != null) vista.setOnClickListener { accion() } else vista.isClickable = false
    grid.addView(vista, celdaGrid())
}

/** Acceso rápido: icono en cuadro redondeado de color y nombre debajo. */
fun Activity.agregarAcceso(grid: GridLayout, @DrawableRes icono: Int, titulo: String, @ColorRes color: Int, accion: () -> Unit) {
    val vista = LayoutInflater.from(this).inflate(R.layout.item_acceso, grid, false)
    val c = ContextCompat.getColor(this, color)
    vista.findViewById<ImageView>(R.id.ivAccesoIcono).apply {
        setImageResource(icono)
        imageTintList = ColorStateList.valueOf(c)
    }
    ViewCompat.setBackgroundTintList(
        vista.findViewById(R.id.vAccesoFondo), ColorStateList.valueOf(ColorUtils.setAlphaComponent(c, 0x22))
    )
    vista.findViewById<TextView>(R.id.tvAccesoTitulo).text = titulo
    vista.setOnClickListener { accion() }
    grid.addView(vista, celdaGrid())
}

/** Celda de GridLayout de ancho repartido entre las columnas. */
fun Activity.celdaGrid() = GridLayout.LayoutParams().apply {
    width = 0
    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
    val m = (4 * resources.displayMetrics.density).toInt()
    setMargins(m, m, m, m)
}

/**
 * Filas de "Requieren atención" (admin y docente): estudiantes en riesgo o con alertas,
 * del más urgente al menos. Devuelve cuántos requieren atención en total.
 */
fun Activity.mostrarRequierenAtencion(
    contenedor: LinearLayout,
    estados: List<EstadoEstudiante>,
    maximo: Int,
    textoVacio: String,
    alVerTodos: () -> Unit
): Int {
    contenedor.removeAllViews()
    val requieren = estados.filter { it.nivel.enRiesgo || it.alertasActivas.isNotEmpty() }
        .sortedWith(compareBy({ it.nivel.orden }, { -it.alertasActivas.size }, { it.proyectado ?: Double.MAX_VALUE }))

    if (requieren.isEmpty()) {
        agregarFilaPanel(contenedor, "Todo en orden", textoVacio, "✓", R.color.riesgo_bajo)
        return 0
    }
    requieren.take(maximo).forEach { e ->
        val motivo = buildList {
            e.materiasEnRiesgo.firstOrNull()?.let { add("${it.nombre} ${AnalisisAcademico.nota(it.proyectado)}") }
            if (e.inasistenciasSinJustificar >= AnalisisAcademico.INASISTENCIAS_MEDIO) add("${e.inasistenciasSinJustificar} faltas")
            if (e.tareasAtrasadas > 0) add("${e.tareasAtrasadas} tarea(s) atrasada(s)")
        }
        val nivel = if (e.nivel.enRiesgo) e.nivel else NivelRiesgo.MEDIO
        agregarFilaPanel(
            contenedor,
            e.estudiante.nombreCompleto,
            (listOf(e.curso?.codigo ?: "Sin curso") + motivo).joinToString(" · "),
            if (e.nivel.enRiesgo) e.nivel.etiqueta.uppercase() else "${e.alertasActivas.size} ALERTA(S)",
            nivel.color
        ) { SeguimientoEstudianteActivity.abrir(this, e.estudiante.id) }
    }
    if (requieren.size > maximo) {
        agregarFilaPanel(contenedor, "Ver los ${requieren.size} estudiantes", "Abrir el dashboard completo", "›", R.color.texto_secundario) {
            alVerTodos()
        }
    }
    return requieren.size
}

/** Tarjeta grande de un representado (vista del representante). */
fun Activity.agregarTarjetaRepresentado(
    contenedor: LinearLayout,
    estado: EstadoEstudiante,
    parentesco: String,
    accion: () -> Unit
) {
    val vista = LayoutInflater.from(this).inflate(R.layout.item_representado, contenedor, false)
    val colorNivel = ContextCompat.getColor(this, estado.nivel.color)
    val colorRol = ContextCompat.getColor(this, R.color.rol_representante)
    val acento = if (estado.nivel.enRiesgo) colorNivel else colorRol

    vista.findViewById<View>(R.id.vRepresentadoMarca).setBackgroundColor(acento)
    vista.findViewById<TextView>(R.id.tvRepresentadoAvatar).apply {
        text = iniciales(estado.estudiante.nombreCompleto)
        ViewCompat.setBackgroundTintList(this, ColorStateList.valueOf(acento))
    }
    vista.findViewById<TextView>(R.id.tvRepresentadoNombre).text = estado.estudiante.nombreCompleto
    vista.findViewById<TextView>(R.id.tvRepresentadoCurso).text =
        listOfNotNull(estado.curso?.descripcion ?: "Sin curso asignado", parentesco.ifBlank { null }).joinToString(" · ")
    vista.findViewById<TextView>(R.id.tvRepresentadoNivel).apply {
        text = estado.nivel.etiqueta.uppercase()
        ViewCompat.setBackgroundTintList(this, ColorStateList.valueOf(colorNivel))
    }
    vista.findViewById<TextView>(R.id.tvRepresentadoPromedio).text = estado.promedioActual?.let { AnalisisAcademico.nota(it) } ?: "—"
    vista.findViewById<TextView>(R.id.tvRepresentadoProyectado).apply {
        text = estado.proyectado?.let { AnalisisAcademico.nota(it) } ?: "—"
        setTextColor(if (estado.nivel == NivelRiesgo.SIN_DATOS) ContextCompat.getColor(context, R.color.texto_principal) else colorNivel)
    }
    vista.findViewById<TextView>(R.id.tvRepresentadoFaltas).text = estado.inasistenciasSinJustificar.toString()
    vista.findViewById<TextView>(R.id.tvRepresentadoTareas).text = (estado.tareasPendientes + estado.tareasAtrasadas).toString()
    vista.findViewById<TextView>(R.id.tvRepresentadoAlertas).apply {
        text = when {
            estado.alertasActivas.isEmpty() -> "✓ Sin alertas activas"
            estado.alertasSinLeer > 0 -> "⚠ ${estado.alertasActivas.size} alerta(s) activa(s) · ${estado.alertasSinLeer} nueva(s)"
            else -> "⚠ ${estado.alertasActivas.size} alerta(s) activa(s)"
        }
        setTextColor(
            ContextCompat.getColor(
                context,
                when {
                    estado.alertasActivas.isEmpty() -> R.color.riesgo_bajo
                    estado.alertasActivas.any { NivelRiesgo.desdeClave(it.nivel) == NivelRiesgo.ALTO } -> R.color.riesgo_alto
                    else -> R.color.riesgo_medio
                }
            )
        )
    }
    vista.findViewById<TextView>(R.id.tvRepresentadoVer).setTextColor(colorRol)
    vista.setOnClickListener { accion() }
    contenedor.addView(vista)
}
