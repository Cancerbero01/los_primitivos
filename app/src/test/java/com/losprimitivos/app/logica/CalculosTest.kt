package com.losprimitivos.app.logica

import com.losprimitivos.app.data.Boleto
import com.losprimitivos.app.data.Config
import com.losprimitivos.app.data.Datos
import com.losprimitivos.app.data.Jugador
import com.losprimitivos.app.data.Movimiento
import com.losprimitivos.app.data.Sorteo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class CalculosTest {

    private val inicio = LocalDate.of(2026, 12, 17) // jueves
    private val jugadores = (1..5).map { Jugador("j$it", "Jugador $it", null, inicio) }
    private val boleto = Boleto(inicio, "sencilla", 1, List(5) { listOf(1, 2, 3, 4, 5, 6) })

    private fun datos(movimientos: List<Movimiento> = emptyList()) =
        Datos(Config(1.0, inicio), listOf(boleto), jugadores, movimientos, emptyList())

    private fun sorteo(fecha: LocalDate, premio: Double = 0.0) =
        Sorteo(fecha, 5, 5.0, "completo", listOf(1, 2, 3, 4, 5, 6), 7, 1, false, premio, emptyList())

    @Test
    fun numeroDeApuestas() {
        fun multiple(n: Int) = Boleto(inicio, "multiple", null, listOf((1..n).toList()))
        assertEquals(7L, Calculos.numApuestas(multiple(7)))
        assertEquals(28L, Calculos.numApuestas(multiple(8)))
        assertEquals(84L, Calculos.numApuestas(multiple(9)))
        assertEquals(5L, Calculos.numApuestas(boleto))
    }

    @Test
    fun sinAportacionesCadaUnoDebeSuParte() {
        val c = Calculos(datos(), listOf(sorteo(inicio)), hoy = inicio)
        assertEquals(-5.0, c.saldoFondo(), 1e-9)
        assertEquals(-1.0, c.saldoJugador("j1"), 1e-9)
        val p = c.pagadoHasta("j1")
        assertNull(p.fecha)
        assertEquals(1.0, p.deuda, 1e-9)
    }

    @Test
    fun losPremiosSeRepartenEntreLosActivos() {
        val c = Calculos(datos(), listOf(sorteo(inicio, premio = 10.0)), hoy = inicio)
        assertEquals(5.0, c.saldoFondo(), 1e-9)
        assertEquals(1.0, c.saldoJugador("j3"), 1e-9)
    }

    @Test
    fun pagadoHastaAvanzaDeJuevesASabado() {
        val aportacion = Movimiento(inicio, "aportacion", "j1", 20.0, null)
        val hoy = inicio.plusDays(2)
        val c = Calculos(datos(listOf(aportacion)), listOf(sorteo(inicio), sorteo(hoy)), hoy)
        // 20 € a 1 € por sorteo = 20 sorteos = 10 semanas: el último es el sábado 20/02/2027
        assertEquals(LocalDate.of(2027, 2, 20), c.pagadoHasta("j1").fecha)
        assertEquals(18.0, c.saldoJugador("j1"), 1e-9)
        assertEquals(-2.0, c.saldoJugador("j2"), 1e-9)
    }

    @Test
    fun balanceSemanal() {
        val c = Calculos(datos(), listOf(sorteo(inicio), sorteo(inicio.plusDays(2), premio = 8.0)), inicio.plusDays(3))
        val s = c.semana(Calculos.lunesDe(inicio))
        assertEquals(LocalDate.of(2026, 12, 14), s.lunes)
        assertEquals(10.0, s.coste, 1e-9)
        assertEquals(8.0, s.premios, 1e-9)
        assertEquals(-2.0, s.balance, 1e-9)
        assertEquals(-0.4, s.porJugador.getValue("j1"), 1e-9)
    }

    @Test
    fun lasCenasSalenDelFondoYSeReparten() {
        val cena = Movimiento(inicio, "cena", null, -60.0, "Cena de Navidad")
        val c = Calculos(datos(listOf(cena)), emptyList(), hoy = inicio)
        assertEquals(-60.0, c.saldoFondo(), 1e-9)
        assertEquals(-12.0, c.saldoJugador("j5"), 1e-9)
    }
}
