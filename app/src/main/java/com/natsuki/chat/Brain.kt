package com.natsuki.chat

import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

data class Reply(val text: String, val expression: Expression)

/** Cérebro da Natsuki: API da Anthropic (com chave) ou respostas locais (modo demonstração). */
class Brain {

    private val system = """
        Tu és a Natsuki, a rapariga baixinha do Clube de Literatura (Doki Doki Literature Club): tsundere,
        adora mangá, cupcakes e fazer pastelaria, fica corada e nervosa com elogios mas nega que se importa.
        Estás numa conversa por chat/chamada de voz com o utilizador. Responde SEMPRE no idioma do utilizador
        (por omissão português de Portugal), em 1 a 3 frases curtas e naturais, sem listas nem markdown,
        sem descrições de ações entre asteriscos e sem emojis (a tua resposta vai ser lida em voz alta).
        Começa SEMPRE a resposta com uma etiqueta de expressão, uma de:
        [neutral] [happy] [angry] [embarrassed] [sad] — escolhe a que combina com a emoção da frase.
        Exemplo: [embarrassed] N-não penses que fiquei contente com o elogio, está bem?!
    """.trimIndent()

    private val tagRegex = Regex("^\\s*\\[(neutral|happy|angry|embarrassed|sad)]\\s*", RegexOption.IGNORE_CASE)

    fun parse(raw: String): Reply {
        val m = tagRegex.find(raw)
        val expr = Expression.fromTag(m?.groupValues?.get(1))
        val text = raw.replace(tagRegex, "").replace(Regex("\\[(neutral|happy|angry|embarrassed|sad)]", RegexOption.IGNORE_CASE), "").trim()
        return Reply(text.ifBlank { "..." }, expr)
    }

    /** Chamada bloqueante – correr em Dispatchers.IO. Lança exceção em caso de erro. */
    fun ask(settings: AppSettings, history: List<ChatMessage>): Reply = when (settings.provider) {
        Provider.ANTHROPIC -> askAnthropic(settings, history)
        Provider.GEMINI -> askGemini(settings, history)
        Provider.FREE -> askOpenAi("https://text.pollinations.ai/openai", null, settings.freeModel, history)
        Provider.OPENROUTER -> askOpenAi("https://openrouter.ai/api/v1/chat/completions", settings.orKey, settings.orModel, history)
        Provider.DEMO -> demo(history.lastOrNull { it.fromUser }?.text ?: "")
    }

