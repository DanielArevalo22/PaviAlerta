package com.example.pavialerta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** MODULO 5 - Pruebas del motor del panel (cálculo puro, sin base de datos). */
class Modulo5Test {

    private val matematicas = Materia(id = 1, codigo = "MAT-8A", nombre = "Matemáticas", cursoId = 1, docenteId = 10, docenteNombre = "Laura Ruiz")
    private val lengua = Materia(id = 2, codigo = "LEN-8A", nombre = "Lengua", cursoId = 1, docenteId = 11)
    private val materias = mapOf(1L to matematicas, 2L to lengua)

    private fun nota(materia: Long, parcial: Int, valor: Double, tipo: String = "Parcial") =
        Calificacion(estudianteId = 1, materiaId = materia, parcial = parcial, tipoEvaluacion = tipo, calificacion = valor)

    private fun estado(
        calificaciones: List<Calificacion>,
        inasistencias: Int = 0,
        justificadas: Int = 0,
        tareas: List<Tarea> = emptyList()
    ) = EstadoEstudiante(
        estudiante = Registro(id = 1, cedula = "0912345678", nombres = "Ana", apellidos = "Pérez", edad = 13,
            nacionalidad = "", genero = "", estadoCivil = "", fechaNacimiento = "", nivelIngles = 0f),
        curso = null,
        materias = AnalisisAcademico.analizarMaterias(calificaciones, materias),
        inasistencias = inasistencias,
        inasistenciasJustificadas = justificadas,
        tareas = tareas
    )

    @Test
    fun proyeccion_conUnSoloParcialNoFalla() {
        // Antes lanzaba IndexOutOfBoundsException al leer el penúltimo parcial
        assertEquals(4.0, ProyeccionAcademica.proyectarMateria(listOf(nota(1, 1, 4.0))), 0.001)
    }

    @Test
    fun proyeccion_sigueLaTendencia() {
        // 4.0 -> 3.5: baja 0.5 por parcial, se proyecta 3.0
        assertEquals(3.0, ProyeccionAcademica.proyectarMateria(listOf(nota(1, 1, 4.0), nota(1, 2, 3.5))), 0.001)
    }

    @Test
    fun nivel_seClasificaPorUmbrales() {
        assertEquals(NivelRiesgo.ALTO, NivelRiesgo.desdeProyeccion(2.9))
        assertEquals(NivelRiesgo.MEDIO, NivelRiesgo.desdeProyeccion(3.2))
        assertEquals(NivelRiesgo.BAJO, NivelRiesgo.desdeProyeccion(3.5))
        assertEquals(NivelRiesgo.SIN_DATOS, NivelRiesgo.desdeProyeccion(null))
    }

    @Test
    fun estudiante_tomaElNivelDeSuPeorMateria() {
        val e = estado(listOf(nota(1, 1, 3.0), nota(1, 2, 2.4), nota(2, 1, 4.8), nota(2, 2, 4.9)))
        assertEquals(NivelRiesgo.ALTO, e.nivel)
        assertEquals(listOf("Matemáticas"), e.materiasEnRiesgo.map { it.nombre })
        assertEquals("Laura Ruiz", e.materiasEnRiesgo.first().docenteNombre)
    }

    @Test
    fun sinCalificaciones_esSinDatosYSinAlertas() {
        val e = estado(emptyList())
        assertEquals(NivelRiesgo.SIN_DATOS, e.nivel)
        assertNull(e.promedioActual)
        assertTrue(AnalisisAcademico.proponerAlertas(e).isEmpty())
    }

    @Test
    fun materiaNoRegistrada_seMuestraConNombreGenerico() {
        val e = estado(listOf(nota(-1, 1, 2.0)))
        assertEquals("Materia no registrada", e.materias.single().nombre)
    }

    @Test
    fun detectaParcialYTipoDeEvaluacionMasBajos() {
        val m = estado(
            listOf(nota(1, 1, 4.0, "Parcial"), nota(1, 1, 2.0, "Quiz"), nota(1, 2, 4.5, "Parcial"), nota(1, 2, 2.5, "Quiz"))
        ).materias.single()
        assertEquals(1, m.parcialMasBajo)
        assertEquals("Quiz", m.evaluacionMasBaja)
    }

    @Test
    fun alertas_porRiesgoInasistenciasYTareas() {
        val tareas = listOf(
            Tarea(estado = DBHelper.ESTADO_TAREA_ATRASADA),
            Tarea(estado = DBHelper.ESTADO_TAREA_ATRASADA),
            Tarea(estado = DBHelper.ESTADO_TAREA_ATRASADA),
            Tarea(estado = DBHelper.ESTADO_TAREA_PENDIENTE)
        )
        val alertas = AnalisisAcademico.proponerAlertas(
            estado(listOf(nota(1, 1, 3.4)), inasistencias = 4, justificadas = 1, tareas = tareas)
        )
        val porTipo = alertas.associateBy { it.tipo }
        assertEquals(NivelRiesgo.MEDIO, porTipo.getValue(Alerta.TIPO_RIESGO).nivel)
        assertEquals(1L, porTipo.getValue(Alerta.TIPO_RIESGO).materiaId)
        // 4 faltas - 1 justificada = 3 sin justificar -> medio
        assertEquals(NivelRiesgo.MEDIO, porTipo.getValue(Alerta.TIPO_ASISTENCIA).nivel)
        // 3 atrasadas -> alto
        assertEquals(NivelRiesgo.ALTO, porTipo.getValue(Alerta.TIPO_TAREAS).nivel)
        assertTrue(porTipo.getValue(Alerta.TIPO_RIESGO).mensaje.contains("Matemáticas"))
    }

    @Test
    fun faltasJustificadas_noGeneranAlerta() {
        val alertas = AnalisisAcademico.proponerAlertas(estado(listOf(nota(1, 1, 4.5)), inasistencias = 5, justificadas = 5))
        assertTrue(alertas.isEmpty())
    }

    @Test
    fun recomendaciones_distintasPorRol() {
        val e = estado(listOf(nota(1, 1, 2.0)))
        val docente = AnalisisAcademico.recomendacionesPara(Rol.DOCENTE, e)
        val representante = AnalisisAcademico.recomendacionesPara(Rol.REPRESENTANTE, e)
        assertTrue(docente.first().contains("refuerzo"))
        assertTrue(representante.first().contains("horario diario"))
        assertTrue(representante.first().contains("Laura Ruiz"))
    }

    @Test
    fun recomendaciones_sinRiesgo() {
        val e = estado(listOf(nota(1, 1, 4.8)))
        assertEquals(1, AnalisisAcademico.recomendacionesRepresentante(e).size)
        assertTrue(AnalisisAcademico.recomendacionesRepresentante(e).first().startsWith("Buen desempeño"))
    }

    @Test
    fun tendenciaDelGrupo_promediaPorParcialYMateria() {
        val a = estado(listOf(nota(1, 1, 4.0), nota(1, 2, 3.0))).materias
        val b = estado(listOf(nota(1, 1, 2.0), nota(1, 2, 3.0))).materias
        val serie = AnalisisAcademico.tendenciaPorMateria(a + b).single()
        assertEquals("Matemáticas", serie.nombre)
        assertEquals(listOf(3.0, 3.0), serie.puntos.map { it.promedio })
    }
}
