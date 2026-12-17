package com.losprimitivos.app.logica

import com.losprimitivos.app.data.Boleto
import com.losprimitivos.app.data.Datos
import com.losprimitivos.app.data.Jugador
import com.losprimitivos.app.data.Sorteo
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.max

enum class TipoLinea(val etiqueta: String) {
    APORTACION("Aportaciones"),
    APUESTA("Apuestas"),
    PREMIO("Premios"),
    CENA("Cenas"),
    AJUSTE("Ajustes"),
}

/** Un movimiento del fondo. Importe positivo = entra dinero; negativo = sale. */
data class Linea(
    val fecha: LocalDate,
    val tipo: TipoLinea,
    val importe: Double,
    val concepto: String,
    val jugador: String? = null,
)

data class PagadoHasta(val fecha: LocalDate?, val saldo: Double) {
    val deuda: Double get() = max(0.0, -saldo)
}

data class BalanceSemana(
    val lunes: LocalDate,
    val sorteos: List<Sorteo>,
    val coste: Double,
    val premios: Double,
    val porJugador: Map<String, Double>,
) {
    val balance: Double get() = premios - coste
}

/**
 * Todos los cálculos de la app. No guarda nada: lo deduce de datos.json y
 * resultados.json. "hoy" se puede pasar para los tests.
 */
