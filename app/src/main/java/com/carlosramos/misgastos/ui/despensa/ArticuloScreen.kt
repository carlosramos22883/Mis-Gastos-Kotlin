package com.carlosramos.misgastos.ui.despensa

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.carlosramos.misgastos.data.remote.dto.Articulo
import com.carlosramos.misgastos.data.remote.dto.ArticuloBody
import com.carlosramos.misgastos.data.remote.dto.ValoresDespensa
import com.carlosramos.misgastos.data.repository.FinanzasRepository
import com.carlosramos.misgastos.data.repository.Resultado
import com.carlosramos.misgastos.ui.common.Avatar
import com.carlosramos.misgastos.ui.common.CampoFecha
import com.carlosramos.misgastos.ui.common.Cargando
import com.carlosramos.misgastos.ui.common.Confirmar
import com.carlosramos.misgastos.ui.common.Desplegable
import com.carlosramos.misgastos.ui.common.ErrorConReintento
import com.carlosramos.misgastos.ui.common.Formato
import com.carlosramos.misgastos.ui.common.Insignia
import com.carlosramos.misgastos.ui.common.Seccion
import com.carlosramos.misgastos.ui.common.Semantica
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Lo que se escribe en el formulario de un artículo (texto tal cual; se convierte al guardar). */
data class FormArticulo(
    val nombre: String = "", val categoria: Int? = null, val importancia: String = "basico", val duracion: String = "duradero",
    val ideal: String = "", val avisar: String = "", val enCasa: String = "", val venceEl: String = "", val margen: String = "", val notas: String = "", val activo: Boolean = true
) {
    fun body() = ArticuloBody(
        nombre.trim(), categoria, importancia, duracion, ideal.toIntOrNull(), avisar.toIntOrNull(), enCasa.toIntOrNull(),
        venceEl.ifBlank { null }.takeIf { duracion == "perecedero" }, margen.toIntOrNull(), notas.trim().ifBlank { null }, activo
    )

    companion object {
        fun de(a: Articulo) = FormArticulo(a.nombre, a.categoriaDespensaId, a.importancia, a.duracion, a.cantidadIdeal?.toString().orEmpty(),
            a.avisarCuando?.toString().orEmpty(), a.estado?.enCasa?.toString().orEmpty(), a.estado?.venceEl.orEmpty(), a.margen?.toString().orEmpty(), a.notas.orEmpty(), a.activo)
    }
}

data class ArticuloEstado(
    val cargando: Boolean = true,
    val error: String? = null,
    val articulo: Articulo? = null,
    val form: FormArticulo = FormArticulo(),
    val categorias: List<Pair<Int, String>> = emptyList(),
    val valores: ValoresDespensa? = null,
    val guardando: Boolean = false,
    val ordenando: Boolean = false,
    val errores: Map<String, String> = emptyMap(),
    val mensaje: String? = null,
    val listo: Boolean = false
)

@HiltViewModel
class ArticuloViewModel @Inject constructor(private val repo: FinanzasRepository, guardado: SavedStateHandle) : ViewModel() {
    private val idInicial = guardado.get<Int>("id")?.takeIf { it > 0 }
    private val _estado = MutableStateFlow(ArticuloEstado())
    val estado = _estado.asStateFlow()

    fun cargar() = viewModelScope.launch {
        var e = _estado.value
        if (e.valores == null) {
            when (val c = repo.catalogos()) {
                is Resultado.Ok -> e = e.copy(categorias = c.datos.categoriasDespensa.orEmpty().map { it.id to it.nombre }, valores = c.datos.despensa)
                is Resultado.Falla -> { _estado.value = e.copy(cargando = false, error = c.mensaje); return@launch }
            }
        }
        val id = e.articulo?.id ?: idInicial
        e = if (id != null) when (val r = repo.articulo(id)) {
            is Resultado.Ok -> e.copy(cargando = false, error = null, articulo = r.datos, form = if (e.articulo == null) FormArticulo.de(r.datos) else e.form)
            is Resultado.Falla -> e.copy(cargando = false, error = r.mensaje)
        } else e.copy(cargando = false, form = if (e.form.categoria == null) e.form.copy(categoria = e.categorias.firstOrNull()?.first) else e.form)
        _estado.value = e
    }

    fun cambiar(f: FormArticulo) { _estado.value = _estado.value.copy(form = f) }
    fun mensajeVisto() { _estado.value = _estado.value.copy(mensaje = null) }