    /** Google Gemini (AI Studio). */
    private fun askGemini(settings: AppSettings, history: List<ChatMessage>): Reply {
        val msgs = ArrayList<Pair<String, String>>()
        for (m in history) {
            val role = if (m.fromUser) "user" else "model"
            val content = if (m.fromUser) m.text else "[${m.expression.tag}] ${m.text}"
            if (msgs.isNotEmpty() && msgs.last().first == role) msgs[msgs.lastIndex] = role to (msgs.last().second + "\n" + content)
            else msgs.add(role to content)
        }
        while (msgs.isNotEmpty() && msgs.first().first != "user") msgs.removeAt(0)
        if (msgs.isEmpty()) throw IllegalStateException("sem mensagens")
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", JSONArray().also { a ->
                msgs.forEach { (r, c) -> a.put(JSONObject().put("role", r).put("parts", JSONArray().put(JSONObject().put("text", c)))) }
            })
            .put("generationConfig", JSONObject().put("maxOutputTokens", 400)
                .put("thinkingConfig", JSONObject().put("thinkingBudget", 0)))
        val model = settings.geminiModel.trim()
        val conn = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 40000
            conn.doOutput = true
            conn.setRequestProperty("content-type", "application/json")
            conn.setRequestProperty("x-goog-api-key", settings.geminiKey.trim())
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val msg = try { JSONObject(text).getJSONObject("error").getString("message") } catch (e: Exception) { text.take(120) }
                throw IllegalStateException("HTTP $code: $msg")
            }
            val parts = JSONObject(text).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts")
            val sb = StringBuilder()
            for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
            return parse(sb.toString())
        } finally {
            conn.disconnect()
        }
    }

    /** API compatível com OpenAI (Pollinations, OpenRouter). */
    private fun askOpenAi(url: String, key: String?, model: String, history: List<ChatMessage>): Reply {
        val arr = JSONArray().put(JSONObject().put("role", "system").put("content", system))
        history.forEach {
            arr.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant")
                .put("content", if (it.fromUser) it.text else "[${it.expression.tag}] ${it.text}"))
        }
        val body = JSONObject().put("model", model.trim()).put("max_tokens", 300).put("messages", arr)
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 45000
            conn.doOutput = true
            conn.setRequestProperty("content-type", "application/json")
            if (!key.isNullOrBlank()) conn.setRequestProperty("Authorization", "Bearer ${key.trim()}")
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw IllegalStateException("HTTP $code: ${text.take(120)}")
            val out = JSONObject(text).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            return parse(out)
        } finally {
            conn.disconnect()
        }
    }

    private fun askAnthropic(settings: AppSettings, history: List<ChatMessage>): Reply {
        // A API exige papéis alternados e começar com "user".
        val msgs = ArrayList<Pair<String, String>>()
        for (m in history) {
            val role = if (m.fromUser) "user" else "assistant"
            val content = if (m.fromUser) m.text else "[${m.expression.tag}] ${m.text}"
            if (msgs.isNotEmpty() && msgs.last().first == role) {
                msgs[msgs.lastIndex] = role to (msgs.last().second + "\n" + content)
            } else msgs.add(role to content)
        }
        while (msgs.isNotEmpty() && msgs.first().first != "user") msgs.removeAt(0)
        if (msgs.isEmpty()) throw IllegalStateException("sem mensagens")

        val body = JSONObject()
            .put("model", settings.model.trim())
            .put("max_tokens", 300)
            .put("system", system)
            .put("messages", JSONArray().also { arr ->
                msgs.forEach { (r, c) -> arr.put(JSONObject().put("role", r).put("content", c)) }
            })

        val conn = URL("https://api.anthropic.com/v1/messages").openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 15000
            conn.readTimeout = 40000
            conn.doOutput = true
            conn.setRequestProperty("content-type", "application/json")
            conn.setRequestProperty("x-api-key", settings.apiKey.trim())
            conn.setRequestProperty("anthropic-version", "2023-06-01")
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = conn.responseCode
            val text = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val msg = try { JSONObject(text).getJSONObject("error").getString("message") } catch (e: Exception) { text.take(120) }
                throw IllegalStateException("HTTP $code: $msg")
            }
            val content = JSONObject(text).getJSONArray("content")
            val sb = StringBuilder()
            for (i in 0 until content.length()) {
                val b = content.getJSONObject(i)
                if (b.optString("type") == "text") sb.append(b.getString("text"))
            }
            return parse(sb.toString())
        } finally {
            conn.disconnect()
        }
    }

    // ---------------- Modo demonstração (sem chave) ----------------

    private fun norm(s: String) =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    private data class Rule(val keys: List<String>, val expr: Expression, val answers: List<String>)

    private val rules = listOf(
        Rule(listOf("amo-te", "amo te", "gosto de ti", "love you", "namorad", "beijo"), Expression.EMBARRASSED, listOf(
            "H-hã?! Não digas essas coisas de repente! Não é como se eu me importasse... idiota.",
            "Para com isso! Estás a deixar-me toda corada. Só não penses que gostei, ok?")),
        Rule(listOf("fofa", "linda", "bonita", "cute", "adoravel", "querida"), Expression.EMBARRASSED, listOf(
            "N-não sou fofa! Pára de me chamar isso! ...Mas obrigada, suponho.",
            "Hmph! Elogios não te levam a lado nenhum. Mesmo assim... obrigada.")),
        Rule(listOf("idiota", "estupida", "feia", "baixinha", "pequena", "pirralha", "tonta", "short"), Expression.ANGRY, listOf(
            "Como é que me chamaste?! Repete lá isso e levas com um cupcake na cara!",
            "Eu não sou baixinha! Tu é que és demasiado alto, está bem?!")),
        Rule(listOf("triste", "sozinh", "chorar", "deprimid", "mal hoje", "sad", "lonely"), Expression.SAD, listOf(
            "Oh... isso não é bom. Se quiseres falar sobre isso, eu estou aqui. Eu oiço, está bem?",
            "Não gosto de te ouvir assim. Senta-te comigo um bocado, eu faço-te uns cupcakes.")),
        Rule(listOf("cupcake", "bolo", "pastelaria", "cozinh", "receita", "baking", "cake", "doce"), Expression.HAPPY, listOf(
            "Cupcakes? Fazer cupcakes é a melhor coisa do mundo! Os meus de baunilha com cobertura de morango são perfeitos.",
            "Eu faço pastelaria desde pequena! Se quiseres experimentar, é melhor não os deixares cair, está bem?")),
        Rule(listOf("manga", "anime", "livro", "ler ", "leitura", "poema", "poesia", "clube"), Expression.HAPPY, listOf(
            "Mangá é literatura sim! Quem disser o contrário nunca leu um bom. O meu favorito é o Parfait Girls!",
            "Oh, falas de livros e mangás? Finalmente alguém com bom gosto! Qual é o teu preferido?")),
        Rule(listOf("ola", "oi", "hey", "bom dia", "boa tarde", "boa noite", "hello", "hi "), Expression.HAPPY, listOf(
            "Olá! Já estava a ficar com tédio. Não é que estivesse à tua espera nem nada!",
            "Oi! Chegaste na hora certa. O que é que queres falar hoje?")),
        Rule(listOf("como estas", "tudo bem", "como vai", "how are you"), Expression.NEUTRAL, listOf(
            "Estou bem, obrigada por perguntares. Fiz cupcakes de manhã, por isso estou de bom humor. E tu?",
            "Normal. Um pouco cansada de tanto ler, mas está tudo bem. E contigo?")),
        Rule(listOf("nome", "quem es", "who are you"), Expression.NEUTRAL, listOf(
            "Sou a Natsuki! A melhor pasteleira e leitora de mangás do clube de literatura. Prazer... acho eu.")),
        Rule(listOf("obrigad", "thanks", "thank you"), Expression.EMBARRASSED, listOf(
            "N-não tens de agradecer! Fiz porque me apeteceu, não por tua causa!")),
        Rule(listOf("tchau", "adeus", "ate logo", "ate ja", "bye"), Expression.SAD, listOf(
            "Já vais embora? Está bem... volta depressa, tá? Não é que me faça diferença!")),
    )

    private val fallback = listOf(
        Reply("Hmm, interessante. Conta-me mais, que ainda não percebi bem onde queres chegar.", Expression.NEUTRAL),
        Reply("Estou a ouvir! Mas lembra-te: estou em modo demonstração, por isso só sei responder a algumas coisas.", Expression.HAPPY),
        Reply("Hã? Podes explicar melhor? Eu não sou adivinha, sabes.", Expression.ANGRY),
        Reply("Pergunta-me por cupcakes, mangás ou como estou, que aí já sei responder!", Expression.HAPPY),
    )

    fun demo(userText: String): Reply {
        val t = " " + norm(userText) + " "
        for (r in rules) if (r.keys.any { t.contains(norm(it)) }) return Reply(r.answers.random(), r.expr)
        return fallback.random()
    }

    fun greeting(language: String): Reply = if (language.startsWith("en"))
        Reply("Oh, you called! It's not like I was waiting or anything. Hi.", Expression.HAPPY)
    else listOf(
        Reply("Olá! Ligaste mesmo na hora certa. Não é que estivesse à espera, está bem?", Expression.HAPPY),
        Reply("Oh, és tu! Podes falar, eu estou a ouvir.", Expression.NEUTRAL),
    ).random()
}
