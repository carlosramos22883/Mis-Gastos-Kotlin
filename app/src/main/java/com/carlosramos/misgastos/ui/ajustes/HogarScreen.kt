package com.carlosramos.misgastos.ui.ajustes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.carlosramos.misgastos.data.remote.dto.Hogar
import com.carlosramos.misgastos.data.remote.dto.InvitacionRecibida
import com.carlosramos.misgastos.data.remote.dto.Miembro
import com.carlosramos.misgastos.data.repository.FinanzasRepository
import com.carlosramos.misgastos.data.repository.Resultado
import com.carlosramos.misgastos.ui.common.Avatar
import com.carlosramos.misgastos.ui.common.Cargando
import com.carlosramos.misgastos.ui.common.Confirmar
import com.carlosramos.misgastos.ui.common.ErrorConReintento
import com.carlosramos.misgastos.ui.common.Formato
import com.carlosramos.misgastos.ui.common.Insignia
import com.carlosramos.misgastos.ui.common.Seccion
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HogarEstado(
    val cargando: Boolean = true,
    val error: String? = null,
    val hogar: Hogar? = null,
    val usuarioId: Int? = null,
    val nombre: String = "",
    val email: String = "",
    val errores: Map<String, String> = emptyMap(),
    val ocupado: Boolean = false,
    val mensaje: String? = null
)

/** Hogar (como la web): nombre, miembros, invitaciones enviadas y recibidas, salir y quitar miembros. */
@HiltViewModel
class HogarViewModel @Inject constructor(private val repo: FinanzasRepository) : ViewModel() {
    private val _e = MutableStateFlow(HogarEstado())
    val estado = _e.asStateFlow()

    init { cargar() }

    fun cargar() = viewModelScope.launch {
        val yo = (repo.comunes() as? Resultado.Ok)?.datos?.usuarioId
        _e.value = when (val r = repo.hogar()) {
            is Resultado.Ok -> _e.value.copy(cargando = false, error = null, hogar = r.datos, usuarioId = yo, nombre = r.datos.nombre)
            is Resultado.Falla -> _e.value.copy(cargando = false, error = r.mensaje)
        }
    }

    fun cambiar(f: (HogarEstado) -> HogarEstado) { _e.value = f(_e.value) }
    fun mensajeVisto() = cambiar { it.copy(mensaje = null) }

    /** Ejecuta una acción; si sale bien, avisa, olvida los datos comunes (cambió el hogar) y recarga. */
    private fun hacer(texto: String, accion: suspend () -> Resultado<*>) {
        cambiar { it.copy(ocupado = true, errores = emptyMap()) }
        viewModelScope.launch {
            when (val r = accion()) {
                is Resultado.Ok -> { repo.olvidar(); cambiar { it.copy(ocupado = false, mensaje = texto, email = "") }; cargar() }
                is Resultado.Falla -> cambiar { it.copy(ocupado = false, errores = r.campos, mensaje = r.campos.values.firstOrNull() ?: r.mensaje) }
            }
        }
    }

    fun renombrar() {
        val n = _e.value.nombre.trim()
        if (n.isBlank()) { cambiar { it.copy(errores = mapOf("nombre" to "Escribe el nombre del hogar.")) }; return }
        hacer("Nombre guardado.") { repo.renombrarHogar(n) }
    }

    fun invitar() {
        val correo = _e.value.email.trim()
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(correo).matches()) { cambiar { it.copy(errores = mapOf("email" to "Escribe un correo válido.")) }; return }
        hacer("Invitación enviada a $correo.") { repo.invitar(correo) }
    }

    fun cancelarInvitacion(id: Int) = hacer("Invitación cancelada.") { repo.cancelarInvitacion(id) }
    fun aceptar(i: InvitacionRecibida) = hacer("Ahora eres parte de «${i.hogar}».") { repo.aceptarInvitacion(i.id) }
    fun rechazar(i: InvitacionRecibida) = hacer("Invitación rechazada.") { repo.rechazarInvitacion(i.id) }
    fun salir() = hacer("Saliste del hogar: empiezas con uno propio.") { repo.salirHogar() }
    fun quitar(m: Miembro) = hacer("${m.nombre} ya no es parte del hogar.") { repo.quitarMiembro(m.id) }
}

