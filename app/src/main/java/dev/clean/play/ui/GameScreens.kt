package dev.clean.play.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.clean.play.Ui
import dev.clean.play.game.Bid
import dev.clean.play.game.BidGame
import dev.clean.play.game.Card as PlayingCard
import dev.clean.play.game.CrazyEights
import dev.clean.play.game.Defuse
import dev.clean.play.game.DefuseView
import dev.clean.play.game.DiceView
import dev.clean.play.game.EightsView
import dev.clean.play.game.Impostor
import dev.clean.play.game.Charades
import dev.clean.play.game.Telephone
import dev.clean.play.game.Vote
import dev.clean.play.game.Bluff
import dev.clean.play.game.Hue
import dev.clean.play.game.Kind
import dev.clean.play.game.LiarsDice
import dev.clean.play.game.Suit
import kotlinx.coroutines.delay

// Game screens (D-040). Each game is three pieces that the shared frame in App.kt arranges:
//   Status  - stays at the top: who is playing and the thing everyone is looking at;
//   Body    - the player's own pieces; scrolls if it has to;
//   Actions - stays at the bottom, so the main button never slides off the screen.
// Rules are not repeated on the screen: the "?" in the frame opens howToPlay().
// Screens only show the view the host sent this phone and turn taps into move requests;
// the host decides what is allowed.

// Cards and dice look the same in light and dark theme, like the real things.
private val Paper = Color(0xFFFCFBF7)
private val Ink = Color(0xFF1B1B1F)
private val RedInk = Color(0xFFC62828)

/** Rules in a few short lines, shown when the player asks for them. */
internal fun howToPlay(gameId: String): List<String> = when (gameId) {
    CrazyEights.id -> listOf(
        "Play a card that matches the top card's suit or number.",
        "Eights are wild. Play one on anything and name the suit to follow.",
        "Nothing fits? Draw one card. If it fits you may play it; if not, your turn is over.",
        "First to run out of cards wins.",
    )
    LiarsDice.id -> listOf(
        "Everyone rolls in secret. Only you see your dice.",
        "Take turns bidding how many dice of one face are on the whole table: \"four 3s\".",
        "Each bid must go higher: more dice, or the same number of a higher face.",
        "Don't believe the last bid? Call liar. Every die is shown, and whoever was wrong loses one.",
        "Last player holding dice wins. Nothing is wild.",
    )
    Defuse.id -> listOf(
        "Your phone shows one panel of the device. The rules for it are on other people's phones, and you hold rules for theirs.",
        "Say what you see. Listen. Then cut, flip or press.",
        "Wires: rule 1 is the first cut, rule 2 the second, and so on. Wires are numbered from the top; \"first\" and \"last\" still count cut wires.",
        "Switches: follow the rules in number order; a later rule beats an earlier one. Switches are numbered from the left. Flipping is free. Locking in wrong is a mistake.",
        "Symbols: together the rules allow exactly one order. A wrong press is a mistake.",
        "Rules may ask about someone's lamp or the serial number, which is split across phones.",
        "${Defuse.MAX_MISTAKES} mistakes are forgiven. One more, or 0:00, and it's over.",
        "When every panel is solved, each player turns a key. Work out the order together.",
    )
    Impostor.id -> listOf(
        "Everyone's phone shows the same secret word, except the impostor's: they only see the category.",
        "Go round in the order shown. Each person says one word about the secret, out loud. Go round twice.",
        "Too obvious and the impostor catches on. Too vague and you look like the impostor.",
        "When everyone taps Ready to vote, vote for who you think it is. Votes are secret until all are in.",
        "Most votes on the impostor? They get one guess at the word to steal the win. Anyone else, or a tie, and the impostor wins.",
        "Played in the browser: guests scan the code; the host plays on this phone.",
    )
    Telephone.id -> listOf(
        "Everyone writes a short phrase.",
        "Each phrase passes to the next player, who draws it. The next one describes that drawing in words, the next draws that, and so on.",
        "You only ever see the one step before yours.",
        "At the end, whoever started each chain shows it step by step. No points: just watch it go wrong.",
        "Played in the browser: guests scan the code; the host plays on this phone.",
    )
    Vote.id -> listOf(
        "Ten prompts. Answer each one in secret on your phone.",
        "\"Who\" prompts: pick a player (yourself too). Everyone who picked the room's favourite scores a point (none if nobody agrees).",
        "Number prompts: pick from 1 to 10. Whoever is closest to the room's average scores a point.",
        "When everyone has answered, all answers are shown. Talk about it, then everyone taps Next.",
        "Most points after the last prompt wins.",
        "Played in the browser: guests scan the code; the host plays on this phone.",
    )
    Bluff.id -> listOf(
        "Seven rounds. Each shows a true fact with a blank.",
        "Type a fake answer that sounds true. Nobody sees the fakes until all are in.",
        "Then every phone shows the fakes and the real answer, mixed up. Pick the one you think is true (not your own).",
        "+2 for picking the truth. +1 for each player your fake fools.",
        "After each round, see who wrote what, then everyone taps Next. Most points wins.",
        "Played in the browser: guests scan the code; the host plays on this phone.",
    )
    BidGame.id -> listOf(
        "Everyone holds cards 1 to 13. Each round one prize card from 1 to 13 is turned up.",
        "Pick one of your cards to bid, in secret. You can change it until everyone has bid.",
        "Then all bids are shown. The highest bid that nobody else matched wins the prize and scores its value.",
        "No bid left unmatched? The prize carries over and is added to the next one.",
        "Every card you bid is used up. After 13 rounds the highest score wins; a prize still carried over is lost.",
        "Played in the browser: guests scan the code; the host plays on this phone.",
    )
    Charades.id -> listOf(
        "Take turns to act: two turns each with 3 to 5 players, one each with 6 or more.",
        "On your turn, tap Start my turn. Your phone shows a word and a 60-second clock. Act it out: no talking, no pointing at things.",
        "Everyone else shouts guesses. Their phones never show the word.",
        "Guessed? Tap Got it, then who guessed it: you both score 1. Too hard? Skip it, no points.",
        "When time runs out, the next player starts their turn. Most points at the end wins.",
        "Played in the browser: guests scan the code; the host plays on this phone.",
    )
    else -> emptyList()
}

