package com.carlosramos.misgastos.ui.tarjetas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.carlosramos.misgastos.data.remote.dto.CompraCuotas
import com.carlosramos.misgastos.data.remote.dto.ComprasCuotas
import com.carlosramos.misgastos.data.remote.dto.PlanCompraBody
import com.carlosramos.misgastos.data.repository.FinanzasRepository
import com.carlosramos.misgastos.data.repository.Resultado
import com.carlosramos.misgastos.ui.common.CampoMonto
import com.carlosramos.misgastos.ui.common.Cargando
import com.carlosramos.misgastos.ui.common.ErrorConReintento
import com.carlosramos.misgastos.ui.common.FilaValor
import com.carlosramos.misgastos.ui.common.Formato
import com.carlosramos.misgastos.ui.common.HojaFormulario
import com.carlosramos.misgastos.ui.common.Insignia
import com.carlosramos.misgastos.ui.common.Seccion
import com.carlosramos.misgastos.ui.common.Semantica
import com.carlosramos.misgastos.ui.common.Vacio
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

// ---------- Lista: todas las compras en cuotas con lo que se debe ----------

data class ComprasCuotasEstado(val cargando: Boolean = true, val error: String? = null, val datos: ComprasCuotas? = null, val todas: Boolean = false)

@HiltViewModel
class ComprasCuotasViewModel @Inject constructor(private val repo: FinanzasRepository) : ViewModel() {
    private val _estado = MutableStateFlow(ComprasCuotasEstado())
    val estado = _estado.asStateFlow()

    init { cargar() }

