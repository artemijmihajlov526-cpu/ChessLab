package com.chesslab

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MiniAiActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MiniAiScreen() }
    }
}

@Composable
private fun MiniAiScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val modelFile = remember { File(context.filesDir, "models/qwen2.5-1.5b-instruct-q4_k_m.gguf") }
    var modelReady by remember { mutableStateOf(modelFile.exists() && modelFile.length() > 100_000_000L) }
    var modelSize by remember { mutableStateOf(if (modelReady) modelFile.length() else 0L) }
    var busy by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf(if (modelReady) "Файл модели найден в памяти приложения." else "Модель ещё не импортирована.")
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
                    status = "Модель импортирована. Следующий этап — подключить llama.cpp."
                } catch (error: Exception) {
                    status = error.message ?: "Не удалось импортировать модель."
                } finally {
                    busy = false
                }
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
                Text("Локальная нейросеть · экспериментальная лаборатория",
                    color = Color(0xFFB8C0CE))
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF252A34))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Этап 1 · импорт модели", fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge)
                        Text("Первый кандидат: Qwen2.5-1.5B-Instruct, GGUF Q4_K_M. Файл модели загружается отдельно и не встраивается в APK.")
                        if (modelReady) {
                            Text("Размер файла (байт): " + modelSize.toString(),
                                color = Color(0xFF9ED6AE), fontWeight = FontWeight.SemiBold)
                        } else {
                            Text("Ожидаемый размер выбранной сборки — примерно 1,12 ГБ.",
                                color = Color(0xFFB8C0CE))
                        }
                        Button(
                            onClick = { picker.launch(arrayOf("*/*")) },
                            enabled = !busy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (busy) "Импорт…" else "Выбрать GGUF-файл") }
                        Text(status, color = if (modelReady) Color(0xFF9ED6AE) else Color(0xFFFFD18A))
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF252A34))) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Что дальше", fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge)
                        Text("2. Подключить Android runtime llama.cpp и загрузить модель в память.")
                        Text("3. Добавить потоковый русский чат и проверить скорость, нагрев и расход памяти на Snapdragon 865.")
                        Text("4. Передавать тренеру FEN и историю ходов. Шахматные оценки должен давать отдельный шахматный движок, а не языковая модель.")
                        Text("Сейчас лаборатория умеет импортировать файл. Генерация ответов ещё не подключена.",
                            color = Color(0xFFFFD18A), fontWeight = FontWeight.SemiBold)
                    }
                }
                OutlinedButton(onClick = { (context as? ComponentActivity)?.finish() },
                    modifier = Modifier.fillMaxWidth()) { Text("Назад в ChessLab") }
            }
        }
    }
}
