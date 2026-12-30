package com.chesslab

/**
 * Rating progression for trainer opponents.
 *
 * Ratings are adjusted only after a completed, fairly played game. The UI must
 * not call this for abandoned games or individual moves.
 */
internal object TrainerProgress {
    enum class Result { WIN, DRAW, LOSS }

    fun nextRating(current: Int, maximum: Int, result: Result): Int {
        if (maximum <= 0) return 0
        val change = when (result) {
            Result.WIN -> 12
            Result.DRAW -> 0
            Result.LOSS -> -12
        }
        return (current + change).coerceIn(400, maximum)
    }
}
