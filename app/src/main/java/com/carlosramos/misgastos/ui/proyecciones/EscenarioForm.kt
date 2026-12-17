package com.carlosramos.misgastos.ui.proyecciones

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.carlosramos.misgastos.data.remote.dto.DeudaProyeccion
import com.carlosramos.misgastos.data.remote.dto.EscenarioBody
import com.carlosramos.misgastos.data.remote.dto.EscenarioMini
import com.carlosramos.misgastos.data.remote.dto.Palanca
import com.carlosramos.misgastos.ui.altas.CampoTexto
import com.carlosramos.misgastos.ui.altas.FilaInterruptor
import com.carlosramos.misgastos.ui.altas.soloNumero
import com.carlosramos.misgastos.ui.common.CampoMonto
import com.carlosramos.misgastos.ui.common.Confirmar
import com.carlosramos.misgastos.ui.common.Desplegable
import com.carlosramos.misgastos.ui.common.Formato
import com.carlosramos.misgastos.ui.common.HojaFormulario
import java.time.YearMonth

/** Escenario de una proyección (como el formulario de la web): datos generales, orden de pago, meta y palancas. */
data class FormEscenario(
    val id: Int? = null,
    val nombre: String = "",
    val modoTarjetas: String = "intereses",
    val perdidaRotar: String = "1",
    val sobrante: String = "abonar",
    val orden: String = "mas_cara",
    val prioridad: List<String> = emptyList(),
    val metaQue: String? = null,
    val metaMes: String? = null,
    val palancas: List<Palanca> = emptyList(),
    // La palanca que se está armando
    val tipo: String = "prestamo",
    val pDescripcion: String = "",
    val pMes: String = "",
    val pHasta: String? = null,
    val pMonto: String = "",
    val pTasa: String = "",
    val pPlazo: String = "60",
    val pComision: String = "",
    val pCuota: String = "",
    val pSale: Boolean = false,
    val pDestino: List<String> = emptyList(),
    val pDeuda: String? = null,
    val pError: String? = null,
    val guardando: Boolean = false,
    val errores: Map<String, String> = emptyMap(),
    val error: String? = null
) {
    companion object {
        fun nuevo(mesInicio: String) = FormEscenario(pMes = mesInicio)

        fun de(e: EscenarioMini, mesInicio: String): FormEscenario {
            val d = e.datos
            return FormEscenario(
                id = e.id, nombre = e.nombre, modoTarjetas = d?.modoTarjetas ?: "intereses",
                perdidaRotar = d?.perdidaRotar?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "1",
                sobrante = d?.sobrante ?: "abonar", orden = d?.orden ?: "mas_cara", prioridad = d?.prioridad.orEmpty(),
                metaQue = d?.meta?.que, metaMes = d?.meta?.mes, palancas = d?.palancas.orEmpty(), pMes = mesInicio
            )
        }
    }

    fun body() = EscenarioBody(
        nombre = nombre.trim(), modoTarjetas = modoTarjetas,
        perdidaRotar = if (modoTarjetas == "rotar") perdidaRotar.toDoubleOrNull() else null,
        sobrante = sobrante, orden = orden, prioridad = if (orden == "personalizado") prioridad else emptyList(),
        metaQue = metaQue, metaMes = metaQue?.let { metaMes }, palancas = palancas
    )

    /** Errores que se ven antes de mandar (el servidor revisa lo demás). */
    fun revisar(): Map<String, String> = buildMap {
        if (nombre.isBlank()) put("nombre", "Escribe el nombre del escenario.")
        if (orden == "personalizado" && prioridad.isEmpty()) put("prioridad", "Elige en qué orden pagar las deudas.")
        if (metaQue != null && metaMes == null) put("meta_mes", "Elige para cuándo quieres lograr la meta.")
    }

    /** Arma la palanca con lo escrito; null si falta algo (deja el aviso en [pError]). */
    fun palanca(): Pair<Palanca?, String?> {
        val monto = pMonto.toDoubleOrNull()
        val p = when (tipo) {
            "prestamo" -> Palanca(tipo, mes = pMes, monto = monto, tasa = pTasa.toDoubleOrNull(), plazo = pPlazo.toIntOrNull(),
                comision = pComision.toDoubleOrNull(), cuota = pCuota.toDoubleOrNull(), destino = pDestino.ifEmpty { null })
            "venta" -> Palanca(tipo, descripcion = pDescripcion.trim().ifBlank { null }, mes = pMes, monto = monto, destino = pDestino.ifEmpty { null })
            "gasto" -> Palanca(tipo, desde = pMes, hasta = pHasta, monto = monto)
            "ingreso" -> Palanca(tipo, descripcion = pDescripcion.trim().ifBlank { null }, desde = pMes, hasta = pHasta, monto = monto?.let { if (pSale) -it else it })
            "unico" -> Palanca(tipo, descripcion = pDescripcion.trim().ifBlank { null }, mes = pMes, monto = monto?.let { if (pSale) -it else it })
            "pagar" -> Palanca(tipo, mes = pMes, deuda = pDeuda, monto = monto)
            else -> Palanca(tipo, mes = pMes, deuda = pDeuda, tasa = pTasa.toDoubleOrNull(), plazo = pPlazo.toIntOrNull(), comision = pComision.toDoubleOrNull())
        }
        val faltan = buildList {
            if (p.mes.isNullOrBlank() && p.desde.isNullOrBlank()) add(if (tipo in listOf("gasto", "ingreso")) "desde" else "mes")
            if (tipo in listOf("prestamo", "venta", "gasto", "ingreso", "unico") && (monto == null || monto == 0.0)) add("monto")
            if (tipo in listOf("prestamo", "cuotas") && p.plazo == null) add("plazo")
            if (tipo in listOf("pagar", "cuotas") && p.deuda == null) add("deuda")
        }
        return if (faltan.isEmpty()) p to null else null to "Falta: ${faltan.joinToString(", ")}."
    }

    /** Limpia lo de la palanca recién agregada (deja tipo, mes y plazo para la siguiente). */
    fun sinPalanca() = copy(pDescripcion = "", pMonto = "", pComision = "", pCuota = "", pDestino = emptyList(), pSale = false, pError = null)
}

