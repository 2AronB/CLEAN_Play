package dev.clean.play.game

/** Simple players for tests. They only ever look at the view a real phone would get. */
object Bots {
    /** The move [me] would make in Crazy Eights, or null when it is not their turn. */
    fun eights(text: String, me: String): String? {
        val view = EightsView.decode(text) ?: error("unreadable view: $text")
        if (view.over || view.turn != me) return null
        val card = view.hand.firstOrNull(view::canPlay) ?: return if (view.drawn != null) "X" else "D"
        if (card.rank != 8) return "P:${card.code}"
        val suit = view.hand.filter { it != card }.groupingBy { it.suit }.eachCount().maxByOrNull { it.value }?.key ?: card.suit
        return "P:${card.code}:${suit.letter}"
    }

    /** The move [me] would make in Liar's Dice, or null when it is not their turn. */
    fun dice(text: String, me: String): String? {
        val view = DiceView.decode(text) ?: error("unreadable view: $text")
        if (view.winner != null || view.turn != me) return null
        val bid = view.bid ?: return "B:1:${view.mine.first()}"
        return if (bid.count >= 3 || bid.count >= view.total) "L" else "B:${bid.count + 1}:${bid.face}"
    }

    /**
     * A whole Defuse table talking: everything said out loud is pooled from the phones'
     * own views (and nothing else), the way real players would read things to each other.
     */
    class DefuseTable(texts: Map<String, String>) {
        val views = texts.mapValues { DefuseView.decode(it.value) ?: error("unreadable view: ${it.value}") }
        private val any = views.values.first()
        val facts = Facts(
            lamps = views.filterValues { it.lamp != null }.mapValues { it.value.lamp!! },
            serial = views.values.flatMap { it.serial }.distinct().sortedBy { it.number }.joinToString("") { it.text },
            flashing = views.values.any { it.flashing },
        )

        /** The rules for [owner]'s panel, collected from every phone that holds a piece. */
        fun linesFor(owner: String): List<Line> {
            val held = views.filterKeys { it != owner }.values.flatMap { v -> v.lines.filter { it.owner == owner } }.sortedBy { it.number }
            check(held.map { it.number } == (1..held.first().total).toList()) { "rules for $owner are incomplete: $held" }
            return held.map { it.line }
        }

        /** What [id] has to do in full: wire positions, switch settings or symbols, as text. */
        fun answer(id: String): String {
            val panel = views.getValue(id).panel!!
            val lines = linesFor(id)
            return when (panel.kind) {
                Kind.WIRES -> DefuseRules.cuts(panel.row, lines, facts).joinToString("") { it!!.toString() }
                Kind.SWITCHES -> DefuseRules.switches(panel.row, lines, facts).joinToString("") { if (it) "1" else "0" }
                Kind.SYMBOLS -> DefuseRules.orders(panel.grid, lines, facts).single().joinToString("") { it.code.toString() }
            }
        }

        /** The next correct move anyone can make, as (player, move); null when there is none. */
        fun next(): Pair<String, String>? {
            if (any.phase == DefuseView.Phase.JOINT) {
                val joints = views.mapValues { it.value.joint!! }
                val after = joints.values.filter { it.clueAfter != null }.associate { it.clueAfter!! to it.clueKey }
                val order = generateSequence(joints.values.single { it.clueAfter == null }.clueKey) { after[it] }.toList()
                check(order.size == any.seats.size) { "key order is incomplete" }
                val key = order[joints.values.first().turned]
                return joints.entries.single { it.value.myKey == key }.key to "K"
            }
            if (any.phase != DefuseView.Phase.PLAY) return null
            val id = any.seats.first { !it.solved }.id
            val panel = views.getValue(id).panel!!
            val answer = answer(id)
            return id to when (panel.kind) {
                Kind.WIRES -> "C${answer[panel.cut.size]}"
                Kind.SWITCHES -> panel.set.indices.firstOrNull { panel.set[it] != (answer[it] == '1') }?.let { "T$it" } ?: "L"
                Kind.SYMBOLS -> "P${answer[panel.pressed.size]}"
            }
        }
    }
}
