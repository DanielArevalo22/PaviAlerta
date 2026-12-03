package com.example.pavialerta

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas instrumentadas del Módulo 2 sobre SQLite real (BD en memoria: nunca tocan pavialerta.db).
 */
@RunWith(AndroidJUnit4::class)
class Modulo2BaseDatosTest {

    private lateinit var repo: AcademicoRepository
    private val db get() = repo.dbHelper

    private lateinit var docente: Usuario
    private lateinit var otroDocente: Usuario
    private lateinit var admin: Usuario
    private var matematicas = 0L
    private var lengua = 0L
    private var estudianteId = 0L

    @Before
    fun setUp() {
        repo = AcademicoRepository(InstrumentationRegistry.getInstrumentation().targetContext, null)
        docente = repo.obtenerUsuario(idDe(repo.registrarUsuario("doc@e.com", "Clave2026", Rol.DOCENTE, "Laura Ruiz")))!!
        otroDocente = repo.obtenerUsuario(idDe(repo.registrarUsuario("otro@e.com", "Clave2026", Rol.DOCENTE, "Jorge Vera")))!!
        admin = repo.buscarUsuarioPorEmail(DBHelper.ADMIN_EMAIL_INICIAL)!!
        val curso = idDe(repo.guardarCurso(Curso(codigo = "8A", nombre = "Octavo", paralelo = "A", periodo = "2026-2027")))
        matematicas = idDe(repo.guardarMateria(Materia(codigo = "MAT-8A", nombre = "Matemáticas", cursoId = curso, docenteId = docente.id)))
        lengua = idDe(repo.guardarMateria(Materia(codigo = "LEN-8A", nombre = "Lengua", cursoId = curso, docenteId = otroDocente.id)))
        repo.guardarEstudiante(
            Registro(
                cedula = "0911111111", nombres = "Ana", apellidos = "Pérez", edad = 13,
                nacionalidad = "Ecuatoriana", genero = "Femenino", estadoCivil = "Soltero/a",
                fechaNacimiento = "01/01/2013", nivelIngles = 2f, cursoId = curso
            )
        )
        estudianteId = db.consultarEstudiantePorCedula("0911111111")!!.id
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun docente_soloRegistraEnSusMaterias() {
        val ana = repo.obtenerEstudiante(estudianteId)!!
        assertEquals(listOf(matematicas), repo.materiasRegistrablesPara(docente, ana).map { it.id })
        assertEquals(setOf(matematicas, lengua), repo.materiasRegistrablesPara(admin, ana).map { it.id }.toSet())
        assertTrue(repo.puedeEditarMateria(docente, matematicas))
        assertFalse(repo.puedeEditarMateria(docente, lengua))
    }

    @Test
    fun asistencia_unaPorDia_seCorrigeSinDuplicar() {
        val hoy = RegistroAcademico.hoy()
        assertEquals(true, (repo.registrarAsistencia(estudianteId, hoy, presente = false, justificada = false) as Resultado.Exito).valor)
        assertEquals(false, (repo.registrarAsistencia(estudianteId, hoy, presente = false, justificada = true) as Resultado.Exito).valor)

        val lista = db.listarAsistenciasPorEstudiante(estudianteId)
        assertEquals(1, lista.size)
        assertTrue(lista.single().justificada)

        // Una fecha futura no se acepta
        val manana = RegistroAcademico.formatearFecha(RegistroAcademico.sumarDias(java.util.Date(), 1))
        assertTrue(repo.registrarAsistencia(estudianteId, manana, presente = true, justificada = false) is Resultado.Error)

        // Presente nunca queda como justificada
        db.actualizarAsistencia(lista.single().id, presente = true, justificada = true)
        assertFalse(db.buscarAsistencia(estudianteId, hoy)!!.justificada)
    }

    @Test
    fun tareasPendientesVencidas_pasanAAtrasadas() {
        val ayer = RegistroAcademico.formatearFecha(RegistroAcademico.sumarDias(java.util.Date(), -1))
        val manana = RegistroAcademico.formatearFecha(RegistroAcademico.sumarDias(java.util.Date(), 1))
        db.insertarTarea(estudianteId, matematicas, "Vencida", DBHelper.ESTADO_TAREA_PENDIENTE, ayer, null)
        db.insertarTarea(estudianteId, matematicas, "A tiempo", DBHelper.ESTADO_TAREA_PENDIENTE, manana, null)

        assertEquals(1, repo.actualizarTareasVencidas(estudianteId))
        val estados = db.listarTareasPorEstudiante(estudianteId).associate { it.descripcion to it.estado }
        assertEquals(DBHelper.ESTADO_TAREA_ATRASADA, estados["Vencida"])
        assertEquals(DBHelper.ESTADO_TAREA_PENDIENTE, estados["A tiempo"])

        // Entregarla y calificarla
        val vencida = db.listarTareasPorEstudiante(estudianteId).first { it.descripcion == "Vencida" }
        db.actualizarEstadoTarea(vencida.id, DBHelper.ESTADO_TAREA_ENTREGADA, 4.0)
        assertEquals(0, repo.actualizarTareasVencidas(estudianteId))
        assertEquals(4.0, db.listarTareasPorEstudiante(estudianteId).first { it.id == vencida.id }.calificacion!!, 0.0001)
    }

    @Test
    fun historial_delDocente_soloMuestraSusMaterias() {
        val hoy = RegistroAcademico.hoy()
        db.insertarCalificacion(estudianteId, matematicas, 1, "Quiz", 4.0, hoy)
        db.insertarCalificacion(estudianteId, lengua, 1, "Quiz", 2.0, hoy)
        db.insertarCalificacion(estudianteId, matematicas, 2, "Parcial", 3.0, "01/01/2020")
        repo.registrarAsistencia(estudianteId, hoy, presente = false, justificada = false)

        val mes = RegistroAcademico.rangoDe(RegistroAcademico.Periodo.ULTIMOS_30)
        val filtro = RegistroAcademico.FiltroHistorial(desde = mes.first, hasta = mes.second)

        val delDocente = repo.historial(docente, estudianteId, filtro)
        assertEquals(listOf(matematicas), delDocente.calificaciones.map { it.materiaId })
        assertEquals(1, delDocente.inasistenciasSinJustificar)

        val delAdmin = repo.historial(admin, estudianteId, filtro)
        assertEquals(2, delAdmin.calificaciones.size)

        val todoElAnio = repo.historial(admin, estudianteId, RegistroAcademico.FiltroHistorial())
        assertEquals(3, todoElAnio.calificaciones.size)
    }

    private fun idDe(resultado: Resultado<Long>): Long = when (resultado) {
        is Resultado.Exito -> resultado.valor
        is Resultado.Error -> throw AssertionError(resultado.mensaje)
    }
}
