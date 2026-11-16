package dev.clean.play.ui

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

// Game screens. Each game has a small status strip that stays at the top of the screen
// (whose turn, the clock, the card to beat) and a body that scrolls underneath. They only
// show the view the host sent this phone and turn taps into move requests; the host
// decides what is allowed.

// Cards and dice look the same in light and dark theme, like the real things.
private val Paper = Color(0xFFFAFAF7)
private val Ink = Color(0xFF1B1B1F)
private val RedInk = Color(0xFFC62828)

private fun cards(count: Int) = if (count == 1) "1 card" else "$count cards"
private fun diceCount(count: Int) = if (count == 1) "1 die" else "$count dice"

/** The line that tells this player what is going on; it stands out when it is their move. */
@Composable
private fun Banner(text: String, mine: Boolean, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (mine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    ) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontWeight = if (mine) FontWeight.Bold else FontWeight.Normal)
    }
}

/** Everyone at the table as small labels. [marked] is said in words too ("▶"), never by colour alone. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeatChips(ui: Ui.Playing, seats: List<Pair<String, String>>, marked: String?) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        seats.forEach { (id, detail) ->
            val on = id == marked
            Surface(
                shape = RoundedCornerShape(50),
                color = if (on) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                border = if (id == ui.myId) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
            ) {
                Text(
                    (if (on) "▶ " else "") + "${ui.nameOf(id)} · $detail",
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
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

// ---- Crazy Eights ----

private fun PlayingCard.text() = "$rankLabel${suit.symbol}"
private fun PlayingCard.spoken() = "$rankLabel of ${suit.label}"
private fun Suit.text() = "$symbol $label"
private fun Suit.ink() = if (this == Suit.HEARTS || this == Suit.DIAMONDS) RedInk else Ink

/** A playing card. [lit] marks a card that can be played now; unplayable cards are faded. */
@Composable
private fun CardFace(card: PlayingCard, width: Dp, faded: Boolean = false, lit: Boolean = false, onClick: (() -> Unit)? = null) {
    val modifier = Modifier.size(width, width * 1.4f).alpha(if (faded) 0.4f else 1f).semantics { contentDescription = card.spoken() }
    val shape = RoundedCornerShape(8.dp)
    val border = if (lit) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    val face: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(card.rankLabel, color = card.suit.ink(), fontWeight = FontWeight.Bold, fontSize = (width.value * 0.38f).sp)
            // U+FE0E asks for the plain symbol rather than a colour emoji.
            Text(card.suit.symbol + "︎", color = card.suit.ink(), fontSize = (width.value * 0.38f).sp)
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = Paper, border = border, shadowElevation = if (lit) 6.dp else 1.dp, content = face)
    } else {
        Surface(modifier = modifier, shape = shape, color = Paper, border = border, content = face)
    }
}

private fun eightsLine(view: EightsView, ui: Ui.Playing): String {
    val myTurn = view.turn == ui.myId
    return when {
        view.winners.size > 1 -> "Nobody could play. Fewest cards: ${view.winners.joinToString { ui.nameOf(it) }}."
        view.over && view.winners.single() == ui.myId -> "You win!"
        view.over -> "${ui.nameOf(view.winners.single())} wins!"
        !myTurn -> "Waiting for ${ui.nameOf(view.turn)}."
        view.drawn != null -> "You drew ${view.drawn.text()}. Play it or keep it."
        view.hand.any(view::canPlay) -> "Your turn. Play a card with the same suit or number, or an 8."
        else -> "Your turn. Nothing fits, so draw a card."
    }
}

/** Stays on screen: the card to beat and whose turn it is. */
@Composable
internal fun EightsStatus(view: EightsView, ui: Ui.Playing) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CardFace(view.top, 52.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Banner(eightsLine(view, ui), mine = view.turn == ui.myId || view.over)
            if (view.suit != view.top.suit) Text("Suit to follow: ${view.suit.text()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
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
                text?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EightsScreen(view: EightsView, ui: Ui.Playing, canAct: Boolean, move: (String) -> Unit) {
    val myTurn = view.turn == ui.myId && !view.over
    var choosing by remember { mutableStateOf<PlayingCard?>(null) }

    SeatChips(ui, view.players.map { it.first to cards(it.second) }, view.turn.takeUnless { view.over })

    if (myTurn) {
        if (view.drawn != null) {
            Button(onClick = { move("X") }, enabled = canAct, modifier = Modifier.fillMaxWidth()) { Text("Keep it and end my turn") }
        } else if (view.hand.none(view::canPlay)) {
            Button(onClick = { move("D") }, enabled = canAct, modifier = Modifier.fillMaxWidth()) { Text("Draw a card (${view.stock} left)") }
        }
    }

    Text("Your cards (${view.hand.size})" + if (!myTurn && !view.over) " · draw pile ${view.stock}" else "", style = MaterialTheme.typography.titleSmall)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        view.hand.sortedWith(compareBy({ it.suit }, { it.rank })).forEach { card ->
            val playable = myTurn && view.canPlay(card)
            CardFace(
                card, 60.dp,
                faded = myTurn && !playable,
                lit = playable,
                onClick = if (playable && canAct) ({ if (card.rank == 8) choosing = card else move("P:${card.code}") }) else null,
            )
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
                            Text("${suit.text()}  (you hold ${view.hand.count { it.suit == suit && it != card }})")
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choosing = null }) { Text("Cancel") } },
        )
    }
}

