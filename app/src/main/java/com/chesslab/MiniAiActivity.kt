package com.chesslab

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.os.StatFs
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.aatricks.llmedge.LLMEdge
import io.aatricks.llmedge.model.ModelSpec
import io.aatricks.llmedge.text.ChatSession
import io.aatricks.llmedge.text.ConversationWindow
import io.aatricks.llmedge.text.TextModelOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MiniAiActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val currentFen = intent.getStringExtra(EXTRA_FEN).orEmpty()
        setContent { MiniAiScreen(currentFen) }
    }

    companion object {
        const val EXTRA_FEN = "com.chesslab.extra.CURRENT_FEN"
    }
}

private data class TrainerProfile(val name: String, val instructions: String)

private val trainerProfiles = listOf(
    TrainerProfile("Аля", "Ты эмоциональная, но заботливая шахматная наставница. Говори живо и прямо, отмечай ошибки без унижения."),
    TrainerProfile("Каоруко", "Ты терпеливая и доброжелательная шахматная наставница. Объясняй спокойно, небольшими шагами."),
    TrainerProfile("Ицуки", "Ты строгая шахматная наставница. Будь требовательной, точной и конструктивной, без оскорблений."),
    TrainerProfile("Мику", "Ты спокойная и нейтральная шахматная наставница. Разбирай позицию объективно и ясно."),
    TrainerProfile("Марин", "Ты энергичная и увлечённая шахматная наставница. Люби красивые идеи, но объясняй их понятно."),
    TrainerProfile("Лайт", "Ты самоуверенный и расчётливый шахматный стратег. Рассуждай хладнокровно, не выдавай догадки за точный анализ."),
    TrainerProfile("L", "Ты сдержанный и объективный аналитик. Разделяй факты, гипотезы и варианты, не делай эмоциональных выводов.")
)

