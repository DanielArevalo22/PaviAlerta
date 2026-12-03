package com.example.pavialerta

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Pruebas instrumentadas del Módulo 1 sobre SQLite real.
 * Usan una BD en memoria o un archivo de prueba propio: nunca tocan pavialerta.db.
 */
@RunWith(AndroidJUnit4::class)
class Modulo1BaseDatosTest {

    private lateinit var context: Context
    private lateinit var repo: AcademicoRepository

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        repo = AcademicoRepository(context, null)
    }

    @After
    fun tearDown() {
        repo.dbHelper.close()
        context.deleteDatabase(BD_MIGRACION)
    }

    // ------------------------------------------------------------- Usuarios

    @Test
    fun instalacionNueva_creaAdministradorYTodasLasTablas() {
        val login = repo.autenticar(DBHelper.ADMIN_EMAIL_INICIAL, DBHelper.ADMIN_CLAVE_INICIAL)
        assertTrue(login is ResultadoLogin.Exito)
        assertEquals(Rol.ADMINISTRADOR, (login as ResultadoLogin.Exito).usuario.rolEnum)

        // Antes de v5 la tabla alertas solo se creaba al actualizar y tareas no aceptaba calificación nula
        val db = repo.dbHelper.writableDatabase
        assertTrue(tablaExiste(db, DBHelper.TABLE_ALERTAS))
        assertTrue(repo.dbHelper.insertarTarea(1, 1, "Leer", DBHelper.ESTADO_TAREA_PENDIENTE, "01/12/2026", null) > 0)
    }

    @Test
    fun registroYLogin_conRolesYValidaciones() {
        val id = (repo.registrarUsuario("Doc@Escuela.com", "Clave2026", Rol.DOCENTE, "Laura Ruiz") as Resultado.Exito).valor
        assertTrue(repo.registrarUsuario("doc@escuela.com", "Clave2026", Rol.DOCENTE, "Otra") is Resultado.Error)
        assertTrue(repo.registrarUsuario("x@escuela.com", "corta", Rol.DOCENTE, "Otra") is Resultado.Error)

        assertTrue(repo.autenticar("DOC@escuela.com ", "Clave2026") is ResultadoLogin.Exito)
        assertEquals(ResultadoLogin.CredencialesInvalidas, repo.autenticar("doc@escuela.com", "Mala2026"))

        repo.actualizarUsuario(id, "doc@escuela.com", "Laura Ruiz", "", Rol.DOCENTE, activo = false)
        assertEquals(ResultadoLogin.CuentaInactiva, repo.autenticar("doc@escuela.com", "Clave2026"))
    }

    @Test
    fun siempreQuedaUnAdministradorActivo() {
        val admin = repo.buscarUsuarioPorEmail(DBHelper.ADMIN_EMAIL_INICIAL)!!
        assertTrue(repo.actualizarUsuario(admin.id, admin.email, admin.nombre, "", Rol.DOCENTE, true) is Resultado.Error)
        assertTrue(repo.actualizarUsuario(admin.id, admin.email, admin.nombre, "", Rol.ADMINISTRADOR, false) is Resultado.Error)
        assertTrue(repo.eliminarUsuario(admin.id, idUsuarioActual = admin.id) is Resultado.Error)
    }

    // -------------------------------------------- Estructura académica + API

    @Test
    fun visibilidadPorRol_docenteSoloSusCursos_representanteSoloSusHijos() {
        val docente = idDe(repo.registrarUsuario("doc@e.com", "Clave2026", Rol.DOCENTE, "Docente Uno"))
        val representante = idDe(repo.registrarUsuario("rep@e.com", "Clave2026", Rol.REPRESENTANTE, "Rep Uno"))
        val curso8 = idDe(repo.guardarCurso(Curso(codigo = "8a", nombre = "Octavo", paralelo = "a", periodo = "2026-2027")))
        val curso9 = idDe(repo.guardarCurso(Curso(codigo = "9A", nombre = "Noveno")))
        assertEquals("8A", repo.obtenerCurso(curso8)!!.codigo)
        assertTrue(repo.guardarCurso(Curso(codigo = "8A", nombre = "Duplicado")) is Resultado.Error)

        idDe(repo.guardarMateria(Materia(codigo = "MAT-8A", nombre = "Matemáticas", cursoId = curso8, docenteId = docente)))
        // Un representante no puede ser docente de una materia
        assertTrue(repo.guardarMateria(Materia(codigo = "LEN-9A", nombre = "Lengua", cursoId = curso9, docenteId = representante)) is Resultado.Error)

        val ana = estudiante("0911111111", "Ana", curso8)
        val beto = estudiante("0922222222", "Beto", curso9)

        assertEquals(listOf(ana), repo.estudiantesDeDocente(docente).map { it.id })
        assertTrue(repo.vincular(docente, beto, "Padre") is Resultado.Error)
        assertEquals(true, (repo.vincular(representante, beto, "Madre") as Resultado.Exito).valor)
        assertEquals(false, (repo.vincular(representante, beto, "Tutor legal") as Resultado.Exito).valor)
        assertEquals("Tutor legal", repo.listarVinculos(representanteId = representante).single().parentesco)

        assertEquals(listOf(beto), repo.estudiantesVisiblesPara(repo.obtenerUsuario(representante)!!).map { it.id })
        assertEquals(listOf(representante), repo.representantesDeEstudiante(beto).map { it.id })
        assertEquals(2, repo.estudiantesVisiblesPara(repo.buscarUsuarioPorEmail(DBHelper.ADMIN_EMAIL_INICIAL)!!).size)

        // El curso con materias no se puede borrar
        assertTrue(repo.eliminarCurso(curso8) is Resultado.Error)
        assertTrue(repo.eliminarCurso(curso9) is Resultado.Exito)
        assertNull(repo.obtenerEstudiante(beto)!!.cursoId)
    }

    @Test
    fun eliminarEstudiante_borraHistorialYVinculos() {
        val representante = idDe(repo.registrarUsuario("rep@e.com", "Clave2026", Rol.REPRESENTANTE, "Rep Uno"))
        val ana = estudiante("0911111111", "Ana", null)
        repo.vincular(representante, ana, "Madre")
        repo.dbHelper.insertarCalificacion(ana, 1, 1, "Quiz", 4.0, "01/12/2026")

        assertEquals(1, repo.dbHelper.eliminarEstudiante("0911111111"))
        assertTrue(repo.listarVinculos().isEmpty())
        assertTrue(repo.dbHelper.listarCalificacionesPorEstudiante(ana).isEmpty())
    }

    // ------------------------------------------------------ Importación masiva

    @Test
    fun importacionCsv_completaEIdempotente() {
        val importador = ImportadorDatos(repo)
        fun csv(texto: String) = LectorTabular.parsearCsv(texto.trimIndent())

        val usuarios = importador.importar(
            TipoImportacion.USUARIOS, csv(
                """
                Email;Nombre;Rol;Clave;Cédula
                doc@e.com;Laura Ruiz;Docente;Clave2026;
                rep@e.com;Pedro Paz;representante;Clave2026;0999999999
                malo@e.com;Sin Rol;director;Clave2026;
                """
            )
        )
        assertEquals(2, usuarios.insertados)
        assertEquals(1, usuarios.errores.size)
        assertTrue(usuarios.errores[0].startsWith("Línea 4"))

        assertEquals(1, importador.importar(TipoImportacion.CURSOS, csv("codigo,nombre,paralelo,periodo\n8A-2026,Octavo,A,2026-2027")).insertados)
        val materias = importador.importar(
            TipoImportacion.MATERIAS, csv(
                """
                codigo;nombre;curso_codigo;docente_email
                MAT-8A;Matemáticas;8A-2026;doc@e.com
                CIE-8A;Ciencias;NO-EXISTE;
                """
            )
        )
        assertEquals(1, materias.insertados)
        assertEquals(1, materias.errores.size)

        val estudiantes = csv(
            """
            cedula;nombres;apellidos;fecha_nacimiento;curso_codigo
            911111111;Ana;Pérez;41713;8A-2026
            0922222222;Beto;Mora;;
            """
        )
        val primera = importador.importar(TipoImportacion.ESTUDIANTES, estudiantes)
        assertEquals(2, primera.insertados)
        val ana = repo.dbHelper.consultarEstudiantePorCedula("0911111111")!!
        assertEquals("15/03/2014", ana.fechaNacimiento)
        assertNotNull(ana.cursoId)

        // Reimportar el mismo archivo actualiza, no duplica
        val segunda = importador.importar(TipoImportacion.ESTUDIANTES, estudiantes)
        assertEquals(0, segunda.insertados)
        assertEquals(2, segunda.actualizados)
        assertEquals(2, repo.listarEstudiantes().size)

        val vinculos = importador.importar(
            TipoImportacion.VINCULOS, csv("representante_email;estudiante_cedula;parentesco\nrep@e.com;911111111;Padre")
        )
        assertEquals(1, vinculos.insertados)

        val docente = repo.buscarUsuarioPorEmail("doc@e.com")!!
        assertEquals(listOf("0911111111"), repo.estudiantesDeDocente(docente.id).map { it.cedula })

        val faltanColumnas = importador.importar(TipoImportacion.CURSOS, csv("codigo;descripcion\nX;Y"))
        assertFalse(faltanColumnas.errores.isEmpty())
        assertEquals(0, faltanColumnas.procesados)
    }

    // --------------------------------------------------------------- Migración

    @Test
    fun migracionDesdeV4_conservaDatosYHasheaClaves() {
        migrarDesde(4)
    }

    @Test
    fun migracionDesdeV3_creaAlertasYConservaDatos() {
        migrarDesde(3)
    }

    private fun migrarDesde(version: Int) {
        context.deleteDatabase(BD_MIGRACION)
        val antigua = context.openOrCreateDatabase(BD_MIGRACION, Context.MODE_PRIVATE, null)
        antigua.execSQL("CREATE TABLE usuarios (id INTEGER PRIMARY KEY AUTOINCREMENT, email TEXT NOT NULL UNIQUE, clave TEXT NOT NULL, rol TEXT NOT NULL)")
        antigua.execSQL("CREATE TABLE estudiantes (id INTEGER PRIMARY KEY AUTOINCREMENT, cedula TEXT NOT NULL UNIQUE, nombres TEXT NOT NULL, apellidos TEXT NOT NULL, edad INTEGER NOT NULL, nacionalidad TEXT NOT NULL, genero TEXT NOT NULL, estado_civil TEXT NOT NULL, fecha_nacimiento TEXT NOT NULL, nivel_ingles REAL NOT NULL)")
        antigua.execSQL("CREATE TABLE cursos (id INTEGER PRIMARY KEY AUTOINCREMENT, nombre TEXT NOT NULL)")
        antigua.execSQL("CREATE TABLE materias (id INTEGER PRIMARY KEY AUTOINCREMENT, nombre TEXT NOT NULL, curso_id INTEGER NOT NULL)")
        antigua.execSQL("CREATE TABLE calificaciones (id INTEGER PRIMARY KEY AUTOINCREMENT, estudiante_id INTEGER NOT NULL, materia_id INTEGER NOT NULL, parcial INTEGER NOT NULL, tipo_evaluacion TEXT NOT NULL, calificacion REAL NOT NULL, fecha TEXT NOT NULL)")
        antigua.execSQL("CREATE TABLE asistencias (id INTEGER PRIMARY KEY AUTOINCREMENT, estudiante_id INTEGER NOT NULL, fecha TEXT NOT NULL, presente INTEGER NOT NULL, justificada INTEGER NOT NULL)")
        antigua.execSQL("CREATE TABLE tareas (id INTEGER PRIMARY KEY AUTOINCREMENT, estudiante_id INTEGER NOT NULL, materia_id INTEGER NOT NULL, descripcion TEXT NOT NULL, estado TEXT NOT NULL, fecha_entrega TEXT NOT NULL, calificacion REAL NOT NULL)")
        if (version >= 4) {
            antigua.execSQL("CREATE TABLE alertas (id INTEGER PRIMARY KEY AUTOINCREMENT, estudiante_id INTEGER NOT NULL, materia_id INTEGER NOT NULL, nivel TEXT NOT NULL, promedio_proyectado REAL NOT NULL, mensaje TEXT NOT NULL, fecha TEXT NOT NULL, leida INTEGER NOT NULL DEFAULT 0)")
        }
        antigua.execSQL("INSERT INTO usuarios (email, clave, rol) VALUES (' Profe@Escuela.com', 'claveVieja1', 'docente')")
        antigua.execSQL("INSERT INTO estudiantes VALUES (1, '0911111111', 'Ana', 'Pérez', 12, 'Ecuatoriana', 'Femenino', 'Soltero/a', '15/03/2014', 3)")
        antigua.execSQL("INSERT INTO cursos (nombre) VALUES ('Octavo')")
        antigua.execSQL("INSERT INTO materias (nombre, curso_id) VALUES ('Matemáticas', 1)")
        antigua.execSQL("INSERT INTO tareas VALUES (7, 1, 1, 'Ejercicios', 'pendiente', '01/12/2026', 0)")
        antigua.version = version
        antigua.close()

        val migrado = AcademicoRepository(context, BD_MIGRACION)
        try {
            // Las claves antiguas en texto plano siguen funcionando, ahora con hash
            assertTrue(migrado.autenticar("profe@escuela.com", "claveVieja1") is ResultadoLogin.Exito)
            val db = migrado.dbHelper.writableDatabase
            db.rawQuery("SELECT clave FROM usuarios WHERE email = 'profe@escuela.com'", null).use {
                it.moveToFirst()
                assertTrue(Seguridad.esHash(it.getString(0)))
            }
            assertTrue(migrado.autenticar(DBHelper.ADMIN_EMAIL_INICIAL, DBHelper.ADMIN_CLAVE_INICIAL) is ResultadoLogin.Exito)

            assertEquals("CUR-1", migrado.listarCursos().single().codigo)
            assertEquals("MAT-1", migrado.listarMaterias().single().codigo)
            assertNull(migrado.obtenerEstudiante(1)!!.cursoId)
            assertEquals("Ejercicios", migrado.dbHelper.listarTareasPorEstudiante(1).single().descripcion)
            assertTrue(migrado.dbHelper.insertarTarea(1, 1, "Nueva", "pendiente", "02/12/2026", null) > 0)
            assertTrue(tablaExiste(db, DBHelper.TABLE_ALERTAS))
            assertTrue(tablaExiste(db, DBHelper.TABLE_VINCULOS))
            assertEquals(DBHelper.DB_VERSION, db.version)
        } finally {
            migrado.dbHelper.close()
        }
    }

    // ---------------------------------------------------------------- Helpers

    private fun estudiante(cedula: String, nombre: String, cursoId: Long?): Long {
        repo.guardarEstudiante(
            Registro(
                cedula = cedula, nombres = nombre, apellidos = "Prueba", edad = 12,
                nacionalidad = "Ecuatoriana", genero = "Otro", estadoCivil = "Soltero/a",
                fechaNacimiento = "01/01/2014", nivelIngles = 2f, cursoId = cursoId
            )
        )
        return repo.dbHelper.consultarEstudiantePorCedula(cedula)!!.id
    }

    private fun idDe(resultado: Resultado<Long>): Long = when (resultado) {
        is Resultado.Exito -> resultado.valor
        is Resultado.Error -> throw AssertionError(resultado.mensaje)
    }

    private fun tablaExiste(db: SQLiteDatabase, tabla: String): Boolean =
        db.rawQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(tabla))
            .use { it.moveToFirst() }

    private companion object {
        const val BD_MIGRACION = "pavialerta_migracion_test.db"
    }
}
