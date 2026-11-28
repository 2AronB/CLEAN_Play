package dev.clean.play.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sign
import kotlin.random.Random

class CrewTest {
    private fun ids(count: Int) = List(count) { "p$it" }
    private fun game(count: Int, seed: Int = 1, option: Int = 1) = Crew.start(ids(count), Random(seed), option) as CrewState

    /** One phone's view, read the way the page reads it. */
    private class V(text: String) {
        val f = text.split(';')
        init { require(f.size == 11) { "fields: ${f.size} in $text" } }
        val phase get() = f[0][0]
        val leg get() = f[1].toInt()
        val meters get() = f[2].split('.').map { it.toInt() }
        val mine get() = f[4]
        val detail get() = if (f[6].isEmpty()) emptyList() else f[6].split('|')
        val result get() = f[8]
        val log get() = if (f[9].isEmpty()) emptyList() else f[9].split(',')
        fun part(code: Char) = detail.firstOrNull { it[0] == code }
    }

    private fun CrewState.seen(id: String) = V(view(id))
    private fun CrewState.owner(s: Station) = ownerOf(s)!!
    private fun CrewState.go(n: Int) { ids(n).forEach { assertTrue(move(it, "R:1")) } }
    private fun CrewState.run(seconds: Double) { repeat((seconds * 4).toInt()) { tick(250) } }

    @Test fun stationsScaleWithTheCrew() {
        for (n in 2..8) {
            val g = game(n)
            val all = ids(n).flatMap { g.stationsOf(it) }
            assertEquals("each station once at $n", all.size, all.toSet().size)
            assertTrue(ids(n).all { g.stationsOf(it).isNotEmpty() })
            val core = setOf(Station.HELM, Station.ENGINEERING, Station.SONAR, Station.DAMAGE)
            assertTrue("core four at $n", all.containsAll(core))
            if (n >= 4) assertEquals(Station.entries.take(n).toSet(), all.toSet())
            if (n <= 3) assertEquals(core, all.toSet())
        }
        // Helm and Sonar are never on the same phone: someone has to say what is coming.
        for (n in 2..8) for (seed in 1..10) {
            val g = game(n, seed)
            assertFalse(g.owner(Station.HELM) == g.owner(Station.SONAR))
        }
    }

    @Test fun startsAfterEveryoneIsReady() {
        val g = game(3)
        assertEquals('B', g.seen("p0").phase)
        assertFalse(g.tick(1000))
        g.move("p0", "R:1"); g.move("p1", "R:1")
        assertEquals('B', g.seen("p0").phase)
        g.move("p2", "R:1")
        assertEquals('P', g.seen("p0").phase)
        assertTrue(g.tick(250))
    }

    @Test fun onlyTheStationsOwnerCanUseIt() {
        val g = game(8)
        g.go(8)
        val helm = g.owner(Station.HELM)
        val other = ids(8).first { it != helm }
        assertFalse(g.move(other, "S:2"))
        assertTrue(g.move(helm, "S:2"))
        assertEquals(2, g.speedNow)
        assertFalse(g.move(helm, "S:4"))
        assertFalse(g.move(helm, "S"))
        assertFalse(g.move(g.owner(Station.SONAR), "M:1"))
        assertTrue(g.move(g.owner(Station.DAMAGE), "M:1"))
        assertFalse(g.move(g.owner(Station.ENGINEERING), "E:x:10"))
        assertFalse(g.move(g.owner(Station.ENGINEERING), "E:a:15"))
        assertFalse(g.move(g.owner(Station.DECOYS), "D")) // nothing loaded
        assertFalse(g.move(helm, "nonsense"))
    }

    @Test fun powerSplitAlwaysAddsUpTo100() {
        val g = game(4)
        g.go(4)
        val eng = g.owner(Station.ENGINEERING)
        for ((c, v) in listOf("e" to 70, "p" to 0, "a" to 100, "e" to 30, "p" to 40, "a" to 0, "e" to 100, "e" to 0)) {
            assertTrue(g.move(eng, "E:$c:$v"))
            assertEquals(100, g.shares.sum())
            assertEquals(v, g.shares[CrewState.CHANNELS.indexOf(c)])
            assertTrue(g.shares.all { it in 0..100 && it % 10 == 0 })
        }
    }

