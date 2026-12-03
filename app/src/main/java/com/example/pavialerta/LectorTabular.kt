package com.example.pavialerta

import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * MODULO 1 - Lectura de archivos tabulares para la importación masiva.
 *
 * Soporta:
 *  - CSV separado por coma, punto y coma o tabulador (detección automática),
 *    con campos entre comillas según RFC 4180 (incluye saltos de línea y "").
 *  - Excel .xlsx (primera hoja), leído directamente del ZIP/XML sin librerías externas.
 *
 * Devuelve una matriz de filas -> celdas (texto). No depende de Android.
 */
object LectorTabular {

    const val TAMANO_MAXIMO_BYTES = 10 * 1024 * 1024

    fun leer(entrada: InputStream): List<List<String>> {
        val bytes = leerLimitado(entrada, TAMANO_MAXIMO_BYTES)
        if (esExcelAntiguo(bytes)) {
            throw IOException("El formato .xls (Excel 97-2003) no es compatible. Guarde el archivo como .xlsx o CSV.")
        }
        return if (esZip(bytes)) leerXlsx(bytes) else parsearCsv(decodificarTexto(bytes))
    }

    // ---------------------------------------------------------------- CSV

    fun parsearCsv(textoOriginal: String): List<List<String>> {
        val texto = textoOriginal.removePrefix("﻿")
        val delimitador = detectarDelimitador(texto)
        val filas = mutableListOf<List<String>>()
        var fila = mutableListOf<String>()
        val celda = StringBuilder()
        var entreComillas = false
        var i = 0

        fun cerrarCelda() {
            fila.add(celda.toString().trim())
            celda.setLength(0)
        }

        fun cerrarFila() {
            cerrarCelda()
            if (fila.any { it.isNotEmpty() }) filas.add(fila)
            fila = mutableListOf()
        }

        while (i < texto.length) {
            val ch = texto[i]
            if (entreComillas) {
                if (ch == '"') {
                    if (i + 1 < texto.length && texto[i + 1] == '"') {
                        celda.append('"')
                        i++
                    } else {
                        entreComillas = false
                    }
                } else {
                    celda.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> entreComillas = true
                    delimitador -> cerrarCelda()
                    '\r' -> {
                        if (i + 1 < texto.length && texto[i + 1] == '\n') i++
                        cerrarFila()
                    }
                    '\n' -> cerrarFila()
                    else -> celda.append(ch)
                }
            }
            i++
        }
        if (celda.isNotEmpty() || fila.isNotEmpty()) cerrarFila()
        return filas
    }

    /** Elige el delimitador más frecuente fuera de comillas en la primera línea. */
    internal fun detectarDelimitador(texto: String): Char {
        val candidatos = charArrayOf(';', ',', '\t')
        val conteo = IntArray(candidatos.size)
        var entreComillas = false
        for (ch in texto) {
            if (ch == '"') entreComillas = !entreComillas
            if (!entreComillas && (ch == '\n' || ch == '\r')) break
            if (!entreComillas) {
                val indice = candidatos.indexOf(ch)
                if (indice >= 0) conteo[indice]++
            }
        }
        val mejor = conteo.indices.maxByOrNull { conteo[it] } ?: 0
        return if (conteo[mejor] == 0) ',' else candidatos[mejor]
    }

    private fun decodificarTexto(bytes: ByteArray): String {
        val utf8 = String(bytes, Charsets.UTF_8)
        // Excel en Windows suele guardar CSV en Windows-1252: si UTF-8 no es válido, se reintenta
        return if (utf8.contains('�')) String(bytes, charset("windows-1252")) else utf8
    }

    // --------------------------------------------------------------- XLSX

    fun leerXlsx(bytes: ByteArray): List<List<String>> {
        val entradas = descomprimir(bytes)
        val compartidas = entradas["xl/sharedStrings.xml"]?.let { leerCadenasCompartidas(it) } ?: emptyList()
        val rutaHoja = rutaPrimeraHoja(entradas)
            ?: throw IOException("El archivo Excel no contiene hojas")
        val hoja = entradas[rutaHoja] ?: throw IOException("No se encontró la hoja $rutaHoja")
        return leerHoja(hoja, compartidas)
    }

    private fun leerCadenasCompartidas(xml: ByteArray): List<String> {
        val doc = parsearXml(xml)
        val items = doc.getElementsByTagNameNS("*", "si")
        return (0 until items.length).map { idx ->
            val si = items.item(idx) as Element
            val textos = si.getElementsByTagNameNS("*", "t")
            (0 until textos.length).joinToString("") { textos.item(it).textContent ?: "" }
        }
    }

