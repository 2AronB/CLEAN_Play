package dev.clean.play.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.clean.play.Ui
import dev.clean.play.game.Bid
import dev.clean.play.game.Card as PlayingCard
import dev.clean.play.game.Defuse
import dev.clean.play.game.DefuseView
import dev.clean.play.game.DiceView
import dev.clean.play.game.EightsView
import dev.clean.play.game.Hue
import dev.clean.play.game.Kind
import dev.clean.play.game.Suit
import kotlinx.coroutines.delay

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

// ---- CLEAN Defuse ----

private fun Hue.color() = when (this) {
    Hue.RED -> Color(0xFFD32F2F)
    Hue.BLUE -> Color(0xFF1976D2)
    Hue.YELLOW -> Color(0xFFFBC02D)
    Hue.GREEN -> Color(0xFF388E3C)
    Hue.WHITE -> Color(0xFFFFFFFF)
    Hue.PURPLE -> Color(0xFF7B1FA2)
}

private fun clock(ms: Long): String {
    val seconds = (ms + 999) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

/** A colour as a light. With colour labels on, its name is written beside it (D-019). */
@Composable
private fun HueDot(hue: Hue, labels: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(22.dp).background(hue.color(), CircleShape).border(1.dp, MaterialTheme.colorScheme.outline, CircleShape))
        if (labels) Text(hue.label, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PanelCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DefuseScreen(view: DefuseView, ui: Ui.Playing, canAct: Boolean, labels: Boolean, move: (String) -> Unit) {
    val running = canAct && !view.over
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(running, ui.viewAt) {
        while (running) {
            now = SystemClock.elapsedRealtime()
            delay(200)
        }
    }
    // The host keeps the real clock; between its messages this phone counts down by itself.
    val left = if (running) (view.leftMs - (now - ui.viewAt)).coerceIn(0, view.leftMs) else view.leftMs
    val whose = { id: String -> if (id == ui.myId) "your" else "${ui.nameOf(id)}'s" }
    val playing = view.phase == DefuseView.Phase.PLAY
    val mySeat = view.seats.firstOrNull { it.id == ui.myId }

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when (view.phase) {
                DefuseView.Phase.WON -> {
                    Text("Device defused!", style = MaterialTheme.typography.headlineMedium)
                    Text("${clock(left)} left on the clock, ${view.mistakes} of ${Defuse.MAX_MISTAKES} mistakes used.")
                }
                DefuseView.Phase.LOST_TIME -> {
                    Text("Time ran out", style = MaterialTheme.typography.headlineMedium)
                    Text("${view.seats.count { it.solved }} of ${view.seats.size} panels were solved.")
                }
                DefuseView.Phase.LOST_MISTAKES -> {
                    Text("One mistake too many", style = MaterialTheme.typography.headlineMedium)
                    Text("${view.seats.count { it.solved }} of ${view.seats.size} panels were solved, with ${clock(left)} left.")
                }
                else -> {
                    Text(clock(left), style = MaterialTheme.typography.displayMedium)
                    Text(
                        when (Defuse.MAX_MISTAKES - view.mistakes) {
                            0 -> "Mistakes: ${view.mistakes}. The next one ends the mission!"
                            else -> "Mistakes: ${view.mistakes}. The table can afford ${Defuse.MAX_MISTAKES - view.mistakes} more."
                        },
                        fontWeight = if (view.mistakes > 0) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
            val who = view.last.drop(2)
            val mine = who == ui.myId
            when (view.last.take(2)) {
                "M:" -> Text("${ui.nameOf(who)} made a mistake.", color = MaterialTheme.colorScheme.error)
                "S:" -> Text(if (mine) "You solved your panel." else "${ui.nameOf(who)} solved their panel.")
                "K:" -> Text(if (mine) "You turned your key." else "${ui.nameOf(who)} turned their key.")
            }
        }
    }

    if (view.flashing && !view.over) {
        Card(Modifier.fillMaxWidth()) {
            Text(
                "⚠ Your lamp has started FLASHING. Tell the table — someone's rules depend on it.",
                Modifier.padding(12.dp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }

    view.joint?.let { joint ->
        PanelCard("Final step: turn the keys in order") {
            Text("Every panel is solved. Each player has a key. Work out the order together; a key turned out of order is a mistake and resets them all.")
            Text("Your key: ${Defuse.KEYS[joint.myKey]}", style = MaterialTheme.typography.titleLarge)
            val clueKey = Defuse.KEYS[joint.clueKey]
            Text(
                "You know: " + (joint.clueAfter?.let { "$clueKey is turned straight after ${Defuse.KEYS[it]}." } ?: "$clueKey is turned first."),
                fontWeight = FontWeight.Bold,
            )
            Text("Keys turned: ${joint.turned} of ${joint.total}")
            Button(onClick = { move("K") }, enabled = canAct && !joint.done, modifier = Modifier.fillMaxWidth()) {
                Text(if (joint.done) "Your key is turned" else "Turn my key (${Defuse.KEYS[joint.myKey]})")
            }
        }
    }

    view.panel?.let { panel ->
        val solved = mySeat?.solved == true
        val live = canAct && playing && !solved
        PanelCard("Your panel: ${panel.kind.label}" + if (solved) " — solved ✓" else "") {
            if (!solved && playing) {
                Text("The rules for this panel are on other phones. Describe it and ask what to do.", style = MaterialTheme.typography.bodySmall)
            }
            when (panel.kind) {
                Kind.WIRES -> panel.row.forEachIndexed { i, hue ->
                    val cut = i in panel.cut
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${i + 1}", style = MaterialTheme.typography.titleLarge)
                        Box(
                            Modifier.weight(1f).height(16.dp).alpha(if (cut) 0.25f else 1f)
                                .background(hue.color(), RoundedCornerShape(8.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
                        )
                        if (labels) Text(hue.label, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { move("C$i") }, enabled = live && !cut) { Text(if (cut) "Cut ✓" else "Cut") }
                    }
                }
                Kind.SWITCHES -> {
                    panel.row.forEachIndexed { i, hue ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Switch ${i + 1}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            Text("light", style = MaterialTheme.typography.bodySmall)
                            HueDot(hue, labels)
                            OutlinedButton(onClick = { move("T$i") }, enabled = live) { Text(if (panel.set[i]) "▲ UP" else "▼ DOWN") }
                        }
                    }
                    Button(onClick = { move("L") }, enabled = live, modifier = Modifier.fillMaxWidth()) { Text("Lock the switches in") }
                    if (!solved) Text("Flip switches as often as you like. Locking in the wrong setting is a mistake.", style = MaterialTheme.typography.bodySmall)
                }
                Kind.SYMBOLS -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    panel.grid.forEach { sym ->
                        val pressed = sym in panel.pressed
                        OutlinedButton(
                            onClick = { move("P${sym.code}") },
                            enabled = live && !pressed,
                            modifier = Modifier.semantics { contentDescription = sym.label + if (pressed) ", pressed" else "" },
                        ) { Text(if (pressed) "${sym.glyph}✓" else sym.glyph, style = MaterialTheme.typography.headlineMedium) }
                    }
                }
            }
        }
    }

    if (view.lamp != null || view.serial.isNotEmpty()) {
        PanelCard("Also on your phone") {
            view.lamp?.let {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your lamp:")
                    HueDot(it, labels)
                    if (view.flashing) Text("FLASHING", fontWeight = FontWeight.Bold)
                }
            }
            view.serial.forEach { Text("Serial code, part ${it.number} of ${it.total}: ${it.text}", fontWeight = FontWeight.Bold) }
            if (view.serial.isEmpty()) Text("Other phones hold the serial code, in 3 parts.", style = MaterialTheme.typography.bodySmall)
        }
    }

    if (view.lines.isNotEmpty() && !view.over) {
        Text("Rules you hold for other players", style = MaterialTheme.typography.titleMedium)
        view.lines.groupBy { it.owner }.forEach { (owner, held) ->
            val seat = view.seats.firstOrNull { it.id == owner }
            val kind = seat?.kind
            PanelCard("For ${whose(owner)} ${kind?.label ?: ""} panel" + if (seat?.solved == true) " — solved ✓" else "") {
                if (seat?.solved != true) {
                    val total = held.first().total
                    if (held.size < total) Text("You hold ${held.size} of its $total rules. Other phones hold the rest.", fontWeight = FontWeight.Bold)
                    Text(
                        when (kind) {
                            Kind.WIRES -> "Rule 1 is the first cut, rule 2 the second, and so on. Wires are numbered from the top; \"first\" and \"last\" count cut wires too."
                            Kind.SWITCHES -> "Follow the rules in number order; a later rule beats an earlier one. Then they lock in."
                            Kind.SYMBOLS -> "Together the rules allow exactly one order. Pressing a wrong symbol is a mistake."
                            null -> ""
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    held.sortedBy { it.number }.forEach { Text("Rule ${it.number} of ${it.total}: ${it.line.text(whose)}") }
                }
            }
        }
    }

    Seats(ui, view.seats.map { it.id to "${it.kind.label}${if (it.solved) " — solved ✓" else ""}" }, null)
}
