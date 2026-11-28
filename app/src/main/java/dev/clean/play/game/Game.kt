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

    /** Names of the one setting the host may pick in the lobby (e.g. difficulty); empty if none. */
    val options: List<String> get() = emptyList()
    val defaultOption: Int get() = 0
    /** What the lobby calls that setting. */
    val optionLabel: String get() = "Difficulty"

    /** As [start], with the host's pick from [options]. Games without a setting ignore it. */
    fun start(playerIds: List<String>, random: Random, option: Int): GameState = start(playerIds, random)

    /**
     * A new lobby has opened. Seat ids start again from p1, so anything a game kept between
     * games by seat id (Hearts' agreed circle) now belongs to other people: forget it.
     */
    fun newTable() {}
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

    /**
     * [ms] of play time has passed (never called while the game is paused). Returns true
     * if phones need a fresh view because of it. Games without a clock ignore it.
     */
    fun tick(ms: Long): Boolean = false
}

object Games {
    val all: List<GameType> = listOf(CrazyEights, LiarsDice, Defuse, Impostor, Vote, Telephone, Bluff, BidGame, Charades, Heist, Herd, Categories, Hearts, Crew)
    fun byId(id: String): GameType? = all.firstOrNull { it.id == id }

    /**
     * How Home and the lobby group the games, by what kind of evening they make. Every game
     * is on exactly one shelf (a test checks); a new game needs a place here too.
     */
    val shelves: List<Pair<String, List<GameType>>> = listOf(
        "Work together" to listOf(Defuse, Crew),
        "Secret roles" to listOf(Impostor, Heist),
        "Party games" to listOf(Charades, Telephone, Bluff, Categories, Vote, Herd),
        "Cards and dice" to listOf(CrazyEights, Hearts, LiarsDice, BidGame),
    )
}
