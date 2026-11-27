package dev.clean.play.game

import kotlin.random.Random

/**
 * CLEAN Heist, first version (H1, D-046). A crew of 3–10 pulls a bank job in three timed
 * stages. Every player has a job and one task per stage; the rule for the right setting is
 * on another player's phone and depends on the light and number only the task's owner sees.
 * Wrong settings, unfinished tasks, system faults and called votes add heat; at the limit
 * the police arrive.
 *
 * In about two games out of three one player is secretly an undercover officer. Their goal:
 * sink the heist, or collect evidence (2 or 3 failed tasks they set or read the rule for,
 * only they know which) and not be named in the final vote. After each stage the crew may
 * call an arrest vote (costs 1 heat). Nobody is told whether an arrest was right: arresting
 * the officer makes the rest of the job easy, arresting an innocent leaves their tasks
 * failing about half the time. The final vote always happens.
 *
 * Moves: "R:1"/"R:0" ready (briefing) or continue (debrief); "S:3" set my task to setting 3;
 * "V" call an arrest vote; "A:p2" / "A:-" vote to arrest p2 / "I trust my team";
 * "F:p2" / "F:-" final vote: p2 is the officer / there was no officer.
 *
 * Played in the browser only, the host too (no app screen).
 */
object Heist : GameType {
    override val id = "heist"
    override val title = "Heist"
    override val players = 3..10
    override val blurb = "Pull off a bank job together. One of you might be an undercover cop."
    override val webOnly = true
    override val options = listOf("Easy", "Normal", "Hard")
    override val defaultOption = 1

    const val STAGES = 3
    const val SETTINGS = 6

    fun stageMs(option: Int): Long = listOf(120_000L, 90_000L, 75_000L)[option.coerceIn(0, 2)]

    /**
     * Normal: 4 plus half the players, rounded up (3 players: 6, 6 players: 7, 10 players: 9);
     * Easy one more, Hard one fewer. Chosen by simulation (D-046): more players means more
     * tasks that can slip, and the cop's evidence must not use up the whole budget.
     */
    fun heatLimit(option: Int, players: Int): Int = listOf(5, 4, 3)[option.coerceIn(0, 2)] + (players + 1) / 2

    override fun start(playerIds: List<String>, random: Random): GameState = HeistState(playerIds, random, defaultOption)

    override fun start(playerIds: List<String>, random: Random, option: Int): GameState =
        HeistState(playerIds, random, option.coerceIn(0, 2))
}

enum class HeistPhase(val code: Char) { BRIEF('B'), PLAY('P'), DEBRIEF('D'), VOTE('V'), FINAL('F'), END('E') }