    fun cargar(todas: Boolean = _estado.value.todas) = viewModelScope.launch {
        _estado.value = _estado.value.copy(error = null, todas = todas)
        _estado.value = when (val r = repo.comprasEnCuotas(todas)) {
            is Resultado.Ok -> _estado.value.copy(cargando = false, datos = r.datos)
            is Resultado.Falla -> _estado.value.copy(cargando = false, error = r.mensaje)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComprasCuotasScreen(onAbrir: (Int) -> Unit, onVolver: () -> Unit, viewModel: ComprasCuotasViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Compras en cuotas") }, windowInsets = WindowInsets(0),
                navigationIcon = { IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") } }
            )
        }
    ) { relleno ->
        val d = estado.datos
        when {
            estado.cargando -> Cargando(Modifier.padding(relleno))
            d == null -> ErrorConReintento(estado.error ?: "No se pudo cargar.", { viewModel.cargar() }, Modifier.padding(relleno))
            else -> LazyColumn(Modifier.padding(relleno).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Seccion("Lo que debo en cuotas") {
                        FilaValor("Debo", Formato.dinero(d.totales.debo), Semantica.egreso, negrita = true)
                        FilaValor("Total de las compras", Formato.dinero(d.totales.total))
                        FilaValor("Ya pagado", Formato.dinero(d.totales.pagado), Semantica.ingreso)
                        FilaValor("Próximas cuotas", Formato.dinero(d.totales.proximas))
                        Text("«Ya pagado» incluye las cuotas pagadas antes de registrar cada compra.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !estado.todas, onClick = { viewModel.cargar(false) }, label = { Text("Las que debo") })
                        FilterChip(selected = estado.todas, onClick = { viewModel.cargar(true) }, label = { Text("También terminadas") })
                    }
                }
                if (d.compras.isEmpty()) item { Vacio(if (estado.todas) "No hay compras en cuotas." else "No debes ninguna compra en cuotas.") }
                items(d.compras, key = { it.id }) { c -> TarjetaCompra(c) { onAbrir(c.id) } }
            }
        }
    }
}

@Composable
private fun TarjetaCompra(c: CompraCuotas, onClick: () -> Unit) {
    Seccion(c.descripcion, modifier = Modifier.clickable(onClick = onClick), accion = {
        Text(Formato.dinero(c.debo), color = if ((c.debo.toDoubleOrNull() ?: 0.0) > 0) Semantica.egreso else Semantica.ingreso, fontWeight = FontWeight.SemiBold)
    }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(Formato.color(c.tarjeta.color)))
            Spacer(Modifier.width(6.dp))
            Text("${c.tarjeta.nombre.orEmpty()} · ${c.plazo} cuotas de ${Formato.dinero(c.cuota)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        c.deuda?.let { Text("Te la debe ${it.contacto}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.padding(top = 6.dp))
        LinearProgressIndicator(progress = { if (c.plazo > 0) c.pagadas.toFloat() / c.plazo else 0f }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.padding(top = 6.dp))
        Text("${c.pagadas} de ${c.plazo} pagadas · total ${Formato.dinero(c.total)} · pagado ${Formato.dinero(c.pagado)}", style = MaterialTheme.typography.bodySmall)
        c.proxima?.let {
            Text("Próxima: cuota ${it.numero} de ${Formato.dinero(it.monto)}, se paga el ${Formato.fechaCorta(it.fechaLimite)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------- Detalle: el plan y cada cuota ----------

data class FormPlan(val previas: String, val plazo: String, val montoOriginal: String, val guardando: Boolean = false, val errores: Map<String, String> = emptyMap(), val error: String? = null)

data class CompraCuotasEstado(val cargando: Boolean = true, val error: String? = null, val compra: CompraCuotas? = null, val mensaje: String? = null)

@HiltViewModel
class CompraCuotasViewModel @Inject constructor(private val repo: FinanzasRepository, estadoGuardado: SavedStateHandle) : ViewModel() {
    private val id: Int = estadoGuardado["id"] ?: 0
    private val _estado = MutableStateFlow(CompraCuotasEstado())
    val estado = _estado.asStateFlow()
    private val _plan = MutableStateFlow<FormPlan?>(null)
    val plan = _plan.asStateFlow()

    init { cargar() }

    fun cargar() = viewModelScope.launch {
        _estado.value = _estado.value.copy(error = null)
        _estado.value = when (val r = repo.compraEnCuotas(id)) {
            is Resultado.Ok -> _estado.value.copy(cargando = false, compra = r.datos)
            is Resultado.Falla -> _estado.value.copy(cargando = false, error = r.mensaje)
        }
    }

    fun mensajeVisto() { _estado.value = _estado.value.copy(mensaje = null) }

    fun abrirPlan() {
        val c = _estado.value.compra ?: return
        _plan.value = FormPlan(c.cuotasPrevias.toString(), (c.plazoOriginal ?: c.plazo).toString(), c.montoOriginal.orEmpty())
    }

    fun cambiarPlan(f: FormPlan) { _plan.value = f }
    fun cerrarPlan() { _plan.value = null }

    fun guardarPlan() {
        val f = _plan.value ?: return
        val errores = buildMap {
            if (f.previas.isNotBlank() && f.previas.toIntOrNull() == null) put("cuotas_previas", "Escribe un número entero.")
            if (f.plazo.isNotBlank() && f.plazo.toIntOrNull() == null) put("plazo_original", "Escribe un número entero.")
            if (f.montoOriginal.isNotBlank() && !Formato.montoValido(f.montoOriginal)) put("monto_original", "Monto positivo con máximo dos decimales.")
        }
        if (errores.isNotEmpty()) { _plan.value = f.copy(errores = errores); return }
        _plan.value = f.copy(guardando = true, errores = emptyMap(), error = null)
        viewModelScope.launch {
            val body = PlanCompraBody(f.previas.toIntOrNull() ?: 0, f.plazo.toIntOrNull(), f.montoOriginal.ifBlank { null })
            when (val r = repo.planCompra(id, body)) {
                is Resultado.Ok -> { _plan.value = null; _estado.value = _estado.value.copy(compra = r.datos, mensaje = "Plan actualizado.") }
                is Resultado.Falla -> _plan.value = f.copy(guardando = false, errores = r.campos, error = r.mensaje)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompraCuotasScreen(onVolver: () -> Unit, onAbrirContacto: (Int) -> Unit, onAbrirTarjeta: (Int) -> Unit, viewModel: CompraCuotasViewModel = hiltViewModel()) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val plan by viewModel.plan.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(estado.mensaje) { estado.mensaje?.let { snackbar.showSnackbar(it); viewModel.mensajeVisto() } }
    val c = estado.compra
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(c?.descripcion ?: "Compra en cuotas", maxLines = 1, overflow = TextOverflow.Ellipsis) }, windowInsets = WindowInsets(0),
                navigationIcon = { IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") } },
                actions = { if (c != null) IconButton(onClick = viewModel::abrirPlan) { Icon(Icons.Default.Edit, contentDescription = "Datos del plan") } }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { relleno ->
        when {
            estado.cargando -> Cargando(Modifier.padding(relleno))
            c == null -> ErrorConReintento(estado.error ?: "No se pudo cargar.", { viewModel.cargar() }, Modifier.padding(relleno))
            else -> LazyColumn(Modifier.padding(relleno).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Seccion("${c.tarjeta.nombre.orEmpty()} · ${c.plazo} cuotas de ${Formato.dinero(c.cuota)}") {
                        FilaValor("Total de la compra", Formato.dinero(c.total))
                        FilaValor("Pagado (${c.pagadas} de ${c.plazo})", Formato.dinero(c.pagado), Semantica.ingreso)
                        FilaValor("Debo", Formato.dinero(c.debo), Semantica.egreso, negrita = true)
                        if ((c.facturadoPendiente.toDoubleOrNull() ?: 0.0) > 0) FilaValor("Ya en el estado de cuenta", Formato.dinero(c.facturadoPendiente))
                        FilaValor("Por facturar", Formato.dinero(c.porFacturar))
                        c.termina?.let { FilaValor("Última cuota se paga el", Formato.fechaCorta(it)) }
                        if (c.cuotasPrevias > 0) Text("Se registró a medio plan: las primeras ${c.cuotasPrevias} cuotas ya estaban pagadas (${Formato.dinero(c.pagadoAntes)}).",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FilaValor("Ver la tarjeta", "›", onClick = { onAbrirTarjeta(c.tarjeta.id) })
                    }
                }
                c.deuda?.let { d ->
                    item {
                        Seccion("Te la debe ${d.contacto}") {
                            FilaValor("Te ha pagado", Formato.dinero(d.pagado), Semantica.ingreso)
                            FilaValor("Te debe", Formato.dinero(d.pendiente), negrita = true)
                            if ((d.vencido.toDoubleOrNull() ?: 0.0) > 0) FilaValor("Ya vencido", Formato.dinero(d.vencido), Semantica.egreso)
                            Text("Lo que te pague o adelante no cambia lo que tú le debes a la tarjeta.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FilaValor("Ver sus cuotas", "›", onClick = { onAbrirContacto(d.contactoId) })
                        }
                    }
                }
                item {
                    Seccion("Cuotas") {
                        if (c.cuotasPrevias > 0) FilaValor("1 a ${c.cuotasPrevias} · antes de registrarla", Formato.dinero(c.pagadoAntes), Semantica.ingreso)
                        c.cuotas.orEmpty().forEach { q ->
                            val (texto, color) = when (q.estado) {
                                "pagada" -> "Pagada" to Semantica.ingreso
                                "facturada" -> "En el estado de cuenta" to Semantica.aviso
                                else -> "Por facturar" to MaterialTheme.colorScheme.outline
                            }
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Cuota ${q.numero} de ${c.plazo} · ${Formato.dinero(q.monto)}", style = MaterialTheme.typography.bodyMedium)
                                    Text("Corte ${Formato.fechaCorta(q.fechaCorte)} · se paga el ${Formato.fechaCorta(q.fechaLimite)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Insignia(texto, color)
                            }
                        }
                    }
                }
            }
        }
    }

    plan?.let { f ->
        HojaFormulario(titulo = "Datos del plan", accion = "Guardar", guardando = f.guardando, onCerrar = viewModel::cerrarPlan, onAccion = viewModel::guardarPlan,
            error = f.error?.takeIf { f.errores.isEmpty() }) {
            Text("Si la registraste a medio plan, anota cuántas cuotas ya se habían pagado y el plazo del banco (en el estado de cuenta, por ejemplo «20/36»). No cambia lo que se cobra en la tarjeta.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(value = f.previas, onValueChange = { viewModel.cambiarPlan(f.copy(previas = it.filter(Char::isDigit))) }, label = { Text("Cuotas ya pagadas antes") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, isError = f.errores["cuotas_previas"] != null,
                supportingText = f.errores["cuotas_previas"]?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = f.plazo, onValueChange = { viewModel.cambiarPlan(f.copy(plazo = it.filter(Char::isDigit))) }, label = { Text("Plazo del banco (cuotas)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, isError = f.errores["plazo_original"] != null,
                supportingText = f.errores["plazo_original"]?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth())
            CampoMonto("Monto original (opcional)", f.montoOriginal, { viewModel.cambiarPlan(f.copy(montoOriginal = it)) }, error = f.errores["monto_original"],
                apoyo = "El «monto de desembolso» del estado de cuenta. Vacío: se calcula con las cuotas.")
        }
    }
}
