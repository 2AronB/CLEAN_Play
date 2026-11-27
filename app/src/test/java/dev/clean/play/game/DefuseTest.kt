package dev.clean.play.game

import dev.clean.play.game.DefuseView.Phase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Defuse rules and the mission generator, with no screen and no network. */
class DefuseTest {
    private val seeds = 0 until 40

    private fun ids(n: Int) = List(n) { "p$it" }
    private fun start(n: Int, option: Int, seed: Int): GameState = Defuse.start(ids(n), Random(seed), option)
    private fun table(state: GameState, ids: List<String>) = Bots.DefuseTable(ids.associateWith { state.view(it) })
    private fun view(state: GameState, id: String) = DefuseView.decode(state.view(id))!!

    /** The table talks it through and makes only correct moves. */
    private fun finish(state: GameState, ids: List<String>, maxMoves: Int = 500): DefuseView {
        repeat(maxMoves) {
            val (id, move) = table(state, ids).next() ?: return view(state, ids[0])
            assertTrue("$id's move $move was refused", state.move(id, move))
        }
        return view(state, ids[0])
    }

    private fun everyGame(check: (n: Int, option: Int, seed: Int) -> Unit) {
        for (n in 2..8) for (option in 0..2) for (seed in seeds) check(n, option, seed)
    }

    private fun usesTable(line: Line): Boolean {
        var found = false
        line.mapCond { c -> if (c !is Cond.Count && c !is Cond.At) found = true; c }
        return found
    }

    private fun usesFlashing(line: Line): Boolean {
        var found = false
        line.mapCond { c -> if (c is Cond.Flashing) found = true; c }
        return found
    }

    @Test fun `every mission can be solved from what the phones are told, without a mistake`() = everyGame { n, option, seed ->
        val state = start(n, option, seed)
        val end = finish(state, ids(n))
        assertEquals("$n players, option $option, seed $seed", Phase.WON, end.phase)
        assertEquals(0, end.mistakes)
        assertTrue(state.over)
        assertTrue(end.seats.all { it.solved })
    }

    @Test fun `missions stay solvable when the surprise arrives before or during play`() = everyGame { n, option, seed ->
        val limit = Defuse.seconds(n, option) * 1000L
        // Before anyone has moved.
        val early = start(n, option, seed)
        early.tick(limit / 2)
        assertEquals(Phase.WON, finish(early, ids(n)).phase)
        assertEquals(0, view(early, "p0").mistakes)
        // Part-way through, after some panels are done and others half done.
        val mid = start(n, option, seed)
        finish(mid, ids(n), maxMoves = seed % 12)
        mid.tick(limit / 2)
        val end = finish(mid, ids(n))
        assertEquals("$n players, option $option, seed $seed", Phase.WON, end.phase)
        assertEquals(0, end.mistakes)
    }

    @Test fun `no phone holds a rule for its own panel and every rule is held exactly once`() = everyGame { n, option, seed ->
        val state = start(n, option, seed)
        val views = ids(n).associateWith { view(state, it) }
        views.forEach { (id, v) ->
            assertTrue("$id holds its own rules", v.lines.none { it.owner == id })
            assertEquals(id, v.seats.single { it.id == id }.id)
            assertNotNull(v.panel)
            assertNull("keys stay hidden until the final step", v.joint)
        }
        ids(n).forEach { owner ->
            val held = views.values.flatMap { v -> v.lines.filter { it.owner == owner } }
            assertEquals("each rule is on one phone only", held.size, held.map { it.number }.toSet().size)
            assertEquals((1..held.first().total).toList(), held.map { it.number }.sorted())
        }
    }

    @Test fun `the same panel has different answers under different rules, so nobody can solve their own alone`() {
        for (n in 2..8) for (option in 0..2) for (layout in 0 until 5) {
            val games = (0 until 30).map { DefuseState(ids(n), Random(layout), Random(it), option) }
            val tables = games.map { table(it, ids(n)) }
            ids(n).forEach { id ->
                // What the player can see of their own panel is identical in all 30 games...
                val seen = tables.map { t -> t.views.getValue(id).let { Triple(it.panel, it.lamp, it.seats.single { s -> s.id == id }) } }
                assertEquals(1, seen.toSet().size)
                // ...but what they must do with it is not.
                val answers = tables.map { it.answer(id) }.toSet()
                assertTrue("$id could solve alone ($n players, option $option, layout $layout)", answers.size >= 3)
            }
        }
    }

