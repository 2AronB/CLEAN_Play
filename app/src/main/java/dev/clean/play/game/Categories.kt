package dev.clean.play.game

import kotlin.random.Random

/**
 * Categories (D-049): three rounds. Each round picks a letter and six categories ("A
 * fruit", "Something in a kitchen"). Everyone fills in an answer for each category,
 * starting with that letter, before the clock runs out (or until everyone taps Done).
 *
 * Then everyone sees every answer. An answer scores 1 point unless:
 * - it does not start with the letter (checked by the host, ignoring a leading a/an/the),
 * - someone else wrote the same answer for that category (both score nothing), or
 * - more than half of the other players vote it down ("that's not a fruit").
 * When everyone taps Next the points are added. Most points after three rounds wins.
 *
 * The one lobby setting is the time per round.
 *
 * Moves: "A:2:text" set answer 2 (empty clears it; sent as players type); "F" done
 * (any answer typed after it un-does it); "X:2:p3" vote p3's answer to category 2 down,
 * or take the vote back; "N" ready for the next round.
 *
 * Played in the browser only, the host too (no app screen).
 */
object Categories : GameType {
    override val id = "categories"
    override val title = "Categories"
    override val players = 2..12
    override val blurb = "One letter, six categories, two minutes. Score for answers nobody else thought of."

    const val ROUNDS = 3
    const val PER_ROUND = 6
    const val MAX_ANSWER = 30
    const val LETTERS = "ABCDEFGHJKLMNOPRSTW"

    override val options = listOf("90 s", "2 min", "3 min")
    override val defaultOption = 1
    override val optionLabel = "Time per round"
    private val seconds = listOf(90, 120, 180)
    fun secondsFor(option: Int): Int = seconds[option.coerceIn(seconds.indices)]

    override fun start(playerIds: List<String>, random: Random): GameState = start(playerIds, random, defaultOption)
    override fun start(playerIds: List<String>, random: Random, option: Int): GameState =
        CategoriesState(playerIds, random, secondsFor(option))

    fun clean(text: String): String =
        text.filter { it in ' '..'~' && it !in ";,=|" }
            .replace(Regex(" +"), " ")
            .trim()
            .take(MAX_ANSWER)
            .trim()

    /** Same matching as Herd: no case, articles, punctuation or plural s. */
    fun key(text: String): String = Herd.key(text)
}

enum class CategoriesPhase(val code: Char) { WRITE('W'), REVIEW('R'), DONE('D') }

/** How one answer counts at the review. */
enum class CategoriesMark(val code: Char) { OK('O'), LETTER('L'), SAME('S'), VOTED('X') }

class CategoriesState(playerIds: List<String>, random: Random, private val seconds: Int) : GameState {
    private val order = playerIds.toMutableList()
    private val letters: List<Char> = Categories.LETTERS.toList().shuffled(random).take(Categories.ROUNDS)
    private val lists: List<List<String>> = CategoriesLists.all.shuffled(random)
        .take(Categories.ROUNDS * Categories.PER_ROUND).chunked(Categories.PER_ROUND)

    private var round = 0
    private var phase = CategoriesPhase.WRITE
    private var leftMs = seconds * 1000L
    private val answers = mutableMapOf<String, Array<String>>()
    private val done = mutableSetOf<String>()

    /** Votes against an answer: (category, author) -> voters. */
    private val votes = mutableMapOf<Pair<Int, String>, MutableSet<String>>()
    private val next = mutableSetOf<String>()
    private val scores = playerIds.associateWith { 0 }.toMutableMap()

    init {
        require(playerIds.size in Categories.players && playerIds.distinct().size == playerIds.size)
        require(CategoriesLists.all.size >= Categories.ROUNDS * Categories.PER_ROUND)
    }

    override val over: Boolean get() = phase == CategoriesPhase.DONE
    private val letter: Char get() = letters[round]

