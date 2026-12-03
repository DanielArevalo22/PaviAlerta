package com.example.pavialerta

import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.Spinner
import com.google.android.material.materialswitch.MaterialSwitch

/**
 * MODULO 1 - Gestión de usuarios y roles (solo administrador).
 * Alta de cuentas de cualquier rol, edición, activación/desactivación,
 * restablecimiento de contraseña y eliminación.
 */
class UsuariosActivity : ListaGestionActivity<Usuario>() {

    override val permiso = Permiso.GESTIONAR_USUARIOS
    override val titulo = "Usuarios y roles"
    override val textoAgregar = "Nuevo usuario"
    override val textoVacio = "No hay usuarios que coincidan con la búsqueda."

    private val roles = Rol.values().toList()

    override fun configurar() {
        mostrarFiltro("Filtrar por rol", listOf("Todos los roles") + roles.map { it.etiqueta })
    }

    override fun cargarItems() = repo.listarUsuarios()

    override fun pasaFiltro(item: Usuario, posicionFiltro: Int) =
        posicionFiltro == 0 || item.rolEnum == roles[posicionFiltro - 1]

    override fun textoBusqueda(item: Usuario) = "${item.nombre} ${item.email} ${item.cedula}"

    override fun describir(item: Usuario) = DosLineasAdapter.Fila(
        titulo = item.nombreVisible + if (item.id == usuario.id) " (usted)" else "",
        subtitulo = "${item.rolEnum?.etiqueta ?: item.rol} · ${item.email}",
        etiqueta = if (item.activo) "ACTIVO" else "INACTIVO",
        color = if (item.activo) R.color.estado_activo else R.color.estado_inactivo
    )

    override fun alAgregar() = mostrarFormulario(null)

    override fun alTocar(item: Usuario) {
        opciones(
            item.nombreVisible,
            "Editar datos y rol" to { mostrarFormulario(item) },
            "Restablecer contraseña" to { restablecerClave(item) },
            (if (item.activo) "Desactivar acceso" else "Activar acceso") to { alternarActivo(item) },
            "Eliminar usuario" to { eliminar(item) }
        )
    }

    private fun mostrarFormulario(existente: Usuario?) {
        val vista = LayoutInflater.from(this).inflate(R.layout.dialog_usuario, null)
        val etNombre = vista.findViewById<EditText>(R.id.etNombreUsuario)
        val etCedula = vista.findViewById<EditText>(R.id.etCedulaUsuario)
        val etEmail = vista.findViewById<EditText>(R.id.etEmailUsuario)
        val etClave = vista.findViewById<EditText>(R.id.etClaveUsuario)
        val spRol = vista.findViewById<Spinner>(R.id.spRolUsuario)
        val swActivo = vista.findViewById<MaterialSwitch>(R.id.swActivoUsuario)

        spRol.cargar(roles.map { it.etiqueta }, roles.indexOf(existente?.rolEnum ?: Rol.DOCENTE))
        if (existente != null) {
            etNombre.setText(existente.nombre)
            etCedula.setText(existente.cedula)
            etEmail.setText(existente.email)
            swActivo.isChecked = existente.activo
            vista.findViewById<View>(R.id.layoutClaveUsuario).visibility = View.GONE
            if (existente.id == usuario.id) {
                // Evita que el administrador se quite el acceso a sí mismo por error
                spRol.isEnabled = false
                swActivo.isEnabled = false
            }
        }

        dialogoFormulario(if (existente == null) "Nuevo usuario" else "Editar usuario", vista) {
            val rol = roles[spRol.selectedItemPosition]
            val resultado: Resultado<*> = if (existente == null) {
                repo.registrarUsuario(
                    etEmail.text.toString(), etClave.text.toString(), rol,
                    etNombre.text.toString(), etCedula.text.toString()
                )
            } else {
                repo.actualizarUsuario(
                    existente.id, etEmail.text.toString(), etNombre.text.toString(),
                    etCedula.text.toString(), rol, swActivo.isChecked
                )
            }
            when (resultado) {
                is Resultado.Exito -> {
                    toast(if (existente == null) "Usuario creado" else "Usuario actualizado")
                    recargar()
                    true
                }
                is Resultado.Error -> {
                    toast(resultado.mensaje, largo = true)
                    false
                }
            }
        }
    }

    private fun restablecerClave(item: Usuario) {
        val vista = LayoutInflater.from(this).inflate(R.layout.dialog_restablecer_clave, null)
        val etNueva = vista.findViewById<EditText>(R.id.etClaveNueva)
        val etConfirmar = vista.findViewById<EditText>(R.id.etClaveConfirmar)
        dialogoFormulario("Restablecer contraseña de ${item.nombreVisible}", vista) {
            if (etNueva.text.toString() != etConfirmar.text.toString()) {
                etConfirmar.error = "Las contraseñas no coinciden"
                return@dialogoFormulario false
            }
            when (val r = repo.cambiarClave(item.id, etNueva.text.toString())) {
                is Resultado.Exito -> { toast("Contraseña restablecida"); true }
                is Resultado.Error -> { etNueva.error = r.mensaje; false }
            }
        }
    }

    private fun alternarActivo(item: Usuario) {
        if (item.id == usuario.id) {
            toast("No puede desactivar su propia cuenta")
            return
        }
        val rol = item.rolEnum ?: Rol.REPRESENTANTE
        manejar(repo.actualizarUsuario(item.id, item.email, item.nombre, item.cedula, rol, !item.activo)) {
            toast(if (item.activo) "Acceso desactivado" else "Acceso activado")
            recargar()
        }
    }

    private fun eliminar(item: Usuario) {
        confirmar(
            "Eliminar usuario",
            "¿Eliminar a ${item.nombreVisible}? Se quitarán sus vínculos con estudiantes y sus materias quedarán sin docente.",
            "Eliminar"
        ) {
            manejar(repo.eliminarUsuario(item.id, usuario.id)) {
                toast("Usuario eliminado")
                recargar()
            }
        }
    }
}
