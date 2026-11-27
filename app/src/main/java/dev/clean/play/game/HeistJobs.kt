package dev.clean.play.game

/**
 * The crew jobs for CLEAN Heist (H1). Each job has one tool with six settings and a task
 * per stage (Get in, The vault, Get away). All written for this game.
 *
 * Text is plain ASCII without ";" "," "=" "|" "~" "/" or "." so it can travel inside views.
 */
object HeistJobs {
    class Job(val name: String, val tool: String, val options: List<String>, val tasks: List<String>)

    /** The first N jobs are used for N players. */
    val all = listOf(
        Job("Driver", "Route", listOf("North", "South", "East", "West", "Alley", "Bridge"),
            listOf("Park the van", "Keep the engine warm", "Pick the getaway road")),
        Job("Lookout", "Spot", listOf("Front hall", "Back hall", "Stairs", "Lift", "Roof", "Cellar"),
            listOf("Watch the guards", "Signal the crew", "Clear the exit")),
        Job("Hacker", "Code", listOf("0417", "2231", "3908", "5562", "7140", "8825"),
            listOf("Loop the cameras", "Open the server door", "Wipe the logs")),
        Job("Safecracker", "Dial", listOf("12", "27", "35", "48", "53", "61"),
            listOf("Open the side door", "Crack the vault", "Shut the vault behind you")),
        Job("Muscle", "Post", listOf("Door", "Desk", "Corner", "Pillar", "Counter", "Window"),
            listOf("Hold the lobby", "Move the cash cart", "Block the stairs")),
        Job("Inside Man", "Badge", listOf("Teller", "Manager", "Guard", "Cleaner", "Courier", "Auditor"),
            listOf("Sign the crew in", "Distract the manager", "Clock out clean")),
        Job("Electrician", "Fuse", listOf("A1", "A4", "B2", "B5", "C3", "C6"),
            listOf("Kill the lights", "Power the drill", "Bring the alarms back")),
        Job("Forger", "Stamp", listOf("Gold", "Silver", "Bronze", "Ink", "Wax", "Seal"),
            listOf("Fake the delivery note", "Swap the ledger", "Leave a false trail")),
        Job("Tunneller", "Shaft", listOf("Left", "Right", "Up", "Down", "Ahead", "Back"),
            listOf("Dig to the wall", "Prop up the tunnel", "Collapse the tunnel")),
        Job("Planner", "Timing", listOf("15 s", "30 s", "45 s", "60 s", "75 s", "90 s"),
            listOf("Call the start", "Time the guard change", "Call the getaway")),
    )

    val stages = listOf("Get in", "The vault", "Get away")

    /** Light colours on a task's panel: code letter and name. */
    val lights = listOf('r' to "red", 'b' to "blue", 'g' to "green", 'y' to "yellow")
}
