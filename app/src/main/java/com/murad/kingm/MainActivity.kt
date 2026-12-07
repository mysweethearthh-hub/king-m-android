package com.murad.kingm

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    companion object {
        private const val PREFS = "kingm_prefs"
        private const val KEY_GROQ = "groq_api_key"
        private const val KEY_VOICE = "voice_on"
        private const val REQ_MIC = 1001
        private const val GROQ_URL = "https://api.groq.com/openai/v1/chat/completions"
        private const val GROQ_MODEL = "gpt-oss-120b"
        private const val SYSTEM_PROMPT =
            "You are KING M, a practical personal AI assistant. " +
                "Reply in Roman Urdu first (user likhe Roman Urdu/Hindi/English jis me bhi, " +
                "jawab usi zabaan me do, Roman Urdu ko tarjeeh do). " +
                "Seedha aur mukhtasar jawab do — lambi tafseel nahi, sirf kaam ki baat. " +
                "Agar sawal ka jawab nahi pata to saaf keh do ke nahi pata, andaza nahi lagana."
    }

    private data class ChatMsg(val text: String, val isUser: Boolean)

    private lateinit var lvChat: ListView
    private lateinit var etMessage: EditText
    private lateinit var cbVoice: CheckBox
    private lateinit var tvMicNote: TextView
    private lateinit var btnMic: Button
    private lateinit var tvStatus: TextView
    private lateinit var vStatusDot: View
    private val messages = ArrayList<ChatMsg>()
    private lateinit var adapter: ChatAdapter

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null
    private var voiceOn = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        voiceOn = prefs.getBoolean(KEY_VOICE, true)

        lvChat = findViewById(R.id.lvChat)
        etMessage = findViewById(R.id.etMessage)
        cbVoice = findViewById(R.id.cbVoice)
        tvMicNote = findViewById(R.id.tvMicNote)
        btnMic = findViewById(R.id.btnMic)
        tvStatus = findViewById(R.id.tvStatus)
        vStatusDot = findViewById(R.id.vStatusDot)
        val btnSend = findViewById<Button>(R.id.btnSend)
        val btnSettings = findViewById<Button>(R.id.btnSettings)
        val btnNewChat = findViewById<Button>(R.id.btnNewChat)

        adapter = ChatAdapter()
        lvChat.adapter = adapter

        addMessage(getString(R.string.greeting), false)

        btnSend.setOnClickListener { sendTyped() }
        btnMic.setOnClickListener { startListening() }
        btnSettings.setOnClickListener { showSettingsDialog() }
        btnNewChat.setOnClickListener {
            messages.clear()
            adapter.notifyDataSetChanged()
            addMessage(getString(R.string.greeting), false)
        }
        cbVoice.isChecked = voiceOn
        cbVoice.setOnCheckedChangeListener { _, checked ->
            voiceOn = checked
            getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_VOICE, voiceOn).apply()
            if (!voiceOn) tts?.stop()
        }
        updateStatus()

        initTts()
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }

    // ---------- Chat UI ----------

    private fun addMessage(text: String, isUser: Boolean) {
        messages.add(ChatMsg(text, isUser))
        adapter.notifyDataSetChanged()
        lvChat.setSelection(messages.size - 1)
    }

    private inner class ChatAdapter : BaseAdapter() {
        override fun getCount(): Int = messages.size
        override fun getItem(position: Int): Any = messages[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val view = convertView ?: LayoutInflater.from(this@MainActivity)
                .inflate(R.layout.item_chat, parent, false)
            val msg = messages[position]
            val bubble = view.findViewById<LinearLayout>(R.id.bubble)
            val tvWho = view.findViewById<TextView>(R.id.tvWho)
            val tv = view.findViewById<TextView>(R.id.tvMsg)
            if (msg.isUser) {
                tvWho.text = getString(R.string.you)
                tvWho.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.gold))
                tvWho.gravity = Gravity.END
                tv.text = msg.text
                tv.gravity = Gravity.END
                tv.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_main))
                bubble.setBackgroundResource(R.drawable.bubble_user)
                bubble.layoutParams = (bubble.layoutParams as LinearLayout.LayoutParams).apply {
                    gravity = Gravity.END
                }
            } else {
                tvWho.text = getString(R.string.kingm)
                tvWho.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.cyan))
                tvWho.gravity = Gravity.START
                tv.text = msg.text
                tv.gravity = Gravity.START
                tv.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.text_main))
                bubble.setBackgroundResource(R.drawable.bubble_jarvis)
                bubble.layoutParams = (bubble.layoutParams as LinearLayout.LayoutParams).apply {
                    gravity = Gravity.START
                }
            }
            return view
        }
    }

    // ---------- Send / commands ----------

    private fun sendTyped() {
        val text = etMessage.text.toString().trim()
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.empty_message, Toast.LENGTH_SHORT).show()
            return
        }
        etMessage.text.clear()
        handleUserText(text)
    }

    private fun handleUserText(text: String) {
        addMessage(text, true)
        if (handleOfflineCommand(text)) return
        val key = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_GROQ, null)?.trim().orEmpty()
        if (key.isEmpty()) {
            addMessage(getString(R.string.need_key), false)
            showSettingsDialog()
            return
        }
        addMessage(getString(R.string.thinking), false)
        askGroq(text, key)
    }

    /** Offline commands — bina API key ke bhi chalte hain. True = command tha. */
    private fun handleOfflineCommand(text: String): Boolean {
        val lower = text.lowercase(Locale.US)

        // Time / date
        if (lower.contains("kitne baje") || lower.contains("time kya") ||
            lower.contains("waqt kya") || lower == "time"
        ) {
            val time = SimpleDateFormat("h:mm a", Locale.US).format(Date())
            val reply = "Abhi $time baj rahe hain."
            addMessage(reply, false)
            speak(reply)
            return true
        }
        if (lower.contains("tareekh") || lower.contains("aaj konsi") ||
            lower.contains("date kya") || lower == "date"
        ) {
            val date = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.US).format(Date())
            val reply = "Aaj $date hai."
            addMessage(reply, false)
            speak(reply)
            return true
        }

        // YouTube kholo
        if (lower.contains("youtube")) {
            val query = extractAfter(lower, listOf("youtube par ", "youtube pe ", "youtube search "))
            val uri = if (query != null) {
                "https://www.youtube.com/results?search_query=" +
                    URLEncoder.encode(query, "UTF-8")
            } else {
                "https://www.youtube.com"
            }
            openLink(uri)
            return true
        }

        // Alarm / timer
        if (lower.contains("timer") || lower.contains("alarm")) {
            setTimerOrAlarm(lower)
            return true
        }
        return false
    }

    private fun extractAfter(text: String, markers: List<String>): String? {
        for (m in markers) {
            val i = text.indexOf(m)
            if (i >= 0) {
                val rest = text.substring(i + m.length).trim()
                if (rest.isNotEmpty()) return rest
            }
        }
        return null
    }

    private fun openLink(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            val reply = getString(R.string.opened_youtube)
            addMessage(reply, false)
            speak(reply)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }

    private fun setTimerOrAlarm(lower: String) {
        try {
            val minutes = Regex("(\\d+)\\s*(minute|min|mint)").find(lower)
                ?.groupValues?.getOrNull(1)?.toIntOrNull()
            val intent = if (lower.contains("timer") && minutes != null) {
                Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_MESSAGE, "KING M timer")
                    putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                }
            } else {
                Intent(AlarmClock.ACTION_SET_ALARM)
            }
            startActivity(intent)
            val reply = getString(R.string.alarm_set)
            addMessage(reply, false)
            speak(reply)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_app, Toast.LENGTH_SHORT).show()
        }
    }

    // ---------- Groq ----------

    private fun askGroq(userText: String, key: String) {
        val thinkingText = getString(R.string.thinking)
        Thread {
            var reply: String? = null
            var error = false
            try {
                val history = JSONArray()
                history.put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                // Aakhri turns context ke tor par (user + assistant dono).
                val recent = messages.filter { it.text != thinkingText }.takeLast(7)
                for (m in recent) {
                    history.put(
                        JSONObject()
                            .put("role", if (m.isUser) "user" else "assistant")
                            .put("content", m.text)
                    )
                }
                val body = JSONObject()
                    .put("model", GROQ_MODEL)
                    .put("messages", history)
                    .put("temperature", 0.7)
                    .put("max_tokens", 800)

                val conn = URL(GROQ_URL).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Authorization", "Bearer $key")
                conn.setRequestProperty("Content-Type", "application/json")
                conn.connectTimeout = 20000
                conn.readTimeout = 60000
                conn.doOutput = true
                OutputStreamWriter(conn.outputStream, "UTF-8").use { it.write(body.toString()) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val text = BufferedReader(InputStreamReader(stream, "UTF-8")).use { it.readText() }
                conn.disconnect()
                if (code in 200..299) {
                    reply = JSONObject(text)
                        .getJSONArray("choices")
                        .getJSONObject(0)
                        .getJSONObject("message")
                        .getString("content").trim()
                    if (reply.isNullOrEmpty()) error = true
                } else {
                    error = true
                }
            } catch (e: Exception) {
                error = true
            }
            runOnUiThread {
                // "Soch raha hoon…" wala message hatao.
                val idx = messages.indexOfLast { it.text == thinkingText && !it.isUser }
                if (idx >= 0) {
                    messages.removeAt(idx)
                    adapter.notifyDataSetChanged()
                }
                if (error || reply.isNullOrEmpty()) {
                    addMessage(getString(R.string.network_error), false)
                } else {
                    addMessage(reply!!, false)
                    speak(reply!!)
                }
            }
        }.start()
    }

    // ---------- Voice input (SpeechRecognizer) ----------

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, R.string.mic_not_available, Toast.LENGTH_SHORT).show()
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), REQ_MIC)
            return
        }
        listenNow()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_MIC) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                listenNow()
            } else {
                Toast.makeText(this, R.string.mic_permission, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun listenNow() {
        speechRecognizer?.destroy()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer = recognizer
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ur-PK")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        Toast.makeText(this, R.string.listening, Toast.LENGTH_SHORT).show()
        tvMicNote.text = getString(R.string.mic_listening)
        btnMic.setBackgroundResource(R.drawable.mic_button_listening)
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                btnMic.setBackgroundResource(R.drawable.mic_button)
            }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onError(error: Int) {
                btnMic.setBackgroundResource(R.drawable.mic_button)
                tvMicNote.text = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        getString(R.string.mic_no_speech)
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        getString(R.string.mic_not_allowed)
                    else -> getString(R.string.voice_error)
                }
            }

            override fun onResults(results: Bundle?) {
                val heard = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()?.trim().orEmpty()
                if (heard.isNotEmpty()) {
                    tvMicNote.text = getString(R.string.mic_heard) + heard
                    etMessage.setText(heard)
                    handleUserText(heard)
                } else {
                    tvMicNote.text = getString(R.string.mic_no_speech)
                }
            }
        })
        recognizer.startListening(intent)
    }

    // ---------- Voice output (TextToSpeech) ----------

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val ttsObj = tts ?: return@TextToSpeech
                val urdu = Locale("ur", "PK")
                val result = ttsObj.setLanguage(urdu)
                if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    ttsObj.language = Locale.ENGLISH
                }
            }
        }
    }

    private fun speak(text: String) {
        if (!voiceOn) return
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "kingm-tts")
    }

    /** Header status: key lagi ho to Online (green), warna Key nahi lagi (grey). */
    private fun updateStatus() {
        val hasKey = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_GROQ, null)?.trim().isNullOrEmpty().not()
        if (hasKey) {
            vStatusDot.setBackgroundResource(R.drawable.status_dot_on)
            tvStatus.text = getString(R.string.status_online)
        } else {
            vStatusDot.setBackgroundResource(R.drawable.status_dot_off)
            tvStatus.text = getString(R.string.status_no_key)
        }
    }

    // ---------- Settings (Groq key) ----------

    private fun showSettingsDialog() {
        val prefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hasKey = prefs.getString(KEY_GROQ, null)?.trim().isNullOrEmpty().not()
        val input = EditText(this).apply {
            hint = getString(R.string.key_hint)
            setText("")
        }
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.key_title))
            .setMessage(
                if (hasKey) "Key lagi hui hai (save karne par badal jayegi)."
                else "Key nahi lagi — console.groq.com se muft key banao."
            )
            .setView(input)
            .setPositiveButton(getString(R.string.save)) { _, _ ->
                val key = input.text.toString().trim()
                if (key.isNotEmpty()) {
                    prefs.edit().putString(KEY_GROQ, key).apply()
                    Toast.makeText(this, R.string.key_saved, Toast.LENGTH_SHORT).show()
                    updateStatus()
                }
            }
            .setNeutralButton(getString(R.string.clear_key)) { _, _ ->
                prefs.edit().remove(KEY_GROQ).apply()
                Toast.makeText(this, R.string.key_cleared, Toast.LENGTH_SHORT).show()
                updateStatus()
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }
}
