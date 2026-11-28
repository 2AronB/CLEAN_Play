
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
        "Match the top card's suit or number.",
        "Eights are wild: play one on anything and name the next suit.",
        "Nothing fits? Draw one. Play it if it fits; if not, your turn ends.",
        "First to run out of cards wins.",
    )
    LiarsDice.id -> listOf(
        "Everyone rolls in secret.",
        "Take turns bidding how many of one face are on the whole table: \"four 3s\".",
        "Each bid goes higher: more dice, or a higher face.",
        "Doubt it? Call liar. All dice are shown; whoever was wrong loses one.",
        "Last player with dice wins. Nothing is wild.",
        "Bigger tables start with fewer dice. The host can change it.",
    )
    Defuse.id -> listOf(
        "Your phone shows one panel. Its rules are on other phones; you hold rules for theirs.",
        "Say what you see. Listen. Then cut, flip or press.",
        "Wires: rule 1 is the first cut, rule 2 the second. Count from the top, cut wires included.",
        "Switches: follow rules in order; a later rule wins. Count from the left. Flipping is free; locking in wrong is a mistake.",
        "Symbols: the rules allow exactly one order. A wrong press is a mistake.",
        "Rules may ask about someone's lamp or the serial number, which is split across phones.",
        "${Defuse.MAX_MISTAKES} mistakes are forgiven. One more, or 0:00, and it's over.",
        "All panels solved? Everyone turns a key, in an order you work out together.",
    )
    Impostor.id -> listOf(
        "Everyone sees the same secret word, except the impostor, who sees only the category.",
        "In the order shown, each say one word about it, out loud. Go round twice.",
        "Too obvious helps the impostor. Too vague and you look like one.",
        "Then vote, in secret, for the impostor.",
        "Caught? The impostor gets one guess at the word to steal the win. Wrong person or a tie: the impostor wins.",
    )
    Telephone.id -> listOf(
        "Everyone writes a short phrase.",
        "It passes on: the next player draws it, the next describes the drawing, and so on.",
        "You only see the step before yours.",
        "At the end, each chain is shown step by step. No points: just watch it go wrong.",
    )
    Vote.id -> listOf(
        "Ten prompts, answered in secret.",
        "\"Who\" prompts: pick a player (you too). Picked the room's favourite? +1.",
        "Number prompts: pick 1 to 10. Closest to the room's average: +1.",
        "Then see every answer, talk, and tap Next.",
        "Most points wins.",
    )
    Bluff.id -> listOf(
        "Seven rounds. Each shows a true fact with a blank.",
        "Write a fake answer that sounds true.",
        "Pick the real one from the mix (not your own).",
        "+2 for picking the truth. +1 for each player your fake fools.",
        "Most points wins.",
    )
    BidGame.id -> listOf(
        "Everyone holds cards 1 to 13. Each round turns up a prize from 1 to 13.",
        "Bid one card in secret. You can change it until all have bid.",
        "The highest bid nobody matched wins the prize's points.",
        "All matched? The prize carries over to the next one.",
        "Each card is used once. Highest score after 13 rounds wins.",
    )
    Charades.id -> listOf(
        "Take turns acting: two each with 3–5 players, one each with 6 or more.",
        "Your turn: tap Start for a word and 60 seconds. No talking, no pointing.",
        "Everyone else shouts guesses.",
        "Guessed? Tap Got it, then who: you both score 1. Skip for no points.",
        "Most points wins.",
    )
    Heist.id -> listOf(
        "You're a bank crew. Three stages, one task each per stage.",
        "Your task's rule is on someone else's phone: tell them your light and number, set what they say.",
        "Wrong settings, slow tasks and faults add heat. Too much and the police arrive.",
        "Often one of you is an undercover cop, trying to make 2 or 3 tasks fail.",
        "After each stage, anyone can call an arrest vote (+1 heat). You never learn if it was right.",
        "At the end, name the cop or say there was none. Wrong and everyone goes down.",
    )
    Hearts.id -> listOf(
        "First, say who sits on your left.",
        "Each round, pass 3 cards (2 with 7–8 players): left, right, across, then none.",
        "2♣ leads first. Follow suit if you can. Highest of the suit led takes the trick and leads.",
        "No points on the first trick. Hearts can't lead until one is played.",
        "Hearts are 1 point each, Q♠ 13. Take them all to shoot the moon: everyone else gets 26.",
        "Reach the host's target and the lowest score wins.",
    )
    Crew.id -> listOf(
        "Crew a submarine together, in real time, through three legs.",
        "Everyone sees the same meters. Each runs a station only they see: say what you see.",
        "Every control costs something: speed is loud, scrubbers hum, pumps are loud.",
        "Only Sonar hears patrols. While one is overhead, stay under the noise line. Heard three times and you're found.",
        "Stay in the safe depth. Lose the air or the hull and it's over.",
    )
    Herd.id -> listOf(
        "Eight questions, like \"Name a pizza topping\". Give the answer most people will.",
        "Answers stay secret until all are in.",
        "The biggest matching group scores 1 each (a tie: all of them). No match, no points.",
        "Different spelling? Tap two answers to join them.",
        "Most points wins.",
    )
    Categories.id -> listOf(
        "Three rounds: one letter, six categories.",
        "Write an answer for each, starting with the letter, before time's up.",
        "Each answer scores 1, unless it's the wrong letter, someone else wrote it too, or most others vote it down.",
        "Most points wins.",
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