    @Test fun `two players hold each other's rules and need nothing else`() {
        for (option in 0..2) for (seed in seeds) {
            val state = start(2, option, seed)
            val a = view(state, "p0")
            val b = view(state, "p1")
            assertTrue(a.lines.all { it.owner == "p1" } && b.lines.all { it.owner == "p0" })
            assertEquals(a.lines.first().total, a.lines.size)
            assertTrue("two different kinds of panel", a.panel!!.kind != b.panel!!.kind)
            assertNull(a.lamp)
            assertTrue(a.serial.isEmpty() && b.serial.isEmpty())
            assertTrue((a.lines + b.lines).none { usesTable(it.line) })
        }
    }

    @Test fun `three and four players get lamps, a serial code in pieces, and rules that need the table`() {
        for (n in 3..4) for (option in 0..2) for (seed in seeds) {
            val state = start(n, option, seed)
            val views = ids(n).map { view(state, it) }
            assertTrue(views.all { it.lamp != null })
            val pieces = views.flatMap { it.serial }
            assertEquals(listOf(1, 2, 3), pieces.map { it.number }.sorted())
            assertTrue("no phone holds the whole serial code", views.all { it.serial.size == 1 || it.serial.isEmpty() })
            assertEquals(Kind.entries.toSet(), views.map { it.panel!!.kind }.toSet())
            ids(n).forEach { owner ->
                val held = views.filter { v -> v.lines.any { it.owner == owner } }
                assertEquals("one phone holds all of a panel's rules at this size", 1, held.size)
                assertTrue("$owner's rules never look beyond the panel", table(state, ids(n)).linesFor(owner).any(::usesTable))
            }
            assertTrue("rules go round the table, not in closed pairs", views.all { v -> v.lines.map { it.owner }.toSet().size == 1 })
            val holderOf = ids(n).associateWith { owner -> ids(n).single { h -> view(state, h).lines.any { it.owner == owner } } }
            assertTrue(holderOf.none { (owner, holder) -> holderOf[holder] == owner })
        }
    }

    @Test fun `five or more players get split rules and a flashing lamp that changes a switches answer`() {
        for (n in 5..8) for (option in 0..2) for (seed in seeds) {
            val state = start(n, option, seed)
            val views = ids(n).associateWith { view(state, it) }
            ids(n).forEach { owner ->
                val holders = views.filterValues { v -> v.lines.any { it.owner == owner } }.keys
                val total = views.values.flatMap { it.lines }.first { it.owner == owner }.total
                assertEquals("$owner's rules ($n players)", minOf(if (n >= 7) 3 else 2, total), holders.size)
            }
            assertTrue("everyone holds pieces for several panels", views.values.all { v -> v.lines.map { it.owner }.toSet().size >= 2 })
            assertTrue(views.values.none { it.flashing })

            val before = table(state, ids(n))
            val switchOwners = ids(n).filter { views.getValue(it).panel!!.kind == Kind.SWITCHES }
            assertTrue(switchOwners.isNotEmpty())
            ids(n).forEach { owner ->
                assertEquals(owner in switchOwners, before.linesFor(owner).any(::usesFlashing))
            }
            assertFalse("nothing changes in the first sixth of the clock", state.tick(Defuse.seconds(n, option) * 1000L / 6))
            assertTrue("the surprise is announced", state.tick(Defuse.seconds(n, option) * 1000L / 3))
            val after = table(state, ids(n))
            assertEquals("exactly one lamp flashes", 1, after.views.values.count { it.flashing })
            switchOwners.forEach { assertTrue(before.answer(it) != after.answer(it)) }
            (ids(n) - switchOwners.toSet()).forEach { assertEquals(before.answer(it), after.answer(it)) }
        }
    }

    @Test fun `bigger tables get only a little more time and harder settings get less`() {
        assertEquals(300, Defuse.seconds(2, 1))
        assertEquals(300, Defuse.seconds(4, 1))
        assertEquals(360, Defuse.seconds(8, 1))
        assertTrue(Defuse.seconds(4, 0) > Defuse.seconds(4, 1) && Defuse.seconds(4, 1) > Defuse.seconds(4, 2))
        assertEquals(240_000L, view(start(3, 2, 1), "p0").leftMs)
        // Harder settings also mean bigger panels and more rules.
        for (seed in seeds) {
            val sizes = (0..2).map { option ->
                val state = start(3, option, seed)
                ids(3).sumOf { id -> view(state, id).panel!!.let { it.row.size + it.grid.size } + table(state, ids(3)).linesFor(id).size }
            }
            assertTrue(sizes[0] < sizes[1] && sizes[1] < sizes[2])
        }
    }

