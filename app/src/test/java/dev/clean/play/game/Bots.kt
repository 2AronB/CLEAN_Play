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
}