val TIPOS_PALANCA = listOf(
    "prestamo" to "Tomar un préstamo", "venta" to "Vender algo", "gasto" to "Cambiar el gasto de vida",
    "ingreso" to "Ingreso extra (o menos ingreso) al mes", "unico" to "Algo de una vez (aguinaldo, renta…)",
    "pagar" to "Pagar una deuda en un mes", "cuotas" to "Pasar una deuda a cuotas (ExtraYA, Minicuotas…)"
)

private val mesesCortos = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Sep", "Oct", "Nov", "Dic")
private fun nombreMes(m: String) = runCatching { mesesCortos[m.substring(5, 7).toInt() - 1] + " " + m.substring(0, 4) }.getOrDefault(m)

/** Meses "Y-m" desde [desde] (cuántos); si [actual] queda fuera, también va (para no perderlo al editar). */
private fun meses(desde: String, cuantos: Int, actual: String? = null): List<Pair<String, String>> {
    val inicio = runCatching { YearMonth.parse(desde) }.getOrDefault(YearMonth.now())
    val lista = (0 until cuantos).map { inicio.plusMonths(it.toLong()).toString() }
    return (if (actual != null && actual !in lista) listOf(actual) + lista else lista).map { it to nombreMes(it) }
}

/** Una línea por palanca, como en la web. */
fun resumenPalanca(p: Palanca, nombres: Map<String, String>): String {
    fun d(v: Double?) = Formato.dinero(v ?: 0.0)
    fun m(v: String?) = v?.let { nombreMes(it) }.orEmpty()
    val destinos = p.destino?.takeIf { it.isNotEmpty() }?.joinToString(", ") { nombres[it] ?: it }?.let { " → paga: $it" }.orEmpty()
    val rango = { " al mes desde ${m(p.desde)}" + (p.hasta?.let { " hasta ${m(it)}" } ?: "") }
    return when (p.tipo) {
        "prestamo" -> "Préstamo de ${d(p.monto)} en ${m(p.mes)} · ${p.tasa ?: 0} % · ${p.plazo} meses" +
            (p.cuota?.let { " · cuota ${d(it)}" } ?: "") + (p.comision?.let { " · comisión ${d(it)}" } ?: "") + destinos
        "venta" -> "Vender ${p.descripcion ?: "algo"} por ${d(p.monto)} en ${m(p.mes)}$destinos"
        "gasto" -> "Gasto de vida de ${d(p.monto)}" + rango()
        "ingreso" -> (if ((p.monto ?: 0.0) < 0) "Entra menos: " else "Ingreso extra de ") + d(kotlin.math.abs(p.monto ?: 0.0)) + rango() + (p.descripcion?.let { " ($it)" } ?: "")
        "unico" -> (if ((p.monto ?: 0.0) < 0) "Sale " else "Entra ") + d(kotlin.math.abs(p.monto ?: 0.0)) + " en ${m(p.mes)}" + (p.descripcion?.let { " · $it" } ?: "")
        "pagar" -> "Pagar " + (p.monto?.let { "${d(it)} de " } ?: "todo ") + (nombres[p.deuda] ?: p.deuda.orEmpty()) + " en ${m(p.mes)}"
        else -> "Pasar ${nombres[p.deuda] ?: p.deuda.orEmpty()} a ${p.plazo} cuotas en ${m(p.mes)} · ${p.tasa ?: 0} %" + (p.comision?.let { " · comisión ${d(it)}" } ?: "")
    }
}