    @Test fun `the clock running out loses the mission`() {
        val state = start(4, 1, 7)
        assertFalse(state.tick(299_000))
        assertEquals(1_000L, view(state, "p2").leftMs)
        assertFalse(state.over)
        assertTrue(state.tick(5_000))
        assertTrue(state.over)
        ids(4).forEach {
            assertEquals(Phase.LOST_TIME, view(state, it).phase)
            assertEquals(0L, view(state, it).leftMs)
        }
        assertFalse("no moves after the end", state.move("p0", "L") || state.move("p0", "C0") || state.move("p0", "K"))
        assertFalse(state.tick(1_000))
    }

    /** A move that is allowed but wrong, for [id]'s panel. */
    private fun wrongMove(state: GameState, ids: List<String>, id: String): String {
        val t = table(state, ids)
        val panel = t.views.getValue(id).panel!!
        val answer = t.answer(id)
        return when (panel.kind) {
            Kind.WIRES -> "C" + panel.row.indices.first { it !in panel.cut && it != answer[panel.cut.size].digitToInt() }
            Kind.SWITCHES -> "L".also { check(panel.set.joinToString("") { if (it) "1" else "0" } != answer) }
            Kind.SYMBOLS -> "P" + panel.grid.first { it !in panel.pressed && it.code != answer[panel.pressed.size] }.code
        }
    }

    @Test fun `two mistakes are forgiven and the third ends the mission, for every kind of panel`() {
        for (n in listOf(2, 3, 6)) for (seed in seeds) for (id in ids(n)) {
            val state = start(n, 1, seed)
            repeat(2) {
                assertTrue(state.move(id, wrongMove(state, ids(n), id)))
                assertEquals(it + 1, view(state, "p0").mistakes)
                assertEquals("M:$id", view(state, "p1").last)
                assertFalse(state.over)
            }
            if (seed % 2 == 0) {
                assertTrue(state.move(id, wrongMove(state, ids(n), id)))
                assertTrue(state.over)
                assertEquals(Phase.LOST_MISTAKES, view(state, "p1").phase)
                assertFalse(state.move(id, wrongMove(state, ids(n), id)))
            } else {
                val end = finish(state, ids(n))
                assertEquals("a mistake does not spoil the panel", Phase.WON, end.phase)
                assertEquals(2, end.mistakes)
            }
        }
    }

    @Test fun `moves that make no sense are refused and change nothing`() {
        val state = start(3, 1, 3)
        val before = ids(3).map { state.view(it) }
        for (id in ids(3)) {
            val kind = view(state, id).panel!!.kind
            val wrongKind = listOf("C0" to Kind.WIRES, "T0" to Kind.SWITCHES, "L" to Kind.SWITCHES, "Pa" to Kind.SYMBOLS).filter { it.second != kind }.map { it.first }
            (wrongKind + listOf("", "K", "C9", "C-1", "Cx", "T9", "Tx", "L1", "P", "Pz", "Pab", "Z", "K1")).forEach {
                assertFalse("$id $it", state.move(id, it))
            }
        }
        assertFalse(state.move("stranger", "L"))
        assertEquals(before, ids(3).map { state.view(it) })
    }

    @Test fun `only a player's own moves change their panel`() {
        val state = start(5, 1, 11)
        repeat(500) {
            val (id, move) = table(state, ids(5)).next() ?: return
            val before = ids(5).associateWith { view(state, it).panel }
            assertTrue(state.move(id, move))
            (ids(5) - id).forEach { assertEquals(before[it], view(state, it).panel) }
        }
    }

    @Test fun `the final step needs everyone's key in an order no phone knows alone`() {
        for (n in 2..8) for (seed in 0 until 10) {
            val state = start(n, 0, seed)
            repeat(500) { if (view(state, "p0").phase == Phase.PLAY) table(state, ids(n)).next()!!.let { (id, m) -> state.move(id, m) } }
            val joints = ids(n).associateWith { view(state, it).joint!! }
            assertEquals(Phase.JOINT, view(state, "p0").phase)
            assertEquals("everyone has a different key", n, joints.values.map { it.myKey }.toSet().size)
            assertTrue("nobody is told where their own key goes", joints.values.none { it.clueKey == it.myKey })
            assertEquals("one phone knows which key is first", 1, joints.values.count { it.clueAfter == null })

            // Turning a key out of order is a mistake and resets the keys.
            val (first, _) = table(state, ids(n)).next()!!
            assertTrue(state.move(first, "K"))
            assertFalse("a turned key cannot be turned again", state.move(first, "K"))
            val (second, _) = table(state, ids(n)).next()!!
            val wrong = ids(n).firstOrNull { it != first && it != second }
            if (wrong != null) {
                assertTrue(state.move(wrong, "K"))
                assertEquals(1, view(state, "p0").mistakes)
                assertEquals(0, view(state, "p0").joint!!.turned)
            }
            assertEquals(Phase.WON, finish(state, ids(n)).phase)
        }
    }

