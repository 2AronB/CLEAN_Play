package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class HeistTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int, option: Int = 1) = Heist.start(ids(count), Random(seed), option) as HeistState

    /** One phone's view, read the way the page reads it. */
    private class V(text: String) {
        val f = text.split(';')
        init { require(f.size == 22) { "fields: ${f.size} in $text" } }
        val phase get() = f[0][0]
        val heat get() = f[2].toInt()
        val arrested get() = list(f[6])
        val role get() = f[7]
        val task get() = f[10].split('|')
        val rule get() = f[11]
        val states get() = list(f[12]).associate { it.split('=').let { p -> p[0] to p[1] } }
        val events get() = list(f[13])
        val vote get() = f[17]
        val result get() = f[18].split('/')
        fun list(t: String) = if (t.isEmpty()) emptyList() else t.split(',')
    }

    private fun HeistState.seen(id: String) = V(view(id))
    private fun HeistState.active(n: Int) = ids(n).filter { it !in seen("p0").arrested }

    private fun matches(cond: String, light: Char, number: Int) = when (cond.firstOrNull()) {
        null -> true
        'C' -> light == cond[1]
        'A' -> number > cond.substring(1).toInt()
        'B' -> number < cond.substring(1).toInt()
        'E' -> number % 2 == 0
        'O' -> number % 2 == 1
        else -> error("unknown condition $cond")
    }

    /** What an honest crew works out by talking: the reader asks for light and number and reads the rule. */
    private fun HeistState.honestAnswers(n: Int): Map<String, Int> = ids(n).mapNotNull { reader ->
        val rule = seen(reader).rule
        if (rule.isEmpty()) return@mapNotNull null
        val parts = rule.split('|')
        val owner = parts[0]
        val task = seen(owner).task
        val light = task[1].single()
        val number = task[2].toInt()
        val label = parts.drop(3).map { it.split('~') }.first { matches(it[0], light, number) }[1]
        owner to task[4].split('~').indexOf(label)
    }.toMap()

    private fun HeistState.all(n: Int, move: String) = active(n).forEach { assertTrue("$it $move", move(it, move)) }

    /** Plays the current stage: everyone sets the honest answer, except [wrong] who set the next setting along. */
    private fun HeistState.playStage(n: Int, wrong: Set<String> = emptySet()) {
        val answers = honestAnswers(n)
        for ((owner, answer) in answers) {
            if (phaseNow != HeistPhase.PLAY) return
            val setting = if (owner in wrong) (answer + 1) % Heist.SETTINGS else answer
            assertTrue(move(owner, "S:$setting"))
        }
    }

    private fun seedWith(n: Int, officer: Boolean, option: Int = 1): Int =
        (1..500).first { (game(n, it, option).officerId != null) == officer }

    @Test fun `players, settings and determinism`() {
        assertTrue(runCatching { game(2, 1) }.isFailure)
        assertTrue(runCatching { game(11, 1) }.isFailure)
        assertEquals(listOf("Easy", "Normal", "Hard"), Heist.options)
        assertEquals(game(6, 4).view("p2"), game(6, 4).view("p2"))
        assertEquals(6, game(3, 1).heatLimit)
        assertEquals(6, game(4, 1).heatLimit)
        assertEquals(8, game(7, 1).heatLimit)
        assertEquals(9, game(10, 1).heatLimit)
        assertEquals(5, game(4, 1, option = 2).heatLimit)
        assertEquals(7, game(4, 1, option = 0).heatLimit)
        assertTrue(Heist in Games.all && Heist.webOnly)
    }

    @Test fun `job list is well formed`() {
        assertEquals(10, HeistJobs.all.size)
        assertEquals(10, HeistJobs.all.map { it.name }.toSet().size)
        val bad = setOf(';', ',', '=', '|', '~', '/', '.')
        HeistJobs.all.forEach { job ->
            assertEquals(Heist.SETTINGS, job.options.toSet().size)
            assertEquals(Heist.STAGES, job.tasks.size)
            (job.options + job.tasks + job.name + job.tool).forEach { text ->
                assertTrue(text, text.isNotBlank() && text.all { it in ' '..'~' && it !in bad })
            }
        }
    }

    @Test fun `an officer in about two games out of three, needing 2 or 3 pieces of evidence`() {
        val games = (1..600).map { game(5, it) }
        val share = games.count { it.officerId != null } / 600.0
        assertTrue("share $share", share in 0.58..0.75)
        assertEquals(setOf(2, 3), games.map { it.evidenceTarget }.toSet())
    }

    @Test fun `nobody else's phone is told who the officer is, or whether there is one`() {
        repeat(40) { seed ->
            val n = 3 + seed % 8
            val g = game(n, seed)
            fun check() = ids(n).forEach { id ->
                val v = g.seen(id)
                if (id == g.officerId) {
                    assertEquals("O", v.role)
                    assertEquals(g.evidenceTarget.toString(), v.f[8])
                } else {
                    assertEquals("C", v.role)
                    assertEquals("", v.f[8])
                    assertEquals("", v.f[9])
                }
                if (v.phase != 'E') assertEquals(listOf(""), v.result)
            }
            check()
            g.all(n, "R:1")
            while (g.phaseNow == HeistPhase.PLAY || g.phaseNow == HeistPhase.DEBRIEF) {
                check()
                if (g.phaseNow == HeistPhase.PLAY) g.playStage(n) else g.all(n, "R:1")
            }
            check()
        }
    }

    @Test fun `every task's rule is on one other phone, and honest play gets away with no mistakes`() {
        for (n in 3..10) for (option in 0..2) {
            val g = game(n, n * 7 + option, option)
            g.all(n, "R:1")
            repeat(Heist.STAGES) { stage ->
                assertEquals(HeistPhase.PLAY, g.phaseNow)
                val readers = ids(n).filter { g.seen(it).rule.isNotEmpty() }
                assertEquals(n, readers.size)
                val owners = readers.map { g.seen(it).rule.split('|')[0] }
                assertEquals(ids(n).toSet(), owners.toSet())
                readers.forEach { assertNotEquals(it, g.seen(it).rule.split('|')[0]) }
                // The rule has as many conditions as the difficulty asks, plus "otherwise".
                readers.forEach { r -> assertTrue(g.seen(r).rule.split('|').size - 3 in 2..option + 2) }
                g.playStage(n)
                if (stage < Heist.STAGES - 1) g.all(n, "R:1")
            }
            assertEquals(HeistPhase.FINAL, g.phaseNow)
            assertEquals(0, g.evidenceCount)
            assertTrue(g.seen("p0").events.all { it == "U" || it == "F" })
        }
    }

    @Test fun `wrong settings and the clock add heat, and count as the officer's evidence`() {
        val seed = seedWith(5, officer = true)
        val g = game(5, seed)
        val cop = g.officerId!!
        g.all(5, "R:1")
        g.playStage(5, wrong = setOf(cop))
        assertTrue(g.heatNow >= 1)
        assertEquals(1, g.evidenceCount)
        assertTrue(g.seen("p0").events.any { it.startsWith("W.$cop.") })
        g.all(5, "R:1")
        // From now on nobody touches anything: every task runs out of time.
        while (!g.over) if (g.phaseNow == HeistPhase.DEBRIEF) g.all(5, "R:1") else g.tick(1_000)
        assertEquals(HeistPhase.END, g.phaseNow)
        assertEquals("O", g.winnerCode)
        assertTrue(g.seen("p1").result[0] == "O" && g.seen("p1").result[1] == "H")
    }

    @Test fun `too much heat without an officer, everyone loses`() {
        val g = game(4, seedWith(4, officer = false))
        g.all(4, "R:1")
        g.playStage(4, wrong = ids(4).toSet())
        if (g.phaseNow == HeistPhase.DEBRIEF) {
            g.all(4, "R:1")
            g.playStage(4, wrong = ids(4).toSet())
        }
        assertEquals(HeistPhase.END, g.phaseNow)
        assertEquals("N", g.winnerCode)
    }

    @Test fun `a vote costs heat, needs more than half, and happens at most once a debrief`() {
        val g = game(5, seedWith(5, officer = false))
        g.all(5, "R:1")
        g.playStage(5)
        val before = g.heatNow
        assertFalse(g.move("p0", "A:p1"))
        assertTrue(g.move("p0", "V"))
        assertEquals(before + 1, g.heatNow)
        assertEquals(HeistPhase.VOTE, g.phaseNow)
        assertTrue(g.seen("p3").events.contains("V.p0"))
        assertFalse(g.move("p1", "A:p1"))
        assertFalse(g.move("p1", "V"))
        // Two of five on p4 is not enough.
        listOf("p0" to "A:p4", "p1" to "A:p4", "p2" to "A:-", "p3" to "A:-", "p4" to "A:p0").forEach { assertTrue(g.move(it.first, it.second)) }
        assertEquals(HeistPhase.DEBRIEF, g.phaseNow)
        assertEquals(emptyList<String>(), g.seen("p0").arrested)
        assertTrue(g.seen("p2").vote.startsWith("p0/-/"))
        assertFalse(g.move("p2", "V"))
        g.all(5, "R:1")
        g.playStage(5)
        assertTrue(g.move("p1", "V"))
        listOf("p0", "p1", "p2").forEach { assertTrue(g.move(it, "A:p4")) }
        assertTrue(g.move("p3", "A:-"))
        assertTrue(g.move("p4", "A:p0"))
        assertEquals(listOf("p4"), g.seen("p0").arrested)
        assertEquals(listOf("p1", "p4"), g.seen("p0").vote.split('/').take(2))
        // An arrested player is out: no moves.
        assertFalse(g.move("p4", "R:1"))
    }

    @Test fun `no vote can leave fewer than two in the crew`() {
        val g = game(3, seedWith(3, officer = false))
        g.all(3, "R:1")
        g.playStage(3)
        assertTrue(g.move("p0", "V"))
        listOf("p0", "p1").forEach { assertTrue(g.move(it, "A:p2")) }
        assertTrue(g.move("p2", "A:-"))
        assertEquals(listOf("p2"), g.seen("p0").arrested)
        g.active(3).forEach { assertTrue(g.move(it, "R:1")) }
        assertEquals(HeistPhase.PLAY, g.phaseNow)
        assertEquals("c", g.seen("p0").states["p2"])
        // Two left: each holds the other's rule.
        assertEquals("p1", g.seen("p0").rule.split('|')[0])
        g.playStage(3)
        if (g.phaseNow == HeistPhase.DEBRIEF) assertFalse(g.move("p0", "V"))
    }

    private fun arrest(g: HeistState, n: Int, who: String) {
        val voter = g.active(n).first { it != who }
        assertTrue(g.move(voter, "V"))
        g.active(n).forEach { assertTrue(g.move(it, if (it == who) "A:-" else "A:$who")) }
        assertTrue(who in g.seen("p0").arrested)
    }

    @Test fun `arresting the officer makes the rest easy`() {
        var checked = 0
        for (seed in 1..300) {
            val g = game(6, seed, option = 2)
            val cop = g.officerId ?: continue
            g.all(6, "R:1")
            g.playStage(6)
            if (g.phaseNow != HeistPhase.DEBRIEF) continue
            arrest(g, 6, cop)
            val heat = g.heatNow
            g.active(6).forEach { assertTrue(g.move(it, "R:1")) }
            // One condition plus "otherwise" on every rule, the cop's task covered.
            g.active(6).forEach { assertEquals(5, g.seen(it).rule.split('|').size) }
            assertEquals("c", g.seen("p0").states[cop])
            g.playStage(6)
            assertEquals(heat, g.heatNow) // no faults, the covered task never fails
            g.active(6).forEach { assertTrue(g.move(it, "R:1")) }
            g.playStage(6)
            assertEquals(HeistPhase.FINAL, g.phaseNow)
            assertEquals(heat, g.heatNow)
            checked++
        }
        assertTrue(checked > 20)
    }

    @Test fun `arresting an innocent makes their tasks fail about half the time, unseen`() {
        var failedStages = 0
        var cleanStages = 0
        for (seed in 1..200) {
            val g = game(6, seed)
            val innocent = ids(6).first { it != g.officerId }
            g.all(6, "R:1")
            g.playStage(6)
            if (g.phaseNow != HeistPhase.DEBRIEF) continue
            arrest(g, 6, innocent)
            if (g.phaseNow != HeistPhase.DEBRIEF) continue
            g.active(6).forEach { assertTrue(g.move(it, "R:1")) }
            val heat = g.heatNow
            g.playStage(6)
            // Nobody's phone says which heat was the missing skill.
            ids(6).forEach { id -> assertTrue(g.seen(id).events.none { it.startsWith("C") }) }
            assertTrue(g.heatNow >= heat)
            if (g.coveredFails > 0) failedStages++ else cleanStages++
        }
        assertTrue("failed $failedStages clean $cleanStages", failedStages > 10 && cleanStages > 10)
    }

    /** Plays to the final vote with [wrong] setting their tasks wrong in the first stage. */
    private fun toFinal(seed: Int, n: Int, wrong: Set<String> = emptySet()): HeistState {
        val g = game(n, seed, option = 0)
        g.all(n, "R:1")
        g.playStage(n, wrong)
        repeat(Heist.STAGES - 1) {
            assertEquals(HeistPhase.DEBRIEF, g.phaseNow)
            g.all(n, "R:1")
            g.playStage(n)
        }
        assertEquals(HeistPhase.FINAL, g.phaseNow)
        return g
    }

    private fun HeistState.finalVote(n: Int, pick: (String) -> String) = active(n).forEach { assertTrue(move(it, "F:${pick(it)}")) }

    @Test fun `who wins after the getaway`() {
        val n = 5
        // Officer named: the crew wins, evidence or not.
        val withCop = (1..500).first { game(n, it, 0).let { g -> g.officerId != null && g.evidenceTarget == 2 } }
        toFinal(withCop, n).let { g ->
            val cop = g.officerId!!
            g.finalVote(n) { if (it == cop) ids(n).first { x -> x != cop } else cop }
            assertEquals("C", g.winnerCode)
            assertEquals(cop, g.seen("p0").result[2])
        }
        // Officer without enough evidence: "no officer" or a wrong name.
        toFinal(withCop, n).let { g ->
            g.finalVote(n) { "-" }
            assertEquals("C", g.winnerCode)
        }
        toFinal(withCop, n).let { g ->
            val innocent = ids(n).first { it != g.officerId }
            g.finalVote(n) { if (it == innocent) g.officerId!! else innocent }
            assertEquals("N", g.winnerCode)
        }
        // Officer with enough evidence (2: their own task and the one whose rule they hold, both wrong) wins unless named.
        val g0 = game(n, withCop, option = 0)
        val cop = g0.officerId!!
        val partners = run {
            g0.all(n, "R:1")
            setOf(cop, g0.seen(cop).rule.split('|')[0])
        }
        listOf("-" to "O", "innocent" to "O", "cop" to "C").forEach { (pick, want) ->
            val g = toFinal(withCop, n, wrong = partners)
            assertTrue(g.evidenceCount >= g.evidenceTarget)
            val innocent = ids(n).first { it != cop }
            g.finalVote(n) { voter ->
                when (pick) {
                    "-" -> "-"
                    "cop" -> if (voter == cop) innocent else cop
                    else -> if (voter == innocent) ids(n).first { it != cop && it != innocent } else innocent
                }
            }
            assertEquals(pick, want, g.winnerCode)
        }
        // No officer: "no officer" wins, naming anyone loses for everyone. A tie counts as "no officer".
        val noCop = seedWith(n, officer = false, option = 0)
        toFinal(noCop, n).let { g -> g.finalVote(n) { "-" }; assertEquals("C", g.winnerCode) }
        toFinal(noCop, n).let { g -> g.finalVote(n) { if (it == "p1") "p2" else "p1" }; assertEquals("N", g.winnerCode) }
        toFinal(noCop, n).let { g ->
            val picks = mapOf("p0" to "p1", "p1" to "p0", "p2" to "p1", "p3" to "p0", "p4" to "-")
            g.finalVote(n) { picks.getValue(it) }
            assertEquals("-", g.seen("p0").result[2])
            assertEquals("C", g.winnerCode)
        }
    }

    @Test fun `results show everything`() {
        val seed = seedWith(4, officer = true, option = 0)
        val g = toFinal(seed, 4, wrong = setOf(game(4, seed, 0).officerId!!))
        g.finalVote(4) { "-" }
        val v = g.seen("p0")
        assertEquals('E', v.phase)
        assertEquals(g.officerId, v.result[3])
        assertTrue(v.f[19].startsWith("1.${g.officerId}."))
        assertTrue(v.f[20].isNotEmpty())
    }

    @Test fun `bad moves are refused and a removed player ends the game`() {
        val g = game(4, 3)
        assertFalse(g.move("p0", "S:1"))
        assertFalse(g.move("p0", "V"))
        assertFalse(g.move("p9", "R:1"))
        assertFalse(g.move("p0", "R:2"))
        g.all(4, "R:1")
        assertFalse(g.move("p0", "S:6"))
        assertFalse(g.move("p0", "S:x"))
        val answer = g.answerOf("p0")
        assertTrue(g.move("p0", "S:$answer"))
        assertFalse(g.move("p0", "S:$answer"))
        assertFalse(g.remove("p1"))
        assertNotNull(g.view("p1"))
    }

    @Test fun `a system fault is named only on one phone`() {
        for (seed in 1..100) {
            val g = game(5, seed)
            g.all(5, "R:1")
            g.playStage(5)
            val faults = ids(5).map { id -> g.seen(id).events.count { it == "F" } }
            if (faults.sum() == 0) continue
            assertEquals(1, faults.count { it > 0 })
            return
        }
        error("no seed had a fault")
    }
}
