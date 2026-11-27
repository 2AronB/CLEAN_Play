package dev.clean.play.game

import kotlin.random.Random

/**
 * CLEAN Defuse (R-007, D-016, D-017, D-034). A cooperative mission: every phone shows one
 * panel of a device plus rules for *other* players' panels, so nobody can solve their own
 * panel without being talked through it. A shared clock and two shared mistakes.
 *
 * How it grows with the table (D-017):
 * - 2 players: each holds the other's rules; a joint final step (turning keys in order).
 * - 3–4: rules also depend on other people's lamps and on a serial code held in pieces.
 * - 5–8: each panel's rules are split between two or three phones, and part-way through
 *   a lamp somewhere starts flashing, which changes a rule on a switches panel.
 *
 * Moves: "C2" cut wire 2, "T1" toggle switch 1, "L" lock the switches in, "Pc" press
 * symbol c, "K" turn my key. Positions count from 0 on the wire.
 */
object Defuse : GameType {
    override val id = "defuse"
    override val title = "CLEAN Defuse"
    override val players = 2..8
    override val blurb = "Everyone has a panel of the device and someone else's instructions. Talk fast."
    override val options = listOf("Easy", "Normal", "Hard")
    override val defaultOption = 1
    /** Played on the page only (D-045): the host through the page inside the app, everyone else in a browser. */
    override val webOnly = true

    const val MAX_MISTAKES = 2
    val KEYS = listOf("KESTREL", "MARLIN", "OTTER", "HERON", "LYNX", "BISON", "VIPER", "MOTH")
    internal const val SERIAL_CHARS = "ACEHKMRTX2345679"

    /** Seconds on the clock. Bigger tables get a little more, but nowhere near in proportion. */
    fun seconds(players: Int, option: Int): Int = listOf(360, 300, 240)[option.coerceIn(0, 2)] + 15 * (players - 4).coerceAtLeast(0)

    override fun start(playerIds: List<String>, random: Random): GameState = start(playerIds, random, defaultOption)

    override fun start(playerIds: List<String>, random: Random, option: Int): GameState =
        DefuseState(playerIds, Random(random.nextLong()), Random(random.nextLong()), option.coerceIn(0, 2))
}

/** Colour names are the same on every phone and in both display modes (D-019). */
enum class Hue(val label: String) {
    RED("red"), BLUE("blue"), YELLOW("yellow"), GREEN("green"), WHITE("white"), PURPLE("purple");

    val code: Char get() = '0' + ordinal

    companion object { fun of(c: Char): Hue = entries[c - '0'] }
}

enum class Sym(val glyph: String, val label: String) {
    // Plain shapes on purpose: phones draw these the same way, never as colour emoji.
    STAR("★", "star"), TRIANGLE("▲", "triangle"), SQUARE("■", "square"), CIRCLE("●", "circle"),
    DIAMOND("◆", "diamond"), RING("○", "ring"), MOON("☾", "moon"), NOTE("♪", "note"),
    CROSS("✚", "cross"), CROWN("♛", "crown"), KNIGHT("♞", "horse"), FLAG("⚑", "flag");

    val code: Char get() = 'a' + ordinal
    val text: String get() = "$glyph $label"

    companion object { fun of(c: Char): Sym = entries[c - 'a'] }
}

enum class Kind(val code: Char, val label: String) {
    WIRES('W', "Wires"), SWITCHES('S', "Switches"), SYMBOLS('Y', "Symbols");

    companion object { fun of(c: Char): Kind = entries.first { it.code == c } }
}

/** Things that are true around the table rather than on one panel. */
class Facts(val lamps: Map<String, Hue> = emptyMap(), val serial: String = "", val flashing: Boolean = false)

/** The "if" part of a rule. [row] is the panel's wire colours or light colours. */
sealed interface Cond {
    data class Count(val hue: Hue, val n: Int) : Cond
    data class At(val pos: Int, val hue: Hue) : Cond
    data class Lamp(val seat: String, val hue: Hue) : Cond
    data class AnyLamp(val hue: Hue) : Cond
    data class SerialHas(val ch: Char) : Cond
    data object SerialOdd : Cond
    data object Flashing : Cond
    /** Was about a player who has since been removed; its answer is frozen. */
    data class Const(val value: Boolean) : Cond