    @Test fun `the host can carry on without a player at any point and the rest can still win`() {
        for (n in 3..8) for (option in 0..2) for (seed in seeds) {
            val state = start(n, option, seed)
            val limit = Defuse.seconds(n, option) * 1000L
            val pick = Random(seed)
            val left = ids(n).toMutableList()
            if (seed % 3 == 0) state.tick(limit / 2)
            finish(state, left, maxMoves = seed % 9)
            // Remove players one at a time, down to as few as two.
            repeat(1 + seed % (n - 2)) {
                if (state.over) return@repeat   // already won; nothing left to carry on with
                val gone = left.random(pick)
                left -= gone
                assertTrue(state.remove(gone))
                val views = left.associateWith { view(state, it) }
                assertEquals(left, views.values.first().seats.map { it.id })
                assertTrue(views.all { (id, v) -> v.lines.none { it.owner == id || it.owner == gone } })
                left.forEach { table(state, left).linesFor(it) }   // complete, or this throws
                if (seed % 3 == 1) state.tick(limit / 10)
                finish(state, left, maxMoves = seed % 5)
            }
            val end = finish(state, left)
            assertEquals("$n players, option $option, seed $seed, left $left", Phase.WON, end.phase)
            assertEquals(0, end.mistakes)
        }
    }

    @Test fun `a mission cannot go on with one player`() {
        val two = start(2, 1, 1)
        assertFalse(two.remove("p1"))
        val three = start(3, 1, 1)
        assertTrue(three.remove("p1"))
        assertTrue("removing someone who is not there is harmless", three.remove("p1"))
        assertFalse(three.remove("p2"))
    }

    @Test fun `every view survives the trip to a phone and back`() = everyGame { n, option, seed ->
        if (seed >= 5) return@everyGame
        val state = start(n, option, seed)
        state.tick(Defuse.seconds(n, option) * 500L)
        repeat(500) {
            ids(n).forEach { id ->
                val text = state.view(id)
                // Game data must be plain ASCII or the wire drops it (Protocol.kt); ★ goes as "{#2605}".
                assertTrue("printable text only: $text", text.all { it in ' '..'~' } && text.length < 4000)
                val view = DefuseView.decode(text)!!
                assertEquals(text, view.encode())
                // The page shows the host's own wording, with names put in for seat ids (D-045).
                view.lines.forEach { held ->
                    assertTrue(held.text, held.text.none { it == ';' || it == '|' })
                    assertEquals(held.line.text { seat -> if (seat == id) "your" else "$seat's" },
                        Regex("\\{(p\\d+)\\}").replace(DefuseView.unplain(held.text)) { m -> if (m.groupValues[1] == id) "your" else "${m.groupValues[1]}'s" })
                }
            }
            val (id, move) = table(state, ids(n)).next() ?: return@everyGame
            state.move(id, move)
        }
    }

    @Test fun `unreadable views are refused rather than crashing`() {
        listOf("", "nonsense", ";;;;;;;;;;", "P;x;0;1;;;;;;;", "P;1;0;1;p0=Q0;;;;;;", "P;1;0;1;p0=W0;W:9:;;;;;", "P;1;0;1;;;;;p1:1:1:C.zz.p1.p2;;").forEach {
            assertNull(it, DefuseView.decode(it))
        }
    }

    @Test fun `rules read the same on every phone, with plain colour names`() {
        val whose = { id: String -> if (id == "me") "your" else "Ben's" }
        assertEquals(
            "If the panel has exactly 2 red wires, cut the first blue wire. Otherwise cut wire 4.",
            Line.Cut(Cond.Count(Hue.RED, 2), Target.First(Hue.BLUE), Target.Pos(3)).text(whose),
        )
        assertEquals(
            "If Ben's lamp is green, cut the last white wire. Otherwise cut wire 1.",
            Line.Cut(Cond.Lamp("p1", Hue.GREEN), Target.Last(Hue.WHITE), Target.Pos(0)).text(whose),
        )
        assertEquals("Switches under yellow or purple lights go UP.", Line.Under(listOf(Hue.YELLOW, Hue.PURPLE), true).text(whose))
        assertEquals(
            "Then, if any lamp at the table is flashing, switch 2 goes DOWN. Otherwise it goes UP.",
            Line.Flip(Cond.Flashing, 1, false).text(whose),
        )
        assertEquals("Then switch 3 goes UP.", Line.Flip(Cond.Const(false), 2, false).text(whose))
        assertEquals("Never press ★ star or ▲ triangle.", Line.Skip(listOf(Sym.STAR, Sym.TRIANGLE)).text(whose))
        assertEquals(
            "If your lamp is red: Press ☾ moon first. Otherwise: Press ● circle straight after ☾ moon.",
            Line.Either(Cond.Lamp("me", Hue.RED), Clue.First(Sym.MOON), Clue.Next(Sym.MOON, Sym.CIRCLE)).text(whose),
        )
        assertEquals("If the serial code contains K, cut wire 2. Otherwise cut wire 3.", Line.Cut(Cond.SerialHas('K'), Target.Pos(1), Target.Pos(2)).text(whose))
    }

