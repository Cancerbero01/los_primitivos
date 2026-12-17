package com.losprimitivos.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.losprimitivos.app.data.Jugador
import com.losprimitivos.app.logica.Calculos
import java.time.LocalDate

@Composable
fun PagadoPantalla(calc: Calculos) {
    var seleccionado by remember { mutableStateOf<Jugador?>(null) }
    val inicio = calc.datos.config.inicio
    val estados = calc.datos.jugadores.map { it to calc.pagadoHasta(it.id) }
    val fin = maxOf(
        calc.hoy.plusWeeks(8),
        estados.mapNotNull { it.second.fecha }.maxOrNull() ?: calc.hoy,
    ).plusDays(3)
    val total = (fin.toEpochDay() - inicio.toEpochDay()).toFloat().coerceAtLeast(1f)
    fun fraccion(d: LocalDate) = ((d.toEpochDay() - inicio.toEpochDay()) / total).coerceIn(0f, 1f)

    val pista = MaterialTheme.colorScheme.surfaceVariant
    val lineaHoy = MaterialTheme.colorScheme.onSurface

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                "Del ${fechaCorta(inicio)} al ${fechaCorta(fin)}. La raya vertical es hoy. Pulsa un jugador para ver su historial.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(estados) { (jugador, pagado) ->
            val color = when {
                pagado.saldo < -0.004 -> Rojo
                pagado.fecha != null && !pagado.fecha.isBefore(calc.hoy.plusWeeks(2)) -> Verde
                else -> Naranja
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .clickable { seleccionado = jugador }
                    .padding(vertical = 4.dp)
            ) {
                Row(Modifier.fillMaxWidth()) {
                    Text(nombreJugador(jugador), modifier = Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Text(
                        when {
                            pagado.deuda > 0.004 -> "Debe ${euros(pagado.deuda)}"
                            pagado.fecha != null -> "Hasta el ${fechaCorta(pagado.fecha)}"
                            else -> "Sin saldo"
                        },
                        color = color,
                    )
                }
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .padding(top = 4.dp)
                ) {
                    val radio = CornerRadius(size.height / 2)
                    drawRoundRect(pista, cornerRadius = radio)
                    val hasta = pagado.fecha?.let { fraccion(it) } ?: 0f
                    if (hasta > 0f) {
                        drawRoundRect(color, size = Size(size.width * hasta, size.height), cornerRadius = radio)
                    }
                    val xHoy = size.width * fraccion(calc.hoy)
                    drawLine(lineaHoy, Offset(xHoy, -6f), Offset(xHoy, size.height + 6f), strokeWidth = 2.dp.toPx())
                }
            }
        }
    }

    seleccionado?.let { j ->
        AlertDialog(
            onDismissRequest = { seleccionado = null },
            confirmButton = { TextButton(onClick = { seleccionado = null }) { Text("Cerrar") } },
            title = { Text(nombreJugador(j)) },
            text = {
                val historial = calc.historial(j.id).reversed()
                Column {
                    val saldo = calc.saldoJugador(j.id)
                    Text("Saldo: ${euros(saldo)}", color = colorImporte(saldo), fontWeight = FontWeight.Bold)
                    if (historial.isEmpty()) {
                        Text("Sin movimientos todavía.")
                    } else {
                        LazyColumn(Modifier.heightIn(max = 400.dp)) {
                            items(historial) { (linea, suParte) -> LineaFila(linea, suParte) }
                        }
                    }
                }
            },
        )
    }
}
