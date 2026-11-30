package com.iaphatyon.vozpadres

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

class MainActivity : Activity(), RecognitionListener, TextToSpeech.OnInitListener {

    companion object {
        private const val AVATAR_IDLE = 0
        private const val AVATAR_LISTENING = 1
        private const val AVATAR_TALKING = 2
    }

    private lateinit var avatarView: ImageView
    private lateinit var statusText: TextView
    private lateinit var logText: TextView
    private lateinit var micButton: Button
    private lateinit var continuousCheck: CheckBox
    private lateinit var overlayCheck: CheckBox
    private lateinit var floating: FloatingAvatar
    private var floatingEnabled = false
    private var pendingFloating = false
    private var isTalking = false
    private lateinit var speech: SpeechRecognizer
    private lateinit var tts: TextToSpeech
    private var ttsReady = false
    private var continuous = false
    private lateinit var router: CommandRouter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()

        router = CommandRouter(this)
        floating = FloatingAvatar(this)
        speech = SpeechRecognizer.createSpeechRecognizer(this)
        speech.setRecognitionListener(this)
        tts = TextToSpeech(this, this)
        tts.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                isTalking = true
                runOnUiThread { setAvatar(AVATAR_TALKING) }
            }
            override fun onDone(utteranceId: String?) {
                isTalking = false
                runOnUiThread { setAvatar(AVATAR_IDLE) }
            }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isTalking = false
                runOnUiThread { setAvatar(AVATAR_IDLE) }
            }
        })

        micButton.setOnClickListener {
            setAvatar(AVATAR_LISTENING)
            startListening()
        }
        continuousCheck.setOnCheckedChangeListener { _, checked ->
            continuous = checked
            if (checked) startListening()
        }
        overlayCheck.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                if (floating.hasPermission()) {
                    floatingEnabled = true
                } else {
                    pendingFloating = true
                    floating.requestPermission()
                }
            } else {
                floatingEnabled = false
                floating.hide()
            }
        }

        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
        if (!isAccessibilityEnabled()) {
            log("Activa el servicio de accesibilidad para los comandos de navegación (atrás, inicio, notificaciones, multitarea).")
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale("es")
            ttsReady = true
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val service = "$packageName/${AssistantAccessibilityService::class.java.name}"
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.split(":").contains(service)
    }

    private fun buildUi() {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(32), dp(24), dp(24))
            setBackgroundColor(0xFFFAFAFA.toInt())
        }
        val title = TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(0xFF1565C0.toInt())
        }
        avatarView = ImageView(this).apply {
            setImageResource(R.drawable.avatar_idle)
            adjustmentViewBounds = true
            layoutParams = LinearLayout.LayoutParams(dp(110), dp(190)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(8)
            }
        }
        statusText = TextView(this).apply {
            text = "Pulsa el botón y habla"
            textSize = 20f
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(16))
        }
        micButton = Button(this).apply {
            text = "🎤  Habla"
            textSize = 22f
            setPadding(0, dp(20), 0, dp(20))
        }
        continuousCheck = CheckBox(this).apply {
            text = "Escucha continua"
            textSize = 16f
            gravity = Gravity.CENTER
        }
        overlayCheck = CheckBox(this).apply {
            text = "Aparecer sobre otras apps"
            textSize = 16f
            gravity = Gravity.CENTER
        }
        logText = TextView(this).apply {
            textSize = 15f
            setTextColor(0xFF444444.toInt())
        }
        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { topMargin = dp(16) }
        }
        scroll.addView(logText)

        root.addView(title)
        root.addView(avatarView)
        root.addView(statusText)
        root.addView(micButton)
        root.addView(continuousCheck)
        root.addView(overlayCheck)
        root.addView(scroll)
        setContentView(root)
    }

    private fun setAvatar(state: Int) {
        val res = when (state) {
            AVATAR_LISTENING -> R.drawable.avatar_listening
            AVATAR_TALKING -> R.drawable.avatar_talking
            else -> R.drawable.avatar_idle
        }
        avatarView.setImageResource(res)
        avatarView.animate().scaleX(1.12f).scaleY(1.12f).setDuration(150).withEndAction {
            avatarView.animate().scaleX(1f).scaleY(1f).setDuration(150).start()
        }.start()
        when (state) {
            AVATAR_LISTENING -> if (floatingEnabled) floating.peek(res)
            AVATAR_TALKING -> if (floatingEnabled) floating.descend(res)
            else -> avatarView.postDelayed({
                if (!isTalking) floating.hide()
            }, 350)
        }
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusText.text = "Reconocimiento de voz no disponible"
            return
        }
        statusText.text = "Escuchando..."
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
        runCatching { speech.startListening(intent) }
    }

    private fun stopListening() {
        runCatching { speech.stopListening() }
    }

    private fun handleResult(spoken: String) {
        log("🗣 ${spoken}")
        val handled = router.execute(spoken, object : CommandRouter.Speaker {
            override fun speak(text: String) {
                respond(text)
            }
        })
        if (!handled) respond("No entendí. Di ayuda para ver los comandos.")
    }

    private fun respond(text: String) {
        log("🤖 $text")
        if (ttsReady) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                tts.speak(text, TextToSpeech.QUEUE_ADD, Bundle.EMPTY, "voz")
            } else {
                @Suppress("DEPRECATION")
                tts.speak(text, TextToSpeech.QUEUE_ADD, null)
            }
        }
    }

    private fun log(line: String) {
        logText.text = "$line\n${logText.text}"
    }

    override fun onResults(results: Bundle) {
        val matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        statusText.text = "Pulsa el botón y habla"
        setAvatar(AVATAR_IDLE)
        if (!matches.isNullOrEmpty() && matches[0].isNotBlank()) {
            handleResult(matches[0])
        }
        if (continuous) startListening()
    }

    override fun onPartialResults(partialResults: Bundle) {
        val partial = partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        if (!partial.isNullOrEmpty()) statusText.text = partial[0]
    }

    override fun onError(error: Int) {
        statusText.text = when (error) {
            SpeechRecognizer.ERROR_NO_MATCH -> "No te escuché, prueba otra vez"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No detecté tu voz"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta permiso de micrófono"
            else -> "Error $error, prueba otra vez"
        }
        setAvatar(AVATAR_IDLE)
        if (continuous) startListening()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && (grantResults.isEmpty() || grantResults[0] != PackageManager.PERMISSION_GRANTED)) {
            statusText.text = "Necesito el permiso del micrófono"
        }
    }

    override fun onReadyForSpeech(params: Bundle?) {
        statusText.text = "Escuchando..."
        setAvatar(AVATAR_LISTENING)
    }

    override fun onBeginningOfSpeech() {}
    override fun onRmsChanged(rmsdB: Float) {}
    override fun onBufferReceived(buffer: ByteArray?) {}
    override fun onEndOfSpeech() {
        statusText.text = "Procesando..."
    }
    override fun onEvent(eventType: Int, params: Bundle?) {}

    override fun onResume() {
        super.onResume()
        if (pendingFloating) {
            pendingFloating = false
            if (floating.hasPermission()) {
                floatingEnabled = true
            } else {
                floatingEnabled = false
                overlayCheck.isChecked = false
            }
        }
    }

    override fun onDestroy() {
        floating.hide()
        speech.destroy()
        tts.shutdown()
        super.onDestroy()
    }
}
