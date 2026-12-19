@file:OptIn(ExperimentalMaterial3Api::class)

package com.losprimitivos.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Edit
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import android.widget.Toast
import com.losprimitivos.app.data.Actualizador
import com.losprimitivos.app.data.Repositorio
import com.losprimitivos.app.logica.Calculos
import kotlinx.coroutines.launch

private enum class Pestana(val titulo: String, val icono: ImageVector) {
    INICIO("Inicio", Icons.Filled.Home),
    FONDO("Fondo", Icons.AutoMirrored.Filled.List),
    PAGADO("Pagado", Icons.Filled.DateRange),
    ACERCA("Acerca de", Icons.Filled.Info),
    ADMIN("Administrador", Icons.Filled.Edit), // no va en la barra de abajo: se entra con el lápiz
}

private sealed interface Estado {
    data object Cargando : Estado
    data class Listo(val calc: Calculos, val desdeCache: Boolean) : Estado
    data class Fallo(val mensaje: String) : Estado
}

@Composable
fun App(repositorio: Repositorio, actualizador: Actualizador) {
    var estado by remember { mutableStateOf<Estado>(Estado.Cargando) }
    var pestana by rememberSaveable { mutableStateOf(Pestana.INICIO) }
    // El botón "atrás" saca de Administrador en vez de cerrar la app
    BackHandler(enabled = pestana == Pestana.ADMIN) { pestana = Pestana.INICIO }
    val scope = rememberCoroutineScope()

    val recargar: () -> Unit = {
        scope.launch {
            estado = Estado.Cargando
            estado = repositorio.cargar().fold(
                onSuccess = { Estado.Listo(Calculos(it.datos, it.sorteos), it.desdeCache) },
                onFailure = { Estado.Fallo(it.message ?: "Error desconocido") },
            )
        }
    }
    LaunchedEffect(Unit) { recargar() }

    // Actualizaciones de la app desde las releases de GitHub
    val contexto = LocalContext.current
    var nueva by remember { mutableStateOf<Actualizador.Version?>(null) }
    var descargando by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { nueva = actualizador.buscar() }

    nueva?.let { v ->
        AlertDialog(
            onDismissRequest = { if (!descargando) nueva = null },
            title = { Text("Hay una versión nueva") },
            text = {
                if (descargando) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(24.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Descargando…")
                    }
                } else {
                    Text("${v.nombre}. ¿Quieres instalarla ahora?")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !descargando,
                    onClick = {
                        scope.launch {
                            descargando = true
                            val apk = runCatching { actualizador.descargar(v) }
                            descargando = false
                            apk.onSuccess { archivo ->
                                if (!actualizador.instalar(archivo)) {
                                    Toast.makeText(contexto, "Permite instalar apps desde Los primitivos y vuelve a pulsar Actualizar", Toast.LENGTH_LONG).show()
                                }
                            }.onFailure {
                                Toast.makeText(contexto, "No se pudo descargar: ${it.message}", Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                ) { Text("Actualizar") }
            },
            dismissButton = {
                TextButton(enabled = !descargando, onClick = { nueva = null }) { Text("Más tarde") }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (pestana == Pestana.INICIO) "Los primitivos" else pestana.titulo) },
                actions = {
                    IconButton(onClick = { pestana = Pestana.ADMIN }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Administrador")
                    }
                    IconButton(onClick = recargar) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Actualizar")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Verde,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                Pestana.entries.filter { it != Pestana.ADMIN }.forEach { p ->
                    NavigationBarItem(
                        selected = p == pestana,
                        onClick = { pestana = p },
                        icon = { Icon(p.icono, contentDescription = null) },
                        label = { Text(p.titulo) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = VerdeOscuro,
                            selectedTextColor = VerdeOscuro,
                            indicatorColor = VerdeClaro,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val e = estado) {
                Estado.Cargando -> CircularProgressIndicator(Modifier.align(Alignment.Center))

                is Estado.Fallo -> Column(
                    Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("No se han podido cargar los datos", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(e.mensaje, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = recargar) { Text("Reintentar") }
                }

                is Estado.Listo -> Column(Modifier.fillMaxSize()) {
                    if (e.desdeCache) {
                        Text(
                            "Sin conexión: se muestran los últimos datos guardados",
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.errorContainer)
                                .padding(8.dp),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    when (pestana) {
                        Pestana.INICIO -> InicioPantalla(e.calc)
                        Pestana.FONDO -> FondoPantalla(e.calc)
                        Pestana.PAGADO -> PagadoPantalla(e.calc)
                        Pestana.ACERCA -> AcercaPantalla(e.calc)
                        Pestana.ADMIN -> AdminPantalla(e.calc, repositorio)
                    }
                }
            }
        }
    }
}