// ---- Liar's Dice ----

/** A die drawn with pips, so it looks the same on every phone. */
@Composable
private fun Die(face: Int, size: Dp, modifier: Modifier = Modifier, faded: Boolean = false, ring: Boolean = false) {
    val ringColor = MaterialTheme.colorScheme.primary
    val edge = MaterialTheme.colorScheme.outline
    Canvas(modifier.size(size).alpha(if (faded) 0.35f else 1f).semantics { contentDescription = "$face" }) {
        val s = this.size.minDimension
        val corner = CornerRadius(s * 0.18f)
        drawRoundRect(Paper, cornerRadius = corner)
        drawRoundRect(if (ring) ringColor else edge, cornerRadius = corner, style = Stroke(if (ring) s * 0.09f else s * 0.03f))
        val a = s * 0.27f
        val b = s * 0.5f
        val c = s * 0.73f
        val spots = when (face) {
            1 -> listOf(b to b)
            2 -> listOf(a to a, c to c)
            3 -> listOf(a to a, b to b, c to c)
            4 -> listOf(a to a, c to a, a to c, c to c)
            5 -> listOf(a to a, c to a, b to b, a to c, c to c)
            else -> listOf(a to a, c to a, a to b, c to b, a to c, c to c)
        }
        spots.forEach { (x, y) -> drawCircle(Ink, radius = s * 0.085f, center = Offset(x, y)) }
    }
}

@Composable
private fun DiceRow(dice: List<Int>, size: Dp, highlight: Int? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(size / 6), modifier = Modifier.semantics { contentDescription = dice.joinToString(", ") }) {
        dice.forEach { Die(it, size, faded = highlight != null && it != highlight) }
    }
}

@Composable
private fun BidLine(count: Int, face: Int, prefix: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("$prefix at least $count ×", style = MaterialTheme.typography.titleMedium)
        Die(face, 28.dp)
        Text("(${face}s)", style = MaterialTheme.typography.bodyMedium)
    }
}

