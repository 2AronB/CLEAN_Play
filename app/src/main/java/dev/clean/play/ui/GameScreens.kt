package dev.clean.play.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.clean.play.Ui
import dev.clean.play.game.Bid
import dev.clean.play.game.Card as PlayingCard
import dev.clean.play.game.DiceView
import dev.clean.play.game.EightsView
import dev.clean.play.game.Suit

// Plain game screens (slice S2). They only show the view the host sent this phone and
// turn taps into move requests; the host decides what is allowed.

private fun PlayingCard.text() = "$rankLabel${suit.symbol}"
private fun PlayingCard.spoken() = "$rankLabel of ${suit.label}"
private fun Suit.text() = "$symbol $label"
private fun cards(count: Int) = if (count == 1) "1 card" else "$count cards"
private fun diceCount(count: Int) = if (count == 1) "1 die" else "$count dice"

/** One line per player: name, what they hold, and whose turn it is — in words, not colour. */
@Composable
private fun Seats(ui: Ui.Playing, seats: List<Pair<String, String>>, turn: String?) {
    Card(Modifier.fillMaxWidth()) {
        Column {
            seats.forEachIndexed { index, (id, holding) ->
                if (index > 0) HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        ui.nameOf(id) + if (id == turn) "  ◀ playing now" else "",
                        Modifier.weight(1f),
                        fontWeight = if (id == turn) FontWeight.Bold else FontWeight.Normal,
                    )
                    Text(holding)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EightsScreen(view: EightsView, ui: Ui.Playing, canAct: Boolean, move: (String) -> Unit) {
    val myTurn = view.turn == ui.myId && !view.over
    var choosing by remember { mutableStateOf<PlayingCard?>(null) }

    Seats(ui, view.players.map { it.first to cards(it.second) }, view.turn.takeUnless { view.over })

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Top card", style = MaterialTheme.typography.titleSmall)
            Text(
                view.top.text(),
                style = MaterialTheme.typography.displayMedium,
                modifier = Modifier.semantics { contentDescription = view.top.spoken() },
            )
            if (view.suit != view.top.suit) Text("Suit to follow: ${view.suit.text()}", fontWeight = FontWeight.Bold)
            Text("Draw pile: ${cards(view.stock)}", style = MaterialTheme.typography.bodySmall)
        }
    }

    val last = view.last.split(':')
    if (last.size >= 2) {
        val who = ui.nameOf(last[0])
        val text = when (last[1]) {
            "P" -> runCatching {
                val card = PlayingCard.of(last[2])
                "$who played ${card.text()}" + if (card.rank == 8) " and chose ${Suit.of(last[3].single()).text()}." else "."
            }.getOrNull()
            "D" -> "$who drew a card."
            "N" -> "$who could not play, and the draw pile is empty."
            else -> null
        }
        text?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
    }

    Text(
        when {
            view.winners.size > 1 -> "Nobody could play. Fewest cards: ${view.winners.joinToString { ui.nameOf(it) }}."
            view.over && view.winners.single() == ui.myId -> "You win!"
            view.over -> "${ui.nameOf(view.winners.single())} wins!"
            !myTurn -> "Waiting for ${ui.nameOf(view.turn)}."
            view.drawn != null -> "You drew ${view.drawn.text()}. Play it or keep it."
            view.hand.any(view::canPlay) -> "Your turn. Play a card that matches the suit or the number, or an 8."
            else -> "Your turn. You have nothing to play, so draw a card."
        },
        style = MaterialTheme.typography.titleMedium,
    )

    Text("Your cards (${view.hand.size})", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        view.hand.sortedWith(compareBy({ it.suit }, { it.rank })).forEach { card ->
            OutlinedButton(
                onClick = { if (card.rank == 8) choosing = card else move("P:${card.code}") },
                enabled = myTurn && canAct && view.canPlay(card),
                modifier = Modifier.semantics { contentDescription = card.spoken() },
            ) { Text(card.text(), style = MaterialTheme.typography.titleLarge) }
        }
    }
    if (myTurn) {
        if (view.drawn != null) {
            Button(onClick = { move("X") }, enabled = canAct, modifier = Modifier.fillMaxWidth()) { Text("Keep it and end my turn") }
        } else if (view.hand.none(view::canPlay)) {
            Button(onClick = { move("D") }, enabled = canAct, modifier = Modifier.fillMaxWidth()) { Text("Draw a card") }
        }
    }

    choosing?.let { card ->
        AlertDialog(
            onDismissRequest = { choosing = null },
            title = { Text("Choose the suit to follow") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Suit.entries.forEach { suit ->
                        OutlinedButton(onClick = { choosing = null; move("P:${card.code}:${suit.letter}") }, modifier = Modifier.fillMaxWidth()) {
                            Text(suit.text())
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choosing = null }) { Text("Cancel") } },
        )
    }
}

private fun dieFace(face: Int) = "⚀⚁⚂⚃⚄⚅"[face - 1].toString()
private fun diceText(dice: List<Int>) = dice.joinToString(" ") { dieFace(it) }
private fun diceSpoken(dice: List<Int>) = dice.joinToString(", ")
private fun bidText(bid: Bid) = "at least ${bid.count} × ${dieFace(bid.face)} (${bid.face}s)"

@Composable
private fun Stepper(label: String, value: String, onLess: () -> Unit, onMore: () -> Unit, canLess: Boolean, canMore: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f))
        OutlinedButton(onClick = onLess, enabled = canLess) { Text("−") }
        Text(value, style = MaterialTheme.typography.titleLarge)
        OutlinedButton(onClick = onMore, enabled = canMore) { Text("+") }
    }
}

