package com.example.pavialerta

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import com.example.pavialerta.DBHelper.Companion.COL_ALERTA_ESTUDIANTE_ID
import com.example.pavialerta.DBHelper.Companion.COL_ALERTA_FECHA
import com.example.pavialerta.DBHelper.Companion.COL_ALERTA_ID
import com.example.pavialerta.DBHelper.Companion.COL_ALERTA_LEIDA
import com.example.pavialerta.DBHelper.Companion.COL_ALERTA_MATERIA_ID
import com.example.pavialerta.DBHelper.Companion.COL_ALERTA_MENSAJE
import com.example.pavialerta.DBHelper.Companion.COL_ALERTA_NIVEL
import com.example.pavialerta.DBHelper.Companion.COL_ALERTA_PROMEDIO_PROYECTADO
import com.example.pavialerta.DBHelper.Companion.COL_ALERTA_RESUELTA
import com.example.pavialerta.DBHelper.Companion.COL_ALERTA_TIPO
import com.example.pavialerta.DBHelper.Companion.TABLE_ALERTAS
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * MODULO 5 - Servicio del panel de visualización.
 *
 * Reúne calificaciones, asistencia y tareas de un estudiante, calcula su
 * situación ([EstadoEstudiante]) y mantiene sincronizada la tabla de alertas:
 *  - crea una alerta cuando aparece una situación de riesgo,
 *  - no la duplica mientras la situación siga igual (aunque ya se haya leído),
 *  - crea una nueva si el nivel cambia (p. ej. de medio a alto),
 *  - la marca como resuelta cuando la situación se supera.
 */
class PanelAcademico(context: Context, nombreBd: String? = DBHelper.DB_NAME) {

    val repo = AcademicoRepository(context, nombreBd)
    private val dbHelper = repo.dbHelper
    private val db get() = dbHelper.writableDatabase

    /** Materias por id (con docente), leídas una sola vez por instancia. */
    private val materias: Map<Long, Materia> by lazy { repo.listarMaterias().associateBy { it.id } }

    // ---------- EVALUACIÓN ----------

    /** Calcula la situación del estudiante y sincroniza sus alertas. */
    fun evaluar(estudianteId: Long): EstadoEstudiante? {
        val estudiante = repo.obtenerEstudiante(estudianteId) ?: return null
        return evaluar(estudiante)
    }

    fun evaluarVarios(estudiantes: List<Registro>): List<EstadoEstudiante> = estudiantes.map { evaluar(it) }

    private fun evaluar(estudiante: Registro): EstadoEstudiante {
        // MODULO 2: las tareas pendientes vencidas cuentan como atrasadas
        repo.actualizarTareasVencidas(estudiante.id)
        val asistencias = dbHelper.listarAsistenciasPorEstudiante(estudiante.id)
        val base = EstadoEstudiante(
            estudiante = estudiante,
            curso = estudiante.cursoId?.let { repo.obtenerCurso(it) },
            materias = AnalisisAcademico.analizarMaterias(
                dbHelper.listarCalificacionesPorEstudiante(estudiante.id), materias
            ),
            inasistencias = asistencias.count { !it.presente },
            inasistenciasJustificadas = asistencias.count { !it.presente && it.justificada },
            tareas = dbHelper.listarTareasPorEstudiante(estudiante.id)
        )
        val nuevas = sincronizarAlertas(base)
        return base.copy(alertasActivas = alertasActivas(estudiante.id), alertasNuevas = nuevas)
    }

    // ---------- ALERTAS ----------

    /** Devuelve las alertas creadas en esta sincronización. */
    fun sincronizarAlertas(estado: EstadoEstudiante): List<Alerta> {
        val propuestas = AnalisisAcademico.proponerAlertas(estado)
        val vigentes = alertasActivas(estado.estudiante.id)
        val nuevas = mutableListOf<Alerta>()
        val fecha = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())

