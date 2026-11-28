package dev.clean.play.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Crew (R1a, D-051): a submarine run in real time by 2–8 players, everyone on the same side.
 * Deep (R1b, not built) will put a possible mole on this same ship.
 *
 * Every phone shows the same meters (Progress, Air, Power, Hull, Noise, Depth, Detections).
 * Each player holds one or more stations; every control moves more than one meter, and each
 * station's phone alone sees its own system in detail (Sonar alone hears what is coming).
 * Three legs; reach the end of each before Air or Hull run out or the third Detection.
 *
 * The ship scales with the crew so each person's work stays about the same (PLAN R1
 * "Balancing"): four core stations, one more split off for each player from 5 to 8; at 2–3
 * players stations are shared and the ship is simpler.
 *
 * Moves: "R:1"/"R:0" ready (stations screen, between legs); "S:2" speed 0–3; "P:1" planes
 * -1 up / 0 / 1 down; "U:1" rudder -1 left / 0 / 1 right; "T:0:-1" tank 0 or 1 blow / hold /
 * fill; "E:a:40" power to e(ngines) / a(ir) / p(umps); "C:1" scrubbers; "F" new filter;
 * "A" air reserve; "G" ping; "M:1" pumps; "H:1"/"H:0" holding Patch; "L:1"/"L:0" holding
 * Load; "D" launch a decoy.
 *
 * Played in the browser only, the host too (no app screen).
 */
object Crew : GameType {
    override val id = "crew"
    override val title = "Crew"
    override val players = 2..8
    override val blurb = "Run a submarine together, in real time. Every phone is a different station."
    override val options = listOf("Easy", "Normal", "Hard")
    override val defaultOption = 1

    const val LEGS = 3

    override fun start(playerIds: List<String>, random: Random): GameState = CrewState(playerIds, random, defaultOption)
    override fun start(playerIds: List<String>, random: Random, option: Int): GameState =
        CrewState(playerIds, random, option.coerceIn(0, 2))
}

/** One station: a letter on the wire and the name on the phone. */
enum class Station(val code: Char, val label: String) {
    HELM('H', "Helm"), ENGINEERING('E', "Engineering"), SONAR('S', "Sonar"), DAMAGE('D', "Damage control"),
    BALLAST('B', "Ballast"), LIFE('L', "Life support"), NAVIGATOR('N', "Navigator"), DECOYS('Y', "Decoys");

    companion object {
        /** Who holds what at each crew size (PLAN R1 "Roles"). */
        fun sets(players: Int): List<Set<Station>> = when (players) {
            2 -> listOf(setOf(HELM, DAMAGE), setOf(ENGINEERING, SONAR))
            3 -> listOf(setOf(HELM), setOf(ENGINEERING, DAMAGE), setOf(SONAR))
            else -> entries.take(players).map { setOf(it) }
        }
    }
}

/**
 * The numbers that change with crew size and difficulty, all in one place (PLAN R1
 * "Balancing"). First guesses tuned by the bot trips in CrewTest; real tables decide.
 */
data class CrewTuning(
    val eventsPerMinute: Double,
    val atOnce: Int,
    val bandWidth: Double,
    val bandShift: Double,
    val airDrain: Double,
    val noiseLine: Double,
    val overheadSeconds: Double,
    /** How many seconds above the noise line a patrol overhead forgives. More hands, more slips. */
    val heardAfter: Double,
) {
    companion object {
        fun of(players: Int, option: Int): CrewTuning {
            val o = option.coerceIn(0, 2)
            return CrewTuning(
                eventsPerMinute = listOf(2.4, 3.0, 3.6)[o] + 0.2 * (players - 2),
                atOnce = when { players <= 3 -> 1; players <= 6 -> 2; else -> 3 },
                bandWidth = when { players <= 3 -> 32.0; players <= 5 -> 36.0; else -> 34.0 } - 2.0 * o,
                bandShift = if (players <= 3) 22.0 else 28.0,
                airDrain = listOf(0.40, 0.50, 0.60)[o],
                noiseLine = listOf(32.0, 28.0, 25.0)[o] - (if (players <= 4) 3.5 else 0.0),
                overheadSeconds = listOf(12.0, 15.0, 18.0)[o],
                heardAfter = listOf(1.3, 0.8, 0.7)[o] + 0.15 * (players - 2),
            )
        }
    }
}

