package com.example.pavialerta

import java.text.Normalizer
import java.util.Calendar
import java.util.Locale

/**
 * MODULO 1 - Importación masiva de datos institucionales desde Excel (.xlsx) o CSV.
 *
 * La primera fila del archivo debe contener los encabezados (en cualquier orden,
 * sin importar mayúsculas ni tildes). Cada fila válida se inserta o, si ya existe
 * (mismo correo / código / cédula), se actualiza. Las filas con errores se omiten
 * y se reportan con su número de línea; el resto se importa.
 *
 * Orden recomendado: usuarios -> cursos -> materias -> estudiantes -> vínculos.
 */
enum class TipoImportacion(
    val etiqueta: String,
    val obligatorias: List<String>,
    val opcionales: List<String>,
    val filaEjemplo: List<String>
) {
    USUARIOS(
        "Usuarios (docentes / representantes)",
        listOf("email", "nombre", "rol", "clave"),
        listOf("cedula"),
        listOf("maria.lopez@escuela.edu.ec", "María López", "docente", "Clave2026", "0912345678")
    ),
    CURSOS(
        "Cursos",
        listOf("codigo", "nombre"),
        listOf("paralelo", "periodo"),
        listOf("8A-2026", "Octavo de Básica", "A", "2026-2027")
    ),
    MATERIAS(
        "Materias",
        listOf("codigo", "nombre", "curso_codigo"),
        listOf("docente_email"),
        listOf("MAT-8A", "Matemáticas", "8A-2026", "maria.lopez@escuela.edu.ec")
    ),
    ESTUDIANTES(
        "Estudiantes",
        listOf("cedula", "nombres", "apellidos"),
        listOf("edad", "nacionalidad", "genero", "estado_civil", "fecha_nacimiento", "nivel_ingles", "curso_codigo"),
        listOf("0923456789", "Ana", "Pérez", "12", "Ecuatoriana", "Femenino", "Soltero/a", "15/03/2014", "3", "8A-2026")
    ),
    VINCULOS(
        "Vínculos representante-estudiante",
        listOf("representante_email", "estudiante_cedula"),
        listOf("parentesco"),
        listOf("carlos.perez@correo.com", "0923456789", "Padre")
    );

    val columnas: List<String> get() = obligatorias + opcionales

    fun plantillaCsv(): String =
        columnas.joinToString(";") + "\n" + filaEjemplo.joinToString(";") + "\n"

    /** ¿La fila de encabezados trae todas las columnas obligatorias de este tipo? */
    fun coincideCon(encabezados: List<String>): Boolean {
        val normalizados = encabezados.map { ImportadorDatos.normalizarEncabezado(it) }.toSet()
        return obligatorias.all { it in normalizados }
    }

    companion object {
        /**
         * Tipo al que corresponde un archivo según sus encabezados (para no importar,
         * por ejemplo, el archivo de estudiantes con el tipo "Usuarios"). Null si ninguno coincide.
         */
        fun detectar(encabezados: List<String>): TipoImportacion? =
            values().filter { it.coincideCon(encabezados) }.maxByOrNull { it.obligatorias.size }
    }
}

data class ResumenImportacion(
    val insertados: Int,
    val actualizados: Int,
    val errores: List<String>
) {
    val procesados: Int get() = insertados + actualizados
}

class ImportadorDatos(private val repo: AcademicoRepository) {

    fun importar(tipo: TipoImportacion, filas: List<List<String>>): ResumenImportacion {
        if (filas.isEmpty()) return ResumenImportacion(0, 0, listOf("El archivo está vacío"))

        val encabezados = filas.first().map { normalizarEncabezado(it) }
        val faltantes = tipo.obligatorias.filter { it !in encabezados }
        if (faltantes.isNotEmpty()) {
            return ResumenImportacion(
                0, 0,
                listOf(
                    "Faltan columnas obligatorias: ${faltantes.joinToString(", ")}. " +
                        "Encabezados esperados: ${tipo.columnas.joinToString(", ")}"
                )
            )
        }

        var insertados = 0
        var actualizados = 0
        val errores = mutableListOf<String>()

        repo.enTransaccion {
            filas.drop(1).forEachIndexed { indice, celdas ->
                val linea = indice + 2 // +1 por el encabezado, +1 porque las líneas inician en 1
                val fila = encabezados.zip(celdas + List(maxOf(0, encabezados.size - celdas.size)) { "" })
                    .toMap()
                try {
                    when (val r = importarFila(tipo, fila)) {
                        is Resultado.Exito -> if (r.valor) insertados++ else actualizados++
                        is Resultado.Error -> errores += "Línea $linea: ${r.mensaje}"
                    }
                } catch (e: Exception) {
                    errores += "Línea $linea: ${e.message ?: "error inesperado"}"
                }
            }
        }
        return ResumenImportacion(insertados, actualizados, errores)
    }

