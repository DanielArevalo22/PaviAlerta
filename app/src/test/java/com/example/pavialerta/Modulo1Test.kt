package com.example.pavialerta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Pruebas locales de la lógica del Módulo 1 que no depende de Android. */
class Modulo1Test {

    // ------------------------------------------------------------ Seguridad

    @Test
    fun hash_verificaSoloLaClaveCorrecta() {
        val hash = Seguridad.hashear("Clave2026")
        assertTrue(Seguridad.esHash(hash))
        assertTrue(Seguridad.verificar("Clave2026", hash))
        assertFalse(Seguridad.verificar("clave2026", hash))
        assertFalse(Seguridad.verificar("Clave2026", "Clave2026")) // texto plano no es un hash válido
    }

    @Test
    fun hash_usaSalDistintaEnCadaLlamada() {
        assertNotEquals(Seguridad.hashear("Clave2026"), Seguridad.hashear("Clave2026"))
    }

    @Test
    fun validarClave_exigeLongitudLetrasYNumeros() {
        assertNotNull(Seguridad.validarClave("abc1"))
        assertNotNull(Seguridad.validarClave("solotexto"))
        assertNotNull(Seguridad.validarClave("12345678"))
        assertNull(Seguridad.validarClave("Clave2026"))
    }

    // ---------------------------------------------------------- Validaciones

    @Test
    fun validaciones_basicas() {
        assertTrue(Validaciones.esEmailValido("docente@escuela.edu.ec"))
        assertFalse(Validaciones.esEmailValido("docente@"))
        assertTrue(Validaciones.esCedulaValida("0912345678"))
        assertFalse(Validaciones.esCedulaValida("12345"))
        assertTrue(Validaciones.esNombreValido("María José O'Neill"))
        assertFalse(Validaciones.esNombreValido("Juan2"))
        assertTrue(Validaciones.esCodigoValido("8A-2026"))
        assertFalse(Validaciones.esCodigoValido("8A 2026"))
        assertEquals("ana@x.com", Validaciones.normalizarEmail("  Ana@X.com "))
    }

    // --------------------------------------------------------- Roles/permisos

    @Test
    fun permisos_diferenciadosPorRol() {
        assertTrue(Rol.ADMINISTRADOR.tiene(Permiso.GESTIONAR_USUARIOS))
        assertTrue(Rol.ADMINISTRADOR.tiene(Permiso.IMPORTAR_DATOS))
        assertFalse(Rol.ADMINISTRADOR.tiene(Permiso.VER_REPRESENTADOS))

        assertTrue(Rol.DOCENTE.tiene(Permiso.REGISTRAR_CALIFICACIONES))
        assertFalse(Rol.DOCENTE.tiene(Permiso.GESTIONAR_USUARIOS))
        assertFalse(Rol.DOCENTE.tiene(Permiso.IMPORTAR_DATOS))

        // El representante solo consulta (sus representados y su historial, Módulo 2)
        assertEquals(setOf(Permiso.VER_REPRESENTADOS, Permiso.CONSULTAR_HISTORIAL), Rol.REPRESENTANTE.permisos)
    }

    @Test
    fun rol_desdeClaveYAutorregistroSinAdministrador() {
        assertEquals(Rol.DOCENTE, Rol.desdeClave(" Docente "))
        assertNull(Rol.desdeClave("superusuario"))
        assertFalse(Rol.ADMINISTRADOR in Rol.AUTORREGISTRO)
    }

    // -------------------------------------------------------------- CSV

    @Test
    fun csv_detectaPuntoYComaYRespetaComillas() {
        val texto = "﻿cedula;nombres;apellidos\r\n0912345678;\"Ana; María\";\"Pérez \"\"La Flaca\"\"\"\r\n\r\n"
        val filas = LectorTabular.parsearCsv(texto)
        assertEquals(2, filas.size)
        assertEquals(listOf("cedula", "nombres", "apellidos"), filas[0])
        assertEquals(listOf("0912345678", "Ana; María", "Pérez \"La Flaca\""), filas[1])
    }

    @Test
    fun csv_detectaComaYSaltoDeLineaDentroDeComillas() {
        val filas = LectorTabular.parsearCsv("codigo,nombre\n8A,\"Octavo\nde Básica\"\n9B,Noveno")
        assertEquals(3, filas.size)
        assertEquals("Octavo\nde Básica", filas[1][1])
        assertEquals(listOf("9B", "Noveno"), filas[2])
    }

    // -------------------------------------------------------------- XLSX

    @Test
    fun xlsx_leeCadenasCompartidasNumerosYCeldasVacias() {
        val filas = LectorTabular.leer(ByteArrayInputStream(crearXlsx()))
        assertEquals(2, filas.size)
        assertEquals(listOf("cedula", "nombres", "", "edad"), filas[0])
        // La cédula numérica no debe salir en notación científica ni con ".0"
        assertEquals(listOf("912345678", "Ana", "", "12"), filas[1])
    }

