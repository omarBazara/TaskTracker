package com.dutylog.app.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.dutylog.app.data.DutyDatabase
import com.dutylog.app.data.DutyEntry
import com.dutylog.app.widget.updateDutyWidgets
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class VoiceNoteActivity : ComponentActivity() {
    private var speechRecognizer: SpeechRecognizer? = null
    private var onResultCallback: ((String, String?) -> Unit)? = null
    private var onErrorCallback: (() -> Unit)? = null
    private var onPartialCallback: (() -> Unit)? = null
    private val handler = Handler(Looper.getMainLooper())
    private var captureStartedAt = 0L
    private var partialTextDuringFirstFiveSeconds = ""
    private var firstFiveSecondsText: String? = null

    private val finishFallbackWindow = Runnable {
        firstFiveSecondsText = partialTextDuringFirstFiveSeconds
    }

    private val micPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startListening() else onErrorCallback?.invoke()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            var transcript by remember { mutableStateOf("") }
            var parsed by remember { mutableStateOf<ParsedTranscript?>(null) }
            var isListening by remember { mutableStateOf(true) }
            var isEditing by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf<String?>(null) }

            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            if (isListening) "جارٍ الاستماع... تحدّث بالعربية"
                            else "تسجيل ملاحظة الدوام"
                        )
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                        val result = parsed
                        if (result != null) {
                            if (isEditing) {
                                EditFields(
                                    parsed = result,
                                    onSave = { site, completed, open ->
                                        lifecycleScope.launch {
                                            saveEntry(site, completed, open, transcript)
                                            isEditing = false
                                            finish()
                                        }
                                    }
                                )
                                TextButton(onClick = { isEditing = false }) {
                                    Text("إلغاء التعديل")
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("تم الحفظ تلقائياً")
                                    Text("الموقع: ${result.siteName}")
                                    Text("المنجز: ${result.completedTasks}")
                                    Text("المفتوح: ${result.openTasks}")
                                    TextButton(onClick = { isEditing = true }) {
                                        Text("تعديل")
                                    }
                                    TextButton(onClick = {
                                        lifecycleScope.launch {
                                            val dao = DutyDatabase.getInstance(this@VoiceNoteActivity).dutyDao()
                                            dao.getByDate(today())?.let { dao.delete(it.id) }
                                            updateDutyWidgets(this@VoiceNoteActivity)
                                            finish()
                                        }
                                    }) {
                                        Text("حذف")
                                    }
                                }
                            }
                        } else if (!isListening) {
                            Button(onClick = {
                                error = null
                                isListening = true
                                ensurePermissionAndListen()
                            }) {
                                Text("بدء التسجيل")
                            }
                        }

                        LaunchedEffect(Unit) {
                            setupRecognizer(
                                onResult = { text, fallback ->
                                    transcript = text
                                    val result = TranscriptParser.parse(text, fallback)
                                    lifecycleScope.launch {
                                        saveEntry(
                                            result.siteName,
                                            result.completedTasks,
                                            result.openTasks,
                                            text
                                        )
                                        parsed = result
                                        isListening = false
                                    }
                                },
                                onError = {
                                    isListening = false
                                    error = "تعذر تحويل الصوت إلى نص. تحقق من صلاحية الميكروفون وخدمة التعرف على الكلام ثم أعد المحاولة."
                                },
                                onPartial = { isListening = true }
                            )
                            recordCheckOutTimeNow()
                            ensurePermissionAndListen()
                        }
                    }
                }
            }
        }
    }

    private suspend fun recordCheckOutTimeNow() {
        val dao = DutyDatabase.getInstance(this).dutyDao()
        val date = today()
        val now = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
        val existing = dao.getByDate(date)
        if (existing == null) {
            dao.upsert(DutyEntry(date = date, checkOutTime = now))
        } else {
            dao.update(existing.copy(checkOutTime = now))
        }
        updateDutyWidgets(this)
    }

    private suspend fun saveEntry(site: String, completed: String, open: String, raw: String) {
        val dao = DutyDatabase.getInstance(this).dutyDao()
        val date = today()
        val existing = dao.getByDate(date) ?: DutyEntry(date = date)
        dao.upsert(
            existing.copy(
                siteName = site,
                completedTasks = completed,
                openTasks = open,
                rawTranscript = raw
            )
        )
        updateDutyWidgets(this)
    }

    private fun today(): String = LocalDate.now().format(DateTimeFormatter.ISO_DATE)

    private fun ensurePermissionAndListen() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            == PackageManager.PERMISSION_GRANTED
        ) {
            startListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun setupRecognizer(
        onResult: (String, String?) -> Unit,
        onError: () -> Unit,
        onPartial: () -> Unit
    ) {
        onResultCallback = onResult
        onErrorCallback = onError
        onPartialCallback = onPartial
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            onError()
            return
        }
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle) {
                    handler.removeCallbacks(finishFallbackWindow)
                    val matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    onResultCallback?.invoke(
                        matches?.firstOrNull().orEmpty(),
                        firstFiveSecondsText
                            ?: partialTextDuringFirstFiveSeconds.takeIf { it.isNotBlank() }
                    )
                }

                override fun onError(error: Int) {
                    handler.removeCallbacks(finishFallbackWindow)
                    onErrorCallback?.invoke()
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (SystemClock.elapsedRealtime() - captureStartedAt <= FIVE_SECONDS_MS) {
                        partialTextDuringFirstFiveSeconds = text
                    }
                    onPartialCallback?.invoke()
                }

                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
    }

    private fun startListening() {
        val recognizer = speechRecognizer ?: run {
            onErrorCallback?.invoke()
            return
        }
        partialTextDuringFirstFiveSeconds = ""
        firstFiveSecondsText = null
        captureStartedAt = SystemClock.elapsedRealtime()
        handler.removeCallbacks(finishFallbackWindow)
        handler.postDelayed(finishFallbackWindow, FIVE_SECONDS_MS)
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.startListening(intent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(finishFallbackWindow)
        speechRecognizer?.destroy()
        super.onDestroy()
    }

    private companion object {
        const val FIVE_SECONDS_MS = 5_000L
    }
}

@Composable
private fun EditFields(
    parsed: ParsedTranscript,
    onSave: (String, String, String) -> Unit
) {
    var site by remember(parsed) { mutableStateOf(parsed.siteName) }
    var completed by remember(parsed) { mutableStateOf(parsed.completedTasks) }
    var open by remember(parsed) { mutableStateOf(parsed.openTasks) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = site, onValueChange = { site = it }, label = { Text("الموقع") })
        OutlinedTextField(value = completed, onValueChange = { completed = it }, label = { Text("المنجز") })
        OutlinedTextField(value = open, onValueChange = { open = it }, label = { Text("المفتوح") })
        Button(onClick = { onSave(site, completed, open) }) { Text("حفظ") }
    }
}