/** Text that is part of a drawn piece: sized to the piece, not to the phone's font setting. */
@Composable
private fun Glyph(text: String, size: Dp, color: Color, modifier: Modifier = Modifier, bold: Boolean = false) {
    val sp = with(LocalDensity.current) { size.toSp() }
    Text(
        text,
        modifier,
        color = color,
        maxLines = 1,
        softWrap = false,
        style = TextStyle(fontSize = sp, lineHeight = sp * 1.15f, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
    )
}

/**
 * Everyone at the table on one compact line. The player to move is filled in and marked
 * "▶", so it never depends on colour alone; this phone's player has an outline.
 */
@Composable
internal fun Seats(ui: Ui.Playing, seats: List<Pair<String, String>>, marked: String?) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        seats.forEach { (id, detail) ->
            val on = id == marked
            val fill by animateColorAsState(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant, tween(150), label = "seat")
            Surface(
                shape = RoundedCornerShape(50),
                color = fill,
                contentColor = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                border = if (id == ui.myId && !on) BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline) else null,
            ) {
                Text(
                    (if (on) "▶ " else "") + "${ui.nameOf(id)}  $detail",
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                )
            }
        }
    }
}

/** The one line that says where the game stands. It takes the game's colour when it is this player's move. */
@Composable
private fun Headline(text: String, mine: Boolean) {
    Text(
        text,
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun Quiet(text: String, modifier: Modifier = Modifier, center: Boolean = true) {
    Text(
        text,
        modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
}

/** A tile that holds one group of pieces. */
@Composable
private fun Tray(modifier: Modifier = Modifier, title: String? = null, content: @Composable () -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (title != null) Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

/** The main button of a screen: tall enough for a thumb, always in the same place. */
@Composable
private fun MainButton(text: String, onClick: () -> Unit, enabled: Boolean, modifier: Modifier = Modifier) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 52.dp)) {
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

/** A small picture of each game, for the library tiles. */
@Composable
internal fun GameBadge(gameId: String, size: Dp = 44.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        when (gameId) {
            CrazyEights.id -> CardFace(PlayingCard(8, Suit.SPADES), size / 1.4f)
            LiarsDice.id -> Die(5, size * 0.86f)
            Defuse.id -> Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(size * 0.06f)) {
                Wire(Hue.RED, false, Modifier.fillMaxWidth(), size * 0.26f)
                Wire(Hue.YELLOW, true, Modifier.fillMaxWidth(), size * 0.26f)
                Wire(Hue.BLUE, false, Modifier.fillMaxWidth(), size * 0.26f)
            }
            Telephone.id -> Surface(Modifier.size(size * 0.86f), shape = RoundedCornerShape(size * 0.2f), color = MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) { Glyph("✎︎", size * 0.5f, MaterialTheme.colorScheme.onPrimary, bold = true) }
            }
            Vote.id -> Surface(Modifier.size(size * 0.86f), shape = RoundedCornerShape(size * 0.2f), color = MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) { Glyph("✓", size * 0.5f, MaterialTheme.colorScheme.onPrimary, bold = true) }
            }
            Impostor.id -> Surface(Modifier.size(size * 0.86f), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) { Glyph("?", size * 0.5f, MaterialTheme.colorScheme.onPrimary, bold = true) }
            }
            Bluff.id -> Surface(Modifier.size(size * 0.86f), shape = RoundedCornerShape(size * 0.2f), color = MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) { Glyph("?!", size * 0.42f, MaterialTheme.colorScheme.onPrimary, bold = true) }
            }
            BidGame.id -> Surface(
                Modifier.size(size * 0.62f, size * 0.86f),
                shape = RoundedCornerShape(size * 0.1f),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
            ) {
                Box(contentAlignment = Alignment.Center) { Glyph("13", size * 0.34f, MaterialTheme.colorScheme.onPrimaryContainer, bold = true) }
            }
            Charades.id -> {
                // A speech bubble with a slash through it: acting, no talking.
                val fill = MaterialTheme.colorScheme.primary
                val slash = MaterialTheme.colorScheme.onPrimary
                Canvas(Modifier.size(size * 0.86f)) {
                    val w = this.size.width
                    val bubbleBottom = w * 0.72f
                    drawRoundRect(fill, Offset(0f, w * 0.06f), androidx.compose.ui.geometry.Size(w, bubbleBottom - w * 0.06f), CornerRadius(w * 0.22f))
                    val tail = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w * 0.22f, bubbleBottom - 1f)
                        lineTo(w * 0.18f, w * 0.98f)
                        lineTo(w * 0.46f, bubbleBottom - 1f)
                        close()
                    }
                    drawPath(tail, fill)
                    drawLine(slash, Offset(w * 0.24f, w * 0.60f), Offset(w * 0.76f, w * 0.18f), strokeWidth = w * 0.1f, cap = StrokeCap.Round)
                }
            }
        }
    }
}

