package com.natsuki.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val Pink = Color(0xFFE0508A)
val PinkLight = Color(0xFFFFF0F4)

class Palette(
    val bg: Color, val header: Color, val card: Color, val title: Color, val muted: Color, val text: Color,
    val sub: Color, val time: Color, val bubble: Color, val caption: Color, val call: List<Color>,
)

val LightPalette = Palette(
    PinkLight, Color(0xFFFFD1E0), Color.White, Color(0xFF5A1F38), Color(0xFF8A5A6E), Color(0xFF3A1A28),
    Color(0xFF7A3A55), Color(0xFF9A7A88), Color.White, Color(0xE6FFFFFF),
    listOf(Color(0xFFFFC2D8), Color(0xFFFFF0F4), Color(0xFFFFD6E4)),
)
val DarkPalette = Palette(
    Color(0xFF1B1218), Color(0xFF3A1F2D), Color(0xFF2A1B23), Color(0xFFFFD6E6), Color(0xFFC9A3B5), Color(0xFFF5E6EC),
    Color(0xFFE0B5C8), Color(0xFFB08A9A), Color(0xFF3A2631), Color(0xE62A1B23),
    listOf(Color(0xFF3A1F2D), Color(0xFF1B1218), Color(0xFF2A1520)),
)
val LocalPalette = androidx.compose.runtime.staticCompositionLocalOf { LightPalette }
private val P: Palette @Composable get() = LocalPalette.current
val Green = Color(0xFF2E9E5B)
val Red = Color(0xFFD93A3A)

// ============================ CHAT ============================

@Composable
fun ChatScreen(vm: ChatViewModel, onCall: () -> Unit, onSettings: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val msgs = vm.messages

    LaunchedEffect(msgs.size, vm.thinking) {
        val n = msgs.size + if (vm.thinking) 1 else 0
        if (n > 0) listState.animateScrollToItem(n - 1)
    }

    Column(Modifier.fillMaxSize().background(P.bg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        // Cabeçalho com avatar
        Row(
            Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(P.header, P.bg))).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NatsukiAvatar(
                vm.expression, vm.speaking,
                Modifier.size(64.dp).clip(CircleShape).background(P.card),
                viewport = Viewport.Head, animateIdle = false,
            )
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text("Natsuki", fontWeight = FontWeight.Bold, fontSize = 20.sp, color = P.title)
                Text(
                    if (vm.demoMode) "Modo demonstração (sem IA)" else "IA: ${vm.modelLabel}",
                    fontSize = 12.sp, color = if (vm.demoMode) Color(0xFFB26A00) else Green,
                )
            }
            IconButton(onClick = onCall) { Icon(Icons.Filled.Call, "Chamada de voz", tint = Green) }
            IconButton(onClick = { confirmClear = true }) { Icon(Icons.Filled.Delete, "Limpar histórico", tint = Pink) }
            IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Definições", tint = Pink) }
        }

        vm.notice?.let { NoticeBar(it) { vm.notice = null } }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (msgs.isEmpty() && !vm.thinking) {
                Text(
                    "Diz olá à Natsuki ou toca no telefone para falar por voz.",
                    Modifier.align(Alignment.Center).padding(32.dp), textAlign = TextAlign.Center, color = P.muted,
                )
            }
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(msgs, key = { it.id }) { Bubble(it) }
                if (vm.thinking) item { Text("Natsuki está a escrever…", color = P.muted, fontSize = 13.sp, modifier = Modifier.padding(start = 6.dp)) }
            }
        }

        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                modifier = Modifier.weight(1f), placeholder = { Text("Escreve uma mensagem…") },
                shape = RoundedCornerShape(24.dp), maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { vm.sendText(text); text = "" }),
            )
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = { vm.sendText(text); text = "" },
                enabled = text.isNotBlank() && !vm.thinking,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Pink),
            ) { Icon(Icons.AutoMirrored.Filled.Send, "Enviar", tint = Color.White) }
        }
    }

    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Apagar histórico?") },
        text = { Text("Todas as mensagens guardadas serão apagadas.") },
        confirmButton = { TextButton(onClick = { vm.clearHistory(); confirmClear = false }) { Text("Apagar") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancelar") } },
    )
}

