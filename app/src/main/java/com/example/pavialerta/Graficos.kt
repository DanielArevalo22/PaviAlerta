package com.example.pavialerta

import android.graphics.Color
import android.graphics.DashPathEffect
import androidx.core.content.ContextCompat
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.Legend
import com.github.mikephil.charting.components.LegendEntry
import com.github.mikephil.charting.components.LimitLine
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.github.mikephil.charting.interfaces.datasets.ILineDataSet
import kotlin.math.roundToInt

/**
 * MODULO 5 - Gráficos del panel (MPAndroidChart).
 *  - Tendencia: promedio por parcial de cada materia y, en línea punteada, la proyección.
 *  - Riesgo por curso: barras apiladas con estudiantes en riesgo alto / medio / sin riesgo / sin notas.
 */
object Graficos {

    private val PALETA = listOf("#1E88E5", "#8E24AA", "#00897B", "#F4511E", "#6D4C41", "#3949AB", "#C0CA33", "#D81B60")
        .map { Color.parseColor(it) }

    private val formatoNota = object : ValueFormatter() {
        override fun getFormattedValue(value: Float) = AnalisisAcademico.nota(value.toDouble())
    }

    private val formatoEntero = object : ValueFormatter() {
        override fun getFormattedValue(value: Float) = if (value <= 0f) "" else value.roundToInt().toString()
    }