    fun holds(row: List<Hue>, facts: Facts): Boolean = when (this) {
        is Count -> row.count { it == hue } == n
        is At -> row.getOrNull(pos) == hue
        is Lamp -> facts.lamps[seat] == hue
        is AnyLamp -> hue in facts.lamps.values
        is SerialHas -> ch in facts.serial
        SerialOdd -> facts.serial.lastOrNull()?.digitToIntOrNull()?.let { it % 2 == 1 } == true
        Flashing -> facts.flashing
        is Const -> value
    }

    fun encode(): String = when (this) {
        is Count -> "c${hue.code}$n"
        is At -> "a$pos${hue.code}"
        is Lamp -> "l${hue.code}$seat"
        is AnyLamp -> "y${hue.code}"
        is SerialHas -> "s$ch"
        SerialOdd -> "o"
        Flashing -> "f"
        is Const -> if (value) "k1" else "k0"
    }

    /** [noun] is "wire" or "light"; [whose] turns a seat id into "Ben's" or "your". */
    fun text(noun: String, whose: (String) -> String): String = when (this) {
        is Count -> when (n) {
            0 -> "the panel has no ${hue.label} ${noun}s"
            1 -> "the panel has exactly 1 ${hue.label} $noun"
            else -> "the panel has exactly $n ${hue.label} ${noun}s"
        }
        is At -> "$noun ${pos + 1} is ${hue.label}"
        is Lamp -> "${whose(seat)} lamp is ${hue.label}"
        is AnyLamp -> "anyone at the table has a ${hue.label} lamp"
        is SerialHas -> "the serial code contains $ch"
        SerialOdd -> "the serial code ends in an odd number"
        Flashing -> "any lamp at the table is flashing"
        is Const -> if (value) "(always true)" else "(never true)"
    }

    companion object {
        fun decode(s: String): Cond = when (s[0]) {
            'c' -> Count(Hue.of(s[1]), s.drop(2).toInt())
            'a' -> { require(s.length == 3); At(s[1].digitToInt(), Hue.of(s[2])) }
            'l' -> { require(s.length > 2); Lamp(s.drop(2), Hue.of(s[1])) }
            'y' -> { require(s.length == 2); AnyLamp(Hue.of(s[1])) }
            's' -> { require(s.length == 2); SerialHas(s[1]) }
            'o' -> SerialOdd
            'f' -> Flashing
            'k' -> Const(s == "k1")
            else -> throw IllegalArgumentException()
        }
    }
}

/** Which wire a rule points at. "First" and "last" always count cut wires too. */
sealed interface Target {
    data class Pos(val index: Int) : Target
    data class First(val hue: Hue) : Target
    data class Last(val hue: Hue) : Target

    fun find(row: List<Hue>): Int? = when (this) {
        is Pos -> index.takeIf { it in row.indices }
        is First -> row.indexOf(hue).takeIf { it >= 0 }
        is Last -> row.lastIndexOf(hue).takeIf { it >= 0 }
    }

    fun encode(): String = when (this) {
        is Pos -> "p$index"
        is First -> "f${hue.code}"
        is Last -> "e${hue.code}"
    }

    val text: String
        get() = when (this) {
            is Pos -> "wire ${index + 1}"
            is First -> "the first ${hue.label} wire"
            is Last -> "the last ${hue.label} wire"
        }

    companion object {
        fun decode(s: String): Target {
            require(s.length == 2)
            return when (s[0]) {
                'p' -> Pos(s[1].digitToInt())
                'f' -> First(Hue.of(s[1]))
                'e' -> Last(Hue.of(s[1]))
                else -> throw IllegalArgumentException()
            }
        }
    }
}

/** One fact about the order symbols are pressed in. */
sealed interface Clue {
    data class First(val sym: Sym) : Clue
    data class Last(val sym: Sym) : Clue
    data class Before(val a: Sym, val b: Sym) : Clue
    data class Next(val a: Sym, val b: Sym) : Clue

    fun fits(order: List<Sym>): Boolean = when (this) {
        is First -> order.firstOrNull() == sym
        is Last -> order.lastOrNull() == sym
        is Before -> a in order && b in order && order.indexOf(a) < order.indexOf(b)
        is Next -> a in order && order.indexOf(b) == order.indexOf(a) + 1
    }

    fun encode(): String = when (this) {
        is First -> "1${sym.code}"
        is Last -> "9${sym.code}"
        is Before -> "b${a.code}${b.code}"
        is Next -> "n${a.code}${b.code}"
    }

    val text: String
        get() = when (this) {
            is First -> "Press ${sym.text} first."
            is Last -> "Press ${sym.text} last."
            is Before -> "Press ${a.text} some time before ${b.text}."
            is Next -> "Press ${b.text} straight after ${a.text}."
        }