    @Test
    fun xlsx_indiceDeColumna() {
        assertEquals(0, LectorTabular.indiceColumna("A1"))
        assertEquals(25, LectorTabular.indiceColumna("Z9"))
        assertEquals(27, LectorTabular.indiceColumna("AB12"))
        assertEquals("1234567890", LectorTabular.normalizarNumero("1.23456789E9"))
        assertEquals("3.5", LectorTabular.normalizarNumero("3.5"))
    }

    // -------------------------------------------------------- Importador

    @Test
    fun importador_normalizaEncabezadosCedulasYFechas() {
        assertEquals("fecha_de_nacimiento", ImportadorDatos.normalizarEncabezado(" Fecha de Nacimiento "))
        assertEquals("codigo", ImportadorDatos.normalizarEncabezado("Código"))
        assertEquals("0912345678", ImportadorDatos.normalizarCedula("912345678"))
        assertEquals("1712345678", ImportadorDatos.normalizarCedula("1712345678"))
        assertEquals("15/03/2014", ImportadorDatos.convertirFechaExcel("41713"))
        assertEquals("15/03/2014", ImportadorDatos.convertirFechaExcel("15/03/2014"))
    }

    @Test
    fun importador_calculaEdad() {
        val hoy = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 2) }
        assertEquals(12, ImportadorDatos.calcularEdad("15/03/2014", hoy))
        assertEquals(11, ImportadorDatos.calcularEdad("25/12/2014", hoy))
        assertNull(ImportadorDatos.calcularEdad("2014-03-15", hoy))
    }

    @Test
    fun plantillas_contienenTodasLasColumnasObligatorias() {
        TipoImportacion.values().forEach { tipo ->
            val filas = LectorTabular.parsearCsv(tipo.plantillaCsv())
            val encabezados = filas[0].map { ImportadorDatos.normalizarEncabezado(it) }
            assertTrue(tipo.name, encabezados.containsAll(tipo.obligatorias))
            assertEquals(tipo.name, encabezados.size, filas[1].size)
        }
    }

    /** Construye un .xlsx mínimo: A1/B1/D1 como texto compartido, A2 numérico, B2 en línea. */
    private fun crearXlsx(): ByteArray {
        val ns = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
        val r = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        val archivos = mapOf(
            "xl/workbook.xml" to """<workbook xmlns="$ns" xmlns:r="$r"><sheets><sheet name="Datos" sheetId="1" r:id="rId1"/></sheets></workbook>""",
            "xl/_rels/workbook.xml.rels" to """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="worksheet" Target="worksheets/sheet1.xml"/></Relationships>""",
            "xl/sharedStrings.xml" to """<sst xmlns="$ns"><si><t>cedula</t></si><si><r><t>nom</t></r><r><t>bres</t></r></si><si><t>edad</t></si></sst>""",
            "xl/worksheets/sheet1.xml" to """<worksheet xmlns="$ns"><sheetData>
                <row r="1"><c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c><c r="D1" t="s"><v>2</v></c></row>
                <row r="2"><c r="A2"><v>912345678</v></c><c r="B2" t="inlineStr"><is><t>Ana</t></is></c><c r="D2"><v>12.0</v></c></row>
                <row r="3"></row>
                </sheetData></worksheet>"""
        )
        val salida = ByteArrayOutputStream()
        ZipOutputStream(salida).use { zip ->
            archivos.forEach { (nombre, contenido) ->
                zip.putNextEntry(ZipEntry(nombre))
                zip.write(contenido.toByteArray())
                zip.closeEntry()
            }
        }
        return salida.toByteArray()
    }

    @Test
    fun importacion_detectaElTipoPorLosEncabezados() {
        val estudiantes = LectorTabular.parsearCsv(
            "cedula;nombres;apellidos;edad;nacionalidad;genero;estado_civil;fecha_nacimiento;nivel_ingles;curso_codigo\n"
        ).first()
        assertEquals(TipoImportacion.ESTUDIANTES, TipoImportacion.detectar(estudiantes))
        assertFalse(TipoImportacion.USUARIOS.coincideCon(estudiantes))

        // Materias también contiene las columnas de Cursos: gana el tipo más específico
        assertEquals(TipoImportacion.MATERIAS, TipoImportacion.detectar(listOf("Código", "Nombre", "Curso código", "docente_email")))
        assertEquals(TipoImportacion.CURSOS, TipoImportacion.detectar(listOf("codigo", "nombre", "paralelo")))
        assertEquals(TipoImportacion.USUARIOS, TipoImportacion.detectar(listOf("EMAIL", "Nombre", "Rol", "Clave")))
        assertNull(TipoImportacion.detectar(listOf("columna", "otra")))
    }
}
