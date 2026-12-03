package com.example.pavialerta

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream

/**
 * Pruebas instrumentadas del Módulo 5 sobre SQLite real (BD en memoria: nunca tocan pavialerta.db).
 */
@RunWith(AndroidJUnit4::class)
class Modulo5BaseDatosTest {

    private lateinit var context: Context
    private lateinit var panel: PanelAcademico
    private val repo get() = panel.repo
    private val db get() = repo.dbHelper

    private var docenteId = 0L
    private var representanteId = 0L
    private var materiaId = 0L
    private var estudianteId = 0L

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        panel = PanelAcademico(context, null)
        docenteId = idDe(repo.registrarUsuario("doc@e.com", "Clave2026", Rol.DOCENTE, "Laura Ruiz"))
        representanteId = idDe(repo.registrarUsuario("rep@e.com", "Clave2026", Rol.REPRESENTANTE, "Rosa Méndez"))
        val curso = idDe(repo.guardarCurso(Curso(codigo = "8A", nombre = "Octavo", paralelo = "A", periodo = "2026-2027")))
        materiaId = idDe(repo.guardarMateria(Materia(codigo = "MAT-8A", nombre = "Matemáticas", cursoId = curso, docenteId = docenteId)))
        repo.guardarEstudiante(
            Registro(
                cedula = "0911111111", nombres = "Ana", apellidos = "Pérez", edad = 13,
                nacionalidad = "Ecuatoriana", genero = "Femenino", estadoCivil = "Soltero/a",
                fechaNacimiento = "01/01/2013", nivelIngles = 2f, cursoId = curso
            )
        )
        estudianteId = db.consultarEstudiantePorCedula("0911111111")!!.id
        repo.vincular(representanteId, estudianteId, "Madre")
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun alertas_seCreanUnaVezYSeResuelvenAlMejorar() {
        nota(1, 3.0); nota(2, 2.5)            // tendencia a 2.0 -> riesgo alto
        val primera = panel.evaluar(estudianteId)!!
        assertEquals(NivelRiesgo.ALTO, primera.nivel)
        assertEquals(1, primera.alertasNuevas.size)

        // Volver a evaluar no duplica la alerta
        val segunda = panel.evaluar(estudianteId)!!
        assertEquals(0, segunda.alertasNuevas.size)
        assertEquals(1, segunda.alertasActivas.size)

        // Leerla no hace que se vuelva a crear mientras la situación sigue igual
        assertEquals(1, panel.marcarLeidas(estudianteId))
        val tercera = panel.evaluar(estudianteId)!!
        assertEquals(0, tercera.alertasNuevas.size)
        assertEquals(0, tercera.alertasSinLeer)
        assertEquals(1, tercera.alertasActivas.size)

        // Mejora: la alerta queda resuelta
        nota(3, 4.5); nota(4, 4.8)
        val cuarta = panel.evaluar(estudianteId)!!
        assertEquals(NivelRiesgo.BAJO, cuarta.nivel)
        assertTrue(cuarta.alertasActivas.isEmpty())
        assertEquals(0, repo.resumenEstudiante(estudianteId)!!.alertasActivas)
    }

    @Test
    fun cambioDeNivel_resuelveLaAnteriorYCreaOtra() {
        nota(1, 3.3)                           // riesgo medio
        assertEquals("medio", panel.evaluar(estudianteId)!!.alertasNuevas.single().nivel)
        nota(2, 2.6)                           // promedio del parcial baja -> riesgo alto
        val e = panel.evaluar(estudianteId)!!
        assertEquals("alto", e.alertasNuevas.single().nivel)
        assertEquals(listOf("alto"), e.alertasActivas.map { it.nivel })
    }

    @Test
    fun alertasDeAsistenciaYTareas() {
        repeat(3) { db.insertarAsistencia(estudianteId, "0$it/12/2026", presente = false, justificada = false) }
        db.insertarTarea(estudianteId, materiaId, "Ejercicios", DBHelper.ESTADO_TAREA_ATRASADA, "01/12/2026", null)
        val tipos = panel.evaluar(estudianteId)!!.alertasActivas.map { it.tipo }.toSet()
        assertEquals(setOf(Alerta.TIPO_ASISTENCIA, Alerta.TIPO_TAREAS), tipos)
    }

    @Test
    fun docente_veSoloElRiesgoDeSusMaterias() {
        val otroDocente = idDe(repo.registrarUsuario("doc2@e.com", "Clave2026", Rol.DOCENTE, "Jorge Vera"))
        val curso = db.consultarEstudiantePorCedula("0911111111")!!.cursoId!!
        val fisica = idDe(repo.guardarMateria(Materia(codigo = "FIS-8A", nombre = "Física", cursoId = curso, docenteId = otroDocente)))
        db.insertarCalificacion(estudianteId, fisica, 1, "Parcial", 1.5, "01/12/2026")
        nota(1, 4.5)

        val estado = panel.evaluar(estudianteId)!!
        assertEquals(NivelRiesgo.ALTO, estado.nivel)
        val laura = repo.obtenerUsuario(docenteId)!!
        val vista = panel.vistaPara(laura, estado)
        assertEquals(listOf("Matemáticas"), vista.materias.map { it.nombre })
        assertEquals(NivelRiesgo.BAJO, vista.nivel)
        assertTrue(vista.alertasActivas.isEmpty())
    }

    @Test
    fun reportePdf_generaUnDocumentoValido() {
        nota(1, 2.0)
        db.insertarTarea(estudianteId, materiaId, "Ejercicios del libro", DBHelper.ESTADO_TAREA_PENDIENTE, "05/12/2026", null)
        val estado = panel.evaluar(estudianteId)!!
        val salida = ByteArrayOutputStream()
        ReportePdf.generar(context, salida, estado, repo.representantesDeEstudiante(estudianteId), repo.obtenerUsuario(docenteId)!!)
        val bytes = salida.toByteArray()
        assertTrue(bytes.size > 1000)
        assertEquals("%PDF", String(bytes, 0, 4, Charsets.US_ASCII))
    }

    private fun nota(parcial: Int, valor: Double) {
        db.insertarCalificacion(estudianteId, materiaId, parcial, "Parcial", valor, "01/12/2026")
    }

    private fun idDe(resultado: Resultado<Long>): Long = when (resultado) {
        is Resultado.Exito -> resultado.valor
        is Resultado.Error -> throw AssertionError(resultado.mensaje)
    }
}
