package com.example.pavialerta

import android.content.Context

/**
 * Clase encargada de la persistencia del formulario de registro
 * en un archivo de texto plano (.txt) dentro del almacenamiento
 * interno de la aplicación.
 *
 * Formato de cada registro (una línea por registro):
 * campo1;campo2;campo3;campo4;...
 */
object RegistroArchivo {

    // Nombre del archivo que se crea en el almacenamiento interno (filesDir)
    const val NOMBRE_ARCHIVO = "registros.txt"

    // Delimitador obligatorio entre los campos
    const val DELIMITADOR = ";"

    /**
     * Guarda un registro en el archivo, agregándolo como una nueva línea
     * con todos los campos separados por el delimitador ';'.
     *
     * Se usa MODE_APPEND para que cada nuevo registro se agregue al final
     * sin borrar los anteriores (el archivo se crea si no existe).
     */
    fun guardarRegistro(context: Context, campos: List<String>): Boolean {
        return try {
            val linea = campos.joinToString(DELIMITADOR) + "\n"

            context.openFileOutput(NOMBRE_ARCHIVO, Context.MODE_APPEND).use { salida ->
                salida.write(linea.toByteArray())
            }

            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Lee el archivo completo y devuelve una lista con sus líneas no vacías.
     * Si el archivo no existe o no se puede leer, devuelve una lista vacía.
     */
    fun leerRegistros(context: Context): List<String> {
        return try {
            val contenido = context.openFileInput(NOMBRE_ARCHIVO)
                .bufferedReader()
                .use { it.readText() }

            contenido.lines().filter { it.isNotBlank() }
        } catch (e: Exception) {
            emptyList()
        }
    }

    /**
     * Separa una línea del archivo en sus campos usando el delimitador ';'.
     */
    fun separarCampos(linea: String): List<String> {
        return linea.split(DELIMITADOR)
    }
}
