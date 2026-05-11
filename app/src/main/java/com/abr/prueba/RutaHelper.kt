package com.abr.prueba

import android.os.Handler
import android.os.Looper
import com.google.android.gms.maps.model.LatLng
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object RutaHelper {

    private const val API_KEY = "AIzaSyAMBMLInKUf5ZtezofYnNXdliKpKA_4LoY"
    private val executor    = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun obtenerRutaPorCarretera(
        puntos:  List<LatLng>,
        onExito: (List<LatLng>) -> Unit,
        onError: (String) -> Unit
    ) {
        if (puntos.size < 2) {
            onError("Se necesitan al menos 2 puntos")
            return
        }

        executor.execute {
            try {
                val origen  = "${puntos.first().latitude},${puntos.first().longitude}"
                val destino = "${puntos.last().latitude},${puntos.last().longitude}"

                // Waypoints intermedios (si hay más de 2 puntos)
                val waypointsParam = if (puntos.size > 2) {
                    val intermedios = puntos.drop(1).dropLast(1)
                        .joinToString("|") { "${it.latitude},${it.longitude}" }
                    "&waypoints=$intermedios"
                } else ""

                val urlStr = "https://maps.googleapis.com/maps/api/directions/json" +
                        "?origin=$origen" +
                        "&destination=$destino" +
                        waypointsParam +
                        "&mode=driving" +
                        "&key=$API_KEY"

                val conn = URL(urlStr).openConnection() as HttpURLConnection
                conn.connectTimeout = 10_000
                conn.readTimeout    = 10_000

                val responseCode = conn.responseCode
                if (responseCode != 200) {
                    val error = conn.errorStream?.bufferedReader()?.readText() ?: "Error $responseCode"
                    mainHandler.post { onError(error) }
                    return@execute
                }

                val respuesta = conn.inputStream.bufferedReader().readText()
                val latLngs   = parsearRespuesta(respuesta)

                mainHandler.post {
                    if (latLngs.isEmpty()) onError("Sin coordenadas en la respuesta")
                    else onExito(latLngs)
                }

            } catch (e: Exception) {
                mainHandler.post { onError(e.message ?: "Error desconocido") }
            }
        }
    }

    /**
     * La Directions API devuelve la ruta completa codificada en
     * routes[0].overview_polyline.points como una Encoded Polyline.
     * Hay que decodificarla con el algoritmo estándar de Google.
     */
    private fun parsearRespuesta(json: String): List<LatLng> {
        val resultado = mutableListOf<LatLng>()
        try {
            val root   = JSONObject(json)
            val status = root.getString("status")
            if (status != "OK") return resultado

            val polylineEncoded = root
                .getJSONArray("routes")
                .getJSONObject(0)
                .getJSONObject("overview_polyline")
                .getString("points")

            return decodificarPolyline(polylineEncoded)

        } catch (e: Exception) {
            return resultado
        }
    }

    /**
     * Algoritmo estándar de Google para decodificar Encoded Polyline.
     * Convierte el string comprimido en lista de LatLng.
     */
    private fun decodificarPolyline(encoded: String): List<LatLng> {
        val lista  = mutableListOf<LatLng>()
        var index  = 0
        var lat    = 0
        var lng    = 0

        while (index < encoded.length) {
            // Decodificar latitud
            var b: Int
            var shift  = 0
            var result = 0
            do {
                b       = encoded[index++].code - 63
                result  = result or ((b and 0x1f) shl shift)
                shift  += 5
            } while (b >= 0x20)
            val dLat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dLat

            // Decodificar longitud
            shift  = 0
            result = 0
            do {
                b       = encoded[index++].code - 63
                result  = result or ((b and 0x1f) shl shift)
                shift  += 5
            } while (b >= 0x20)
            val dLng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lng += dLng

            lista.add(LatLng(lat / 1e5, lng / 1e5))
        }

        return lista
    }
}