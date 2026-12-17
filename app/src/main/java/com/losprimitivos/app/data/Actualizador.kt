package com.losprimitivos.app.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.losprimitivos.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Busca en las releases del repositorio una versión más nueva de la app,
 * la descarga y abre el instalador de Android.
 * Cada release se llama "build-N", donde N es el versionCode.
 */
class Actualizador(private val context: Context) {

    data class Version(val codigo: Int, val nombre: String, val urlApk: String)

    private fun abrir(url: String, accept: String, conToken: Boolean = true): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 60_000
            useCaches = false
            setRequestProperty("Accept", accept)
            if (conToken) {
                setRequestProperty("Authorization", "Bearer ${BuildConfig.TOKEN_LECTURA}")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            }
        }

    /** Devuelve la versión nueva, o null si no hay ninguna (o no se puede comprobar). */
    suspend fun buscar(): Version? = withContext(Dispatchers.IO) {
        runCatching {
            if (BuildConfig.TOKEN_LECTURA.isBlank()) return@runCatching null
            val con = abrir(
                "https://api.github.com/repos/${BuildConfig.REPO}/releases/latest",
                "application/vnd.github+json",
            )
            try {
                if (con.responseCode != 200) return@runCatching null
                val o = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
                val codigo = o.getString("tag_name").substringAfter("build-").toIntOrNull()
                    ?: return@runCatching null
                if (codigo <= BuildConfig.VERSION_CODE) return@runCatching null
                val assets = o.getJSONArray("assets")
                val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                    .firstOrNull { it.getString("name").endsWith(".apk") }
                    ?: return@runCatching null
                Version(codigo, o.optString("name", "build-$codigo"), apk.getString("url"))
            } finally {
                con.disconnect()
            }
        }.getOrNull()
    }

    /** Descarga el APK a la caché de la app. */
    suspend fun descargar(v: Version): File = withContext(Dispatchers.IO) {
        val carpeta = File(context.cacheDir, "actualizaciones").apply { mkdirs() }
        val destino = File(carpeta, "los-primitivos.apk")
        val con = abrir(v.urlApk, "application/octet-stream")
        // GitHub redirige a un almacenamiento externo que no admite el token: seguimos la
        // redirección a mano y sin cabecera de autorización.
        con.instanceFollowRedirects = false
        try {
            when (val codigo = con.responseCode) {
                200 -> con.inputStream.use { i -> destino.outputStream().use { o -> i.copyTo(o) } }
                301, 302, 303, 307, 308 -> {
                    val destinoUrl = con.getHeaderField("Location") ?: throw IOException("Redirección sin destino")
                    val segunda = abrir(destinoUrl, "application/octet-stream", conToken = false)
                    try {
                        if (segunda.responseCode != 200) throw IOException("Error al descargar (HTTP ${segunda.responseCode})")
                        segunda.inputStream.use { i -> destino.outputStream().use { o -> i.copyTo(o) } }
                    } finally {
                        segunda.disconnect()
                    }
                }
                else -> throw IOException("Error al descargar (HTTP $codigo)")
            }
        } finally {
            con.disconnect()
        }
        destino
    }

    /**
     * Abre el instalador. Si Android aún no permite a esta app instalar otras,
     * abre esos ajustes y devuelve false: al volver, hay que pulsar Actualizar otra vez.
     */
    fun instalar(apk: File): Boolean {
        if (!context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.actualizaciones", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        return true
    }
}