    private fun answer(id: String, category: Int): String = answers[id]?.get(category).orEmpty()

    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in order) return false
        return when {
            move.startsWith("A:") -> {
                val parts = move.removePrefix("A:").split(':', limit = 2)
                val index = parts[0].toIntOrNull()
                if (phase != CategoriesPhase.WRITE || parts.size != 2 || index == null || index !in 0 until Categories.PER_ROUND) return false
                val mine = answers.getOrPut(playerId) { Array(Categories.PER_ROUND) { "" } }
                mine[index] = Categories.clean(parts[1])
                done -= playerId
                true
            }
            move == "F" -> {
                if (phase != CategoriesPhase.WRITE) return false
                done += playerId
                if (done.containsAll(order)) review()
                true
            }
            move.startsWith("X:") -> {
                val parts = move.removePrefix("X:").split(':')
                val index = parts.getOrNull(0)?.toIntOrNull()
                val author = parts.getOrNull(1)
                if (phase != CategoriesPhase.REVIEW || parts.size != 2 || index == null || author == null) return false
                if (author == playerId || author !in order || index !in 0 until Categories.PER_ROUND) return false
                if (!startsRight(answer(author, index))) return false
                val voters = votes.getOrPut(index to author) { mutableSetOf() }
                if (!voters.remove(playerId)) voters += playerId
                true
            }
            move == "N" -> {
                if (phase != CategoriesPhase.REVIEW) return false
                next += playerId
                if (next.containsAll(order)) advance()
                true
            }
            else -> false
        }
    }

    private fun startsRight(text: String): Boolean = Categories.key(text).firstOrNull() == letter.lowercaseChar()

    private fun voted(index: Int, author: String): Boolean {
        val against = votes[index to author]?.count { it in order } ?: 0
        return against * 2 > order.size - 1
    }

    /** The mark of each non-empty answer to [index], in seat order. */
    private fun marks(index: Int): List<Triple<String, String, CategoriesMark>> {
        val written = order.mapNotNull { id -> answer(id, index).takeIf { it.isNotEmpty() }?.let { id to it } }
        val counts = written.filter { startsRight(it.second) }.groupingBy { Categories.key(it.second) }.eachCount()
        return written.map { (id, text) ->
            val mark = when {
                !startsRight(text) -> CategoriesMark.LETTER
                voted(index, id) -> CategoriesMark.VOTED
                counts.getValue(Categories.key(text)) > 1 -> CategoriesMark.SAME
                else -> CategoriesMark.OK
            }
            Triple(id, text, mark)
        }
    }

    private fun gained(): Map<String, Int> {
        val points = order.associateWith { 0 }.toMutableMap()
        for (i in 0 until Categories.PER_ROUND) {
            marks(i).filter { it.third == CategoriesMark.OK }.forEach { points[it.first] = points.getValue(it.first) + 1 }
        }
        return points
    }

    private fun review() {
        phase = CategoriesPhase.REVIEW
        leftMs = 0
    }

    private fun advance() {
        gained().forEach { (id, points) -> scores[id] = scores.getValue(id) + points }
        answers.clear()
        done.clear()
        votes.clear()
        next.clear()
        if (round + 1 >= letters.size) {
            phase = CategoriesPhase.DONE
        } else {
            round++
            phase = CategoriesPhase.WRITE
            leftMs = seconds * 1000L
        }
    }

    override fun tick(ms: Long): Boolean {
        if (phase != CategoriesPhase.WRITE || ms <= 0) return false
        val before = secondsLeft()
        leftMs -= ms
        if (leftMs <= 0) {
            review()
            return true
        }
        return secondsLeft() != before
    }

    private fun secondsLeft(): Int = ((leftMs + 999) / 1000).toInt()

    override fun remove(playerId: String): Boolean {
        if (playerId !in order || over) return true
        if (order.size - 1 < Categories.players.first) return false
        order -= playerId
        scores.remove(playerId)
        answers.remove(playerId)
        done -= playerId
        next -= playerId
        votes.keys.removeAll { it.second == playerId }
        votes.values.forEach { it -= playerId }
        when (phase) {
            CategoriesPhase.WRITE -> if (done.isNotEmpty() && done.containsAll(order)) review()
            CategoriesPhase.REVIEW -> if (next.containsAll(order)) advance()
            CategoriesPhase.DONE -> Unit
        }
        return true
    }

    override fun view(playerId: String): String {
        val review = phase == CategoriesPhase.REVIEW
        val points = if (review) gained() else emptyMap()
        return CategoriesView(
            phase = phase,
            round = round,
            rounds = letters.size,
            letter = letter,
            categories = lists[round],
            order = order.toList(),
            secondsLeft = if (phase == CategoriesPhase.WRITE) secondsLeft() else 0,
            seconds = seconds,
            done = if (phase == CategoriesPhase.WRITE) order.filter { it in done } else emptyList(),
            mine = List(Categories.PER_ROUND) { answer(playerId, it) },
            board = if (review) List(Categories.PER_ROUND) { i ->
                marks(i).map { (id, text, mark) -> CategoriesEntry(id, text, mark, votes[i to id]?.count { it in order } ?: 0) }
            } else emptyList(),
            myVotes = if (review) votes.filter { playerId in it.value }.keys.map { it.first to it.second } else emptyList(),
            gained = order.filter { it in points }.map { it to points.getValue(it) },
            scores = order.map { it to scores.getValue(it) },
            next = order.filter { it in next },
        ).encode()
    }

    // For tests only.
    internal val currentPhase: CategoriesPhase get() = phase
    internal val currentLetter: Char get() = letter
    internal fun scoreOf(id: String): Int = scores.getValue(id)
}