// ---- Crazy Eights ----

private fun PlayingCard.text() = "$rankLabel${suit.plain()}"
private fun PlayingCard.spoken() = "$rankLabel of ${suit.label}"
private fun Suit.ink() = if (this == Suit.HEARTS || this == Suit.DIAMONDS) RedInk else Ink

// U+FE0E asks for the plain symbol rather than a colour emoji.
private fun Suit.plain() = symbol + "︎"

/** A playing card. [lit] marks a card that can be played now: it sits a little higher. Unplayable cards are faded. */
@Composable
private fun CardFace(card: PlayingCard, width: Dp, faded: Boolean = false, lit: Boolean = false, onClick: (() -> Unit)? = null) {
    val lift by animateDpAsState(if (lit) (-8).dp else 0.dp, tween(120), label = "lift")
    val modifier = Modifier.offset { IntOffset(0, lift.roundToPx()) }.size(width, width * 1.4f).alpha(if (faded) 0.45f else 1f).semantics { contentDescription = card.spoken() }
    val shape = RoundedCornerShape(width * 0.12f)
    val border = if (lit) BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, Ink.copy(alpha = 0.3f))
    val face: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize()) {
            Glyph(card.rankLabel, width * 0.34f, card.suit.ink(), Modifier.align(Alignment.TopStart).padding(start = width * 0.1f, top = width * 0.04f), bold = true)
            Glyph(card.suit.plain(), width * 0.52f, card.suit.ink(), Modifier.align(Alignment.BottomEnd).padding(end = width * 0.1f, bottom = width * 0.04f))
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = Paper, border = border, shadowElevation = if (lit) 6.dp else 1.dp, content = face)
    } else {
        Surface(modifier = modifier, shape = shape, color = Paper, border = border, shadowElevation = 1.dp, content = face)
    }
}