@Composable
private fun NoticeBar(msg: String, onDismiss: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color(0xFFFFE3B3)).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(msg, Modifier.weight(1f).padding(vertical = 6.dp), fontSize = 12.sp, color = Color(0xFF5A3A00))
        IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, "Fechar", tint = Color(0xFF5A3A00)) }
    }
}

private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

@Composable
private fun Bubble(m: ChatMessage) {
    val mine = m.fromUser
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            color = if (mine) Pink else P.bubble,
            shape = RoundedCornerShape(18.dp, 18.dp, if (mine) 4.dp else 18.dp, if (mine) 18.dp else 4.dp),
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 300.dp),
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(m.text, color = if (mine) Color.White else P.text, fontSize = 16.sp)
                Text(
                    (if (m.viaVoice) "voz · " else "") + timeFmt.format(Date(m.time)),
                    fontSize = 10.sp, color = if (mine) Color(0xFFFFD6E6) else P.time,
                    modifier = Modifier.align(Alignment.End),
                )
            }
        }
    }
}

// ============================ CHAMADA ============================

@Composable
fun CallScreen(vm: ChatViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startCall() else vm.notice = "Preciso da permissão do microfone para te ouvir."
    }
    fun start() {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.startCall()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    BackHandler { vm.endCall(); onBack() }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(vm.inCall) { while (vm.inCall) { now = System.currentTimeMillis(); delay(500) } }

    val label = when {
        !vm.inCall -> "Toca em Ligar para falar com a Natsuki"
        vm.phase == CallPhase.LISTENING -> "A ouvir…"
        vm.phase == CallPhase.THINKING -> "A pensar…"
        vm.phase == CallPhase.SPEAKING -> "A falar…"
        else -> "A ligar…"
    }
    val caption = when {
        vm.phase == CallPhase.LISTENING && vm.partial.isNotBlank() -> "Tu: ${vm.partial}"
        else -> vm.messages.lastOrNull { !it.fromUser }?.text?.takeIf { vm.inCall }
    }
    val secs = if (vm.inCall) ((now - vm.callStartedAt) / 1000).coerceAtLeast(0) else 0

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(P.call))) {
        NatsukiAvatar(
            vm.expression, vm.speaking,
            Modifier.align(Alignment.BottomCenter).fillMaxHeight(0.8f),
        )
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.endCall(); onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = P.title) }
                Spacer(Modifier.weight(1f))
                if (vm.demoMode) Text("Modo demonstração", fontSize = 12.sp, color = Color(0xFFB26A00), modifier = Modifier.padding(end = 12.dp))
            }
            Text("Natsuki", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = P.title)
            Text(
                if (vm.inCall) "%02d:%02d · %s".format(secs / 60, secs % 60, label) else label,
                fontSize = 14.sp, color = P.sub, textAlign = TextAlign.Center,
            )
            vm.notice?.let { Spacer(Modifier.height(8.dp)); NoticeBar(it) { vm.notice = null } }
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!caption.isNullOrBlank()) {
                Card(colors = CardDefaults.cardColors(containerColor = P.caption), shape = RoundedCornerShape(16.dp)) {
                    Text(
                        caption, Modifier.padding(12.dp).heightIn(max = 140.dp).verticalScroll(rememberScrollState()),
                        fontSize = 16.sp, color = P.text, textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
            if (!vm.inCall) {
                FilledIconButton(
                    onClick = { start() }, modifier = Modifier.size(76.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Green),
                ) { Icon(Icons.Filled.Call, "Iniciar chamada", tint = Color.White, modifier = Modifier.size(34.dp)) }
            } else {
                FilledIconButton(
                    onClick = { vm.endCall() }, modifier = Modifier.size(76.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Red),
                ) { Icon(Icons.Filled.Call, "Terminar chamada", tint = Color.White, modifier = Modifier.size(34.dp).rotate(135f)) }
            }
        }
    }
}