    /** Devuelve Exito(true) si insertó, Exito(false) si actualizó. */
    private fun importarFila(tipo: TipoImportacion, f: Map<String, String>): Resultado<Boolean> {
        val faltante = tipo.obligatorias.firstOrNull { f[it].isNullOrBlank() }
        if (faltante != null) return Resultado.Error("la columna '$faltante' está vacía")
        return when (tipo) {
            TipoImportacion.USUARIOS -> importarUsuario(f)
            TipoImportacion.CURSOS -> importarCurso(f)
            TipoImportacion.MATERIAS -> importarMateria(f)
            TipoImportacion.ESTUDIANTES -> importarEstudiante(f)
            TipoImportacion.VINCULOS -> importarVinculo(f)
        }
    }

    private fun importarUsuario(f: Map<String, String>): Resultado<Boolean> {
        val rol = Rol.desdeClave(normalizarEncabezado(f.getValue("rol")).replace("administrativo", "administrador"))
            ?: return Resultado.Error("rol '${f["rol"]}' no válido (administrador, docente o representante)")
        val email = f.getValue("email")
        val cedula = normalizarCedula(f["cedula"].orEmpty())
        val existente = repo.buscarUsuarioPorEmail(email)
        return if (existente == null) {
            when (val r = repo.registrarUsuario(email, f.getValue("clave"), rol, f.getValue("nombre"), cedula)) {
                is Resultado.Exito -> Resultado.Exito(true)
                is Resultado.Error -> r
            }
        } else {
            // La clave de cuentas existentes no se sobrescribe desde un archivo
            when (val r = repo.actualizarUsuario(
                existente.id, email, f.getValue("nombre"), cedula.ifBlank { existente.cedula }, rol, existente.activo
            )) {
                is Resultado.Exito -> Resultado.Exito(false)
                is Resultado.Error -> r
            }
        }
    }

    private fun importarCurso(f: Map<String, String>): Resultado<Boolean> {
        val existente = repo.buscarCursoPorCodigo(f.getValue("codigo"))
        val curso = Curso(
            id = existente?.id ?: 0,
            codigo = f.getValue("codigo"),
            nombre = f.getValue("nombre"),
            paralelo = f["paralelo"].orEmpty().ifBlank { existente?.paralelo.orEmpty() },
            periodo = f["periodo"].orEmpty().ifBlank { existente?.periodo.orEmpty() }
        )
        return when (val r = repo.guardarCurso(curso)) {
            is Resultado.Exito -> Resultado.Exito(existente == null)
            is Resultado.Error -> r
        }
    }

    private fun importarMateria(f: Map<String, String>): Resultado<Boolean> {
        val curso = repo.buscarCursoPorCodigo(f.getValue("curso_codigo"))
            ?: return Resultado.Error("el curso '${f["curso_codigo"]}' no existe (importe primero los cursos)")
        val existente = repo.buscarMateriaPorCodigo(f.getValue("codigo"))
        val emailDocente = f["docente_email"].orEmpty()
        val docenteId = if (emailDocente.isBlank()) {
            existente?.docenteId
        } else {
            val docente = repo.buscarUsuarioPorEmail(emailDocente)
                ?: return Resultado.Error("el docente '$emailDocente' no existe")
            if (docente.rolEnum != Rol.DOCENTE) return Resultado.Error("'$emailDocente' no tiene rol docente")
            docente.id
        }
        val materia = Materia(
            id = existente?.id ?: 0,
            codigo = f.getValue("codigo"),
            nombre = f.getValue("nombre"),
            cursoId = curso.id,
            docenteId = docenteId
        )
        return when (val r = repo.guardarMateria(materia)) {
            is Resultado.Exito -> Resultado.Exito(existente == null)
            is Resultado.Error -> r
        }
    }

