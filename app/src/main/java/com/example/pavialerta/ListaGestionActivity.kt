package com.example.pavialerta

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.Normalizer

/**
 * MODULO 1 - Base de las pantallas de gestión (usuarios, estudiantes, cursos,
 * materias y vínculos): barra con color del rol, buscador, filtro opcional,
 * lista, mensaje de lista vacía y botón de alta. Exige el permiso indicado.
 */
abstract class ListaGestionActivity<T> : AppCompatActivity() {

    protected lateinit var repo: AcademicoRepository
    protected lateinit var usuario: Usuario
    protected lateinit var spFiltro: Spinner
    protected lateinit var btnAgregar: Button
    protected lateinit var btnSecundario: Button

    private lateinit var etBuscar: EditText
    private lateinit var tvResumen: TextView
    private lateinit var tvVacio: TextView
    private lateinit var adaptador: DosLineasAdapter<T>
    private var todos: List<T> = emptyList()

    protected abstract val permiso: Permiso
    protected abstract val titulo: String
    protected abstract val textoAgregar: String
    protected abstract val textoVacio: String

    protected abstract fun cargarItems(): List<T>
    protected abstract fun describir(item: T): DosLineasAdapter.Fila
    protected abstract fun textoBusqueda(item: T): String
    protected abstract fun alAgregar()
    protected abstract fun alTocar(item: T)

    /** Filtro adicional (p. ej. por rol o curso) según la opción elegida en spFiltro. */
    protected open fun pasaFiltro(item: T, posicionFiltro: Int): Boolean = true

    protected open fun puedeAgregar(): Boolean = true

    /** Para configurar spFiltro / btnSecundario antes de la primera carga. */
    protected open fun configurar() = Unit

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        usuario = Sesion.exigir(this, permiso) ?: return
        setContentView(R.layout.activity_lista_gestion)
        configurarBarra(titulo, colorDeRol(usuario.rolEnum))
        repo = AcademicoRepository(this)

        spFiltro = findViewById(R.id.spFiltro)
        btnAgregar = findViewById(R.id.btnAgregar)
        btnSecundario = findViewById(R.id.btnSecundario)
        etBuscar = findViewById(R.id.etBuscar)
        tvResumen = findViewById(R.id.tvResumen)
        tvVacio = findViewById(R.id.tvVacio)

        adaptador = DosLineasAdapter(this) { describir(it) }
        findViewById<ListView>(R.id.lvItems).apply {
            adapter = adaptador
            setOnItemClickListener { _, _, posicion, _ -> alTocar(adaptador.getItem(posicion)) }
        }

        val colorRol = ContextCompat.getColorStateList(this, colorDeRol(usuario.rolEnum))
        btnAgregar.backgroundTintList = colorRol
        btnSecundario.setTextColor(colorRol)

        btnAgregar.text = textoAgregar
        btnAgregar.visibility = if (puedeAgregar()) View.VISIBLE else View.GONE
        btnAgregar.setOnClickListener { alAgregar() }

        etBuscar.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = aplicarFiltros()
        })

        configurar()
    }

    override fun onResume() {
        super.onResume()
        if (::repo.isInitialized) recargar()
    }

    /** Vuelve a leer de la BD (tras crear, editar o eliminar). */
    protected fun recargar() {
        todos = cargarItems()
        aplicarFiltros()
    }

    /** Muestra el spinner de filtro con una etiqueta; al cambiar, se refiltra la lista. */
    protected fun mostrarFiltro(etiqueta: String, opciones: List<String>) {
        findViewById<TextView>(R.id.tvEtiquetaFiltro).apply {
            text = etiqueta
            visibility = View.VISIBLE
        }
        spFiltro.visibility = View.VISIBLE
        val seleccion = spFiltro.selectedItemPosition
        spFiltro.cargar(opciones, if (seleccion in opciones.indices) seleccion else 0)
        spFiltro.alSeleccionar { aplicarFiltros() }
    }

    protected fun aplicarFiltros() {
        val consulta = normalizar(etBuscar.text.toString())
        val posicion = if (spFiltro.visibility == View.VISIBLE) spFiltro.selectedItemPosition else 0
        val visibles = todos.filter {
            pasaFiltro(it, posicion) && (consulta.isEmpty() || normalizar(textoBusqueda(it)).contains(consulta))
        }
        adaptador.items = visibles
        tvResumen.text = "Mostrando ${visibles.size} de ${todos.size}"
        tvVacio.text = textoVacio
        tvVacio.visibility = if (visibles.isEmpty()) View.VISIBLE else View.GONE
    }

    /** Menú de acciones sobre un elemento. */
    protected fun opciones(tituloDialogo: String, vararg acciones: Pair<String, () -> Unit>) {
        AlertDialog.Builder(this)
            .setTitle(tituloDialogo)
            .setItems(acciones.map { it.first }.toTypedArray()) { _, indice -> acciones[indice].second() }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun normalizar(texto: String) =
        Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
}