/** The draw pile, face down, with the number of cards left. Tappable when this player has to draw. */
@Composable
private fun DrawPile(count: Int, width: Dp, onClick: (() -> Unit)?) {
    val modifier = Modifier.size(width, width * 1.4f).alpha(if (count == 0) 0.4f else 1f).semantics { contentDescription = "Draw pile, $count left" }
    val shape = RoundedCornerShape(width * 0.12f)
    val color = MaterialTheme.colorScheme.primary
    val on = MaterialTheme.colorScheme.onPrimary
    val border = BorderStroke(if (onClick != null) 3.dp else 1.dp, if (onClick != null) MaterialTheme.colorScheme.onSurface else Ink.copy(alpha = 0.3f))
    val back: @Composable () -> Unit = {
        Box(Modifier.fillMaxSize().padding(width * 0.09f).border(1.5.dp, on.copy(alpha = 0.6f), RoundedCornerShape(width * 0.07f)), contentAlignment = Alignment.Center) {
            Glyph("$count", width * 0.36f, on, bold = true)
        }
    }
    if (onClick != null) Surface(onClick = onClick, modifier = modifier, shape = shape, color = color, border = border, shadowElevation = 6.dp, content = back)
    else Surface(modifier = modifier, shape = shape, color = color, border = border, shadowElevation = 1.dp, content = back)
}

private fun eightsMustDraw(view: EightsView, ui: Ui.Playing) =
    view.turn == ui.myId && !view.over && view.drawn == null && view.hand.none(view::canPlay)

private fun eightsLine(view: EightsView, ui: Ui.Playing): String = when {
    view.winners.size > 1 -> "Stuck! Fewest cards: ${view.winners.joinToString { ui.nameOf(it) }}"
    view.over && view.winners.single() == ui.myId -> "You win!"
    view.over -> "${ui.nameOf(view.winners.single())} wins!"
    view.turn != ui.myId -> "${ui.nameOf(view.turn)}'s turn"
    view.drawn != null -> "You drew ${view.drawn.text()}. Play it?"
    eightsMustDraw(view, ui) -> if (view.stock == 0) "Nothing fits, nothing to draw" else "Nothing fits. Draw one."
    else -> "Your turn"
}

private fun eightsLast(view: EightsView, ui: Ui.Playing): String? {
    val last = view.last.split(':')
    if (last.size < 2) return null
    val who = ui.nameOf(last[0])
    return when (last[1]) {
        "P" -> runCatching {
            val card = PlayingCard.of(last[2])
            "$who played ${card.text()}" + if (card.rank == 8) " and called ${Suit.of(last[3].single()).label.lowercase()}" else ""
        }.getOrNull()
        "D" -> "$who drew a card"
        "N" -> "$who couldn't play or draw"
        else -> null
    }
}

