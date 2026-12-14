package com.natsuki.chat

import android.app.Application
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val brain = Brain()
    private val listener = VoiceListener(app)
    private val speaker = VoiceSpeaker(app)

    var messages by mutableStateOf(store.loadHistory()); private set
    var settings by mutableStateOf(store.loadSettings()); private set
    var expression by mutableStateOf(Expression.NEUTRAL); private set
    var speaking by mutableStateOf(false); private set
    var phase by mutableStateOf(CallPhase.IDLE); private set
    var inCall by mutableStateOf(false); private set
    var partial by mutableStateOf(""); private set
    var thinking by mutableStateOf(false); private set
    var notice by mutableStateOf<String?>(null)
    var callStartedAt by mutableLongStateOf(0L); private set

    val demoMode get() = when (settings.provider) {
        Provider.DEMO -> true
        Provider.ANTHROPIC -> settings.apiKey.isBlank()
        Provider.OPENROUTER -> settings.orKey.isBlank()
        Provider.GEMINI -> settings.geminiKey.isBlank()
        Provider.FREE -> false
    }
    val modelLabel get() = when (settings.provider) {
        Provider.FREE -> "Grátis · ${settings.freeModel}"
        Provider.GEMINI -> settings.geminiModel
        Provider.OPENROUTER -> settings.orModel.substringAfterLast('/')
        else -> settings.model
    }

    private var callJob: Job? = null
    private var resetJob: Job? = null
    private var nextId = (messages.maxOfOrNull { it.id } ?: 0L) + 1

    fun updateSettings(s: AppSettings) {
        settings = s
        store.saveSettings(s)
    }

    fun clearHistory() {
        messages = emptyList()
        viewModelScope.launch(Dispatchers.IO) { store.saveHistory(emptyList()) }
    }

    private fun add(fromUser: Boolean, text: String, expr: Expression = Expression.NEUTRAL, voice: Boolean = false) {
        messages = (messages + ChatMessage(nextId++, fromUser, text, expr, voice)).takeLast(500)
        val snapshot = messages
        viewModelScope.launch(Dispatchers.IO) { store.saveHistory(snapshot) }
    }

    private suspend fun getReply(userText: String): Reply {
        if (demoMode) { delay(700); return brain.demo(userText) }
        val s = settings
        val hist = messages.takeLast(20)
        return try {
            withContext(Dispatchers.IO) { brain.ask(s, hist) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            notice = "Falha na IA (${e.message ?: e.javaClass.simpleName}). A usar o modo demonstração."
            brain.demo(userText)
        }
    }

    private fun showExpression(e: Expression) {
        expression = e
        resetJob?.cancel()
        if (e != Expression.NEUTRAL) resetJob = viewModelScope.launch {
            delay(6000)
            if (!speaking) expression = Expression.NEUTRAL
        }
    }

    private suspend fun say(text: String) {
        speaking = true
        try { speaker.speak(text, settings.language, settings.pitch, settings.rate) }
        finally { speaking = false }
    }

    // ---------------- Chat de texto ----------------
    fun sendText(text: String) {
        val t = text.trim()
        if (t.isEmpty() || thinking || inCall) return
        add(true, t)
        viewModelScope.launch {
            thinking = true
            val reply = try { getReply(t) } finally { thinking = false }
            add(false, reply.text, reply.expression)
            showExpression(reply.expression)
            if (settings.speakInChat) say(reply.text)
        }
    }

    // ---------------- Chamada de voz ----------------
    fun startCall() {
        if (inCall) return
        notice = null
        inCall = true
        callStartedAt = System.currentTimeMillis()
        callJob = viewModelScope.launch {
            try { runCall() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { notice = "Erro na chamada: ${e.message}" }
            finally { phase = CallPhase.IDLE; speaking = false; partial = ""; inCall = false }
        }
    }

    fun endCall() {
        callJob?.cancel()
        speaker.stop()
        listener.cancel()
        inCall = false
        phase = CallPhase.IDLE
        speaking = false
        partial = ""
    }

    private suspend fun runCall() {
        if (!listener.available()) {
            notice = "Este telemóvel não tem reconhecimento de voz (instala/ativa o serviço de voz da Google)."
            return
        }
        val g = brain.greeting(settings.language)
        add(false, g.text, g.expression, voice = true)
        showExpression(g.expression)
        phase = CallPhase.SPEAKING
        say(g.text)

        var fails = 0
        while (currentCoroutineContext().isActive) {
            phase = CallPhase.LISTENING
            partial = ""
            when (val r = listener.listen(settings.language) { partial = it }) {
                is ListenResult.Text -> {
                    fails = 0
                    partial = ""
                    add(true, r.text.trim(), voice = true)
                    phase = CallPhase.THINKING
                    val reply = getReply(r.text)
                    add(false, reply.text, reply.expression, voice = true)
                    showExpression(reply.expression)
                    phase = CallPhase.SPEAKING
                    say(reply.text)
                }
                is ListenResult.Error -> {
                    when (r.code) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                            notice = "Sem permissão do microfone."; return
                        }
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                            if (++fails >= 6) { notice = "Chamada terminada por inatividade."; return }
                            delay(250)
                        }
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> delay(700)
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER -> {
                            notice = "Reconhecimento de voz sem ligação à internet."
                            if (++fails >= 3) return
                            delay(900)
                        }
                        else -> {
                            if (++fails >= 5) { notice = "Reconhecimento de voz indisponível (erro ${r.code})."; return }
                            delay(500)
                        }
                    }
                }
            }
        }
    }

    override fun onCleared() {
        callJob?.cancel()
        listener.cancel()
        speaker.shutdown()
    }
}