@Composable
private fun MiniAiScreen(currentFen: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelFile = remember { File(context.filesDir, "models/qwen2.5-1.5b-instruct-q4_k_m.gguf") }
    var modelReady by remember { mutableStateOf(modelFile.exists() && modelFile.length() > 1_000_000_000L) }
    var modelSize by remember { mutableStateOf(if (modelReady) modelFile.length() else 0L) }
    var busy by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf(if (modelReady) "Встроенная модель найдена. Движок подготовится при первом сообщении." else "Подготавливаю встроенную модель…")
    }
    var edge by remember { mutableStateOf<LLMEdge?>(null) }
    var chatSession by remember { mutableStateOf<ChatSession?>(null) }
    var trainerIndex by remember { mutableStateOf(5) }
    var trainerMenu by remember { mutableStateOf(false) }
    var userInput by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf<Pair<String, String>>() }

    val latestEdge = rememberUpdatedState(edge)
    DisposableEffect(Unit) {
        onDispose {
            runCatching { latestEdge.value?.close() }
        }
    }

    LaunchedEffect(Unit) {
        if (!modelReady) {
            busy = true
            status = "Извлекаю встроенную модель из APK…"
            try {
                val copiedSize = withContext(Dispatchers.IO) {
                    val available = StatFs(context.filesDir.absolutePath).availableBytes
                    require(available >= 1_300_000_000L) {
                        "Для распаковки встроенной модели нужно примерно 1,3 ГБ свободного места. Освободи место и перезапусти лабораторию."
                    }
                    val parent = modelFile.parentFile ?: error("Не удалось открыть папку моделей.")
                    if (!parent.exists() && !parent.mkdirs()) error("Не удалось создать папку моделей.")
                    val temporary = File(parent, "bundled-model.tmp")
                    context.assets.open("qwen2.5-1.5b-instruct-q4_k_m.gguf").use { input ->
                        temporary.outputStream().buffered().use { output -> input.copyTo(output) }
                    }
                    require(temporary.length() > 1_000_000_000L) { "Встроенная модель повреждена или неполная." }
                    temporary.inputStream().use { input ->
                        val magic = ByteArray(4)
                        require(input.read(magic) == 4 && String(magic, Charsets.US_ASCII) == "GGUF") {
                            "Встроенный файл не прошёл проверку формата GGUF."
                        }
                    }
                    if (modelFile.exists()) modelFile.delete()
                    if (!temporary.renameTo(modelFile)) {
                        temporary.copyTo(modelFile, overwrite = true)
                        temporary.delete()
                    }
                    modelFile.length()
                }
                modelSize = copiedSize
                modelReady = true
                status = "Встроенная модель готова. Можно запускать локальный чат."
            } catch (error: Exception) {
                status = error.message ?: "Не удалось подготовить встроенную модель."
            } finally {
                busy = false
            }
        }
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                status = "Копирую модель в папку приложения…"
                try {
                    val copiedSize = withContext(Dispatchers.IO) {
                        val displayName = context.contentResolver.query(
                            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                        )?.use { cursor ->
                            if (cursor.moveToFirst()) cursor.getString(0) else null
                        } ?: "model.gguf"
                        require(displayName.endsWith(".gguf", ignoreCase = true)) {
                            "Нужен файл модели с расширением .gguf."
                        }
                        val parent = modelFile.parentFile ?: error("Не удалось открыть папку моделей.")
                        if (!parent.exists() && !parent.mkdirs()) error("Не удалось создать папку моделей.")
                        val temporary = File(parent, "model-import.tmp")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            temporary.outputStream().buffered().use { output -> input.copyTo(output) }
                        } ?: error("Не удалось прочитать выбранный файл.")
                        if (temporary.length() < 100_000_000L) {
                            temporary.delete()
                            error("Файл слишком маленький для выбранной модели GGUF.")
                        }
                        if (modelFile.exists()) modelFile.delete()
                        if (!temporary.renameTo(modelFile)) {
                            temporary.copyTo(modelFile, overwrite = true)
                            temporary.delete()
                        }
                        modelFile.length()
                    }
                    modelSize = copiedSize
                    modelReady = true
                    status = "Модель импортирована. Можно запускать локальный чат."
                    edge?.close()
                    edge = null
                    chatSession = null
                    messages.clear()
                } catch (error: Exception) {
                    status = error.message ?: "Не удалось импортировать модель."
                } finally {
                    busy = false
                }
            }
        }
    }

    fun sendMessage() {
        val question = userInput.trim()
        if (question.isEmpty() || busy || !modelReady) return
        userInput = ""
        messages.add("Ты" to question)
        busy = true
        status = "Загружаю локальную модель…"
        scope.launch {
            try {
                val reply = withContext(Dispatchers.Default) {
                    val activeEdge = edge ?: LLMEdge.create(context, scope).also { edge = it }
                    val activeSession = chatSession ?: activeEdge.text.session(
                        model = ModelSpec.localFile(modelFile),
                        memory = ConversationWindow(maxTurns = 5, maxTokens = 2048, stripThinkTags = true),
                        systemPrompt = buildString {
                            append(trainerProfiles[trainerIndex].instructions)
                            append(" Ты работаешь внутри приложения ChessLab. Отвечай по-русски. ")
                            append("Ты языковая модель, а не шахматный движок: не выдумывай точные варианты и оценки. ")
                            append("Если данных недостаточно, честно скажи об этом. ")
                            if (currentFen.isNotBlank()) {
                                append("Текущая позиция перед пользователем в FEN: ")
                                append(currentFen)
                                append(". Используй её как контекст, но не утверждай, что проверил легальность вариантов.")
                            }
                        },
                        options = TextModelOptions(
                            contextSize = 2048,
                            numThreads = 4,
                            generationThreads = 2,
                            temperature = 0.7f,
                            useVulkan = false
                        )
                    ).also {
                        status = "Подготавливаю модель на устройстве…"
                        it.prepare()
                        chatSession = it
                    }
                    activeSession.reply(question, maxTokens = 180, batchSize = 4)
                }
                messages.add(trainerProfiles[trainerIndex].name to reply.trim())
                status = "Ответ сгенерирован локально на устройстве."
            } catch (error: Exception) {
                messages.add("ChessLab" to (error.message ?: "Не удалось запустить локальную модель."))
                status = "Ошибка локального ИИ. Проверь GGUF-файл и свободную память."
            } finally {
                busy = false
            }
        }
    }

    MaterialTheme(colorScheme = androidx.compose.material3.darkColorScheme(
        primary = Color(0xFF9DB7E8),
        background = Color(0xFF17191F),
        surface = Color(0xFF252A34),
        onBackground = Color.White,
        onSurface = Color.White
    )) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF17191F)) {
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("ChessLab Mini AI", style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold, color = Color.White)
                Text("Локальная нейросеть · без облака и API", color = Color(0xFFB8C0CE))
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF252A34))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Модель GGUF", fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge)
                        Text("Qwen2.5-1.5B-Instruct Q4_K_M уже включена в APK. При первом открытии она распаковывается в память приложения; интернет не нужен.")
                        if (modelReady) {
                            Text("Файл найден · " + (modelSize / (1024 * 1024)).toString() + " МБ",
                                color = Color(0xFF9ED6AE), fontWeight = FontWeight.SemiBold)
                        } else {
                            Text("Извлечение модели из APK…", color = Color(0xFFB8C0CE))
                        }
                        Button(
                            onClick = { picker.launch(arrayOf("*/*")) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (busy) "Подождите…" else "Заменить модель вручную") }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF252A34))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Шахматный тренер", fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge)
                        Row {
                            OutlinedButton(onClick = { trainerMenu = true }, enabled = !busy) {
                                Text(trainerProfiles[trainerIndex].name + " · сменить")
                            }
                            DropdownMenu(expanded = trainerMenu, onDismissRequest = { trainerMenu = false }) {
                                trainerProfiles.forEachIndexed { index, profile ->
                                    DropdownMenuItem(text = { Text(profile.name) }, onClick = {
                                        trainerIndex = index
                                        trainerMenu = false
                                        chatSession = null
                                    })
                                }
                            }
                        }
                        Text("Тренер получает FEN текущей позиции при открытии лаборатории. Точные шахматные расчёты пока не выполняет.",
                            color = Color(0xFFB8C0CE))
                        if (currentFen.isNotBlank()) {
                            Text("Позиция передана из партии.", color = Color(0xFF9ED6AE))
                        }
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF252A34))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Диалог", fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge)
                        if (messages.isEmpty()) {
                            Text("После импорта GGUF можно задать тренеру вопрос. Первый запуск модели может занять некоторое время.",
                                color = Color(0xFFB8C0CE))
                        }
                        messages.forEach { (speaker, body) ->
                            Text(speaker, color = Color(0xFF9DB7E8), fontWeight = FontWeight.Bold)
                            Text(body, color = Color.White)
                        }
                        OutlinedTextField(
                            value = userInput,
                            onValueChange = { userInput = it },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = modelReady && !busy,
                            label = { Text("Сообщение тренеру") }
                        )
                        Button(
                            onClick = { sendMessage() },
                            enabled = modelReady && !busy && userInput.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (busy) "Модель отвечает…" else "Отправить") }
                        Text(status, color = if (status.startsWith("Ответ")) Color(0xFF9ED6AE) else Color(0xFFFFD18A))
                    }
                }
                OutlinedButton(onClick = { (context as? ComponentActivity)?.finish() },
                    modifier = Modifier.fillMaxWidth()) { Text("Назад в ChessLab") }
            }
        }
    }
}