    @Test fun everyControlMovesMoreThanOneMeter() {
        val g = game(4)
        g.go(4); g.quiet()
        g.run(3.0)
        val quietNoise = g.noiseNow
        val power0 = g.powerNow
        g.move(g.owner(Station.HELM), "S:3")
        g.move(g.owner(Station.ENGINEERING), "E:e:50")
        g.run(4.0)
        assertTrue("faster is louder", g.noiseNow > quietNoise + 20)
        assertTrue("faster uses power", power0 - g.powerNow > 4 * 0.04)
        assertTrue("faster makes progress", g.progressNow > 3)
        // Starve the engines: the lever says full but the boat crawls.
        val p = g.progressNow
        g.move(g.owner(Station.ENGINEERING), "E:e:10")
        g.run(4.0)
        assertTrue(g.progressNow - p < 4 * 3 * 0.5 * 0.4)
        assertTrue(g.seen(g.owner(Station.HELM)).part('H')!!.split(':')[4].toInt() < 30)
    }

    @Test fun aQuietCrewLetsAPatrolPass() {
        val g = game(4)
        g.go(4); g.quiet()
        g.move(g.owner(Station.HELM), "S:1")
        g.forcePatrol()
        g.run(14.0 + g.tuning.overheadSeconds + 1)
        assertEquals(0, g.detectionsNow)
        assertEquals(-1L, g.patrolAt)
        // The log is history: not sent while sailing (it would name leaks and faults), shown between legs.
        assertTrue(g.seen("p0").log.isEmpty())
        g.setProgress(100.0)
        g.run(0.25)
        assertEquals(CrewPhase.BREAK, g.phaseNow)
        assertTrue(g.seen("p0").log.any { it.split('~')[2] == "P" })
    }

    @Test fun noPhoneIsSentTheLogWhileSailing() {
        val g = game(5)
        g.go(5); g.quiet()
        g.forceLeak()
        g.run(3.0)
        g.move(g.owner(Station.DAMAGE), "H:1")
        g.run(3.5)
        assertEquals(-1, g.leakNow)
        ids(5).forEach { assertTrue("$it gets no log mid-leg", g.seen(it).log.isEmpty()) }
    }

    @Test fun aLoudCrewIsHeard_andThreeDetectionsLose() {
        val g = game(4)
        g.go(4); g.quiet()
        g.move(g.owner(Station.HELM), "S:3")
        repeat(3) { k ->
            g.forcePatrol()
            g.run(14.0 + 3)
            assertEquals(k + 1, g.detectionsNow)
        }
        assertEquals(CrewPhase.END, g.phaseNow)
        assertEquals('D', g.lostWhy)
        assertTrue(g.seen("p1").result.startsWith("L/0/D"))
    }

    @Test fun onlySonarHearsThePatrol_andAPingGivesSeconds() {
        val g = game(6)
        g.go(6); g.quiet()
        g.forcePatrol()
        g.run(2.0)
        val sonar = g.owner(Station.SONAR)
        val contact = g.seen(sonar).part('S')!!.split(':')[3]
        assertEquals("far~-1", contact)
        for (p in ids(6).filter { it != sonar }) assertFalse(g.view(p).contains("far"))
        assertTrue(g.move(sonar, "G"))
        assertFalse("cooling down", g.move(sonar, "G"))
        g.run(0.5)
        assertEquals("far~12", g.seen(sonar).part('S')!!.split(':')[3])
    }

    @Test fun eachStationsDetailGoesOnlyToItsPhone() {
        for (n in 2..8) {
            val g = game(n)
            g.go(n)
            for (p in ids(n)) {
                val codes = g.seen(p).detail.map { it[0] }.toSet()
                val held = g.stationsOf(p).map { it.code }.toSet()
                val chart = n >= 4 && (Station.NAVIGATOR in g.stationsOf(p) || (n < 7 && Station.SONAR in g.stationsOf(p)))
                assertEquals("$n $p", held.filter { it != 'N' } .toSet() + if (chart) setOf('N') else emptySet(), codes)
            }
        }
    }

