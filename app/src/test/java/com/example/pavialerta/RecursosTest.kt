package com.example.pavialerta

import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Valida la sintaxis de los pathData de los iconos vectoriales: un trazo mal escrito
 * compila sin error pero cierra la app al inflar la pantalla que lo usa.
 */
class RecursosTest {

    private val argumentos = mapOf('m' to 2, 'l' to 2, 'h' to 1, 'v' to 1, 'c' to 6, 's' to 4, 'q' to 4, 't' to 2, 'a' to 7, 'z' to 0)
    private val numero = Regex("""[-+]?(\d+\.?\d*|\.\d+)([eE][-+]?\d+)?""")

    @Test
    fun iconosVectoriales_tienenTrazosValidos() {
        val carpeta = File("src/main/res/drawable")
        assertTrue("No se encontró ${carpeta.absolutePath}", carpeta.isDirectory)
        val trazos = carpeta.listFiles { f -> f.extension == "xml" }!!.flatMap { archivo ->
            Regex("pathData=\"([^\"]+)\"").findAll(archivo.readText()).map { archivo.name to it.groupValues[1] }.toList()
        }
        assertTrue(trazos.isNotEmpty())
        trazos.forEach { (archivo, trazo) -> validar(archivo, trazo) }
    }

    private fun validar(archivo: String, trazo: String) {
        val partes = Regex("[A-Za-z]").findAll(trazo).toList()
        if (partes.isEmpty() || partes.first().range.first != trazo.indexOfFirst { !it.isWhitespace() }) {
            fail("$archivo: el trazo debe empezar con un comando")
        }
        partes.forEachIndexed { i, comando ->
            val letra = comando.value[0]
            val esperados = argumentos[letra.lowercaseChar()] ?: fail("$archivo: comando desconocido '$letra'")
            val fin = if (i + 1 < partes.size) partes[i + 1].range.first else trazo.length
            val texto = trazo.substring(comando.range.last + 1, fin)
            val restante = numero.replace(texto, "").replace(Regex("""[\s,]"""), "")
            if (restante.isNotEmpty()) fail("$archivo: caracteres inválidos '$restante' tras '$letra'")
            val cantidad = numero.findAll(texto).count()
            val valido = if (esperados == 0) cantidad == 0 else cantidad > 0 && cantidad % (esperados as Int) == 0
            if (!valido) fail("$archivo: '$letra' recibe $cantidad números (se esperan múltiplos de $esperados)")
        }
    }
}
