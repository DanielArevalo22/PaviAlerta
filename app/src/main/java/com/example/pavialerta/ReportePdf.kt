package com.example.pavialerta

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.ContextCompat
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * MODULO 5 - Reporte PDF de seguimiento académico para reuniones con representantes.
 * Usa android.graphics.pdf.PdfDocument (incluido en Android, sin librerías externas).
 * Página A4 en puntos: 595 x 842.
 */
object ReportePdf {

    private const val ANCHO = 595
    private const val ALTO = 842
    private const val MARGEN = 40f
    private const val PIE = 40f

    fun generar(
        context: Context,
        salida: OutputStream,
        estado: EstadoEstudiante,
        representantes: List<Usuario>,
        generadoPor: Usuario
    ) {
        val documento = PdfDocument()
        try {
            Lienzo(context, documento).apply {
                encabezado(generadoPor)
                datosEstudiante(estado, representantes)
                resumen(estado)
                materias(estado)
                alertas(estado)
                tareas(estado)
                seccion("Recomendaciones para el docente")
                AnalisisAcademico.recomendacionesDocente(estado).forEach { vineta(it) }
                seccion("Recomendaciones para el acompañamiento en casa")
                AnalisisAcademico.recomendacionesRepresentante(estado).forEach { vineta(it) }
                acuerdosYFirmas()
                terminar()
            }
            documento.writeTo(salida)
        } finally {
            documento.close()
        }
    }

    private class Lienzo(private val context: Context, private val documento: PdfDocument) {

        private val anchoUtil = ANCHO - 2 * MARGEN
        private var pagina: PdfDocument.Page? = null
        private var numeroPagina = 0
        private var y = 0f
        private val canvas: Canvas get() = pagina!!.canvas

        private fun color(id: Int) = ContextCompat.getColor(context, id)