    @Test fun aLeakIsPatchedOnlyWithThePumpsOff() {
        val g = game(4)
        g.go(4); g.quiet()
        g.forceLeak(2.0)
        val dc = g.owner(Station.DAMAGE)
        g.move(dc, "M:1")
        g.move(dc, "H:1")
        g.run(4.0)
        assertEquals("pumps running: no patch", 0, g.leakNow)
        g.move(dc, "M:0")
        g.move(dc, "H:1")
        g.run(2.0)
        assertEquals(0, g.leakNow)
        g.move(dc, "H:0") // let go too early
        g.move(dc, "H:1")
        g.run(2.0)
        assertEquals(0, g.leakNow)
        g.run(1.25)
        assertEquals(-1, g.leakNow)
        val flood = g.floodingNow
        assertTrue(flood > 5)
        g.move(dc, "M:1")
        g.move(g.owner(Station.ENGINEERING), "E:p:40")
        g.run(4.0)
        assertTrue(g.floodingNow < flood / 2)
    }

    @Test fun tooDeepCrushesTheHull() {
        val g = game(4)
        g.go(4); g.quiet()
        g.move(g.owner(Station.HELM), "S:3")
        g.move(g.owner(Station.HELM), "P:1")
        g.run(120.0)
        assertEquals(CrewPhase.END, g.phaseNow)
        assertTrue(g.lostWhy == 'H')
    }

    @Test fun scrubbersOffRunsOutOfAir() {
        val g = game(6)
        g.go(6); g.quiet()
        val life = g.owner(Station.LIFE)
        g.move(life, "C:0")
        g.run(60.0)
        val air = g.airNow
        assertTrue(air < 100 - 60 * 0.5 + 1)
        assertTrue(g.move(life, "A"))
        assertFalse("once a leg", g.move(life, "A"))
        g.run(400.0)
        assertEquals('A', g.lostWhy)
    }

    @Test fun theNarrowsPushYouSideways_andOnlyTheChartShowsIt() {
        val g = game(7)
        g.go(7); g.quiet()
        g.forceNarrows()
        g.run(6.0)
        val nav = g.owner(Station.NAVIGATOR)
        assertEquals("1", g.seen(nav).part('N')!!.split(':')[4])
        assertNull(g.seen(g.owner(Station.HELM)).part('N'))
        assertNull(g.seen(g.owner(Station.SONAR)).part('N'))
        // Steering against the offset keeps it small.
        repeat(56) {
            val o = g.offsetNow
            g.move(g.owner(Station.HELM), "U:${if (abs(o) > 3) o.sign.toInt() else 0}")
            g.tick(250)
        }
        assertTrue(abs(g.offsetNow) < 30)
    }

    @Test fun noChartAndNoNarrowsForTwoOrThree() {
        val g = game(3)
        g.go(3)
        assertFalse(g.move(g.owner(Station.HELM), "U:1"))
        for (p in ids(3)) assertNull(g.seen(p).part('N'))
    }

    @Test fun threeLegsThenStars() {
        val g = game(4)
        g.go(4); g.quiet()
        g.move(g.owner(Station.HELM), "S:3")
        g.run(30.0)
        g.setProgress(99.9)
        g.run(1.0)
        assertEquals(CrewPhase.BREAK, g.phaseNow)
        val power = g.powerNow
        assertEquals('L', g.seen("p0").phase)
        assertFalse(g.tick(1000))
        g.go(4)
        assertEquals(1, g.legNow)
        assertTrue(g.powerNow > power)
        repeat(2) {
            g.setProgress(99.9)
            g.move(g.owner(Station.HELM), "S:2")
            g.run(1.0)
            if (g.phaseNow == CrewPhase.BREAK) g.go(4)
        }
        assertEquals(CrewPhase.END, g.phaseNow)
        assertEquals(' ', g.lostWhy)
        assertEquals("W/3/", g.seen("p2").result)
        assertTrue(g.over)
    }

    @Test fun removingAPlayerHandsOnTheirStations() {
        val g = game(5)
        g.go(5)
        val ballast = g.owner(Station.BALLAST)
        assertTrue(g.remove(ballast))
        assertNotNull(g.ownerOf(Station.BALLAST))
        assertFalse(g.move(ballast, "T:0:1"))
        assertTrue(g.move(g.owner(Station.BALLAST), "T:0:1"))
        val two = game(2)
        assertFalse("one player cannot sail", two.remove("p0"))
    }

    @Test fun sameSeedSameTrip() {
        fun trip(seed: Int): List<String> {
            val g = game(6, seed)
            g.go(6)
            g.move(g.owner(Station.HELM), "S:2")
            return List(200) { g.tick(500); g.view("p0") + g.view("p3") }
        }
        assertEquals(trip(7), trip(7))
        assertFalse(trip(7) == trip(8))
    }

