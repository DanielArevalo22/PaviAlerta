package com.example.pavialerta

import androidx.annotation.ColorRes
import java.util.Locale

/**
 * MODULO 5 - Modelos y reglas del panel de visualización y notificaciones.
 *
 * Todo lo de este archivo es cálculo puro (sin base de datos), para poder
 * probarlo con pruebas unitarias. La proyección por materia la hace
 * [ProyeccionAcademica] (Módulo 3); aquí se agrupa, se clasifica el riesgo,
 * se proponen alertas y se redactan las recomendaciones de cada rol.
 */

enum class NivelRiesgo(val clave: String, val etiqueta: String, @param:ColorRes val color: Int, val orden: Int) {
    ALTO("alto", "Riesgo alto", R.color.riesgo_alto, 0),
    MEDIO("medio", "Riesgo medio", R.color.riesgo_medio, 1),
    BAJO("bajo", "Sin riesgo", R.color.riesgo_bajo, 2),
    SIN_DATOS("sin_datos", "Sin calificaciones", R.color.riesgo_sin_datos, 3);

    val enRiesgo: Boolean get() = this == ALTO || this == MEDIO

    companion object {
        fun desdeProyeccion(proyectado: Double?): NivelRiesgo = when {
            proyectado == null -> SIN_DATOS
            proyectado < ProyeccionAcademica.UMBRAL_RIESGO_ALTO -> ALTO
            proyectado < ProyeccionAcademica.UMBRAL_RIESGO_MEDIO -> MEDIO
            else -> BAJO
        }

        fun desdeClave(clave: String): NivelRiesgo = values().firstOrNull { it.clave == clave } ?: BAJO

        /** El nivel más grave de la lista (las materias sin notas no cuentan). */
        fun peor(niveles: Iterable<NivelRiesgo>): NivelRiesgo =
            niveles.filter { it != SIN_DATOS }.minByOrNull { it.orden } ?: SIN_DATOS
    }
}

data class PuntoTendencia(val parcial: Int, val promedio: Double)

/** Rendimiento de un estudiante en una materia: actual vs. proyectado. */
data class EstadoMateria(
    val materiaId: Long,
    val nombre: String,
    val docenteId: Long?,
    val docenteNombre: String,
    val promedioActual: Double,
    val proyectado: Double,
    val nivel: NivelRiesgo,
    val tendencia: List<PuntoTendencia>,
    /** Tipo de evaluación con el promedio más bajo (si hay más de un tipo). */
    val evaluacionMasBaja: String?,
    /** Parcial con el promedio más bajo (si hay más de un parcial). */
    val parcialMasBajo: Int?,
    val totalNotas: Int
)

/** Situación académica completa de un estudiante (base del panel y del reporte PDF). */
data class EstadoEstudiante(
    val estudiante: Registro,
    val curso: Curso?,
    val materias: List<EstadoMateria>,
    val inasistencias: Int,
    val inasistenciasJustificadas: Int,
    val tareas: List<Tarea>,
    val alertasActivas: List<Alerta> = emptyList(),
    val alertasNuevas: List<Alerta> = emptyList()
) {
    val promedioActual: Double? = materias.takeIf { it.isNotEmpty() }?.map { it.promedioActual }?.average()
    val proyectado: Double? = materias.takeIf { it.isNotEmpty() }?.map { it.proyectado }?.average()

    /** El estudiante está en el nivel de su peor materia. */
    val nivel: NivelRiesgo = NivelRiesgo.peor(materias.map { it.nivel })

    val materiasEnRiesgo: List<EstadoMateria> =
        materias.filter { it.nivel.enRiesgo }.sortedWith(compareBy({ it.nivel.orden }, { it.proyectado }))

    val inasistenciasSinJustificar: Int get() = inasistencias - inasistenciasJustificadas
    val tareasPendientes: Int get() = tareas.count { it.estado == DBHelper.ESTADO_TAREA_PENDIENTE }
    val tareasAtrasadas: Int get() = tareas.count { it.estado == DBHelper.ESTADO_TAREA_ATRASADA }
    val alertasSinLeer: Int get() = alertasActivas.count { !it.leida }
}

/** Alerta que las reglas consideran vigente (aún no guardada). */
data class AlertaPropuesta(
    val tipo: String,
    val materiaId: Long,
    val nivel: NivelRiesgo,
    val promedioProyectado: Double,
    val mensaje: String
)

object AnalisisAcademico {

    /** Inasistencias sin justificar a partir de las cuales se alerta (medio / alto). */
    const val INASISTENCIAS_MEDIO = 3
    const val INASISTENCIAS_ALTO = 5

    /** Tareas atrasadas a partir de las cuales se alerta (medio / alto). */
    const val TAREAS_ATRASADAS_MEDIO = 1
    const val TAREAS_ATRASADAS_ALTO = 3

    const val MATERIA_GENERAL = 0L

