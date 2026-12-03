package com.example.pavialerta

/**
 * Modelo de datos que representa un usuario del sistema
 * con su rol (administrador, docente o representante).
 * La contraseña no viaja en el modelo: solo existe como hash en la BD.
 */
data class Usuario(
    val id: Long = 0,
    val email: String,
    val nombre: String = "",
    val cedula: String = "",
    val rol: String,
    val activo: Boolean = true
) {
    val rolEnum: Rol? get() = Rol.desdeClave(rol)
    val nombreVisible: String get() = nombre.ifBlank { email }
}
