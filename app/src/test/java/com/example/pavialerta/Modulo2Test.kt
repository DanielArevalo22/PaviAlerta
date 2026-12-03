package com.example.pavialerta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** MODULO 2 - Reglas de calificaciones, asistencia, tareas e historial por periodo. */
class Modulo2Test {

    private val hoy = RegistroAcademico.parsearFecha("15/06/2026")!!

    @Test
    fun fechas_se_validan_de_forma_estricta() {
        assertTrue(RegistroAcademico.parsearFecha("01/12/2026") != null)
        assertNull(RegistroAcademico.parsearFecha("31/02/2026"))
        assertNull(RegistroAcademico.parsearFecha("01/12/2026x"))
        assertNull(RegistroAcademico.parsearFecha("2026-12-01"))
        assertNull(RegistroAcademico.parsearFecha(""))
        assertEquals(20261201, RegistroAcademico.claveDia("01/12/2026"))
    }

    @Test
    fun fecha_de_calificacion_no_puede_ser_futura() {
        assertTrue(RegistroAcademico.validarFechaPasada("15/06/2026", hoy) is Resultado.Exito)
        assertTrue(RegistroAcademico.validarFechaPasada("16/06/2026", hoy) is Resultado.Error)
        assertTrue(RegistroAcademico.validarFechaPasada("no es fecha", hoy) is Resultado.Error)
    }

    @Test
    fun nota_debe_estar_en_la_escala() {
        assertEquals(4.25, (RegistroAcademico.validarNota("4,25") as Resultado.Exito).valor, 0.0001)
        assertTrue(RegistroAcademico.validarNota("5.01") is Resultado.Error)
        assertTrue(RegistroAcademico.validarNota("-1") is Resultado.Error)
        assertTrue(RegistroAcademico.validarNota("abc") is Resultado.Error)
    }

    @Test
    fun calificacion_exige_materia_parcial_y_tipo() {
        assertTrue(RegistroAcademico.validarCalificacion(null, 1, "Quiz", "4", "01/06/2026", hoy) is Resultado.Error)
        assertTrue(RegistroAcademico.validarCalificacion(3, 7, "Quiz", "4", "01/06/2026", hoy) is Resultado.Error)
        assertTrue(RegistroAcademico.validarCalificacion(3, 1, "Inventado", "4", "01/06/2026", hoy) is Resultado.Error)
        assertTrue(RegistroAcademico.validarCalificacion(3, 2, "Quiz", "4", "01/06/2026", hoy) is Resultado.Exito)
    }

    @Test
    fun solo_una_tarea_entregada_se_califica() {
        assertTrue(RegistroAcademico.validarTarea(1, "Leer", DBHelper.ESTADO_TAREA_PENDIENTE, "20/06/2026", "4") is Resultado.Error)
        assertNull((RegistroAcademico.validarTarea(1, "Leer", DBHelper.ESTADO_TAREA_PENDIENTE, "20/06/2026", "") as Resultado.Exito).valor)
        assertEquals(
            4.0,
            (RegistroAcademico.validarTarea(1, "Leer", DBHelper.ESTADO_TAREA_ENTREGADA, "20/06/2026", "4") as Resultado.Exito).valor!!,
            0.0001
        )
        assertTrue(RegistroAcademico.validarTarea(1, " ", DBHelper.ESTADO_TAREA_PENDIENTE, "20/06/2026", "") is Resultado.Error)
        assertTrue(RegistroAcademico.validarTarea(1, "Leer", DBHelper.ESTADO_TAREA_PENDIENTE, "", "") is Resultado.Error)
    }

    @Test
    fun tarea_pendiente_vencida_es_atrasada() {
        val vencida = Tarea(id = 1, estado = DBHelper.ESTADO_TAREA_PENDIENTE, fechaEntrega = "14/06/2026")
        val deHoy = Tarea(id = 2, estado = DBHelper.ESTADO_TAREA_PENDIENTE, fechaEntrega = "15/06/2026")
        val entregada = Tarea(id = 3, estado = DBHelper.ESTADO_TAREA_ENTREGADA, fechaEntrega = "01/06/2026")
        assertEquals(DBHelper.ESTADO_TAREA_ATRASADA, RegistroAcademico.estadoEfectivo(vencida, hoy))
        assertEquals(DBHelper.ESTADO_TAREA_PENDIENTE, RegistroAcademico.estadoEfectivo(deHoy, hoy))
        assertEquals(DBHelper.ESTADO_TAREA_ENTREGADA, RegistroAcademico.estadoEfectivo(entregada, hoy))
        assertEquals(listOf(1L), RegistroAcademico.tareasVencidas(listOf(vencida, deHoy, entregada), hoy).map { it.id })
    }

