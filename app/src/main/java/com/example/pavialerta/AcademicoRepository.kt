package com.example.pavialerta

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteConstraintException
import android.database.sqlite.SQLiteDatabase
import com.example.pavialerta.DBHelper.Companion.COL_APELLIDOS
import com.example.pavialerta.DBHelper.Companion.COL_CEDULA
import com.example.pavialerta.DBHelper.Companion.COL_CODIGO
import com.example.pavialerta.DBHelper.Companion.COL_CURSO_ID
import com.example.pavialerta.DBHelper.Companion.COL_CURSO_PARALELO
import com.example.pavialerta.DBHelper.Companion.COL_CURSO_PERIODO
import com.example.pavialerta.DBHelper.Companion.COL_DOCENTE_ID
import com.example.pavialerta.DBHelper.Companion.COL_EDAD
import com.example.pavialerta.DBHelper.Companion.COL_ESTADO_CIVIL
import com.example.pavialerta.DBHelper.Companion.COL_ESTUDIANTE_ID
import com.example.pavialerta.DBHelper.Companion.COL_FECHA_NACIMIENTO
import com.example.pavialerta.DBHelper.Companion.COL_GENERO
import com.example.pavialerta.DBHelper.Companion.COL_ID
import com.example.pavialerta.DBHelper.Companion.COL_MATERIA_ID
import com.example.pavialerta.DBHelper.Companion.COL_NACIONALIDAD
import com.example.pavialerta.DBHelper.Companion.COL_NIVEL_INGLES
import com.example.pavialerta.DBHelper.Companion.COL_NOMBRE
import com.example.pavialerta.DBHelper.Companion.COL_NOMBRES
import com.example.pavialerta.DBHelper.Companion.COL_PARENTESCO
import com.example.pavialerta.DBHelper.Companion.COL_REPRESENTANTE_ID
import com.example.pavialerta.DBHelper.Companion.COL_USUARIO_ACTIVO
import com.example.pavialerta.DBHelper.Companion.COL_USUARIO_CEDULA
import com.example.pavialerta.DBHelper.Companion.COL_USUARIO_CLAVE
import com.example.pavialerta.DBHelper.Companion.COL_USUARIO_EMAIL
import com.example.pavialerta.DBHelper.Companion.COL_USUARIO_ID
import com.example.pavialerta.DBHelper.Companion.COL_USUARIO_NOMBRE
import com.example.pavialerta.DBHelper.Companion.COL_USUARIO_ROL
import com.example.pavialerta.DBHelper.Companion.ROL_ADMINISTRADOR
import com.example.pavialerta.DBHelper.Companion.ROL_REPRESENTANTE
import com.example.pavialerta.DBHelper.Companion.TABLE_ALERTAS
import com.example.pavialerta.DBHelper.Companion.TABLE_ASISTENCIAS
import com.example.pavialerta.DBHelper.Companion.TABLE_CALIFICACIONES
import com.example.pavialerta.DBHelper.Companion.TABLE_CURSOS
import com.example.pavialerta.DBHelper.Companion.TABLE_ESTUDIANTES
import com.example.pavialerta.DBHelper.Companion.TABLE_MATERIAS
import com.example.pavialerta.DBHelper.Companion.TABLE_TAREAS
import com.example.pavialerta.DBHelper.Companion.TABLE_USUARIOS
import com.example.pavialerta.DBHelper.Companion.TABLE_VINCULOS

/**
 * MODULO 1 - API de datos académicos centralizada sobre SQLite local.
 *
 * Es el punto único de acceso a usuarios, cursos, materias, matrículas y
 * vínculos representante-estudiante. Los demás módulos (calificaciones,
 * proyección, panel y notificaciones) deben consultar aquí "qué estudiantes
 * ve un usuario", "quiénes representan a un estudiante", etc., en lugar de
 * escribir SQL propio. Si en el futuro se migra a una BD remota, solo cambia
 * la implementación de esta clase.
 */
class AcademicoRepository(context: Context, nombreBd: String? = DBHelper.DB_NAME) {

    val dbHelper = DBHelper(context.applicationContext, nombreBd)

    private val db: SQLiteDatabase get() = dbHelper.writableDatabase

    // =====================================================================
    // USUARIOS, AUTENTICACIÓN Y ROLES
    // =====================================================================

    fun autenticar(email: String, clave: String): ResultadoLogin {
        val cursor = db.query(
            TABLE_USUARIOS, null, "$COL_USUARIO_EMAIL = ?",
            arrayOf(Validaciones.normalizarEmail(email)), null, null, null
        )
        cursor.use {
            if (!it.moveToFirst()) return ResultadoLogin.CredencialesInvalidas
            val hash = it.getString(it.getColumnIndexOrThrow(COL_USUARIO_CLAVE))
            if (!Seguridad.verificar(clave, hash)) return ResultadoLogin.CredencialesInvalidas
            val usuario = cursorAUsuario(it)
            if (!usuario.activo) return ResultadoLogin.CuentaInactiva
            return ResultadoLogin.Exito(usuario)
        }
    }