    private fun rutaPrimeraHoja(entradas: Map<String, ByteArray>): String? {
        val workbook = entradas["xl/workbook.xml"]
        val rels = entradas["xl/_rels/workbook.xml.rels"]
        if (workbook != null && rels != null) {
            val hojas = parsearXml(workbook).getElementsByTagNameNS("*", "sheet")
            if (hojas.length > 0) {
                val primera = hojas.item(0) as Element
                val relId = primera.getAttributeNS(
                    "http://schemas.openxmlformats.org/officeDocument/2006/relationships", "id"
                ).ifEmpty { primera.getAttribute("r:id") }
                val relaciones = parsearXml(rels).getElementsByTagNameNS("*", "Relationship")
                for (i in 0 until relaciones.length) {
                    val rel = relaciones.item(i) as Element
                    if (rel.getAttribute("Id") == relId) {
                        val destino = rel.getAttribute("Target").removePrefix("/")
                        val ruta = if (destino.startsWith("xl/")) destino else "xl/$destino"
                        if (entradas.containsKey(ruta)) return ruta
                    }
                }
            }
        }
        return entradas.keys.filter { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }.minOrNull()
    }

    private fun leerHoja(xml: ByteArray, compartidas: List<String>): List<List<String>> {
        val doc = parsearXml(xml)
        val filasXml = doc.getElementsByTagNameNS("*", "row")
        val resultado = mutableListOf<List<String>>()
        for (f in 0 until filasXml.length) {
            val filaXml = filasXml.item(f) as Element
            val celdasXml = filaXml.getElementsByTagNameNS("*", "c")
            val fila = mutableListOf<String>()
            for (c in 0 until celdasXml.length) {
                val celda = celdasXml.item(c) as Element
                val referencia = celda.getAttribute("r")
                if (referencia.isNotEmpty()) {
                    val columna = indiceColumna(referencia)
                    while (fila.size < columna) fila.add("")
                }
                fila.add(valorCelda(celda, compartidas).trim())
            }
            if (fila.any { it.isNotEmpty() }) resultado.add(fila)
        }
        return resultado
    }

    private fun valorCelda(celda: Element, compartidas: List<String>): String {
        val tipo = celda.getAttribute("t")
        val v = celda.getElementsByTagNameNS("*", "v").item(0)?.textContent ?: ""
        return when (tipo) {
            "s" -> v.toIntOrNull()?.let { compartidas.getOrNull(it) } ?: ""
            "inlineStr" -> {
                val textos = celda.getElementsByTagNameNS("*", "t")
                (0 until textos.length).joinToString("") { textos.item(it).textContent ?: "" }
            }
            "b" -> if (v == "1") "VERDADERO" else "FALSO"
            "str", "e" -> v
            else -> normalizarNumero(v)
        }
    }

    /** "1234567890.0" -> "1234567890"; evita la notación científica en cédulas. */
    internal fun normalizarNumero(valor: String): String {
        val numero = valor.toDoubleOrNull() ?: return valor
        return if (numero == Math.floor(numero) && !numero.isInfinite() && Math.abs(numero) < 1e15) {
            numero.toLong().toString()
        } else {
            valor
        }
    }

    /** "C12" -> 2 (base 0). */
    internal fun indiceColumna(referencia: String): Int {
        var indice = 0
        for (ch in referencia) {
            if (!ch.isLetter()) break
            indice = indice * 26 + (ch.uppercaseChar() - 'A' + 1)
        }
        return indice - 1
    }

    private fun parsearXml(xml: ByteArray) =
        DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
            isExpandEntityReferences = false
            // Protección XXE: no se permiten DTD ni entidades externas
            try {
                setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
            } catch (e: Exception) {
                // Algunos parsers (Android) no soportan la característica; no procesan DTD externas
            }
        }.newDocumentBuilder().parse(ByteArrayInputStream(xml))

    private fun descomprimir(bytes: ByteArray): Map<String, ByteArray> {
        val entradas = mutableMapOf<String, ByteArray>()
        var total = 0L
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entrada = zip.nextEntry
            while (entrada != null) {
                val esXml = entrada.name.endsWith(".xml") || entrada.name.endsWith(".rels")
                if (!entrada.isDirectory && esXml) {
                    val contenido = leerLimitado(zip, TAMANO_MAXIMO_BYTES * 5)
                    total += contenido.size
                    if (total > TAMANO_MAXIMO_BYTES * 10L) throw IOException("El archivo Excel es demasiado grande")
                    entradas[entrada.name.removePrefix("/")] = contenido
                }
                entrada = zip.nextEntry
            }
        }
        return entradas
    }

    private fun esZip(bytes: ByteArray) =
        bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()

    private fun esExcelAntiguo(bytes: ByteArray) =
        bytes.size > 4 && bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte() &&
            bytes[2] == 0x11.toByte() && bytes[3] == 0xE0.toByte()

    private fun leerLimitado(entrada: InputStream, limite: Int): ByteArray {
        val salida = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val leidos = entrada.read(buffer)
            if (leidos < 0) break
            total += leidos
            if (total > limite) throw IOException("El archivo supera el tamaño máximo permitido (10 MB)")
            salida.write(buffer, 0, leidos)
        }
        return salida.toByteArray()
    }
}
