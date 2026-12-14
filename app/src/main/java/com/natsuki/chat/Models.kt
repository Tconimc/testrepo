package com.natsuki.chat

enum class Expression(val tag: String) {
    NEUTRAL("neutral"), HAPPY("happy"), ANGRY("angry"), EMBARRASSED("embarrassed"), SAD("sad");

    companion object {
        fun fromTag(t: String?): Expression =
            entries.firstOrNull { it.tag == t?.trim()?.lowercase() } ?: NEUTRAL
    }
}

data class ChatMessage(
    val id: Long,
    val fromUser: Boolean,
    val text: String,
    val expression: Expression = Expression.NEUTRAL,
    val viaVoice: Boolean = false,
    val time: Long = System.currentTimeMillis(),
)

enum class Provider(val label: String) {
    FREE("Grátis (sem chave)"), GEMINI("Gemini (grátis)"), OPENROUTER("OpenRouter (grátis)"), ANTHROPIC("Anthropic"), DEMO("Demonstração")
}

data class AppSettings(
    val provider: Provider = Provider.FREE,
    val theme: String = "system", // system | light | dark
    val freeModel: String = "openai",
    val geminiKey: String = "",
    val geminiModel: String = "gemini-3.5-flash-lite",
    val orKey: String = "",
    val orModel: String = "meta-llama/llama-3.3-70b-instruct:free",
    val apiKey: String = "",
    val model: String = "claude-haiku-5-5",
    val language: String = "pt-PT",
    val pitch: Float = 1.25f,
    val rate: Float = 1.05f,
    val speakInChat: Boolean = false,
)

enum class CallPhase { IDLE, LISTENING, THINKING, SPEAKING }
