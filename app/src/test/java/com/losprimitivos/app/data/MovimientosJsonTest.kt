package com.losprimitivos.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MovimientosJsonTest {

    @Test
    fun unaLineaPorMovimientoOrdenadasPorFecha() {
        val texto = MovimientosJson.fichero(
            listOf(
                Movimiento(LocalDate.of(2027, 1, 9), "cena", null, -60.0, "Cena \"de reyes\""),
                Movimiento(LocalDate.of(2027, 1, 5), "aportacion", "j1", 20.0, null),
            )
        )
        val lineas = texto.lines()
        assertEquals("{", lineas[0])
        assertTrue(lineas[1].startsWith("  \"_ayuda\": "))
        assertEquals("  \"movimientos\": [", lineas[2])
        assertEquals(
            "    { \"fecha\": \"2027-01-05\", \"tipo\": \"aportacion\", \"jugador\": \"j1\", \"importe\": 20.00 },",
            lineas[3],
        )
        assertEquals(
            "    { \"fecha\": \"2027-01-09\", \"tipo\": \"cena\", \"importe\": -60.00, \"concepto\": \"Cena \\\"de reyes\\\"\" }",
            lineas[4],
        )
        assertEquals("  ]", lineas[5])
        assertEquals("}", lineas[6])
    }

    @Test
    fun ficheroVacio() {
        assertTrue(MovimientosJson.fichero(emptyList()).contains("\"movimientos\": []"))
    }
}
