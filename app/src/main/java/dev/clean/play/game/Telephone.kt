package dev.clean.play.game

import kotlin.random.Random

/**
 * Telephone (F1, D-043): everyone writes a short phrase. Each phrase then passes round the
 * table: the next player draws it, the next describes that drawing in words, the next
 * draws that, and so on. Nobody sees more than the one step before theirs. At the end
 * each chain is revealed step by step by the person who started it.
 *
 * Every step, every player works on a different chain at the same time; the step ends
 * when everyone has handed theirs in.
 *
 * Moves: "T:<text>" a phrase or description; "D:<strokes>" a drawing; "N" (the chain's
 * starter, during the reveal) shows the next step, then the next chain.
 *
 * A drawing is strokes joined by "."; each point is four characters: x then y, each
 * 0..4095 as two characters of [DIGITS]. Played in the browser only, the host too.
 */
object Telephone : GameType {
    override val id = "telephone"
    override val title = "Telephone"
    override val players = 4..12
    override val blurb = "Write, draw, describe, draw... then watch every phrase go wrong."
    override val webOnly = true

    /** Longest chain, so a big table is not a two-hour game. */
    const val MAX_STEPS = 8
    const val MAX_TEXT = 60
    const val MAX_DRAWING = 3000
    const val DIGITS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    /** Keeps what a phone may type: printable ASCII without the view's separators. */
    fun cleanText(text: String): String =
        text.filter { it in ' '..'~' && it != ';' && it != '|' }.trim().replace(Regex(" +"), " ").take(MAX_TEXT)

    fun validDrawing(strokes: String): Boolean =
        strokes.isNotEmpty() && strokes.length <= MAX_DRAWING &&
            strokes.split('.').all { it.isNotEmpty() && it.length % 4 == 0 && it.all { c -> c in DIGITS } }

    override fun start(playerIds: List<String>, random: Random): GameState = TelephoneState(playerIds, random)
}

enum class TelephonePhase(val code: Char) { PLAY('P'), REVEAL('R'), DONE('D') }

class TelephoneState(playerIds: List<String>, random: Random) : GameState {
    /** Seating order, shuffled so chains do not always pass to the same neighbour. */
    private val order = playerIds.shuffled(random).toMutableList()
    private val steps = minOf(order.size, Telephone.MAX_STEPS)

    /** One chain per starting player: entries in step order, "T:..." or "D:...". */
    private val chains = order.associateWith { mutableListOf<String>() }.toMutableMap()
    private val chainOrder = order.toMutableList()

    private var step = 0
    private var phase = TelephonePhase.PLAY
    private var shownChain = 0
    private var shownSteps = 1

    init {
        require(playerIds.size in Telephone.players && playerIds.distinct().size == playerIds.size)
    }

    override val over: Boolean get() = phase == TelephonePhase.DONE

    /** The chain [playerId] works on at the current step: the one started [step] seats before them. */
    private fun chainFor(playerId: String): String {
        val seat = order.indexOf(playerId)
        return chainOrder[(seat - step).mod(chainOrder.size)]
    }

