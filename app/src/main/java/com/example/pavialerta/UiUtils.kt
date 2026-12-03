package com.example.pavialerta

import android.app.Activity
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.ColorRes
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.appbar.MaterialToolbar

/**
 * MODULO 1 - Utilidades de interfaz compartidas por las pantallas de gestión.
 */

fun Context.toast(mensaje: String, largo: Boolean = false) =
    Toast.makeText(this, mensaje, if (largo) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()

/** Muestra el error o ejecuta la acción de éxito. */
fun <T> Context.manejar(resultado: Resultado<T>, alExito: (T) -> Unit) {
    when (resultado) {
        is Resultado.Exito -> alExito(resultado.valor)
        is Resultado.Error -> toast(resultado.mensaje, largo = true)
    }
}

fun Context.confirmar(titulo: String, mensaje: String, textoAccion: String = "Aceptar", accion: () -> Unit) {
    AlertDialog.Builder(this)
        .setTitle(titulo)
        .setMessage(mensaje)
        .setPositiveButton(textoAccion) { _, _ -> accion() }
        .setNegativeButton(R.string.cancelar, null)
        .show()
}

/**
 * Muestra un diálogo con formulario que NO se cierra al pulsar "Guardar"
 * si [alGuardar] devuelve false (por ejemplo, cuando hay errores de validación).
 */
fun Context.dialogoFormulario(
    titulo: String,
    vista: View,
    textoGuardar: String = "Guardar",
    alGuardar: () -> Boolean
): AlertDialog {
    val dialogo = AlertDialog.Builder(this)
        .setTitle(titulo)
        .setView(vista)
        .setPositiveButton(textoGuardar, null)
        .setNegativeButton(R.string.cancelar, null)
        .create()
    dialogo.setOnShowListener {
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            if (alGuardar()) dialogo.dismiss()
        }
    }
    dialogo.show()
    return dialogo
}

fun Spinner.cargar(opciones: List<String>, seleccion: Int = 0) {
    val adaptador = ArrayAdapter(context, android.R.layout.simple_spinner_item, opciones)
    adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
    adapter = adaptador
    if (seleccion in opciones.indices) setSelection(seleccion)
}

fun Spinner.alSeleccionar(accion: (Int) -> Unit) {
    onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = accion(position)
        override fun onNothingSelected(parent: AdapterView<*>?) = Unit
    }
}

/** Configura la barra superior con el color del rol y el botón de volver. */
fun Activity.configurarBarra(titulo: String, @ColorRes color: Int, conVolver: Boolean = true): MaterialToolbar {
    val barra = findViewById<MaterialToolbar>(R.id.toolbar)
    barra.title = titulo
    barra.setBackgroundColor(ContextCompat.getColor(this, color))
    if (conVolver) {
        barra.setNavigationIcon(R.drawable.ic_volver)
        barra.setNavigationOnClickListener { finish() }
    }
    aplicarInsets(barra)
    return barra
}

/**
 * targetSdk 35+ obliga a dibujar de borde a borde: la barra de color crece detrás
 * de la barra de estado y el contenido deja espacio para la navegación del sistema.
 */
fun Activity.aplicarInsets(barra: View) {
    val raiz = findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
    val paddingBarra = barra.paddingTop
    val paddingRaiz = raiz.paddingBottom
    ViewCompat.setOnApplyWindowInsetsListener(raiz) { _, insets ->
        val sistema = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
        barra.setPadding(barra.paddingLeft, paddingBarra + sistema.top, barra.paddingRight, barra.paddingBottom)
        raiz.setPadding(raiz.paddingLeft, raiz.paddingTop, raiz.paddingRight, paddingRaiz + sistema.bottom)
        insets
    }
}

@ColorRes
fun colorDeRol(rol: Rol?): Int = when (rol) {
    Rol.ADMINISTRADOR -> R.color.rol_administrador
    Rol.DOCENTE -> R.color.rol_docente
    Rol.REPRESENTANTE -> R.color.rol_representante
    null -> R.color.border
}

