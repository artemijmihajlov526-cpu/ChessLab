package com.chesslab

import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.move.Move
import com.github.bhlangonijr.chesslib.move.MoveList
import com.github.bhlangonijr.chesslib.pgn.PgnHolder

/**
 * PGN bridge between imported games and ChessLab's UCI move/FEN context.
 * Parsing and replay are deliberately kept outside the UI layer.
 */
internal object PgnCodec {
    data class ImportedGame(
        val white: String,
        val black: String,
        val result: String,
        val startFen: String,
        val movesUci: List<String>,
        /** Position zero is the initial board; each following item is after one ply. */
        val positionsFen: List<String>
    )

    fun importSingleGame(pgn: String): ImportedGame {
        require(pgn.isNotBlank()) { "PGN-файл пуст." }
        val holder = PgnHolder()
        holder.loadPgn(pgn)
        val game = holder.games.firstOrNull()
            ?: throw IllegalArgumentException("В PGN не найдена партия.")
        require(holder.games.size == 1) {
            "Пока можно импортировать по одной партии за раз."
        }

        game.loadMoveText()
        val startFen = game.fen?.takeIf { it.isNotBlank() } ?: Board().fen
        val board = Board()
        board.loadFromFen(startFen)
        val positions = mutableListOf(board.fen)
        val moves = mutableListOf<String>()

        for (move in game.halfMoves) {
            val side = board.sideToMove
            val uci = move.toString()
            require(board.doMove(Move(uci, side), true)) {
                "Партия содержит недопустимый ход: $uci"
            }
            moves += uci
            positions += board.fen
        }

        return ImportedGame(
            white = game.whitePlayer?.name?.takeIf { it.isNotBlank() } ?: "Белые",
            black = game.blackPlayer?.name?.takeIf { it.isNotBlank() } ?: "Чёрные",
            result = game.result?.description ?: "*",
            startFen = startFen,
            movesUci = moves,
            positionsFen = positions
        )
    }

    fun exportGame(movesUci: List<String>, white: String = "Игрок",
                   black: String = "ChessLab", result: String = "*"): String {
        val board = Board()
        val moveList = MoveList(board.fen)
        for (uci in movesUci) {
            val move = Move(uci, board.sideToMove)
            require(board.doMove(move, true)) { "Нельзя экспортировать недопустимый ход: $uci" }
            moveList.add(move)
        }
        val safeWhite = white.replace("\\", "\\\\").replace("\"", "\\\"")
        val safeBlack = black.replace("\\", "\\\\").replace("\"", "\\\"")
        val safeResult = if (result in setOf("1-0", "0-1", "1/2-1/2")) result else "*"
        val san = moveList.toSanWithMoveNumbers().trim()
        return buildString {
            appendLine("[Event \"ChessLab game\"]")
            appendLine("[Site \"ChessLab\"]")
            appendLine("[Date \"????.??.??\"]")
            appendLine("[Round \"-\"]")
            appendLine("[White \"$safeWhite\"]")
            appendLine("[Black \"$safeBlack\"]")
            appendLine("[Result \"$safeResult\"]")
            appendLine()
            if (san.isNotEmpty()) append(san).append(' ')
            append(safeResult)
            appendLine()
        }
    }
}