// ============================ DEFINIÇÕES ============================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: ChatViewModel, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val s = vm.settings
    Column(Modifier.fillMaxSize().background(P.bg).statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = Pink) }
            Text("Definições", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = P.title)
        }
        Spacer(Modifier.height(8.dp))
        Card(colors = CardDefaults.cardColors(containerColor = P.card)) {
            Column(Modifier.padding(14.dp)) {
                Text("Aparência", fontWeight = FontWeight.Bold)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "Sistema", "light" to "Claro", "dark" to "Escuro").forEach { (code, name) ->
                        FilterChip(selected = s.theme == code, onClick = { vm.updateSettings(s.copy(theme = code)) }, label = { Text(name) })
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = P.card)) {
            Column(Modifier.padding(14.dp)) {
                Text("Inteligência artificial", fontWeight = FontWeight.Bold)
                Row(Modifier.padding(top = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Provider.entries.forEach { pr ->
                        FilterChip(selected = s.provider == pr, onClick = { vm.updateSettings(s.copy(provider = pr)) }, label = { Text(pr.label) })
                    }
                }
                val help = when (s.provider) {
                    Provider.FREE -> "Gratuito e sem chave (serviço Pollinations). Pode ser lento ou falhar às vezes; nesse caso a app usa o modo demonstração."
                    Provider.GEMINI -> "Chave gratuita em aistudio.google.com/apikey (Get API key). A camada grátis tem limites diários de pedidos. Modelos: gemini-3.5-flash-lite (rápido), gemini-3.5-flash…"
                    Provider.OPENROUTER -> "Cria uma conta gratuita em openrouter.ai, gera uma chave e usa um modelo que acabe em :free (ex.: meta-llama/llama-3.3-70b-instruct:free). Os modelos grátis mudam com o tempo; vê a lista em openrouter.ai/models?q=free."
                    Provider.ANTHROPIC -> "Chave da API Anthropic (console.anthropic.com). Pago, mas a melhor qualidade."
                    Provider.DEMO -> "Respostas locais por palavras-chave, sem internet."
                }
                Text(help, fontSize = 13.sp, color = P.muted, modifier = Modifier.padding(vertical = 6.dp))
                when (s.provider) {
                    Provider.FREE -> OutlinedTextField(
                        value = s.freeModel, onValueChange = { vm.updateSettings(s.copy(freeModel = it.trim())) },
                        label = { Text("Modelo (ex.: openai, mistral, llama)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    )
                    Provider.GEMINI -> {
                        OutlinedTextField(
                            value = s.geminiKey, onValueChange = { vm.updateSettings(s.copy(geminiKey = it.trim())) },
                            label = { Text("Chave Gemini (AIza…)") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = s.geminiModel, onValueChange = { vm.updateSettings(s.copy(geminiModel = it.trim())) },
                            label = { Text("Modelo") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Provider.OPENROUTER -> {
                        OutlinedTextField(
                            value = s.orKey, onValueChange = { vm.updateSettings(s.copy(orKey = it.trim())) },
                            label = { Text("Chave OpenRouter (sk-or-…)") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = s.orModel, onValueChange = { vm.updateSettings(s.copy(orModel = it.trim())) },
                            label = { Text("Modelo") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Provider.ANTHROPIC -> {
                        OutlinedTextField(
                            value = s.apiKey, onValueChange = { vm.updateSettings(s.copy(apiKey = it.trim())) },
                            label = { Text("Chave API Anthropic (sk-ant-…)") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = s.model, onValueChange = { vm.updateSettings(s.copy(model = it.trim())) },
                            label = { Text("Modelo") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Provider.DEMO -> {}
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Card(colors = CardDefaults.cardColors(containerColor = P.card)) {
            Column(Modifier.padding(14.dp)) {
                Text("Idioma da voz (ouvir e falar)", fontWeight = FontWeight.Bold)
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("pt-PT" to "PT", "pt-BR" to "BR", "en-US" to "EN").forEach { (code, name) ->
                        FilterChip(selected = s.language == code, onClick = { vm.updateSettings(s.copy(language = code)) }, label = { Text(name) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Tom da voz: %.2f".format(s.pitch))
                Slider(value = s.pitch, onValueChange = { vm.updateSettings(s.copy(pitch = it)) }, valueRange = 0.7f..1.8f)
                Text("Velocidade: %.2f".format(s.rate))
                Slider(value = s.rate, onValueChange = { vm.updateSettings(s.copy(rate = it)) }, valueRange = 0.6f..1.6f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ler em voz alta as respostas do chat", Modifier.weight(1f))
                    Switch(checked = s.speakInChat, onCheckedChange = { vm.updateSettings(s.copy(speakInChat = it)) })
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "A voz usa o sintetizador do Android (grátis, offline). O reconhecimento de fala usa o serviço de voz do telemóvel e normalmente precisa de internet.",
            fontSize = 12.sp, color = P.muted,
        )
    }
}