data class CategoriesEntry(val id: String, val text: String, val mark: CategoriesMark, val votes: Int)

/**
 * What one phone is told. Answers and categories never hold ";" "," "=" or "|".
 * Lists are joined with ",", the six categories and answers with "|".
 */
data class CategoriesView(
    val phase: CategoriesPhase,
    val round: Int,
    val rounds: Int,
    val letter: Char,
    val categories: List<String>,
    val order: List<String>,
    val secondsLeft: Int,
    /** The whole time per round, for the clock bar. */
    val seconds: Int,
    /** Who has tapped Done (while writing). */
    val done: List<String>,
    /** This player's six answers ("" for blank). */
    val mine: List<String>,
    /** At the review only: every non-empty answer to each category, with its mark. */
    val board: List<List<CategoriesEntry>>,
    /** At the review: the answers this player voted down, as (category, author). */
    val myVotes: List<Pair<Int, String>>,
    /** At the review: points each player would earn this round as things stand. */
    val gained: List<Pair<String, Int>>,
    val scores: List<Pair<String, Int>>,
    val next: List<String>,
) {
    fun encode(): String = listOf(
        phase.code.toString(),
        round.toString(),
        rounds.toString(),
        letter.toString(),
        categories.joinToString("|"),
        order.joinToString(","),
        secondsLeft.toString(),
        seconds.toString(),
        done.joinToString(","),
        mine.joinToString("|"),
        board.joinToString("|") { row -> row.joinToString(",") { "${it.id}=${it.text}=${it.mark.code}=${it.votes}" } },
        myVotes.joinToString(",") { "${it.first}:${it.second}" },
        gained.joinToString(",") { "${it.first}=${it.second}" },
        scores.joinToString(",") { "${it.first}=${it.second}" },
        next.joinToString(","),
    ).joinToString(";")

    companion object {
        const val FIELDS = 15

        fun decode(text: String): CategoriesView? = try {
            val f = text.split(';')
            require(f.size == FIELDS)
            fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',')
            fun pairs(s: String) = list(s).map { it.split('=').let { p -> require(p.size == 2); p[0] to p[1].toInt() } }
            CategoriesView(
                phase = CategoriesPhase.entries.first { it.code == f[0].single() },
                round = f[1].toInt(),
                rounds = f[2].toInt(),
                letter = f[3].single(),
                categories = f[4].split('|'),
                order = list(f[5]),
                secondsLeft = f[6].toInt(),
                seconds = f[7].toInt(),
                done = list(f[8]),
                mine = f[9].split('|'),
                board = if (f[10].isEmpty()) emptyList() else f[10].split('|').map { row ->
                    list(row).map { e ->
                        val p = e.split('=')
                        require(p.size == 4)
                        CategoriesEntry(p[0], p[1], CategoriesMark.entries.first { it.code == p[2].single() }, p[3].toInt())
                    }
                },
                myVotes = list(f[11]).map { it.split(':').let { p -> require(p.size == 2); p[0].toInt() to p[1] } },
                gained = pairs(f[12]),
                scores = pairs(f[13]),
                next = list(f[14]),
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