class Calculos(
    val datos: Datos,
    val sorteos: List<Sorteo>,
    val hoy: LocalDate = LocalDate.now(),
) {
    companion object {
        private const val EPS = 1e-9

        fun combinaciones(n: Int, k: Int): Long {
            if (k < 0 || k > n) return 0
            var r = 1L
            for (i in 1..k) r = r * (n - k + i) / i
            return r
        }

        /** Sencilla: una apuesta por línea. Múltiple: C(n, 6) por línea. */
        fun numApuestas(b: Boleto): Long =
            if (b.tipo == "multiple") b.apuestas.sumOf { combinaciones(it.size, 6) }
            else b.apuestas.size.toLong()

        fun esDiaDeSorteo(d: LocalDate): Boolean =
            d.dayOfWeek == DayOfWeek.THURSDAY || d.dayOfWeek == DayOfWeek.SATURDAY

        fun lunesDe(d: LocalDate): LocalDate = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    }

    private val sorteoPorFecha = sorteos.associateBy { it.fecha }

    fun boletoVigente(fecha: LocalDate): Boleto? =
        datos.boletos.filter { !it.desde.isAfter(fecha) }.maxByOrNull { it.desde }

    /** Coste de un sorteo: el real de resultados.json o, si aún no está, el previsto. */
    fun costeDelSorteo(fecha: LocalDate): Double =
        sorteoPorFecha[fecha]?.coste
            ?: (boletoVigente(fecha)?.let { numApuestas(it) * datos.config.precioApuesta } ?: 0.0)

    fun activos(fecha: LocalDate): List<Jugador> = datos.jugadores.filter {
        !it.activoDesde.isAfter(fecha) && (it.activoHasta == null || !fecha.isAfter(it.activoHasta))
    }

    private fun nombre(id: String?): String = datos.jugadores.firstOrNull { it.id == id }?.nombre ?: (id ?: "?")

    val lineas: List<Linea> by lazy {
        val manuales = datos.movimientos.map { m ->
            when (m.tipo) {
                "aportacion" -> Linea(m.fecha, TipoLinea.APORTACION, m.importe,
                    m.concepto ?: "Aportación de ${nombre(m.jugador)}", m.jugador)
                "cena" -> Linea(m.fecha, TipoLinea.CENA, m.importe, m.concepto ?: "Cena")
                else -> Linea(m.fecha, TipoLinea.AJUSTE, m.importe, m.concepto ?: "Ajuste")
            }
        }
        val automaticas = sorteos.flatMap { s ->
            buildList {
                add(Linea(s.fecha, TipoLinea.APUESTA, -s.coste, "Apuestas del sorteo (${s.numApuestas})"))
                if (s.premioTotal > EPS) add(Linea(s.fecha, TipoLinea.PREMIO, s.premioTotal, "Premio del sorteo"))
            }
        }
        (manuales + automaticas).sortedBy { it.fecha }
    }

    private fun hastaHoy(l: Linea) = !l.fecha.isAfter(hoy)

    /** Lo que le toca a un jugador de una línea: su aportación, o su parte de lo común. */
    fun parte(jugadorId: String, l: Linea): Double {
        if (l.tipo == TipoLinea.APORTACION) return if (l.jugador == jugadorId) l.importe else 0.0
        val a = activos(l.fecha)
        return if (a.any { it.id == jugadorId }) l.importe / a.size else 0.0
    }

    fun saldoFondo(): Double = lineas.filter(this::hastaHoy).sumOf { it.importe }

    fun saldoJugador(jugadorId: String): Double = lineas.filter(this::hastaHoy).sumOf { parte(jugadorId, it) }

    fun historial(jugadorId: String): List<Pair<Linea, Double>> =
        lineas.filter(this::hastaHoy).map { it to parte(jugadorId, it) }.filter { abs(it.second) > EPS }

    /** Saldo acumulado del fondo, un punto por día con movimientos. */
    fun evolucionFondo(): List<Pair<LocalDate, Double>> {
        val ls = lineas.filter(this::hastaHoy)
        val puntos = mutableListOf((ls.firstOrNull()?.fecha ?: datos.config.inicio).minusDays(1) to 0.0)
        var acumulado = 0.0
        ls.groupBy { it.fecha }.toSortedMap().forEach { (f, delDia) ->
            acumulado += delDia.sumOf { it.importe }
            puntos += f to acumulado
        }
        return puntos
    }

    /**
     * Avanza de jueves en sábado desde el inicio mientras el dinero del jugador
     * (aportaciones + su parte de premios, cenas y ajustes) cubra su parte de cada sorteo.
     */
    fun pagadoHasta(jugadorId: String): PagadoHasta {
        var disponible = lineas.filter { hastaHoy(it) && it.tipo != TipoLinea.APUESTA }
            .sumOf { parte(jugadorId, it) }
        var ultimo: LocalDate? = null
        var d = datos.config.inicio
        val limite = maxOf(hoy, datos.config.inicio).plusYears(5)
        while (!d.isAfter(limite)) {
            if (esDiaDeSorteo(d)) {
                val a = activos(d)
                if (a.any { it.id == jugadorId }) {
                    val suParte = costeDelSorteo(d) / a.size
                    if (suParte > EPS) {
                        if (disponible + EPS < suParte) break
                        disponible -= suParte
                        ultimo = d
                    }
                }
            }
            d = d.plusDays(1)
        }
        return PagadoHasta(ultimo, saldoJugador(jugadorId))
    }

    /** Balance de lunes a domingo: premios − coste, en total y por jugador. */
    fun semana(lunes: LocalDate): BalanceSemana {
        val domingo = lunes.plusDays(6)
        val delaSemana = sorteos.filter { !it.fecha.isBefore(lunes) && !it.fecha.isAfter(domingo) }
            .sortedBy { it.fecha }
        val porJugador = datos.jugadores.associate { j ->
            j.id to delaSemana.sumOf { s ->
                val a = activos(s.fecha)
                if (a.any { it.id == j.id }) (s.premioTotal - s.coste) / a.size else 0.0
            }
        }
        return BalanceSemana(lunes, delaSemana, delaSemana.sumOf { it.coste }, delaSemana.sumOf { it.premioTotal }, porJugador)
    }

    /** Premios − coste de todos los sorteos hasta hoy. */
    fun acumulado(): Double = sorteos.filter { !it.fecha.isAfter(hoy) }.sumOf { it.premioTotal - it.coste }
}