/** Stays on screen: the table. The draw pile, the card to beat, and whose turn it is. */
@Composable
internal fun EightsStatus(view: EightsView, ui: Ui.Playing, canAct: Boolean, move: (String) -> Unit) {
    val mine = (view.turn == ui.myId && !view.over) || ui.myId in view.winners
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Seats(ui, view.players.map { it.first to "${it.second}" }, view.turn.takeUnless { view.over })
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            DrawPile(view.stock, 62.dp, onClick = if (eightsMustDraw(view, ui) && canAct) ({ move("D") }) else null)
            CardFace(view.top, 92.dp)
            // After an eight, the suit to follow is not the one printed on the card.
            if (view.suit != view.top.suit) {
                Surface(shape = RoundedCornerShape(16.dp), color = Paper, border = BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Glyph(view.suit.plain(), 34.dp, view.suit.ink())
                        Text(view.suit.label, color = Ink, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Column {
            Headline(eightsLine(view, ui), mine)
            eightsLast(view, ui)?.let { Quiet(it) }
        }
    }
}

/** The player's hand. Cards that can be played stand up; tap one to play it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EightsBody(view: EightsView, ui: Ui.Playing, canAct: Boolean, move: (String) -> Unit) {
    val myTurn = view.turn == ui.myId && !view.over
    var choosing by remember { mutableStateOf<PlayingCard?>(null) }

    FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        view.hand.sortedWith(compareBy({ it.suit }, { it.rank })).forEach { card ->
            val playable = myTurn && view.canPlay(card)
            CardFace(
                card, 66.dp,
                faded = myTurn && !playable,
                lit = playable,
                onClick = if (playable && canAct) ({ if (card.rank == 8) choosing = card else move("P:${card.code}") }) else null,
            )
        }
    }

    choosing?.let { card ->
        AlertDialog(
            onDismissRequest = { choosing = null },
            title = { Text("Name the suit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Suit.entries.chunked(2).forEach { pair ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { suit ->
                                val held = view.hand.count { it.suit == suit && it != card }
                                Surface(
                                    onClick = { choosing = null; move("P:${card.code}:${suit.letter}") },
                                    modifier = Modifier.weight(1f).semantics { contentDescription = suit.label },
                                    shape = RoundedCornerShape(16.dp),
                                    color = Paper,
                                    border = BorderStroke(1.dp, Ink.copy(alpha = 0.3f)),
                                ) {
                                    Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Glyph(suit.plain(), 40.dp, suit.ink())
                                        Text(suit.label, color = Ink, fontWeight = FontWeight.Bold)
                                        Text("you hold $held", color = Ink.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { choosing = null }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun EightsActions(view: EightsView, ui: Ui.Playing, canAct: Boolean, move: (String) -> Unit) {
    if (view.turn != ui.myId || view.over) return
    if (view.drawn != null) {
        MainButton("Keep it and end my turn", { move("X") }, canAct, Modifier.fillMaxWidth())
    } else if (eightsMustDraw(view, ui)) {
        MainButton(if (view.stock == 0) "Pass" else "Draw a card", { move("D") }, canAct, Modifier.fillMaxWidth())
    }
}

// ---- Liar's Dice ----

/** A die drawn with pips, so it looks the same on every phone. */
@Composable
private fun Die(face: Int, size: Dp, modifier: Modifier = Modifier, faded: Boolean = false, ring: Boolean = false) {
    val ringColor = MaterialTheme.colorScheme.primary
    Canvas(modifier.size(size).alpha(if (faded) 0.35f else 1f).semantics { contentDescription = "$face" }) {
        val s = this.size.minDimension
        val corner = CornerRadius(s * 0.2f)
        drawRoundRect(Paper, cornerRadius = corner)
        drawRoundRect(if (ring) ringColor else Ink.copy(alpha = 0.35f), cornerRadius = corner, style = Stroke(if (ring) s * 0.09f else s * 0.03f))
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
        spots.forEach { (x, y) -> drawCircle(Ink, radius = s * 0.09f, center = Offset(x, y)) }
    }
}

@Composable
private fun DiceRow(dice: List<Int>, size: Dp, highlight: Int? = null) {
    Row(horizontalArrangement = Arrangement.spacedBy(size / 6), modifier = Modifier.semantics { contentDescription = dice.joinToString(", ") }) {
        dice.forEach { Die(it, size, faded = highlight != null && it != highlight) }
    }
}

/** A bid as people say it: a number, then the face. */
@Composable
private fun BidPieces(count: Int, face: Int, big: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(if (big) 12.dp else 6.dp)) {
        Text("$count ×", style = if (big) MaterialTheme.typography.displayMedium else MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Die(face, if (big) 60.dp else 26.dp)
    }
}

/** Stays on screen: the bid everyone is arguing about, and whose turn it is. */
@Composable
internal fun DiceStatus(view: DiceView, ui: Ui.Playing) {
    val over = view.winner != null
    val myTurn = view.turn == ui.myId && !over
    val bid = view.bid
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Seats(ui, view.players.map { it.first to if (it.second == 0) "out" else "${it.second}" }, view.turn.takeUnless { over })
        when {
            over -> Headline(if (view.winner == ui.myId) "You win!" else "${ui.nameOf(view.winner.orEmpty())} wins!", view.winner == ui.myId)
            bid == null -> {
                Headline(if (myTurn) "Your turn. Open the bidding." else "${ui.nameOf(view.turn)} opens the bidding", myTurn)
                Quiet("${view.total} dice in play")
            }
            else -> {
                BidPieces(bid.count, bid.face, big = true)
                Quiet("${if (bid.by == ui.myId) "Your" else "${ui.nameOf(bid.by)}'s"} bid · ${view.total} dice in play")
                Headline(if (myTurn) "Your turn" else "${ui.nameOf(view.turn)}'s turn", myTurn)
            }
        }
    }
}

/** The player's own dice, and what the last call showed. */
@Composable
internal fun DiceBody(view: DiceView, ui: Ui.Playing) {
    val over = view.winner != null

    view.reveal?.let { r ->
        // Shown in full while it is news (no bid since); afterwards it folds down to one line.
        var open by remember(r) { mutableStateOf(false) }
        val full = view.bid == null || open
        val loser = if (r.loser == ui.myId) "You lose a die." else "${ui.nameOf(r.loser)} loses a die."
        Surface(
            onClick = { open = !open },
            enabled = view.bid != null,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BidPieces(r.bid.count, r.bid.face, big = false)
                    Text(
                        "bid, ${r.actual} on the table. $loser",
                        Modifier.weight(1f),
                        fontWeight = FontWeight.Bold,
                    )
                    if (view.bid != null) Text(if (full) "▲" else "▼")
                }
                AnimatedVisibility(full) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${ui.nameOf(r.caller)} called liar on ${if (r.bid.by == ui.myId) "you" else ui.nameOf(r.bid.by)}.", style = MaterialTheme.typography.bodyMedium)
                        r.dice.forEach { (id, dice) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(ui.nameOf(id), Modifier.weight(1f), maxLines = 1)
                                DiceRow(dice, 28.dp, highlight = r.bid.face)
                            }
                        }
                    }
                }
            }
        }
    }

    if (!over) {
        Tray(title = "Your dice") {
            if (view.mine.isEmpty()) Text("You're out of dice. Enjoy the lying from a safe distance.")
            else Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { DiceRow(view.mine.sorted(), 56.dp) }
        }
    }
}

