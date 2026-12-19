@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package com.losprimitivos.app.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.losprimitivos.app.BuildConfig
import com.losprimitivos.app.data.Movimiento
import com.losprimitivos.app.data.MovimientosJson
import com.losprimitivos.app.data.Repositorio
import com.losprimitivos.app.logica.Calculos
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private enum class TipoMov(val etiqueta: String, val clave: String, val signo: Int, val conJugador: Boolean) {
    APORTACION("Aportación", "aportacion", +1, true),
    CENA("Cena", "cena", -1, false),
    AJUSTE_ENTRA("Ajuste: entra dinero", "ajuste", +1, false),
    AJUSTE_SALE("Ajuste: sale dinero", "ajuste", -1, false),
}

private val formatoFecha = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@Composable
fun AdminPantalla(calc: Calculos, repositorio: Repositorio) {
    val contexto = LocalContext.current
    val portapapeles = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val jugadores = calc.datos.jugadores

    var tipo by remember { mutableStateOf(TipoMov.APORTACION) }
    var jugador by remember { mutableStateOf<String?>(null) }
    var cantidad by remember { mutableStateOf("") }
    var fecha by remember { mutableStateOf(calc.hoy.format(formatoFecha)) }
    var concepto by remember { mutableStateOf("") }
    var aviso by remember { mutableStateOf<String?>(null) }

    val pendientes = remember { mutableStateListOf<Movimiento>() }
    var generado by remember { mutableStateOf<String?>(null) }
    var cargando by remember { mutableStateOf(false) }

    fun nombre(id: String?) = jugadores.firstOrNull { it.id == id }?.nombre ?: ""

    fun anadir() {
        val importe = cantidad.trim().replace(",", ".").toDoubleOrNull()
        val dia = runCatching { LocalDate.parse(fecha.trim(), formatoFecha) }.getOrNull()
        aviso = when {
            tipo.conJugador && jugador == null -> "Elige el jugador."
            importe == null || importe <= 0 -> "Pon una cantidad mayor que 0 (por ejemplo 20 o 12,50)."
            dia == null -> "La fecha tiene que ser dd/mm/aaaa (por ejemplo ${calc.hoy.format(formatoFecha)})."
            else -> null
        }
        if (aviso != null || importe == null || dia == null) return
        pendientes += Movimiento(
            fecha = dia,
            tipo = tipo.clave,
            jugador = if (tipo.conJugador) jugador else null,
            importe = tipo.signo * importe,
            concepto = concepto.trim().ifBlank { null },
        )
        cantidad = ""
        concepto = ""
        generado = null
    }

    fun generar() {
        scope.launch {
            cargando = true
            aviso = null
            runCatching { repositorio.movimientosActuales() }
                .onSuccess { actuales -> generado = MovimientosJson.fichero(actuales + pendientes) }
                .onFailure { aviso = "No se ha podido leer movimientos.json de GitHub: ${it.message}" }
            cargando = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "Apunta aportaciones, cenas o ajustes. La app te da el fichero movimientos.json completo " +
                "para pegarlo en GitHub; hasta que no lo guardes allí, no cuenta.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        // 1. Formulario
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("1. Nuevo movimiento", fontWeight = FontWeight.SemiBold, color = VerdeOscuro)

                Text("¿Qué es?", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TipoMov.entries.forEach { t ->
                        FilterChip(selected = tipo == t, onClick = { tipo = t }, label = { Text(t.etiqueta) })
                    }
                }

                if (tipo.conJugador) {
                    Text("¿Quién?", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        jugadores.forEach { j ->
                            FilterChip(selected = jugador == j.id, onClick = { jugador = j.id }, label = { Text(j.nombre) })
                        }
                    }
                } else {
                    Text(
                        "Se reparte entre todos los jugadores activos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = cantidad,
                        onValueChange = { cantidad = it },
                        label = { Text("Cantidad (€)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = fecha,
                        onValueChange = { fecha = it },
                        label = { Text("Fecha") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = concepto,
                    onValueChange = { concepto = it },
                    label = { Text("Concepto (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                aviso?.let { Text(it, color = Rojo, style = MaterialTheme.typography.bodySmall) }
                Button(onClick = ::anadir, modifier = Modifier.fillMaxWidth()) { Text("Añadir a la lista") }
            }
        }

        // 2. Lista de lo que se va a añadir
        if (pendientes.isNotEmpty()) {
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("2. Para añadir (${pendientes.size})", fontWeight = FontWeight.SemiBold, color = VerdeOscuro)
                    pendientes.toList().forEachIndexed { i, m ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                val quien = if (m.jugador != null) " · ${nombre(m.jugador)}" else ""
                                Text("${m.tipo.replaceFirstChar { it.uppercase() }}$quien")
                                Text(
                                    "${m.fecha.format(formatoFecha)}${m.concepto?.let { " · $it" } ?: ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                (if (m.importe > 0) "+" else "") + euros(m.importe),
                                color = colorImporte(m.importe),
                                fontWeight = FontWeight.Bold,
                            )
                            IconButton(onClick = { pendientes.removeAt(i); generado = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Quitar")
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = ::generar, enabled = !cargando, modifier = Modifier.fillMaxWidth()) {
                        if (cargando) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Generar movimientos.json")
                    }
                }
            }
        }

        // 3. Resultado para copiar y pegar
        generado?.let { texto ->
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("3. Pégalo en GitHub", fontWeight = FontWeight.SemiBold, color = DoradoOscuro)
                    Text(
                        "a) Pulsa «Copiar».\n" +
                            "b) Pulsa «Abrir en GitHub» (entra con tu cuenta si te lo pide).\n" +
                            "c) Borra todo lo que hay en el fichero, pega lo copiado y pulsa «Commit changes».\n" +
                            "d) Vuelve aquí, pulsa «Empezar de nuevo» y recarga la app.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            portapapeles.setText(AnnotatedString(texto))
                            Toast.makeText(contexto, "Copiado", Toast.LENGTH_SHORT).show()
                        }) { Text("Copiar") }
                        OutlinedButton(onClick = {
                            val url = "https://github.com/${BuildConfig.REPO}/edit/main/movimientos.json"
                            contexto.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }) { Text("Abrir en GitHub") }
                    }
                    SelectionContainer {
                        Text(
                            texto,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 260.dp)
                                .background(Color.White, RoundedCornerShape(8.dp))
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                                .padding(8.dp),
                        )
                    }
                    TextButton(onClick = { pendientes.clear(); generado = null }) { Text("Empezar de nuevo") }
                }
            }
        }
    }
}
