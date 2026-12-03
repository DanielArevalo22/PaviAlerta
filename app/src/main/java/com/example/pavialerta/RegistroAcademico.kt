package com.example.pavialerta

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * MODULO 2 - Reglas del registro de calificaciones, asistencia y tareas (sin Android,
 * para poder probarlas con pruebas unitarias).
 *  - Fechas en formato dd/MM/yyyy (el que ya usa la base de datos).
 *  - Validación de notas, parciales y tipos de evaluación.
 *  - Estado efectivo de una tarea: una "pendiente" cuya fecha de entrega ya pasó es "atrasada".
 *  - Filtro del historial por periodo (rango de fechas) y por parcial.
 */
object RegistroAcademico {

    const val FORMATO_FECHA = "dd/MM/yyyy"
    const val NOTA_MINIMA = 0.0
    val NOTA_MAXIMA: Double = ProyeccionAcademica.ESCALA_NOTAS

    /** Dos quimestres de tres parciales cada uno. */
    const val MAX_PARCIAL = 6
    val PARCIALES: List<Int> = (1..MAX_PARCIAL).toList()

    val TIPOS_EVALUACION = listOf("Parcial", "Quiz", "Tarea", "Lección", "Laboratorio", "Proyecto", "Examen")

    val ESTADOS_TAREA = listOf(
        DBHelper.ESTADO_TAREA_PENDIENTE,
        DBHelper.ESTADO_TAREA_ENTREGADA,
        DBHelper.ESTADO_TAREA_ATRASADA
    )

    // ---------- FECHAS ----------

    private fun formato() = SimpleDateFormat(FORMATO_FECHA, Locale.US).apply { isLenient = false }

    /** Interpreta dd/MM/yyyy de forma estricta (31/02/2026 o "01/12/2026x" no son válidas). */
    fun parsearFecha(texto: String): Date? {
        val limpio = texto.trim()
        if (limpio.isEmpty()) return null
        val posicion = ParsePosition(0)
        val fecha = formato().parse(limpio, posicion) ?: return null
        return if (posicion.index == limpio.length) fecha else null
    }

    fun formatearFecha(fecha: Date): String = formato().format(fecha)

    fun formatearFecha(dia: Int, mes: Int, anio: Int): String =
        String.format(Locale.US, "%02d/%02d/%04d", dia, mes, anio)

    fun hoy(): String = formatearFecha(Date())

    /** Día como entero yyyyMMdd, para comparar fechas sin horas. Null si la fecha no es válida. */
    fun claveDia(texto: String): Int? = parsearFecha(texto)?.let { claveDia(it) }

    fun claveDia(fecha: Date): Int {
        val c = Calendar.getInstance().apply { time = fecha }
        return c.get(Calendar.YEAR) * 10000 + (c.get(Calendar.MONTH) + 1) * 100 + c.get(Calendar.DAY_OF_MONTH)
    }

    /** Fecha desplazada [dias] días (negativo = hacia atrás) desde [desde]. */
    fun sumarDias(desde: Date, dias: Int): Date =
        Calendar.getInstance().apply { time = desde; add(Calendar.DAY_OF_MONTH, dias) }.time

    fun inicioDeMes(fecha: Date): Date =
        Calendar.getInstance().apply { time = fecha; set(Calendar.DAY_OF_MONTH, 1) }.time

    // ---------- VALIDACIONES ----------

    fun validarNota(texto: String): Resultado<Double> {
        val nota = texto.trim().replace(',', '.').toDoubleOrNull()
            ?: return Resultado.Error("Ingrese la calificación (por ejemplo 4.25)")
        if (nota < NOTA_MINIMA || nota > NOTA_MAXIMA) {
            return Resultado.Error("La calificación debe estar entre ${NOTA_MINIMA.toInt()} y ${NOTA_MAXIMA.toInt()}")
        }
        return Resultado.Exito(nota)
    }

