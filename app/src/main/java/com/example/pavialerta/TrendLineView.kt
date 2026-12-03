package com.example.pavialerta

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View

/**
 * Gráfico de línea simple (tendencia de calificaciones) dibujado a mano
 * sobre un Canvas, sin librerías externas.
 */
class TrendLineView(
    context: Context,
    calificaciones: List<Calificacion>,
    val proyectado: Double
) : View(context, null) {

    private val paintLine = Paint().apply {
        color = Color.parseColor("#6750A4")
        isAntiAlias = true
        strokeWidth = 4f
    }

    private val paintPoint = Paint().apply {
        color = Color.BLACK
        isAntiAlias = true
        strokeWidth = 6f
    }

    private val paintAxis = Paint().apply {
        color = Color.GRAY
        isAntiAlias = true
        strokeWidth = 2f
    }

    private val paintText = Paint().apply {
        color = Color.DKGRAY
        isAntiAlias = true
        textSize = 40f
    }

    private var points: MutableList<Pair<Int, Double>> = mutableListOf()
    private var proyeccion: Double = proyectado

    fun setData(calificaciones: List<Calificacion>, proyectado: Double) {
        this.proyeccion = proyectado
        this.points.clear()
        this.points.addAll(
            calificaciones
                .filter { it.parcial > 0 }
                .sortedBy { it.parcial }
                .map { it.parcial to it.calificacion }
                .toList()
        )
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val left = 50f
        val right = width - 20f
        val top = 50f
        val bottom = height - 30f
        val w = (right - left).toFloat()
        val h = (bottom - top).toFloat()

        if (w <= 0f || h <= 0f) {
            return
        }

        val minParcial = if (points.isEmpty()) 0 else points.first().first
        val maxParcial = if (points.isEmpty()) 1 else points.last().first
        val minNota = 0.0
        val maxNota = 5.0

        fun x(parcial: Int): Float {
            val rango = (maxParcial - minParcial).toFloat()
            val base = if (rango == 0f) 0f else ((parcial - minParcial) / rango).toFloat()
            return left + base * w
        }

        fun y(nota: Double): Float {
            val base = (nota - minNota) / (maxNota - minNota).toFloat()
            return (bottom - base * h).toFloat()
        }

        // Ejes
        canvas.drawLine(left, bottom, right, bottom, paintAxis)
        canvas.drawLine(left, top, left, bottom, paintAxis)

        if (points.size >= 2) {
            val path = android.graphics.Path()
            path.moveTo(x(points[0].first).toFloat(), y(points[0].second))
            points.drop(1).forEach { punto ->
                path.lineTo(x(punto.first).toFloat(), y(punto.second))
            }
            canvas.drawPath(path, paintLine)
        }

        points.forEach { punto ->
            canvas.drawCircle(x(punto.first).toFloat(), y(punto.second), 8f, paintPoint)
        }

        val proyectadoNormalizado = proyeccion.coerceIn(0.0, 5.0)
        val proyectadoX = x((if (points.isEmpty()) 0 else points.last().first) + 1).coerceIn(left, right)
        val proyectadoY = y(proyectadoNormalizado)
        canvas.drawCircle(proyectadoX, proyectadoY, 10f, paintPoint)
        canvas.drawText("Proyección: ${"%.2f".format(proyeccion)}", left, top - 12f, paintText)
    }
}