    companion object {
        fun decode(s: String): Clue = when (s[0]) {
            '1' -> { require(s.length == 2); First(Sym.of(s[1])) }
            '9' -> { require(s.length == 2); Last(Sym.of(s[1])) }
            'b' -> { require(s.length == 3); Before(Sym.of(s[1]), Sym.of(s[2])) }
            'n' -> { require(s.length == 3); Next(Sym.of(s[1]), Sym.of(s[2])) }
            else -> throw IllegalArgumentException()
        }
    }
}

/** One numbered rule for a panel. A panel's rules may be spread over several phones. */
sealed interface Line {
    /** Wires: the n-th Cut line says which wire is the n-th cut. */
    data class Cut(val cond: Cond, val yes: Target, val no: Target) : Line
    /** Switches: every switch under one of these light colours goes up (or down). */
    data class Under(val hues: List<Hue>, val up: Boolean) : Line
    /** Switches, applied after the lines above it: one switch is set by a condition. */
    data class Flip(val cond: Cond, val index: Int, val up: Boolean) : Line
    /** Symbols that must not be pressed at all. */
    data class Skip(val syms: List<Sym>) : Line
    data class Order(val clue: Clue) : Line
    data class Either(val cond: Cond, val yes: Clue, val no: Clue) : Line

    fun mapCond(change: (Cond) -> Cond): Line = when (this) {
        is Cut -> copy(cond = change(cond))
        is Flip -> copy(cond = change(cond))
        is Either -> copy(cond = change(cond))
        else -> this
    }

    fun encode(): String = when (this) {
        is Cut -> "C.${cond.encode()}.${yes.encode()}.${no.encode()}"
        is Under -> "U.${hues.map { it.code }.joinToString("")}.${if (up) 1 else 0}"
        is Flip -> "F.${cond.encode()}.$index.${if (up) 1 else 0}"
        is Skip -> "N.${syms.map { it.code }.joinToString("")}"
        is Order -> "O.${clue.encode()}"
        is Either -> "E.${cond.encode()}.${yes.encode()}.${no.encode()}"
    }

    /** The rule in words. Colour and symbol names never depend on a phone's display mode. */
    fun text(whose: (String) -> String): String = when (this) {
        is Cut -> when (cond) {
            is Cond.Const -> "Cut ${(if (cond.value) yes else no).text}."
            else -> "If ${cond.text("wire", whose)}, cut ${yes.text}. Otherwise cut ${no.text}."
        }
        is Under -> "Switches under ${hues.joinToString(" or ") { it.label }} lights go ${dir(up)}."
        is Flip -> when (cond) {
            is Cond.Const -> "Then switch ${index + 1} goes ${dir(cond.value == up)}."
            else -> "Then, if ${cond.text("light", whose)}, switch ${index + 1} goes ${dir(up)}. Otherwise it goes ${dir(!up)}."
        }
        is Skip -> "Never press ${syms.joinToString(" or ") { it.text }}."
        is Order -> clue.text
        is Either -> when (cond) {
            is Cond.Const -> (if (cond.value) yes else no).text
            else -> "If ${cond.text("", whose)}: ${yes.text} Otherwise: ${no.text}"
        }
    }

    companion object {
        private fun dir(up: Boolean) = if (up) "UP" else "DOWN"
        private fun bit(s: String): Boolean = when (s) { "1" -> true; "0" -> false; else -> throw IllegalArgumentException() }

        fun decode(s: String): Line {
            val f = s.split('.')
            return when (f[0]) {
                "C" -> { require(f.size == 4); Cut(Cond.decode(f[1]), Target.decode(f[2]), Target.decode(f[3])) }
                "U" -> { require(f.size == 3); Under(f[1].map { Hue.of(it) }, bit(f[2])) }
                "F" -> { require(f.size == 4); Flip(Cond.decode(f[1]), f[2].toInt(), bit(f[3])) }
                "N" -> { require(f.size == 2); Skip(f[1].map { Sym.of(it) }) }
                "O" -> { require(f.size == 2); Order(Clue.decode(f[1])) }
                "E" -> { require(f.size == 4); Either(Cond.decode(f[1]), Clue.decode(f[2]), Clue.decode(f[3])) }
                else -> throw IllegalArgumentException()
            }
        }
    }
}

