package com.carlosramos.misgastos.ui.contactos

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.carlosramos.misgastos.data.remote.dto.Contacto
import com.carlosramos.misgastos.data.repository.FinanzasRepository
import com.carlosramos.misgastos.data.repository.Resultado
import com.carlosramos.misgastos.ui.altas.CampoTexto
import com.carlosramos.misgastos.ui.common.CampoMonto
import com.carlosramos.misgastos.ui.common.Desplegable
import com.carlosramos.misgastos.ui.common.Formato
import com.carlosramos.misgastos.ui.common.HojaFormulario
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Elegir "Nuevo contacto…" en el desplegable. */
private const val NUEVO = -1

data class FormMeLoDebe(
    /** efectivo | cuenta | tarjeta */
    val clase: String,
    val id: Int,
    /** "15/10 · Zapatos · $ 108.05" */
    val resumen: String,
    val contactoId: Int? = null,
    val nombreNuevo: String = "",
    val descripcion: String = "",
    val monto: String = "",
    val comentario: String = "",
    val guardando: Boolean = false,
    val errores: Map<String, String> = emptyMap(),
    val error: String? = null
)

/**
 * «Me lo debe»: liga un gasto ya registrado (efectivo, cuenta o tarjeta) a una deuda nueva de un contacto, como en la web.
 * Por el monto completo el gasto pasa a «Préstamos a terceros»; por una parte conserva su categoría.
 */
@HiltViewModel
class MeLoDebeViewModel @Inject constructor(private val repo: FinanzasRepository) : ViewModel() {
    private val _form = MutableStateFlow<FormMeLoDebe?>(null)
    val form = _form.asStateFlow()
    private val _contactos = MutableStateFlow<List<Contacto>>(emptyList())
    val contactos = _contactos.asStateFlow()

    fun abrir(clase: String, id: Int, fecha: String, descripcion: String, monto: String, contactoId: Int?) {
        viewModelScope.launch { _contactos.value = (repo.comunes() as? Resultado.Ok)?.datos?.contactos.orEmpty() }
        _form.value = FormMeLoDebe(clase, id, "${Formato.fechaCorta(fecha)} · $descripcion · ${Formato.dinero(monto)}",
            contactoId = contactoId, descripcion = descripcion, monto = monto)
    }

    fun cambiar(f: FormMeLoDebe) { _form.value = f }
    fun cerrar() { _form.value = null }

    fun guardar(alTerminar: (String) -> Unit) {
        val f = _form.value ?: return
        val quien = if (f.contactoId == NUEVO) f.nombreNuevo.trim().takeIf { it.isNotBlank() }?.let { "nuevo:$it" } else f.contactoId?.toString()
        val errores = buildMap {
            if (quien == null) put("contacto_id", "Elige quién te debe.")
            if (f.descripcion.isBlank()) put("descripcion", "Escribe la descripción.")
            if ((f.monto.toDoubleOrNull() ?: 0.0) <= 0) put("monto", "Escribe cuánto te debe.")
        }
        if (errores.isNotEmpty()) { _form.value = f.copy(errores = errores); return }
        _form.value = f.copy(guardando = true, errores = emptyMap(), error = null)
        viewModelScope.launch {
            val body = mapOf("contacto_id" to quien, "descripcion" to f.descripcion.trim(), "monto" to f.monto, "comentario" to f.comentario.trim().ifBlank { null })
            when (val r = repo.vincularMovimiento(f.clase, f.id, body)) {
                is Resultado.Ok -> {
                    _form.value = null
                    repo.olvidar() // pudo crearse un contacto nuevo
                    alTerminar("Listo: queda como deuda de ${Formato.dinero(f.monto)}.")
                }
                is Resultado.Falla -> _form.value = f.copy(guardando = false, errores = r.campos, error = r.mensaje)
            }
        }
    }
}

/** Botón de la fila de un gasto que se puede ligar a una deuda. */
@Composable
fun BotonMeLoDebe(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = "Me lo debe (alguien te debe este gasto)", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}

@Composable
fun HojaMeLoDebe(vm: MeLoDebeViewModel, alTerminar: (String) -> Unit) {
    val form by vm.form.collectAsStateWithLifecycle()
    val contactos by vm.contactos.collectAsStateWithLifecycle()
    val f = form ?: return
    HojaFormulario("Me lo debe", "Guardar", f.guardando, vm::cerrar, { vm.guardar(alTerminar) }, error = f.error?.takeIf { f.errores.isEmpty() }) {
        Text(f.resumen, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Desplegable("¿Quién te lo debe?", contactos.filter { it.activo || it.id == f.contactoId }.map<Contacto, Pair<Int?, String>> { it.id to it.nombreCompleto } + (NUEVO to "Nuevo contacto…"),
            f.contactoId, { vm.cambiar(f.copy(contactoId = it)) }, Modifier.fillMaxWidth(), f.errores["contacto_id"].takeIf { f.contactoId != NUEVO })
        if (f.contactoId == NUEVO) CampoTexto("Nombre del contacto nuevo", f.nombreNuevo, { vm.cambiar(f.copy(nombreNuevo = it)) }, f.errores["contacto_id"])
        CampoTexto("Descripción de la deuda", f.descripcion, { vm.cambiar(f.copy(descripcion = it)) }, f.errores["descripcion"])
        CampoMonto("¿Cuánto te debe?", f.monto, { vm.cambiar(f.copy(monto = it)) }, error = f.errores["monto"],
            apoyo = "Por el monto completo, el gasto pasa a «Préstamos a terceros» (deja de contar como gasto tuyo); por una parte, conserva su categoría.")
        CampoTexto("Comentario (opcional)", f.comentario, { vm.cambiar(f.copy(comentario = it)) }, f.errores["comentario"])
        Text("Desde ahora se modifica desde el contacto, y si eliminas la deuda el gasto se queda.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
