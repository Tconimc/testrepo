package com.natsuki.chat

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

sealed interface ListenResult {
    data class Text(val text: String) : ListenResult
    data class Error(val code: Int) : ListenResult
}

/** Fala → texto com o SpeechRecognizer do Android (usar sempre na thread principal). */
class VoiceListener(private val ctx: Context) {
    private val main = Handler(Looper.getMainLooper())
    private var rec: SpeechRecognizer? = null

    fun available() = SpeechRecognizer.isRecognitionAvailable(ctx)

    suspend fun listen(lang: String, onPartial: (String) -> Unit): ListenResult =
        suspendCancellableCoroutine { cont ->
            val r = SpeechRecognizer.createSpeechRecognizer(ctx)
            rec = r
            fun finish(res: ListenResult) {
                if (cont.isActive) cont.resume(res)
                r.destroy()
                if (rec === r) rec = null
            }
            r.setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle?) {
                    val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    finish(if (t.isNullOrBlank()) ListenResult.Error(SpeechRecognizer.ERROR_NO_MATCH) else ListenResult.Text(t))
                }
                override fun onError(error: Int) = finish(ListenResult.Error(error))
                override fun onPartialResults(partial: Bundle?) {
                    partial?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.let(onPartial)
                }
                override fun onReadyForSpeech(params: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
            }
            r.startListening(intent)
            cont.invokeOnCancellation { main.post { r.cancel(); r.destroy(); if (rec === r) rec = null } }
        }

    fun cancel() {
        main.post { rec?.let { it.cancel(); it.destroy() }; rec = null }
    }
}

/** Texto → voz com o TextToSpeech do Android. */
class VoiceSpeaker(ctx: Context) {
    private val ready = CompletableDeferred<Boolean>()
    private val tts: TextToSpeech = TextToSpeech(ctx.applicationContext) { ready.complete(it == TextToSpeech.SUCCESS) }

    /** Remove o que não deve ser lido: ações *entre asteriscos*, emojis e markdown. */
    private fun clean(t: String) = t
        .replace(Regex("\\*[^*]*\\*"), " ")
        .replace(Regex("[\\p{So}\\p{Cs}\\uFE0F_#`]"), "")
        .replace(Regex("\\s+"), " ").trim()

    suspend fun speak(text: String, lang: String, pitch: Float, rate: Float) {
        val said = clean(text).take(1500)
        if (said.isBlank() || !ready.await()) return
        val locale = Locale.forLanguageTag(lang)
        val r = tts.setLanguage(locale)
        if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) tts.language = Locale.getDefault()
        tts.setPitch(pitch)
        tts.setSpeechRate(rate)
        suspendCancellableCoroutine { cont ->
            val id = UUID.randomUUID().toString()
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) { if (utteranceId == id && cont.isActive) cont.resume(Unit) }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) { if (utteranceId == id && cont.isActive) cont.resume(Unit) }
                override fun onError(utteranceId: String?, errorCode: Int) { onError(utteranceId) }
            })
            if (tts.speak(said, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.ERROR) cont.resume(Unit)
            cont.invokeOnCancellation { tts.stop() }
        }
    }

    fun stop() { tts.stop() }
    fun shutdown() { tts.stop(); tts.shutdown() }
}
