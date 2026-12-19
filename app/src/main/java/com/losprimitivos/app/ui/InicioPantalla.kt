package com.losprimitivos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.losprimitivos.app.data.ApuestaComprobada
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
        verticalArrangement = Arrangement.spacedBy(10.dp),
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
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Verde, contentColor = Color.White),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Balance de la semana", style = MaterialTheme.typography.labelLarge, color = VerdeClaro)
                    Text(
                        euros(semana.balance),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            semana.balance > 0.004 -> Dorado
                            else -> Color.White
                        },
                    )
                    Text(
                        "Premios ${euros(semana.premios)} · Coste ${euros(semana.coste)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VerdeClaro,
                    )
                }
            }
        }

        // Último sorteo con resultado, para resaltar los aciertos en "Nuestros números"
        val ultimo = semana.sorteos.lastOrNull { !it.pendienteResultado }
        calc.boletoVigente(calc.hoy)?.let { boleto ->
            item { NumerosTarjeta(boleto, ultimo) }
        }

        item { Titulo("Sorteos de la semana") }
        if (semana.sorteos.isEmpty()) {
            item {
                Text("Todavía no hay sorteos esta semana.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(semana.sorteos) { SorteoTarjeta(it) }

        item { Titulo("Jugadores · balance de la semana") }
        item {
            Tarjeta {
                calc.datos.jugadores.forEachIndexed { i, j ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp), color = GrisBola)
                    val v = semana.porJugador[j.id] ?: 0.0
                    val pagado = calc.pagadoHasta(j.id)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(nombreJugador(j))
                            Text(
                                when {
                                    pagado.deuda > 0.004 -> "Debe ${euros(pagado.deuda)}"
                                    pagado.fecha != null -> "Pagado hasta el ${fechaCorta(pagado.fecha)}"
                                    else -> "Sin saldo"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    pagado.deuda > 0.004 -> Rojo
                                    pagado.fecha != null && !pagado.fecha.isBefore(calc.hoy.plusWeeks(2)) -> Verde
                                    else -> Naranja
                                },
                            )
                        }
                        Text(euros(v), color = colorImporte(v), fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        item {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Acumulado desde el inicio",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        color = DoradoOscuro,
                    )
                    Text(euros(acumulado), color = colorImporte(acumulado), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(
        texto,
        style = MaterialTheme.typography.titleMedium,
        color = VerdeOscuro,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun Tarjeta(contenido: @Composable () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { contenido() }
    }
}

private fun estiloDe(n: Int, s: Sorteo?): EstiloBola {
    val ganadora = s?.combinacion ?: return EstiloBola.NEUTRO
    return when {
        n in ganadora -> EstiloBola.ACIERTO
        n == s.complementario -> EstiloBola.COMPLEMENTARIO
        else -> EstiloBola.NORMAL
    }
}

@Composable
private fun FilaApuesta(indice: Int, numeros: List<Int>, sorteo: Sorteo?, etiqueta: String? = null, destacada: Boolean = false) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (destacada) Color(0xFFFFF6D6) else Color.Transparent, RoundedCornerShape(8.dp))
            .padding(vertical = 2.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$indice",
            modifier = Modifier.width(18.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            numeros.forEach { Bola(it, estiloDe(it, sorteo), tamano = 30) }
        }
        if (etiqueta != null) {
            Text(
                etiqueta,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (destacada) FontWeight.Bold else FontWeight.Normal,
                color = if (destacada) DoradoOscuro else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Leyenda() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Bola(7, EstiloBola.ACIERTO, tamano = 18)
        Text("acierto", style = MaterialTheme.typography.labelSmall)
        Spacer(Modifier.width(6.dp))
        Bola(7, EstiloBola.COMPLEMENTARIO, tamano = 18)
        Text("complementario", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun NumerosTarjeta(b: Boleto, ultimo: Sorteo?) {
    Tarjeta {
        Text("Nuestros números", style = MaterialTheme.typography.titleSmall, color = VerdeOscuro, fontWeight = FontWeight.SemiBold)
        if (ultimo != null) {
            Text(
                "Resaltados los aciertos del ${fechaCorta(ultimo.fecha)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        b.apuestas.forEachIndexed { i, a -> FilaApuesta(i + 1, a, ultimo) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            b.reintegro?.let {
                Text("Reintegro ", style = MaterialTheme.typography.bodySmall)
                val salio = ultimo?.reintegro
                Bola(
                    it,
                    when (salio) {
                        null -> EstiloBola.NEUTRO
                        it -> EstiloBola.ACIERTO
                        else -> EstiloBola.NORMAL
                    },
                    tamano = 24,
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                "Jueves y sábado · desde el ${fechaCorta(b.desde)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (ultimo != null) Leyenda()
    }
}

private fun etiquetaApuesta(a: ApuestaComprobada): String = buildString {
    append("${a.aciertos}")
    if (a.complementario) append("+C")
    a.categoria?.let { append(" · ${it}ª") }
}

@Composable
private fun SorteoTarjeta(s: Sorteo) {
    Tarjeta {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                fechaCorta(s.fecha),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (!s.pendienteResultado) {
                val premio = s.premioTotal > 0.004
                Text(
                    if (premio) "¡${euros(s.premioTotal)}!" else euros(s.premioTotal),
                    color = if (premio) DoradoOscuro else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                    modifier = if (premio) Modifier
                        .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp) else Modifier,
                )
            }
        }

        if (s.pendienteResultado) {
            Text(
                "Pendiente de resultado · ${s.numApuestas} apuestas (${euros(s.coste)})",
                style = MaterialTheme.typography.bodySmall,
                color = Naranja,
            )
            return@Tarjeta
        }

        // Combinación ganadora
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            s.combinacion?.forEach { Bola(it, EstiloBola.GANADOR, tamano = 30) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            s.complementario?.let {
                Text("C", style = MaterialTheme.typography.labelMedium)
                Bola(it, EstiloBola.COMPLEMENTARIO, tamano = 24)
                Spacer(Modifier.width(8.dp))
            }
            s.reintegro?.let {
                Text("R", style = MaterialTheme.typography.labelMedium)
                Bola(it, if (s.reintegroAcertado) EstiloBola.ACIERTO else EstiloBola.GANADOR, tamano = 24)
                if (s.reintegroAcertado) {
                    Text(" reintegro acertado", style = MaterialTheme.typography.labelMedium, color = DoradoOscuro, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (s.apuestas.isNotEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = GrisBola)
            s.apuestas.forEachIndexed { i, a ->
                FilaApuesta(i + 1, a.apuesta, s, etiquetaApuesta(a), destacada = a.categoria != null)
            }
        }
        if (s.pendienteImportes) {
            Text("Hay premio pendiente de importe", color = Naranja, style = MaterialTheme.typography.bodySmall)
        }
    }
}