enum class CrewPhase(val code: Char) { BRIEF('B'), PLAY('P'), BREAK('L'), END('E') }

class CrewState(
    playerIds: List<String>,
    private val random: Random,
    private val option: Int,
) : GameState {
    private val players = playerIds.toList()
    private val n = players.size
    private val tune = CrewTuning.of(n, option)
    private val holds: MutableMap<String, MutableSet<Station>>
    private val stations: Set<Station>

    init {
        require(n in Crew.players && players.distinct().size == n)
        val sets = Station.sets(n).shuffled(random)
        holds = players.zip(sets).associate { (p, s) -> p to s.toMutableSet() }.toMutableMap()
        stations = sets.flatten().toSet()
    }

    private val hasBallast = Station.BALLAST in stations
    private val hasLife = Station.LIFE in stations
    private val hasDecoys = Station.DECOYS in stations
    /** Who sees the chart (where the depth band goes, the narrows): the Navigator, else Sonar from 4 players; nobody at 2–3. */
    private val chartStation: Station? = when { Station.NAVIGATOR in stations -> Station.NAVIGATOR; n >= 4 -> Station.SONAR; else -> null }

    private var phase = CrewPhase.BRIEF
    private var leg = 0
    private var legMs = 0L
    private val ready = mutableSetOf<String>()

    // Meters, 0–100.
    private var progress = 0.0
    private var air = 100.0
    private var power = 100.0
    private var hull = 100.0
    private var noise = 0.0
    private var depth = 50.0
    private var detections = 0
    private var flooding = 0.0

    // The safe depth band and where it is going.
    private var bandMid = 50.0
    private var bandTarget = 50.0
    private var bandWarnMs = -1L

    // Controls.
    private var speed = 0
    private var planes = 0
    private var rudder = 0
    private val tank = doubleArrayOf(50.0, 50.0)
    private val tankMode = intArrayOf(0, 0)
    /** Power split in tens: engines, air, pumps; always adds up to 100. */
    private val share = intArrayOf(50, 30, 20)
    private var faultChannel = -1
    private var scrubbers = true
    private var filter = 100.0
    private var reserveUsed = false
    private var pingMs = 0L
    private var pingCoolMs = 0L
    private var pumps = false
    private var patching = false
    private var patchMs = 0L
    private var decoys = 2
    private var loaded = false
    private var loading = false
    private var loadMs = 0L
    private var decoyPulseMs = 0L

    // The ocean.
    private var trim = 0.0
    private var trimMs = 0L
    private var nextEventMs = 0L
    private var patrolMs = -1L
    private var exposureMs = 0L
    private var leak = -1
    private var leakRate = 0.0
    private var narrowsMs = -1L
    private var offset = 0.0
    private var current = 0.0
    private var currentMs = 0L
    private var scraped = false
    private var spikeMs = 0L
    /** Tests only: no new trouble. */
    private var calm = false

    private class Entry(val leg: Int, val second: Int, val code: Char, val arg: Int = 0)
    private val log = mutableListOf<Entry>()
    private var lost = ' '
    /** Hull lost to depth, flooding and scraping in the narrows (for the balance report). */
    private val hullLoss = doubleArrayOf(0.0, 0.0, 0.0)

    override val over: Boolean get() = phase == CrewPhase.END

    private fun owns(p: String, s: Station) = holds[p]?.contains(s) == true
    private fun note(code: Char, arg: Int = 0) { log += Entry(leg, (legMs / 1000).toInt(), code, arg) }

    // ---- How the controls work ----
    private val approachMs = 14_000L
    private val overheadMs get() = (tune.overheadSeconds * 1000).toLong()
    private fun engineNeed() = speed * 15
    private fun strength(have: Int, need: Int) = if (need <= 0) 1.0 else min(1.0, have.toDouble() / need)
    private fun dead() = power <= 0.0
    private fun effSpeed() = if (dead()) 0.0 else speed * strength(share[0], engineNeed())
    private fun scrubbing() = !dead() && (scrubbers || !hasLife)
    private fun airStrength() = if (scrubbing()) strength(share[1], 25) * (filter / 100.0) else 0.0
    private fun pumpStrength() = if (pumps && !dead()) strength(share[2], 30) else 0.0
    private fun pinging() = pingMs > 0
    private fun bandLo() = bandMid - tune.bandWidth / 2
    private fun bandHi() = bandMid + tune.bandWidth / 2

    private fun noiseTarget(): Double {
        var t = effSpeed() * 10 + (if (!scrubbing()) 0.0 else if (hasLife) 8.0 else 5.0) + (if (pumpStrength() > 0) 10.0 else 0.0)
        if (hasBallast) t += tankMode.count { it < 0 } * 8.0
        if (pinging()) t += 40.0
        if (decoyPulseMs > 0) t += 30.0
        if (spikeMs > 0) t += 22.0
        if (depth < bandLo()) t += 15.0
        return t
    }

    private fun weight(): Double {
        val tanks = if (hasBallast) ((tank[0] + tank[1]) / 2 - 50) * 0.05 else 0.0
        return tanks + trim * (if (hasBallast) 1.0 else 0.5) + flooding * 0.02
    }

    private fun depthRate() = planes * effSpeed() * (if (hasBallast) 0.8 else 1.6) + weight()

    // ---- The clock ----
    override fun tick(ms: Long): Boolean {
        if (phase != CrewPhase.PLAY || ms <= 0) return false
        var left = ms
        while (left > 0 && phase == CrewPhase.PLAY) {
            val step = min(left, 250L)
            step(step)
            left -= step
        }
        return true
    }

    private fun step(ms: Long) {
        val dt = ms / 1000.0
        legMs += ms

        // Timers.
        pingMs = max(0, pingMs - ms); pingCoolMs = max(0, pingCoolMs - ms)
        decoyPulseMs = max(0, decoyPulseMs - ms); spikeMs = max(0, spikeMs - ms)

        // Ballast tanks and the slow trim drift (a chore for whoever has the depth).
        if (hasBallast) for (i in 0..1) {
            tank[i] = (tank[i] + tankMode[i] * 10 * dt).coerceIn(0.0, 100.0)
            if (tank[i] <= 0.0 || tank[i] >= 100.0) tankMode[i] = 0
        }
        trimMs -= ms
        if (trimMs <= 0) { trim = (random.nextDouble() - 0.5) * 1.0; trimMs = 8_000L + random.nextLong(6_000L) }

        // Power and what it runs.
        val use = 0.04 + effSpeed() * 0.07 + airStrength() * 0.04 + pumpStrength() * 0.08 + (if (pinging()) 0.2 else 0.0)
        if (!dead()) { power = max(0.0, power - use * dt); if (dead()) note('Z') }
        progress = min(100.0, progress + effSpeed() * 0.5 * dt)
        air = (air + (airStrength() * tune.airDrain * 1.8 - tune.airDrain) * dt).coerceIn(0.0, 100.0)
        if (scrubbing() && hasLife) filter = max(25.0, filter - 1.2 * dt)

        // Flooding and the patch.
        flooding = (flooding + (if (leak >= 0) leakRate else 0.0) * dt - pumpStrength() * 4 * dt).coerceIn(0.0, 100.0)
        if (patching && leak >= 0 && pumpStrength() == 0.0) {
            patchMs += ms
            if (patchMs >= 3_000) { note('K', leak); leak = -1; patching = false; patchMs = 0 }
        } else patchMs = 0

        // Decoy loading.
        if (loading && !loaded && decoys > 0) { loadMs += ms; if (loadMs >= 2_000) { loaded = true; loading = false; loadMs = 0 } } else if (!loading) loadMs = 0

        // Depth, the band, the hull.
        depth = (depth + depthRate() * dt).coerceIn(0.0, 100.0)
        if (bandWarnMs > 0) {
            bandWarnMs -= ms
            if (bandWarnMs <= 0) { bandWarnMs = -1; note('B') }
        } else if (bandMid != bandTarget) {
            val move = 3.0 * dt
            bandMid = if (abs(bandTarget - bandMid) <= move) bandTarget else bandMid + move * if (bandTarget > bandMid) 1 else -1
        }
        if (depth > bandHi()) { val d = (depth - bandHi()) * 0.06 * dt; hull -= d; hullLoss[0] += d }
        hull -= flooding * 0.01 * dt; hullLoss[1] += flooding * 0.01 * dt

        // The narrows: a current pushes you sideways; only the chart shows how far.
        if (narrowsMs >= 0) {
            narrowsMs -= ms
            currentMs -= ms
            if (currentMs <= 0) { current = (random.nextDouble() * 2 - 1) * 4; currentMs = 4_000 }
            offset = (offset + (current - rudder * 6) * dt).coerceIn(-60.0, 60.0)
            if (abs(offset) > 30) { hull -= 1.5 * dt; hullLoss[2] += 1.5 * dt; if (!scraped) { scraped = true; note('S') } }
            if (narrowsMs < 0) { narrowsMs = -1; offset = 0.0 }
        }

        // Noise follows what is running, quickly.
        noise += (noiseTarget() - noise) * min(1.0, dt * 3)

        // A patrol: heard coming by Sonar, then overhead, when loud means heard.
        if (patrolMs >= 0) {
            patrolMs += ms
            if (patrolMs > approachMs) {
                if (noise > tune.noiseLine) exposureMs += ms
                if (exposureMs >= tune.heardAfter * 1000) {
                    detections++
                    note('X')
                    patrolMs = -1
                } else if (patrolMs > approachMs + overheadMs) {
                    note('P')
                    patrolMs = -1
                }
            }
        }

        events()
        hull = hull.coerceIn(0.0, 100.0)
        when {
            hull <= 0.0 -> finish('H')
            air <= 0.0 -> finish('A')
            detections >= 3 -> finish('D')
            progress >= 100.0 -> legDone()
        }
    }

    private fun activeEvents() = listOf(patrolMs >= 0, leak >= 0, narrowsMs >= 0, bandWarnMs > 0 || bandMid != bandTarget).count { it }

    /** New trouble at a steady rate for this crew size; legs 2 and 3 bring more kinds, more often. */
    private fun events() {
        if (calm || legMs < nextEventMs) return
        val gap = 60_000.0 / (tune.eventsPerMinute * (1 + 0.25 * leg))
        nextEventMs = legMs + (gap * (0.6 + random.nextDouble() * 0.8)).toLong()
        if (activeEvents() >= tune.atOnce) return
        val kinds = buildList {
            if (patrolMs < 0) { add('P'); add('P') }
            if (bandWarnMs <= 0 && bandMid == bandTarget) add('B')
            if (leg >= 1 && leak < 0) add('L')
            if (leg >= 1 && faultChannel < 0) add('F')
            if (leg >= 2 && chartStation != null && narrowsMs < 0) add('N')
            if (random.nextInt(4) == 0) add('Z')
        }
        when (kinds.randomOrNull(random)) {
            'P' -> { patrolMs = 0; exposureMs = 0 }
            'B' -> {
                bandTarget = (bandMid + (random.nextDouble() * 2 - 1) * tune.bandShift).coerceIn(tune.bandWidth / 2 + 4, 100 - tune.bandWidth / 2 - 4)
                bandWarnMs = if (chartStation != null) 12_000 else 0
            }
            'L' -> { leak = random.nextInt(LEAKS.size); leakRate = 1.2 + random.nextDouble() * 1.2; note('L', leak) }
            'F' -> {
                val c = random.nextInt(3)
                val freed = share[c]
                share[c] = 0
                share[(c + 1) % 3] += freed / 20 * 10
                share[(c + 2) % 3] += freed - freed / 20 * 10
                faultChannel = c
                note('F', c)
            }
            'N' -> { narrowsMs = 15_000; offset = 0.0; currentMs = 0; scraped = false; note('N') }
            'Z' -> spikeMs = 1_500 // the ocean makes its own noise
        }
    }

    private fun legDone() {
        note('W')
        if (leg == Crew.LEGS - 1) return finish(' ')
        phase = CrewPhase.BREAK
        ready.clear()
    }

    private fun startLeg() {
        if (phase == CrewPhase.BREAK) {
            leg++
            power = min(100.0, power + 25)
            air = min(100.0, air + 15)
        }
        progress = 0.0; legMs = 0; flooding = 0.0
        patrolMs = -1; leak = -1; narrowsMs = -1; offset = 0.0; patching = false; loading = false
        bandWarnMs = -1; bandTarget = bandMid
        decoys = 2
        reserveUsed = false
        nextEventMs = 8_000L + random.nextLong(6_000L)
        phase = CrewPhase.PLAY
    }

    private fun finish(why: Char) {
        lost = why
        phase = CrewPhase.END
    }

    private fun stars(): Int = when {
        lost != ' ' -> 0
        hull >= 70 && detections == 0 -> 3
        hull >= 40 && detections <= 1 -> 2
        else -> 1
    }

    // ---- Moves ----
    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in holds || phase == CrewPhase.END) return false
        val parts = move.split(':')
        val a = parts.getOrNull(1)?.toIntOrNull()
        val b = parts.getOrNull(2)
        if (parts[0] == "R") {
            if (phase != CrewPhase.BRIEF && phase != CrewPhase.BREAK) return false
            when (a) { 1 -> ready += playerId; 0 -> ready -= playerId; else -> return false }
            if (ready.containsAll(holds.keys)) { ready.clear(); startLeg() }
            return true
        }
        if (phase != CrewPhase.PLAY) return false
        fun need(s: Station) = owns(playerId, s)
        when (parts[0]) {
            "S" -> { if (!need(Station.HELM) || a == null || a !in 0..3) return false; speed = a }
            "P" -> { if (!need(Station.HELM) || a == null || a !in -1..1) return false; planes = a }
            "U" -> { if (!need(Station.HELM) || chartStation == null || a == null || a !in -1..1) return false; rudder = a }
            "T" -> {
                val m = b?.toIntOrNull()
                if (!need(Station.BALLAST) || a == null || a !in 0..1 || m == null || m !in -1..1) return false
                tankMode[a] = m
            }
            "E" -> {
                val c = CHANNELS.indexOf(parts.getOrNull(1) ?: "")
                val v = b?.toIntOrNull()
                if (!need(Station.ENGINEERING) || c < 0 || v == null || v !in 0..100 || v % 10 != 0) return false
                setShare(c, v)
                if (c == faultChannel) faultChannel = -1
            }
            "C" -> { if (!need(Station.LIFE) || a == null || a !in 0..1) return false; scrubbers = a == 1 }
            "F" -> { if (!need(Station.LIFE) || parts.size != 1) return false; filter = 100.0 }
            "A" -> {
                if (!need(Station.LIFE) || reserveUsed) return false
                reserveUsed = true; air = min(100.0, air + 25); note('R')
            }
            "G" -> {
                if (!need(Station.SONAR) || pingCoolMs > 0 || dead()) return false
                pingMs = 3_000; pingCoolMs = 8_000
            }
            "M" -> { if (!need(Station.DAMAGE) || a == null || a !in 0..1) return false; pumps = a == 1 }
            "H" -> { if (!need(Station.DAMAGE) || a == null || a !in 0..1) return false; patching = a == 1; if (!patching) patchMs = 0 }
            "L" -> { if (!need(Station.DECOYS) || a == null || a !in 0..1) return false; loading = a == 1 }
            "D" -> {
                if (!need(Station.DECOYS) || !loaded) return false
                loaded = false; decoys--
                decoyPulseMs = 2_000
                // A decoy only fools a patrol that is close or overhead; any earlier and it is wasted noise.
                if (patrolMs >= approachMs - 4_000) { patrolMs = -1; note('Y', 1) } else note('Y', 0)
            }
            else -> return false
        }
        return true
    }

    /** Sets one channel; the other two share what is left in the ratio they had. */
    private fun setShare(c: Int, v: Int) {
        val o1 = (c + 1) % 3
        val o2 = (c + 2) % 3
        val rest = 100 - v
        val had = share[o1] + share[o2]
        val first = if (had == 0) rest / 20 * 10 else ((share[o1].toDouble() / had * rest) / 10).roundToInt() * 10
        share[c] = v
        share[o1] = first.coerceIn(0, rest)
        share[o2] = rest - share[o1]
    }

    /** A removed player's stations go to whoever holds the fewest. One player alone cannot sail. */
    override fun remove(playerId: String): Boolean {
        if (over) return true
        val theirs = holds.remove(playerId) ?: return true
        if (holds.isEmpty()) return false
        holds.values.minBy { it.size }.addAll(theirs)
        ready -= playerId
        if ((phase == CrewPhase.BRIEF || phase == CrewPhase.BREAK) && ready.containsAll(holds.keys) && ready.isNotEmpty()) { ready.clear(); startLeg() }
        return holds.size >= 2
    }

    // ---- What each phone sees (R-004) ----
    override fun view(playerId: String): String {
        val mine = holds[playerId] ?: emptySet()
        val play = phase == CrewPhase.PLAY
        val end = phase == CrewPhase.END
        fun i(x: Double) = x.roundToInt()
        val detail = if (phase == CrewPhase.BRIEF || play) mine.sortedBy { it.ordinal }.mapNotNull { detailOf(it) } else emptyList()
        // Not while sailing: the log names the leaking compartment and the faulted channel,
        // which only Damage control and Engineering see then (R-004). Between legs it is history.
        val shownLog = if (end) log else if (play) emptyList() else log.filter { it.leg == leg }
        return listOf(
            phase.code.toString(),
            (leg + 1).toString(),
            listOf(i(progress), i(air), i(power), i(hull), i(noise), i(depth), detections).joinToString("."),
            listOf(i(bandLo()), i(bandHi()), i(tune.noiseLine)).joinToString("."),
            mine.sortedBy { it.ordinal }.joinToString("") { it.code.toString() },
            holds.entries.joinToString(",") { (p, s) -> "$p=" + s.sortedBy { it.ordinal }.joinToString("") { it.code.toString() } },
            detail.joinToString("|"),
            ready.joinToString(","),
            if (end) "${if (lost == ' ') "W" else "L"}/${stars()}/${lost.toString().trim()}" else "",
            shownLog.joinToString(",") { "${it.leg + 1}~${it.second}~${it.code}~${it.arg}" },
            "$n.$option",
        ).joinToString(";")
    }

    private fun detailOf(s: Station): String? {
        fun i(x: Double) = x.roundToInt()
        return when (s) {
            Station.HELM -> "H:$speed:$planes:$rudder:${i(100 * strength(share[0], engineNeed()))}:${if (chartStation != null) 1 else 0}"
            Station.BALLAST -> "B:${i(tank[0])}:${i(tank[1])}:${tankMode[0]}:${tankMode[1]}:${i((depth + depthRate() * 10).coerceIn(0.0, 100.0))}"
            Station.ENGINEERING -> {
                val use = 0.04 + effSpeed() * 0.07 + airStrength() * 0.04 + pumpStrength() * 0.08
                "E:${share[0]}:${share[1]}:${share[2]}:${engineNeed()}:${if (scrubbers || !hasLife) 25 else 0}:${if (pumps) 30 else 0}:" +
                    "${if (dead()) 0 else min(999, i(power / use))}:${if (faultChannel >= 0) CHANNELS[faultChannel] else "-"}"
            }
            Station.LIFE -> {
                val rate = airStrength() * tune.airDrain * 1.8 - tune.airDrain
                "L:${if (scrubbers) 1 else 0}:${i(filter)}:${if (reserveUsed) 1 else 0}:${if (rate >= 0) -1 else min(999, i(air / -rate))}:${i(rate * 10)}"
            }
            Station.SONAR -> "S:${(pingCoolMs + 99) / 100}:${if (pinging()) 1 else 0}:${contact()}" + if (chartStation == Station.SONAR) "|${chart()}" else ""
            Station.NAVIGATOR -> chart()
            Station.DAMAGE -> "D:${if (pumps) 1 else 0}:${i(100 * pumpStrength())}:${i(flooding)}:$leak:${i(leakRate * 10)}:${(patchMs * 100 / 3_000).toInt()}"
            Station.DECOYS -> "Y:$decoys:${if (loaded) 1 else 0}:${(loadMs * 100 / 2_000).toInt()}"
        }
    }

    /** What Sonar hears: how close a patrol is; a ping gives the exact seconds. */
    private fun contact(): String {
        if (patrolMs < 0) return "-"
        val toOver = approachMs - patrolMs
        val word = when {
            toOver <= 0 -> "over"
            toOver <= 4_000 -> "close"
            toOver <= 8_000 -> "near"
            else -> "far"
        }
        val exact = if (pinging()) ((if (toOver > 0) toOver else approachMs + overheadMs - patrolMs) + 999) / 1000 else -1
        return "$word~$exact"
    }

    /** The chart: where the safe band goes next (and when), and the narrows. */
    private fun chart(): String {
        val nextLo = (bandTarget - tune.bandWidth / 2).roundToInt()
        val nextHi = (bandTarget + tune.bandWidth / 2).roundToInt()
        val secs = if (bandWarnMs > 0) ((bandWarnMs + 999) / 1000).toInt() else if (bandMid != bandTarget) 0 else -1
        return "N:$nextLo:$nextHi:$secs:${if (narrowsMs >= 0) 1 else 0}:${offset.roundToInt()}"
    }

    companion object {
        val CHANNELS = listOf("e", "a", "p")
        val LEAKS = listOf("Bow", "Torpedo room", "Galley", "Engine room", "Stern")
    }

    // For tests only.
    internal val phaseNow get() = phase
    internal val legNow get() = leg
    internal val hullNow get() = hull
    internal val airNow get() = air
    internal val powerNow get() = power
    internal val noiseNow get() = noise
    internal val depthNow get() = depth
    internal val progressNow get() = progress
    internal val detectionsNow get() = detections
    internal val lostWhy get() = lost
    internal val hullLosses get() = hullLoss.toList()
    internal val starsNow get() = stars()
    internal val bandNow get() = bandLo() to bandHi()
    internal val bandTargetNow get() = bandTarget
    internal val patrolAt get() = patrolMs
    internal val leakNow get() = leak
    internal val floodingNow get() = flooding
    internal val narrowsLeft get() = narrowsMs
    internal val offsetNow get() = offset
    internal val shares get() = share.toList()
    internal val faultNow get() = faultChannel
    internal val filterNow get() = filter
    internal val speedNow get() = speed
    internal val pumpsOn get() = pumps
    internal val loadedNow get() = loaded
    internal val tuning get() = tune
    internal fun stationsOf(p: String): Set<Station> = holds[p]?.toSet() ?: emptySet()
    internal fun ownerOf(s: Station): String? = holds.entries.firstOrNull { s in it.value }?.key
    internal fun forcePatrol() { patrolMs = 0; exposureMs = 0 }
    internal fun forceLeak(rate: Double = 2.0) { leak = 0; leakRate = rate }
    internal fun forceNarrows() { narrowsMs = 20_000; offset = 0.0; currentMs = 0 }
    internal fun forceBand(target: Double) { bandTarget = target; bandWarnMs = if (chartStation != null) 12_000 else 0 }
    internal fun quiet() { calm = true }
    internal fun setProgress(p: Double) { progress = p }
}