/** [limitOverride] lets balance tests try other heat limits; the game itself never sets it. */
class HeistState(
    playerIds: List<String>,
    private val random: Random,
    private val option: Int,
    limitOverride: Int? = null,
) : GameState {
    private class Task(
        val owner: String,
        /** Who holds the rule; empty for a covered task. */
        val reader: String,
        val job: HeistJobs.Job,
        val light: Char,
        val number: Int,
        /** Conditions in order with the setting each gives; the last has an empty condition ("otherwise"). */
        val rule: List<Pair<String, Int>>,
        val answer: Int,
        /** 'w' waiting, 'y' right, 'n' wrong, 't' timed out, 'c' covered by the crew. */
        var state: Char,
        var set: Int = -1,
    )

    /** Something that added heat. [kind]: W wrong, T timed out, F system fault, C covered task failed, V vote called. */
    private class Heat(val stage: Int, val kind: Char, val owner: String = "", val reader: String = "", val right: String = "",
        val set: String = "", val knower: String = "")

    private val players = playerIds.toList()
    private val jobOf: Map<String, HeistJobs.Job> =
        players.zip(HeistJobs.all.take(players.size).shuffled(random)).toMap()
    private val officer: String? = if (random.nextInt(3) != 0) players.random(random) else null
    private val target = 2 + random.nextInt(2)
    private var evidence = 0
    private val limit = limitOverride ?: Heist.heatLimit(option, players.size)
    private val stageMs = Heist.stageMs(option)

    private var phase = HeistPhase.BRIEF
    private var stage = 0
    private var heat = 0
    private var leftMs = stageMs
    /** Time left on the clock when this stage's system fault happens; -1 for none. */
    private var faultAt = -1L

    private val arrests = mutableListOf<Pair<Int, String>>()
    private val arrested get() = arrests.map { it.second }
    private var officerCaught = false

    private val ready = mutableSetOf<String>()
    private var tasks = listOf<Task>()
    private val heats = mutableListOf<Heat>()

    private val votes = mutableMapOf<String, String>()
    private var voteCaller = ""
    private var voteOutcome = ""
    private var lastVotes = mapOf<String, String>()

    private var winner = ""
    private var how = ""
    private var finalPick = ""

    init {
        require(players.size in Heist.players && players.distinct().size == players.size)
    }

    override val over: Boolean get() = phase == HeistPhase.END

    private fun active() = players.filter { it !in arrested }

    private fun matches(cond: String, light: Char, number: Int): Boolean = when (cond.firstOrNull()) {
        null -> true
        'C' -> light == cond[1]
        'A' -> number > cond.substring(1).toInt()
        'B' -> number < cond.substring(1).toInt()
        'E' -> number % 2 == 0
        'O' -> number % 2 == 1
        else -> false
    }

    private fun startStage() {
        val cycle = active().shuffled(random)
        val conditions = HeistJobs.lights.map { "C${it.first}" } + listOf("A5", "B4", "E", "O")
        val lines = if (officerCaught) 1 else option + 1
        tasks = players.map { p ->
            val job = jobOf.getValue(p)
            val light = HeistJobs.lights.random(random).first
            val number = 1 + random.nextInt(9)
            if (p !in cycle) return@map Task(p, "", job, light, number, emptyList(), -1, 'c')
            var conds = conditions.shuffled(random).take(lines)
            if ("E" in conds && "O" in conds) conds = conds - "O"
            val settings = (0 until Heist.SETTINGS).shuffled(random).take(conds.size + 1)
            val rule = conds.zip(settings) + ("" to settings.last())
            val answer = rule.first { matches(it.first, light, number) }.second
            Task(p, cycle[(cycle.indexOf(p) + 1) % cycle.size], job, light, number, rule, answer, 'w')
        }
        faultAt = if (!officerCaught && random.nextInt(2) == 0) stageMs / 5 + random.nextLong(stageMs * 3 / 5) else -1L
        leftMs = stageMs
        phase = HeistPhase.PLAY
    }

    private fun addHeat(h: Heat) {
        heat++
        heats += h
        if (officer != null && !officerCaught && (h.kind == 'W' || h.kind == 'T') && (h.owner == officer || h.reader == officer)) {
            evidence++
        }
    }

    private fun failed(task: Task, kind: Char) {
        val labels = task.job.options
        addHeat(Heat(stage, kind, task.owner, task.reader, labels[task.answer], if (task.set >= 0) labels[task.set] else ""))
    }

    private fun policeArrive(): Boolean {
        if (heat < limit) return false
        phase = HeistPhase.END
        how = "H"
        winner = if (officer != null) "O" else "N"
        return true
    }

    private fun fault() {
        faultAt = -1L
        val seen = active()
        addHeat(Heat(stage, 'F', knower = seen.random(random)))
    }

    private fun endStage() {
        tasks.filter { it.state == 'w' }.forEach { it.state = 't'; failed(it, 'T') }
        // Covered tasks: an innocent's skill is missed about half the time; the officer's is not.
        tasks.filter { it.state == 'c' && it.owner != officer }.forEach {
            if (random.nextInt(2) == 0) addHeat(Heat(stage, 'C', owner = it.owner))
        }
        if (faultAt >= 0) fault()
        if (policeArrive()) return
        ready.clear()
        if (stage == Heist.STAGES - 1) {
            votes.clear()
            phase = HeistPhase.FINAL
        } else {
            voteCaller = ""
            voteOutcome = ""
            lastVotes = emptyMap()
            phase = HeistPhase.DEBRIEF
        }
    }

    override fun move(playerId: String, move: String): Boolean {
        if (playerId !in active() || phase == HeistPhase.END) return false
        val parts = move.split(':')
        val arg = parts.getOrNull(1)
        when {
            parts[0] == "R" && parts.size == 2 && (phase == HeistPhase.BRIEF || phase == HeistPhase.DEBRIEF) -> {
                when (arg) {
                    "1" -> ready += playerId
                    "0" -> ready -= playerId
                    else -> return false
                }
                if (ready.containsAll(active())) {
                    ready.clear()
                    if (phase == HeistPhase.DEBRIEF) stage++
                    startStage()
                }
            }
            parts[0] == "S" && parts.size == 2 && phase == HeistPhase.PLAY -> {
                val task = tasks.first { it.owner == playerId }
                val setting = arg?.toIntOrNull() ?: return false
                if (task.state != 'w' || setting !in 0 until Heist.SETTINGS) return false
                task.set = setting
                if (setting == task.answer) {
                    task.state = 'y'
                } else {
                    task.state = 'n'
                    failed(task, 'W')
                    if (policeArrive()) return true
                }
                if (tasks.none { it.state == 'w' }) endStage()
            }
            move == "V" && phase == HeistPhase.DEBRIEF -> {
                if (voteCaller.isNotEmpty() || active().size < 3) return false
                voteCaller = playerId
                ready.clear()
                addHeat(Heat(stage, 'V', owner = playerId))
                if (policeArrive()) return true
                votes.clear()
                phase = HeistPhase.VOTE
            }
            parts[0] == "A" && parts.size == 2 && phase == HeistPhase.VOTE -> {
                if (arg != "-" && (arg == playerId || arg !in active())) return false
                votes[playerId] = arg!!
                if (votes.keys.containsAll(active())) countArrestVote()
            }
            parts[0] == "F" && parts.size == 2 && phase == HeistPhase.FINAL -> {
                if (arg != "-" && (arg == playerId || arg !in players)) return false
                votes[playerId] = arg!!
                if (votes.keys.containsAll(active())) countFinalVote()
            }
            else -> return false
        }
        return true
    }

    private fun countArrestVote() {
        val voters = active().size
        val top = votes.values.filter { it != "-" }.groupingBy { it }.eachCount().maxByOrNull { it.value }
        lastVotes = votes.toMap()
        voteOutcome = if (top != null && top.value * 2 > voters) top.key else "-"
        if (voteOutcome != "-") {
            arrests += stage to voteOutcome
            if (voteOutcome == officer) officerCaught = true
        }
        votes.clear()
        ready.clear()
        phase = HeistPhase.DEBRIEF
    }

    private fun countFinalVote() {
        val counts = votes.values.groupingBy { it }.eachCount()
        val best = counts.values.max()
        val leaders = counts.filterValues { it == best }.keys
        finalPick = if (leaders.size == 1) leaders.single() else "-"
        lastVotes = votes.toMap()
        winner = when {
            officer == null -> if (finalPick == "-") "C" else "N"
            finalPick == officer -> "C"
            evidence >= target -> "O"
            finalPick == "-" -> "C"
            else -> "N"
        }
        how = "F"
        phase = HeistPhase.END
    }

    override fun tick(ms: Long): Boolean {
        if (phase != HeistPhase.PLAY || ms <= 0) return false
        val before = seconds()
        leftMs -= ms
        if (faultAt >= 0 && leftMs <= faultAt) {
            fault()
            if (policeArrive()) return true
            if (leftMs > 0) return true
        }
        if (leftMs <= 0) {
            leftMs = 0
            endStage()
            return true
        }
        return seconds() != before
    }

    private fun seconds(): Int = ((leftMs + 999) / 1000).toInt()

    /** The game cannot go on fairly without a player: their job and the rules they hold are gone. */
    override fun remove(playerId: String): Boolean = over || playerId !in players

    override fun view(playerId: String): String {
        val inPlay = phase != HeistPhase.BRIEF
        val mine = if (inPlay) tasks.firstOrNull { it.owner == playerId } else null
        val held = if (inPlay) tasks.firstOrNull { it.reader == playerId } else null
        val isOfficer = playerId == officer
        val end = phase == HeistPhase.END
        val shownHeats = if (end) heats else heats.filter { it.stage == stage }
        return listOf(
            phase.code.toString(),
            (stage + 1).toString(),
            heat.toString(),
            limit.toString(),
            if (phase == HeistPhase.PLAY) seconds().toString() else "0",
            players.joinToString(",") { "$it=${jobOf.getValue(it).name}" },
            arrested.joinToString(","),
            if (isOfficer) "O" else "C",
            if (isOfficer) target.toString() else "",
            if (isOfficer) evidence.toString() else "",
            mine?.let { t ->
                if (t.state == 'c') "${t.job.tasks[stage]}|||c||-1"
                else "${t.job.tasks[stage]}|${t.light}|${t.number}|${t.state}|${t.job.options.joinToString("~")}|${t.set}"
            } ?: "",
            held?.let { t ->
                (listOf(t.owner, t.job.tasks[stage], t.job.tool) + t.rule.map { "${it.first}~${t.job.options[it.second]}" }).joinToString("|")
            } ?: "",
            if (inPlay) tasks.joinToString(",") { "${it.owner}=${it.state}" } else "",
            shownHeats.joinToString(",") { h ->
                when (h.kind) {
                    'W', 'T' -> "${h.kind}.${h.owner}.${h.reader}"
                    'V' -> "V.${h.owner}"
                    'F' -> if (end || h.knower == playerId) "F" else "U"
                    else -> if (end) "C.${h.owner}" else "U"
                }
            },
            ready.joinToString(","),
            votes.keys.joinToString(","),
            votes[playerId] ?: "",
            if (voteCaller.isNotEmpty() && phase != HeistPhase.VOTE) {
                "$voteCaller/$voteOutcome/" + lastVotes.entries.joinToString("~") { "${it.key}=${it.value}" }
            } else if (phase == HeistPhase.VOTE) "$voteCaller//" else "",
            if (end) "$winner/$how/$finalPick/${officer ?: ""}/$target/$evidence" else "",
            if (end) heats.filter { it.kind == 'W' || it.kind == 'T' }
                .joinToString(",") { "${it.stage + 1}.${it.owner}.${it.reader}.${it.kind}.${it.right}.${it.set}" } else "",
            if (end && how == "F") lastVotes.entries.joinToString("~") { "${it.key}=${it.value}" } else "",
            if (end) arrests.joinToString(",") { "${it.first + 1}.${it.second}" } else "",
        ).joinToString(";")
    }

    // For tests only.
    internal val officerId: String? get() = officer
    internal val evidenceTarget: Int get() = target
    internal val evidenceCount: Int get() = evidence
    internal val heatNow: Int get() = heat
    internal val heatLimit: Int get() = limit
    internal val phaseNow: HeistPhase get() = phase
    internal val winnerCode: String get() = winner
    internal val coveredFails: Int get() = heats.count { it.kind == 'C' }
    internal fun answerOf(id: String): Int = tasks.first { it.owner == id }.answer
}