    /** Fecha obligatoria, válida y que no esté en el futuro (calificaciones y asistencia). */
    fun validarFechaPasada(texto: String, hoy: Date = Date()): Resultado<String> {
        val clave = claveDia(texto) ?: return Resultado.Error("Seleccione una fecha válida (dd/mm/aaaa)")
        if (clave > claveDia(hoy)) return Resultado.Error("La fecha no puede ser posterior a hoy")
        return Resultado.Exito(texto.trim())
    }

    fun validarCalificacion(
        materiaId: Long?,
        parcial: Int?,
        tipoEvaluacion: String,
        notaTexto: String,
        fecha: String,
        hoy: Date = Date()
    ): Resultado<Double> {
        if (materiaId == null || materiaId <= 0) return Resultado.Error("Seleccione la materia")
        if (parcial == null || parcial !in PARCIALES) return Resultado.Error("Seleccione el parcial (1 a $MAX_PARCIAL)")
        if (tipoEvaluacion !in TIPOS_EVALUACION) return Resultado.Error("Seleccione el tipo de evaluación")
        (validarFechaPasada(fecha, hoy) as? Resultado.Error)?.let { return it }
        return validarNota(notaTexto)
    }

    /**
     * Tarea: materia, descripción y fecha de entrega válida. Solo una tarea entregada
     * puede llevar calificación. Devuelve la calificación (o null) si todo es correcto.
     */
    fun validarTarea(
        materiaId: Long?,
        descripcion: String,
        estado: String,
        fechaEntrega: String,
        notaTexto: String
    ): Resultado<Double?> {
        if (materiaId == null || materiaId <= 0) return Resultado.Error("Seleccione la materia")
        if (descripcion.isBlank()) return Resultado.Error("Describa la tarea")
        if (estado !in ESTADOS_TAREA) return Resultado.Error("Seleccione un estado válido")
        if (claveDia(fechaEntrega) == null) return Resultado.Error("Seleccione la fecha de entrega")
        if (notaTexto.isBlank()) return Resultado.Exito(null)
        if (estado != DBHelper.ESTADO_TAREA_ENTREGADA) {
            return Resultado.Error("Solo se califica una tarea entregada")
        }
        return validarNota(notaTexto)
    }

    // ---------- TAREAS ----------

    /** Una tarea pendiente cuya fecha de entrega ya pasó está atrasada. */
    fun estadoEfectivo(tarea: Tarea, hoy: Date = Date()): String {
        if (tarea.estado != DBHelper.ESTADO_TAREA_PENDIENTE) return tarea.estado
        val entrega = claveDia(tarea.fechaEntrega) ?: return tarea.estado
        return if (entrega < claveDia(hoy)) DBHelper.ESTADO_TAREA_ATRASADA else tarea.estado
    }

    /** Tareas pendientes vencidas que deben pasar a "atrasada". */
    fun tareasVencidas(tareas: List<Tarea>, hoy: Date = Date()): List<Tarea> =
        tareas.filter { it.estado == DBHelper.ESTADO_TAREA_PENDIENTE && estadoEfectivo(it, hoy) == DBHelper.ESTADO_TAREA_ATRASADA }

    fun etiquetaEstado(estado: String): String = estado.replaceFirstChar { it.uppercase() }

    // ---------- HISTORIAL POR PERIODO ----------

    /** Opciones de periodo del historial. */
    enum class Periodo(val etiqueta: String) {
        TODO("Todo el año lectivo"),
        ESTE_MES("Este mes"),
        ULTIMOS_30("Últimos 30 días"),
        ULTIMOS_90("Últimos 90 días"),
        PERSONALIZADO("Rango de fechas…")
    }

    /** Rango [desde, hasta] (yyyyMMdd, inclusivo) de un periodo predefinido; null = sin límite. */
    fun rangoDe(periodo: Periodo, hoy: Date = Date()): Pair<Int?, Int?> = when (periodo) {
        Periodo.TODO, Periodo.PERSONALIZADO -> null to null
        Periodo.ESTE_MES -> claveDia(inicioDeMes(hoy)) to claveDia(hoy)
        Periodo.ULTIMOS_30 -> claveDia(sumarDias(hoy, -29)) to claveDia(hoy)
        Periodo.ULTIMOS_90 -> claveDia(sumarDias(hoy, -89)) to claveDia(hoy)
    }

