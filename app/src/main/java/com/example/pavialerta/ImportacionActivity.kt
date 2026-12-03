package com.example.pavialerta

import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

/**
 * MODULO 1 - Importación masiva de datos institucionales (Excel .xlsx / CSV).
 * El archivo se elige con el selector del sistema (no requiere permisos de almacenamiento).
 */
class ImportacionActivity : AppCompatActivity() {

    private lateinit var repo: AcademicoRepository
    private lateinit var spTipo: Spinner
    private lateinit var tvColumnas: TextView
    private lateinit var tvResultado: TextView
    private lateinit var btnSeleccionar: Button

    private val tipos = TipoImportacion.values().toList()
    private val tipoActual get() = tipos[spTipo.selectedItemPosition]

    private val abrirArchivo = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importar(uri)
    }

    private val guardarPlantilla = registerForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) escribirPlantilla(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sesion.exigir(this, Permiso.IMPORTAR_DATOS) ?: return
        setContentView(R.layout.activity_importacion)
        configurarBarra("Importación masiva", R.color.rol_administrador)
        repo = AcademicoRepository(this)

        spTipo = findViewById(R.id.spTipoImportacion)
        tvColumnas = findViewById(R.id.tvColumnas)
        tvResultado = findViewById(R.id.tvResultadoImportacion)
        btnSeleccionar = findViewById(R.id.btnSeleccionarArchivo)
        btnSeleccionar.backgroundTintList = androidx.core.content.ContextCompat.getColorStateList(this, R.color.rol_administrador)

        spTipo.cargar(tipos.map { it.etiqueta })
        spTipo.alSeleccionar { mostrarColumnas() }

        findViewById<Button>(R.id.btnPlantilla).setOnClickListener {
            guardarPlantilla.launch("plantilla_${tipoActual.name.lowercase()}.csv")
        }
        btnSeleccionar.setOnClickListener {
            abrirArchivo.launch(
                arrayOf(
                    "text/*",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/vnd.ms-excel",
                    "application/octet-stream"
                )
            )
        }
    }

    private fun mostrarColumnas() {
        val tipo = tipoActual
        tvColumnas.text = buildString {
            appendLine("Columnas obligatorias:")
            appendLine("  ${tipo.obligatorias.joinToString(", ")}")
            if (tipo.opcionales.isNotEmpty()) {
                appendLine("Columnas opcionales:")
                appendLine("  ${tipo.opcionales.joinToString(", ")}")
            }
            appendLine()
            appendLine("Ejemplo:")
            appendLine(tipo.columnas.joinToString(";"))
            append(tipo.filaEjemplo.joinToString(";"))
            if (tipo == TipoImportacion.USUARIOS) {
                append("\n\nrol: administrador | docente | representante\nLa clave solo se usa para cuentas nuevas.")
            }
        }
    }

    private fun escribirPlantilla(uri: Uri) {
        try {
            contentResolver.openOutputStream(uri)?.use { salida ->
                // BOM UTF-8 para que Excel muestre bien las tildes
                salida.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                salida.write(tipoActual.plantillaCsv().toByteArray(Charsets.UTF_8))
            }
            toast("Plantilla guardada")
        } catch (e: Exception) {
            toast("No se pudo guardar la plantilla: ${e.message}", largo = true)
        }
    }

    private fun importar(uri: Uri) {
        ocupado(true)
        // Lectura fuera del hilo principal para no bloquear la interfaz
        Thread {
            val filas = try {
                contentResolver.openInputStream(uri)?.use { LectorTabular.leer(it) }
                    ?: throw IllegalStateException("No se pudo abrir el archivo")
            } catch (e: Exception) {
                return@Thread mostrarResultado("❌ No se pudo leer el archivo.\n${e.message ?: e.javaClass.simpleName}")
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                elegirTipoEImportar(filas)
            }
        }.start()
    }

    /**
     * Si los encabezados no son los del tipo seleccionado pero sí los de otro
     * (p. ej. se eligió "Usuarios" y el archivo es de estudiantes), se ofrece importarlo con el tipo correcto.
     */
    private fun elegirTipoEImportar(filas: List<List<String>>) {
        val seleccionado = tipoActual
        val encabezados = filas.firstOrNull().orEmpty()
        val detectado = TipoImportacion.detectar(encabezados)
        // Materias también trae codigo y nombre (columnas de Cursos): se compara con el tipo detectado
        if (filas.isEmpty() || detectado == null || detectado == seleccionado) {
            return ejecutarImportacion(seleccionado, filas)
        }
        val dialogo = androidx.appcompat.app.AlertDialog.Builder(this)
            .setTitle("¿Es un archivo de ${detectado.etiqueta}?")
            .setMessage(
                "Seleccionó \"${seleccionado.etiqueta}\", pero las columnas del archivo corresponden a " +
                    "\"${detectado.etiqueta}\".\n\n¿Desea importarlo como ${detectado.etiqueta}?"
            )
            .setPositiveButton("Importar como ${detectado.etiqueta}") { _, _ ->
                spTipo.setSelection(tipos.indexOf(detectado))
                ejecutarImportacion(detectado, filas)
            }
            .setNegativeButton(R.string.cancelar) { _, _ -> ocupado(false) }
            .setOnCancelListener { ocupado(false) }
        if (seleccionado.coincideCon(encabezados)) {
            dialogo.setNeutralButton("Usar ${seleccionado.etiqueta}") { _, _ -> ejecutarImportacion(seleccionado, filas) }
        }
        dialogo.show()
    }

    private fun ejecutarImportacion(tipo: TipoImportacion, filas: List<List<String>>) {
        ocupado(true)
        Thread {
            val texto = try {
                formatearResumen(tipo, ImportadorDatos(repo).importar(tipo, filas))
            } catch (e: Exception) {
                "❌ No se pudo importar el archivo.\n${e.message ?: e.javaClass.simpleName}"
            }
            mostrarResultado(texto)
        }.start()
    }

    private fun ocupado(si: Boolean) {
        btnSeleccionar.isEnabled = !si
        if (si) {
            btnSeleccionar.text = "Importando…"
            tvResultado.visibility = View.GONE
        } else {
            btnSeleccionar.setText(R.string.seleccionar_archivo)
        }
    }

    private fun mostrarResultado(texto: String) {
        runOnUiThread {
            if (isFinishing || isDestroyed) return@runOnUiThread
            ocupado(false)
            tvResultado.text = texto
            tvResultado.visibility = View.VISIBLE
        }
    }

    private fun formatearResumen(tipo: TipoImportacion, r: ResumenImportacion) = buildString {
        appendLine(if (r.errores.isEmpty()) "✅ Importación completada" else "⚠ Importación con observaciones")
        appendLine("Tipo: ${tipo.etiqueta}")
        appendLine("Nuevos: ${r.insertados}")
        appendLine("Actualizados: ${r.actualizados}")
        appendLine("Filas con error (omitidas): ${r.errores.size}")
        if (r.errores.isNotEmpty()) {
            appendLine()
            r.errores.take(MAX_ERRORES).forEach { appendLine("• $it") }
            if (r.errores.size > MAX_ERRORES) append("… y ${r.errores.size - MAX_ERRORES} más")
        }
    }

    private companion object {
        const val MAX_ERRORES = 50
    }
}