/** Works out what a panel's rules ask for. Used by the host to judge moves, and by tests. */
object DefuseRules {
    /** The wires to cut, in order. Null where a rule points at a wire that is not there. */
    fun cuts(row: List<Hue>, lines: List<Line>, facts: Facts): List<Int?> =
        lines.filterIsInstance<Line.Cut>().map { (if (it.cond.holds(row, facts)) it.yes else it.no).find(row) }

    /** Where every switch must be (true = up) when the panel is locked in. */
    fun switches(row: List<Hue>, lines: List<Line>, facts: Facts): List<Boolean> {
        val out = MutableList(row.size) { false }
        lines.forEach { line ->
            when (line) {
                is Line.Under -> row.forEachIndexed { i, hue -> if (hue in line.hues) out[i] = line.up }
                is Line.Flip -> if (line.index in out.indices) out[line.index] = line.cond.holds(row, facts) == line.up
                else -> Unit
            }
        }
        return out
    }

    /** Every press order the rules allow. A well-made panel has exactly one. */
    fun orders(grid: List<Sym>, lines: List<Line>, facts: Facts): List<List<Sym>> {
        val press = grid - lines.filterIsInstance<Line.Skip>().flatMap { it.syms }.toSet()
        val clues = lines.mapNotNull {
            when (it) {
                is Line.Order -> it.clue
                is Line.Either -> if (it.cond.holds(emptyList(), facts)) it.yes else it.no
                else -> null
            }
        }
        return permutations(press).filter { order -> clues.all { it.fits(order) } }
    }

    private fun permutations(items: List<Sym>): List<List<Sym>> =
        if (items.size <= 1) listOf(items) else items.flatMap { head -> permutations(items - head).map { listOf(head) + it } }
}

/**
 * One mission in progress. [layout] decides what every panel looks like; [random] decides
 * the rules and who holds them. They are separate so a test can show that the same panel
 * has different answers under different rules.
 */
