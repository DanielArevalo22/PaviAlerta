package com.example.pavialerta

import android.view.LayoutInflater
import android.widget.Spinner
import androidx.appcompat.app.AlertDialog

/**
 * MODULO 1 - Vínculos representante-estudiante (solo administrador).
 * Define qué estudiantes ve cada representante y a quién notificar (Módulo 5).
 */
class VinculosActivity : ListaGestionActivity<VinculoRepresentante>() {

    override val permiso = Permiso.GESTIONAR_VINCULOS
    override val titulo = "Vínculos representante-estudiante"
    override val textoAgregar = "Nuevo vínculo"
    override val textoVacio = "No hay vínculos registrados."

    private var representantes: List<Usuario> = emptyList()

    override fun cargarItems(): List<VinculoRepresentante> {
        representantes = repo.listarUsuarios(Rol.REPRESENTANTE)
        mostrarFiltro(
            "Filtrar por representante",
            listOf("Todos los representantes") + representantes.map { "${it.nombreVisible} (${it.email})" }
        )
        return repo.listarVinculos()
    }

    override fun pasaFiltro(item: VinculoRepresentante, posicionFiltro: Int) =
        posicionFiltro == 0 || item.representanteId == representantes.getOrNull(posicionFiltro - 1)?.id

    override fun textoBusqueda(item: VinculoRepresentante) =
        "${item.representanteNombre} ${item.representanteEmail} ${item.estudianteNombre} ${item.estudianteCedula}"

    override fun describir(item: VinculoRepresentante) = DosLineasAdapter.Fila(
        titulo = item.estudianteNombre,
        subtitulo = "C.I. ${item.estudianteCedula} · Rep.: ${item.representanteNombre.ifBlank { item.representanteEmail }}",
        etiqueta = item.parentesco.uppercase(),
        color = R.color.rol_representante
    )

    override fun alAgregar() {
        val estudiantes = repo.listarEstudiantes()
        when {
            representantes.isEmpty() -> {
                toast("No hay usuarios con rol Representante. Créelos en Usuarios y roles.", largo = true)
                return
            }
            estudiantes.isEmpty() -> {
                toast("No hay estudiantes registrados", largo = true)
                return
            }
        }
        val vista = LayoutInflater.from(this).inflate(R.layout.dialog_vinculo, null)
        val spRepresentante = vista.findViewById<Spinner>(R.id.spRepresentanteVinculo)
        val spEstudiante = vista.findViewById<Spinner>(R.id.spEstudianteVinculo)
        val spParentesco = vista.findViewById<Spinner>(R.id.spParentescoVinculo)

        spRepresentante.cargar(
            representantes.map { "${it.nombreVisible} (${it.email})" },
            (spFiltro.selectedItemPosition - 1).coerceAtLeast(0)
        )
        spEstudiante.cargar(estudiantes.map { "${it.apellidos} ${it.nombres} · ${it.cedula}" })
        spParentesco.cargar(Parentescos.LISTA)

        dialogoFormulario("Nuevo vínculo", vista) {
            val resultado = repo.vincular(
                representantes[spRepresentante.selectedItemPosition].id,
                estudiantes[spEstudiante.selectedItemPosition].id,
                Parentescos.LISTA[spParentesco.selectedItemPosition]
            )
            when (resultado) {
                is Resultado.Exito -> {
                    toast(if (resultado.valor) "Vínculo creado" else "El vínculo ya existía: parentesco actualizado")
                    recargar()
                    true
                }
                is Resultado.Error -> { toast(resultado.mensaje, largo = true); false }
            }
        }
    }

    override fun alTocar(item: VinculoRepresentante) {
        opciones(
            item.estudianteNombre,
            "Cambiar parentesco" to { cambiarParentesco(item) },
            "Eliminar vínculo" to {
                confirmar(
                    "Eliminar vínculo",
                    "${item.representanteNombre.ifBlank { item.representanteEmail }} dejará de ver a ${item.estudianteNombre}.",
                    "Eliminar"
                ) {
                    repo.desvincular(item.id)
                    toast("Vínculo eliminado")
                    recargar()
                }
            }
        )
    }

    private fun cambiarParentesco(item: VinculoRepresentante) {
        AlertDialog.Builder(this)
            .setTitle("Parentesco")
            .setSingleChoiceItems(Parentescos.LISTA.toTypedArray(), Parentescos.LISTA.indexOf(item.parentesco)) { d, i ->
                manejar(repo.vincular(item.representanteId, item.estudianteId, Parentescos.LISTA[i])) {
                    toast("Parentesco actualizado")
                    recargar()
                }
                d.dismiss()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }
}
