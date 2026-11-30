package com.iacreationart.deepseeklocal

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.iacreationart.deepseeklocal.engine.Llm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : AppCompatActivity() {

    private val messages = mutableListOf<Message>()
    private lateinit var adapter: MessageAdapter
    private var handle = 0L
    private var generating = false

    private lateinit var recyclerView: RecyclerView
    private lateinit var input: EditText
    private lateinit var sendButton: ImageButton
    private lateinit var stopButton: ImageButton
    private lateinit var statusView: TextView
    private lateinit var progressOverlay: View
    private lateinit var progressStatus: TextView
    private lateinit var progressBar: ProgressBar

    private val modelFile: File
        get() = File(filesDir, "models/$MODEL_ASSET_NAME")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        recyclerView = findViewById(R.id.recycler_messages)
        input = findViewById(R.id.input_message)
        sendButton = findViewById(R.id.button_send)
        stopButton = findViewById(R.id.button_stop)
        statusView = findViewById(R.id.text_status)
        progressOverlay = findViewById(R.id.progress_overlay)
        progressStatus = findViewById(R.id.progress_status)
        progressBar = findViewById(R.id.progress_bar)

        adapter = MessageAdapter(messages)
        recyclerView.layoutManager = LinearLayoutManager(this).apply {
            stackFromEnd = true
        }
        recyclerView.adapter = adapter

        sendButton.setOnClickListener { sendMessage() }
        stopButton.setOnClickListener {
            if (generating) Llm.stopGeneration(handle)
        }

        initializeEngine()
    }

    private fun initializeEngine() {
        lifecycleScope.launch {
            progressOverlay.visibility = View.VISIBLE
            try {
                withContext(Dispatchers.IO) {
                    prepareModelFile()
                }
                progressStatus.text = getString(R.string.status_loading_model)
                val threads = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
                handle = withContext(Dispatchers.IO) {
                    Llm.loadModel(modelFile.absolutePath, N_CTX, threads)
                }
                if (handle == 0L) {
                    throw IllegalStateException(getString(R.string.error_load_model))
                }
                progressOverlay.visibility = View.GONE
                statusView.text = getString(R.string.status_ready)
                input.isEnabled = true
                sendButton.isEnabled = true
            } catch (e: Exception) {
                progressOverlay.visibility = View.GONE
                statusView.text = getString(R.string.status_error, e.message ?: "")
                Toast.makeText(this@MainActivity, e.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun prepareModelFile() {
        if (modelFile.exists() && modelFile.length() == EXPECTED_MODEL_BYTES) return
        modelFile.parentFile?.mkdirs()
        assets.open(MODEL_ASSET_PATH).use { input ->
            modelFile.outputStream().use { output ->
                val total = input.available().toLong().coerceAtLeast(1)
                val buffer = ByteArray(1 shl 20)
                var copied = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    copied += read
                    val percent = ((copied * 100) / total).toInt()
                    runOnUiThread {
                        progressStatus.text = getString(R.string.status_copying_model, percent)
                    }
                }
                output.fd.sync()
            }
        }
    }

    private fun sendMessage() {
        if (generating || handle == 0L) return
        val text = input.text.toString().trim()
        if (text.isEmpty()) return
        input.setText("")

        messages.add(Message(isUser = true, text = text))
        messages.add(Message(isUser = false, text = ""))
        adapter.notifyItemRangeInserted(messages.size - 2)
        scrollToBottom()

        generating = true
        sendButton.isEnabled = false
        stopButton.visibility = View.VISIBLE
        statusView.text = getString(R.string.status_generating)

        val prompt = buildPrompt()
        val raw = StringBuilder()
        val lastIndex = messages.size - 1

        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                Llm.sendPrompt(handle, prompt) { piece ->
                    raw.append(piece)
                    val shown = displayText(raw.toString())
                    runOnUiThread {
                        messages[lastIndex].text = shown
                        adapter.notifyItemChanged(lastIndex)
                        scrollToBottom()
                    }
                }
            }
            messages[lastIndex].text =
                if (ok) displayText(raw.toString()).ifEmpty { getString(R.string.empty_response) }
                else getString(R.string.error_generation)
            adapter.notifyItemChanged(lastIndex)
            scrollToBottom()
            generating = false
            sendButton.isEnabled = true
            stopButton.visibility = View.GONE
            statusView.text = getString(R.string.status_ready)
        }
    }

    private fun buildPrompt(): String {
        val history = StringBuilder(BOS)
        var current: String? = null
        for (message in messages) {
            if (message.isUser) {
                current = message.text
            } else if (current != null && message.text.isNotBlank() &&
                message.text != getString(R.string.error_generation) &&
                message.text != getString(R.string.empty_response)
            ) {
                history.append(USER_TAG).append(current)
                    .append(ASSISTANT_TAG).append(EMPTY_THINK)
                    .append(message.text).append(EOT)
                current = null
            }
        }
        val lastUser = current ?: ""
        return history.append(USER_TAG).append(lastUser)
            .append(ASSISTANT_TAG).append(EMPTY_THINK).toString()
    }

    private fun displayText(raw: String): String {
        val open = raw.indexOf(THINK_OPEN)
        if (open < 0) return raw.trim()
        val head = raw.substring(0, open)
        val close = raw.indexOf(THINK_CLOSE, open)
        val tail = if (close >= 0) raw.substring(close + THINK_CLOSE.length) else ""
        return (head + tail).trim()
    }

    private fun scrollToBottom() {
        recyclerView.post {
            recyclerView.smoothScrollToPosition((messages.size - 1).coerceAtLeast(0))
        }
    }

    override fun onDestroy() {
        if (handle != 0L) {
            Llm.stopGeneration(handle)
            Llm.freeModel(handle)
            handle = 0L
        }
        super.onDestroy()
    }

    private companion object {
        const val MODEL_ASSET_PATH = "models/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf"
        const val MODEL_ASSET_NAME = "DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf"
        const val EXPECTED_MODEL_BYTES = 1117321312L
        const val N_CTX = 4096

        const val BOS = "<｜begin▁of▁sentence｜>"
        const val USER_TAG = "<｜User｜>"
        const val ASSISTANT_TAG = "<｜Assistant｜>"
        const val EOT = "<｜end▁of▁sentence｜>"
        const val EMPTY_THINK = "<｜think｜>\n\n<｜/think｜>\n\n"
        const val THINK_OPEN = "<｜think｜>"
        const val THINK_CLOSE = "<｜/think｜>"
    }
}