        private val pTitulo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 18f; typeface = Typeface.DEFAULT_BOLD; color = Color.WHITE
        }
        private val pSeccion = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 13f; typeface = Typeface.DEFAULT_BOLD; color = Color.parseColor("#3949AB")
        }
        private val pTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f; color = Color.parseColor("#1F1F1F") }
        private val pNegrita = Paint(pTexto).apply { typeface = Typeface.DEFAULT_BOLD }
        private val pSecundario = Paint(pTexto).apply { textSize = 9f; color = Color.parseColor("#5F6368") }
        private val pRelleno = Paint(Paint.ANTI_ALIAS_FLAG)
        private val pLinea = Paint().apply { color = Color.parseColor("#BDBDBD"); strokeWidth = 0.8f }

        init { nuevaPagina() }

        private fun nuevaPagina() {
            pagina?.let { pie(); documento.finishPage(it) }
            numeroPagina++
            pagina = documento.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, numeroPagina).create())
            y = MARGEN
        }

        private fun asegurar(alto: Float) {
            if (y + alto > ALTO - PIE - MARGEN / 2) nuevaPagina()
        }

        private fun pie() {
            canvas.drawLine(MARGEN, ALTO - PIE, ANCHO - MARGEN, ALTO - PIE, pLinea)
            canvas.drawText("Generado con PaviAlerta", MARGEN, ALTO - PIE + 14f, pSecundario)
            val texto = "Página $numeroPagina"
            canvas.drawText(texto, ANCHO - MARGEN - pSecundario.measureText(texto), ALTO - PIE + 14f, pSecundario)
        }

        fun terminar() {
            pagina?.let { pie(); documento.finishPage(it) }
            pagina = null
        }

        // ---------- BLOQUES BÁSICOS ----------

        fun seccion(titulo: String) {
            asegurar(40f)
            y += 14f
            canvas.drawText(titulo.uppercase(Locale.getDefault()), MARGEN, y + 12f, pSeccion)
            y += 18f
            canvas.drawLine(MARGEN, y, ANCHO - MARGEN, y, pLinea)
            y += 8f
        }

        /** Texto con salto de línea automático. */
        fun parrafo(texto: String, paint: Paint = pTexto, sangria: Float = 0f) {
            val alto = paint.textSize + 4f
            partirLineas(texto, paint, anchoUtil - sangria).forEach { linea ->
                asegurar(alto)
                canvas.drawText(linea, MARGEN + sangria, y + paint.textSize, paint)
                y += alto
            }
        }

        fun vineta(texto: String) {
            asegurar(pTexto.textSize + 4f)
            canvas.drawText("•", MARGEN + 4f, y + pTexto.textSize, pTexto)
            parrafo(texto, sangria = 16f)
            y += 2f
        }

        private fun dato(etiqueta: String, valor: String) {
            asegurar(16f)
            canvas.drawText(etiqueta, MARGEN, y + pNegrita.textSize, pNegrita)
            val inicio = MARGEN + 150f
            partirLineas(valor, pTexto, anchoUtil - 150f).forEachIndexed { i, linea ->
                if (i > 0) { y += 14.5f; asegurar(14.5f) }
                canvas.drawText(linea, inicio, y + pTexto.textSize, pTexto)
            }
            y += 15f
        }

        private fun partirLineas(texto: String, paint: Paint, ancho: Float): List<String> {
            val lineas = mutableListOf<String>()
            texto.split("\n").forEach { parrafo ->
                var actual = ""
                parrafo.split(" ").forEach { palabra ->
                    val prueba = if (actual.isEmpty()) palabra else "$actual $palabra"
                    if (paint.measureText(prueba) <= ancho) {
                        actual = prueba
                    } else {
                        if (actual.isNotEmpty()) lineas += actual
                        actual = palabra
                    }
                }
                lineas += actual
            }
            return lineas
        }

        // ---------- SECCIONES DEL REPORTE ----------

        fun encabezado(generadoPor: Usuario) {
            pRelleno.color = color(R.color.rol_administrador)
            canvas.drawRect(0f, 0f, ANCHO.toFloat(), 78f, pRelleno)
            canvas.drawText("PaviAlerta · Reporte de seguimiento académico", MARGEN, 36f, pTitulo)
            val fecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
            val sub = Paint(pSecundario).apply { color = Color.WHITE; textSize = 10f }
            canvas.drawText("Generado el $fecha por ${generadoPor.nombreVisible} (${generadoPor.rolEnum?.etiqueta ?: ""})", MARGEN, 58f, sub)
            y = 92f
        }

        fun datosEstudiante(estado: EstadoEstudiante, representantes: List<Usuario>) {
            val e = estado.estudiante
            seccion("Datos del estudiante")
            dato("Estudiante:", e.nombreCompleto)
            dato("Cédula:", e.cedula)
            dato("Curso:", estado.curso?.toString() ?: "Sin curso asignado")
            dato(
                "Representante(s):",
                if (representantes.isEmpty()) "Sin representantes vinculados"
                else representantes.joinToString("; ") { "${it.nombreVisible} <${it.email}>" }
            )
        }

        fun resumen(estado: EstadoEstudiante) {
            seccion("Resumen")
            val escala = AnalisisAcademico.nota(ProyeccionAcademica.ESCALA_NOTAS)
            dato("Nivel de riesgo:", estado.nivel.etiqueta)
            dato("Promedio actual:", estado.promedioActual?.let { "${AnalisisAcademico.nota(it)} / $escala" } ?: "Sin calificaciones")
            dato("Promedio proyectado:", estado.proyectado?.let { "${AnalisisAcademico.nota(it)} / $escala" } ?: "Sin calificaciones")
            dato("Inasistencias:", "${estado.inasistencias} (${estado.inasistenciasJustificadas} justificadas)")
            dato("Tareas:", "${estado.tareasPendientes} pendiente(s), ${estado.tareasAtrasadas} atrasada(s)")
            dato("Alertas activas:", estado.alertasActivas.size.toString())
        }

        fun materias(estado: EstadoEstudiante) {
            seccion("Rendimiento por materia: actual vs. proyectado")
            if (estado.materias.isEmpty()) {
                parrafo("No hay calificaciones registradas.", pSecundario)
                return
            }
            val columnas = listOf("Materia" to 150f, "Docente" to 135f, "Actual" to 55f, "Proyectado" to 70f, "Nivel" to 105f)
            fila(columnas.map { it.first }, columnas.map { it.second }, pNegrita, Color.parseColor("#E8EAF6"))
            estado.materias.forEach { m ->
                fila(
                    listOf(
                        m.nombre, m.docenteNombre.ifBlank { "—" }, AnalisisAcademico.nota(m.promedioActual),
                        AnalisisAcademico.nota(m.proyectado), m.nivel.etiqueta
                    ),
                    columnas.map { it.second }, pTexto, null, colorUltima = color(m.nivel.color)
                )
            }
            y += 10f
            barras(estado.materias)
        }

        private fun fila(textos: List<String>, anchos: List<Float>, paint: Paint, fondo: Int?, colorUltima: Int? = null) {
            val alto = 18f
            asegurar(alto)
            if (fondo != null) {
                pRelleno.color = fondo
                canvas.drawRect(MARGEN, y, ANCHO - MARGEN, y + alto, pRelleno)
            }
            var x = MARGEN + 4f
            textos.forEachIndexed { i, texto ->
                val p = if (i == textos.lastIndex && colorUltima != null) Paint(pNegrita).apply { color = colorUltima } else paint
                canvas.drawText(recortar(texto, p, anchos[i] - 6f), x, y + 12.5f, p)
                x += anchos[i]
            }
            y += alto
            canvas.drawLine(MARGEN, y, ANCHO - MARGEN, y, pLinea)
        }

        private fun recortar(texto: String, paint: Paint, ancho: Float): String {
            if (paint.measureText(texto) <= ancho) return texto
            var t = texto
            while (t.isNotEmpty() && paint.measureText("$t…") > ancho) t = t.dropLast(1)
            return "$t…"
        }

        /** Barras horizontales: gris = actual, color del nivel = proyectado. */
        private fun barras(materias: List<EstadoMateria>) {
            val etiqueta = 130f
            val largo = anchoUtil - etiqueta - 40f
            val escala = ProyeccionAcademica.ESCALA_NOTAS
            materias.forEach { m ->
                asegurar(30f)
                canvas.drawText(recortar(m.nombre, pTexto, etiqueta - 8f), MARGEN, y + 10f, pTexto)
                pRelleno.color = Color.parseColor("#90A4AE")
                canvas.drawRect(MARGEN + etiqueta, y + 1f, MARGEN + etiqueta + (largo * m.promedioActual / escala).toFloat(), y + 11f, pRelleno)
                canvas.drawText(AnalisisAcademico.nota(m.promedioActual), MARGEN + etiqueta + largo + 6f, y + 10f, pSecundario)
                pRelleno.color = color(m.nivel.color)
                canvas.drawRect(MARGEN + etiqueta, y + 13f, MARGEN + etiqueta + (largo * m.proyectado / escala).toFloat(), y + 23f, pRelleno)
                canvas.drawText(AnalisisAcademico.nota(m.proyectado), MARGEN + etiqueta + largo + 6f, y + 22f, pSecundario)
                y += 30f
            }
            parrafo("Barra gris: promedio actual. Barra de color: promedio proyectado (verde sin riesgo, naranja riesgo medio, rojo riesgo alto).", pSecundario)
        }

        fun alertas(estado: EstadoEstudiante) {
            seccion("Alertas activas")
            if (estado.alertasActivas.isEmpty()) {
                parrafo("No hay alertas activas.", pSecundario)
            } else {
                estado.alertasActivas.forEach { vineta("[${NivelRiesgo.desdeClave(it.nivel).etiqueta}] ${it.mensaje} (${it.fecha})") }
            }
        }

        fun tareas(estado: EstadoEstudiante) {
            seccion("Tareas pendientes y atrasadas")
            val abiertas = estado.tareas.filter { it.estado != DBHelper.ESTADO_TAREA_ENTREGADA }
            if (abiertas.isEmpty()) {
                parrafo("No hay tareas pendientes ni atrasadas.", pSecundario)
            } else {
                abiertas.forEach { vineta("${it.descripcion} — ${it.estado}, entrega: ${it.fechaEntrega}") }
            }
        }

        fun acuerdosYFirmas() {
            seccion("Acuerdos de la reunión")
            repeat(4) {
                asegurar(24f)
                y += 22f
                canvas.drawLine(MARGEN, y, ANCHO - MARGEN, y, pLinea)
            }
            asegurar(80f)
            y += 60f
            val mitad = anchoUtil / 2
            canvas.drawLine(MARGEN, y, MARGEN + mitad - 30f, y, pLinea)
            canvas.drawLine(MARGEN + mitad + 30f, y, ANCHO - MARGEN, y, pLinea)
            canvas.drawText("Firma del docente", MARGEN, y + 14f, pSecundario)
            canvas.drawText("Firma del representante", MARGEN + mitad + 30f, y + 14f, pSecundario)
            y += 24f
        }
    }
}
