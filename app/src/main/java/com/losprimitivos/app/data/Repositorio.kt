package com.losprimitivos.app.data

import android.content.Context
import com.losprimitivos.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Lee datos.json y resultados.json del repositorio privado de GitHub con el
 * token de solo lectura. Guarda una copia para poder abrir la app sin conexión.
 */
class Repositorio(context: Context) {

    data class Carga(val datos: Datos, val sorteos: List<Sorteo>, val desdeCache: Boolean)

    private val carpeta = context.filesDir

    suspend fun cargar(): Result<Carga> = withContext(Dispatchers.IO) {
        runCatching {
            try {
                val datos = descargar("datos.json")
                    ?: throw IOException("No se encuentra datos.json en el repositorio")
                val resultados = descargar("resultados.json")
                val carga = Carga(Parser.datos(datos), Parser.sorteos(resultados), desdeCache = false)
                File(carpeta, "datos.json").writeText(datos)
                if (resultados != null) File(carpeta, "resultados.json").writeText(resultados)
                carga
            } catch (e: Exception) {
                val copiaDatos = File(carpeta, "datos.json")
                if (!copiaDatos.exists()) throw e
                val copiaResultados = File(carpeta, "resultados.json")
                Carga(
                    Parser.datos(copiaDatos.readText()),
                    Parser.sorteos(if (copiaResultados.exists()) copiaResultados.readText() else null),
                    desdeCache = true,
                )
            }
        }
    }

    private fun descargar(ruta: String): String? {
        if (BuildConfig.TOKEN_LECTURA.isBlank()) {
            throw IOException("La app se compiló sin el token de lectura (secreto TOKEN_LECTURA)")
        }
        val url = URL("https://api.github.com/repos/${BuildConfig.REPO}/contents/$ruta")
        val con = url.openConnection() as HttpURLConnection
        try {
            con.connectTimeout = 10_000
            con.readTimeout = 15_000
            con.useCaches = false
            con.setRequestProperty("Accept", "application/vnd.github.raw+json")
            con.setRequestProperty("Authorization", "Bearer ${BuildConfig.TOKEN_LECTURA}")
            con.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            return when (val codigo = con.responseCode) {
                200 -> con.inputStream.bufferedReader().use { it.readText() }
                404 -> null
                401, 403 -> throw IOException("GitHub rechaza el token (HTTP $codigo). ¿Ha caducado?")
                else -> throw IOException("Error al leer $ruta (HTTP $codigo)")
            }
        } finally {
            con.disconnect()
        }
    }
}