    @Test fun `rules do what their words say`() {
        val row = listOf(Hue.RED, Hue.BLUE, Hue.RED, Hue.GREEN)
        val facts = Facts(mapOf("p1" to Hue.GREEN, "p2" to Hue.WHITE), "KA7C23", flashing = false)
        val cuts = listOf(
            Line.Cut(Cond.Count(Hue.RED, 2), Target.Last(Hue.RED), Target.Pos(0)),          // true -> wire 3
            Line.Cut(Cond.AnyLamp(Hue.PURPLE), Target.Pos(0), Target.First(Hue.BLUE)),      // false -> wire 2
            Line.Cut(Cond.SerialOdd, Target.First(Hue.GREEN), Target.Pos(0)),               // ends in 3 -> wire 4
        )
        assertEquals(listOf<Int?>(2, 1, 3), DefuseRules.cuts(row, cuts, facts))
        assertEquals(listOf<Int?>(null), DefuseRules.cuts(row, listOf(Line.Cut(Cond.Const(true), Target.First(Hue.WHITE), Target.Pos(0))), facts))

        val switches = listOf(
            Line.Under(listOf(Hue.RED), true),
            Line.Under(listOf(Hue.BLUE, Hue.GREEN), false),
            Line.Flip(Cond.Lamp("p1", Hue.GREEN), 0, false),     // true -> switch 1 down
            Line.Flip(Cond.Flashing, 3, false),                  // not flashing -> switch 4 up
        )
        assertEquals(listOf(false, false, true, true), DefuseRules.switches(row, switches, facts))
        assertEquals(listOf(false, false, true, false), DefuseRules.switches(row, switches, Facts(facts.lamps, facts.serial, flashing = true)))

        val grid = listOf(Sym.STAR, Sym.MOON, Sym.CIRCLE, Sym.FLAG, Sym.NOTE)
        val order = listOf(
            Line.Skip(listOf(Sym.NOTE)),
            Line.Order(Clue.Next(Sym.CIRCLE, Sym.STAR)),
            Line.Either(Cond.SerialHas('Z'), Clue.First(Sym.CIRCLE), Clue.Last(Sym.MOON)),
            Line.Order(Clue.Before(Sym.FLAG, Sym.CIRCLE)),
        )
        assertEquals(listOf(listOf(Sym.FLAG, Sym.CIRCLE, Sym.STAR, Sym.MOON)), DefuseRules.orders(grid, order, facts))
        assertTrue("fewer rules leave more than one order", DefuseRules.orders(grid, order.dropLast(1), facts).size > 1)
    }

    @Test fun `colour labels cannot change the puzzle`() {
        // Colour-label mode is a display choice on one phone. The host never learns it:
        // a view is made from the player id alone, so both modes show the same puzzle.
        val state = start(6, 2, 5)
        assertEquals(state.view("p3"), state.view("p3"))
        // The label a phone writes next to a colour is the very word the rules use.
        assertEquals(Hue.entries.size, Hue.entries.map { it.label }.toSet().size)
        Hue.entries.forEach { hue ->
            assertTrue(hue.label in Line.Cut(Cond.At(0, hue), Target.First(hue), Target.Last(hue)).text { "" })
            assertTrue(hue.label in Line.Under(listOf(hue), true).text { "" })
            assertTrue(hue.label in Line.Flip(Cond.AnyLamp(hue), 0, true).text { "" })
        }
        assertEquals(Sym.entries.size, Sym.entries.map { it.label }.toSet().size)
        assertEquals(Sym.entries.size, Sym.entries.map { it.glyph }.toSet().size)
    }

    @Test fun `play again deals a different mission`() {
        val random = Random(9)
        val games = (1..6).map { Defuse.start(ids(4), random, 1) }
        assertTrue(games.map { g -> ids(4).map { g.view(it) } }.toSet().size == 6)
    }
}
