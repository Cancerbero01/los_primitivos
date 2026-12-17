@file:OptIn(ExperimentalMaterial3Api::class)

package com.losprimitivos.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.losprimitivos.app.logica.Calculos
import com.losprimitivos.app.logica.Linea
import com.losprimitivos.app.logica.TipoLinea
import java.time.LocalDate

@Composable
fun FondoPantalla(calc: Calculos) {
    var filtro by remember { mutableStateOf<TipoLinea?>(null) }
    val saldo = calc.saldoFondo()
    val lineas = calc.lineas.filter { !it.fecha.isAfter(calc.hoy) && (filtro == null || it.tipo == filtro) }.reversed()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Column {
                Text("Saldo del fondo", style = MaterialTheme.typography.labelLarge)
                Text(
                    euros(saldo),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = colorImporte(saldo),
                )
            }
        }
        item {
            GraficaFondo(
                calc.evolucionFondo(),
                Modifier
                    .fillMaxWidth()
                    .height(180.dp),
            )
        }
        item {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(selected = filtro == null, onClick = { filtro = null }, label = { Text("Todos") })
                TipoLinea.entries.forEach { t ->
                    FilterChip(selected = filtro == t, onClick = { filtro = t }, label = { Text(t.etiqueta) })
                }
            }
        }
        if (lineas.isEmpty()) {
            item { Text("No hay movimientos.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        items(lineas) { LineaFila(it) }
    }
}

@Composable
fun LineaFila(l: Linea, importe: Double = l.importe) {
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(l.concepto)
                Text(
                    "${fechaCorta(l.fecha)} · ${l.tipo.etiqueta}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(euros(importe), color = colorImporte(importe), fontWeight = FontWeight.Medium)
        }
        HorizontalDivider()
    }
}

@Composable
private fun GraficaFondo(puntos: List<Pair<LocalDate, Double>>, modifier: Modifier) {
    if (puntos.size < 2) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text("La gráfica aparecerá cuando haya movimientos.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val colorLinea = MaterialTheme.colorScheme.primary
    val colorEje = MaterialTheme.colorScheme.outline
    Canvas(modifier) {
        val minimo = minOf(0.0, puntos.minOf { it.second })
        val maximo = maxOf(0.0, puntos.maxOf { it.second })
        val rango = (maximo - minimo).takeIf { it > 0 } ?: 1.0
        val dia0 = puntos.first().first.toEpochDay()
        val dias = (puntos.last().first.toEpochDay() - dia0).coerceAtLeast(1)

        fun x(d: LocalDate) = (d.toEpochDay() - dia0).toFloat() / dias * size.width
        fun y(v: Double) = size.height - ((v - minimo) / rango).toFloat() * size.height

        drawLine(colorEje, Offset(0f, y(0.0)), Offset(size.width, y(0.0)), strokeWidth = 1.dp.toPx())
        // Gráfica escalonada: el saldo se mantiene hasta el siguiente movimiento
        val camino = Path()
        puntos.forEachIndexed { i, (d, v) ->
            if (i == 0) {
                camino.moveTo(x(d), y(v))
            } else {
                camino.lineTo(x(d), y(puntos[i - 1].second))
                camino.lineTo(x(d), y(v))
            }
        }
        drawPath(camino, colorLinea, style = Stroke(width = 3.dp.toPx()))
    }
}