/** Stays on screen: the bid to beat and whose turn it is. */
@Composable
internal fun DiceStatus(view: DiceView, ui: Ui.Playing) {
    val over = view.winner != null
    val myTurn = view.turn == ui.myId && !over
    val bid = view.bid
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Banner(
            when {
                over && view.winner == ui.myId -> "You win!"
                over -> "${ui.nameOf(view.winner.orEmpty())} wins!"
                !myTurn -> "Waiting for ${ui.nameOf(view.turn)}."
                bid == null -> "Your turn. Make the first bid."
                else -> "Your turn. Bid higher, or call liar."
            },
            mine = myTurn || over,
        )
        if (!over) {
            if (bid == null) Text("No bid yet this round. ${view.total} dice on the table.", style = MaterialTheme.typography.bodyMedium)
            else {
                BidLine(bid.count, bid.face, "${ui.nameOf(bid.by)}:")
                Text("${view.total} dice on the table in total.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Stepper(label: String, value: String, onLess: () -> Unit, onMore: () -> Unit, canLess: Boolean, canMore: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.weight(1f))
        OutlinedButton(onClick = onLess, enabled = canLess) { Text("−") }
        Text(value, Modifier.width(40.dp), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        OutlinedButton(onClick = onMore, enabled = canMore) { Text("+") }
    }
}

@Composable
internal fun DiceScreen(view: DiceView, ui: Ui.Playing, canAct: Boolean, move: (String) -> Unit) {
    val over = view.winner != null
    val myTurn = view.turn == ui.myId && !over
    val bid = view.bid

    SeatChips(ui, view.players.map { it.first to if (it.second == 0) "out" else diceCount(it.second) }, view.turn.takeUnless { over })

    if (!over) {
        PanelCard("Your dice") {
            if (view.mine.isEmpty()) Text("You are out of dice. You can watch the rest of the game.")
            else {
                DiceRow(view.mine, 48.dp)
                Text(view.mine.groupingBy { it }.eachCount().entries.joinToString("   ") { "${it.value} × ${it.key}s" }, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (myTurn) {
        PanelCard("Your bid") {
            // Start from the smallest bid that beats the current one.
            var count by remember(bid, view.total) { mutableIntStateOf(if (bid == null) 1 else if (bid.face == 6) bid.count + 1 else bid.count) }
            var face by remember(bid, view.total) { mutableIntStateOf(if (bid == null) 2 else if (bid.face == 6) 1 else bid.face + 1) }
            Stepper("How many dice", count.toString(), { count-- }, { count++ }, count > 1, count < view.total)
            Text("Showing which face")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                (1..6).forEach { f ->
                    // The chosen face sits on a filled tile and has a thick ring, so it is clear without relying on colour.
                    Surface(
                        onClick = { face = f },
                        color = if (f == face) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                    ) { Die(f, 40.dp, Modifier.padding(4.dp), ring = f == face) }
                }
            }
            val valid = count in 1..view.total && Bid(count, face, ui.myId).beats(bid)
            Button(onClick = { move("B:$count:$face") }, enabled = canAct && valid, modifier = Modifier.fillMaxWidth()) {
                Text("Bid at least $count × ${face}s")
            }
            if (!valid) Text("A bid must be more dice, or the same number of a higher face.", style = MaterialTheme.typography.bodySmall)
            if (bid != null) {
                OutlinedButton(onClick = { move("L") }, enabled = canAct, modifier = Modifier.fillMaxWidth()) {
                    Text("Call liar on ${ui.nameOf(bid.by)}")
                }
            }
        }
    }

    view.reveal?.let { r ->
        PanelCard("Last round") {
            Text("${ui.nameOf(r.caller)} called liar on ${if (r.bid.by == ui.myId) "you" else ui.nameOf(r.bid.by)}.")
            BidLine(r.bid.count, r.bid.face, "The bid was")
            Text("There were ${r.actual}. ${ui.nameOf(r.loser)} lost a die.", fontWeight = FontWeight.Bold)
            r.dice.forEach { (id, dice) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(ui.nameOf(id), Modifier.weight(1f))
                    DiceRow(dice, 28.dp, highlight = r.bid.face)
                }
            }
        }
    }
}

// ---- CLEAN Defuse ----

private fun Hue.color() = when (this) {
    Hue.RED -> Color(0xFFD32F2F)
    Hue.BLUE -> Color(0xFF1976D2)
    Hue.YELLOW -> Color(0xFFFBC02D)
    Hue.GREEN -> Color(0xFF388E3C)
    Hue.WHITE -> Color(0xFFFFFFFF)
    Hue.PURPLE -> Color(0xFF8E24AA)
}

private fun clock(ms: Long): String {
    val seconds = (ms + 999) / 1000
    return "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
}

/** A colour as a light. With colour labels on, its name is written beside it (D-019). */
@Composable
private fun HueDot(hue: Hue, labels: Boolean, size: Dp = 22.dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(size).background(hue.color(), CircleShape).border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape))
        if (labels) Text(hue.label, fontWeight = FontWeight.Bold)
    }
}

/** Stays on screen: the clock, mistakes, and the two things other players keep asking for. */
@Composable
internal fun DefuseStatus(view: DefuseView, ui: Ui.Playing, canAct: Boolean, labels: Boolean) {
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
    val limit = Defuse.seconds(view.seats.size, view.option) * 1000L
    val urgent = !view.over && left < 30_000
    val spare = Defuse.MAX_MISTAKES - view.mistakes

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                clock(left),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    "Mistakes " + "✕".repeat(view.mistakes.coerceAtMost(3)) + "○".repeat(spare.coerceAtLeast(0)) +
                        if (spare == 0 && !view.over) "  next one ends it" else "",
                    fontWeight = FontWeight.Bold,
                    color = if (view.mistakes > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Text("${view.seats.count { it.solved }} of ${view.seats.size} panels solved", style = MaterialTheme.typography.bodySmall)
            }
        }
        LinearProgressIndicator(
            progress = { (left.toFloat() / limit).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        )
        if (view.lamp != null || view.serial.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                view.lamp?.let {
                    Text("Your lamp")
                    HueDot(it, labels)
                    if (view.flashing) Text("FLASHING", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                }
                Text(
                    if (view.serial.isEmpty()) "· no serial part" else view.serial.joinToString("  ", "· ") { "Serial part ${it.number}/${it.total}: ${it.text}" },
                    fontWeight = if (view.serial.isEmpty()) FontWeight.Normal else FontWeight.Bold,
                )
            }
        }
        val who = view.last.drop(2)
        val mine = who == ui.myId
        when (view.last.take(2)) {
            "M:" -> Text("${ui.nameOf(who)} made a mistake.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            "S:" -> Text(if (mine) "You solved your panel." else "${ui.nameOf(who)} solved their panel.", style = MaterialTheme.typography.bodySmall)
            "K:" -> Text(if (mine) "You turned your key." else "${ui.nameOf(who)} turned their key.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** A wire drawn as a cable; a cut wire has a gap in the middle. */
@Composable
private fun Wire(hue: Hue, cut: Boolean, modifier: Modifier) {
    val edge = MaterialTheme.colorScheme.outline
    Canvas(modifier.height(28.dp)) {
        val y = size.height / 2
        val ends = if (cut) listOf(0f to size.width * 0.38f, size.width * 0.62f to size.width) else listOf(0f to size.width)
        ends.forEach { (from, to) ->
            val pad = size.height * 0.3f
            drawLine(edge, Offset(from + pad, y), Offset(to - pad, y), strokeWidth = size.height * 0.5f, cap = StrokeCap.Round)
            drawLine(hue.color(), Offset(from + pad, y), Offset(to - pad, y), strokeWidth = size.height * 0.38f, cap = StrokeCap.Round)
        }
    }
}

/** One switch on the panel: its light, its number, and a lever that is up or down. */
@Composable
private fun Lever(number: Int, hue: Hue, up: Boolean, labels: Boolean, enabled: Boolean, onFlip: () -> Unit, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HueDot(hue, labels = false, size = 24.dp)
        if (labels) Text(hue.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        Surface(
            onClick = onFlip,
            enabled = enabled,
            modifier = Modifier.size(44.dp, 84.dp).semantics { contentDescription = "Switch $number, ${if (up) "up" else "down"}" },
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
        ) {
            Box(Modifier.fillMaxSize().padding(5.dp), contentAlignment = if (up) Alignment.TopCenter else Alignment.BottomCenter) {
                Box(
                    Modifier.size(34.dp).background(if (up) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(if (up) "▲" else "▼", color = MaterialTheme.colorScheme.surface)
                }
            }
        }
        Text(if (up) "UP" else "DOWN", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        Text("$number", style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun DefuseScreen(view: DefuseView, ui: Ui.Playing, canAct: Boolean, labels: Boolean, move: (String) -> Unit) {
    val whose = { id: String -> if (id == ui.myId) "your" else "${ui.nameOf(id)}'s" }
    val playing = view.phase == DefuseView.Phase.PLAY
    val mySeat = view.seats.firstOrNull { it.id == ui.myId }
    val solvedCount = view.seats.count { it.solved }

    if (view.over) {
        val won = view.phase == DefuseView.Phase.WON
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = if (won) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
            contentColor = if (won) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    when (view.phase) {
                        DefuseView.Phase.WON -> "Device defused!"
                        DefuseView.Phase.LOST_TIME -> "Time ran out"
                        else -> "One mistake too many"
                    },
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    when (view.phase) {
                        DefuseView.Phase.WON -> "${clock(view.leftMs)} left on the clock, ${view.mistakes} of ${Defuse.MAX_MISTAKES} mistakes used."
                        DefuseView.Phase.LOST_TIME -> "$solvedCount of ${view.seats.size} panels were solved."
                        else -> "$solvedCount of ${view.seats.size} panels were solved, with ${clock(view.leftMs)} left."
                    },
                )
            }
        }
    }

    if (view.flashing && !view.over) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer) {
            Text("⚠ Your lamp has started FLASHING. Tell the table — someone's rules depend on it.", Modifier.padding(12.dp), fontWeight = FontWeight.Bold)
        }
    }

    view.joint?.let { joint ->
        PanelCard("Final step: turn the keys in order") {
            Text("Every panel is solved. Everyone has a key. Work out the order together; a key turned out of turn is a mistake and resets them all.", style = MaterialTheme.typography.bodySmall)
            val clueKey = Defuse.KEYS[joint.clueKey]
            Banner("You know: " + (joint.clueAfter?.let { "$clueKey is turned straight after ${Defuse.KEYS[it]}." } ?: "$clueKey is turned first."), mine = true)
            Text("Keys turned: ${joint.turned} of ${joint.total}", fontWeight = FontWeight.Bold)
            Button(onClick = { move("K") }, enabled = canAct && !joint.done, modifier = Modifier.fillMaxWidth().height(64.dp)) {
                Text(if (joint.done) "Your key (${Defuse.KEYS[joint.myKey]}) is turned ✓" else "Turn my key: ${Defuse.KEYS[joint.myKey]}", style = MaterialTheme.typography.titleMedium)
            }
        }
    }

    view.panel?.let { panel ->
        val solved = mySeat?.solved == true
        val live = canAct && playing && !solved
        PanelCard("Your panel: ${panel.kind.label}" + if (solved) " — solved ✓" else "") {
            if (!solved && playing) {
                Text(
                    when (panel.kind) {
                        Kind.WIRES -> "Other phones have the rules. Say what you see, then cut the wires they tell you to, in order."
                        Kind.SWITCHES -> "Other phones have the rules. Say what you see, set the switches, then lock them in. Flipping is free; locking in wrong is a mistake."
                        Kind.SYMBOLS -> "Other phones have the rules. Say what you see, then press the symbols they tell you to, in order."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            when (panel.kind) {
                Kind.WIRES -> panel.row.forEachIndexed { i, hue ->
                    val cut = i in panel.cut
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${i + 1}", Modifier.width(20.dp), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (labels) Text(hue.label, Modifier.width(56.dp), fontWeight = FontWeight.Bold)
                        Wire(hue, cut, Modifier.weight(1f).semantics { contentDescription = "Wire ${i + 1}" + if (cut) ", cut" else "" })
                        OutlinedButton(onClick = { move("C$i") }, enabled = live && !cut) { Text(if (cut) "Cut ✓" else "✂ Cut") }
                    }
                }
                Kind.SWITCHES -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        panel.row.forEachIndexed { i, hue ->
                            Lever(i + 1, hue, panel.set[i], labels, live, { move("T$i") }, Modifier.weight(1f))
                        }
                    }
                    Button(onClick = { move("L") }, enabled = live, modifier = Modifier.fillMaxWidth()) { Text(if (solved) "Locked in ✓" else "Lock the switches in") }
                }
                Kind.SYMBOLS -> panel.grid.chunked(3).forEach { rowSyms ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowSyms.forEach { sym ->
                            val order = panel.pressed.indexOf(sym)
                            Surface(
                                onClick = { move("P${sym.code}") },
                                enabled = live && order < 0,
                                modifier = Modifier.weight(1f).height(72.dp).alpha(if (order >= 0) 0.55f else 1f)
                                    .semantics { contentDescription = sym.label + if (order >= 0) ", pressed" else "" },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(2.dp, if (order >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(sym.glyph, fontSize = 34.sp)
                                    if (order >= 0) Text("${order + 1} ✓", Modifier.align(Alignment.TopEnd).padding(6.dp), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (view.lines.isNotEmpty() && !view.over) {
        Text("Rules you hold for other players", style = MaterialTheme.typography.titleMedium)
        view.lines.groupBy { it.owner }.forEach { (owner, held) ->
            val seat = view.seats.firstOrNull { it.id == owner }
            val kind = seat?.kind
            if (seat?.solved == true) {
                Text("${ui.nameOf(owner)}'s ${kind?.label} panel is solved ✓ — its rules are no longer needed.", style = MaterialTheme.typography.bodySmall)
            } else {
                PanelCard("For ${whose(owner)} ${kind?.label ?: ""} panel") {
                    val total = held.first().total
                    if (held.size < total) Text("You hold ${held.size} of its $total rules. Other phones hold the rest.", fontWeight = FontWeight.Bold)
                    Text(
                        when (kind) {
                            Kind.WIRES -> "Rule 1 is the first cut, rule 2 the second, and so on. Wires are numbered from the top; \"first\" and \"last\" count cut wires too."
                            Kind.SWITCHES -> "Follow the rules in number order; a later rule beats an earlier one. Switches are numbered from the left. Then they lock in."
                            Kind.SYMBOLS -> "Together the rules allow exactly one order. Pressing a wrong symbol is a mistake."
                            null -> ""
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                    held.sortedBy { it.number }.forEach {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                                Text("${it.number}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                            }
                            Text(it.line.text(whose), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }

    SeatChips(ui, view.seats.map { it.id to "${it.kind.label}${if (it.solved) " ✓ solved" else ""}" }, null)
}