/** Una confirmación pendiente: título, texto, botón y la acción. */
private data class Pregunta(val titulo: String, val texto: String, val accion: String, val hacer: () -> Unit)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HogarScreen(onVolver: () -> Unit, viewModel: HogarViewModel = hiltViewModel()) {
    val e by viewModel.estado.collectAsStateWithLifecycle()
    val aviso = remember { SnackbarHostState() }
    var pregunta by remember { mutableStateOf<Pregunta?>(null) }
    LaunchedEffect(e.mensaje) { e.mensaje?.let { aviso.showSnackbar(it); viewModel.mensajeVisto() } }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text("Hogar") }, windowInsets = WindowInsets(0),
                navigationIcon = { IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver") } }
            )
        },
        snackbarHost = { SnackbarHost(aviso) }
    ) { relleno ->
        val h = e.hogar
        when {
            e.cargando -> Cargando(Modifier.padding(relleno))
            h == null -> ErrorConReintento(e.error ?: "No se pudo cargar el hogar.", { viewModel.cargar() }, Modifier.padding(relleno))
            else -> Column(Modifier.padding(relleno).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Invitaciones recibidas para unirse a otro hogar
                h.invitacionesRecibidas.forEach { i ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${i.invitadoPor ?: "Alguien"} te invitó a unirte a «${i.hogar}».", fontWeight = FontWeight.SemiBold)
                            Text(if (h.miembros.size == 1) "Lo que tienes registrado se sumará a ese hogar." else "Tus registros se quedarán en tu hogar actual.",
                                style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { pregunta = Pregunta("¿Rechazar invitación?", "No te unirás a «${i.hogar}».", "Rechazar") { viewModel.rechazar(i) } }, enabled = !e.ocupado) { Text("Rechazar") }
                                Button(onClick = {
                                    pregunta = Pregunta("¿Unirte al hogar?", "Compartirás el efectivo, las cuentas, las tarjetas y los compromisos de «${i.hogar}».", "Unirme") { viewModel.aceptar(i) }
                                }, enabled = !e.ocupado) { Text("Unirme") }
                            }
                        }
                    }
                }

                Seccion(if (h.esAdministrador) "Nombre del hogar" else h.nombre) {
                    if (h.esAdministrador) {
                        OutlinedTextField(e.nombre, { v -> viewModel.cambiar { it.copy(nombre = v) } }, label = { Text("Nombre del hogar") }, singleLine = true,
                            isError = e.errores["nombre"] != null, supportingText = e.errores["nombre"]?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth())
                        if (e.nombre.trim() != h.nombre) Button(onClick = viewModel::renombrar, enabled = !e.ocupado) { Text("Guardar nombre") }
                    }
                    Text("Los miembros comparten un solo fondo: efectivo, ciclo (corte el día ${if (h.fechaCorteDia == 31) "último" else h.fechaCorteDia}), categorías, compromisos, cuentas y tarjetas. " +
                        "Cada movimiento guarda quién lo hizo, y cada cuenta o tarjeta su titular.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Seccion("Miembros") {
                    h.miembros.forEach { m ->
                        val soyYo = m.id == e.usuarioId
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(Formato.urlAvatar(m.avatar), m.nombre)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(m.nombre + if (soyYo) " (tú)" else "", fontWeight = FontWeight.Medium)
                                Text(m.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (m.esAdministrador) Insignia("Administra", MaterialTheme.colorScheme.primary)
                        }
                        when {
                            soyYo && h.miembros.size > 1 -> TextButton(onClick = {
                                pregunta = Pregunta("¿Salir del hogar?", "Lo registrado se queda en el hogar y tú empezarás con uno propio, vacío.", "Salir") { viewModel.salir() }
                            }, enabled = !e.ocupado) { Text("Salir del hogar") }
                            !soyYo && h.esAdministrador -> TextButton(onClick = {
                                pregunta = Pregunta("¿Quitar a ${m.nombre}?", "Lo que registró se queda en el hogar.", "Quitar") { viewModel.quitar(m) }
                            }, enabled = !e.ocupado) { Text("Quitar del hogar", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }

                if (h.esAdministrador) Seccion("Invitar a alguien") {
                    OutlinedTextField(e.email, { v -> viewModel.cambiar { it.copy(email = v) } }, label = { Text("Correo electrónico") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        isError = e.errores["email"] != null, supportingText = e.errores["email"]?.let { { Text(it) } }, modifier = Modifier.fillMaxWidth())
                    Button(onClick = viewModel::invitar, enabled = !e.ocupado) { Text("Enviar invitación") }
                    h.invitacionesEnviadas.forEach { i ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(i.email)
                                Text("Pendiente desde ${Formato.fechaCorta(i.fecha)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { pregunta = Pregunta("¿Cancelar invitación?", "A ${i.email}.", "Cancelar invitación") { viewModel.cancelarInvitacion(i.id) } }, enabled = !e.ocupado) {
                                Text("Cancelar", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
    pregunta?.let { p -> Confirmar(p.titulo, p.texto, p.accion, { pregunta = null; p.hacer() }, { pregunta = null }) }
}