/** Agrega una tarjeta de opción (título + descripción) a un contenedor de menú. */
fun Activity.agregarOpcion(
    contenedor: LinearLayout,
    titulo: String,
    descripcion: String,
    @ColorRes color: Int,
    accion: () -> Unit
) {
    val vista = LayoutInflater.from(this).inflate(R.layout.item_opcion_menu, contenedor, false)
    vista.findViewById<TextView>(R.id.tvOpcionTitulo).apply {
        text = titulo
        setTextColor(ContextCompat.getColor(context, color))
    }
    vista.findViewById<TextView>(R.id.tvOpcionDescripcion).text = descripcion
    vista.findViewById<View>(R.id.vOpcionMarca).setBackgroundColor(ContextCompat.getColor(this, color))
    vista.setOnClickListener { accion() }
    contenedor.addView(vista)
}

/** Sección "Mi cuenta" común a las tres vistas de inicio. */
fun Activity.agregarSeccionCuenta(contenedor: LinearLayout, repo: AcademicoRepository, usuario: Usuario) {
    val color = colorDeRol(usuario.rolEnum)
    agregarOpcion(contenedor, "Cambiar contraseña", usuario.email, color) {
        dialogoCambiarClave(repo, usuario.id)
    }
    agregarOpcion(contenedor, "Cerrar sesión", "Salir de PaviAlerta en este dispositivo", R.color.estado_inactivo) {
        confirmar("Cerrar sesión", "¿Desea cerrar su sesión?", "Cerrar sesión") {
            Sesion.cerrar(this)
            Sesion.irAlLogin(this)
        }
    }
}

/** Diálogo para que cualquier usuario cambie su propia contraseña. */
fun Activity.dialogoCambiarClave(repo: AcademicoRepository, usuarioId: Long) {
    val vista = LayoutInflater.from(this).inflate(R.layout.dialog_cambiar_clave, null)
    val etActual = vista.findViewById<TextView>(R.id.etClaveActual)
    val etNueva = vista.findViewById<TextView>(R.id.etClaveNueva)
    val etConfirmar = vista.findViewById<TextView>(R.id.etClaveConfirmar)
    dialogoFormulario("Cambiar contraseña", vista) {
        val usuario = repo.obtenerUsuario(usuarioId) ?: return@dialogoFormulario true
        val nueva = etNueva.text.toString()
        when {
            repo.autenticar(usuario.email, etActual.text.toString()) !is ResultadoLogin.Exito -> {
                etActual.error = "La contraseña actual no es correcta"; false
            }
            nueva != etConfirmar.text.toString() -> {
                etConfirmar.error = "Las contraseñas no coinciden"; false
            }
            else -> when (val r = repo.cambiarClave(usuarioId, nueva)) {
                is Resultado.Exito -> { toast("Contraseña actualizada"); true }
                is Resultado.Error -> { etNueva.error = r.mensaje; false }
            }
        }
    }
}

/** Adaptador genérico de lista con título, subtítulo y etiqueta de estado. */
class DosLineasAdapter<T>(
    private val context: Context,
    private val describir: (T) -> Fila
) : BaseAdapter() {

    data class Fila(val titulo: String, val subtitulo: String, val etiqueta: String = "", @ColorRes val color: Int = R.color.border)

    var items: List<T> = emptyList()
        set(valor) {
            field = valor
            notifyDataSetChanged()
        }

    override fun getCount() = items.size
    override fun getItem(position: Int): T = items[position]
    override fun getItemId(position: Int) = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val vista = convertView ?: LayoutInflater.from(context).inflate(R.layout.item_lista_dos_lineas, parent, false)
        val fila = describir(items[position])
        vista.findViewById<TextView>(R.id.tvItemTitulo).text = fila.titulo
        vista.findViewById<TextView>(R.id.tvItemSubtitulo).text = fila.subtitulo
        vista.findViewById<TextView>(R.id.tvItemEtiqueta).apply {
            text = fila.etiqueta
            visibility = if (fila.etiqueta.isBlank()) View.GONE else View.VISIBLE
            setTextColor(ContextCompat.getColor(context, fila.color))
        }
        return vista
    }
}
