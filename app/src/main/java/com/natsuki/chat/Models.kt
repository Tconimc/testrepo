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

data class AppSettings(
    val apiKey: String = "",
    val model: String = "claude-haiku-5-5",
    val language: String = "pt-PT",
    val pitch: Float = 1.25f,
    val rate: Float = 1.05f,
    val speakInChat: Boolean = false,
)

enum class CallPhase { IDLE, LISTENING, THINKING, SPEAKING }
