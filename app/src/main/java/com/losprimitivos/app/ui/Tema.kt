package com.losprimitivos.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.losprimitivos.app.data.Jugador
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Paleta de la app: verde "tapete" + dorado de premio
val Verde = Color(0xFF2E7D32)
val VerdeOscuro = Color(0xFF1B5E20)
val VerdeClaro = Color(0xFFDCEFDC)
val Dorado = Color(0xFFFFC107)
val DoradoOscuro = Color(0xFF8A5A00)
val Rojo = Color(0xFFC62828)
val Naranja = Color(0xFFEF6C00)
val Fondo = Color(0xFFF4F7F2)
val GrisBola = Color(0xFFE6E9E4)

@Composable
fun TemaPrimitivos(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Verde,
            onPrimary = Color.White,
            primaryContainer = VerdeClaro,
            onPrimaryContainer = VerdeOscuro,
            secondary = Dorado,
            onSecondary = Color(0xFF3A2A00),
            secondaryContainer = Color(0xFFFFF0C2),
            onSecondaryContainer = DoradoOscuro,
            background = Fondo,
            surface = Fondo,
            surfaceContainer = Color.White,
            surfaceContainerLow = Color.White,
            surfaceContainerHighest = Color.White,
        ),
        content = content,
    )
}

/** Cómo se pinta una bola. */
enum class EstiloBola {
    GANADOR,         // número de la combinación ganadora
    ACIERTO,         // número nuestro que ha salido
    COMPLEMENTARIO,  // número nuestro que coincide con el complementario
    NORMAL,          // número nuestro que no ha salido
    NEUTRO,          // número nuestro sin resultado con el que comparar
}

@Composable
fun Bola(numero: Int, estilo: EstiloBola, tamano: Int = 32) {
    val (fondo, texto, borde) = when (estilo) {
        EstiloBola.GANADOR -> Triple(Verde, Color.White, null)
        EstiloBola.ACIERTO -> Triple(Dorado, Color(0xFF3A2A00), BorderStroke(2.dp, DoradoOscuro))
        EstiloBola.COMPLEMENTARIO -> Triple(Color.White, Naranja, BorderStroke(2.dp, Naranja))
        EstiloBola.NORMAL -> Triple(GrisBola, Color(0xFF6B6F68), null)
        EstiloBola.NEUTRO -> Triple(VerdeClaro, VerdeOscuro, null)
    }
    var m = Modifier
        .size(tamano.dp)
        .background(fondo, CircleShape)
    if (borde != null) m = m.border(borde, CircleShape)
    Box(m, contentAlignment = Alignment.Center) {
        Text(
            numero.toString().padStart(2, '0'),
            color = texto,
            fontSize = (tamano * 0.42).sp,
            fontWeight = if (estilo == EstiloBola.NORMAL || estilo == EstiloBola.NEUTRO) FontWeight.Medium else FontWeight.Bold,
        )
    }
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
