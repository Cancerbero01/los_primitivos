package com.losprimitivos.app.data

import java.time.LocalDate

data class Config(val precioApuesta: Double, val inicio: LocalDate)

data class Boleto(
    val desde: LocalDate,
    val tipo: String,
    val reintegro: Int?,
    val apuestas: List<List<Int>>,
)

data class Jugador(
    val id: String,
    val nombre: String,
    val apodo: String?,
    val activoDesde: LocalDate,
    val activoHasta: LocalDate? = null,
)

data class Movimiento(
    val fecha: LocalDate,
    val tipo: String,
    val jugador: String?,
    val importe: Double,
    val concepto: String?,
)

data class Datos(
    val config: Config,
    val boletos: List<Boleto>,
    val jugadores: List<Jugador>,
    val movimientos: List<Movimiento>,
    val condiciones: List<String>,
)

data class ApuestaComprobada(
    val apuesta: List<Int>,
    val aciertos: Int,
    val complementario: Boolean,
    val categoria: String?,
    val premio: Double?,
)

/** Un registro de resultados.json (lo genera scripts/comprobar.py). */
data class Sorteo(
    val fecha: LocalDate,
    val numApuestas: Int,
    val coste: Double,
    val estado: String,
    val combinacion: List<Int>?,
    val complementario: Int?,
    val reintegro: Int?,
    val reintegroAcertado: Boolean,
    val premioTotal: Double,
    val apuestas: List<ApuestaComprobada>,
) {
    val pendienteResultado get() = estado == "pendiente_resultado"
    val pendienteImportes get() = estado == "pendiente_importes"
}
