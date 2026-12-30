package com.chesslab

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChessLabScreen() }
    }
}

@Composable
private fun ChessLabScreen() {
    val board = remember { Board() }
    var position by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Square?>(null) }
    var message by remember { mutableStateOf("Белые начинают") }
    var moves by remember { mutableStateOf(listOf<String>()) }

    fun play(from: Square, to: Square) {
        val move = Move(from, to)
        if (board.isMoveLegal(move)) {
            board.doMove(move)
            moves = moves + move.toString()
            position++
            message = when {
                board.isMated -> "Мат!"
                board.isDraw -> "Ничья"
                else -> "Ход принят"
            }
        } else {
            message = "Так ходить нельзя"
        }
        selected = null
    }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(containerColor = Color(0xFF10131B)) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("ChessLab", style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold, color = Color.White)
                Text("Первая рабочая шахматная основа", color = Color.LightGray)
                Spacer(Modifier.height(12.dp))
                Text(message, color = Color.White)
                Spacer(Modifier.height(10.dp))

                for (rank in 7 downTo 0) {
                    Row(Modifier.fillMaxWidth()) {
                        for (file in 0..7) {
                            val square = Square.values()[rank * 8 + file]
                            val piece = board.getPiece(square)
                            val isLight = (rank + file) % 2 == 1
                            Box(
                                modifier = Modifier.weight(1f).aspectRatio(1f)
                                    .background(
                                        if (selected == square) Color(0xFFE7C65B)
                                        else if (isLight) Color(0xFFE8DDC8)
                                        else Color(0xFF718A78)
                                    )
                                    .clickable {
                                        if (selected == null) {
                                            val pieceSide = if (piece.name.startsWith("WHITE")) Side.WHITE
                                                else if (piece.name.startsWith("BLACK")) Side.BLACK else null
                                            if (pieceSide == board.getSideToMove()) selected = square
                                        } else {
                                            val from = selected!!
                                            if (from == square) selected = null else play(from, square)
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(pieceSymbol(piece),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = if (piece.name.startsWith("WHITE")) Color.White
                                        else Color(0xFF20242C))
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        board.loadFromFen(Board().fen)
                        moves = emptyList()
                        selected = null
                        position++
                        message = "Новая партия"
                    }) { Text("Новая партия") }
                    OutlinedButton(onClick = {
                        if (board.undoMove()) {
                            moves = moves.dropLast(1)
                            position++
                            message = "Ход отменён"
                        }
                    }) { Text("Отменить") }
                }
                Spacer(Modifier.height(12.dp))
                Text("История ходов", color = Color.White, fontWeight = FontWeight.Bold)
                Text(if (moves.isEmpty()) "Пока ходов нет" else moves.joinToString("  "),
                    color = Color.LightGray)
                Spacer(Modifier.height(8.dp))
                Text("Следующий этап: предварительные цепочки ходов и Stockfish.",
                    color = Color(0xFFB8C9FF), style = MaterialTheme.typography.bodySmall)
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
