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
 * Lee datos.json, movimientos.json y resultados.json del repositorio privado de
 * GitHub con el token de solo lectura. Guarda una copia para poder abrir la app
 * sin conexión.
 */
class Repositorio(context: Context) {

    data class Carga(val datos: Datos, val sorteos: List<Sorteo>, val desdeCache: Boolean)

    private val carpeta = context.filesDir

    private fun combinar(datos: String, movimientos: String?): Datos {
        val d = Parser.datos(datos)
        return d.copy(movimientos = d.movimientos + Parser.movimientos(movimientos))
    }

    private fun copia(nombre: String): String? =
        File(carpeta, nombre).takeIf { it.exists() }?.readText()

    suspend fun cargar(): Result<Carga> = withContext(Dispatchers.IO) {
        runCatching {
            try {
                val datos = descargar("datos.json")
                    ?: throw IOException("No se encuentra datos.json en el repositorio")
                val movimientos = descargar("movimientos.json")
                val resultados = descargar("resultados.json")
                val carga = Carga(combinar(datos, movimientos), Parser.sorteos(resultados), desdeCache = false)
                File(carpeta, "datos.json").writeText(datos)
                if (movimientos != null) File(carpeta, "movimientos.json").writeText(movimientos)
                if (resultados != null) File(carpeta, "resultados.json").writeText(resultados)
                carga
            } catch (e: Exception) {
                val copiaDatos = copia("datos.json") ?: throw e
                Carga(
                    combinar(copiaDatos, copia("movimientos.json")),
                    Parser.sorteos(copia("resultados.json")),
                    desdeCache = true,
                )
            }
        }
    }

    /**
     * Los movimientos de movimientos.json tal como están AHORA en GitHub (sin copia
     * local), para que el administrador no pise lo que haya metido otro.
     */
    suspend fun movimientosActuales(): List<Movimiento> = withContext(Dispatchers.IO) {
        Parser.movimientos(descargar("movimientos.json"))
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