    fun guardar() = viewModelScope.launch {
        val e = _estado.value
        _estado.value = e.copy(guardando = true, errores = emptyMap())
        _estado.value = when (val r = repo.guardarArticulo(e.articulo?.id, e.form.body())) {
            is Resultado.Ok -> _estado.value.copy(guardando = false, articulo = r.datos, form = FormArticulo.de(r.datos),
                mensaje = if (e.articulo == null) "Listo. Ahora agrégale las marcas o presentaciones que aceptas." else "Guardado.")
            is Resultado.Falla -> _estado.value.copy(guardando = false, errores = r.campos, mensaje = r.mensaje)
        }
    }

    /** Sube (-1) o baja (+1) una opción en el orden de preferencia. */
    fun mover(i: Int, paso: Int) = viewModelScope.launch {
        val a = _estado.value.articulo ?: return@launch
        val j = i + paso
        if (j !in a.opciones.indices) return@launch
        val ids = a.opciones.map { it.id }.toMutableList().apply { val t = this[i]; this[i] = this[j]; this[j] = t }
        _estado.value = _estado.value.copy(ordenando = true)
        _estado.value = when (val r = repo.ordenarOpciones(a.id, ids)) {
            is Resultado.Ok -> _estado.value.copy(ordenando = false, articulo = r.datos)
            is Resultado.Falla -> _estado.value.copy(ordenando = false, mensaje = r.mensaje)
        }
    }

