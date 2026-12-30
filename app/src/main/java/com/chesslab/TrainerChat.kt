package com.chesslab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private data class ChatLine(val author: String, val text: String)

/**
 * Client-side safety guard for the prototype chat.
 * A server must repeat these checks before any cloud model is called.
 */
private object ChatSafety {
    private val blockedPatterns = listOf(
        Regex("(?i)\\b(sex|sexual|porn|nude|nudes|erotic|xxx)\\b"),
        Regex("(?i)(секс|секс[ууаом]|порно|эротик|обнаж[её]н|гол(ая|ый|ую)|интимн)"),
        Regex("(?i)(потрогал|трогать|лапать|целовать|поцелуй|раздевать|раздел(а|и)сь).{0,45}(бедр|ляшк|груд|тел|губ|ше[яи])"),
        Regex("(?i)(бедр|ляшк|груд|интимн).{0,45}(потрогал|трогать|лапать|целовать|поцелуй|раздевать)")
        // Roleplay/action narration is not part of the trainer chat, even when non-sexual.
        Regex("(?is)[*_~][^\\n]{0,140}?(помахал|махнул|улыбнул|подмигнул|посмотрел|обнял|прикоснул|потрогал|сел|встал|подош[её]л|отвернул|наклонил|вздохнул|засмеял|покраснел|пожал плеч|кивнул|погладил|шепнул|прошептал)[^\\n]{0,140}?[*_~]"),
        Regex("(?i)^\\s*(помахал рукой|махнул рукой|улыбнул(?:ся|ась)|подмигнул(?:а|и)?|кивнул(?:а|и)?|пожал плечами|сел рядом|подош[её]л ближе|обнял(?:а|и)?|прикоснул(?:ся|ась))\\s*[.!…]*$")
    )

    fun isAllowed(text: String): Boolean {
        if (text.length > 1200) return false
        return blockedPatterns.none { it.containsMatchIn(text) }
    }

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
    val draft = remember { mutableStateOf("") }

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

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = panel),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Чат с $trainerName", style = MaterialTheme.typography.titleMedium, color = accent)
            Text(trainerRole, style = MaterialTheme.typography.labelSmall, color = Color.LightGray)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp, max = 190.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(lines) { line ->
                    Text(
                        (if (line.author == "Игрок") "Ты: " else "${line.author}: ") + line.text,
                        color = if (line.author == "Игрок") Color(0xFFB9C8DD) else Color.White
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft.value,
                    onValueChange = { draft.value = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Спросить тренера…") },
                    maxLines = 3
                )
                Button(
                    onClick = {
                        val question = draft.value.trim()
                        if (question.isNotEmpty()) {
                            lines.add(ChatLine("Игрок", question.take(1200)))
                            val safeQuestion = ChatSafety.isAllowed(question)
                            val trainerReply = if (safeQuestion) answer(question) else ChatSafety.BLOCKED_MESSAGE
                            val safeReply = if (ChatSafety.isAllowed(trainerReply)) trainerReply else ChatSafety.BLOCKED_MESSAGE
                            lines.add(ChatLine(trainerName, safeReply))
                            draft.value = ""
                        }
                    },
                    enabled = draft.value.isNotBlank()
                ) { Text("Отпр.") }
            }
            Text(
                "Защитный фильтр прототипа включён. Для защиты от старых APK и облачного ИИ обязательна серверная проверка.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.LightGray
            )
        }
    }
}
