package com.example.pavialerta

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * MODULO 1 - Hash de contraseñas.
 *
 * Las claves nunca se guardan en texto plano: se almacena
 * "pbkdf2$<iteraciones>$<sal hex>$<hash hex>".
 * Se usa PBKDF2WithHmacSHA1 porque está disponible desde API 10 (minSdk = 23).
 */
object Seguridad {

    private const val ALGORITMO = "PBKDF2WithHmacSHA1"
    private const val ITERACIONES = 10_000
    private const val BYTES_SAL = 16
    private const val BITS_HASH = 256
    private const val PREFIJO = "pbkdf2"

    const val LONGITUD_MINIMA_CLAVE = 6

    fun hashear(clave: String): String {
        val sal = ByteArray(BYTES_SAL).also { SecureRandom().nextBytes(it) }
        val hash = derivar(clave, sal, ITERACIONES)
        return "$PREFIJO\$$ITERACIONES\$${sal.aHex()}\$${hash.aHex()}"
    }

    fun verificar(clave: String, almacenado: String): Boolean {
        val partes = almacenado.split("$")
        if (partes.size != 4 || partes[0] != PREFIJO) return false
        val iteraciones = partes[1].toIntOrNull() ?: return false
        val sal = partes[2].desdeHex() ?: return false
        val esperado = partes[3].desdeHex() ?: return false
        val calculado = derivar(clave, sal, iteraciones)
        // Comparación en tiempo constante
        return MessageDigest.isEqual(esperado, calculado)
    }

    fun esHash(valor: String): Boolean = valor.startsWith("$PREFIJO\$")

    /** Devuelve un mensaje de error o null si la clave es aceptable. */
    fun validarClave(clave: String): String? = when {
        clave.length < LONGITUD_MINIMA_CLAVE ->
            "La contraseña debe tener al menos $LONGITUD_MINIMA_CLAVE caracteres"
        clave.none { it.isDigit() } || clave.none { it.isLetter() } ->
            "La contraseña debe combinar letras y números"
        else -> null
    }

    private fun derivar(clave: String, sal: ByteArray, iteraciones: Int): ByteArray {
        val spec = PBEKeySpec(clave.toCharArray(), sal, iteraciones, BITS_HASH)
        return try {
            SecretKeyFactory.getInstance(ALGORITMO).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.aHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.desdeHex(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { i -> substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        } catch (e: NumberFormatException) {
            null
        }
    }
}
