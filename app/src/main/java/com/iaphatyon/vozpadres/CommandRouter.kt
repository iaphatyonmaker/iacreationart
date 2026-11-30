package com.iaphatyon.vozpadres

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.RecognizerIntent
import org.json.JSONObject
import java.io.BufferedReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CommandRouter(private val context: Context) {

    fun interface Speaker {
        fun speak(text: String)
    }

    private fun normalize(s: String): String = s
        .lowercase(Locale("es"))
        .replace(Regex("[áàä]"), "a")
        .replace(Regex("[éèë]"), "e")
        .replace(Regex("[íìï]"), "i")
        .replace(Regex("[óòö]"), "o")
        .replace(Regex("[úùü]"), "u")
        .replace(Regex("[¿¡?!.]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun execute(rawText: String, speaker: Speaker): Boolean {
        val text = normalize(rawText)
        if (text.isBlank()) return false

        val helpWords = listOf("ayuda", "comandos", "que puedes hacer", "que dices")
        if (helpWords.any { text.startsWith(it) || text == it }) {
            speaker.speak(
                "Puedo abrir aplicaciones diciendo abre y el nombre. " +
                    "Volver atrás, ir al inicio, ver notificaciones, multitarea. " +
                    "Subir o bajar el volumen, silenciar. " +
                    "Llamar y el número. Encender o apagar la linterna. " +
                    "Buscar en internet o en YouTube diciendo busca. " +
                    "Qué tiempo hace. Qué hora es, qué día es, batería y ajustes. " +
                    "Y pídeme que me ponga feliz, triste, enojada, o di modo demo."
            )
            return true
        }

        if (handleFlashlight(text, speaker)) return true
        if (handleNavigation(text)) return true
        if (handleVolume(text, speaker)) return true
        if (handleCalls(text, speaker)) return true
        if (handleInfo(text, speaker)) return true
        if (handleWeather(text, speaker)) return true
        if (handleWebSearch(text, speaker)) return true
        if (handleAppOpen(text, speaker)) return true

        return false
    }

    private fun handleFlashlight(text: String, speaker: Speaker): Boolean {
        val on = listOf("enciende la linterna", "enciende linterna", "encender la linterna",
            "prende la linterna", "prende linterna", "da me luz", "dame luz")
        val off = listOf("apaga la linterna", "apaga linterna", "apagar la linterna",
            "apaga la luz", "quita la luz", "apagar la luz")
        when {
            on.any { text == it || text.startsWith("$it ") } -> {
                val err = Flashlight.toggle(context, true)
                speaker.speak(err ?: "Linterna encendida")
                return true
            }
            off.any { text == it || text.startsWith("$it ") } -> {
                val err = Flashlight.toggle(context, false)
                speaker.speak(err ?: "Linterna apagada")
                return true
            }
        }
        return false
    }

    private fun urlJson(url: String): JSONObject {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 6000
        conn.readTimeout = 6000
        conn.setRequestProperty("User-Agent", "VozPadres/1.0")
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        conn.disconnect()
        return JSONObject(text)
    }

    private fun weatherDescription(code: Int): String = when (code) {
        0 -> "cielo despejado"
        in 1..2 -> "algo nublado"
        3 -> "nublado"
        45, 48 -> "con niebla"
        in 51..57 -> "con llovizna"
        in 61..67, in 80..82 -> "con lluvia"
        in 71..77, in 85..86 -> "con nieve"
        in 95..99 -> "con tormenta"
        else -> ""
    }

    private fun handleWeather(text: String, speaker: Speaker): Boolean {
        val triggers = listOf("que tiempo hace", "como esta el tiempo", "el clima", "la temperatura", "que temperatura")
        if (triggers.none { text.contains(it) }) return false
        speaker.speak("Buscando el tiempo...")
        Thread {
            var city = "tu zona"
            var temp: Int? = null
            var desc = ""
            try {
                val geo = urlJson("http://ip-api.com/json/?fields=city,lat,lon")
                city = geo.optString("city", city)
                val lat = geo.optDouble("lat", 0.0)
                val lon = geo.optDouble("lon", 0.0)
                val w = urlJson(
                    "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current_weather=true"
                )
                val cw = w.optJSONObject("current_weather")
                temp = cw?.optDouble("temperature")?.toInt()
                desc = weatherDescription(cw?.optInt("weathercode") ?: -1)
            } catch (e: Exception) {
            }
            val t = temp
            val d = desc
            val c = city
            Handler(Looper.getMainLooper()).post {
                if (t != null) speaker.speak("En $c hay $t grados $d")
                else speaker.speak("No pude saber el tiempo, quizá no hay internet")
            }
        }.start()
        return true
    }

    private fun openUrl(context: Context, address: String): Boolean {
        val url = if (address.startsWith("http")) address else "https://$address"
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    private fun handleWebSearch(text: String, speaker: Speaker): Boolean {
        if (text.startsWith("busca ")) {
            var query = text.removePrefix("busca ").trim()
            var youtube = false
            listOf(" en google", " en internet", " en youtube").forEach { suffix ->
                if (query.endsWith(suffix)) {
                    if (suffix == " en youtube") youtube = true
                    query = query.removeSuffix(suffix).trim()
                }
            }
            if (query.isBlank()) return false
            val intent = if (youtube) {
                Intent(Intent.ACTION_SEARCH)
                    .setPackage("com.google.android.youtube")
                    .putExtra("query", query)
            } else {
                Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", query)
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = runCatching { context.startActivity(intent) }.isSuccess
            if (!ok) {
                val web = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://www.google.com/search?q=" + URLEncoder.encode(query, "UTF-8"))
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(web) }
            }
            speaker.speak("Buscando $query")
            return true
        }
        return false
    }

    private fun handleAppOpen(text: String, speaker: Speaker): Boolean {
        val prefixes = listOf(
            "abre la pagina de", "abrir la pagina de", "abre la pagina", "abre el sitio de",
            "abre la aplicacion", "abrir la aplicacion", "abre aplicacion", "abre la app",
            "abre el app", "abre app", "abre", "abrir", "inicia", "iniciar", "arranca",
            "entra en", "ponme", "quiero ir a", "quiero"
        )
        for (p in prefixes) {
            if (text.startsWith("$p ")) {
                val name = text.removePrefix(p).trim()
                    .removePrefix("el ").removePrefix("la ").removePrefix("una ").removePrefix("un ")
                    .removePrefix("pagina de ").removePrefix("pagina ").removePrefix("sitio de ")
                    .trim()
                if (name.isBlank()) continue
                if (name.contains(".")) {
                    if (openUrl(context, name)) {
                        speaker.speak("Abriendo $name")
                        return true
                    }
                    speaker.speak("No pude abrir la página $name")
                    return true
                }
                if (p.contains("pagina") || p.contains("sitio")) {
                    openUrl(context, "google.com/search?q=" + URLEncoder.encode(name, "UTF-8"))
                    speaker.speak("Buscando $name en internet")
                    return true
                }
                val app = AppLauncher.findApp(context, name)
                if (app != null && AppLauncher.launch(context, app)) {
                    speaker.speak("Abriendo ${app.label}")
                    return true
                }
                speaker.speak("No encontré la aplicación $name")
                return true
            }
        }
        return false
    }

    private fun handleNavigation(text: String): Boolean {
        val service = AssistantAccessibilityService.instance
        val pairs: List<Pair<List<String>, Int>> = listOf(
            listOf("vuelve atras", "ve atras", "atras", "regresa", "retrocede") to
                AccessibilityService.GLOBAL_ACTION_BACK,
            listOf("pantalla de inicio", "vamos al inicio", "ve al inicio", "inicio", "home", "escritorio") to
                AccessibilityService.GLOBAL_ACTION_HOME,
            listOf("notificaciones", "barra de notificaciones", "baja las notificaciones") to
                AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS,
            listOf("aplicaciones recientes", "apps abiertas", "multitarea", "recientes", "ventanas recientes") to
                AccessibilityService.GLOBAL_ACTION_RECENTS
        )
        for ((words, action) in pairs) {
            if (words.any { text == it || text.startsWith("$it ") || text.endsWith(" $it") }) {
                if (service == null || !service.doGlobal(action)) return false
                return true
            }
        }
        return false
    }

    private fun handleVolume(text: String, speaker: Speaker): Boolean {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false

        val isUp = listOf("sube el volumen", "subir volumen", "sube volumen", "mas volumen", "volumen arriba")
            .any { text.startsWith(it) || text.contains(it) }
        val isDown = listOf("baja el volumen", "bajar volumen", "baja volumen", "menos volumen", "volumen abajo", "silencia el volumen")
            .any { text.startsWith(it) || text.contains(it) }
        val isMute = listOf("silenciar", "silencio", "pon en silencio", "modo silencio", "mudo")
            .any { text == it || text.startsWith("$it ") || text.endsWith(" $it") }

        when {
            isUp -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0)
                speaker.speak("Subiendo volumen")
                return true
            }
            isDown -> {
                audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, 0)
                speaker.speak("Bajando volumen")
                return true
            }
            isMute -> {
                audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
                speaker.speak("Modo silencio activado")
                return true
            }
        }
        return false
    }

    private fun handleCalls(text: String, speaker: Speaker): Boolean {
        val prefixes = listOf("llama al", "llama a la", "llama al numero", "llama a", "llamar a", "marcar")
        for (p in prefixes) {
            if (text.startsWith("$p ")) {
                val target = text.removePrefix(p).trim()
                if (target.isBlank()) continue
                val digits = target.replace(Regex("[^0-9+]"), "")
                if (digits.length >= 3) {
                    AppLauncher.dial(context, digits)
                    speaker.speak("Marcando $digits")
                } else {
                    AppLauncher.openContacts(context)
                    speaker.speak("Abriendo contactos para llamar a $target")
                }
                return true
            }
        }
        return false
    }

    private fun handleInfo(text: String, speaker: Speaker): Boolean {
        if (text.contains("que hora es") || text == "hora" || text.endsWith(" la hora")) {
            val time = SimpleDateFormat("HH:mm", Locale("es")).format(Date())
            speaker.speak("Son las $time")
            return true
        }
        if (text.contains("que dia es") || text.contains("fecha") || text.contains("que dia es hoy")) {
            val date = SimpleDateFormat("EEEE d 'de' MMMM", Locale("es")).format(Date())
            speaker.speak("Hoy es $date")
            return true
        }
        if (text.contains("bateria") || text.contains("cuanta bateria")) {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (level >= 0) speaker.speak("Batería al ${level * 100 / scale} por ciento")
            else speaker.speak("No pude leer la batería")
            return true
        }
        if (text.contains("ajustes") || text.contains("configuracion") || text == "ajustes del telefono") {
            AppLauncher.openSettings(context)
            speaker.speak("Abriendo ajustes")
            return true
        }
        return false
    }
}
