package com.example.pavialerta

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Clase encargada de gestionar la base de datos SQLite del proyecto.
 * Crea las tablas del modelo academico (usuarios, estudiantes, cursos y materias)
 * junto con las tablas de calificaciones, asistencias y tareas, y ofrece los
 * metodos CRUD que alimentaran a los demas modulos.
 */
class DBHelper(
    context: Context,
    // Las pruebas usan otro archivo o null (BD en memoria) para no tocar los datos reales
    nombreBd: String? = DB_NAME
) : SQLiteOpenHelper(
    context,
    nombreBd,
    null,
    DB_VERSION
) {

    companion object {
        const val DB_NAME = "pavialerta.db"
        const val DB_VERSION = 6

        const val TABLE_USUARIOS = "usuarios"
        const val TABLE_ESTUDIANTES = "estudiantes"
        const val TABLE_CURSOS = "cursos"
        const val TABLE_MATERIAS = "materias"
        const val TABLE_CALIFICACIONES = "calificaciones"
        const val TABLE_ASISTENCIAS = "asistencias"
        const val TABLE_TAREAS = "tareas"
        const val TABLE_ALERTAS = "alertas"
        const val TABLE_VINCULOS = "representante_estudiante"

        const val COL_USUARIO_ID = "id"
        const val COL_USUARIO_EMAIL = "email"
        const val COL_USUARIO_CLAVE = "clave"
        const val COL_USUARIO_ROL = "rol"
        const val COL_USUARIO_NOMBRE = "nombre"
        const val COL_USUARIO_CEDULA = "cedula"
        const val COL_USUARIO_ACTIVO = "activo"

        // MODULO 1: cursos, materias y vinculos
        const val COL_CODIGO = "codigo"
        const val COL_NOMBRE = "nombre"
        const val COL_CURSO_PARALELO = "paralelo"
        const val COL_CURSO_PERIODO = "periodo"
        const val COL_CURSO_ID = "curso_id"
        const val COL_DOCENTE_ID = "docente_id"
        const val COL_REPRESENTANTE_ID = "representante_id"
        const val COL_PARENTESCO = "parentesco"

        // Cuenta inicial creada en la primera instalacion (cambiar la clave tras ingresar)
        const val ADMIN_EMAIL_INICIAL = "admin@pavialerta.com"
        const val ADMIN_CLAVE_INICIAL = "Admin2026"

        const val COL_ID = "id"
        const val COL_CEDULA = "cedula"
        const val COL_NOMBRES = "nombres"
        const val COL_APELLIDOS = "apellidos"
        const val COL_EDAD = "edad"
        const val COL_NACIONALIDAD = "nacionalidad"
        const val COL_GENERO = "genero"
        const val COL_ESTADO_CIVIL = "estado_civil"
        const val COL_FECHA_NACIMIENTO = "fecha_nacimiento"
        const val COL_NIVEL_INGLES = "nivel_ingles"

        const val COL_ESTUDIANTE_ID = "estudiante_id"
        const val COL_MATERIA_ID = "materia_id"
        const val COL_PARCIAL = "parcial"
        const val COL_TIPO_EVALUACION = "tipo_evaluacion"
        const val COL_CALIFICACION = "calificacion"
        const val COL_FECHA = "fecha"

        const val COL_PRESENTE = "presente"
        const val COL_JUSTIFICADA = "justificada"

        const val COL_TAR_ESTADO = "estado"
        const val COL_TAR_DESCRIPCION = "descripcion"
        const val COL_TAR_FECHA_ENTREGA = "fecha_entrega"
        const val COL_TAR_CALIFICACION = "calificacion"
        const val COL_TAR_ESTUDIANTE_ID = "estudiante_id"
        const val COL_TAR_MATERIA_ID = "materia_id"
        const val COL_TAR_ID = "id"

        const val COL_ALERTA_ID = "id"
        const val COL_ALERTA_ESTUDIANTE_ID = "estudiante_id"
        const val COL_ALERTA_MATERIA_ID = "materia_id"
        const val COL_ALERTA_NIVEL = "nivel"
        const val COL_ALERTA_PROMEDIO_PROYECTADO = "promedio_proyectado"
        const val COL_ALERTA_MENSAJE = "mensaje"
        const val COL_ALERTA_FECHA = "fecha"
        const val COL_ALERTA_LEIDA = "leida"

        // MODULO 5: tipo de alerta y si la situación ya se superó
        const val COL_ALERTA_TIPO = "tipo"
        const val COL_ALERTA_RESUELTA = "resuelta"

        const val ROL_ADMINISTRADOR = "administrador"
        const val ROL_DOCENTE = "docente"
        const val ROL_REPRESENTANTE = "representante"

        const val ESTADO_TAREA_ENTREGADA = "entregada"
        const val ESTADO_TAREA_PENDIENTE = "pendiente"
        const val ESTADO_TAREA_ATRASADA = "atrasada"

        // Usuarios demo sembrados en el primer acceso (Módulo 1 - datos de ejemplo)
        const val DEMO_DOCENTE_1_EMAIL = "laura.ruiz@escuela.edu.ec"
        const val DEMO_DOCENTE_1_CLAVE = "Docente2026"
        const val DEMO_DOCENTE_2_EMAIL = "jorge.vera@escuela.edu.ec"
        const val DEMO_DOCENTE_2_CLAVE = "Docente2026"
        const val DEMO_REPRESENTANTE_1_EMAIL = "rosa.mendez@correo.com"
        const val DEMO_REPRESENTANTE_1_CLAVE = "Familia2026"
        const val DEMO_REPRESENTANTE_2_EMAIL = "carlos.perez@correo.com"
        const val DEMO_REPRESENTANTE_2_CLAVE = "Familia2026"
    }

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        // Activa ON DELETE CASCADE de la tabla de vínculos representante-estudiante
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        // ---------- TABLA USUARIOS (MODULO 1) ----------
        db.execSQL(
            """
            CREATE TABLE $TABLE_USUARIOS (
                $COL_USUARIO_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_USUARIO_EMAIL TEXT NOT NULL UNIQUE,
                $COL_USUARIO_CLAVE TEXT NOT NULL,
                $COL_USUARIO_ROL TEXT NOT NULL,
                $COL_USUARIO_NOMBRE TEXT NOT NULL DEFAULT '',
                $COL_USUARIO_CEDULA TEXT NOT NULL DEFAULT '',
                $COL_USUARIO_ACTIVO INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )

        // ---------- TABLA CURSOS (MODULO 1) ----------
        db.execSQL(
            """
            CREATE TABLE $TABLE_CURSOS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_CODIGO TEXT NOT NULL UNIQUE,
                $COL_NOMBRE TEXT NOT NULL,
                $COL_CURSO_PARALELO TEXT NOT NULL DEFAULT '',
                $COL_CURSO_PERIODO TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )

        // ---------- TABLA ESTUDIANTES ----------
        db.execSQL(
            """
            CREATE TABLE $TABLE_ESTUDIANTES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_CEDULA TEXT NOT NULL UNIQUE,
                $COL_NOMBRES TEXT NOT NULL,
                $COL_APELLIDOS TEXT NOT NULL,
                $COL_EDAD INTEGER NOT NULL,
                $COL_NACIONALIDAD TEXT NOT NULL,
                $COL_GENERO TEXT NOT NULL,
                $COL_ESTADO_CIVIL TEXT NOT NULL,
                $COL_FECHA_NACIMIENTO TEXT NOT NULL,
                $COL_NIVEL_INGLES REAL NOT NULL,
                $COL_CURSO_ID INTEGER
            )
            """.trimIndent()
        )

        // ---------- TABLA MATERIAS (MODULO 1) ----------
        db.execSQL(
            """
            CREATE TABLE $TABLE_MATERIAS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_CODIGO TEXT NOT NULL UNIQUE,
                $COL_NOMBRE TEXT NOT NULL,
                $COL_CURSO_ID INTEGER NOT NULL,
                $COL_DOCENTE_ID INTEGER
            )
            """.trimIndent()
        )

        crearTablaVinculos(db)

        // ---------- TABLA CALIFICACIONES ----------
        db.execSQL(
            """
            CREATE TABLE $TABLE_CALIFICACIONES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_ESTUDIANTE_ID INTEGER NOT NULL,
                $COL_MATERIA_ID INTEGER NOT NULL,
                $COL_PARCIAL INTEGER NOT NULL,
                $COL_TIPO_EVALUACION TEXT NOT NULL,
                $COL_CALIFICACION REAL NOT NULL,
                $COL_FECHA TEXT NOT NULL
            )
            """.trimIndent()
        )

        // ---------- TABLA ASISTENCIAS ----------
        db.execSQL(
            """
            CREATE TABLE $TABLE_ASISTENCIAS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_ESTUDIANTE_ID INTEGER NOT NULL,
                $COL_FECHA TEXT NOT NULL,
                $COL_PRESENTE INTEGER NOT NULL,
                $COL_JUSTIFICADA INTEGER NOT NULL
            )
            """.trimIndent()
        )

        crearTablaTareas(db, TABLE_TAREAS)
        crearTablaAlertas(db)
        sembrarAdministrador(db)
        sembrarUsuariosDemo(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 3) {
            listOf(
                TABLE_VINCULOS, TABLE_ALERTAS, TABLE_ESTUDIANTES, TABLE_USUARIOS,
                TABLE_CURSOS, TABLE_MATERIAS, TABLE_CALIFICACIONES,
                TABLE_ASISTENCIAS, TABLE_TAREAS
            ).forEach { db.execSQL("DROP TABLE IF EXISTS $it") }
            onCreate(db)
            return
        }
        if (oldVersion < 4) {
            crearTablaAlertas(db)
        }
        if (oldVersion < 5) {
            migrarAVersion5(db)
        }
        if (oldVersion < 6) {
            // MODULO 5: si se vino de v3, crearTablaAlertas ya creó estas columnas
            agregarColumnaSiFalta(db, TABLE_ALERTAS, COL_ALERTA_TIPO, "TEXT NOT NULL DEFAULT 'riesgo'")
            agregarColumnaSiFalta(db, TABLE_ALERTAS, COL_ALERTA_RESUELTA, "INTEGER NOT NULL DEFAULT 0")
        }
    }

    private fun agregarColumnaSiFalta(db: SQLiteDatabase, tabla: String, columna: String, definicion: String) {
        val existe = db.rawQuery("PRAGMA table_info($tabla)", null).use { c ->
            generateSequence { if (c.moveToNext()) c.getString(c.getColumnIndexOrThrow("name")) else null }
                .any { it == columna }
        }
        if (!existe) db.execSQL("ALTER TABLE $tabla ADD COLUMN $columna $definicion")
    }

    /**
     * v4 -> v5 (MODULO 1). Conserva todos los datos existentes:
     *  - usuarios: nombre, cédula, estado activo y claves hasheadas.
     *  - cursos/materias: código único, paralelo, periodo y docente asignado.
     *  - estudiantes: curso en el que está matriculado.
     *  - nueva tabla de vínculos representante-estudiante.
     *  - tareas: la calificación pasa a ser opcional (antes NOT NULL y fallaba con null).
     */
    private fun migrarAVersion5(db: SQLiteDatabase) {
        db.execSQL("ALTER TABLE $TABLE_USUARIOS ADD COLUMN $COL_USUARIO_NOMBRE TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE $TABLE_USUARIOS ADD COLUMN $COL_USUARIO_CEDULA TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE $TABLE_USUARIOS ADD COLUMN $COL_USUARIO_ACTIVO INTEGER NOT NULL DEFAULT 1")
        db.execSQL("UPDATE $TABLE_USUARIOS SET $COL_USUARIO_EMAIL = LOWER(TRIM($COL_USUARIO_EMAIL))")
        hashearClavesEnTextoPlano(db)

        db.execSQL("ALTER TABLE $TABLE_CURSOS ADD COLUMN $COL_CODIGO TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE $TABLE_CURSOS ADD COLUMN $COL_CURSO_PARALELO TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE $TABLE_CURSOS ADD COLUMN $COL_CURSO_PERIODO TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE $TABLE_CURSOS SET $COL_CODIGO = 'CUR-' || $COL_ID")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_cursos_codigo ON $TABLE_CURSOS($COL_CODIGO)")

        db.execSQL("ALTER TABLE $TABLE_MATERIAS ADD COLUMN $COL_CODIGO TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE $TABLE_MATERIAS ADD COLUMN $COL_DOCENTE_ID INTEGER")
        db.execSQL("UPDATE $TABLE_MATERIAS SET $COL_CODIGO = 'MAT-' || $COL_ID")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_materias_codigo ON $TABLE_MATERIAS($COL_CODIGO)")

        db.execSQL("ALTER TABLE $TABLE_ESTUDIANTES ADD COLUMN $COL_CURSO_ID INTEGER")

        crearTablaVinculos(db)

        crearTablaTareas(db, "tareas_v5")
        db.execSQL(
            """
            INSERT INTO tareas_v5 (id, $COL_TAR_ESTUDIANTE_ID, $COL_TAR_MATERIA_ID,
                $COL_TAR_DESCRIPCION, $COL_TAR_ESTADO, $COL_TAR_FECHA_ENTREGA, $COL_TAR_CALIFICACION)
            SELECT id, $COL_TAR_ESTUDIANTE_ID, $COL_TAR_MATERIA_ID,
                $COL_TAR_DESCRIPCION, $COL_TAR_ESTADO, $COL_TAR_FECHA_ENTREGA, $COL_TAR_CALIFICACION
            FROM $TABLE_TAREAS
            """.trimIndent()
        )
        db.execSQL("DROP TABLE $TABLE_TAREAS")
        db.execSQL("ALTER TABLE tareas_v5 RENAME TO $TABLE_TAREAS")

        sembrarAdministrador(db)
        sembrarUsuariosDemo(db)
    }

    private fun crearTablaVinculos(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_VINCULOS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_REPRESENTANTE_ID INTEGER NOT NULL
                    REFERENCES $TABLE_USUARIOS($COL_USUARIO_ID) ON DELETE CASCADE,
                $COL_ESTUDIANTE_ID INTEGER NOT NULL
                    REFERENCES $TABLE_ESTUDIANTES($COL_ID) ON DELETE CASCADE,
                $COL_PARENTESCO TEXT NOT NULL,
                UNIQUE($COL_REPRESENTANTE_ID, $COL_ESTUDIANTE_ID)
            )
            """.trimIndent()
        )
    }

    private fun crearTablaTareas(db: SQLiteDatabase, nombreTabla: String) {
        db.execSQL(
            """
            CREATE TABLE $nombreTabla (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TAR_ESTUDIANTE_ID INTEGER NOT NULL,
                $COL_TAR_MATERIA_ID INTEGER NOT NULL,
                $COL_TAR_DESCRIPCION TEXT NOT NULL,
                $COL_TAR_ESTADO TEXT NOT NULL,
                $COL_TAR_FECHA_ENTREGA TEXT NOT NULL,
                $COL_TAR_CALIFICACION REAL
            )
            """.trimIndent()
        )
    }

    private fun crearTablaAlertas(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_ALERTAS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_ALERTA_ESTUDIANTE_ID INTEGER NOT NULL,
                $COL_ALERTA_MATERIA_ID INTEGER NOT NULL,
                $COL_ALERTA_NIVEL TEXT NOT NULL,
                $COL_ALERTA_PROMEDIO_PROYECTADO REAL NOT NULL,
                $COL_ALERTA_MENSAJE TEXT NOT NULL,
                $COL_ALERTA_FECHA TEXT NOT NULL,
                $COL_ALERTA_LEIDA INTEGER NOT NULL DEFAULT 0,
                $COL_ALERTA_TIPO TEXT NOT NULL DEFAULT 'riesgo',
                $COL_ALERTA_RESUELTA INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    private fun hashearClavesEnTextoPlano(db: SQLiteDatabase) {
        val cursor = db.query(
            TABLE_USUARIOS, arrayOf(COL_USUARIO_ID, COL_USUARIO_CLAVE),
            null, null, null, null, null
        )
        cursor.use {
            while (it.moveToNext()) {
                val clave = it.getString(1)
                if (!Seguridad.esHash(clave)) {
                    val valores = ContentValues().apply {
                        put(COL_USUARIO_CLAVE, Seguridad.hashear(clave))
                    }
                    db.update(TABLE_USUARIOS, valores, "$COL_USUARIO_ID = ?", arrayOf(it.getLong(0).toString()))
                }
            }
        }
    }

    /**
     * Garantiza que exista al menos un administrador activo para poder entrar
     * a la aplicación la primera vez. Debe cambiarse la clave tras el primer acceso.
     */
    private fun sembrarAdministrador(db: SQLiteDatabase) {
        val existe = db.rawQuery(
            "SELECT 1 FROM $TABLE_USUARIOS WHERE $COL_USUARIO_ROL = ? AND $COL_USUARIO_ACTIVO = 1 LIMIT 1",
            arrayOf(ROL_ADMINISTRADOR)
        ).use { it.moveToFirst() }
        if (existe) return

        val valores = ContentValues().apply {
            put(COL_USUARIO_EMAIL, ADMIN_EMAIL_INICIAL)
            put(COL_USUARIO_CLAVE, Seguridad.hashear(ADMIN_CLAVE_INICIAL))
            put(COL_USUARIO_ROL, ROL_ADMINISTRADOR)
            put(COL_USUARIO_NOMBRE, "Administrador PaviAlerta")
            put(COL_USUARIO_ACTIVO, 1)
        }
        // Si el correo ya existe (p. ej. cuenta inactiva) se reactiva como administrador
        if (db.insertWithOnConflict(TABLE_USUARIOS, null, valores, SQLiteDatabase.CONFLICT_IGNORE) == -1L) {
            db.update(TABLE_USUARIOS, valores, "$COL_USUARIO_EMAIL = ?", arrayOf(ADMIN_EMAIL_INICIAL))
        }
    }

    /**
     * Garantiza que existan los usuarios demo (docentes y representantes) para el primer
     * acceso, igual que el administrador. Inserta solo los que aún no existen (por email).
     * Deben cambiarse las claves tras el primer acceso.
     */
    private fun sembrarUsuariosDemo(db: SQLiteDatabase) {
        val usuariosDemo = listOf(
            listOf(DEMO_DOCENTE_1_EMAIL, DEMO_DOCENTE_1_CLAVE, ROL_DOCENTE, "Laura Ruiz", "0912345678"),
            listOf(DEMO_DOCENTE_2_EMAIL, DEMO_DOCENTE_2_CLAVE, ROL_DOCENTE, "Jorge Vera", "0923456781"),
            listOf(DEMO_REPRESENTANTE_1_EMAIL, DEMO_REPRESENTANTE_1_CLAVE, ROL_REPRESENTANTE, "Rosa Mendez", "0934567812"),
            listOf(DEMO_REPRESENTANTE_2_EMAIL, DEMO_REPRESENTANTE_2_CLAVE, ROL_REPRESENTANTE, "Carlos Perez", "0945678123")
        )
        usuariosDemo.forEach { fila ->
            val email = fila[0]
            val existe = db.rawQuery(
                "SELECT 1 FROM $TABLE_USUARIOS WHERE $COL_USUARIO_EMAIL = ? LIMIT 1",
                arrayOf(email)
            ).use { it.moveToFirst() }
            if (existe) return@forEach

            val valores = ContentValues().apply {
                put(COL_USUARIO_EMAIL, email)
                put(COL_USUARIO_CLAVE, Seguridad.hashear(fila[1] as String))
                put(COL_USUARIO_ROL, fila[2] as String)
                put(COL_USUARIO_NOMBRE, fila[3] as String)
                put(COL_USUARIO_CEDULA, fila[4] as String)
                put(COL_USUARIO_ACTIVO, 1)
            }
            db.insert(TABLE_USUARIOS, null, valores)
        }
    }

    // ---------- ESTUDIANTES (ANTES "REGISTROS") ----------

    fun insertarEstudiante(
        cedula: String,
        nombres: String,
        apellidos: String,
        edad: Int,
        nacionalidad: String,
        genero: String,
        estadoCivil: String,
        fechaNacimiento: String,
        nivelIngles: Float
    ): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_CEDULA, cedula)
            put(COL_NOMBRES, nombres)
            put(COL_APELLIDOS, apellidos)
            put(COL_EDAD, edad)
            put(COL_NACIONALIDAD, nacionalidad)
            put(COL_GENERO, genero)
            put(COL_ESTADO_CIVIL, estadoCivil)
            put(COL_FECHA_NACIMIENTO, fechaNacimiento)
            put(COL_NIVEL_INGLES, nivelIngles)
        }

        return db.insert(TABLE_ESTUDIANTES, null, values)
    }

    fun consultarEstudiantePorCedula(cedula: String): Registro? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_ESTUDIANTES,
            null,
            "$COL_CEDULA = ?",
            arrayOf(cedula),
            null,
            null,
            null
        )

        var registro: Registro? = null

        if (cursor.moveToFirst()) {
            registro = cursorToRegistro(cursor)
        }

        cursor.close()
        return registro
    }

    fun existeCedula(cedula: String): Boolean {
        return consultarEstudiantePorCedula(cedula) != null
    }

    fun listarEstudiantes(): List<Registro> {
        val db = readableDatabase
        val registros = mutableListOf<Registro>()
        val cursor = db.query(
            TABLE_ESTUDIANTES,
            null,
            null,
            null,
            null,
            null,
            null
        )

        if (cursor.moveToFirst()) {
            do {
                registros.add(cursorToRegistro(cursor))
            } while (cursor.moveToNext())
        }

        cursor.close()
        return registros
    }

    fun actualizarEstudiante(
        cedula: String,
        nombres: String,
        apellidos: String,
        edad: Int,
        nacionalidad: String,
        genero: String,
        estadoCivil: String,
        fechaNacimiento: String,
        nivelIngles: Float
    ): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_NOMBRES, nombres)
            put(COL_APELLIDOS, apellidos)
            put(COL_EDAD, edad)
            put(COL_NACIONALIDAD, nacionalidad)
            put(COL_GENERO, genero)
            put(COL_ESTADO_CIVIL, estadoCivil)
            put(COL_FECHA_NACIMIENTO, fechaNacimiento)
            put(COL_NIVEL_INGLES, nivelIngles)
        }

        return db.update(
            TABLE_ESTUDIANTES,
            values,
            "$COL_CEDULA = ?",
            arrayOf(cedula)
        )
    }

    /**
     * Elimina al estudiante y todo su historial académico (calificaciones,
     * asistencias, tareas y alertas) para no dejar registros huérfanos.
     * Los vínculos con representantes se eliminan por ON DELETE CASCADE.
     */
    fun eliminarEstudiante(cedula: String): Int {
        val estudiante = consultarEstudiantePorCedula(cedula) ?: return 0
        val db = writableDatabase
        val id = arrayOf(estudiante.id.toString())
        db.beginTransaction()
        try {
            db.delete(TABLE_CALIFICACIONES, "$COL_ESTUDIANTE_ID = ?", id)
            db.delete(TABLE_ASISTENCIAS, "$COL_ESTUDIANTE_ID = ?", id)
            db.delete(TABLE_TAREAS, "$COL_TAR_ESTUDIANTE_ID = ?", id)
            db.delete(TABLE_ALERTAS, "$COL_ALERTA_ESTUDIANTE_ID = ?", id)
            val filas = db.delete(TABLE_ESTUDIANTES, "$COL_ID = ?", id)
            db.setTransactionSuccessful()
            return filas
        } finally {
            db.endTransaction()
        }
    }

    // ---------- MATERIAS ----------

    fun getMateriaIdPorNombre(nombre: String): Long {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_MATERIAS,
            null,
            "nombre = ?",
            arrayOf(nombre),
            null,
            null,
            null
        )

        var id = -1L

        if (cursor.moveToFirst()) {
            id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID))
        }

        cursor.close()
        return id
    }

    // ---------- CALIFICACIONES ----------

    fun insertarCalificacion(
        estudianteId: Long,
        materiaId: Long,
        parcial: Int,
        tipoEvaluacion: String,
        calificacion: Double,
        fecha: String
    ): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_ESTUDIANTE_ID, estudianteId)
            put(COL_MATERIA_ID, materiaId)
            put(COL_PARCIAL, parcial)
            put(COL_TIPO_EVALUACION, tipoEvaluacion)
            put(COL_CALIFICACION, calificacion)
            put(COL_FECHA, fecha)
        }
        return db.insert(TABLE_CALIFICACIONES, null, values)
    }

    fun listarCalificaciones(): List<Calificacion> {
        val db = readableDatabase
        val resultado = mutableListOf<Calificacion>()
        val cursor = db.query(
            TABLE_CALIFICACIONES,
            null,
            null,
            null,
            null,
            null,
            null
        )

        if (cursor.moveToFirst()) {
            do {
                resultado.add(
                    Calificacion(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        estudianteId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ESTUDIANTE_ID)),
                        materiaId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_MATERIA_ID)),
                        parcial = cursor.getInt(cursor.getColumnIndexOrThrow(COL_PARCIAL)),
                        tipoEvaluacion = cursor.getString(cursor.getColumnIndexOrThrow(COL_TIPO_EVALUACION)) ?: "",
                        calificacion = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_CALIFICACION)),
                        fecha = cursor.getString(cursor.getColumnIndexOrThrow(COL_FECHA)) ?: ""
                    )
                )
            } while (cursor.moveToNext())
        }

        cursor.close()
        return resultado
    }

    fun listarCalificacionesPorEstudiante(estudianteId: Long): List<Calificacion> {
        val db = readableDatabase
        val resultado = mutableListOf<Calificacion>()
        val cursor = db.query(
            TABLE_CALIFICACIONES,
            null,
            "$COL_ESTUDIANTE_ID = ?",
            arrayOf(estudianteId.toString()),
            null,
            null,
            "$COL_PARCIAL ASC, $COL_CALIFICACION ASC"
        )

        if (cursor.moveToFirst()) {
            do {
                resultado.add(
                    Calificacion(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        estudianteId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ESTUDIANTE_ID)),
                        materiaId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_MATERIA_ID)),
                        parcial = cursor.getInt(cursor.getColumnIndexOrThrow(COL_PARCIAL)),
                        tipoEvaluacion = cursor.getString(cursor.getColumnIndexOrThrow(COL_TIPO_EVALUACION)) ?: "",
                        calificacion = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_CALIFICACION)),
                        fecha = cursor.getString(cursor.getColumnIndexOrThrow(COL_FECHA)) ?: ""
                    )
                )
            } while (cursor.moveToNext())
        }

        cursor.close()
        return resultado
    }

    // ---------- ACTUALIZAR / ELIMINAR CALIFICACIONES ----------

    fun actualizarCalificacion(
        id: Long,
        estudianteId: Long,
        materiaId: Long,
        parcial: Int,
        tipoEvaluacion: String,
        calificacion: Double,
        fecha: String
    ): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_ESTUDIANTE_ID, estudianteId)
            put(COL_MATERIA_ID, materiaId)
            put(COL_PARCIAL, parcial)
            put(COL_TIPO_EVALUACION, tipoEvaluacion)
            put(COL_CALIFICACION, calificacion)
            put(COL_FECHA, fecha)
        }
        return db.update(
            TABLE_CALIFICACIONES,
            values,
            "$COL_ID = ?",
            arrayOf(id.toString())
        )
    }

    fun eliminarCalificacion(id: Long): Int {
        val db = writableDatabase
        return db.delete(
            TABLE_CALIFICACIONES,
            "$COL_ID = ?",
            arrayOf(id.toString())
        )
    }

    // ---------- ASISTENCIAS ----------

    fun insertarAsistencia(
        estudianteId: Long,
        fecha: String,
        presente: Boolean,
        justificada: Boolean
    ): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_ESTUDIANTE_ID, estudianteId)
            put(COL_FECHA, fecha)
            put(COL_PRESENTE, if (presente) 1 else 0)
            put(COL_JUSTIFICADA, if (justificada) 1 else 0)
        }
        return db.insert(TABLE_ASISTENCIAS, null, values)
    }

    fun listarAsistenciasPorEstudiante(estudianteId: Long): List<Asistencia> {
        val db = readableDatabase
        val resultado = mutableListOf<Asistencia>()
        val cursor = db.query(
            TABLE_ASISTENCIAS,
            null,
            "$COL_ESTUDIANTE_ID = ?",
            arrayOf(estudianteId.toString()),
            null,
            null,
            "$COL_FECHA ASC"
        )

        if (cursor.moveToFirst()) {
            do {
                resultado.add(
                    Asistencia(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        estudianteId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ESTUDIANTE_ID)),
                        fecha = cursor.getString(cursor.getColumnIndexOrThrow(COL_FECHA)) ?: "",
                        presente = cursor.getInt(cursor.getColumnIndexOrThrow(COL_PRESENTE)) == 1,
                        justificada = cursor.getInt(cursor.getColumnIndexOrThrow(COL_JUSTIFICADA)) == 1
                    )
                )
            } while (cursor.moveToNext())
        }

        cursor.close()
        return resultado
    }

    // MODULO 2: una sola asistencia por estudiante y día; se corrige o justifica después
    fun buscarAsistencia(estudianteId: Long, fecha: String): Asistencia? {
        val db = readableDatabase
        return db.query(
            TABLE_ASISTENCIAS,
            null,
            "$COL_ESTUDIANTE_ID = ? AND $COL_FECHA = ?",
            arrayOf(estudianteId.toString(), fecha),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            if (!cursor.moveToFirst()) null else Asistencia(
                id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                estudianteId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ESTUDIANTE_ID)),
                fecha = cursor.getString(cursor.getColumnIndexOrThrow(COL_FECHA)) ?: "",
                presente = cursor.getInt(cursor.getColumnIndexOrThrow(COL_PRESENTE)) == 1,
                justificada = cursor.getInt(cursor.getColumnIndexOrThrow(COL_JUSTIFICADA)) == 1
            )
        }
    }

    fun actualizarAsistencia(id: Long, presente: Boolean, justificada: Boolean): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_PRESENTE, if (presente) 1 else 0)
            // Una asistencia "presente" nunca queda marcada como justificada
            put(COL_JUSTIFICADA, if (!presente && justificada) 1 else 0)
        }
        return db.update(TABLE_ASISTENCIAS, values, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun eliminarAsistencia(id: Long): Int {
        val db = writableDatabase
        return db.delete(TABLE_ASISTENCIAS, "$COL_ID = ?", arrayOf(id.toString()))
    }

    // ---------- TAREAS ----------

    fun insertarTarea(
        estudianteId: Long,
        materiaId: Long,
        descripcion: String,
        estado: String,
        fechaEntrega: String,
        calificacion: Double?
    ): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_TAR_ESTUDIANTE_ID, estudianteId)
            put(COL_TAR_MATERIA_ID, materiaId)
            put(COL_TAR_DESCRIPCION, descripcion)
            put(COL_TAR_ESTADO, estado)
            put(COL_TAR_FECHA_ENTREGA, fechaEntrega)
            if (calificacion != null) {
                put(COL_TAR_CALIFICACION, calificacion)
            } else {
                putNull(COL_TAR_CALIFICACION)
            }
        }
        return db.insert(TABLE_TAREAS, null, values)
    }

    fun listarTareasPorEstudiante(estudianteId: Long): List<Tarea> {
        val db = readableDatabase
        val resultado = mutableListOf<Tarea>()
        val cursor = db.query(
            TABLE_TAREAS,
            null,
            "$COL_TAR_ESTUDIANTE_ID = ?",
            arrayOf(estudianteId.toString()),
            null,
            null,
            "$COL_TAR_ESTADO ASC, $COL_TAR_FECHA_ENTREGA ASC"
        )

        if (cursor.moveToFirst()) {
            do {
                val calificacionIndex = cursor.getColumnIndexOrThrow(COL_TAR_CALIFICACION)
                resultado.add(
                    Tarea(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
                        estudianteId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_TAR_ESTUDIANTE_ID)),
                        materiaId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_TAR_MATERIA_ID)),
                        descripcion = cursor.getString(cursor.getColumnIndexOrThrow(COL_TAR_DESCRIPCION)) ?: "",
                        estado = cursor.getString(cursor.getColumnIndexOrThrow(COL_TAR_ESTADO)) ?: "",
                        fechaEntrega = cursor.getString(cursor.getColumnIndexOrThrow(COL_TAR_FECHA_ENTREGA)) ?: "",
                        calificacion = if (cursor.isNull(calificacionIndex)) null else cursor.getDouble(calificacionIndex)
                    )
                )
            } while (cursor.moveToNext())
        }

        cursor.close()
        return resultado
    }

    // ---------- ACTUALIZAR / ELIMINAR TAREAS ----------

    fun actualizarTarea(
        id: Long,
        materiaId: Long,
        descripcion: String,
        estado: String,
        fechaEntrega: String,
        calificacion: Double?
    ): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_TAR_MATERIA_ID, materiaId)
            put(COL_TAR_DESCRIPCION, descripcion)
            put(COL_TAR_ESTADO, estado)
            put(COL_TAR_FECHA_ENTREGA, fechaEntrega)
            if (calificacion != null) {
                put(COL_TAR_CALIFICACION, calificacion)
            } else {
                putNull(COL_TAR_CALIFICACION)
            }
        }
        return db.update(
            TABLE_TAREAS,
            values,
            "$COL_TAR_ID = ?",
            arrayOf(id.toString())
        )
    }

    // MODULO 2: seguimiento de la tarea (pendiente -> entregada / atrasada)
    fun actualizarEstadoTarea(id: Long, estado: String, calificacion: Double?): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_TAR_ESTADO, estado)
            if (calificacion != null) put(COL_TAR_CALIFICACION, calificacion) else putNull(COL_TAR_CALIFICACION)
        }
        return db.update(TABLE_TAREAS, values, "$COL_TAR_ID = ?", arrayOf(id.toString()))
    }

    fun eliminarTarea(id: Long): Int {
        val db = writableDatabase
        return db.delete(
            TABLE_TAREAS,
            "$COL_TAR_ID = ?",
            arrayOf(id.toString())
        )
    }

    // ---------- ALERTAS ----------

    fun insertarAlerta(
        estudianteId: Long,
        materiaId: Long,
        nivel: String,
        promedioProyectado: Double,
        mensaje: String,
        fecha: String
    ): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_ALERTA_ESTUDIANTE_ID, estudianteId)
            put(COL_ALERTA_MATERIA_ID, materiaId)
            put(COL_ALERTA_NIVEL, nivel)
            put(COL_ALERTA_PROMEDIO_PROYECTADO, promedioProyectado)
            put(COL_ALERTA_MENSAJE, mensaje)
            put(COL_ALERTA_FECHA, fecha)
            put(COL_ALERTA_LEIDA, 0)
        }
        return db.insert(TABLE_ALERTAS, null, values)
    }

    fun listarAlertasPorEstudiante(estudianteId: Long): List<Alerta> {
        val db = readableDatabase
        val resultado = mutableListOf<Alerta>()
        val cursor = db.query(
            TABLE_ALERTAS,
            null,
            "$COL_ALERTA_ESTUDIANTE_ID = ?",
            arrayOf(estudianteId.toString()),
            null,
            null,
            null
        )

        if (cursor.moveToFirst()) {
            do {
                resultado.add(
                    Alerta(
                        id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ALERTA_ID)),
                        estudianteId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ALERTA_ESTUDIANTE_ID)),
                        materiaId = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ALERTA_MATERIA_ID)),
                        nivel = cursor.getString(cursor.getColumnIndexOrThrow(COL_ALERTA_NIVEL)) ?: "",
                        promedioProyectado = cursor.getDouble(cursor.getColumnIndexOrThrow(COL_ALERTA_PROMEDIO_PROYECTADO)),
                        mensaje = cursor.getString(cursor.getColumnIndexOrThrow(COL_ALERTA_MENSAJE)) ?: "",
                        fecha = cursor.getString(cursor.getColumnIndexOrThrow(COL_ALERTA_FECHA)) ?: "",
                        leida = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ALERTA_LEIDA)) == 1,
                        tipo = cursor.getString(cursor.getColumnIndexOrThrow(COL_ALERTA_TIPO)) ?: Alerta.TIPO_RIESGO,
                        resuelta = cursor.getInt(cursor.getColumnIndexOrThrow(COL_ALERTA_RESUELTA)) == 1
                    )
                )
            } while (cursor.moveToNext())
        }

        cursor.close()
        return resultado
    }

    fun actualizarAlertaLeida(alertaId: Long): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_ALERTA_LEIDA, 1)
        }
        return db.update(
            TABLE_ALERTAS,
            values,
            "$COL_ALERTA_ID = ?",
            arrayOf(alertaId.toString())
        )
    }

    // ---------- HELPERS ----------

    internal fun cursorToRegistro(cursor: Cursor): Registro {
        val indiceCurso = cursor.getColumnIndex(COL_CURSO_ID)
        return Registro(
            cursoId = if (indiceCurso < 0 || cursor.isNull(indiceCurso)) null else cursor.getLong(indiceCurso),
            id = cursor.getLong(cursor.getColumnIndexOrThrow(COL_ID)),
            cedula = cursor.getString(cursor.getColumnIndexOrThrow(COL_CEDULA)),
            nombres = cursor.getString(cursor.getColumnIndexOrThrow(COL_NOMBRES)),
            apellidos = cursor.getString(cursor.getColumnIndexOrThrow(COL_APELLIDOS)),
            edad = cursor.getInt(cursor.getColumnIndexOrThrow(COL_EDAD)),
            nacionalidad = cursor.getString(cursor.getColumnIndexOrThrow(COL_NACIONALIDAD)),
            genero = cursor.getString(cursor.getColumnIndexOrThrow(COL_GENERO)),
            estadoCivil = cursor.getString(cursor.getColumnIndexOrThrow(COL_ESTADO_CIVIL)),
            fechaNacimiento = cursor.getString(cursor.getColumnIndexOrThrow(COL_FECHA_NACIMIENTO)),
            nivelIngles = cursor.getFloat(cursor.getColumnIndexOrThrow(COL_NIVEL_INGLES))
        )
    }
}