        repo.enTransaccion {
            vigentes.forEach { alerta ->
                val propuesta = propuestas.find { it.tipo == alerta.tipo && it.materiaId == alerta.materiaId }
                when {
                    // La situación se superó o cambió de nivel: la alerta anterior queda resuelta
                    propuesta == null || propuesta.nivel.clave != alerta.nivel -> marcarResuelta(alerta.id)
                    // Misma situación: se actualizan las cifras sin crear otra alerta
                    else -> actualizarCifras(alerta.id, propuesta)
                }
            }
            propuestas.forEach { p ->
                val yaExiste = vigentes.any { it.tipo == p.tipo && it.materiaId == p.materiaId && it.nivel == p.nivel.clave }
                if (!yaExiste) {
                    val valores = ContentValues().apply {
                        put(COL_ALERTA_ESTUDIANTE_ID, estado.estudiante.id)
                        put(COL_ALERTA_MATERIA_ID, p.materiaId)
                        put(COL_ALERTA_NIVEL, p.nivel.clave)
                        put(COL_ALERTA_PROMEDIO_PROYECTADO, p.promedioProyectado)
                        put(COL_ALERTA_MENSAJE, p.mensaje)
                        put(COL_ALERTA_FECHA, fecha)
                        put(COL_ALERTA_LEIDA, 0)
                        put(COL_ALERTA_TIPO, p.tipo)
                        put(COL_ALERTA_RESUELTA, 0)
                    }
                    val id = db.insert(TABLE_ALERTAS, null, valores)
                    if (id > 0) {
                        nuevas += Alerta(
                            id = id, estudianteId = estado.estudiante.id, materiaId = p.materiaId,
                            nivel = p.nivel.clave, promedioProyectado = p.promedioProyectado,
                            mensaje = p.mensaje, fecha = fecha, tipo = p.tipo
                        )
                    }
                }
            }
        }
        return nuevas
    }

    /** Alertas activas (no resueltas), de la más grave y reciente a la menos. */
    fun alertasActivas(estudianteId: Long): List<Alerta> =
        db.query(
            TABLE_ALERTAS, null,
            "$COL_ALERTA_ESTUDIANTE_ID = ? AND $COL_ALERTA_RESUELTA = 0", arrayOf(estudianteId.toString()),
            null, null, "$COL_ALERTA_ID DESC"
        ).use { c -> generateSequence { if (c.moveToNext()) cursorAAlerta(c) else null }.toList() }
            .sortedBy { NivelRiesgo.desdeClave(it.nivel).orden }

    fun marcarLeidas(estudianteId: Long): Int {
        val valores = ContentValues().apply { put(COL_ALERTA_LEIDA, 1) }
        return db.update(
            TABLE_ALERTAS, valores,
            "$COL_ALERTA_ESTUDIANTE_ID = ? AND $COL_ALERTA_RESUELTA = 0 AND $COL_ALERTA_LEIDA = 0",
            arrayOf(estudianteId.toString())
        )
    }

    private fun marcarResuelta(alertaId: Long) {
        val valores = ContentValues().apply { put(COL_ALERTA_RESUELTA, 1) }
        db.update(TABLE_ALERTAS, valores, "$COL_ALERTA_ID = ?", arrayOf(alertaId.toString()))
    }

    private fun actualizarCifras(alertaId: Long, propuesta: AlertaPropuesta) {
        val valores = ContentValues().apply {
            put(COL_ALERTA_MENSAJE, propuesta.mensaje)
            put(COL_ALERTA_PROMEDIO_PROYECTADO, propuesta.promedioProyectado)
        }
        db.update(TABLE_ALERTAS, valores, "$COL_ALERTA_ID = ?", arrayOf(alertaId.toString()))
    }

    private fun cursorAAlerta(c: Cursor) = Alerta(
        id = c.getLong(c.getColumnIndexOrThrow(COL_ALERTA_ID)),
        estudianteId = c.getLong(c.getColumnIndexOrThrow(COL_ALERTA_ESTUDIANTE_ID)),
        materiaId = c.getLong(c.getColumnIndexOrThrow(COL_ALERTA_MATERIA_ID)),
        nivel = c.getString(c.getColumnIndexOrThrow(COL_ALERTA_NIVEL)) ?: "",
        promedioProyectado = c.getDouble(c.getColumnIndexOrThrow(COL_ALERTA_PROMEDIO_PROYECTADO)),
        mensaje = c.getString(c.getColumnIndexOrThrow(COL_ALERTA_MENSAJE)) ?: "",
        fecha = c.getString(c.getColumnIndexOrThrow(COL_ALERTA_FECHA)) ?: "",
        leida = c.getInt(c.getColumnIndexOrThrow(COL_ALERTA_LEIDA)) == 1,
        tipo = c.getString(c.getColumnIndexOrThrow(COL_ALERTA_TIPO)) ?: Alerta.TIPO_RIESGO,
        resuelta = c.getInt(c.getColumnIndexOrThrow(COL_ALERTA_RESUELTA)) == 1
    )

    // ---------- ALCANCE POR ROL ----------

    /** Cursos que un usuario puede ver en el dashboard. */
    fun cursosDe(usuario: Usuario): List<Curso> = when (usuario.rolEnum) {
        Rol.ADMINISTRADOR -> repo.listarCursos()
        Rol.DOCENTE -> repo.listarMaterias(docenteId = usuario.id).map { it.cursoId }.distinct()
            .mapNotNull { repo.obtenerCurso(it) }.sortedBy { it.codigo }
        Rol.REPRESENTANTE -> repo.estudiantesDeRepresentante(usuario.id).mapNotNull { it.cursoId }.distinct()
            .mapNotNull { repo.obtenerCurso(it) }
        null -> emptyList()
    }

    /**
     * El docente ve el riesgo de SUS materias (las que puede reforzar);
     * el administrativo, el de todas.
     */
    fun vistaPara(usuario: Usuario, estado: EstadoEstudiante): EstadoEstudiante {
        if (usuario.rolEnum != Rol.DOCENTE) return estado
        val propias = estado.materias.filter { it.docenteId == usuario.id }
        val idsPropias = propias.map { it.materiaId }.toSet()
        return estado.copy(
            materias = propias,
            alertasActivas = estado.alertasActivas.filter { it.tipo != Alerta.TIPO_RIESGO || it.materiaId in idsPropias }
        )
    }

    /** Correos de los docentes de las materias del estudiante (para que el representante les escriba). */
    fun correosDocentes(estado: EstadoEstudiante): List<String> {
        val ids = (estado.estudiante.cursoId?.let { repo.listarMaterias(cursoId = it) } ?: emptyList())
            .mapNotNull { it.docenteId } + estado.materias.mapNotNull { it.docenteId }
        return ids.distinct().mapNotNull { repo.obtenerUsuario(it) }.filter { it.activo }.map { it.email }
    }
}
