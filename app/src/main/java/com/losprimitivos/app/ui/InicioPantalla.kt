package com.losprimitivos.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.losprimitivos.app.data.Boleto
import com.losprimitivos.app.data.Sorteo
import com.losprimitivos.app.logica.Calculos

@Composable
fun InicioPantalla(calc: Calculos) {
    val primerLunes = Calculos.lunesDe(calc.datos.config.inicio)
    val ultimoLunes = maxOf(primerLunes, Calculos.lunesDe(calc.hoy))
    var lunes by remember { mutableStateOf(ultimoLunes) }
    val semana = calc.semana(lunes)
    val acumulado = calc.acumulado()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { lunes = lunes.minusWeeks(1) }, enabled = lunes.isAfter(primerLunes)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Semana anterior")
                }
                Text(
                    "Semana del ${fechaCorta(lunes)} al ${fechaCorta(lunes.plusDays(6))}",
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleSmall,
                )
                IconButton(onClick = { lunes = lunes.plusWeeks(1) }, enabled = lunes.isBefore(ultimoLunes)) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Semana siguiente")
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("Balance de la semana", style = MaterialTheme.typography.labelLarge)
                    Text(
                        euros(semana.balance),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = colorImporte(semana.balance),
                    )
                    Text(
                        "Premios ${euros(semana.premios)} · Coste ${euros(semana.coste)}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        calc.boletoVigente(calc.hoy)?.let { boleto ->
            item { NumerosTarjeta(boleto) }
        }

        item {
            Text("Por jugador", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        }
        items(calc.datos.jugadores) { j ->
            val v = semana.porJugador[j.id] ?: 0.0
            Row(Modifier.fillMaxWidth()) {
                Text(nombreJugador(j), modifier = Modifier.weight(1f))
                Text(euros(v), color = colorImporte(v))
            }
        }

        item {
            Text("Sorteos de la semana", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        }
        if (semana.sorteos.isEmpty()) {
            item {
                Text("Todavía no hay sorteos esta semana.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(semana.sorteos) { SorteoTarjeta(it) }

        item {
            Column {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(Modifier.fillMaxWidth()) {
                    Text("Acumulado desde el inicio", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Text(euros(acumulado), color = colorImporte(acumulado), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun NumerosTarjeta(b: Boleto) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Nuestros números", style = MaterialTheme.typography.titleSmall)
            b.apuestas.forEachIndexed { i, a ->
                Text(
                    "${i + 1}.  " + a.joinToString("  ") { it.toString().padStart(2, '0') },
                    fontFamily = FontFamily.Monospace,
                )
            }
            b.reintegro?.let {
                Text("Reintegro: $it", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "Jugamos jueves y sábado · desde el ${fechaCorta(b.desde)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SorteoTarjeta(s: Sorteo) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(fechaCorta(s.fecha), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                if (!s.pendienteResultado) {
                    Text(euros(s.premioTotal), color = colorImporte(s.premioTotal), fontWeight = FontWeight.Bold)
                }
            }
            if (s.pendienteResultado) {
                Text(
                    "Pendiente de resultado · ${s.numApuestas} apuestas (${euros(s.coste)})",
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                val combinacion = buildString {
                    append(s.combinacion?.joinToString(" ") ?: "")
                    s.complementario?.let { append("   C $it") }
                    s.reintegro?.let { append("   R $it") }
                }
                Text(combinacion, fontFamily = FontFamily.Monospace)
                val mejor = s.apuestas.maxOfOrNull { it.aciertos } ?: 0
                val reintegro = if (s.reintegroAcertado) " · reintegro acertado" else ""
                Text("Mejor apuesta: $mejor aciertos$reintegro", style = MaterialTheme.typography.bodySmall)
                if (s.pendienteImportes) {
                    Text("Hay premio pendiente de importe", color = Naranja, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