    @Test fun viewsArePlainText() {
        val g = game(8)
        g.go(8)
        g.forcePatrol(); g.forceLeak(); g.forceNarrows()
        g.run(30.0)
        for (p in ids(8)) assertTrue(g.view(p).all { it in ' '..'~' })
    }

    // ---- Bot trips (PLAN R1 "Balancing") ----

    /**
     * A crew of bots that play somewhat like people: each station looks up only every second
     * or two, now and then does the wrong thing, and only learns what another phone alone can
     * see (Sonar's patrol, the chart, the helm's speed, the pumps) after it has been said out
     * loud: a second or three later, longer in a big noisy room, and sometimes not heard the
     * first time. Shared meters are read straight off the screen.
     */
    private class BotCrew(val g: CrewState, val n: Int, val rnd: Random, val slip: Double = 0.07) {
        val nextFor = mutableMapOf<String, Long>()
        val moves = mutableMapOf<String, Int>()
        val last = mutableMapOf<Station, String>()
        var clock = 0L

        class Snap(val patrolAt: Long, val offset: Double, val narrows: Long, val bandTarget: Double, val speed: Int, val pumps: Boolean)
        val history = ArrayDeque<Pair<Long, Snap>>()
        val chart = if (g.ownerOf(Station.NAVIGATOR) != null) Station.NAVIGATOR else Station.SONAR

        /** What [me] knows of a fact only [from]'s phone shows. */
        fun heard(from: Station, me: Station): Snap {
            if (g.ownerOf(from) == g.ownerOf(me)) return history.last().second
            var delay = 1_500L + rnd.nextLong(1_500) + 150L * (n - 2)
            if (rnd.nextDouble() < 0.2) delay += 3_000
            return history.lastOrNull { it.first <= clock - delay }?.second ?: history.first().second
        }

        fun act() {
            clock += 250
            history.addLast(clock to Snap(g.patrolAt, g.offsetNow, g.narrowsLeft, g.bandTargetNow, g.speedNow, g.pumpsOn))
            while (history.size > 200) history.removeFirst()
            // One person does one thing at a time: someone with two stations looks after one per glance.
            for (who in List(n) { "p$it" }) {
                if (clock < (nextFor[who] ?: 0L)) continue
                nextFor[who] = clock + 800 + rnd.nextLong(1400)
                val mine = g.stationsOf(who).sortedBy { it.ordinal }
                if (mine.isEmpty()) continue
                val s = mine.firstOrNull { decide(it).let { m -> m != null && m != last[it] } && rnd.nextBoolean() } ?: mine.random(rnd)
                val move = if (rnd.nextDouble() < slip) mistake(s) else decide(s)
                if (move != null && move != last[s] && g.move(who, move)) { moves[who] = (moves[who] ?: 0) + 1; last[s] = move }
            }
        }

        private fun overhead(p: Snap) = p.patrolAt > 14_000
        private fun danger(p: Snap) = p.patrolAt > 9_000

