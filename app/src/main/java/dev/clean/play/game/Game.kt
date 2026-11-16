package dev.clean.play.game

import kotlin.random.Random

/**
 * What every game plugs into the shared lobby. Rules live here, with no screen or
 * network code, so they are tested on their own.
 *
 * Moves and views travel as short plain-text strings (printable characters only). The
 * session carries them without knowing what they mean; each game reads its own.
 */
interface GameType {
    /** Short lowercase id sent between phones. */
    val id: String
    val title: String
    val players: IntRange
    val blurb: String

    /** Deals a new game. All randomness comes from [random], so tests can replay a game. */
    fun start(playerIds: List<String>, random: Random): GameState
}

/** One game in progress. Only the host phone ever holds one of these (D-008). */
interface GameState {
    val over: Boolean

    /** Applies [move] if the rules allow it for [playerId]; returns false and changes nothing otherwise. */
    fun move(playerId: String, move: String): Boolean

    /** Everything [playerId]'s phone may see — and nothing else (R-004). */
    fun view(playerId: String): String

    /** The host removed a player mid-game. Returns false if the game cannot go on without them. */
    fun remove(playerId: String): Boolean
}

object Games {
    val all: List<GameType> = listOf(CrazyEights, LiarsDice)
    fun byId(id: String): GameType? = all.firstOrNull { it.id == id }
}