class DefuseState internal constructor(
    playerIds: List<String>,
    layout: Random,
    private val random: Random,
    val option: Int,
) : GameState {
    private class Panel(val kind: Kind, val row: List<Hue>, val grid: List<Sym>, start: List<Boolean>) {
        var lines: List<Line> = emptyList()
        /** Who holds each line, by position. Never the panel's own player. */
        var holders = mutableListOf<String>()
        val cut = mutableListOf<Int>()
        val set = start.toMutableList()
        val pressed = mutableListOf<Sym>()
        var solved = false
    }

    private val seats = playerIds.toMutableList()
    private val panels = mutableMapOf<String, Panel>()
    private val lamps = mutableMapOf<String, Hue>()
    private val keys: Map<String, Int>
    private var serial = ""
    private var serialHolders = mutableListOf<String>()
    private var flasher: String? = null
    private var flashAt = 0L
    private var flashing = false
    private var keyOrder = listOf<String>()
    private var keyClue = mapOf<String, Int>()
    private var turned = 0
    private var phase = DefuseView.Phase.PLAY
    private var leftMs: Long
    private var elapsed = 0L
    private var mistakes = 0
    private var last = ""

    init {
        require(playerIds.size in Defuse.players && playerIds.distinct().size == playerIds.size)
        val n = seats.size
        leftMs = Defuse.seconds(n, option) * 1000L

        // What the device looks like.
        val ring = playerIds.shuffled(layout)
        val kinds = Kind.entries.shuffled(layout)
        ring.forEachIndexed { i, id ->
            panels[id] = when (kinds[i % kinds.size]) {
                Kind.WIRES -> Panel(Kind.WIRES, List(4 + option) { Hue.entries.random(layout) }, emptyList(), emptyList())
                Kind.SWITCHES -> {
                    val palette = Hue.entries.shuffled(layout).take(3)
                    var row: List<Hue>
                    do row = List(4 + option) { palette.random(layout) } while (row.distinct().size < 2)
                    Panel(Kind.SWITCHES, row, emptyList(), List(row.size) { layout.nextBoolean() })
                }
                Kind.SYMBOLS -> Panel(Kind.SYMBOLS, emptyList(), Sym.entries.shuffled(layout).take(if (option == 2) 9 else 6), emptyList())
            }
        }
        keys = ring.zip(Defuse.KEYS.indices.shuffled(layout)).toMap()
        if (n >= 3) {
            ring.forEach { lamps[it] = Hue.entries.random(layout) }
            serial = (1..5).map { Defuse.SERIAL_CHARS.random(layout) }.joinToString("") + "123456789".random(layout)
        }

        // The rules, and who holds them.
        if (n >= 3) serialHolders = ring.shuffled(random).take(3).toMutableList()
        if (n >= 5) {
            flasher = ring.random(random)
            flashAt = leftMs * random.nextInt(20, 46) / 100
        }
        val spread = if (n >= 7) 3 else if (n >= 5) 2 else 1
        ring.forEachIndexed { i, owner ->
            val panel = panels.getValue(owner)
            val holders = (1..spread).map { ring[(i + it) % n] }
            panel.lines = makeLines(panel, owner, holders)
            panel.holders = panel.lines.indices.map { holders[it % holders.size] }.toMutableList()
        }
        dealKeys()
    }

    override val over: Boolean get() = phase != DefuseView.Phase.PLAY && phase != DefuseView.Phase.JOINT

    private val cross: Boolean get() = serial.isNotEmpty()
    private fun facts() = Facts(lamps, serial, flashing)

    private fun tableCond(owner: String, holders: List<String>): Cond {
        val others = seats.filter { it != owner && it !in holders }.ifEmpty { seats.filter { it != owner } }
        return when (random.nextInt(4)) {
            0 -> others.random(random).let { Cond.Lamp(it, if (random.nextBoolean()) lamps.getValue(it) else Hue.entries.random(random)) }
            1 -> Cond.AnyLamp(if (random.nextBoolean()) lamps.values.random(random) else Hue.entries.random(random))
            2 -> Cond.SerialHas(if (random.nextBoolean()) serial.random(random) else Defuse.SERIAL_CHARS.random(random))
            else -> Cond.SerialOdd
        }
    }

    private fun localCond(row: List<Hue>): Cond =
        if (random.nextBoolean()) {
            val hue = Hue.entries.random(random)
            val actual = row.count { it == hue }
            Cond.Count(hue, if (random.nextBoolean()) actual else (actual + if (random.nextBoolean()) 1 else -1).coerceAtLeast(0))
        } else {
            val pos = random.nextInt(row.size)
            Cond.At(pos, if (random.nextBoolean()) row[pos] else Hue.entries.random(random))
        }

    /** With three or more players, the first condition on every panel needs the wider table. */
    private fun cond(row: List<Hue>, owner: String, holders: List<String>, first: Boolean): Cond =
        if (cross && (first || random.nextBoolean())) tableCond(owner, holders) else localCond(row)

    private fun describe(row: List<Hue>, wire: Int): Target {
        val byColour = listOfNotNull(
            Target.First(row[wire]).takeIf { row.indexOf(row[wire]) == wire },
            Target.Last(row[wire]).takeIf { row.lastIndexOf(row[wire]) == wire },
        )
        return if (byColour.isEmpty() || random.nextInt(3) == 0) Target.Pos(wire) else byColour.random(random)
    }

    private fun makeLines(panel: Panel, owner: String, holders: List<String>): List<Line> = when (panel.kind) {
        Kind.WIRES -> {
            // Each cut is a different wire, so the cuts can always be made in order.
            val wires = panel.row.indices.shuffled(random)
            List(if (option == 0) 2 else 3) { i ->
                val c = cond(panel.row, owner, holders, i == 0)
                val real = describe(panel.row, wires[i])
                val decoy = describe(panel.row, (panel.row.indices - wires[i]).random(random))
                if (c.holds(panel.row, facts())) Line.Cut(c, real, decoy) else Line.Cut(c, decoy, real)
            }
        }
        Kind.SWITCHES -> {
            var lines: List<Line>
            do {
                val present = panel.row.distinct().shuffled(random)
                val split = random.nextInt(1, present.size)
                val up = random.nextBoolean()
                val flips = 1 + option
                lines = listOf(Line.Under(present.take(split), up), Line.Under(present.drop(split), !up)) + List(flips) { i ->
                    // In big games the last rule hangs on the surprise (D-017): it is the
                    // only kind of rule whose answer can change while the clock runs.
                    val c = if (flasher != null && i == flips - 1) Cond.Flashing else cond(panel.row, owner, holders, i == 0)
                    Line.Flip(c, random.nextInt(panel.row.size), random.nextBoolean())
                }
            } while (DefuseRules.switches(panel.row, lines, facts()) == panel.set)
            lines
        }
        Kind.SYMBOLS -> {
            val press = panel.grid.shuffled(random).take(3 + option)
            val clues: MutableList<Clue> = (0 until press.size - 1).map {
                if (random.nextBoolean()) Clue.Next(press[it], press[it + 1]) else Clue.Before(press[it], press[it + 1])
            }.toMutableList()
            if (random.nextBoolean()) clues[0] = Clue.First(press[0])
            if (random.nextBoolean()) clues[clues.size - 1] = Clue.Last(press.last())
            val order: MutableList<Line> = clues.map { Line.Order(it) }.toMutableList()
            if (cross) {
                val at = random.nextInt(clues.size)
                val real = clues[at]
                var decoy: Clue
                do {
                    val sym = press.random(random)
                    decoy = if (random.nextBoolean()) Clue.First(sym) else Clue.Last(sym)
                } while (decoy == real)
                val c = tableCond(owner, holders)
                order[at] = if (c.holds(emptyList(), facts())) Line.Either(c, real, decoy) else Line.Either(c, decoy, real)
            }
            val lines = listOf(Line.Skip(panel.grid - press.toSet())) + order.shuffled(random)
            check(DefuseRules.orders(panel.grid, lines, facts()) == listOf(press))
            lines
        }
    }

    /** The final step: everyone's key, turned in an order no single phone knows. */
    private fun dealKeys() {
        keyOrder = seats.shuffled(random)
        turned = 0
        var holders: List<String>
        do holders = seats.shuffled(random) while (holders.indices.any { holders[it] == keyOrder[it] })
        keyClue = holders.indices.associate { holders[it] to it }
    }

    private fun mistake(by: String) {
        mistakes++
        last = "M:$by"
        if (mistakes > Defuse.MAX_MISTAKES) phase = DefuseView.Phase.LOST_MISTAKES
    }

    private fun solve(panel: Panel, by: String) {
        panel.solved = true
        last = "S:$by"
        if (panels.values.all { it.solved }) phase = DefuseView.Phase.JOINT
    }

    override fun move(playerId: String, move: String): Boolean {
        if (over || move.isEmpty()) return false
        val panel = panels[playerId] ?: return false
        val arg = move.drop(1)
        if (move[0] == 'K') {
            if (phase != DefuseView.Phase.JOINT || arg.isNotEmpty() || keyOrder.indexOf(playerId) < turned) return false
            if (keyOrder[turned] == playerId) {
                last = "K:$playerId"
                if (++turned == keyOrder.size) phase = DefuseView.Phase.WON
            } else {
                mistake(playerId)
                turned = 0
            }
            return true
        }
        if (phase != DefuseView.Phase.PLAY || panel.solved) return false
        when (move[0]) {
            'C' -> {
                val pos = arg.toIntOrNull() ?: return false
                if (panel.kind != Kind.WIRES || pos !in panel.row.indices || pos in panel.cut) return false
                val want = DefuseRules.cuts(panel.row, panel.lines, facts())
                if (want[panel.cut.size] == pos) {
                    panel.cut += pos
                    if (panel.cut.size == want.size) solve(panel, playerId)
                } else mistake(playerId)
            }
            'T' -> {
                val index = arg.toIntOrNull() ?: return false
                if (panel.kind != Kind.SWITCHES || index !in panel.set.indices) return false
                panel.set[index] = !panel.set[index]
            }
            'L' -> {
                if (panel.kind != Kind.SWITCHES || arg.isNotEmpty()) return false
                if (panel.set == DefuseRules.switches(panel.row, panel.lines, facts())) solve(panel, playerId) else mistake(playerId)
            }
            'P' -> {
                val sym = arg.singleOrNull()?.let { c -> Sym.entries.firstOrNull { it.code == c } } ?: return false
                if (panel.kind != Kind.SYMBOLS || sym !in panel.grid || sym in panel.pressed) return false
                val want = DefuseRules.orders(panel.grid, panel.lines, facts()).first()
                if (want[panel.pressed.size] == sym) {
                    panel.pressed += sym
                    if (panel.pressed.size == want.size) solve(panel, playerId)
                } else mistake(playerId)
            }
            else -> return false
        }
        return true
    }

    override fun tick(ms: Long): Boolean {
        if (over || ms <= 0) return false
        leftMs -= ms
        elapsed += ms
        var changed = false
        if (flasher != null && !flashing && elapsed >= flashAt) {
            flashing = true
            changed = true
        }
        if (leftMs <= 0) {
            leftMs = 0
            phase = DefuseView.Phase.LOST_TIME
            changed = true
        }
        return changed
    }

    /**
     * The device loses that player's panel. Whatever they held is handed to someone else,
     * and rules that asked about their lamp keep the answer they had, so every remaining
     * panel can still be solved.
     */
    override fun remove(playerId: String): Boolean {
        if (playerId !in seats || over) return true
        seats -= playerId
        if (seats.size < 2) return false
        panels -= playerId
        val lamp = lamps.remove(playerId)
        val flashGone = flasher == playerId
        panels.forEach { (owner, panel) ->
            panel.lines = panel.lines.map { line ->
                line.mapCond { c ->
                    when {
                        c is Cond.Lamp && c.seat == playerId -> Cond.Const(c.hue == lamp)
                        c is Cond.AnyLamp && c.hue == lamp && lamp !in lamps.values -> Cond.Const(true)
                        c is Cond.Flashing && flashGone && flashing -> Cond.Const(true)
                        else -> c
                    }
                }
            }
            panel.holders.replaceAll { if (it == playerId) fewestLines(seats - owner) else it }
        }
        if (flashGone) flasher = if (flashing) null else seats.random(random)
        serialHolders.replaceAll { if (it == playerId) seats.random(random) else it }
        dealKeys()
        if (phase == DefuseView.Phase.PLAY && panels.values.all { it.solved }) phase = DefuseView.Phase.JOINT
        return true
    }

    private fun fewestLines(among: List<String>): String =
        among.minBy { seat -> panels.values.sumOf { p -> p.holders.count { it == seat } } }

    override fun view(playerId: String): String {
        val panel = panels[playerId]
        val joint = phase == DefuseView.Phase.JOINT
        return DefuseView(
            phase = phase,
            leftMs = leftMs,
            mistakes = mistakes,
            option = option,
            seats = seats.map { DefuseView.Seat(it, panels.getValue(it).kind, panels.getValue(it).solved) },
            panel = panel?.let { DefuseView.Panel(it.kind, it.row, it.grid, it.cut.toList(), it.set.toList(), it.pressed.toList()) },
            lamp = lamps[playerId],
            flashing = flashing && flasher == playerId,
            serial = serialHolders.indices.filter { serialHolders[it] == playerId }.map { i ->
                DefuseView.Piece(i + 1, serialHolders.size, serial.substring(i * 2, i * 2 + 2))
            },
            lines = panels.flatMap { (owner, p) ->
                p.lines.indices.filter { p.holders[it] == playerId }.map {
                    DefuseView.Held(owner, it + 1, p.lines.size, p.lines[it], DefuseView.plain(p.lines[it].text { seat -> "{$seat}" }))
                }
            },
            joint = if (joint && panel != null) {
                val at = keyClue.getValue(playerId)
                DefuseView.Joint(
                    myKey = keys.getValue(playerId),
                    turned = turned,
                    total = keyOrder.size,
                    done = keyOrder.indexOf(playerId) < turned,
                    clueKey = keys.getValue(keyOrder[at]),
                    clueAfter = if (at == 0) null else keys.getValue(keyOrder[at - 1]),
                )
            } else null,
            last = last,
        ).encode()
    }
}