    @Test
    fun rangos_de_periodo() {
        assertEquals(20260601 to 20260615, RegistroAcademico.rangoDe(RegistroAcademico.Periodo.ESTE_MES, hoy))
        assertEquals(20260517 to 20260615, RegistroAcademico.rangoDe(RegistroAcademico.Periodo.ULTIMOS_30, hoy))
        assertEquals(null to null, RegistroAcademico.rangoDe(RegistroAcademico.Periodo.TODO, hoy))
        assertEquals("Del 01/06/2026 al 15/06/2026", RegistroAcademico.describirRango(20260601, 20260615))
    }

    @Test
    fun historial_filtra_por_periodo_parcial_y_materia() {
        val notas = listOf(
            Calificacion(id = 1, materiaId = 1, parcial = 1, calificacion = 4.0, fecha = "10/05/2026"),
            Calificacion(id = 2, materiaId = 1, parcial = 2, calificacion = 2.0, fecha = "05/06/2026"),
            Calificacion(id = 3, materiaId = 2, parcial = 2, calificacion = 3.0, fecha = "06/06/2026")
        )
        val asistencias = listOf(
            Asistencia(id = 1, fecha = "02/06/2026", presente = true),
            Asistencia(id = 2, fecha = "03/06/2026", presente = false, justificada = true),
            Asistencia(id = 3, fecha = "04/06/2026", presente = false),
            Asistencia(id = 4, fecha = "20/05/2026", presente = false)
        )
        val tareas = listOf(
            Tarea(id = 1, materiaId = 1, estado = DBHelper.ESTADO_TAREA_PENDIENTE, fechaEntrega = "10/06/2026"),
            Tarea(id = 2, materiaId = 2, estado = DBHelper.ESTADO_TAREA_ENTREGADA, fechaEntrega = "11/06/2026")
        )
        val junio = RegistroAcademico.FiltroHistorial(desde = 20260601, hasta = 20260615)

        val h = RegistroAcademico.filtrarHistorial(notas, asistencias, tareas, junio, hoy)
        assertEquals(listOf(2L, 3L), h.calificaciones.map { it.id })
        assertEquals(2.5, h.promedio!!, 0.0001)
        assertEquals(3, h.diasRegistrados)
        assertEquals(1, h.inasistenciasJustificadas)
        assertEquals(1, h.inasistenciasSinJustificar)
        // La pendiente con fecha 10/06 ya pasó: se reporta como atrasada
        assertEquals(1, h.tareasCon(DBHelper.ESTADO_TAREA_ATRASADA))

        val parcial1 = RegistroAcademico.filtrarHistorial(notas, asistencias, tareas, RegistroAcademico.FiltroHistorial(parcial = 1), hoy)
        assertEquals(listOf(1L), parcial1.calificaciones.map { it.id })
        assertEquals(4, parcial1.diasRegistrados) // el parcial no filtra la asistencia

        val soloMateria2 = RegistroAcademico.filtrarHistorial(notas, asistencias, tareas, junio.copy(materias = setOf(2L)), hoy)
        assertEquals(listOf(3L), soloMateria2.calificaciones.map { it.id })
        assertEquals(listOf(2L), soloMateria2.tareas.map { it.id })
        assertEquals(3, soloMateria2.diasRegistrados) // la asistencia es general
    }

    @Test
    fun registros_con_fecha_ilegible_solo_aparecen_sin_rango() {
        val notas = listOf(Calificacion(id = 1, materiaId = 1, parcial = 1, calificacion = 4.0, fecha = "ayer"))
        val sinRango = RegistroAcademico.filtrarHistorial(notas, emptyList(), emptyList(), RegistroAcademico.FiltroHistorial(), hoy)
        val conRango = RegistroAcademico.filtrarHistorial(
            notas, emptyList(), emptyList(), RegistroAcademico.FiltroHistorial(desde = 20260101), hoy
        )
        assertEquals(1, sinRango.calificaciones.size)
        assertTrue(conRango.estaVacio)
    }

    @Test
    fun docente_y_representante_consultan_historial() {
        assertTrue(Rol.ADMINISTRADOR.tiene(Permiso.CONSULTAR_HISTORIAL))
        assertTrue(Rol.DOCENTE.tiene(Permiso.CONSULTAR_HISTORIAL))
        assertTrue(Rol.REPRESENTANTE.tiene(Permiso.CONSULTAR_HISTORIAL))
        // El representante sigue sin poder registrar
        assertTrue(!Rol.REPRESENTANTE.tiene(Permiso.REGISTRAR_CALIFICACIONES))
    }
}
