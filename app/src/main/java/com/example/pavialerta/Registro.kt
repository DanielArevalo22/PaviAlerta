package com.example.pavialerta

/**
 * Modelo de datos que representa un registro de la tabla "registros".
 */
data class Registro(
    val id: Long = 0,
    val cedula: String,
    val nombres: String,
    val apellidos: String,
    val edad: Int,
    val nacionalidad: String,
    val genero: String,
    val estadoCivil: String,
    val fechaNacimiento: String,
    val nivelIngles: Float,
    // MODULO 1: curso en el que está matriculado (null = sin matrícula)
    val cursoId: Long? = null
) {
    val nombreCompleto: String get() = "$nombres $apellidos"
}