    data class FiltroHistorial(
        val desde: Int? = null,
        val hasta: Int? = null,
        /** Solo afecta a las calificaciones (asistencia y tareas no tienen parcial). */
        val parcial: Int? = null,
        /** Materias visibles (docente: las suyas); null = todas. No afecta a la asistencia. */
        val materias: Set<Long>? = null
    ) {
        val tieneRango: Boolean get() = desde != null || hasta != null

        fun incluyeFecha(fecha: String): Boolean {
            if (!tieneRango) return true
            // Un registro con fecha ilegible no se puede ubicar en un rango
            val clave = claveDia(fecha) ?: return false
            return (desde == null || clave >= desde) && (hasta == null || clave <= hasta)
        }

        fun incluyeMateria(materiaId: Long): Boolean = materias == null || materiaId in materias
    }

    data class Historial(
        val calificaciones: List<Calificacion>,
        val asistencias: List<Asistencia>,
        val tareas: List<Tarea>
    ) {
        val promedio: Double? get() = calificaciones.takeIf { it.isNotEmpty() }?.map { it.calificacion }?.average()
        val diasRegistrados: Int get() = asistencias.size
        val asistenciasPresente: Int get() = asistencias.count { it.presente }
        val inasistencias: Int get() = asistencias.count { !it.presente }
        val inasistenciasJustificadas: Int get() = asistencias.count { !it.presente && it.justificada }
        val inasistenciasSinJustificar: Int get() = inasistencias - inasistenciasJustificadas

        /** Porcentaje de asistencia (0-100) o null si no hay días registrados. */
        val porcentajeAsistencia: Double? get() =
            if (asistencias.isEmpty()) null else asistenciasPresente * 100.0 / asistencias.size

        fun tareasCon(estado: String): Int = tareas.count { it.estado == estado }
        val estaVacio: Boolean get() = calificaciones.isEmpty() && asistencias.isEmpty() && tareas.isEmpty()
    }

    /**
     * Historial de un estudiante dentro del periodo. Las tareas se ubican por su fecha de
     * entrega y se devuelven con su estado efectivo (pendiente vencida = atrasada).
     */
    fun filtrarHistorial(
        calificaciones: List<Calificacion>,
        asistencias: List<Asistencia>,
        tareas: List<Tarea>,
        filtro: FiltroHistorial,
        hoy: Date = Date()
    ): Historial = Historial(
        calificaciones = calificaciones
            .filter { filtro.incluyeMateria(it.materiaId) && filtro.incluyeFecha(it.fecha) }
            .filter { filtro.parcial == null || it.parcial == filtro.parcial }
            .sortedWith(compareBy({ it.parcial }, { claveDia(it.fecha) ?: 0 })),
        asistencias = asistencias
            .filter { filtro.incluyeFecha(it.fecha) }
            .sortedByDescending { claveDia(it.fecha) ?: 0 },
        tareas = tareas
            .filter { filtro.incluyeMateria(it.materiaId) && filtro.incluyeFecha(it.fechaEntrega) }
            .map { it.copy(estado = estadoEfectivo(it, hoy)) }
            .sortedByDescending { claveDia(it.fechaEntrega) ?: 0 }
    )

    /** Texto legible del rango aplicado. */
    fun describirRango(desde: Int?, hasta: Int?): String {
        fun texto(clave: Int) = String.format(Locale.US, "%02d/%02d/%04d", clave % 100, clave / 100 % 100, clave / 10000)
        return when {
            desde == null && hasta == null -> "Todo el año lectivo"
            desde == null -> "Hasta ${texto(hasta!!)}"
            hasta == null -> "Desde ${texto(desde)}"
            else -> "Del ${texto(desde)} al ${texto(hasta)}"
        }
    }
}
