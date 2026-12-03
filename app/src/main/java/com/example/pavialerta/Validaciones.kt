package com.example.pavialerta

/**
 * MODULO 1 - Reglas de validación compartidas por formularios e importación masiva.
 * No dependen de Android, por lo que se prueban con JUnit en local.
 */
object Validaciones {

    private val REGEX_EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val REGEX_CEDULA = Regex("^[0-9]{10}$")
    private val REGEX_NOMBRE = Regex("^[\\p{L}][\\p{L} '.-]*$")
    private val REGEX_CODIGO = Regex("^[A-Za-z0-9_-]{2,20}$")

    fun normalizarEmail(email: String): String = email.trim().lowercase()

    fun esEmailValido(email: String): Boolean = REGEX_EMAIL.matches(email.trim())

    fun esCedulaValida(cedula: String): Boolean = REGEX_CEDULA.matches(cedula.trim())

    fun esNombreValido(nombre: String): Boolean = REGEX_NOMBRE.matches(nombre.trim())

    /** Códigos de curso/materia: letras, números, guion y guion bajo (2-20). */
    fun esCodigoValido(codigo: String): Boolean = REGEX_CODIGO.matches(codigo.trim())

    fun normalizarCodigo(codigo: String): String = codigo.trim().uppercase()
}

/** Resultado de una operación de escritura: éxito con un valor o error con mensaje legible. */
sealed class Resultado<out T> {
    data class Exito<T>(val valor: T) : Resultado<T>()
    data class Error(val mensaje: String) : Resultado<Nothing>()
}

sealed class ResultadoLogin {
    data class Exito(val usuario: Usuario) : ResultadoLogin()
    object CredencialesInvalidas : ResultadoLogin()
    object CuentaInactiva : ResultadoLogin()
}