    fun mostrarTendencia(grafico: LineChart, series: List<SerieTendencia>) {
        val contexto = grafico.context
        grafico.clear()
        grafico.setNoDataText("Sin calificaciones registradas para graficar")
        grafico.setNoDataTextColor(ContextCompat.getColor(contexto, R.color.texto_secundario))
        val conPuntos = series.filter { it.puntos.isNotEmpty() }
        if (conPuntos.isEmpty()) return

        val conjuntos = mutableListOf<ILineDataSet>()
        val leyenda = mutableListOf<LegendEntry>()
        var maxX = 1f
        var minX = Float.MAX_VALUE

        conPuntos.forEachIndexed { i, serie ->
            val color = PALETA[i % PALETA.size]
            val entradas = serie.puntos.map { Entry(it.parcial.toFloat(), it.promedio.toFloat()) }
            conjuntos += LineDataSet(entradas, serie.nombre).apply {
                this.color = color
                setCircleColor(color)
                lineWidth = 2.5f
                circleRadius = 4f
                valueTextSize = 9f
                valueFormatter = formatoNota
            }
            val ultimo = entradas.last()
            minX = minOf(minX, entradas.first().x)
            maxX = maxOf(maxX, ultimo.x)
            serie.proyectado?.let { p ->
                val siguiente = ultimo.x + 1f
                maxX = maxOf(maxX, siguiente)
                conjuntos += LineDataSet(listOf(Entry(ultimo.x, ultimo.y), Entry(siguiente, p.toFloat())), "").apply {
                    this.color = color
                    setCircleColor(color)
                    lineWidth = 2f
                    circleRadius = 5f
                    setDrawCircleHole(true)
                    enableDashedLine(12f, 8f, 0f)
                    valueTextSize = 9f
                    valueFormatter = object : ValueFormatter() {
                        // Solo se rotula el punto proyectado, no el de partida
                        override fun getPointLabel(entry: Entry?) =
                            if (entry != null && entry.x == siguiente) AnalisisAcademico.nota(p) else ""
                    }
                    isHighlightEnabled = false
                }
            }
            leyenda += LegendEntry(serie.nombre, Legend.LegendForm.LINE, 14f, 2.5f, null, color)
        }
        leyenda += LegendEntry(
            "Proyección", Legend.LegendForm.LINE, 14f, 2f, DashPathEffect(floatArrayOf(8f, 6f), 0f), Color.GRAY
        )

        grafico.data = LineData(conjuntos)
        grafico.legend.apply {
            setCustom(leyenda)
            isWordWrapEnabled = true
        }
        grafico.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            granularity = 1f
            axisMinimum = minX - 0.3f
            axisMaximum = maxX + 0.3f
            setDrawGridLines(false)
            valueFormatter = object : ValueFormatter() {
                override fun getFormattedValue(value: Float) = "P${value.roundToInt()}"
            }
        }
        configurarEjeNotas(grafico)
        grafico.invalidate()
    }

    private fun configurarEjeNotas(grafico: LineChart) {
        val contexto = grafico.context
        grafico.description.isEnabled = false
        grafico.axisRight.isEnabled = false
        grafico.setScaleEnabled(false)
        grafico.isDragEnabled = false
        grafico.axisLeft.apply {
            axisMinimum = 0f
            axisMaximum = ProyeccionAcademica.ESCALA_NOTAS.toFloat()
            granularity = 1f
            removeAllLimitLines()
            addLimitLine(limite(ProyeccionAcademica.UMBRAL_RIESGO_ALTO, "Riesgo alto", ContextCompat.getColor(contexto, R.color.riesgo_alto)))
            addLimitLine(limite(ProyeccionAcademica.UMBRAL_RIESGO_MEDIO, "Riesgo medio", ContextCompat.getColor(contexto, R.color.riesgo_medio)))
            setDrawLimitLinesBehindData(true)
        }
    }

    private fun limite(valor: Double, texto: String, color: Int) = LimitLine(valor.toFloat(), texto).apply {
        lineColor = color
        textColor = color
        lineWidth = 1f
        textSize = 9f
        enableDashedLine(6f, 6f, 0f)
    }

    /** Estudiantes por nivel de riesgo en cada curso (ordenados por código; "Sin curso" al final). */
    fun agruparPorCurso(estados: List<EstadoEstudiante>): List<Pair<String, Map<NivelRiesgo, Int>>> =
        estados.groupBy { it.curso }
            .toList()
            .sortedBy { it.first?.codigo ?: "~" }
            .map { (curso, deCurso) -> (curso?.codigo ?: "Sin curso") to deCurso.groupingBy { it.nivel }.eachCount() }

    /** grupos: etiqueta del curso → estudiantes por nivel. */
    fun mostrarRiesgoPorCurso(grafico: BarChart, grupos: List<Pair<String, Map<NivelRiesgo, Int>>>) {
        val contexto = grafico.context
        grafico.clear()
        grafico.setNoDataText("No hay estudiantes para mostrar")
        grafico.setNoDataTextColor(ContextCompat.getColor(contexto, R.color.texto_secundario))
        if (grupos.isEmpty()) return

        val niveles = NivelRiesgo.values()
        val entradas = grupos.mapIndexed { i, (_, conteo) ->
            BarEntry(i.toFloat(), niveles.map { (conteo[it] ?: 0).toFloat() }.toFloatArray())
        }
        val conjunto = BarDataSet(entradas, "").apply {
            setColors(niveles.map { ContextCompat.getColor(contexto, it.color) })
            stackLabels = niveles.map { it.etiqueta }.toTypedArray()
            valueFormatter = formatoEntero
            valueTextColor = Color.WHITE
            valueTextSize = 10f
        }
        grafico.data = BarData(conjunto).apply { barWidth = 0.6f }
        grafico.setFitBars(true)
        grafico.setDrawValueAboveBar(false)
        grafico.description.isEnabled = false
        grafico.axisRight.isEnabled = false
        grafico.setScaleEnabled(false)
        grafico.isDragEnabled = false
        grafico.legend.isWordWrapEnabled = true
        grafico.xAxis.apply {
            position = XAxis.XAxisPosition.BOTTOM
            granularity = 1f
            labelCount = grupos.size
            setDrawGridLines(false)
            valueFormatter = IndexAxisValueFormatter(grupos.map { it.first })
        }
        grafico.axisLeft.apply {
            axisMinimum = 0f
            granularity = 1f
        }
        grafico.invalidate()
    }

    /** Dona con la cantidad de estudiantes en cada nivel de riesgo. */
    fun mostrarDistribucionRiesgo(grafico: PieChart, conteo: Map<NivelRiesgo, Int>) {
        val contexto = grafico.context
        grafico.clear()
        grafico.setNoDataText("No hay estudiantes registrados")
        grafico.setNoDataTextColor(ContextCompat.getColor(contexto, R.color.texto_secundario))
        val total = conteo.values.sum()
        if (total == 0) return

        val niveles = NivelRiesgo.values().filter { (conteo[it] ?: 0) > 0 }
        val conjunto = PieDataSet(niveles.map { PieEntry((conteo[it] ?: 0).toFloat(), it.etiqueta) }, "").apply {
            setColors(niveles.map { ContextCompat.getColor(contexto, it.color) })
            sliceSpace = 2f
            valueTextColor = Color.WHITE
            valueTextSize = 12f
            valueFormatter = formatoEntero
        }
        grafico.data = PieData(conjunto)
        grafico.description.isEnabled = false
        grafico.setUsePercentValues(false)
        grafico.setDrawEntryLabels(false)
        grafico.isRotationEnabled = false
        grafico.isDrawHoleEnabled = true
        grafico.holeRadius = 58f
        grafico.transparentCircleRadius = 63f
        grafico.centerText = "$total\nestudiantes"
        grafico.setCenterTextSize(15f)
        grafico.setCenterTextColor(ContextCompat.getColor(contexto, R.color.texto_principal))
        grafico.legend.apply {
            verticalAlignment = Legend.LegendVerticalAlignment.CENTER
            horizontalAlignment = Legend.LegendHorizontalAlignment.RIGHT
            orientation = Legend.LegendOrientation.VERTICAL
            setDrawInside(false)
            textSize = 12f
            form = Legend.LegendForm.CIRCLE
            yEntrySpace = 6f
        }
        grafico.animateY(700)
    }
}