    fun eliminar() = viewModelScope.launch {
        val id = _estado.value.articulo?.id ?: return@launch
        when (val r = repo.eliminarArticulo(id)) {
            is Resultado.Ok -> _estado.value = _estado.value.copy(listo = true, mensaje = if (r.datos) null else "Tenía historial: quedó en «Ya no los compro».")
            is Resultado.Falla -> _estado.value = _estado.value.copy(mensaje = r.mensaje)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticuloScreen(onVolver: () -> Unit, onOpcion: (Int) -> Unit, onNuevaOpcion: (Int) -> Unit, viewModel: ArticuloViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var confirmarEliminar by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.cargar() } // también al volver de una opción
    LaunchedEffect(estado.mensaje) { estado.mensaje?.let { snackbar.showSnackbar(it); viewModel.mensajeVisto() } }
    LaunchedEffect(estado.listo) { if (estado.listo) onVolver() }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(estado.articulo?.nombre ?: "Agregar a la despensa") }, windowInsets = WindowInsets(0),
                navigationIcon = { IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") } },
                actions = { if (estado.articulo != null) IconButton(onClick = { confirmarEliminar = true }) { Icon(Icons.Default.Delete, contentDescription = "Eliminar") } }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { relleno ->
        when {
            estado.cargando -> Cargando(Modifier.padding(relleno))
            estado.error != null -> ErrorConReintento(estado.error!!, { viewModel.cargar() }, Modifier.padding(relleno))
            else -> Column(Modifier.padding(relleno).fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                estado.articulo?.let { a ->
                    Opciones(a, estado.ordenando, onMover = { i, p -> viewModel.mover(i, p) }, onOpcion = onOpcion, onNueva = { onNuevaOpcion(a.id) })
                    Donde(a)
                }
                if (estado.articulo == null) Text("Escribe lo que se acaba en casa, en general: «Cereal», «Soda», «Papel higiénico». Después le agregas las marcas y presentaciones que aceptas.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Formulario(estado, viewModel)
            }
        }
    }
    if (confirmarEliminar) Confirmar("¿Eliminar ${estado.articulo?.nombre.orEmpty()}?", "Se borra con sus opciones. Si tiene historial de precios o compras, se archiva en «Ya no los compro».", "Eliminar",
        { confirmarEliminar = false; viewModel.eliminar() }, { confirmarEliminar = false })
}

@Composable
private fun Opciones(a: Articulo, ordenando: Boolean, onMover: (Int, Int) -> Unit, onOpcion: (Int) -> Unit, onNueva: () -> Unit) {
    Seccion(if (a.opciones.size > 1) "Opciones · tu favorita primero" else "Opciones", accion = { TextButton(onClick = onNueva) { Text("Agregar") } }) {
        if (a.opciones.isEmpty()) Text("Agrega las marcas o presentaciones que aceptas (ej. Zucaritas, Choco Krispis…).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        a.opciones.forEachIndexed { i, o ->
            val conviene = a.opciones.size > 1 && a.sugerida?.productoId == o.id
            Row(Modifier.fillMaxWidth().clickable { onOpcion(o.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                if (a.opciones.size > 1) Column {
                    IconButton(onClick = { onMover(i, -1) }, enabled = !ordenando && i > 0) { Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Subir ${o.nombreOpcion}") }
                    IconButton(onClick = { onMover(i, 1) }, enabled = !ordenando && i < a.opciones.lastIndex) { Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Bajar ${o.nombreOpcion}") }
                }
                Avatar(o.fotoUrl, o.nombreOpcion, tamano = 44.dp, cuadrado = true)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text((if (i == 0 && a.opciones.size > 1) "★ " else "") + o.nombreOpcion, fontWeight = FontWeight.SemiBold)
                    Text(o.mejorPrecio?.let { "${Formato.dinero(it.precio)} en ${it.tienda}" + (it.porMedida?.let { m -> " · $m" } ?: "") + " · ${it.cuando}" } ?: "Sin precios",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (conviene) Insignia("Conviene", Semantica.ingreso)
                }
            }
            HorizontalDivider()
        }
    }
}

/** Todos los precios de sus opciones, de la más conveniente a la menos, con la sugerida. */
@Composable
private fun Donde(a: Articulo) {
    val precios = a.precios.orEmpty()
    if (precios.isEmpty()) return
    Seccion("Dónde conviene") {
        a.sugerida?.let { s ->
            Text("Conviene " + (if (a.opciones.size > 1) "${s.opcion} en " else "") + "${s.tienda}: ${Formato.dinero(s.precio)}" + (s.porMedida?.let { " ($it)" } ?: ""),
                color = Semantica.ingreso, fontWeight = FontWeight.SemiBold)
            a.margen?.takeIf { it > 0 }?.let { Text("Prefieres la de más arriba si cuesta hasta $it % más.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        precios.forEach { p ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(listOfNotNull(p.opcion.takeIf { a.opciones.size > 1 }, p.tienda, p.porMedida).joinToString(" · "), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (p.sugerida) FontWeight.SemiBold else null, color = if (p.sugerida) Semantica.ingreso else MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${Formato.dinero(p.precio)}  ${p.cuando}", style = MaterialTheme.typography.bodySmall, color = if (p.viejo) Semantica.aviso else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Formulario(estado: ArticuloEstado, vm: ArticuloViewModel) {
    val f = estado.form
    val err = estado.errores
    val v = estado.valores
    if (estado.articulo != null) Text("Datos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    OutlinedTextField(f.nombre, { vm.cambiar(f.copy(nombre = it)) }, label = { Text("¿Qué es? (ej. Cereal)") }, isError = err["nombre"] != null,
        supportingText = err["nombre"]?.let { { Text(it) } }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Desplegable("Categoría", estado.categorias, f.categoria, { vm.cambiar(f.copy(categoria = it)) }, error = err["categoria_despensa_id"])
    Desplegable("Importancia", v?.importancias?.toList().orEmpty(), f.importancia, { vm.cambiar(f.copy(importancia = it)) })
    Desplegable("Duración", v?.duraciones?.toList().orEmpty(), f.duracion, { vm.cambiar(f.copy(duracion = it)) })
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Numero("Cantidad ideal", f.ideal, err["cantidad_ideal"], Modifier.weight(1f)) { vm.cambiar(f.copy(ideal = it)) }
        Numero("Avisar cuando queden", f.avisar, err["avisar_cuando"], Modifier.weight(1f)) { vm.cambiar(f.copy(avisar = it)) }
    }
    Numero("Cuántos hay en casa (vacío = no llevar la cuenta)", f.enCasa, err["en_casa"], Modifier.fillMaxWidth()) { vm.cambiar(f.copy(enCasa = it)) }
    if (f.duracion == "perecedero") {
        CampoFecha("Vence el", f.venceEl, { vm.cambiar(f.copy(venceEl = it)) }, null, null, err["vence_el"])
        if (f.venceEl.isNotBlank()) TextButton(onClick = { vm.cambiar(f.copy(venceEl = "")) }) { Text("Quitar la fecha") }
    }
    OutlinedTextField(f.margen, { vm.cambiar(f.copy(margen = it.filter { c -> c.isDigit() }.take(3))) }, label = { Text("Pago hasta este % más por la de más arriba") },
        isError = err["margen"] != null, supportingText = { Text(err["margen"] ?: "Vacío: siempre la más barata (si empatan, la de más arriba). Con 10, cada opción le gana a la de abajo si no cuesta más de 10 % más.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.fillMaxWidth())
    OutlinedTextField(f.notas, { vm.cambiar(f.copy(notas = it)) }, label = { Text("Notas") }, modifier = Modifier.fillMaxWidth())
    if (estado.articulo != null) Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Lo sigo comprando", Modifier.weight(1f))
        Switch(f.activo, { vm.cambiar(f.copy(activo = it)) })
    }
    Button(onClick = { vm.guardar() }, enabled = !estado.guardando, modifier = Modifier.fillMaxWidth()) {
        Text(if (estado.guardando) "Guardando…" else if (estado.articulo == null) "Siguiente: sus opciones" else "Guardar")
    }
}