@Composable
internal fun DiceScreen(view: DiceView, ui: Ui.Playing, canAct: Boolean, move: (String) -> Unit) {
    val over = view.winner != null
    val myTurn = view.turn == ui.myId && !over
    val bid = view.bid

    Seats(ui, view.players.map { it.first to if (it.second == 0) "out" else diceCount(it.second) }, view.turn.takeUnless { over })

    view.reveal?.let { r ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Last round", style = MaterialTheme.typography.titleSmall)
                Text("${ui.nameOf(r.caller)} called liar on ${ui.nameOf(r.bid.by)}: ${bidText(r.bid)}.")
                Text(
                    "There were ${r.actual}. ${ui.nameOf(r.loser)} lost a die.",
                    fontWeight = FontWeight.Bold,
                )
                r.dice.forEach { (id, dice) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ui.nameOf(id), Modifier.weight(1f))
                        Text(diceText(dice), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { contentDescription = diceSpoken(dice) })
                    }
                }
            }
        }
    }

    if (over) {
        Text(if (view.winner == ui.myId) "You win!" else "${ui.nameOf(view.winner.orEmpty())} wins!", style = MaterialTheme.typography.titleMedium)
        return
    }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Current bid", style = MaterialTheme.typography.titleSmall)
            Text(
                if (bid == null) "No bid yet this round." else "${ui.nameOf(bid.by)}: ${bidText(bid)}",
                style = MaterialTheme.typography.titleLarge,
            )
            Text("${view.total} dice on the table in total.", style = MaterialTheme.typography.bodySmall)
        }
    }

    Text("Your dice", style = MaterialTheme.typography.titleSmall)
    if (view.mine.isEmpty()) {
        Text("You are out of dice. You can watch the rest of the game.")
    } else {
        Text(diceText(view.mine), style = MaterialTheme.typography.displayMedium, modifier = Modifier.semantics { contentDescription = diceSpoken(view.mine) })
        Text(diceSpoken(view.mine), style = MaterialTheme.typography.bodySmall)
    }

    if (!myTurn) {
        Text("Waiting for ${ui.nameOf(view.turn)}.", style = MaterialTheme.typography.titleMedium)
        return
    }

    Text(
        if (bid == null) "Your turn. Make the first bid." else "Your turn. Bid higher, or call liar.",
        style = MaterialTheme.typography.titleMedium,
    )
    // Start from the smallest bid that beats the current one.
    var count by remember(bid, view.total) { mutableIntStateOf(if (bid == null) 1 else if (bid.face == 6) bid.count + 1 else bid.count) }
    var face by remember(bid, view.total) { mutableIntStateOf(if (bid == null) 2 else if (bid.face == 6) 1 else bid.face + 1) }
    Stepper("How many dice", count.toString(), { count-- }, { count++ }, count > 1, count < view.total)
    Stepper("Showing", "${dieFace(face)} $face", { face-- }, { face++ }, face > 1, face < 6)
    val valid = count in 1..view.total && Bid(count, face, ui.myId).beats(bid)
    Button(onClick = { move("B:$count:$face") }, enabled = canAct && valid, modifier = Modifier.fillMaxWidth()) {
        Text("Bid at least $count × ${dieFace(face)}")
    }
    if (!valid) Text("A bid must be more dice, or the same number of a higher face.", style = MaterialTheme.typography.bodySmall)
    if (bid != null) {
        OutlinedButton(onClick = { move("L") }, enabled = canAct, modifier = Modifier.fillMaxWidth()) { Text("Call liar") }
    }
}
