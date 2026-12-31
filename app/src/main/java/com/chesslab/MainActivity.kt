package com.chesslab

import android.content.Intent
import android.net.Uri

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move

private data class Trainer(
    val name: String,
    val role: String,
    val description: String,
    val primary: Color,
    val background: Color,
    val surface: Color,
    val lightSquare: Color,
    val darkSquare: Color,
    val startingRating: Int = 800,
    val maximumRating: Int = 0
)

private val trainers = listOf(
    Trainer("Аля", "Эмоциональный тренер", "Резко и эмоционально разбирает ошибки, но объясняет их по делу.",
        Color(0xFFC34B61), Color(0xFF17171C), Color(0xFF29252D), Color(0xFFE5DCE0), Color(0xFF78515D), 800, 1400),
    Trainer("Каоруко", "Добрый тренер", "Терпеливо объясняет идеи и помогает спокойно разбирать ошибки.",
        Color(0xFF789BBF), Color(0xFF171A22), Color(0xFF252C3A), Color(0xFFE0E5ED), Color(0xFF536783), 800, 1600),
    Trainer("Ицуки", "Строгий тренер", "Требовательный разбор без мата и без пустых оправданий.",
        Color(0xFFD2A34E), Color(0xFF1B1718), Color(0xFF302426), Color(0xFFE9DFD0), Color(0xFF81545A), 900, 1900),
    Trainer("Мику", "Нейтральный тренер", "Спокойно отмечает ошибки и последствия, не навязывая исправления.",
        Color(0xFF7896C5), Color(0xFF151A24), Color(0xFF242D3C), Color(0xFFE0E6EF), Color(0xFF526B91), 900, 2100),
    Trainer("Марин", "Свободный тренер", "Непринуждённая, эмоциональная и увлечённая. Любит красивые комбинации и нестандартные идеи.",
        Color(0xFFE49AB5), Color(0xFF21191B), Color(0xFF35262B), Color(0xFFECE0D5), Color(0xFF9B6877), 800, 2300),
    Trainer("Лайт Ягами", "Жёсткий стратег", "Самоуверенный и расчётливый. Любит позиционные провокации и многоходовые ловушки, но играет по правилам.",
        Color(0xFFB94B4B), Color(0xFF1B1718), Color(0xFF302426), Color(0xFFE9DFD0), Color(0xFF75474D), 1100, 2600),
    Trainer("L", "Объективный аналитик", "Разбирает варианты, объясняет ошибки и показывает оценку позиции.",
        Color(0xFF7189A8), Color(0xFF17191E), Color(0xFF292D35), Color(0xFFD5D9DF), Color(0xFF526171), 0, 0)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChessLabScreen() }
    }
}

