package com.carlosramos.misgastos.data.remote.dto

import com.google.gson.annotations.SerializedName

// ---------- Eventos: dividir la cuenta (/api/eventos) ----------

/**
 * Un evento como una tabla: participantes (filas) × consumos/productos (columnas). En cada producto, "cantidades" =
 * cuántos pidió cada participante, en su orden. estado de un participante: pagador, festejado, hogar (pagó el hogar y
 * es un miembro), pendiente, parcial o pagado. fotoUrl = foto de la cuenta (con el token).
 */
data class Evento(
    val id: Int,
    @SerializedName("user_id") val userId: Int?,
    val nombre: String,
    val fecha: String,
    val lugar: String?,
    val comentario: String?,
    @SerializedName("propina_tipo") val propinaTipo: String,
    @SerializedName("propina_valor") val propinaValor: String,
    /** Envío y servicio: se dividen en partes iguales entre todos. */
    @SerializedName("cargos_valor") val cargosValor: String = "0.00",
    /** ninguna | todos (promocionValor repartido según el consumo de cada uno) | personas (la de cada participante) */
    @SerializedName("promocion_tipo") val promocionTipo: String = "ninguna",
    @SerializedName("promocion_valor") val promocionValor: String = "0.00",
    val origen: String?,
    @SerializedName("origen_valor") val origenValor: String?,
    @SerializedName("categoria_personal_id") val categoriaId: Int?,
    @SerializedName("pago_el_hogar") val pagoElHogar: Boolean,
    val subtotal: String,
    val propina: String,
    val cargos: String = "0.00",
    val promocion: String = "0.00",
    val total: String,
    @SerializedName("por_cobrar") val porCobrar: String,
    /** Cómo se repartieron los cargos y la promoción, en palabras. */
    val explicacion: List<String> = emptyList(),
    val participantes: List<ParticipanteEvento>,
    val consumos: List<ConsumoEvento>,
    @SerializedName("foto_url") val fotoUrl: String? = null
) {
    val pagador get() = participantes.firstOrNull { it.esPagador }
}

data class ParticipanteEvento(
    val id: Int,
    val quien: String,
    val nombre: String,
    @SerializedName("user_id") val userId: Int?,
    val contacto: ContactoMini?,
    @SerializedName("es_festejado") val esFestejado: Boolean,
    @SerializedName("es_pagador") val esPagador: Boolean,
    val consumo: String,
    val propina: String,
    val cargos: String = "0.00",
    /** Lo que se le descuenta (promoción). */
    val promocion: String = "0.00",
    val festejo: String,
    val total: String,
    val pagado: String,
    val pendiente: String,
    val estado: String,
    @SerializedName("fecha_pago") val fechaPago: String?,
    @SerializedName("deuda_id") val deudaId: Int?,
    val cobros: List<CobroEvento> = emptyList(),
    val detalle: List<DetalleEvento> = emptyList()
)

data class CobroEvento(val id: Int, val fecha: String, val monto: String, val destino: String?)

data class DetalleEvento(val descripcion: String, val cantidad: Int, val precio: String, val monto: String, val compartido: Boolean = false)

/** compartido: el precio es el del producto completo y se divide entre quienes comieron según sus porciones (cantidades). montos: lo de cada participante. */
data class ConsumoEvento(val id: Int, val descripcion: String, val precio: String, val compartido: Boolean = false, val cantidad: Int, val total: String, val cantidades: List<Int>, val montos: List<String> = emptyList())

data class OpcionEvento(val valor: String, val etiqueta: String)

/** participantes: "miembro:{id}" o id de contacto; origenes: de dónde pagar; destinos: a dónde entra un cobro. */
data class OpcionesEvento(val participantes: List<OpcionEvento>, val origenes: List<OpcionEvento>, val destinos: List<OpcionEvento>)

/** promocion: lo que se le descuenta (solo con promocion_tipo = personas). */
data class ParticipanteEventoBody(val quien: String, @SerializedName("es_festejado") val esFestejado: Boolean, val promocion: String? = null)

/** cantidades: cuántos pidió cada participante, en el orden de participantes (si es compartido, sus porciones; el precio es el del producto completo). */
data class ConsumoEventoBody(val descripcion: String, val precio: String, val compartido: Boolean, val cantidades: List<Int>)

data class EventoBody(
    val nombre: String,
    val fecha: String,
    val lugar: String?,
    @SerializedName("propina_tipo") val propinaTipo: String,
    @SerializedName("propina_valor") val propinaValor: String?,
    @SerializedName("cargos_valor") val cargosValor: String?,
    @SerializedName("promocion_tipo") val promocionTipo: String,
    @SerializedName("promocion_valor") val promocionValor: String?,
    val participantes: List<ParticipanteEventoBody>,
    val pagador: Int,
    val consumos: List<ConsumoEventoBody>,
    val origen: String?,
    @SerializedName("categoria_personal_id") val categoriaId: Int?,
    val confirmar: Boolean? = null,
    /** revisar | pasarme | cubrir (con traspasos) */
    val presupuesto: String? = null,
    val traspasos: List<TraspasoBody>? = null
)

data class CobroEventoBody(val monto: String, val fecha: String, val destino: String, @SerializedName("user_id") val userId: Int?)

data class PagadoEventoBody(val fecha: String, val origen: String?, @SerializedName("categoria_personal_id") val categoriaId: Int?, val confirmar: Boolean? = null)