    fun registrarUsuario(
        email: String,
        clave: String,
        rol: Rol,
        nombre: String,
        cedula: String = ""
    ): Resultado<Long> {
        validarDatosUsuario(email, nombre, cedula)?.let { return Resultado.Error(it) }
        Seguridad.validarClave(clave)?.let { return Resultado.Error(it) }

        val valores = ContentValues().apply {
            put(COL_USUARIO_EMAIL, Validaciones.normalizarEmail(email))
            put(COL_USUARIO_CLAVE, Seguridad.hashear(clave))
            put(COL_USUARIO_ROL, rol.clave)
            put(COL_USUARIO_NOMBRE, nombre.trim())
            put(COL_USUARIO_CEDULA, cedula.trim())
            put(COL_USUARIO_ACTIVO, 1)
        }
        val id = db.insertWithOnConflict(TABLE_USUARIOS, null, valores, SQLiteDatabase.CONFLICT_IGNORE)
        return if (id > 0) Resultado.Exito(id)
        else Resultado.Error("Ya existe una cuenta con el correo ${valores.getAsString(COL_USUARIO_EMAIL)}")
    }

    fun actualizarUsuario(
        id: Long,
        email: String,
        nombre: String,
        cedula: String,
        rol: Rol,
        activo: Boolean
    ): Resultado<Unit> {
        validarDatosUsuario(email, nombre, cedula)?.let { return Resultado.Error(it) }
        val actual = obtenerUsuario(id) ?: return Resultado.Error("El usuario ya no existe")

        val dejaDeSerAdminActivo = actual.rolEnum == Rol.ADMINISTRADOR && actual.activo &&
            (rol != Rol.ADMINISTRADOR || !activo)
        if (dejaDeSerAdminActivo && contarAdministradoresActivos() <= 1) {
            return Resultado.Error("Debe existir al menos un administrador activo")
        }

        val valores = ContentValues().apply {
            put(COL_USUARIO_EMAIL, Validaciones.normalizarEmail(email))
            put(COL_USUARIO_NOMBRE, nombre.trim())
            put(COL_USUARIO_CEDULA, cedula.trim())
            put(COL_USUARIO_ROL, rol.clave)
            put(COL_USUARIO_ACTIVO, if (activo) 1 else 0)
        }
        return try {
            db.beginTransaction()
            try {
                db.update(TABLE_USUARIOS, valores, "$COL_USUARIO_ID = ?", arrayOf(id.toString()))
                limpiarAsignacionesPorCambioDeRol(id, actual.rolEnum, rol)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            Resultado.Exito(Unit)
        } catch (e: SQLiteConstraintException) {
            Resultado.Error("Ya existe otra cuenta con ese correo")
        }
    }

    fun cambiarClave(id: Long, nuevaClave: String): Resultado<Unit> {
        Seguridad.validarClave(nuevaClave)?.let { return Resultado.Error(it) }
        val valores = ContentValues().apply { put(COL_USUARIO_CLAVE, Seguridad.hashear(nuevaClave)) }
        val filas = db.update(TABLE_USUARIOS, valores, "$COL_USUARIO_ID = ?", arrayOf(id.toString()))
        return if (filas > 0) Resultado.Exito(Unit) else Resultado.Error("El usuario ya no existe")
    }

    fun eliminarUsuario(id: Long, idUsuarioActual: Long): Resultado<Unit> {
        if (id == idUsuarioActual) return Resultado.Error("No puede eliminar su propia cuenta")
        val usuario = obtenerUsuario(id) ?: return Resultado.Error("El usuario ya no existe")
        if (usuario.rolEnum == Rol.ADMINISTRADOR && usuario.activo && contarAdministradoresActivos() <= 1) {
            return Resultado.Error("Debe existir al menos un administrador activo")
        }
        db.beginTransaction()
        try {
            // Las materias quedan sin docente; los vínculos se borran por ON DELETE CASCADE
            db.execSQL(
                "UPDATE $TABLE_MATERIAS SET $COL_DOCENTE_ID = NULL WHERE $COL_DOCENTE_ID = ?",
                arrayOf(id)
            )
            db.delete(TABLE_USUARIOS, "$COL_USUARIO_ID = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return Resultado.Exito(Unit)
    }

    fun obtenerUsuario(id: Long): Usuario? =
        db.query(TABLE_USUARIOS, null, "$COL_USUARIO_ID = ?", arrayOf(id.toString()), null, null, null)
            .use { if (it.moveToFirst()) cursorAUsuario(it) else null }

    fun buscarUsuarioPorEmail(email: String): Usuario? =
        db.query(
            TABLE_USUARIOS, null, "$COL_USUARIO_EMAIL = ?",
            arrayOf(Validaciones.normalizarEmail(email)), null, null, null
        ).use { if (it.moveToFirst()) cursorAUsuario(it) else null }

    fun listarUsuarios(rol: Rol? = null, soloActivos: Boolean = false): List<Usuario> {
        val condiciones = mutableListOf<String>()
        val argumentos = mutableListOf<String>()
        if (rol != null) {
            condiciones += "$COL_USUARIO_ROL = ?"
            argumentos += rol.clave
        }
        if (soloActivos) condiciones += "$COL_USUARIO_ACTIVO = 1"
        return db.query(
            TABLE_USUARIOS, null,
            condiciones.joinToString(" AND ").ifEmpty { null },
            argumentos.toTypedArray().ifEmpty { null },
            null, null, "$COL_USUARIO_ROL, $COL_USUARIO_NOMBRE COLLATE NOCASE"
        ).use { c -> generateSequence { if (c.moveToNext()) cursorAUsuario(c) else null }.toList() }
    }

    private fun contarAdministradoresActivos(): Int = contar(
        "SELECT COUNT(*) FROM $TABLE_USUARIOS WHERE $COL_USUARIO_ROL = ? AND $COL_USUARIO_ACTIVO = 1",
        ROL_ADMINISTRADOR
    )

    /** Si un usuario cambia de rol, se retiran las asignaciones que ya no le corresponden. */
    private fun limpiarAsignacionesPorCambioDeRol(id: Long, anterior: Rol?, nuevo: Rol) {
        if (anterior == nuevo) return
        if (anterior == Rol.DOCENTE) {
            db.execSQL("UPDATE $TABLE_MATERIAS SET $COL_DOCENTE_ID = NULL WHERE $COL_DOCENTE_ID = ?", arrayOf(id))
        }
        if (anterior == Rol.REPRESENTANTE) {
            db.delete(TABLE_VINCULOS, "$COL_REPRESENTANTE_ID = ?", arrayOf(id.toString()))
        }
    }

    private fun validarDatosUsuario(email: String, nombre: String, cedula: String): String? = when {
        !Validaciones.esEmailValido(email) -> "Ingrese un correo electrónico válido"
        !Validaciones.esNombreValido(nombre) -> "Ingrese un nombre válido (solo letras)"
        cedula.isNotBlank() && !Validaciones.esCedulaValida(cedula) -> "La cédula debe tener 10 dígitos"
        else -> null
    }

    private fun cursorAUsuario(c: Cursor) = Usuario(
        id = c.getLong(c.getColumnIndexOrThrow(COL_USUARIO_ID)),
        email = c.getString(c.getColumnIndexOrThrow(COL_USUARIO_EMAIL)),
        nombre = c.getString(c.getColumnIndexOrThrow(COL_USUARIO_NOMBRE)) ?: "",
        cedula = c.getString(c.getColumnIndexOrThrow(COL_USUARIO_CEDULA)) ?: "",
        rol = c.getString(c.getColumnIndexOrThrow(COL_USUARIO_ROL)),
        activo = c.getInt(c.getColumnIndexOrThrow(COL_USUARIO_ACTIVO)) == 1
    )

    // =====================================================================
    // CURSOS Y MATRÍCULAS
    // =====================================================================

    fun listarCursos(): List<Curso> =
        db.query(TABLE_CURSOS, null, null, null, null, null, "$COL_PERIODO_ORDEN, $COL_CODIGO")
            .use { c -> generateSequence { if (c.moveToNext()) cursorACurso(c) else null }.toList() }

    fun obtenerCurso(id: Long): Curso? =
        db.query(TABLE_CURSOS, null, "$COL_ID = ?", arrayOf(id.toString()), null, null, null)
            .use { if (it.moveToFirst()) cursorACurso(it) else null }

    fun buscarCursoPorCodigo(codigo: String): Curso? =
        db.query(
            TABLE_CURSOS, null, "$COL_CODIGO = ?",
            arrayOf(Validaciones.normalizarCodigo(codigo)), null, null, null
        ).use { if (it.moveToFirst()) cursorACurso(it) else null }

    /** Inserta (id = 0) o actualiza un curso. Devuelve el id. */
    fun guardarCurso(curso: Curso): Resultado<Long> {
        val codigo = Validaciones.normalizarCodigo(curso.codigo)
        if (!Validaciones.esCodigoValido(codigo)) {
            return Resultado.Error("Código inválido: use 2-20 letras, números, - o _")
        }
        if (curso.nombre.isBlank()) return Resultado.Error("Ingrese el nombre del curso")

        val valores = ContentValues().apply {
            put(COL_CODIGO, codigo)
            put(COL_NOMBRE, curso.nombre.trim())
            put(COL_CURSO_PARALELO, curso.paralelo.trim().uppercase())
            put(COL_CURSO_PERIODO, curso.periodo.trim())
        }
        return guardarConCodigoUnico(TABLE_CURSOS, curso.id, valores, "curso", codigo)
    }

    fun eliminarCurso(id: Long): Resultado<Unit> {
        val materias = contar("SELECT COUNT(*) FROM $TABLE_MATERIAS WHERE $COL_CURSO_ID = ?", id.toString())
        if (materias > 0) {
            return Resultado.Error("El curso tiene $materias materia(s). Elimínelas o muévalas primero.")
        }
        db.beginTransaction()
        try {
            db.execSQL("UPDATE $TABLE_ESTUDIANTES SET $COL_CURSO_ID = NULL WHERE $COL_CURSO_ID = ?", arrayOf(id))
            db.delete(TABLE_CURSOS, "$COL_ID = ?", arrayOf(id.toString()))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return Resultado.Exito(Unit)
    }

    fun estudiantesDeCurso(cursoId: Long): List<Registro> =
        consultarEstudiantes("$COL_CURSO_ID = ?", arrayOf(cursoId.toString()))

    fun estudiantesSinCurso(): List<Registro> = consultarEstudiantes("$COL_CURSO_ID IS NULL", null)

    /** Matricula al estudiante en un curso (o lo retira si cursoId es null). */
    fun asignarCurso(estudianteId: Long, cursoId: Long?) {
        val valores = ContentValues().apply {
            if (cursoId == null) putNull(COL_CURSO_ID) else put(COL_CURSO_ID, cursoId)
        }
        db.update(TABLE_ESTUDIANTES, valores, "$COL_ID = ?", arrayOf(estudianteId.toString()))
    }

    fun contarEstudiantesPorCurso(): Map<Long, Int> =
        db.rawQuery(
            "SELECT $COL_CURSO_ID, COUNT(*) FROM $TABLE_ESTUDIANTES WHERE $COL_CURSO_ID IS NOT NULL GROUP BY $COL_CURSO_ID",
            null
        ).use { c -> generateSequence { if (c.moveToNext()) c.getLong(0) to c.getInt(1) else null }.toMap() }

    private fun cursorACurso(c: Cursor) = Curso(
        id = c.getLong(c.getColumnIndexOrThrow(COL_ID)),
        codigo = c.getString(c.getColumnIndexOrThrow(COL_CODIGO)),
        nombre = c.getString(c.getColumnIndexOrThrow(COL_NOMBRE)),
        paralelo = c.getString(c.getColumnIndexOrThrow(COL_CURSO_PARALELO)) ?: "",
        periodo = c.getString(c.getColumnIndexOrThrow(COL_CURSO_PERIODO)) ?: ""
    )

    // =====================================================================
    // ESTUDIANTES (complementa los métodos CRUD existentes de DBHelper)
    // =====================================================================

    fun listarEstudiantes(): List<Registro> = consultarEstudiantes(null, null)

    fun obtenerEstudiante(id: Long): Registro? =
        consultarEstudiantes("$COL_ID = ?", arrayOf(id.toString())).firstOrNull()

    /**
     * Inserta o actualiza (por cédula) un estudiante con su curso.
     * Usado por la importación masiva. Devuelve true si fue inserción nueva.
     */
    fun guardarEstudiante(estudiante: Registro): Boolean {
        val valores = ContentValues().apply {
            put(COL_NOMBRES, estudiante.nombres.trim())
            put(COL_APELLIDOS, estudiante.apellidos.trim())
            put(COL_EDAD, estudiante.edad)
            put(COL_NACIONALIDAD, estudiante.nacionalidad)
            put(COL_GENERO, estudiante.genero)
            put(COL_ESTADO_CIVIL, estudiante.estadoCivil)
            put(COL_FECHA_NACIMIENTO, estudiante.fechaNacimiento)
            put(COL_NIVEL_INGLES, estudiante.nivelIngles)
            if (estudiante.cursoId == null) putNull(COL_CURSO_ID) else put(COL_CURSO_ID, estudiante.cursoId)
        }
        val cedula = estudiante.cedula.trim()
        val filas = db.update(TABLE_ESTUDIANTES, valores, "$COL_CEDULA = ?", arrayOf(cedula))
        if (filas > 0) return false
        valores.put(COL_CEDULA, cedula)
        db.insertOrThrow(TABLE_ESTUDIANTES, null, valores)
        return true
    }

    private fun consultarEstudiantes(seleccion: String?, argumentos: Array<String>?): List<Registro> =
        db.query(
            TABLE_ESTUDIANTES, null, seleccion, argumentos, null, null,
            "$COL_APELLIDOS COLLATE NOCASE, $COL_NOMBRES COLLATE NOCASE"
        ).use { c -> generateSequence { if (c.moveToNext()) dbHelper.cursorToRegistro(c) else null }.toList() }

    // =====================================================================
    // MATERIAS Y ASIGNACIÓN DOCENTE
    // =====================================================================

    fun listarMaterias(cursoId: Long? = null, docenteId: Long? = null): List<Materia> {
        val condiciones = mutableListOf<String>()
        val argumentos = mutableListOf<String>()
        if (cursoId != null) {
            condiciones += "m.$COL_CURSO_ID = ?"
            argumentos += cursoId.toString()
        }
        if (docenteId != null) {
            condiciones += "m.$COL_DOCENTE_ID = ?"
            argumentos += docenteId.toString()
        }
        val where = if (condiciones.isEmpty()) "" else "WHERE " + condiciones.joinToString(" AND ")
        val sql = """
            SELECT m.$COL_ID, m.$COL_CODIGO, m.$COL_NOMBRE, m.$COL_CURSO_ID, m.$COL_DOCENTE_ID,
                   c.$COL_CODIGO AS curso_codigo, c.$COL_NOMBRE AS curso_nombre,
                   c.$COL_CURSO_PARALELO AS curso_paralelo, c.$COL_CURSO_PERIODO AS curso_periodo,
                   u.$COL_USUARIO_NOMBRE AS docente_nombre, u.$COL_USUARIO_EMAIL AS docente_email
            FROM $TABLE_MATERIAS m
            LEFT JOIN $TABLE_CURSOS c ON c.$COL_ID = m.$COL_CURSO_ID
            LEFT JOIN $TABLE_USUARIOS u ON u.$COL_USUARIO_ID = m.$COL_DOCENTE_ID
            $where
            ORDER BY c.$COL_CODIGO, m.$COL_NOMBRE COLLATE NOCASE
        """.trimIndent()
        return db.rawQuery(sql, argumentos.toTypedArray()).use { c ->
            generateSequence {
                if (!c.moveToNext()) return@generateSequence null
                val curso = Curso(
                    codigo = c.getString(c.getColumnIndexOrThrow("curso_codigo")) ?: "",
                    nombre = c.getString(c.getColumnIndexOrThrow("curso_nombre")) ?: "",
                    paralelo = c.getString(c.getColumnIndexOrThrow("curso_paralelo")) ?: "",
                    periodo = c.getString(c.getColumnIndexOrThrow("curso_periodo")) ?: ""
                )
                val iDocente = c.getColumnIndexOrThrow(COL_DOCENTE_ID)
                Materia(
                    id = c.getLong(c.getColumnIndexOrThrow(COL_ID)),
                    codigo = c.getString(c.getColumnIndexOrThrow(COL_CODIGO)),
                    nombre = c.getString(c.getColumnIndexOrThrow(COL_NOMBRE)),
                    cursoId = c.getLong(c.getColumnIndexOrThrow(COL_CURSO_ID)),
                    docenteId = if (c.isNull(iDocente)) null else c.getLong(iDocente),
                    cursoCodigo = curso.codigo,
                    cursoDescripcion = curso.descripcion,
                    docenteNombre = (c.getString(c.getColumnIndexOrThrow("docente_nombre")) ?: "")
                        .ifBlank { c.getString(c.getColumnIndexOrThrow("docente_email")) ?: "" }
                )
            }.toList()
        }
    }

    fun buscarMateriaPorCodigo(codigo: String): Materia? =
        listarMaterias().firstOrNull { it.codigo == Validaciones.normalizarCodigo(codigo) }

    fun guardarMateria(materia: Materia): Resultado<Long> {
        val codigo = Validaciones.normalizarCodigo(materia.codigo)
        if (!Validaciones.esCodigoValido(codigo)) {
            return Resultado.Error("Código inválido: use 2-20 letras, números, - o _")
        }
        if (materia.nombre.isBlank()) return Resultado.Error("Ingrese el nombre de la materia")
        if (obtenerCurso(materia.cursoId) == null) return Resultado.Error("Seleccione un curso válido")
        if (materia.docenteId != null && obtenerUsuario(materia.docenteId)?.rolEnum != Rol.DOCENTE) {
            return Resultado.Error("El usuario asignado no tiene rol docente")
        }
        val valores = ContentValues().apply {
            put(COL_CODIGO, codigo)
            put(COL_NOMBRE, materia.nombre.trim())
            put(COL_CURSO_ID, materia.cursoId)
            if (materia.docenteId == null) putNull(COL_DOCENTE_ID) else put(COL_DOCENTE_ID, materia.docenteId)
        }
        return guardarConCodigoUnico(TABLE_MATERIAS, materia.id, valores, "materia", codigo)
    }

    fun eliminarMateria(id: Long): Resultado<Unit> {
        val registros = contar("SELECT COUNT(*) FROM $TABLE_CALIFICACIONES WHERE $COL_MATERIA_ID = ?", id.toString()) +
            contar("SELECT COUNT(*) FROM $TABLE_TAREAS WHERE $COL_MATERIA_ID = ?", id.toString())
        if (registros > 0) {
            return Resultado.Error("La materia tiene $registros calificación(es)/tarea(s) registradas y no puede eliminarse")
        }
        db.delete(TABLE_MATERIAS, "$COL_ID = ?", arrayOf(id.toString()))
        return Resultado.Exito(Unit)
    }

    // =====================================================================
    // VÍNCULOS REPRESENTANTE - ESTUDIANTE
    // =====================================================================

    fun listarVinculos(representanteId: Long? = null, estudianteId: Long? = null): List<VinculoRepresentante> {
        val condiciones = mutableListOf<String>()
        val argumentos = mutableListOf<String>()
        if (representanteId != null) {
            condiciones += "v.$COL_REPRESENTANTE_ID = ?"
            argumentos += representanteId.toString()
        }
        if (estudianteId != null) {
            condiciones += "v.$COL_ESTUDIANTE_ID = ?"
            argumentos += estudianteId.toString()
        }
        val where = if (condiciones.isEmpty()) "" else "WHERE " + condiciones.joinToString(" AND ")
        val sql = """
            SELECT v.$COL_ID, v.$COL_REPRESENTANTE_ID, v.$COL_ESTUDIANTE_ID, v.$COL_PARENTESCO,
                   u.$COL_USUARIO_NOMBRE AS rep_nombre, u.$COL_USUARIO_EMAIL AS rep_email,
                   e.$COL_CEDULA AS est_cedula, e.$COL_NOMBRES || ' ' || e.$COL_APELLIDOS AS est_nombre
            FROM $TABLE_VINCULOS v
            JOIN $TABLE_USUARIOS u ON u.$COL_USUARIO_ID = v.$COL_REPRESENTANTE_ID
            JOIN $TABLE_ESTUDIANTES e ON e.$COL_ID = v.$COL_ESTUDIANTE_ID
            $where
            ORDER BY u.$COL_USUARIO_NOMBRE COLLATE NOCASE, e.$COL_APELLIDOS COLLATE NOCASE
        """.trimIndent()
        return db.rawQuery(sql, argumentos.toTypedArray()).use { c ->
            generateSequence {
                if (!c.moveToNext()) return@generateSequence null
                VinculoRepresentante(
                    id = c.getLong(0),
                    representanteId = c.getLong(1),
                    estudianteId = c.getLong(2),
                    parentesco = c.getString(3),
                    representanteNombre = c.getString(4) ?: "",
                    representanteEmail = c.getString(5) ?: "",
                    estudianteCedula = c.getString(6) ?: "",
                    estudianteNombre = c.getString(7) ?: ""
                )
            }.toList()
        }
    }

    /** Crea el vínculo o actualiza el parentesco si ya existía. Devuelve true si era nuevo. */
    fun vincular(representanteId: Long, estudianteId: Long, parentesco: String): Resultado<Boolean> {
        val representante = obtenerUsuario(representanteId)
            ?: return Resultado.Error("El representante no existe")
        if (representante.rol != ROL_REPRESENTANTE) {
            return Resultado.Error("${representante.email} no tiene rol de representante")
        }
        if (obtenerEstudiante(estudianteId) == null) return Resultado.Error("El estudiante no existe")
        val texto = parentesco.trim().ifBlank { "Otro" }

        val valores = ContentValues().apply { put(COL_PARENTESCO, texto) }
        val filas = db.update(
            TABLE_VINCULOS, valores,
            "$COL_REPRESENTANTE_ID = ? AND $COL_ESTUDIANTE_ID = ?",
            arrayOf(representanteId.toString(), estudianteId.toString())
        )
        if (filas > 0) return Resultado.Exito(false)
        valores.put(COL_REPRESENTANTE_ID, representanteId)
        valores.put(COL_ESTUDIANTE_ID, estudianteId)
        db.insertOrThrow(TABLE_VINCULOS, null, valores)
        return Resultado.Exito(true)
    }

    fun desvincular(vinculoId: Long) {
        db.delete(TABLE_VINCULOS, "$COL_ID = ?", arrayOf(vinculoId.toString()))
    }

    // =====================================================================
    // API PARA LOS DEMÁS MÓDULOS
    // =====================================================================

    /** Estudiantes matriculados en los cursos donde el docente dicta alguna materia. */
    fun estudiantesDeDocente(docenteId: Long): List<Registro> = consultarEstudiantes(
        "$COL_CURSO_ID IN (SELECT $COL_CURSO_ID FROM $TABLE_MATERIAS WHERE $COL_DOCENTE_ID = ?)",
        arrayOf(docenteId.toString())
    )

    fun estudiantesDeRepresentante(representanteId: Long): List<Registro> = consultarEstudiantes(
        "$COL_ID IN (SELECT $COL_ESTUDIANTE_ID FROM $TABLE_VINCULOS WHERE $COL_REPRESENTANTE_ID = ?)",
        arrayOf(representanteId.toString())
    )

    /** Representantes a notificar sobre un estudiante (usado por el módulo de notificaciones). */
    fun representantesDeEstudiante(estudianteId: Long): List<Usuario> =
        listarVinculos(estudianteId = estudianteId)
            .mapNotNull { obtenerUsuario(it.representanteId) }
            .filter { it.activo }

    /** Materias que cursa un estudiante (las de su curso). */
    fun materiasDeEstudiante(estudianteId: Long): List<Materia> {
        val cursoId = obtenerEstudiante(estudianteId)?.cursoId ?: return emptyList()
        return listarMaterias(cursoId = cursoId)
    }

    /**
     * Regla central de visibilidad por rol:
     *  - Administrador: todos los estudiantes.
     *  - Docente: estudiantes de los cursos donde dicta clases.
     *  - Representante: solo sus representados.
     */
    fun estudiantesVisiblesPara(usuario: Usuario): List<Registro> = when (usuario.rolEnum) {
        Rol.ADMINISTRADOR -> listarEstudiantes()
        Rol.DOCENTE -> estudiantesDeDocente(usuario.id)
        Rol.REPRESENTANTE -> estudiantesDeRepresentante(usuario.id)
        null -> emptyList()
    }

    fun resumenInstitucional() = ResumenInstitucional(
        usuarios = contar("SELECT COUNT(*) FROM $TABLE_USUARIOS"),
        estudiantes = contar("SELECT COUNT(*) FROM $TABLE_ESTUDIANTES"),
        cursos = contar("SELECT COUNT(*) FROM $TABLE_CURSOS"),
        materias = contar("SELECT COUNT(*) FROM $TABLE_MATERIAS"),
        vinculos = contar("SELECT COUNT(*) FROM $TABLE_VINCULOS"),
        estudiantesSinCurso = contar("SELECT COUNT(*) FROM $TABLE_ESTUDIANTES WHERE $COL_CURSO_ID IS NULL")
    )

    fun resumenEstudiante(estudianteId: Long): ResumenEstudiante? {
        val estudiante = obtenerEstudiante(estudianteId) ?: return null
        val id = estudianteId.toString()
        val promedio = db.rawQuery(
            "SELECT AVG($COL_CALIFICACION_VALOR), COUNT(*) FROM $TABLE_CALIFICACIONES WHERE $COL_ESTUDIANTE_ID = ?",
            arrayOf(id)
        ).use { c ->
            c.moveToFirst()
            (if (c.isNull(0)) null else c.getDouble(0)) to c.getInt(1)
        }
        return ResumenEstudiante(
            estudiante = estudiante,
            curso = estudiante.cursoId?.let { obtenerCurso(it) },
            materias = estudiante.cursoId?.let { listarMaterias(cursoId = it) } ?: emptyList(),
            promedioActual = promedio.first,
            totalCalificaciones = promedio.second,
            inasistencias = contar(
                "SELECT COUNT(*) FROM $TABLE_ASISTENCIAS WHERE $COL_ESTUDIANTE_ID = ? AND presente = 0", id
            ),
            inasistenciasJustificadas = contar(
                "SELECT COUNT(*) FROM $TABLE_ASISTENCIAS WHERE $COL_ESTUDIANTE_ID = ? AND presente = 0 AND justificada = 1", id
            ),
            tareasPendientes = contar(
                "SELECT COUNT(*) FROM $TABLE_TAREAS WHERE $COL_ESTUDIANTE_ID = ? AND estado = ?",
                id, DBHelper.ESTADO_TAREA_PENDIENTE
            ),
            tareasAtrasadas = contar(
                "SELECT COUNT(*) FROM $TABLE_TAREAS WHERE $COL_ESTUDIANTE_ID = ? AND estado = ?",
                id, DBHelper.ESTADO_TAREA_ATRASADA
            ),
            alertasActivas = contar(
                "SELECT COUNT(*) FROM $TABLE_ALERTAS WHERE $COL_ESTUDIANTE_ID = ? AND resuelta = 0", id
            )
        )
    }

    // =====================================================================
    // MODULO 2 - REGISTRO DE CALIFICACIONES, ASISTENCIA Y TAREAS
    // =====================================================================

    /**
     * Materias en las que un usuario puede registrar notas o tareas a un estudiante:
     * las del curso del estudiante; el docente, solo las que él dicta.
     */
    fun materiasRegistrablesPara(usuario: Usuario, estudiante: Registro): List<Materia> {
        val cursoId = estudiante.cursoId ?: return emptyList()
        val delCurso = listarMaterias(cursoId = cursoId)
        return when (usuario.rolEnum) {
            Rol.ADMINISTRADOR -> delCurso
            Rol.DOCENTE -> delCurso.filter { it.docenteId == usuario.id }
            else -> emptyList()
        }
    }

    /** ¿Puede el usuario modificar un registro de esta materia? (docente: solo las suyas) */
    fun puedeEditarMateria(usuario: Usuario, materiaId: Long): Boolean = when (usuario.rolEnum) {
        Rol.ADMINISTRADOR -> true
        Rol.DOCENTE -> listarMaterias(docenteId = usuario.id).any { it.id == materiaId }
        else -> false
    }

    /**
     * Registra la asistencia de un día. Si ese día ya tenía registro, lo corrige
     * en lugar de duplicarlo. Devuelve true si se creó, false si se actualizó.
     */
    fun registrarAsistencia(estudianteId: Long, fecha: String, presente: Boolean, justificada: Boolean): Resultado<Boolean> {
        (RegistroAcademico.validarFechaPasada(fecha) as? Resultado.Error)?.let { return it }
        val existente = dbHelper.buscarAsistencia(estudianteId, fecha.trim())
        return if (existente != null) {
            dbHelper.actualizarAsistencia(existente.id, presente, justificada)
            Resultado.Exito(false)
        } else {
            val id = dbHelper.insertarAsistencia(estudianteId, fecha.trim(), presente, presente.not() && justificada)
            if (id > 0) Resultado.Exito(true) else Resultado.Error("No se pudo registrar la asistencia")
        }
    }

    /** Pasa a "atrasada" las tareas pendientes cuya fecha de entrega ya pasó. Devuelve cuántas cambió. */
    fun actualizarTareasVencidas(estudianteId: Long): Int {
        val vencidas = RegistroAcademico.tareasVencidas(dbHelper.listarTareasPorEstudiante(estudianteId))
        if (vencidas.isEmpty()) return 0
        enTransaccion {
            vencidas.forEach { dbHelper.actualizarEstadoTarea(it.id, DBHelper.ESTADO_TAREA_ATRASADA, it.calificacion) }
        }
        return vencidas.size
    }

    /**
     * Historial del estudiante filtrado por periodo. El docente solo ve las notas y
     * tareas de sus materias; la asistencia es general del estudiante.
     */
    fun historial(usuario: Usuario, estudianteId: Long, filtro: RegistroAcademico.FiltroHistorial): RegistroAcademico.Historial {
        actualizarTareasVencidas(estudianteId)
        val materias = if (usuario.rolEnum == Rol.DOCENTE) {
            listarMaterias(docenteId = usuario.id).map { it.id }.toSet()
        } else {
            null
        }
        return RegistroAcademico.filtrarHistorial(
            dbHelper.listarCalificacionesPorEstudiante(estudianteId),
            dbHelper.listarAsistenciasPorEstudiante(estudianteId),
            dbHelper.listarTareasPorEstudiante(estudianteId),
            filtro.copy(materias = materias)
        )
    }

    // =====================================================================
    // UTILIDADES
    // =====================================================================

    /** Ejecuta un bloque en una sola transacción (todo o nada). */
    fun <T> enTransaccion(bloque: () -> T): T {
        db.beginTransaction()
        try {
            val resultado = bloque()
            db.setTransactionSuccessful()
            return resultado
        } finally {
            db.endTransaction()
        }
    }

    private fun guardarConCodigoUnico(
        tabla: String,
        id: Long,
        valores: ContentValues,
        entidad: String,
        codigo: String
    ): Resultado<Long> = try {
        if (id == 0L) {
            Resultado.Exito(db.insertOrThrow(tabla, null, valores))
        } else {
            db.update(tabla, valores, "$COL_ID = ?", arrayOf(id.toString()))
            Resultado.Exito(id)
        }
    } catch (e: SQLiteConstraintException) {
        Resultado.Error("Ya existe un/a $entidad con el código $codigo")
    }

    private fun contar(sql: String, vararg argumentos: String): Int =
        db.rawQuery(sql, argumentos).use { if (it.moveToFirst()) it.getInt(0) else 0 }

    private companion object {
        const val COL_CALIFICACION_VALOR = DBHelper.COL_CALIFICACION
        const val COL_PERIODO_ORDEN = "$COL_CURSO_PERIODO DESC"
    }
}
