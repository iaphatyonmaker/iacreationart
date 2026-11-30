package com.iaphatyon.vozpadres

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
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
                    "Llamar y el número. Qué hora es, qué día es, batería, y ajustes."
            )
            return true
        }

        if (handleAppOpen(text, speaker)) return true
        if (handleNavigation(text)) return true
        if (handleVolume(text, speaker)) return true
        if (handleCalls(text, speaker)) return true
        if (handleInfo(text, speaker)) return true

        return false
    }

    private fun handleAppOpen(text: String, speaker: Speaker): Boolean {
        val prefixes = listOf(
            "abre la aplicacion", "abrir la aplicacion", "abre aplicacion", "abre la app",
            "abre el app", "abre app", "abre", "abrir", "inicia", "iniciar", "arranca",
            "entra en", "ponme", "quiero ir a", "quiero"
        )
        for (p in prefixes) {
            if (text.startsWith("$p ")) {
                val name = text.removePrefix(p).trim()
                    .removePrefix("el ").removePrefix("la ").removePrefix("una ").removePrefix("un ")
                    .trim()
                if (name.isBlank()) continue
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
