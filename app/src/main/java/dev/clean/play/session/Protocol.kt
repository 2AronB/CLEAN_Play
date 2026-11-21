package dev.clean.play.session

/** Bump when the wire format changes; phones on different versions refuse to play together. */
const val PROTOCOL_VERSION = 6
/** Most seats a lobby takes; each game has its own range within it (F1: up to 12). */
const val MAX_PLAYERS = 12
const val MAX_NAME_LENGTH = 20
const val MAX_TEXT_LENGTH = 100
const val JOIN_CODE_LENGTH = 4
private const val MAX_ID_LENGTH = 40
// Room for a Telephone chain with its drawings (F1d), still under Nearby's 32 KB per message.
private const val MAX_MESSAGE_BYTES = 20 * 1024
private const val MAX_GAME_ID_LENGTH = 12
private const val MAX_GAME_DATA_LENGTH = 16000
private const val MAX_OPTION = 9

data class Player(
    val id: String,
    val name: String,
    val ready: Boolean,
    val connected: Boolean,
    val isHost: Boolean,
)

enum class RejectReason { FULL, VERSION, REMOVED, WRONG_CODE, IN_GAME }

/** Everything phones say to each other, in the lobby and during a game. */
sealed interface Message {
    // Player's phone -> host
    /**
     * [token] is this phone's private rejoin key; the host never passes it on to other phones.
     * [code] is the join code read off the host's screen (may be empty when rejoining).
     */
    data class Hello(val version: Int, val token: String, val name: String, val code: String) : Message
    data class SetReady(val ready: Boolean) : Message
    data class Ping(val text: String) : Message
    /** A game move, in the game's own text form. The host checks it against the rules. */
    data class Move(val data: String) : Message

    // Host -> player's phone
    data class Welcome(val playerId: String) : Message
    data class Rejected(val reason: RejectReason) : Message
    /** [game] is the id of the game the host has picked; [option] its setting (e.g. difficulty). */
    data class Lobby(val players: List<Player>, val game: String = "", val option: Int = 0) : Message
    /** This phone's own view of the running game — never anyone else's. */
    data class Game(val game: String, val view: String) : Message
    /** The game is finished with; everyone is back in the lobby. */
    data object End : Message
    data class PingFrom(val fromName: String, val text: String) : Message
}

/** Removes control characters (which the wire format uses as separators) and trims. */
private fun clean(text: String, max: Int): String =
    text.filter { it >= ' ' && it != '\u007F' }.trim().take(max).trim()

fun cleanName(name: String): String = clean(name, MAX_NAME_LENGTH).ifEmpty { "Player" }

/**
 * Turns messages into bytes and back. Plain text, fields separated by an invisible
 * character. Anything malformed decodes to null and is ignored by the caller, so a
 * broken or hostile phone cannot crash the host.
 */
object Codec {
    private const val SEP = '\u001F'

    fun encode(message: Message): ByteArray {
        val fields: List<String> = when (message) {
            is Message.Hello -> listOf("H", message.version.toString(), clean(message.token, MAX_ID_LENGTH), cleanName(message.name), digits(message.code))
            is Message.SetReady -> listOf("R", flag(message.ready))
            is Message.Ping -> listOf("P", clean(message.text, MAX_TEXT_LENGTH))
            is Message.Welcome -> listOf("W", clean(message.playerId, MAX_ID_LENGTH))
            is Message.Rejected -> listOf("X", message.reason.name)
            is Message.Lobby -> listOf("L", message.players.size.toString()) + message.players.flatMap {
                listOf(clean(it.id, MAX_ID_LENGTH), cleanName(it.name), flag(it.ready), flag(it.connected), flag(it.isHost))
            } + gameId(message.game) + message.option.coerceIn(0, MAX_OPTION).toString()
            is Message.Move -> listOf("M", data(message.data))
            is Message.Game -> listOf("G", gameId(message.game), data(message.view))
            Message.End -> listOf("E")
            is Message.PingFrom -> listOf("Q", cleanName(message.fromName), clean(message.text, MAX_TEXT_LENGTH))
        }
        return fields.joinToString(SEP.toString()).toByteArray(Charsets.UTF_8)
    }

    fun decode(bytes: ByteArray): Message? {
        if (bytes.size > MAX_MESSAGE_BYTES) return null
        return try {
            parse(String(bytes, Charsets.UTF_8).split(SEP))
        } catch (e: RuntimeException) {
            null
        }
    }

    private fun parse(f: List<String>): Message? = when (f[0]) {
        "H" -> { size(f, 5); Message.Hello(f[1].toInt(), id(f[2]), name(f[3]), code(f[4])) }
        "R" -> { size(f, 2); Message.SetReady(bool(f[1])) }
        "P" -> { size(f, 2); Message.Ping(text(f[1])) }
        "W" -> { size(f, 2); Message.Welcome(id(f[1])) }
        "X" -> { size(f, 2); Message.Rejected(RejectReason.valueOf(f[1])) }
        "L" -> {
            val count = f[1].toInt()
            require(count in 0..MAX_PLAYERS)
            size(f, 4 + count * 5)
            Message.Lobby(List(count) { i ->
                val at = 2 + i * 5
                Player(id(f[at]), name(f[at + 1]), bool(f[at + 2]), bool(f[at + 3]), bool(f[at + 4]))
            }, checked(f[f.size - 2], gameId(f[f.size - 2])), f.last().toInt().also { require(it in 0..MAX_OPTION) })
        }
        "M" -> { size(f, 2); Message.Move(checked(f[1], data(f[1]))) }
        "G" -> { size(f, 3); require(f[1].isNotEmpty()); Message.Game(checked(f[1], gameId(f[1])), checked(f[2], data(f[2]))) }
        "E" -> { size(f, 1); Message.End }
        "Q" -> { size(f, 3); Message.PingFrom(name(f[1]), text(f[2])) }
        else -> null
    }

    private fun gameId(s: String) = s.filter { it in 'a'..'z' || it in '0'..'9' }.take(MAX_GAME_ID_LENGTH)
    private fun data(s: String) = s.filter { it in ' '..'~' }.take(MAX_GAME_DATA_LENGTH)
    private fun checked(s: String, cleaned: String): String { require(s == cleaned); return s }
    private fun digits(s: String) = s.filter { it in '0'..'9' }.take(JOIN_CODE_LENGTH)
    private fun code(s: String): String { require(s == digits(s)); return s }
    private fun flag(value: Boolean) = if (value) "1" else "0"
    private fun size(f: List<String>, expected: Int) = require(f.size == expected)
    private fun bool(s: String): Boolean = when (s) { "1" -> true; "0" -> false; else -> throw IllegalArgumentException() }
    private fun id(s: String): String { require(s.isNotBlank() && s.length <= MAX_ID_LENGTH && s == clean(s, MAX_ID_LENGTH)); return s }
    private fun name(s: String): String { require(s.isNotEmpty() && s == cleanName(s)); return s }
    private fun text(s: String): String { require(s == clean(s, MAX_TEXT_LENGTH)); return s }
}