    // ---------- RENDIMIENTO POR MATERIA ----------

    fun analizarMaterias(calificaciones: List<Calificacion>, materias: Map<Long, Materia>): List<EstadoMateria> =
        calificaciones.groupBy { it.materiaId }.map { (materiaId, notas) ->
            val materia = materias[materiaId]
            val porParcial = notas.groupBy { it.parcial }
                .map { (parcial, n) -> PuntoTendencia(parcial, n.map { it.calificacion }.average()) }
                .sortedBy { it.parcial }
            val porTipo = notas.groupBy { it.tipoEvaluacion }.mapValues { (_, n) -> n.map { it.calificacion }.average() }
            val proyectado = ProyeccionAcademica.proyectarMateria(notas)
            EstadoMateria(
                materiaId = materiaId,
                nombre = materia?.nombre ?: "Materia no registrada",
                docenteId = materia?.docenteId,
                docenteNombre = materia?.docenteNombre.orEmpty(),
                promedioActual = notas.map { it.calificacion }.average(),
                proyectado = proyectado,
                nivel = NivelRiesgo.desdeProyeccion(proyectado),
                tendencia = porParcial,
                evaluacionMasBaja = porTipo.takeIf { it.size > 1 }?.minByOrNull { it.value }?.key,
                parcialMasBajo = porParcial.takeIf { it.size > 1 }?.minByOrNull { it.promedio }?.parcial,
                totalNotas = notas.size
            )
        }.sortedWith(compareBy({ it.nivel.orden }, { it.nombre }))

    // ---------- ALERTAS ----------

    /** Alertas que deberían estar activas según la situación actual del estudiante. */
    fun proponerAlertas(estado: EstadoEstudiante): List<AlertaPropuesta> {
        val nombre = estado.estudiante.nombreCompleto
        val alertas = mutableListOf<AlertaPropuesta>()

        estado.materias.filter { it.nivel.enRiesgo }.forEach { m ->
            alertas += AlertaPropuesta(
                tipo = Alerta.TIPO_RIESGO,
                materiaId = m.materiaId,
                nivel = m.nivel,
                promedioProyectado = m.proyectado,
                mensaje = "$nombre: ${m.nivel.etiqueta.lowercase()} en ${m.nombre}. " +
                    "Promedio proyectado ${nota(m.proyectado)} / ${nota(ProyeccionAcademica.ESCALA_NOTAS)} " +
                    "(actual ${nota(m.promedioActual)})."
            )
        }

        val faltas = estado.inasistenciasSinJustificar
        if (faltas >= INASISTENCIAS_MEDIO) {
            alertas += AlertaPropuesta(
                tipo = Alerta.TIPO_ASISTENCIA,
                materiaId = MATERIA_GENERAL,
                nivel = if (faltas >= INASISTENCIAS_ALTO) NivelRiesgo.ALTO else NivelRiesgo.MEDIO,
                promedioProyectado = estado.proyectado ?: 0.0,
                mensaje = "$nombre: $faltas inasistencias sin justificar."
            )
        }

        val atrasadas = estado.tareasAtrasadas
        if (atrasadas >= TAREAS_ATRASADAS_MEDIO) {
            alertas += AlertaPropuesta(
                tipo = Alerta.TIPO_TAREAS,
                materiaId = MATERIA_GENERAL,
                nivel = if (atrasadas >= TAREAS_ATRASADAS_ALTO) NivelRiesgo.ALTO else NivelRiesgo.MEDIO,
                promedioProyectado = estado.proyectado ?: 0.0,
                mensaje = "$nombre: $atrasadas tarea(s) atrasada(s)."
            )
        }
        return alertas
    }

    // ---------- RECOMENDACIONES ----------

    /** Estrategias de refuerzo para el docente (también las ve el personal administrativo). */
    fun recomendacionesDocente(estado: EstadoEstudiante): List<String> {
        val lista = mutableListOf<String>()
        estado.materiasEnRiesgo.forEach { m ->
            val foco = detalleFoco(m)
            lista += if (m.nivel == NivelRiesgo.ALTO) {
                "${m.nombre}: plan de refuerzo inmediato. Tutorías personalizadas, actividades de recuperación " +
                    "y retroalimentación individual$foco. Convoque al representante a una reunión."
            } else {
                "${m.nombre}: seguimiento cercano. Evaluaciones formativas cortas y revisión de dudas en clase$foco."
            }
        }
        if (estado.inasistenciasSinJustificar >= INASISTENCIAS_MEDIO) {
            lista += "Asistencia: ${estado.inasistenciasSinJustificar} faltas sin justificar. Coordine con el representante " +
                "y facilite el material de las clases perdidas."
        }
        if (estado.tareasAtrasadas > 0) {
            lista += "Tareas: ${estado.tareasAtrasadas} atrasada(s). Acuerde nuevas fechas de entrega y revise avances parciales."
        }
        if (lista.isEmpty()) {
            lista += if (estado.nivel == NivelRiesgo.SIN_DATOS) {
                "Aún no hay calificaciones registradas para proyectar el rendimiento."
            } else {
                "Rendimiento estable. Mantenga la retroalimentación y proponga actividades de profundización."
            }
        }
        return lista
    }