        private fun decide(s: Station): String? {
            val (lo, hi) = g.bandNow
            val mid = (lo + hi) / 2
            val sonar = heard(Station.SONAR, s)
            return when (s) {
                Station.HELM -> {
                    val c = heard(chart, s)
                    if (c.narrows >= 0 && rnd.nextBoolean()) return "U:${if (abs(c.offset) > 5) c.offset.sign.toInt() else 0}"
                    val target = mid + (c.bandTarget - mid) * 0.5
                    val wantSpeed = if (danger(sonar)) 1 else 2
                    if (wantSpeed != g.speedNow) return "S:$wantSpeed"
                    "P:${if (abs(target - g.depthNow) > 4) (target - g.depthNow).sign.toInt() else 0}"
                }
                Station.BALLAST -> {
                    val t = if (danger(sonar)) 0 else if (g.depthNow > hi - 6) -1 else if (g.depthNow < lo + 6) 1 else 0
                    "T:${rnd.nextInt(2)}:$t"
                }
                Station.ENGINEERING -> {
                    val want = intArrayOf(heard(Station.HELM, s).speed * 15, 30, if (heard(Station.DAMAGE, s).pumps) 30 else 0)
                    want[1] = 100 - want[0] - want[2]
                    val have = g.shares
                    val c = (0..2).maxBy { abs(want[it] - have[it]) }
                    if (abs(want[c] - have[c]) < 10 && g.faultNow < 0) null
                    else "E:${CrewState.CHANNELS[c]}:${(want[c] + 5) / 10 * 10}"
                }
                Station.LIFE -> when {
                    g.airNow < 30 -> if (rnd.nextBoolean()) "A" else "C:1"
                    g.filterNow < 55 -> "F"
                    danger(sonar) && g.noiseNow > g.tuning.noiseLine - 10 -> "C:0"
                    else -> "C:1"
                }
                Station.SONAR -> if (g.patrolAt in 0..12_000 && rnd.nextInt(3) == 0) "G" else null
                Station.NAVIGATOR -> null // the Navigator's job is talking: heard() carries the chart to the helm
                Station.DAMAGE -> when {
                    g.leakNow >= 0 && !overhead(sonar) -> if (g.pumpsOn) "M:0" else "H:1"
                    danger(sonar) -> "M:0"
                    g.floodingNow > 8 -> "M:1"
                    else -> "M:0"
                }
                Station.DECOYS -> when {
                    !g.loadedNow -> "L:1"
                    overhead(sonar) && g.noiseNow > g.tuning.noiseLine - 4 -> "D"
                    else -> null
                }
            }
        }

        private fun mistake(s: Station): String? = when (s) {
            Station.HELM -> listOf("S:3", "P:1", "P:-1", "U:1").random(rnd)
            Station.BALLAST -> "T:${rnd.nextInt(2)}:${rnd.nextInt(3) - 1}"
            Station.ENGINEERING -> "E:${CrewState.CHANNELS.random(rnd)}:${rnd.nextInt(11) * 10}"
            Station.LIFE -> "C:0"
            Station.DAMAGE -> "M:1"
            else -> null
        }
    }

    private data class Trip(val won: Boolean, val stars: Int, val why: Char, val minutes: Double, val perPersonPerMinute: Double, val hull: List<Double>)

    private fun botTrip(n: Int, option: Int, seed: Int): Trip {
        val g = game(n, seed, option)
        val crew = BotCrew(g, n, Random(seed * 31 + n))
        var ms = 0L
        while (!g.over && ms < 30 * 60_000L) {
            if (g.phaseNow == CrewPhase.BRIEF || g.phaseNow == CrewPhase.BREAK) g.go(n)
            crew.act()
            g.tick(250)
            ms += 250
        }
        val minutes = ms / 60_000.0
        return Trip(g.lostWhy == ' ' && g.over, g.starsNow, g.lostWhy, minutes, crew.moves.values.sum() / n / minutes, g.hullLosses)
    }

    @Test fun botTripsAreWinnableButNotFreeAtEverySize() {
        val report = StringBuilder("players option  won  stars  minutes  moves/person/min  losses(H/A/D)  hull lost to deep/flood/narrows\n")
        val normal = mutableMapOf<Int, Int>()
        val hard = mutableMapOf<Int, Int>()
        for (option in 0..2) for (n in 2..8) {
            val trips = (1..40).map { botTrip(n, option, it) }
            val won = trips.count { it.won } * 100 / trips.size
            val stars = trips.filter { it.won }.map { it.stars }.average()
            val why = "HAD".map { c -> trips.count { it.why == c } }.joinToString("/")
            val hull = (0..2).joinToString("/") { k -> "%.0f".format(trips.map { it.hull[k] }.average()) }
            report.append("%7d %6d %3d%% %6.1f %8.1f %17.1f  %-13s %s\n".format(n, option, won, if (stars.isNaN()) 0.0 else stars,
                trips.map { it.minutes }.average(), trips.map { it.perPersonPerMinute }.average(), why, hull))
            if (option == 1) normal[n] = won
            if (option == 2) hard[n] = won
            assertTrue("every trip ends at $n/$option", trips.all { it.minutes < 30 })
        }
        println(report)
        // Bots read their own station perfectly and never panic, so they win more than people will.
        normal.forEach { (n, won) -> assertTrue("Normal at $n players: $won% won", won in 60..100) }
        hard.forEach { (n, won) -> assertTrue("Hard at $n players: $won% won", won in 20..90 && won <= normal.getValue(n)) }
    }
}