/** Elegir varias deudas en orden: se numeran según se van marcando. */
@Composable
private fun SeleccionOrdenada(etiqueta: String, opciones: List<Pair<String, String>>, seleccion: List<String>, onCambio: (List<String>) -> Unit, error: String? = null) {
    Column {
        Text(etiqueta, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        opciones.forEach { (clave, texto) ->
            val i = seleccion.indexOf(clave)
            Row(Modifier.fillMaxWidth().clickable { onCambio(if (i >= 0) seleccion - clave else seleccion + clave) }, verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = i >= 0, onCheckedChange = { onCambio(if (i >= 0) seleccion - clave else seleccion + clave) })
                Text(if (i >= 0) "${i + 1}. $texto" else texto, style = MaterialTheme.typography.bodyMedium)
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun Segmentos(opciones: List<Pair<String, String>>, seleccion: String, onCambio: (String) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        opciones.forEachIndexed { i, (clave, texto) ->
            SegmentedButton(selected = seleccion == clave, onClick = { onCambio(clave) }, shape = SegmentedButtonDefaults.itemShape(i, opciones.size)) { Text(texto, maxLines = 1) }
        }
    }
}

@Composable
fun HojaEscenario(
    f: FormEscenario,
    mesInicio: String,
    deudas: List<DeudaProyeccion>,
    onCambio: (FormEscenario) -> Unit,
    onGuardar: () -> Unit,
    onEliminar: () -> Unit,
    onCerrar: () -> Unit
) {
    var borrar by remember { mutableStateOf(false) }
    // Sin la hipoteca, como en la web
    val sinHipoteca = deudas.filterNot { it.hipoteca }
    val nombres = sinHipoteca.associate { it.clave to it.nombre }
    val opcionesDeudas = sinHipoteca.map { it.clave to "${it.nombre} · ${Formato.dinero(it.saldo)}" }
    HojaFormulario(
        titulo = if (f.id == null) "Nuevo escenario" else "Editar escenario", accion = "Guardar", guardando = f.guardando,
        onCerrar = onCerrar, onAccion = onGuardar, error = f.error?.takeIf { f.errores.isEmpty() },
        extra = if (f.id != null) ({ OutlinedButton(onClick = { borrar = true }, enabled = !f.guardando) { Text("Eliminar", color = MaterialTheme.colorScheme.error) } }) else null
    ) {
        CampoTexto("Nombre del escenario", f.nombre, { onCambio(f.copy(nombre = it)) }, f.errores["nombre"], apoyo = "Ej: Préstamo BAC y vender el Kia")

        Text("Las tarjetas…", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Segmentos(listOf("intereses" to "Pagan intereses", "rotar" to "Se rotan (avances)"), f.modoTarjetas) { onCambio(f.copy(modoTarjetas = it)) }
        if (f.modoTarjetas == "rotar") CampoTexto("% que se pierde al mes", f.perdidaRotar, { onCambio(f.copy(perdidaRotar = soloNumero(it))) }, f.errores["perdida_rotar"], numerico = true)

        Text("Cuando ya no haya tarjetas ni personas", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Segmentos(listOf("abonar" to "Abonar a préstamos", "ahorrar" to "Ahorrarlo"), f.sobrante) { onCambio(f.copy(sobrante = it)) }

        Desplegable("Lo que sobra paga primero…", listOf("mas_cara" to "La deuda más cara (menos intereses)", "mas_pequena" to "La más pequeña (salen rápido)", "personalizado" to "El orden que yo elija"),
            f.orden, { onCambio(f.copy(orden = it)) }, Modifier.fillMaxWidth())
        if (f.orden == "personalizado") SeleccionOrdenada("Primero estas, en este orden (luego las demás)", opcionesDeudas, f.prioridad, { onCambio(f.copy(prioridad = it)) }, f.errores["prioridad"])

        val opcionesMeta = listOf<Pair<String?, String>>(null to "Sin meta", "tarjetas" to "Tarjetas en $0", "personas" to "Deudas con personas pagadas", "sin_deudas" to "Sin deudas (menos la hipoteca)") +
            sinHipoteca.map { it.clave to "Pagar ${it.nombre}" }
        Desplegable("Meta (opcional): quiero lograr…", opcionesMeta, f.metaQue, { onCambio(f.copy(metaQue = it)) }, Modifier.fillMaxWidth(), f.errores["meta_que"])
        if (f.metaQue != null) Desplegable("Para (mes)", meses(mesInicio, 180, f.metaMes), f.metaMes, { onCambio(f.copy(metaMes = it)) }, Modifier.fillMaxWidth(), f.errores["meta_mes"])

        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        Text("Palancas", style = MaterialTheme.typography.titleMedium)
        Text("Lo que cambia frente a «Si sigo igual». Sin palancas, el escenario solo cambia cómo se manejan las tarjetas.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        f.palancas.forEachIndexed { i, p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(resumenPalanca(p, nombres), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { onCambio(f.copy(palancas = f.palancas.filterIndexed { j, _ -> j != i })) }) { Text("Quitar", color = MaterialTheme.colorScheme.error) }
            }
        }
        f.errores["palancas"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

        // Armar una palanca
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Desplegable("Agregar una palanca", TIPOS_PALANCA, f.tipo, { onCambio(f.copy(tipo = it, pError = null)) }, Modifier.fillMaxWidth())
                val t = f.tipo
                if (t in listOf("venta", "ingreso", "unico")) CampoTexto("Descripción (opcional)", f.pDescripcion, { onCambio(f.copy(pDescripcion = it)) })
                Desplegable(if (t in listOf("gasto", "ingreso")) "Desde" else "Mes", meses(mesInicio, 120, f.pMes.ifBlank { null }), f.pMes.ifBlank { null }, { onCambio(f.copy(pMes = it)) }, Modifier.fillMaxWidth())
                if (t in listOf("gasto", "ingreso")) Desplegable("Hasta (opcional)", listOf<Pair<String?, String>>(null to "Sin fin") + meses(mesInicio, 120, f.pHasta), f.pHasta, { onCambio(f.copy(pHasta = it)) }, Modifier.fillMaxWidth())
                if (t in listOf("pagar", "cuotas")) Desplegable("Deuda", opcionesDeudas, f.pDeuda, { onCambio(f.copy(pDeuda = it)) }, Modifier.fillMaxWidth())
                if (t != "cuotas") CampoMonto(if (t == "pagar") "Monto (vacío = toda la deuda)" else "Monto", f.pMonto, { onCambio(f.copy(pMonto = it)) })
                if (t in listOf("prestamo", "cuotas")) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CampoTexto("Tasa anual %", f.pTasa, { onCambio(f.copy(pTasa = soloNumero(it))) }, modifier = Modifier.weight(1f), numerico = true)
                        CampoTexto("Plazo (meses)", f.pPlazo, { onCambio(f.copy(pPlazo = soloNumero(it, false))) }, modifier = Modifier.weight(1f), numerico = true)
                    }
                    CampoMonto("Comisión (opcional)", f.pComision, { onCambio(f.copy(pComision = it)) })
                }
                if (t == "prestamo") CampoMonto("Cuota (opcional, si te la dieron)", f.pCuota, { onCambio(f.copy(pCuota = it)) })
                if (t == "unico") FilaInterruptor("Es un gasto", f.pSale, { onCambio(f.copy(pSale = it)) }, "Márcalo si es dinero que sale (la renta de abril); sin marcar, entra (aguinaldo).")
                if (t == "ingreso") FilaInterruptor("Entra menos", f.pSale, { onCambio(f.copy(pSale = it)) }, "Márcalo si al mes entrará menos (se resta).")
                if (t in listOf("prestamo", "venta")) SeleccionOrdenada("¿Qué deudas paga primero? (en ese orden)", opcionesDeudas, f.pDestino, { onCambio(f.copy(pDestino = it)) })
                f.pError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                OutlinedButton(onClick = {
                    val (p, falta) = f.palanca()
                    onCambio(if (p != null) f.sinPalanca().copy(palancas = f.palancas + p) else f.copy(pError = falta))
                }, modifier = Modifier.align(Alignment.End)) { Text("Agregar palanca") }
            }
        }
    }
    if (borrar) Confirmar("¿Eliminar este escenario?", "«${f.nombre}» se borra; tus datos reales no cambian.", "Eliminar",
        onConfirmar = { borrar = false; onEliminar() }, onCancelar = { borrar = false })
}