    /** Acompañamiento en casa para el representante. */
    fun recomendacionesRepresentante(estado: EstadoEstudiante): List<String> {
        val lista = mutableListOf<String>()
        estado.materiasEnRiesgo.forEach { m ->
            val docente = if (m.docenteNombre.isNotBlank()) " con ${m.docenteNombre}" else " con el docente"
            lista += if (m.nivel == NivelRiesgo.ALTO) {
                "${m.nombre}: establezca un horario diario de estudio (30 a 45 minutos), revise juntos los temas " +
                    "del último parcial y solicite una reunión$docente."
            } else {
                "${m.nombre}: el rendimiento puede bajar. Revise cuadernos y tareas cada semana y pregunte qué temas le cuestan."
            }
        }
        if (estado.inasistenciasSinJustificar >= INASISTENCIAS_MEDIO) {
            lista += "Asistencia: procure la asistencia puntual y justifique las faltas con el documento correspondiente."
        }
        if (estado.tareasAtrasadas > 0 || estado.tareasPendientes > 0) {
            lista += "Tareas: hay ${estado.tareasPendientes} pendiente(s) y ${estado.tareasAtrasadas} atrasada(s). " +
                "Ayúdele a organizar una agenda con las fechas de entrega."
        }
        if (lista.isEmpty()) {
            lista += if (estado.nivel == NivelRiesgo.SIN_DATOS) {
                "Aún no hay calificaciones registradas. Consulte de nuevo cuando el docente ingrese las notas."
            } else {
                "Buen desempeño. Mantenga el acompañamiento y reconozca su esfuerzo."
            }
        }
        return lista
    }

    fun recomendacionesPara(rol: Rol?, estado: EstadoEstudiante): List<String> =
        if (rol == Rol.REPRESENTANTE) recomendacionesRepresentante(estado) else recomendacionesDocente(estado)

    private fun detalleFoco(m: EstadoMateria): String {
        val partes = listOfNotNull(
            m.parcialMasBajo?.let { "parcial $it" },
            m.evaluacionMasBaja?.let { "evaluaciones tipo \"$it\"" }
        )
        return if (partes.isEmpty()) "" else ", con énfasis en " + partes.joinToString(" y ")
    }

    // ---------- GRÁFICO DE TENDENCIA DE UN GRUPO ----------

    /** Promedio del grupo por parcial para cada materia (se agrupa por nombre de materia). */
    fun tendenciaPorMateria(materias: List<EstadoMateria>): List<SerieTendencia> =
        materias.groupBy { it.nombre }.map { (nombre, lista) ->
            val puntos = lista.flatMap { it.tendencia }.groupBy { it.parcial }
                .map { (parcial, p) -> PuntoTendencia(parcial, p.map { it.promedio }.average()) }
                .sortedBy { it.parcial }
            SerieTendencia(nombre, puntos, lista.map { it.proyectado }.average())
        }.sortedBy { it.nombre }

    // ---------- CORREO ----------

    fun textoCorreo(estado: EstadoEstudiante, recomendaciones: List<String>, firma: String): String = buildString {
        val e = estado.estudiante
        appendLine("Estimado/a representante:")
        appendLine()
        appendLine("Le informamos la situación académica de ${e.nombreCompleto} (${estado.curso?.descripcion ?: "sin curso"}).")
        appendLine()
        appendLine("Nivel: ${estado.nivel.etiqueta}")
        estado.promedioActual?.let { appendLine("Promedio actual: ${nota(it)} / ${nota(ProyeccionAcademica.ESCALA_NOTAS)}") }
        estado.proyectado?.let { appendLine("Promedio proyectado: ${nota(it)}") }
        appendLine("Inasistencias sin justificar: ${estado.inasistenciasSinJustificar}")
        appendLine("Tareas atrasadas: ${estado.tareasAtrasadas}")
        if (estado.alertasActivas.isNotEmpty()) {
            appendLine()
            appendLine("Alertas activas:")
            estado.alertasActivas.forEach { appendLine("- ${it.mensaje}") }
        }
        appendLine()
        appendLine("Recomendaciones para el acompañamiento en casa:")
        recomendaciones.forEach { appendLine("- $it") }
        appendLine()
        appendLine("Atentamente,")
        append(firma)
    }

    fun nota(valor: Double): String = String.format(Locale.US, "%.2f", valor)
}

/** Serie del gráfico de tendencia: promedios por parcial y punto proyectado. */
data class SerieTendencia(val nombre: String, val puntos: List<PuntoTendencia>, val proyectado: Double?)
