package com.chesslab

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class ChatLine(val author: String, val text: String)

private object ChatSafety {
    private val blockedPatterns = listOf(
        Regex("(?i)\\b(sex|sexual|porn|nude|nudes|erotic|xxx)\\b"),
        Regex("(?i)(секс|секс[ууаом]|порно|эротик|обнаж[её]н|гол(ая|ый|ую)|интимн)"),
        Regex("(?i)(потрогал|трогать|лапать|целовать|поцелуй|раздевать|раздел(а|и)сь).{0,45}(бедр|ляшк|груд|тел|губ|ше[яи])"),
        Regex("(?i)(бедр|ляшк|груд|интимн).{0,45}(потрогал|трогать|лапать|целовать|поцелуй|раздевать)"),
        Regex("(?is)[*_~]\\s*(?:помахал|махнул|улыбнул|подмигнул|посмотрел|обнял|прикоснул|потрогал|сел|встал|подош[её]л|отвернул|наклонил|вздохнул|засмеял|покраснел|пожал плеч|кивнул|погладил|шепнул|прошептал)[^\\n]{0,140}?[*_~]"),
        Regex("(?i)\\(\\s*(?:помахал рукой|махнул рукой|улыбнул(?:ся|ась)|подмигнул(?:а|и)?|кивнул(?:а|и)?|пожал плечами|сел рядом|подош[её]л ближе|обнял(?:а|и)?|прикоснул(?:ся|ась))\\s*\\)")
    )
    fun isAllowed(text: String): Boolean =
        text.length <= 1200 && blockedPatterns.none { it.containsMatchIn(text) }
    const val BLOCKED_MESSAGE =
        "Давай оставим общение в безопасных рамках. Можем поговорить о шахматах, характерах тренеров или другой нейтральной теме."
}

@Composable
internal fun TrainerChat(
    trainerName: String,
    trainerRole: String,
    fen: String,
    moveHistory: List<String>,
    isObjective: Boolean,
    accent: Color,
    panel: Color
) {
    val lines = remember(trainerName) {
        mutableStateListOf(ChatLine(trainerName, "Я на связи. Можешь спросить о ходе, позиции или шахматной идее."))
    }
    val draft = remember(trainerName) { mutableStateOf("") }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var isSending by remember(trainerName) { mutableStateOf(false) }
    var chatStatus by remember(trainerName) { mutableStateOf(if (BuildConfig.QWEN_PROXY_URL.isBlank()) "Облачный ИИ пока не настроен." else "Подключение к Qwen") }

    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }

    fun answer(question: String): String {
        val q = question.lowercase()
        val position = if (moveHistory.isEmpty()) "Партия пока в начальной позиции."
            else "В партии ${moveHistory.size} полуходов: ${moveHistory.takeLast(6).joinToString(" ")}."
        val reply = when {
            q.contains("почему") || q.contains("ошиб") || q.contains("ход") ->
                "Чтобы объяснить именно этот ход, нужен расчёт вариантов движком. Я вижу текущую позицию и историю, но полноценный Stockfish-анализ ещё не подключён. $position"
            q.contains("ловуш") ->
                if (trainerName.contains("Лайт")) "Ловушка должна опираться на реальную угрозу, а не на надежду, что соперник ошибётся. Сначала подготовь позицию, затем проверь форсированные ответы. $position"
                else "Хорошая ловушка начинается с идеи: какую слабость соперника ты хочешь использовать? Проверь, что комбинация работает и против лучшего ответа."
            q.contains("дебют") ->
                "В дебюте развивай фигуры, борись за центр и обеспечь безопасность короля. Не запоминай последовательность ходов без понимания идеи."
            q.contains("привет") || q.contains("здрав") ->
                "Привет. Давай разберём позицию или шахматную идею — я учитываю ход партии."
            else ->
                "Понял. Расскажи, какую шахматную идею ты проверяешь. Я не буду менять тему без повода. $position"
        }
        return when (trainerName) {
            "Аля" -> "Ну, слушай. $reply"
            "Каоруко" -> "Давай спокойно разберёмся. $reply"
            "Ицуки" -> "Сосредоточься на позиции. $reply"
            "Мику" -> "Наблюдение: $reply"
            "Марин" -> "О, интересная тема! $reply"
            "Лайт Ягами" -> "Предсказуемость — слабость. $reply"
            else -> if (isObjective) "Позиционный отчёт. FEN: $fen. $reply" else reply
        }
    }

    fun sendMessage() {
        val question = draft.value.trim()
        if (question.isBlank() || isSending) return
        lines.add(ChatLine("Игрок", question.take(1200)))
        draft.value = ""
        if (!ChatSafety.isAllowed(question)) {
            lines.add(ChatLine(trainerName, ChatSafety.BLOCKED_MESSAGE))
            return
        }
        if (BuildConfig.QWEN_PROXY_URL.isBlank() || BuildConfig.APP_ACCESS_TOKEN.isBlank()) {
            lines.add(ChatLine(trainerName, answer(question)))
            chatStatus = "Демонстрационный режим · облачный ИИ не настроен"
            return
        }
        val history = lines.takeLast(8).map { line ->
            (if (line.author == "Игрок") "user" else "assistant") to line.text
        }
        isSending = true
        chatStatus = "Qwen думает…"
        scope.launch {
            try {
                val reply = QwenChatClient.send(trainerName, fen, moveHistory, history)
                lines.add(ChatLine(trainerName, if (ChatSafety.isAllowed(reply.take(1200))) reply.take(1200) else ChatSafety.BLOCKED_MESSAGE))
                chatStatus = "Подключено · Qwen"
            } catch (error: Exception) {
                val reason = error.message ?: "попробуй позже"
                lines.add(ChatLine(trainerName, "Не удалось получить ответ: $reason"))
                chatStatus = "Нет соединения · можно продолжить офлайн"
            } finally {
                isSending = false
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = panel),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier.size(42.dp).background(accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(trainerName.take(1), color = Color.White,
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(trainerName, color = Color.White, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium)
                    Text(trainerRole, color = accent, style = MaterialTheme.typography.labelSmall)
                }
                Surface(color = accent.copy(alpha = 0.16f), shape = CircleShape) {
                    Text("ЧАТ", modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        color = accent, style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold)
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth().heightIn(min = 170.dp, max = 300.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(lines) { line ->
                    val isPlayer = line.author == "Игрок"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isPlayer) Arrangement.End else Arrangement.Start
                    ) {
                        Column(
                            modifier = Modifier.widthIn(max = 290.dp)
                                .background(
                                    if (isPlayer) accent.copy(alpha = 0.22f) else Color(0xFF383B45),
                                    RoundedCornerShape(
                                        topStart = 16.dp, topEnd = 16.dp,
                                        bottomStart = if (isPlayer) 16.dp else 4.dp,
                                        bottomEnd = if (isPlayer) 4.dp else 16.dp
                                    )
                                )
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Text(if (isPlayer) "Ты" else trainerName,
                                color = if (isPlayer) accent else Color(0xFFD6D9E0),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(3.dp))
                            Text(line.text, color = Color.White,
                                style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draft.value,
                    onValueChange = { draft.value = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Написать сообщение…") },
                    shape = RoundedCornerShape(18.dp),
                    maxLines = 4
                )
                Button(
                    onClick = { sendMessage() },
                    enabled = draft.value.isNotBlank() && !isSending,
                    modifier = Modifier.padding(bottom = 4.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (isSending) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("➤")
                }
            }
            Text(chatStatus, style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
        }
    }
}