@Composable
private fun ChessLabScreen() {
    val board = remember { Board() }
    var refresh by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Square?>(null) }
    var message by remember { mutableStateOf("Белые начинают") }
    var gameOver by remember { mutableStateOf(false) }
    var pendingPromotion by remember { mutableStateOf<List<Move>>(emptyList()) }
    var moves by remember { mutableStateOf(listOf<String>()) }
    var computerThinking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var trainerIndex by remember { mutableIntStateOf(5) }
    var trainerMenu by remember { mutableStateOf(false) }
    val trainer = trainers[trainerIndex]
    val context = LocalContext.current
    var pendingPgnExport by remember { mutableStateOf("") }
    val pgnImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    val imported = withContext(Dispatchers.IO) {
                        val pgnText = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Не удалось прочитать PGN-файл.")
                        PgnCodec.importSingleGame(pgnText)
                    }
                    board.loadFromFen(imported.startFen)
                    imported.movesUci.forEach { uci ->
                        check(board.doMove(Move(uci, board.getSideToMove()), true)) {
                            "Не удалось восстановить ход $uci."
                        }
                    }
                    moves = imported.movesUci
                    gameOver = board.isMated || board.isDraw
                    computerThinking = false
                    pendingPromotion = emptyList()
                    selected = null
                    refresh++
                    message = "Импортирована партия: ${imported.white} — ${imported.black} · ${moves.size} полуходов"
                } catch (error: Exception) {
                    message = error.message ?: "Не удалось импортировать PGN."
                }
            }
        }
    }
    val pgnExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/x-chess-pgn")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            output.write(pendingPgnExport.toByteArray(Charsets.UTF_8))
                        } ?: error("Не удалось сохранить PGN-файл.")
                    }
                    message = "PGN сохранён."
                } catch (error: Exception) {
                    message = error.message ?: "Не удалось сохранить PGN."
                }
            }
        }
    }
    val ratingPrefs = remember { context.getSharedPreferences("trainer_ratings", android.content.Context.MODE_PRIVATE) }
    val trainerRatings = remember {
        mutableStateListOf<Int>().apply {
            trainers.forEachIndexed { index, item ->
                add(if (item.maximumRating == 0) 0 else ratingPrefs.getInt("rating_$index", item.startingRating))
            }
        }
    }

    fun finishMove(move: Move) {
        if (board.doMove(move, true)) {
            moves = moves + move.toString()
            refresh++
            gameOver = board.isMated || board.isDraw
            message = when {
                board.isMated -> "Мат! Партия завершена."
                board.isDraw -> "Ничья. Партия завершена."
                board.isKingAttacked -> "Шах"
                else -> "Ход принят"
            }
            if (!gameOver && board.getSideToMove() == Side.BLACK) {
                computerThinking = true
                message = "Тренер думает…"
                scope.launch {
                    delay(450)
                    val replies = board.legalMoves()
                    if (replies.isNotEmpty() && !gameOver) {
                        val reply = replies.random()
                        if (board.doMove(reply, true)) {
                            moves = moves + reply.toString()
                            refresh++
                            gameOver = board.isMated || board.isDraw
                            message = when {
                                board.isMated -> "Мат! Партия завершена."
                                board.isDraw -> "Ничья. Партия завершена."
                                board.isKingAttacked -> "Тренер объявил шах."
                                else -> "Ход тренера: $reply"
                            }
                        }
                    }
                    computerThinking = false
                }
            }
        } else {
            message = "Движок отклонил ход"
        }
        selected = null
        pendingPromotion = emptyList()
    }

    fun play(from: Square, to: Square) {
        if (gameOver) {
            message = "Партия завершена. Начни новую игру."
            selected = null
            return
        }
        val legalCandidates = board.legalMoves().filter {
            it.from == from && it.to == to
        }
        when {
            legalCandidates.isEmpty() -> {
                message = "Нелегальный ход"
                selected = null
            }
            legalCandidates.size > 1 -> {
                pendingPromotion = legalCandidates
                selected = null
                message = "Выбери фигуру для превращения"
            }
            else -> finishMove(legalCandidates.first())
        }
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = trainer.primary,
            secondary = trainer.lightSquare,
            background = trainer.background,
            surface = trainer.surface,
            onPrimary = Color(0xFF101114),
            onBackground = Color(0xFFE6E7EA),
            onSurface = Color(0xFFE6E7EA)
        )
    ) {
        Scaffold(containerColor = trainer.background) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("ChessLab", style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold, color = Color.White)
                Text("Твой шахматный тренажёр", color = Color.LightGray)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(context, MiniAiActivity::class.java)
                            .putExtra(MiniAiActivity.EXTRA_FEN, board.fen)
                    )
                }) { Text("Mini AI · лаборатория") }
                Spacer(Modifier.height(12.dp))

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = trainer.surface),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Тренер: ${trainer.name}", fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleLarge, color = Color.White)
                                Text(trainer.role, color = trainer.primary,
                                    style = MaterialTheme.typography.labelLarge)
                            }
                            Box {
                                OutlinedButton(onClick = { trainerMenu = true }) {
                                    Text("Сменить")
                                }
                                DropdownMenu(expanded = trainerMenu,
                                    onDismissRequest = { trainerMenu = false }) {
                                    trainers.forEachIndexed { index, item ->
                                        DropdownMenuItem(
                                            text = { Text("${item.name} · ${item.role}") },
                                            onClick = {
                                                trainerIndex = index
                                                trainerMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(trainer.description, color = Color(0xFFCFD2D8),
                            style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        if (trainer.maximumRating > 0) {
                            Text("Текущая сила: ${trainerRatings[trainerIndex]} · потолок ${trainer.maximumRating}",
                                color = trainer.primary, fontWeight = FontWeight.SemiBold)
                            Text("Рейтинг будет меняться постепенно по результатам завершённых партий.",
                                color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("Режим анализа · без рейтинга соперника", color = trainer.primary,
                                fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(message, color = trainer.primary, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))

                for (rank in 7 downTo 0) {
                    Row(Modifier.fillMaxWidth()) {
                        for (file in 0..7) {
                            val square = Square.values()[rank * 8 + file]
                            val piece = board.getPiece(square)
                            val isLight = (rank + file) % 2 == 1
                            val isSelected = selected == square
                            Box(
                                modifier = Modifier.weight(1f).aspectRatio(1f)
                                    .background(
                                        if (isSelected) trainer.primary
                                        else if (isLight) Color(0xFFF2F2F2)
                                        else Color(0xFF242424)
                                    )
                                    .clickable {
                                        if (gameOver) {
                                            message = "Партия завершена. Начни новую игру."
                                        } else if (computerThinking || board.getSideToMove() != Side.WHITE) {
                                            message = "Сейчас ход тренера."
                                        } else {
                                        val pieceSide = when {
                                            piece.name.startsWith("WHITE") -> Side.WHITE
                                            piece.name.startsWith("BLACK") -> Side.BLACK
                                            else -> null
                                        }
                                        if (selected == null) {
                                            if (pieceSide == board.getSideToMove()) {
                                                selected = square
                                                message = "Выбрана клетка ${square.name}"
                                            }
                                        } else {
                                            val from = selected!!
                                            if (from == square) {
                                                selected = null
                                            } else if (pieceSide == board.getSideToMove()) {
                                                selected = square
                                            } else {
                                                play(from, square)
                                            }
                                        }
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    pieceSymbol(piece),
                                    style = TextStyle(
                                        fontSize = 36.sp,
                                        fontWeight = FontWeight.Bold,
                                        shadow = Shadow(
                                            color = if (piece.name.startsWith("WHITE")) Color(0xFF24242A)
                                                else Color(0xFFF5F3EC),
                                            offset = Offset(1.5f, 2f),
                                            blurRadius = 2.5f
                                        )
                                    ),
                                    color = if (piece.name.startsWith("WHITE")) Color(0xFFFFFEFA)
                                        else Color(0xFF171A20)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        enabled = !computerThinking,
                        onClick = { pgnImportLauncher.launch(arrayOf("application/x-chess-pgn", "text/plain", "*/*")) }
                    ) { Text("Импорт PGN") }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        enabled = !computerThinking,
                        onClick = {
                            pendingPgnExport = PgnCodec.exportGame(moves)
                            pgnExportLauncher.launch("chesslab-game.pgn")
                        }
                    ) { Text("Экспорт PGN") }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(enabled = !computerThinking, onClick = {
                        board.loadFromFen(Board().fen)
                        moves = emptyList()
                        gameOver = false
                        computerThinking = false
                        pendingPromotion = emptyList()
                        selected = null
                        refresh++
                        message = "Новая партия"
                    }) { Text("Новая партия") }
                    OutlinedButton(onClick = {
                        if (moves.isNotEmpty() && !computerThinking && board.undoMove() != null) {
                            var removed = 1
                            if (board.getSideToMove() == Side.BLACK && moves.size >= 2) {
                                board.undoMove()
                                removed++
                            }
                            moves = moves.dropLast(removed)
                            gameOver = board.isMated || board.isDraw
                            pendingPromotion = emptyList()
                            selected = null
                            refresh++
                            message = "Ход отменён"
                        } else {
                            message = "Пока нечего отменять"
                        }
                    }) { Text("Отменить") }
                }

                Spacer(Modifier.height(12.dp))
                if (pendingPromotion.isNotEmpty()) {
                    AlertDialog(
                        onDismissRequest = { pendingPromotion = emptyList() },
                        title = { Text("Превращение пешки") },
                        text = {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pendingPromotion.forEach { candidate ->
                                    TextButton(onClick = { finishMove(candidate) }) {
                                        Text(
                                            pieceSymbol(candidate.promotion),
                                            style = TextStyle(
                                                fontSize = 36.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = {
                            TextButton(onClick = { pendingPromotion = emptyList() }) {
                                Text("Отмена")
                            }
                        }
                    )
                }

                Text("История ходов", color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (moves.isEmpty()) "Пока ходов нет" else moves.chunked(2)
                    .mapIndexed { index, pair -> "${index + 1}. " + pair.joinToString(" ") }
                    .joinToString("   "), color = Color.LightGray)

                Spacer(Modifier.height(14.dp))
                TrainerChat(
                    trainerName = trainer.name,
                    trainerRole = trainer.role,
                    fen = board.fen,
                    moveHistory = moves,
                    isObjective = trainer.name == "L",
                    accent = trainer.primary,
                    panel = trainer.surface
                )

                Spacer(Modifier.height(8.dp))
                Text(
                    if (trainer.name == "L")
                        "Режим L: объективный анализ будет подключён вместе со Stockfish."
                    else
                        "Комментарии тренера появятся после подключения шахматного анализа и ИИ.",
                    color = trainer.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

private fun pieceSymbol(piece: Piece): String = when (piece) {
    Piece.WHITE_KING -> "♔"
    Piece.WHITE_QUEEN -> "♕"
    Piece.WHITE_ROOK -> "♖"
    Piece.WHITE_BISHOP -> "♗"
    Piece.WHITE_KNIGHT -> "♘"
    Piece.WHITE_PAWN -> "♙"
    Piece.BLACK_KING -> "♚"
    Piece.BLACK_QUEEN -> "♛"
    Piece.BLACK_ROOK -> "♜"
    Piece.BLACK_BISHOP -> "♝"
    Piece.BLACK_KNIGHT -> "♞"
    Piece.BLACK_PAWN -> "♟"
    else -> ""
}
