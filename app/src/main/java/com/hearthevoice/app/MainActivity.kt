package com.hearthevoice.app

import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import java.util.Locale
import java.util.UUID

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ready by mutableStateOf(false)
    private var speaking by mutableStateOf(false)
    private var paused by mutableStateOf(false)
    private var chunks: List<String> = emptyList()
    private var chunkIndex = 0
    private var rate = 1.0f
    private var statusCallback: ((String) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        setContent { ReaderScreen() }
    }

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            tts?.setSpeechRate(rate)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    runOnUiThread { speaking = true }
                }
                override fun onDone(utteranceId: String?) {
                    runOnUiThread { chunkIndex++; speakNext() }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    runOnUiThread {
                        speaking = false
                        statusCallback?.invoke("Voice error. Check the installed TTS engine.")
                    }
                }
                override fun onError(utteranceId: String?, errorCode: Int) = onError(utteranceId)
            })
            statusCallback?.invoke("Voice ready")
        } else {
            statusCallback?.invoke("Text-to-speech is unavailable. Enable a TTS engine in Android settings.")
        }
    }

    private fun splitLongText(input: String): List<String> {
        var remaining = input.trim()
        val result = mutableListOf<String>()
        while (remaining.length > 2200) {
            var cut = remaining.lastIndexOfAny(charArrayOf('.', '?', '!', '\n', '।'), 2200)
            if (cut < 900) cut = remaining.lastIndexOf(' ', 2200)
            if (cut <= 0) cut = 2200
            result += remaining.substring(0, cut + 1).trim()
            remaining = remaining.substring(cut + 1).trim()
        }
        if (remaining.isNotEmpty()) result += remaining
        return result
    }

    private fun speakNext() {
        if (!ready || paused) return
        if (chunkIndex >= chunks.size) {
            speaking = false
            statusCallback?.invoke("Finished reading")
            return
        }
        val result = tts?.speak(chunks[chunkIndex], TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        if (result == TextToSpeech.ERROR) {
            speaking = false
            statusCallback?.invoke("Could not start voice playback.")
        }
    }

    private fun startReading(input: String, callback: (String) -> Unit) {
        statusCallback = callback
        if (!ready) { callback("Voice is initializing. Please try again."); return }
        chunks = splitLongText(input)
        chunkIndex = 0
        if (chunks.isEmpty()) { callback("Paste some text first."); return }
        paused = false
        speaking = true
        callback("Reading…")
        speakNext()
    }

    private fun pauseReading() {
        if (speaking) {
            tts?.stop()
            paused = true
            speaking = false
            statusCallback?.invoke("Paused. Resume will continue from the next section.")
        }
    }

    private fun resumeReading() {
        if (paused) {
            paused = false
            speakNext()
        }
    }

    private fun stopReading() {
        tts?.stop()
        chunks = emptyList()
        chunkIndex = 0
        paused = false
        speaking = false
        statusCallback?.invoke("Stopped")
    }

    private fun setSpeechRate(value: Float) {
        rate = value
        tts?.setSpeechRate(value)
    }

    @Composable
    private fun ReaderScreen() {
        var text by remember { mutableStateOf("") }
        var status by remember { mutableStateOf("Preparing voice…") }
        var speed by remember { mutableFloatStateOf(1.0f) }
        val clipboard = LocalClipboardManager.current
        statusCallback = { status = it }

        MaterialTheme(colorScheme = darkColorScheme()) {
            Surface(Modifier.fillMaxSize()) {
                Column(
                    Modifier.fillMaxSize().padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text("Hear The Voice", style = MaterialTheme.typography.headlineMedium)
                    Text("Paste your chat and listen to the exact text.")
                    OutlinedButton(
                        onClick = { text = clipboard.getText()?.text.orEmpty() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Paste copied text")
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        label = { Text("Text to read") },
                        placeholder = { Text("Paste or type here…") }
                    )
                    Text("Speed: ${"%.1f".format(speed)}×")
                    Slider(
                        value = speed,
                        onValueChange = { speed = it; setSpeechRate(it) },
                        valueRange = 0.7f..1.3f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { startReading(text) { status = it } },
                            modifier = Modifier.weight(1f),
                            enabled = ready && text.isNotBlank()
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                            Text("Play")
                        }
                        OutlinedButton(
                            onClick = { if (paused) resumeReading() else pauseReading() },
                            enabled = speaking || paused,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Pause, contentDescription = null)
                            Text(if (paused) "Resume" else "Pause")
                        }
                        OutlinedButton(onClick = { stopReading() }) {
                            Icon(Icons.Default.Stop, contentDescription = null)
                            Text("Stop")
                        }
                    }
                    Text(status, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Hinglish pronunciation depends on installed Hindi/English voices.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }
}