/** Stays at the bottom on this player's turn: pick a bid, or call the last one. */
@Composable
internal fun DiceActions(view: DiceView, ui: Ui.Playing, canAct: Boolean, move: (String) -> Unit) {
    val bid = view.bid
    if (view.turn != ui.myId || view.winner != null) return
    // Start from the smallest bid that beats the current one.
    var count by remember(bid, view.total) { mutableIntStateOf(if (bid == null) 1 else if (bid.face == 6) bid.count + 1 else bid.count) }
    var face by remember(bid, view.total) { mutableIntStateOf(if (bid == null) 2 else if (bid.face == 6) 1 else bid.face + 1) }
    val valid = count in 1..view.total && Bid(count, face, ui.myId).beats(bid)

    // The game's own colour, so the steppers do not look like a third kind of button.
    val stepColors = ButtonDefaults.filledTonalButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
    Tray {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("How many", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(onClick = { count-- }, enabled = count > 1, modifier = Modifier.semantics { contentDescription = "Fewer" }, colors = stepColors) { Text("−", style = MaterialTheme.typography.titleLarge) }
            Text("$count", Modifier.width(44.dp), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            FilledTonalButton(onClick = { count++ }, enabled = count < view.total, modifier = Modifier.semantics { contentDescription = "More" }, colors = stepColors) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            (1..6).forEach { f ->
                // The chosen face sits on a filled tile and has a thick ring, so it is clear without relying on colour.
                Surface(
                    onClick = { face = f },
                    color = if (f == face) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                ) { Die(f, 40.dp, Modifier.padding(4.dp), ring = f == face) }
            }
        }
        if (!valid) Text("Go higher: more dice, or a higher face.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (bid != null) {
            // A different colour from Bid on purpose: the two do opposite things.
            OutlinedButton(
                onClick = { move("L") },
                enabled = canAct,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp).semantics { contentDescription = "Call liar on ${ui.nameOf(bid.by)}" },
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.5.dp, if (canAct) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant),
            ) { Text("Call liar", style = MaterialTheme.typography.titleMedium) }
        }
        MainButton("Bid $count × ${face}s", { move("B:$count:$face") }, canAct && valid, Modifier.weight(1.4f))
    }
}

// ---- CLEAN Defuse ----

private fun Hue.color() = when (this) {
    Hue.RED -> Color(0xFFD9362F)
    Hue.BLUE -> Color(0xFF1E78D2)
    Hue.YELLOW -> Color(0xFFFBC02D)
    Hue.GREEN -> Color(0xFF3A9140)
    Hue.WHITE -> Color(0xFFFFFFFF)
    Hue.PURPLE -> Color(0xFF8E36B0)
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

/** A small labelled fact other players will ask for. */
@Composable
private fun Fact(alert: Boolean = false, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (alert) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (alert) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { content() }
    }
}

