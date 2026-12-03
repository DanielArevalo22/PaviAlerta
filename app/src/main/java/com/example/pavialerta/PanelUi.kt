package com.example.pavialerta

import android.app.Activity
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat

/**
 * MODULO 5 - Piezas de interfaz del panel: indicadores numéricos y filas de lista.
 */

/** Tarjeta con un número grande y su etiqueta; se reparten el ancho por igual. */
fun Activity.agregarIndicador(contenedor: LinearLayout, valor: String, etiqueta: String, @ColorRes color: Int) {
    val tarjeta = LayoutInflater.from(this).inflate(R.layout.item_estadistica, contenedor, false)
    tarjeta.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
        val margen = (4 * resources.displayMetrics.density).toInt()
        setMargins(margen, margen, margen, margen)
    }
    tarjeta.findViewById<TextView>(R.id.tvEstadisticaValor).apply {
        text = valor
        setTextColor(ContextCompat.getColor(context, color))
    }
    tarjeta.findViewById<TextView>(R.id.tvEstadisticaEtiqueta).text = etiqueta
    contenedor.addView(tarjeta)
}

/** Fila de título, subtítulo y etiqueta de color (misma apariencia que las listas de gestión). */
fun Activity.agregarFilaPanel(
    contenedor: LinearLayout,
    titulo: String,
    subtitulo: String,
    etiqueta: String = "",
    @ColorRes color: Int = R.color.texto_secundario,
    accion: (() -> Unit)? = null
) {
    val fila = LayoutInflater.from(this).inflate(R.layout.item_lista_dos_lineas, contenedor, false)
    fila.findViewById<TextView>(R.id.tvItemTitulo).text = titulo
    fila.findViewById<TextView>(R.id.tvItemSubtitulo).apply {
        text = subtitulo
        visibility = if (subtitulo.isBlank()) View.GONE else View.VISIBLE
    }
    fila.findViewById<TextView>(R.id.tvItemEtiqueta).apply {
        text = etiqueta
        visibility = if (etiqueta.isBlank()) View.GONE else View.VISIBLE
        setTextColor(ContextCompat.getColor(context, color))
    }
    if (accion != null) fila.setOnClickListener { accion() } else fila.isClickable = false
    contenedor.addView(fila)
}