/** What one phone is told: its own panel, the rule lines it holds, and public progress. */
data class DefuseView(
    val phase: Phase,
    val leftMs: Long,
    val mistakes: Int,
    val option: Int,
    /** Public: who has which kind of panel and whether it is solved. */
    val seats: List<Seat>,
    val panel: Panel?,
    /** This phone's own lamp; null in a two-player game, which has none. */
    val lamp: Hue?,
    val flashing: Boolean,
    val serial: List<Piece>,
    val lines: List<Held>,
    val joint: Joint?,
    /** "M:p2" p2 made a mistake, "S:p2" solved their panel, "K:p2" turned their key. */
    val last: String,
) {
    enum class Phase(val code: Char) { PLAY('P'), JOINT('J'), WON('W'), LOST_TIME('T'), LOST_MISTAKES('M') }
    data class Seat(val id: String, val kind: Kind, val solved: Boolean)
    data class Panel(val kind: Kind, val row: List<Hue>, val grid: List<Sym>, val cut: List<Int>, val set: List<Boolean>, val pressed: List<Sym>)
    data class Piece(val number: Int, val total: Int, val text: String)
    /**
     * A rule this phone holds. [text] is [line] in words, written here so the wording exists
     * once (D-045); "{p2}" marks where the page puts "your" or "Ben's", and "{#2605}" is a
     * character the wire does not carry as it is (★), see [plain].
     */
    data class Held(val owner: String, val number: Int, val total: Int, val line: Line, val text: String)
    /** [clueKey] is turned first, or straight after [clueAfter]. Keys are positions in [Defuse.KEYS]. */
    data class Joint(val myKey: Int, val turned: Int, val total: Int, val done: Boolean, val clueKey: Int, val clueAfter: Int?)

    val over: Boolean get() = phase != Phase.PLAY && phase != Phase.JOINT

    fun encode(): String = listOf(
        phase.code.toString(),
        leftMs.toString(),
        mistakes.toString(),
        option.toString(),
        seats.joinToString(",") { "${it.id}=${it.kind.code}${if (it.solved) 1 else 0}" },
        panel?.let { p ->
            val hues = p.row.map { it.code }.joinToString("")
            when (p.kind) {
                Kind.WIRES -> "W:$hues:${p.cut.joinToString("")}"
                Kind.SWITCHES -> "S:$hues:${p.set.joinToString("") { if (it) "1" else "0" }}"
                Kind.SYMBOLS -> "Y:${p.grid.map { it.code }.joinToString("")}:${p.pressed.map { it.code }.joinToString("")}"
            }
        }.orEmpty(),
        lamp?.let { "${it.code}${if (flashing) 1 else 0}" }.orEmpty(),
        serial.joinToString(",") { "${it.number}/${it.total}/${it.text}" },
        lines.joinToString(",") { "${it.owner}:${it.number}:${it.total}:${it.line.encode()}" },
        joint?.let { "${it.myKey}:${it.turned}:${it.total}:${if (it.done) 1 else 0}:${it.clueKey}:${it.clueAfter ?: ""}" }.orEmpty(),
        last,
        lines.joinToString("|") { it.text },
    ).joinToString(";")

    companion object {
        /** Game data travels as plain ASCII (Protocol.kt), so symbols like ★ go as "{#2605}". */
        fun plain(text: String): String = buildString {
            text.forEach { c -> if (c in ' '..'~') append(c) else append("{#").append(c.code.toString(16).padStart(4, '0')).append('}') }
        }

        /** The other way round, for tests and anything that shows the sentence. */
        fun unplain(text: String): String = Regex("\\{#([0-9a-f]{4})\\}").replace(text) { it.groupValues[1].toInt(16).toChar().toString() }

        private fun <T> list(text: String, sep: Char, item: (String) -> T): List<T> = if (text.isEmpty()) emptyList() else text.split(sep).map(item)

        fun decode(text: String): DefuseView? = try {
            val f = text.split(';')
            require(f.size == 12)
            val texts = list(f[11], '|') { it }
            DefuseView(
                phase = Phase.entries.first { it.code == f[0].single() },
                leftMs = f[1].toLong(),
                mistakes = f[2].toInt(),
                option = f[3].toInt(),
                seats = list(f[4], ',') { s ->
                    val p = s.split('=')
                    require(p.size == 2 && p[1].length == 2)
                    Seat(p[0], Kind.of(p[1][0]), p[1][1] == '1')
                },
                panel = if (f[5].isEmpty()) null else f[5].split(':').let { p ->
                    require(p.size == 3)
                    when (Kind.of(p[0].single())) {
                        Kind.WIRES -> Panel(Kind.WIRES, p[1].map { Hue.of(it) }, emptyList(), p[2].map { it.digitToInt() }, emptyList(), emptyList())
                        Kind.SWITCHES -> Panel(Kind.SWITCHES, p[1].map { Hue.of(it) }, emptyList(), emptyList(), p[2].map { it == '1' }, emptyList())
                        Kind.SYMBOLS -> Panel(Kind.SYMBOLS, emptyList(), p[1].map { Sym.of(it) }, emptyList(), emptyList(), p[2].map { Sym.of(it) })
                    }
                },
                lamp = f[6].firstOrNull()?.let { Hue.of(it) },
                flashing = f[6].endsWith("1") && f[6].length == 2,
                serial = list(f[7], ',') { s -> s.split('/').let { p -> require(p.size == 3); Piece(p[0].toInt(), p[1].toInt(), p[2]) } },
                lines = list(f[8], ',') { s -> s.split(':').let { p -> require(p.size == 4); p to Line.decode(p[3]) } }
                    .also { require(it.size == texts.size) }
                    .mapIndexed { i, (p, line) -> Held(p[0], p[1].toInt(), p[2].toInt(), line, texts[i]) },
                joint = if (f[9].isEmpty()) null else f[9].split(':').let { p ->
                    require(p.size == 6)
                    Joint(p[0].toInt(), p[1].toInt(), p[2].toInt(), p[3] == "1", p[4].toInt(), p[5].toIntOrNull())
                },
                last = f[10],
            )
        } catch (e: RuntimeException) {
            null
        }
    }
}
