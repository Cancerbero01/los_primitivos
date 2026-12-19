package com.losprimitivos.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.losprimitivos.app.data.Actualizador
import com.losprimitivos.app.data.Repositorio
import com.losprimitivos.app.ui.App
import com.losprimitivos.app.ui.TemaPrimitivos

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Iconos de la barra de estado en blanco, sobre la barra verde
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        val repositorio = Repositorio(applicationContext)
        val actualizador = Actualizador(applicationContext)
        setContent {
            TemaPrimitivos {
                App(repositorio, actualizador)
            }
        }
    }
}