/** Stays on screen: the clock, mistakes, and the two things other players keep asking for. */
@OptIn(ExperimentalLayoutApi::class)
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

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                clock(left),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                Text(
                    "Mistakes " + "✕".repeat(view.mistakes.coerceAtMost(3)) + "○".repeat(spare.coerceAtLeast(0)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (view.mistakes > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    if (spare == 0 && !view.over) "The next one ends it" else "${view.seats.count { it.solved }} of ${view.seats.size} panels solved",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        LinearProgressIndicator(
            progress = { (left.toFloat() / limit).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(6.dp),
            color = if (urgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        if (view.lamp != null || view.serial.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                view.lamp?.let {
                    Fact(alert = view.flashing) {
                        Text("Your lamp")
                        HueDot(it, labels)
                        if (view.flashing) Text("FLASHING", fontWeight = FontWeight.Bold)
                    }
                }
                if (view.serial.isEmpty()) Fact { Text("No serial part", color = MaterialTheme.colorScheme.onSurfaceVariant) }
                view.serial.forEach {
                    Fact {
                        Text("Serial part ${it.number}/${it.total}")
                        Text(it.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        val who = view.last.drop(2)
        val mine = who == ui.myId
        when (view.last.take(2)) {
            "M:" -> Text("${ui.nameOf(who)} made a mistake.", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
            "S:" -> Quiet(if (mine) "You solved your panel." else "${ui.nameOf(who)} solved their panel.", center = false)
            "K:" -> Quiet(if (mine) "You turned your key." else "${ui.nameOf(who)} turned their key.", center = false)
        }
    }
}

/** A wire drawn as a cable; a cut wire has a gap in the middle. */
@Composable
private fun Wire(hue: Hue, cut: Boolean, modifier: Modifier, thickness: Dp = 30.dp) {
    val edge = MaterialTheme.colorScheme.outline
    Canvas(modifier.height(thickness)) {
        val y = size.height / 2
        val ends = if (cut) listOf(0f to size.width * 0.38f, size.width * 0.62f to size.width) else listOf(0f to size.width)
        ends.forEach { (from, to) ->
            val pad = size.height * 0.3f
            drawLine(edge, Offset(from + pad, y), Offset(to - pad, y), strokeWidth = size.height * 0.56f, cap = StrokeCap.Round)
            drawLine(hue.color(), Offset(from + pad, y), Offset(to - pad, y), strokeWidth = size.height * 0.44f, cap = StrokeCap.Round)
        }
    }
}

/** One switch on the panel: its light, its number, and a lever that is up or down. */
@Composable
private fun Lever(number: Int, hue: Hue, up: Boolean, labels: Boolean, enabled: Boolean, onFlip: () -> Unit, modifier: Modifier) {
    val slide by animateDpAsState(if (up) 0.dp else 44.dp, tween(120), label = "lever")
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HueDot(hue, labels = false, size = 26.dp)
        if (labels) Text(hue.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1)
        Surface(
            onClick = onFlip,
            enabled = enabled,
            modifier = Modifier.size(48.dp, 92.dp).semantics { contentDescription = "Switch $number, ${if (up) "up" else "down"}" },
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
        ) {
            Box(Modifier.fillMaxSize().padding(5.dp), contentAlignment = Alignment.TopCenter) {
                Box(
                    Modifier.offset { IntOffset(0, slide.roundToPx()) }.size(38.dp).background(if (up) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Glyph(if (up) "▲" else "▼", 16.dp, MaterialTheme.colorScheme.surface)
                }
            }
        }
        Text(if (up) "UP" else "DOWN", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Text("$number", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The player's panel and the rules they hold for other people's. */
@Composable
internal fun DefuseBody(view: DefuseView, ui: Ui.Playing, canAct: Boolean, labels: Boolean, move: (String) -> Unit) {
    val whose = { id: String -> if (id == ui.myId) "your" else "${ui.nameOf(id)}'s" }
    val playing = view.phase == DefuseView.Phase.PLAY
    val mySeat = view.seats.firstOrNull { it.id == ui.myId }
    val solvedCount = view.seats.count { it.solved }

    if (view.over) {
        val won = view.phase == DefuseView.Phase.WON
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = if (won) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
            contentColor = if (won) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onErrorContainer,
        ) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                        DefuseView.Phase.WON -> "${clock(view.leftMs)} to spare, ${view.mistakes} of ${Defuse.MAX_MISTAKES} mistakes used."
                        DefuseView.Phase.LOST_TIME -> "$solvedCount of ${view.seats.size} panels were solved."
                        else -> "$solvedCount of ${view.seats.size} panels were solved, with ${clock(view.leftMs)} left."
                    },
                )
            }
        }
    }

    if (view.flashing && !view.over) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer) {
            Text("⚠ Your lamp is FLASHING. Tell the table.", Modifier.padding(12.dp), fontWeight = FontWeight.Bold)
        }
    }

    view.joint?.let { joint ->
        Tray(title = "Final step: turn the keys in order") {
            val clueKey = Defuse.KEYS[joint.clueKey]
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                Column(Modifier.padding(12.dp)) {
                    Text("You know", style = MaterialTheme.typography.labelLarge)
                    Text(
                        joint.clueAfter?.let { "$clueKey goes straight after ${Defuse.KEYS[it]}." } ?: "$clueKey goes first.",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text("Your key is ${Defuse.KEYS[joint.myKey]} · ${joint.turned} of ${joint.total} turned", fontWeight = FontWeight.Bold)
            Quiet("A key out of turn is a mistake and resets them all.", center = false)
        }
    }

    view.panel?.let { panel ->
        val solved = mySeat?.solved == true
        val live = canAct && playing && !solved
        Tray(title = "Your panel: ${panel.kind.label}" + if (solved) " — solved ✓" else "") {
            when (panel.kind) {
                Kind.WIRES -> panel.row.forEachIndexed { i, hue ->
                    val cut = i in panel.cut
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("${i + 1}", Modifier.width(22.dp), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        if (labels) Text(hue.label, Modifier.widthIn(min = 56.dp), fontWeight = FontWeight.Bold)
                        Wire(hue, cut, Modifier.weight(1f).semantics { contentDescription = "Wire ${i + 1}" + if (cut) ", cut" else "" })
                        FilledTonalButton(onClick = { move("C$i") }, enabled = live && !cut) { Text(if (cut) "Cut ✓" else "✂ Cut") }
                    }
                }
                Kind.SWITCHES -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    panel.row.forEachIndexed { i, hue ->
                        Lever(i + 1, hue, panel.set[i], labels, live, { move("T$i") }, Modifier.weight(1f))
                    }
                }
                Kind.SYMBOLS -> panel.grid.chunked(3).forEach { rowSyms ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowSyms.forEach { sym ->
                            val order = panel.pressed.indexOf(sym)
                            val done = order >= 0
                            Surface(
                                onClick = { move("P${sym.code}") },
                                enabled = live && !done,
                                modifier = Modifier.weight(1f).height(84.dp).semantics { contentDescription = sym.label + if (done) ", pressed" else "" },
                                shape = RoundedCornerShape(16.dp),
                                color = if (done) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                contentColor = if (done) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(2.dp, if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Glyph(sym.glyph, 38.dp, if (done) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface)
                                    if (done) Text("${order + 1} ✓", Modifier.align(Alignment.TopEnd).padding(6.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (view.lines.isNotEmpty() && !view.over) {
        view.lines.groupBy { it.owner }.forEach { (owner, held) ->
            val seat = view.seats.firstOrNull { it.id == owner }
            val kind = seat?.kind
            if (seat?.solved == true) {
                Quiet("${ui.nameOf(owner)}'s ${kind?.label} panel is solved ✓", center = false)
            } else {
                var explain by remember(owner) { mutableStateOf(false) }
                Tray(title = "Rules for ${whose(owner)} ${kind?.label ?: ""} panel") {
                    val total = held.first().total
                    if (held.size < total) Text("You hold ${held.size} of its $total rules.", fontWeight = FontWeight.Bold)
                    held.sortedBy { it.number }.forEach {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(28.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
                                Glyph("${it.number}", 15.dp, MaterialTheme.colorScheme.onPrimary, bold = true)
                            }
                            Text(it.line.text(whose), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    // The fine print is one tap away rather than under every card.
                    Text(
                        if (explain) "How to read these ▴" else "How to read these ▾",
                        Modifier.clip(RoundedCornerShape(8.dp)).clickable { explain = !explain }.padding(vertical = 6.dp),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    AnimatedVisibility(explain) {
                        Text(
                            when (kind) {
                                Kind.WIRES -> "Rule 1 is the first cut, rule 2 the second, and so on. Wires are numbered from the top; \"first\" and \"last\" count cut wires too."
                                Kind.SWITCHES -> "Follow the rules in number order; a later rule beats an earlier one. Switches are numbered from the left. Then they lock in."
                                Kind.SYMBOLS -> "Together the rules allow exactly one order. Pressing a wrong symbol is a mistake."
                                null -> ""
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    Seats(ui, view.seats.map { it.id to "${it.kind.label}${if (it.solved) " ✓" else ""}" }, null)
}

@Composable
internal fun DefuseActions(view: DefuseView, ui: Ui.Playing, canAct: Boolean, move: (String) -> Unit) {
    val joint = view.joint
    val solved = view.seats.firstOrNull { it.id == ui.myId }?.solved == true
    if (view.over) return
    if (joint != null) {
        MainButton(
            if (joint.done) "Your key (${Defuse.KEYS[joint.myKey]}) is turned ✓" else "Turn my key: ${Defuse.KEYS[joint.myKey]}",
            { move("K") }, canAct && !joint.done, Modifier.fillMaxWidth().heightIn(min = 60.dp),
        )
    } else if (view.panel?.kind == Kind.SWITCHES && !solved && view.phase == DefuseView.Phase.PLAY) {
        MainButton("Lock the switches in", { move("L") }, canAct, Modifier.fillMaxWidth())
    }
}