    private fun importarEstudiante(f: Map<String, String>): Resultado<Boolean> {
        val cedula = normalizarCedula(f.getValue("cedula"))
        if (!Validaciones.esCedulaValida(cedula)) return Resultado.Error("cédula '$cedula' inválida (10 dígitos)")
        val nombres = f.getValue("nombres")
        val apellidos = f.getValue("apellidos")
        if (!Validaciones.esNombreValido(nombres) || !Validaciones.esNombreValido(apellidos)) {
            return Resultado.Error("nombres y apellidos solo admiten letras")
        }

        val existente = repo.dbHelper.consultarEstudiantePorCedula(cedula)

        val fecha = f["fecha_nacimiento"].orEmpty().let { convertirFechaExcel(it) }
            .ifBlank { existente?.fechaNacimiento ?: SIN_DATO }
        val edadTexto = f["edad"].orEmpty()
        val edad = when {
            edadTexto.isNotBlank() -> edadTexto.toDoubleOrNull()?.toInt()
                ?.takeIf { it in 1..120 } ?: return Resultado.Error("edad '$edadTexto' inválida")
            existente != null -> existente.edad
            else -> calcularEdad(fecha) ?: 0
        }
        val nivelTexto = f["nivel_ingles"].orEmpty()
        val nivel = when {
            nivelTexto.isNotBlank() -> nivelTexto.replace(',', '.').toFloatOrNull()
                ?.takeIf { it in 0f..5f } ?: return Resultado.Error("nivel_ingles debe estar entre 0 y 5")
            else -> existente?.nivelIngles ?: 0f
        }
        val cursoCodigo = f["curso_codigo"].orEmpty()
        val cursoId = if (cursoCodigo.isBlank()) {
            existente?.cursoId
        } else {
            repo.buscarCursoPorCodigo(cursoCodigo)?.id
                ?: return Resultado.Error("el curso '$cursoCodigo' no existe")
        }

        val nuevo = repo.guardarEstudiante(
            Registro(
                cedula = cedula,
                nombres = nombres,
                apellidos = apellidos,
                edad = edad,
                nacionalidad = f["nacionalidad"].orEmpty().ifBlank { existente?.nacionalidad ?: SIN_DATO },
                genero = f["genero"].orEmpty().ifBlank { existente?.genero ?: SIN_DATO },
                estadoCivil = f["estado_civil"].orEmpty().ifBlank { existente?.estadoCivil ?: "Soltero/a" },
                fechaNacimiento = fecha,
                nivelIngles = nivel,
                cursoId = cursoId
            )
        )
        return Resultado.Exito(nuevo)
    }

    private fun importarVinculo(f: Map<String, String>): Resultado<Boolean> {
        val representante = repo.buscarUsuarioPorEmail(f.getValue("representante_email"))
            ?: return Resultado.Error("el representante '${f["representante_email"]}' no existe")
        val estudiante = repo.dbHelper.consultarEstudiantePorCedula(normalizarCedula(f.getValue("estudiante_cedula")))
            ?: return Resultado.Error("el estudiante '${f["estudiante_cedula"]}' no existe")
        return repo.vincular(representante.id, estudiante.id, f["parentesco"].orEmpty())
    }

    companion object {
        const val SIN_DATO = "No especificado"

        /** "Fecha de Nacimiento " -> "fecha_de_nacimiento"; "Código" -> "codigo". */
        fun normalizarEncabezado(texto: String): String {
            val sinTildes = Normalizer.normalize(texto.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
            return sinTildes.replace(Regex("[^a-z0-9]+"), "_").trim('_')
        }

        /** Excel elimina el 0 inicial de las cédulas guardadas como número. */
        fun normalizarCedula(cedula: String): String {
            val limpia = cedula.trim()
            return if (limpia.length == 9 && limpia.all { it.isDigit() }) "0$limpia" else limpia
        }

        /** Convierte un número de serie de Excel (p. ej. 41713) a dd/MM/yyyy; otro texto se deja igual. */
        fun convertirFechaExcel(valor: String): String {
            val serie = valor.trim().toIntOrNull() ?: return valor.trim()
            if (serie !in 1..80000) return valor.trim()
            val calendario = Calendar.getInstance().apply {
                clear()
                set(1899, Calendar.DECEMBER, 30)
                add(Calendar.DAY_OF_MONTH, serie)
            }
            return String.format(
                Locale.ROOT, "%02d/%02d/%04d",
                calendario.get(Calendar.DAY_OF_MONTH),
                calendario.get(Calendar.MONTH) + 1,
                calendario.get(Calendar.YEAR)
            )
        }

        /** Edad a partir de "dd/MM/yyyy" o null si el formato no es válido. */
        fun calcularEdad(fecha: String, hoy: Calendar = Calendar.getInstance()): Int? {
            val partes = fecha.split("/")
            if (partes.size != 3) return null
            val dia = partes[0].toIntOrNull() ?: return null
            val mes = partes[1].toIntOrNull() ?: return null
            val anio = partes[2].toIntOrNull() ?: return null
            var edad = hoy.get(Calendar.YEAR) - anio
            val mesHoy = hoy.get(Calendar.MONTH) + 1
            if (mesHoy < mes || (mesHoy == mes && hoy.get(Calendar.DAY_OF_MONTH) < dia)) edad--
            return edad.takeIf { it in 1..120 }
        }
    }
}
