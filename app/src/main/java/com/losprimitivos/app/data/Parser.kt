package com.losprimitivos.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Convierte datos.json y resultados.json en objetos del modelo. */
object Parser {

    private fun fecha(s: String): LocalDate = LocalDate.parse(s)

    private fun JSONObject.texto(clave: String): String? =
        if (has(clave) && !isNull(clave)) getString(clave) else null

    private fun JSONObject.entero(clave: String): Int? =
        if (has(clave) && !isNull(clave)) getInt(clave) else null

    private fun JSONArray.objetos(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
    private fun JSONArray.enteros(): List<Int> = (0 until length()).map { getInt(it) }
    private fun JSONArray.textos(): List<String> = (0 until length()).map { getString(it) }

    private fun movimientosDe(a: JSONArray?): List<Movimiento> = a?.objetos()?.map { m ->
        Movimiento(
            fecha = fecha(m.getString("fecha")),
            tipo = m.getString("tipo"),
            jugador = m.texto("jugador"),
            importe = m.getDouble("importe"),
            concepto = m.texto("concepto"),
        )
    } ?: emptyList()

    /** movimientos.json: { "movimientos": [ ... ] } */
    fun movimientos(texto: String?): List<Movimiento> {
        if (texto.isNullOrBlank()) return emptyList()
        return movimientosDe(JSONObject(texto).optJSONArray("movimientos"))
    }

    fun datos(texto: String): Datos {
        val o = JSONObject(texto)
        val c = o.getJSONObject("config")
        val config = Config(c.getDouble("precio_apuesta"), fecha(c.getString("inicio")))

        val boletos = o.getJSONArray("boletos").objetos().map { b ->
            val apuestas = b.getJSONArray("apuestas")
            Boleto(
                desde = fecha(b.getString("desde")),
                tipo = b.getString("tipo"),
                reintegro = b.entero("reintegro"),
                apuestas = (0 until apuestas.length()).map { apuestas.getJSONArray(it).enteros() },
            )
        }

        val jugadores = o.getJSONArray("jugadores").objetos().map { j ->
            Jugador(
                id = j.getString("id"),
                nombre = j.getString("nombre"),
                apodo = j.texto("apodo"),
                activoDesde = fecha(j.getString("activo_desde")),
                activoHasta = j.texto("activo_hasta")?.let { fecha(it) },
            )
        }

        // Antiguo: movimientos dentro de datos.json. Ahora van en movimientos.json.
        val movimientos = movimientosDe(o.optJSONArray("movimientos"))

        val condiciones = o.optJSONArray("condiciones")?.textos() ?: emptyList()

        return Datos(config, boletos, jugadores, movimientos, condiciones)
    }

    fun sorteos(texto: String?): List<Sorteo> {
        if (texto.isNullOrBlank()) return emptyList()
        return JSONObject(texto).getJSONArray("sorteos").objetos().map { s ->
            Sorteo(
                fecha = fecha(s.getString("fecha")),
                numApuestas = s.getInt("num_apuestas"),
                coste = s.getDouble("coste"),
                estado = s.getString("estado"),
                combinacion = s.optJSONArray("combinacion")?.enteros(),
                complementario = s.entero("complementario"),
                reintegro = s.entero("reintegro"),
                reintegroAcertado = s.optBoolean("reintegro_acertado", false),
                premioTotal = s.optDouble("premio_total", 0.0),
                apuestas = s.optJSONArray("apuestas")?.objetos()?.map { a ->
                    ApuestaComprobada(
                        apuesta = a.getJSONArray("apuesta").enteros(),
                        aciertos = a.getInt("aciertos"),
                        complementario = a.optBoolean("complementario", false),
                        categoria = a.texto("categoria"),
                        premio = if (a.isNull("premio")) null else a.getDouble("premio"),
                    )
                } ?: emptyList(),
            )
        }
    }
}