    private fun drawingStep(s: Int) = s % 2 == 1
    private fun done(playerId: String) = chains.getValue(chainFor(playerId)).size > step

    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in order) return false
        return when (phase) {
            TelephonePhase.PLAY -> {
                if (done(playerId)) return false
                val entry = when {
                    drawingStep(step) && move.startsWith("D:") -> move.removePrefix("D:").takeIf(Telephone::validDrawing)?.let { "D:$it" }
                    !drawingStep(step) && move.startsWith("T:") -> Telephone.cleanText(move.removePrefix("T:")).takeIf { it.isNotEmpty() }?.let { "T:$it" }
                    else -> null
                } ?: return false
                chains.getValue(chainFor(playerId)) += entry
                if (order.all(::done)) nextStep()
                true
            }
            TelephonePhase.REVEAL -> {
                if (move != "N" || playerId != revealer()) return false
                val length = chains.getValue(chainOrder[shownChain]).size
                when {
                    shownSteps < length -> shownSteps++
                    shownChain + 1 < chainOrder.size -> { shownChain++; shownSteps = 1 }
                    else -> phase = TelephonePhase.DONE
                }
                true
            }
            TelephonePhase.DONE -> false
        }
    }

    private fun nextStep() {
        step++
        if (step >= steps) phase = TelephonePhase.REVEAL
    }

    /** The chain's starter shows it; if they have left, the next player in the seating does. */
    private fun revealer(): String = chainOrder[shownChain].takeIf { it in order } ?: order[shownChain % order.size]

    override fun remove(playerId: String): Boolean {
        if (playerId !in order || over) return true
        if (order.size - 1 < Telephone.players.first) return false
        if (phase == TelephonePhase.PLAY) {
            // Mid-round, the chains no longer line up with the seats: the game stops.
            return false
        }
        order -= playerId
        return true
    }

    override fun view(playerId: String): String {
        val mine = if (phase == TelephonePhase.PLAY) chains.getValue(chainFor(playerId)) else null
        return TelephoneView(
            phase = phase,
            step = step,
            steps = steps,
            order = order.toList(),
            waitingFor = if (phase == TelephonePhase.PLAY) order.filterNot(::done) else emptyList(),
            // While playing: only the one entry before yours (nothing at the first step).
            prompt = mine?.takeIf { step > 0 && it.size >= step }?.get(step - 1).orEmpty(),
            handedIn = phase == TelephonePhase.PLAY && done(playerId),
            chainStarter = if (phase == TelephonePhase.REVEAL) chainOrder[shownChain] else "",
            chainIndex = shownChain,
            chains = chainOrder.size,
            revealer = if (phase == TelephonePhase.REVEAL) revealer() else "",
            shown = if (phase == TelephonePhase.REVEAL) chains.getValue(chainOrder[shownChain]).take(shownSteps).mapIndexed { i, entry ->
                // Who made each entry: the player that many seats after the starter.
                val starterSeat = chainOrder.indexOf(chainOrder[shownChain])
                chainOrder[(starterSeat + i) % chainOrder.size] to entry
            } else emptyList(),
            chainLength = if (phase == TelephonePhase.REVEAL) chains.getValue(chainOrder[shownChain]).size else 0,
        ).encode()
    }

    // For tests only.
    internal fun chainOf(starter: String): List<String> = chains.getValue(starter).toList()
    internal val seating: List<String> get() = order.toList()
    internal val currentStep: Int get() = step
    internal val currentPhase: TelephonePhase get() = phase
}

/** What one phone is told. Entries are "T:text" or "D:strokes"; neither contains ";" or "|". */
data class TelephoneView(
    val phase: TelephonePhase,
    val step: Int,
    val steps: Int,
    val order: List<String>,
    val waitingFor: List<String>,
    /** The entry to draw or describe; empty on the first step. */
    val prompt: String,
    val handedIn: Boolean,
    val chainStarter: String,
    val chainIndex: Int,
    val chains: Int,
    /** Who may show the next step. */
    val revealer: String,
    /** Author and entry, as far as the chain has been shown. */
    val shown: List<Pair<String, String>>,
    val chainLength: Int,
) {
    fun encode(): String = listOf(
        phase.code.toString(),
        step.toString(),
        steps.toString(),
        order.joinToString(","),
        waitingFor.joinToString(","),
        prompt,
        if (handedIn) "1" else "0",
        chainStarter,
        chainIndex.toString(),
        chains.toString(),
        revealer,
        shown.joinToString("|") { "${it.first}=${it.second}" },
        chainLength.toString(),
    ).joinToString(";")

    companion object {
        fun decode(text: String): TelephoneView? = try {
            val f = text.split(';')
            require(f.size == 13)
            fun list(s: String) = if (s.isEmpty()) emptyList() else s.split(',')
            TelephoneView(
                phase = TelephonePhase.entries.first { it.code == f[0].single() },
                step = f[1].toInt(),
                steps = f[2].toInt(),
                order = list(f[3]),
                waitingFor = list(f[4]),
                prompt = f[5],
                handedIn = f[6] == "1",
                chainStarter = f[7],
                chainIndex = f[8].toInt(),
                chains = f[9].toInt(),
                revealer = f[10],
                shown = if (f[11].isEmpty()) emptyList() else f[11].split('|').map { it.substringBefore('=') to it.substringAfter('=') },
                chainLength = f[12].toInt(),
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
