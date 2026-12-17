package com.losprimitivos.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.losprimitivos.app.data.Jugador
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

val Verde = Color(0xFF2E7D32)
val Rojo = Color(0xFFC62828)
val Naranja = Color(0xFFEF6C00)

@Composable
fun TemaPrimitivos(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = Verde, secondary = Color(0xFFF9A825)),
        content = content,
    )
}

private val ES = Locale("es", "ES")
private val moneda = NumberFormat.getCurrencyInstance(ES)
private val formatoCorto = DateTimeFormatter.ofPattern("EEE d MMM", ES)

fun euros(v: Double): String = moneda.format(v)

fun fechaCorta(d: LocalDate): String = d.format(formatoCorto).replaceFirstChar { it.uppercase() }

fun colorImporte(v: Double): Color = when {
    v > 0.004 -> Verde
    v < -0.004 -> Rojo
    else -> Color.Unspecified
}

fun nombreJugador(j: Jugador): String =
    if (j.apodo.isNullOrBlank()) j.nombre else "${j.nombre} «${j.apodo}»"
