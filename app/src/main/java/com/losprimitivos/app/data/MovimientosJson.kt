package com.losprimitivos.app.data

import java.util.Locale

/**
 * Escribe movimientos.json entero, un movimiento por línea, para copiarlo y
 * pegarlo en GitHub desde la pantalla de Administrador. Sin org.json para
 * poder probarlo en los tests.
 */
object MovimientosJson {

    const val AYUDA = "Movimientos del fondo. importe positivo = entra dinero, negativo = sale. " +
        "tipo: aportacion (con jugador), cena o ajuste. Se genera desde la pantalla Administrador " +
        "de la app: copiar y pegar el fichero entero."

    private fun cadena(s: String): String = buildString {
        append('"')
        for (c in s) when {
            c == '"' -> append("\\\"")
            c == '\\' -> append("\\\\")
            c == '\n' -> append("\\n")
            c == '\r' -> append("\\r")
            c == '\t' -> append("\\t")
            c < ' ' -> append(String.format(Locale.ROOT, "\\u%04x", c.code))
            else -> append(c)
        }
        append('"')
    }

    fun linea(m: Movimiento): String = buildString {
        append("{ \"fecha\": \"${m.fecha}\", \"tipo\": ${cadena(m.tipo)}")
        m.jugador?.let { append(", \"jugador\": ${cadena(it)}") }
        append(", \"importe\": ${String.format(Locale.ROOT, "%.2f", m.importe)}")
        m.concepto?.takeIf { it.isNotBlank() }?.let { append(", \"concepto\": ${cadena(it)}") }
        append(" }")
    }

    fun fichero(movimientos: List<Movimiento>): String {
        val ordenados = movimientos.sortedBy { it.fecha } // sortedBy es estable
        val ayuda = "  \"_ayuda\": ${cadena(AYUDA)},\n"
        return if (ordenados.isEmpty()) {
            "{\n$ayuda  \"movimientos\": []\n}\n"
        } else {
            "{\n$ayuda  \"movimientos\": [\n    " + ordenados.joinToString(",\n    ") { linea(it) } + "\n  ]\n}\n"
        }
    }
}
