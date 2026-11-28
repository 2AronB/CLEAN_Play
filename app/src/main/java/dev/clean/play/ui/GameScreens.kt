
package dev.clean.play.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import dev.clean.play.game.DiceView
import dev.clean.play.game.EightsView
import dev.clean.play.game.Impostor
import dev.clean.play.game.Charades
import dev.clean.play.game.Heist
import dev.clean.play.game.Hearts
import dev.clean.play.game.Crew
import dev.clean.play.game.Herd
import dev.clean.play.game.Categories
import dev.clean.play.game.Telephone
import dev.clean.play.game.Vote
import dev.clean.play.game.Bluff
import dev.clean.play.game.Hue
import dev.clean.play.game.LiarsDice
import dev.clean.play.game.Suit

// What the app itself draws for each game: its rules (behind "? Rules") and its badge on the
// library tiles. The games themselves are drawn by the page (assets/web/index.html, D-047).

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
        "Bigger tables start with fewer dice (5 each for 2–3 players, 4 for 4–5, 3 for 6–8). The host can change it in the lobby.",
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
    )
    Telephone.id -> listOf(
        "Everyone writes a short phrase.",
        "Each phrase passes to the next player, who draws it. The next one describes that drawing in words, the next draws that, and so on.",
        "You only ever see the one step before yours.",
        "At the end, whoever started each chain shows it step by step. No points: just watch it go wrong.",
    )
    Vote.id -> listOf(
        "Ten prompts. Answer each one in secret on your phone.",
        "\"Who\" prompts: pick a player (yourself too). Everyone who picked the room's favourite scores a point (none if nobody agrees).",
        "Number prompts: pick from 1 to 10. Whoever is closest to the room's average scores a point.",
        "When everyone has answered, all answers are shown. Talk about it, then everyone taps Next.",
        "Most points after the last prompt wins.",
    )
    Bluff.id -> listOf(
        "Seven rounds. Each shows a true fact with a blank.",
        "Type a fake answer that sounds true. Nobody sees the fakes until all are in.",
        "Then every phone shows the fakes and the real answer, mixed up. Pick the one you think is true (not your own).",
        "+2 for picking the truth. +1 for each player your fake fools.",
        "After each round, see who wrote what, then everyone taps Next. Most points wins.",
    )
    BidGame.id -> listOf(
        "Everyone holds cards 1 to 13. Each round one prize card from 1 to 13 is turned up.",
        "Pick one of your cards to bid, in secret. You can change it until everyone has bid.",
        "Then all bids are shown. The highest bid that nobody else matched wins the prize and scores its value.",
        "No bid left unmatched? The prize carries over and is added to the next one.",
        "Every card you bid is used up. After 13 rounds the highest score wins; a prize still carried over is lost.",
    )
    Charades.id -> listOf(
        "Take turns to act: two turns each with 3 to 5 players, one each with 6 or more.",
        "On your turn, tap Start my turn. Your phone shows a word and a 60-second clock. Act it out: no talking, no pointing at things.",
        "Everyone else shouts guesses. Their phones never show the word.",
        "Guessed? Tap Got it, then who guessed it: you both score 1. Too hard? Skip it, no points.",
        "When time runs out, the next player starts their turn. Most points at the end wins.",
    )
    Heist.id -> listOf(
        "You are a bank crew. Three stages: Get in, The vault, Get away. Everyone has a job and one task per stage.",
        "Your phone shows your task, a light and a number. The rule for the right setting is on someone else's phone: tell them what you see, listen, then set it.",
        "A wrong setting, a task not done in time or a system fault adds heat. Too much heat and the police arrive.",
        "In about two games out of three, one of you is an undercover cop collecting evidence by making the heist sloppy (2 or 3 failed tasks).",
        "After each stage, anyone can call an arrest vote. It costs 1 heat. You are never told if you arrested the right person.",
        "After the getaway, name the cop, or say there was none. Get it wrong and everyone goes down.",
    )
    Hearts.id -> listOf(
        "First, say who sits on your left. Passing and turns follow the real table.",
        "Each round starts with a pass: pick 3 cards (2 with 7 or 8 players) for the player shown. Left, right, across, then no pass. Odd tables skip across.",
        "The 2♣ leads the first trick. Follow suit if you can; if not, play anything. The highest card of the suit led takes the trick and leads next.",
        "No hearts or Q♠ on the first trick. Hearts can't be led until one has been played.",
        "Each heart you take is 1 point, the Q♠ 13. Take every one of them and you shoot the moon: everyone else gets 26.",
        "With 3 or 5 to 8 players a few low cards are taken out so everyone gets the same number.",
        "When someone reaches the target the host picked (25 to 100), the lowest score wins.",
    )
    Crew.id -> listOf(
        "You crew a submarine together, in real time. Three legs; reach the end of each.",
        "Every phone shows the same meters. Each of you runs a different station, and only your phone sees your own system's details. Say what you see.",
        "Every control helps one thing and costs another: speed is loud and uses power; the scrubbers make air but hum; the pumps drain water but are loud.",
        "Sonar alone hears patrols coming. While one is overhead, keep the noise under the line. Heard three times and the hunter finds you.",
        "Keep inside the safe depth (the shaded band): too deep strains the hull. Lose the air or the hull and it's over.",
        "More players, more stations, and more going on. The host picks Easy, Normal or Hard.",
    )
    Herd.id -> listOf(
        "Eight simple questions, like \"Name a pizza topping.\" Type the answer you think most people will give.",
        "Answers stay secret until everyone has one in.",
        "Matching answers are grouped. Everyone in the biggest group scores a point; a tie for biggest and they all score. Nobody matched? Nobody scores.",
        "Spelled a bit differently? Anyone can tap two answers to put them together, or split them again, before everyone taps Next.",
        "Most points after the last question wins.",
    )
    Categories.id -> listOf(
        "Three rounds. Each round gives one letter and six categories, like \"A fruit\" or \"Something in a kitchen\".",
        "Before the clock runs out, write one answer for each category starting with that letter. Tap Done if you finish early.",
        "Then everyone's answers are shown. Each answer scores 1 point.",
        "No point if it starts with the wrong letter, if someone else wrote the same thing, or if more than half the others vote it down.",
        "Most points after three rounds wins. The host picks the time per round in the lobby.",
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

/** A small picture of each game, for the library tiles. */
@Composable
internal fun GameBadge(gameId: String, size: Dp = 44.dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        when (gameId) {
            CrazyEights.id -> CardFace(PlayingCard(8, Suit.SPADES), size / 1.4f)
            Hearts.id -> CardFace(PlayingCard(12, Suit.HEARTS), size / 1.4f)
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
            Heist.id -> Surface(Modifier.size(size * 0.86f), shape = RoundedCornerShape(size * 0.2f), color = MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) { Glyph("$", size * 0.5f, MaterialTheme.colorScheme.onPrimary, bold = true) }
            }
            Crew.id -> Surface(Modifier.size(size * 0.86f), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) { Glyph("⚓︎", size * 0.48f, MaterialTheme.colorScheme.onPrimary, bold = true) }
            }
            Herd.id -> Surface(Modifier.size(size * 0.86f), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) { Glyph("=", size * 0.5f, MaterialTheme.colorScheme.onPrimary, bold = true) }
            }
            Categories.id -> Surface(Modifier.size(size * 0.86f), shape = RoundedCornerShape(size * 0.2f), color = MaterialTheme.colorScheme.primary) {
                Box(contentAlignment = Alignment.Center) { Glyph("A–Z", size * 0.32f, MaterialTheme.colorScheme.onPrimary, bold = true) }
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

// ---- CLEAN Defuse ----
// Played on the page since D-045; only the library badge is drawn here.

private fun Hue.color() = when (this) {
    Hue.RED -> Color(0xFFD9362F)
    Hue.BLUE -> Color(0xFF1E78D2)
    Hue.YELLOW -> Color(0xFFFBC02D)
    Hue.GREEN -> Color(0xFF3A9140)
    Hue.WHITE -> Color(0xFFFFFFFF)
    Hue.PURPLE -> Color(0xFF8E36B0)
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
