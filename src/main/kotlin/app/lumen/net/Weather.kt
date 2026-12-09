package app.lumen.net

import app.lumen.creature.Climate
import app.lumen.data.Settings
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.LocalDate

data class Place(val name: String, val region: String, val country: String, val lat: Double, val lon: Double) {
    fun label(): String = listOf(name, region, country).filter { it.isNotBlank() }.joinToString(", ")
}

/**
 * Temperatura actual desde Open-Meteo (gratuito, sin clave ni cuenta). Es lo ÚNICO de Lumen que
 * usa Internet, está apagado por defecto y solo envía las coordenadas de la ciudad elegida.
 */
object Weather {
    private val client: HttpClient by lazy {
        HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build()
    }

    fun parseTemperature(json: String): Float? {
        val m = Regex("\"current\"\\s*:\\s*\\{[^}]*\"temperature_2m\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").find(json)
        return m?.groupValues?.get(1)?.toFloatOrNull()
    }

    fun parsePlaces(json: String): List<Place> {
        val out = ArrayList<Place>()
        for (obj in Regex("\\{[^{}]*\"latitude\"[^{}]*}").findAll(json)) {
            val t = obj.value
            fun str(k: String) = Regex("\"$k\"\\s*:\\s*\"([^\"]*)\"").find(t)?.groupValues?.get(1) ?: ""
            fun num(k: String) = Regex("\"$k\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)").find(t)?.groupValues?.get(1)?.toDoubleOrNull()
            val lat = num("latitude") ?: continue
            val lon = num("longitude") ?: continue
            val name = str("name")
            if (name.isBlank()) continue
            out.add(Place(name, str("admin1"), str("country"), lat, lon))
        }
        return out
    }

    private fun get(url: String): String {
        val req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(10))
            .header("User-Agent", "Lumen/1.0").GET().build()
        val resp = client.send(req, HttpResponse.BodyHandlers.ofString(Charsets.UTF_8))
        if (resp.statusCode() != 200) throw java.io.IOException("HTTP ${resp.statusCode()}")
        return resp.body()
    }

    fun fetchTemperature(lat: Double, lon: Double): Result<Float> = runCatching {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m"
        parseTemperature(get(url)) ?: throw java.io.IOException("Respuesta sin temperatura")
    }

    fun searchPlaces(query: String): Result<List<Place>> = runCatching {
        val q = URLEncoder.encode(query.trim(), Charsets.UTF_8)
        parsePlaces(get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=6&language=es&format=json"))
    }

    /**
     * Decide si hay que avisar. Avisa UNA sola vez por tipo y por día: si sigue haciendo calor,
     * no repite. Devuelve null si no toca avisar. Guarda lo avisado en [s].
     */
    fun decide(s: Settings, tempC: Float, today: LocalDate = LocalDate.now()): Climate? {
        val kind = when {
            tempC > s.hotC -> Climate.HOT
            tempC < s.coldC -> Climate.COLD
            else -> return null
        }
        if (s.weatherLastKind == kind.name && s.weatherLastDate == today.toString()) return null
        s.weatherLastKind = kind.name
        s.weatherLastDate = today.toString()
        return kind
    }
}
