package com.example.pavialerta

/**
 * MODULO 1 - Roles y permisos diferenciados.
 *
 * Cada rol tiene un conjunto fijo de permisos. Las pantallas no preguntan
 * "¿es docente?", sino "¿tiene el permiso X?", de modo que cambiar lo que
 * puede hacer un rol solo requiere tocar este archivo.
 */
enum class Permiso {
    GESTIONAR_USUARIOS,
    GESTIONAR_ESTUDIANTES,
    GESTIONAR_CURSOS,
    GESTIONAR_MATERIAS,
    GESTIONAR_VINCULOS,
    IMPORTAR_DATOS,
    CONSULTAR_ESTUDIANTES,
    REGISTRAR_CALIFICACIONES,
    REGISTRAR_ASISTENCIA,
    REGISTRAR_TAREAS,
    VER_DASHBOARD_DOCENTE,
    VER_REPRESENTADOS,
    // MODULO 2: historial por estudiante filtrado por periodo (cada rol ve solo sus estudiantes)
    CONSULTAR_HISTORIAL
}

enum class Rol(
    val clave: String,
    val etiqueta: String,
    val permisos: Set<Permiso>
) {
    ADMINISTRADOR(
        DBHelper.ROL_ADMINISTRADOR,
        "Administrativo",
        Permiso.values().toSet() - Permiso.VER_REPRESENTADOS
    ),
    DOCENTE(
        DBHelper.ROL_DOCENTE,
        "Docente",
        setOf(
            Permiso.CONSULTAR_ESTUDIANTES,
            Permiso.REGISTRAR_CALIFICACIONES,
            Permiso.REGISTRAR_ASISTENCIA,
            Permiso.REGISTRAR_TAREAS,
            Permiso.VER_DASHBOARD_DOCENTE,
            Permiso.CONSULTAR_HISTORIAL
        )
    ),
    REPRESENTANTE(
        DBHelper.ROL_REPRESENTANTE,
        "Representante",
        setOf(Permiso.VER_REPRESENTADOS, Permiso.CONSULTAR_HISTORIAL)
    );

    fun tiene(permiso: Permiso): Boolean = permiso in permisos

    companion object {
        /** Roles que una persona puede elegir al crear su propia cuenta. */
        val AUTORREGISTRO = listOf(DOCENTE, REPRESENTANTE)

        fun desdeClave(clave: String?): Rol? =
            values().firstOrNull { it.clave.equals(clave?.trim(), ignoreCase = true) }
    }
}
